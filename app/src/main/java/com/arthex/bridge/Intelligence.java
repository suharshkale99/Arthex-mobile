package com.arthex.bridge;
import java.time.*;
import java.util.*;
import java.io.IOException;
import org.json.*;
/** Bounded, read-only research enrichment. No execution or trade approval. */
final class Intelligence {
 static final int EQUITY_LIMIT=20;
 static final double RESERVE=200, MAX_SPREAD=3; // provisional research settings, not calibrated
 static Object payload(Upstox api,String route,Map<String,String> args)throws Exception{
   return unwrap(api.request(route,args));
 }
 static Object unwrap(JSONObject w)throws Exception{
   if(!w.optBoolean("ok"))throw new IOException("Provider HTTP "+w.optInt("http_status"));
   JSONObject body=w.getJSONObject("provider_response");
   if(!"success".equals(body.optString("status"))||body.isNull("data"))throw new IOException("Invalid provider payload");
   return body.get("data");
 }
 static List<SignalMath.Bar> bars(JSONArray raw,boolean daily,Instant cutoff)throws Exception{return bars(raw,daily,cutoff,5);}
 static List<SignalMath.Bar> bars(JSONArray raw,boolean daily,Instant cutoff,int interval)throws Exception{
   TreeMap<Long,SignalMath.Bar> ordered=new TreeMap<>();
   LocalDate day=cutoff.atZone(Upstox.IST).toLocalDate();
   for(int i=0;i<raw.length();i++){
     JSONArray a=raw.getJSONArray(i);OffsetDateTime t=OffsetDateTime.parse(a.getString(0));
     Instant instant=t.toInstant();LocalDate d=instant.atZone(Upstox.IST).toLocalDate();
     if(daily?!d.isBefore(day):(!d.equals(day)||instant.plusSeconds(interval*60L).isAfter(cutoff)))continue;
     if(!daily){LocalTime lt=instant.atZone(Upstox.IST).toLocalTime();if(lt.isBefore(LocalTime.of(9,15))||!lt.isBefore(LocalTime.of(15,30)))continue;}
     SignalMath.Bar bar=new SignalMath.Bar(instant.toEpochMilli(),a.getDouble(1),a.getDouble(2),a.getDouble(3),a.getDouble(4),a.getDouble(5));
     if(!bar.valid()||ordered.put(bar.time,bar)!=null)throw new IOException("Invalid or duplicate candles");
   }
   return new ArrayList<>(ordered.values());
 }
 static JSONObject select(Upstox api,String key,String side,double spot,LocalDate day)throws Exception{
   JSONArray contracts=(JSONArray)payload(api,"option_contracts",Collections.singletonMap("instrument_key",key));
   TreeMap<LocalDate,Map<String,JSONObject>> expiries=new TreeMap<>();
   for(int i=0;i<contracts.length();i++){
     JSONObject c=contracts.getJSONObject(i);if(!key.equals(c.optString("underlying_key"))||!side.equals(c.optString("instrument_type"))||!"NSE_FO".equals(c.optString("segment")))continue;
     LocalDate expiry=LocalDate.parse(c.getString("expiry"));String id=c.optString("instrument_key");
     if(!expiry.isAfter(day)||!id.startsWith("NSE_FO|")||c.optInt("lot_size")<=0)continue;
     expiries.computeIfAbsent(expiry,z->new HashMap<>()).put(id,c);
   }
   int checked=0;
   for(Map.Entry<LocalDate,Map<String,JSONObject>> e:expiries.entrySet()){
     if(++checked>2)break;String expiry=e.getKey().toString();
     JSONArray chain=(JSONArray)payload(api,"option_chain",Map.of("instrument_key",key,"expiry_date",expiry));
     List<JSONObject> candidates=new ArrayList<>();
     for(int i=0;i<chain.length();i++){
       JSONObject row=chain.getJSONObject(i);if(!key.equals(row.optString("underlying_key"))||!expiry.equals(row.optString("expiry")))continue;
       JSONObject option=row.optJSONObject(side.equals("CE")?"call_options":"put_options");if(option==null)continue;
       String id=option.optString("instrument_key");JSONObject c=e.getValue().get(id),m=option.optJSONObject("market_data");
       if(c==null||m==null)continue;double strike=c.optDouble("strike_price"),ask=m.optDouble("ask_price"),bid=m.optDouble("bid_price"),spread=SignalMath.spread(bid,ask);
       int lot=c.optInt("lot_size");if(!Double.isFinite(strike)||strike<=0||strike!=row.optDouble("strike_price")||Math.abs(strike-spot)/spot>.04||!Double.isFinite(spread)||spread>MAX_SPREAD||!SignalMath.affordable(ask,lot,RESERVE)||m.optLong("bid_qty")<lot||m.optLong("ask_qty")<lot||m.optLong("volume")<=0||m.optLong("oi")<=0)continue;
       boolean otm="CE".equals(side)?strike>spot:strike<spot;
       candidates.add(new JSONObject().put("contract",c).put("chain",m).put("greeks",option.optJSONObject("option_greeks")==null?JSONObject.NULL:option.getJSONObject("option_greeks")).put("distance",Math.abs(strike-spot)/spot).put("otm",otm));
     }
     if(candidates.isEmpty())continue;
     boolean nearExpiry=java.time.temporal.ChronoUnit.DAYS.between(day,e.getKey())<=2;
     if(nearExpiry)candidates.sort(Comparator.comparingDouble(z->z.optDouble("distance")));
     else{List<JSONObject> otmCandidates=new ArrayList<>();for(JSONObject z:candidates)if(z.optBoolean("otm"))otmCandidates.add(z);otmCandidates.sort(Comparator.comparingDouble(z->z.optDouble("distance")));if(otmCandidates.size()<2)continue;JSONObject second=otmCandidates.get(1);candidates.clear();candidates.add(second);}
     List<String> ids=new ArrayList<>();for(int i=0;i<Math.min(5,candidates.size());i++)ids.add(candidates.get(i).getJSONObject("contract").getString("instrument_key"));
     JSONObject quotes=(JSONObject)payload(api,"market_quotes",Collections.singletonMap("instrument_keys",String.join(",",ids)));
     Map<String,JSONObject> byId=new HashMap<>();Iterator<String> it=quotes.keys();while(it.hasNext()){JSONObject q=quotes.optJSONObject(it.next());if(q!=null)byId.put(q.optString("instrument_token"),q);}
     for(JSONObject z:candidates){
       JSONObject c=z.getJSONObject("contract"),q=byId.get(c.optString("instrument_key"));if(q==null)continue;
       int lot=c.getInt("lot_size");long now=System.currentTimeMillis();
       if(!SignalMath.fresh(Research.quoteTime(q),now,60000))continue;
       JSONObject depth=q.optJSONObject("depth");if(depth==null)continue;JSONArray buys=depth.optJSONArray("buy"),sells=depth.optJSONArray("sell");if(buys==null||sells==null||buys.length()==0||sells.length()==0)continue;
       JSONObject buy=buys.getJSONObject(0),sell=sells.getJSONObject(0);double bid=buy.optDouble("price"),ask=sell.optDouble("price"),spread=SignalMath.spread(bid,ask);
       if(!Double.isFinite(spread)||spread>MAX_SPREAD||buy.optLong("quantity")<lot||sell.optLong("quantity")<lot||!SignalMath.affordable(ask,lot,RESERVE))continue;
       JSONObject optionData=(JSONObject)payload(api,"intraday_5m",Collections.singletonMap("instrument_key",c.getString("instrument_key")));
       List<SignalMath.Bar> optionBars=bars(optionData.getJSONArray("candles"),false,Instant.now(),5);
       if(optionBars.size()<9)continue;
       SignalMath.Bar latest=optionBars.get(optionBars.size()-1);
       if(System.currentTimeMillis()-latest.time>600000)continue;
       double optionVwap=SignalMath.vwap(optionBars),optionEma=SignalMath.ema(optionBars,9),optionRsi=SignalMath.rsi(optionBars,5),optionAtr=SignalMath.atr(optionBars,5);
       double baseVol=0;for(int j=Math.max(0,optionBars.size()-6);j<optionBars.size()-1;j++)baseVol+=optionBars.get(j).v;
       double optionVolumeRatio=baseVol>0?latest.v/(baseVol/Math.min(5,optionBars.size()-1)):Double.NaN;
       JSONArray premiumCandles=new JSONArray();for(int j=Math.max(0,optionBars.size()-10);j<optionBars.size();j++){SignalMath.Bar x=optionBars.get(j);premiumCandles.put(new JSONObject().put("time",x.time).put("open",x.o).put("high",x.h).put("low",x.l).put("close",x.c).put("volume",x.v));}
       double debit=ask*lot+RESERVE;double stop=ask*.65,target=ask*1.20,risk=(ask-stop)*lot+RESERVE;
       if(risk>SignalMath.RISK||bid<=stop)continue;
       return new JSONObject().put("instrument_key",c.getString("instrument_key")).put("symbol",c.optString("trading_symbol")).put("strike",c.getDouble("strike_price")).put("expiry",expiry).put("lot",lot).put("bid",bid).put("ask",ask).put("spread_pct",spread).put("quote_timestamp",q.getString("timestamp")).put("chain_snapshot",z.getJSONObject("chain")).put("greeks",z.get("greeks")).put("premium_candles",premiumCandles).put("premium_ema9",optionEma).put("premium_rsi5",optionRsi).put("premium_atr5",optionAtr).put("premium_vwap",optionVwap).put("premium_volume_ratio",optionVolumeRatio).put("premium_last_close",latest.c).put("premium_candle_timestamp",latest.time).put("debit_estimate",debit).put("stop_scenario",stop).put("target_scenario",target).put("planned_risk_estimate",risk).put("full_premium_exposure",debit).put("verdict","WATCH ONLY — unvalidated fixed percentage scenario; no executable plan");
     }
   }
   return null;
 }
 // Session-scoped cache: immutable completed daily candles only, never live quotes.
 static LocalDate cacheDay;static final Map<String,List<SignalMath.Bar>> dailyCache=new HashMap<>();
 static List<SignalMath.Bar> daily(Upstox api,String key,LocalDate day,Instant cutoff)throws Exception{
  if(!day.equals(cacheDay)){dailyCache.clear();cacheDay=day;}
  List<SignalMath.Bar> b=dailyCache.get(key);if(b!=null)return b;
  JSONObject d=(JSONObject)payload(api,"daily_history",Map.of("instrument_key",key,"to_date",day.minusDays(1).toString(),"from_date",day.minusDays(120).toString()));
  b=bars(d.getJSONArray("candles"),true,cutoff);
  if(b.size()<50)throw new IOException("Insufficient completed daily bars");
  if(dailyCache.size()<500)dailyCache.put(key,Collections.unmodifiableList(b));return b;
 }
 static List<SignalMath.Bar> minutes(Upstox api,String key,Instant cutoff)throws Exception{
  JSONObject m=(JSONObject)payload(api,"intraday_1m",Map.of("instrument_key",key));
  return bars(m.getJSONArray("candles"),false,cutoff,1);
 }
 static boolean terminal(Exception e){String m=e.getMessage();return m!=null&&(m.contains("HTTP 429")||m.contains("HTTP 401")||m.contains("HTTP 403"));}
 static void applyTechnical(JSONObject row,JSONObject mt)throws Exception{
  JSONObject frame=mt.getJSONArray("timeframes").getJSONObject(1).getJSONObject(mt.getString("side"));
  row.put("technical_score",mt.optInt("score")).put("side",mt.getString("side"))
   .put("setup","MULTI_TIMEFRAME_CONFIRMATION".equals(mt.optString("verdict"))?mt.getString("setup"):"NO MULTI-TIMEFRAME CONFIRMATION")
   .put("opening_gap_pct",mt.get("opening_gap_pct")).put("gap_direction",mt.isNull("opening_gap_pct")?"UNKNOWN":mt.optDouble("opening_gap_pct")>0?"UP":mt.optDouble("opening_gap_pct")<0?"DOWN":"FLAT")
   .put("multi_timeframe",mt);
  for(String k:new String[]{"trigger","invalidation","support","resistance","support_zone_low","support_zone_high","resistance_zone_low","resistance_zone_high","fib_382","fib_50","fib_618","fib_confluence","fib_confluence_distance","macd_histogram"})row.put(k,mt.get(k));
  for(String k:new String[]{"ema20","ema50","rsi","atr","vwap","volume_ratio"})row.put(k,frame.get(k));
 }
 static JSONObject enrich(Upstox api,List<JSONObject> rows,Research.Progress p,boolean full)throws Exception{
  int attempted=0,technical=0,equities=0;boolean halted=false,providerHalted=false;
  List<JSONObject> selected=new ArrayList<>();
  for(JSONObject row:rows){String k=row.getString("key");if(full||k.startsWith("NSE_INDEX|")||equities<EQUITY_LIMIT){selected.add(row);if(k.startsWith("NSE_EQ|"))equities++;}}
  long deadline=android.os.SystemClock.elapsedRealtime()+480000;
  for(JSONObject row:selected){
   if(Thread.currentThread().isInterrupted())throw new InterruptedException();
   if(halted||android.os.SystemClock.elapsedRealtime()>=deadline){halted=true;break;}
   attempted++;row.put("considered_ms",System.currentTimeMillis());String key=row.getString("key");p.update("Technical coverage "+attempted+" / "+selected.size()+" • "+row.optString("symbol"));
   try{
    Instant cutoff=Instant.now();LocalDate day=cutoff.atZone(Upstox.IST).toLocalDate();
    List<SignalMath.Bar> d=daily(api,key,day,cutoff),m=minutes(api,key,cutoff);
    if(m.isEmpty()||cutoff.toEpochMilli()-m.get(m.size()-1).time>120000)throw new IOException("Recent closed minute candles unavailable");
    long sessionStart=day.atTime(9,15).atZone(Upstox.IST).toInstant().toEpochMilli();
    GapResearch.Result gap=GapResearch.assess(d,m,sessionStart,cutoff.toEpochMilli());
    row.put("early_gap_state",gap.state).put("early_gap_side",gap.side).put("early_gap_pct",Phase23.finite(gap.pct)).put("opening_range_high",Phase23.finite(gap.high)).put("opening_range_low",Phase23.finite(gap.low));
    // Screening reference only: never an executable quote.
    JSONObject mt=Phase23.analyze(d,m,m.get(m.size()-1).c,day,cutoff);
    applyTechnical(row,mt);technical++;
    row.put("gap_confirmed",("UP".equals(row.optString("gap_direction"))&&"CE".equals(row.optString("side"))||"DOWN".equals(row.optString("gap_direction"))&&"PE".equals(row.optString("side")))&&"MULTI_TIMEFRAME_CONFIRMATION".equals(mt.optString("verdict"))).put("screened_at",cutoff.toEpochMilli()).put("screening_reference",m.get(m.size()-1).c);
    row.put("research_reason","MULTI_TIMEFRAME_CONFIRMATION".equals(mt.optString("verdict"))?"Awaiting fresh finalist review":"3m/5m/10m confirmation not aligned");
   }catch(Exception e){if(e instanceof InterruptedException)throw e;row.put("research_reason",e instanceof IOException?e.getMessage():"Data unavailable or unexpected schema");if(terminal(e)){halted=true;providerHalted=true;}}
  }
  rows.sort((a,b)->Integer.compare(b.optInt("technical_score",-1),a.optInt("technical_score",-1)));
  return new JSONObject().put("selected",selected.size()).put("attempted",attempted).put("technical_completed",technical).put("contracts_screened_in",0).put("halted",halted).put("provider_halted",providerHalted).put("scope",full?"Full-universe screening; options evaluated only after coverage":"Quick scan").put("scan_mode",full?"FULL":"QUICK").put("verdict","Screening only — fresh finalist review required");
 }
 // Deliberately bounded expensive derivative stage, after context calls.
 static void finalists(Upstox api,List<JSONObject> rows,JSONObject status,Research.Progress p)throws Exception{
  if(status.optBoolean("halted")||status.optBoolean("provider_halted"))return;
  int attempts=0,options=0;long start=android.os.SystemClock.elapsedRealtime();
  for(JSONObject row:rows){
   if(!"MULTI_TIMEFRAME_CONFIRMATION".equals(row.optJSONObject("multi_timeframe")==null?"":row.getJSONObject("multi_timeframe").optString("verdict")))continue;
   if(attempts>=3||android.os.SystemClock.elapsedRealtime()-start>90000){row.put("research_reason","Candidate deferred by bounded finalist review");continue;}
   attempts++;String key=row.getString("key");p.update("Fresh finalist "+attempts+" • "+row.optString("symbol"));
   try{
    Instant cutoff=Instant.now();LocalDate day=cutoff.atZone(Upstox.IST).toLocalDate();List<SignalMath.Bar>d=daily(api,key,day,cutoff),m=minutes(api,key,cutoff);
    JSONObject quote=PaperRunner.quote(api,key);double spot=quote.optDouble("last_price");
    if(!Double.isFinite(spot)||spot<=0)throw new IOException("Underlying price unavailable");
    if(!SignalMath.fresh(Research.quoteTime(quote),System.currentTimeMillis(),60000))throw new IOException("Underlying quote stale or missing");
    JSONObject mt=Phase23.analyze(d,m,spot,day,cutoff);applyTechnical(row,mt);row.put("gap_confirmed",("UP".equals(row.optString("gap_direction"))&&"CE".equals(row.optString("side"))||"DOWN".equals(row.optString("gap_direction"))&&"PE".equals(row.optString("side")))&&"MULTI_TIMEFRAME_CONFIRMATION".equals(mt.optString("verdict"))).put("finalist_checked_ms",cutoff.toEpochMilli()).put("last",spot).put("timestamp",quote.getString("timestamp"));
    if(!"MULTI_TIMEFRAME_CONFIRMATION".equals(mt.optString("verdict"))){row.put("research_reason","Trigger no longer confirmed");continue;}
    JSONObject option=select(api,key,mt.getString("side"),spot,day);
    if(option!=null){row.put("option",option);options++;row.put("research_reason","Fresh contract screened; independent evidence still required");}
    else row.put("research_reason","No contract passed liquidity and capital/risk screen");
   }catch(Exception e){if(e instanceof InterruptedException)throw e;row.put("research_reason",e instanceof IOException?e.getMessage():"Finalist data unavailable");if(terminal(e)){status.put("provider_halted",true).put("halted",true);break;}}
  }
  status.put("finalists_reviewed",attempts).put("contracts_screened_in",options);
 }
}
