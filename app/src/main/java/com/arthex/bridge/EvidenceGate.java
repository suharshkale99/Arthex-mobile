package com.arthex.bridge;
import java.time.*;
import java.util.*;
import org.json.*;
/** Independent mandatory evidence checks with separately scored optional research. */
final class EvidenceGate {
 static boolean regularSession(long now,long start,long end){return start>0&&end>start&&now>=start&&now<end&&Instant.ofEpochMilli(now).atZone(Upstox.IST).toLocalTime().isBefore(LocalTime.of(15,0));}
 static boolean brokerHolidayClosed(JSONArray holidays,LocalDate day)throws JSONException{
   for(int i=0;i<holidays.length();i++){JSONObject h=holidays.getJSONObject(i);
    if(!day.toString().equals(h.getString("date")))continue;
    JSONArray closed=h.getJSONArray("closed_exchanges");
    for(int j=0;j<closed.length();j++)if("NFO".equals(closed.getString(j))||"NSE_FO".equals(closed.getString(j)))return true;
   }
   return false;
 }
 static JSONObject session(Upstox api)throws Exception{
   JSONObject status=(JSONObject)Intelligence.payload(api,"market_status",Collections.emptyMap());
   LocalDate date=LocalDate.now(Upstox.IST);
   JSONArray timings=(JSONArray)Intelligence.payload(api,"market_timings",Collections.singletonMap("date",date.toString()));
   long now=System.currentTimeMillis(),start=0,end=0;
   for(int i=0;i<timings.length();i++){JSONObject t=timings.getJSONObject(i);if("NFO".equals(t.optString("exchange"))||"NSE_FO".equals(t.optString("exchange"))){start=t.optLong("start_time");end=t.optLong("end_time");break;}}
   boolean open=("NFO".equals(status.optString("exchange"))||"NSE_FO".equals(status.optString("exchange")))&&"NORMAL_OPEN".equals(status.optString("status"))&&regularSession(now,start,end);
   return new JSONObject().put("broker_session_open",open).put("status",status.optString("status")).put("date",date.toString()).put("start",start).put("end",end).put("checked_at",now);
 }
 static void researchContext(JSONObject row,JSONArray articles,int pos,int neg,JSONArray reasons,JSONArray warnings)throws JSONException{
   String side=row.optString("side");
   if(row.optString("key").startsWith("NSE_EQ|")){
    if(articles.length()==0)warnings.put("No recent matched news evidence");
    if(row.optJSONObject("financials")==null||row.optJSONObject("financials").length()==0)warnings.put("Fundamental data missing");
    if(!row.has("corporate_events"))warnings.put("Corporate action research unavailable");
    else if(row.getJSONArray("corporate_events").length()>0)reasons.put("Recent/upcoming corporate action needs review");
    warnings.put("Independent catalyst/earnings and fundamental corroboration not available");
   }
   if(("CE".equals(side)&&neg>0)||("PE".equals(side)&&pos>0))reasons.put("Conflicting headline flag; needs review");
 }
 static void annotate(List<JSONObject> rows,JSONArray news,JSONObject session)throws Exception{
   LocalDate day=LocalDate.now(Upstox.IST);
   JSONObject exchange=NseEvidence.snapshot(day);
   long now=System.currentTimeMillis();
   for(JSONObject row:rows){
     JSONArray articles=new JSONArray();Set<String> titles=new HashSet<>();
     for(int i=0;i<news.length();i++){JSONObject n=news.optJSONObject(i);if(n==null||!row.optString("key").equals(n.optString("key")))continue;
       long t=n.optLong("published_time");String headline=n.optString("heading").trim().toLowerCase(Locale.ROOT);
       if(t>0&&t<=now&&now-t<=72L*3600000&&!headline.isEmpty()&&titles.add(headline))articles.put(n);
     }
     int pos=0,neg=0;for(int j=0;j<articles.length();j++){int flag=ContextMath.flag(articles.getJSONObject(j).optString("heading"));if(flag>0)pos++;if(flag<0)neg++;}
     row.put("recent_news_count",articles.length()).put("news_evidence",articles).put("sentiment",ContextMath.sentiment(pos,neg)).put("positive_flags",pos).put("negative_flags",neg);
     JSONArray reasons=new JSONArray();JSONObject o=row.optJSONObject("option");
     if(!session.optBoolean("broker_session_open")||now-session.optLong("checked_at")>60000)reasons.put("Broker session closed or stale");
     long underlying=0;try{underlying=Research.parseTime(row.getString("timestamp"));}catch(Exception ignored){}
     if(!SignalMath.fresh(underlying,now,60000))reasons.put("Underlying quote stale");
     if(row.optInt("technical_score")<70||!("BREAKOUT OBSERVED".equals(row.optString("setup"))||"PULLBACK CONFIRMED".equals(row.optString("setup"))))reasons.put("Breakout/pullback trigger not confirmed");
     if("FALSE BREAKOUT REJECTED".equals(row.optString("setup")))reasons.put("False breakout rejected by completed candle close");
     double spot=row.optDouble("last"),trigger=row.optDouble("trigger"),invalid=row.optDouble("invalidation");
     String side=row.optString("side");
     if(!Double.isFinite(spot)||!Double.isFinite(trigger)||!Double.isFinite(invalid)||!(("CE".equals(side)&&spot>trigger&&trigger>invalid)||("PE".equals(side)&&spot<trigger&&trigger<invalid)))reasons.put("Underlying structure invalid or conditional");
     if(o==null)reasons.put("No screened option");
     else{
       long ts=0;try{ts=Research.parseTime(o.getString("quote_timestamp"));}catch(Exception ignored){}
       double bid=o.optDouble("bid"),ask=o.optDouble("ask"),stop=o.optDouble("stop_scenario"),spread=SignalMath.spread(bid,ask);
       int lot=o.optInt("lot");
       if(!o.optString("instrument_key").startsWith("NSE_FO|")||lot<=0)reasons.put("Invalid option contract or lot");
       if(!SignalMath.fresh(ts,now,60000))reasons.put("Option quote stale");
       if(!SignalMath.affordable(ask,lot,Intelligence.RESERVE)||!Double.isFinite(spread)||spread>Intelligence.MAX_SPREAD)reasons.put("Capital/spread check failed");
       double risk=(ask-stop)*lot+Intelligence.RESERVE;
       if(!Double.isFinite(risk)||stop<=0||stop>=bid||risk>SignalMath.RISK)reasons.put("Planned risk check failed");
       try{if(!LocalDate.parse(o.getString("expiry")).isAfter(LocalDate.now(Upstox.IST)))reasons.put("Expiry unsuitable");}catch(Exception ex){reasons.put("Expiry unknown");}
     }
     JSONArray warnings=new JSONArray();researchContext(row,articles,pos,neg,reasons,warnings);
     row.put("research_warnings",warnings).put("research_confidence_score",Math.max(0,row.optInt("technical_score")-5*warnings.length()));
     NseEvidence.reasons(exchange,row,reasons,day,now);
     row.put("exchange_evidence",exchange).put("validation_reasons",reasons).put("validation",reasons.length()==0?"PASS":"WATCH ONLY");
   }
 }
}
