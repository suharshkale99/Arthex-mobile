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
 static JSONObject enrich(Upstox api,List<JSONObject> rows,Research.Progress p,boolean full)throws Exception{
   int attempted=0,technical=0,options=0,equities=0;boolean halted=false,providerHalted=false;
   List<JSONObject> selected=new ArrayList<>();
   for(JSONObject row:rows){String k=row.getString("key");if(full||k.startsWith("NSE_INDEX|")||equities<EQUITY_LIMIT){selected.add(row);if(k.startsWith("NSE_EQ|"))equities++;}}
   long deadline=android.os.SystemClock.elapsedRealtime()+480000;
   for(JSONObject row:selected){
     if(Thread.currentThread().isInterrupted())throw new InterruptedException();
     if(halted||android.os.SystemClock.elapsedRealtime()>=deadline){halted=true;break;}attempted++;row.put("considered_ms",System.currentTimeMillis());String key=row.getString("key");p.update("Intelligence "+attempted+" / "+selected.size()+" • "+row.optString("symbol"));
     try{
       Instant cutoff=Instant.now();LocalDate day=cutoff.atZone(Upstox.IST).toLocalDate();
       JSONObject d=(JSONObject)payload(api,"daily_history",Map.of("instrument_key",key,"to_date",day.minusDays(1).toString(),"from_date",day.minusDays(120).toString()));
       JSONObject m=(JSONObject)payload(api,"intraday_5m",Collections.singletonMap("instrument_key",key));
       List<SignalMath.Bar> daily=bars(d.getJSONArray("candles"),true,cutoff),intra=bars(m.getJSONArray("candles"),false,cutoff,5);
       if(intra.size()<6||cutoff.toEpochMilli()-intra.get(intra.size()-1).time>600000)throw new IOException("Recent closed 5m candles unavailable");
       JSONObject refresh=(JSONObject)payload(api,"market_quotes",Collections.singletonMap("instrument_keys",key));JSONObject quote=null;Iterator<String> it=refresh.keys();while(it.hasNext()){JSONObject q=refresh.optJSONObject(it.next());if(q!=null&&key.equals(q.optString("instrument_token")))quote=q;}
       if(quote==null||!SignalMath.fresh(Research.quoteTime(quote),System.currentTimeMillis(),60000))throw new IOException("Underlying quote stale or missing");
       double spot=quote.optDouble("last_price");JSONObject mt=Phase23.analyze(api,key,daily,spot,day);SignalMath.Setup best=SignalMath.setup(daily,intra,spot,mt.getString("side"));if(best==null)throw new IOException("Insufficient 5m technical history");
       technical++;row.put("last",spot).put("timestamp",quote.getString("timestamp")).put("technical_score",mt.optInt("score")).put("side",mt.optString("side"))
        .put("setup",mt.optString("verdict").equals("MULTI_TIMEFRAME_CONFIRMATION")?"BREAKOUT OBSERVED":"NO MULTI-TIMEFRAME CONFIRMATION")
        .put("trigger",mt.optDouble("trigger")).put("invalidation",mt.optDouble("invalidation")).put("support",mt.optDouble("support")).put("resistance",mt.optDouble("resistance")).put("support_zone_low",mt.optDouble("support_zone_low")).put("support_zone_high",mt.optDouble("support_zone_high")).put("resistance_zone_low",mt.optDouble("resistance_zone_low")).put("resistance_zone_high",mt.optDouble("resistance_zone_high"))
        .put("fib_382",mt.optDouble("fib_382")).put("fib_50",mt.optDouble("fib_50")).put("fib_618",mt.optDouble("fib_618")).put("fib_confluence",mt.optBoolean("fib_confluence")).put("fib_confluence_distance",mt.optDouble("fib_confluence_distance")).put("macd_histogram",mt.optDouble("macd_histogram"))
        .put("ema20",best.ema20).put("ema50",best.ema50).put("rsi",best.rsi).put("atr",best.atr).put("vwap",best.vwap).put("volume_ratio",best.volumeRatio).put("multi_timeframe",mt);
       if(mt.optInt("score")>=70&&mt.optString("verdict").equals("MULTI_TIMEFRAME_CONFIRMATION")){JSONObject option=select(api,key,mt.getString("side"),spot,day);if(option!=null){row.put("option",option);options++;}else row.put("research_reason","No contract passed provisional liquidity and capital/risk screen");}
       else row.put("research_reason","3m/5m/10m confirmation not aligned");
     }catch(Exception ex){String msg=ex instanceof IOException?ex.getMessage():"Data unavailable or unexpected schema";row.put("research_reason",msg);if(ex instanceof InterruptedException)throw ex;if(msg.contains("HTTP 429")||msg.contains("HTTP 401")||msg.contains("HTTP 403")){halted=true;providerHalted=true;}}
   }
   rows.sort((a,b)->Integer.compare(b.optInt("technical_score",-1),a.optInt("technical_score",-1)));
   return new JSONObject().put("selected",selected.size()).put("attempted",attempted).put("technical_completed",technical).put("contracts_screened_in",options).put("halted",halted).put("provider_halted",providerHalted).put("scope",full?"Full-scan mode: all fresh quoted underlyings targeted; coverage may be partial":"Quick scan: all quoted indices + up to 20 equity movers").put("scan_mode",full?"FULL":"QUICK").put("policy","Provisional technical score, 3% spread, Rs200 reserve, 35% stop/20% target scenario; not calibrated or approved for trading").put("verdict","WATCH ONLY — no calibrated probability, external catalyst corroboration or execution approval");
 }
}
