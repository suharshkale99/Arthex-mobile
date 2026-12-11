package com.arthex.bridge;
import java.time.*;
import java.time.format.*;
import java.util.*;
import org.json.*;
/** Provider context enrichment; no inference of verified earnings events or trade approval. */
final class MarketContext {
 static final int PROFILE_LIMIT=60, FINANCIAL_LIMIT=12;
 static final DateTimeFormatter MONTH=DateTimeFormatter.ofPattern("MMM uuuu",Locale.ENGLISH);
 static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("d MMM uuuu",Locale.ENGLISH);
 static boolean stop(Exception e){String m=e.getMessage();return e instanceof InterruptedException||m!=null&&(m.contains("HTTP 429")||m.contains("HTTP 401")||m.contains("HTTP 403"));}
 static JSONObject latest(JSONObject financial,LocalDate day)throws Exception{
   if(!"consolidated".equals(financial.optString("type"))||!"quarterly".equals(financial.optString("time_period"))||!"crore".equals(financial.optString("units_in")))throw new IllegalArgumentException("Unexpected statement type");
   JSONObject out=new JSONObject();JSONArray groups=financial.getJSONArray("income_statement");
   for(int i=0;i<groups.length();i++){JSONObject g=groups.getJSONObject(i);String cat=g.optString("category");
     if(!Arrays.asList("revenue","operating_profit","net_profit").contains(cat))continue;
     JSONArray hist=g.getJSONArray("history");TreeMap<YearMonth,Double> values=new TreeMap<>();
     for(int j=0;j<hist.length();j++){JSONObject h=hist.getJSONObject(j);try{YearMonth month=YearMonth.parse(h.getString("period"),MONTH);double value=h.getDouble("value");if(month.atEndOfMonth().isBefore(day)&&Double.isFinite(value))values.put(month,value);}catch(Exception ignored){}}
     if(values.isEmpty())continue;YearMonth period=values.lastKey();double value=values.get(period);JSONObject m=new JSONObject().put("period",period.toString()).put("value_crore",value);
     Double prev=values.get(period.minusMonths(12));if(prev!=null&&prev>0)m.put("yoy_pct",100*(value-prev)/prev);
     out.put(cat,m);
   }
   return out;
 }
 static JSONArray events(JSONArray raw,LocalDate day)throws Exception{
   JSONArray out=new JSONArray();
   for(int i=0;i<raw.length();i++){JSONObject e=raw.getJSONObject(i);try{
     LocalDate date=LocalDate.parse(e.getString("expiry_date"),DATE);if(date.isBefore(day.minusDays(3))||date.isAfter(day.plusDays(7)))continue;
     JSONArray details=e.optJSONArray("event_details");LocalDate announced=null;
     if(details!=null)for(int j=0;j<details.length();j++){JSONObject d=details.getJSONObject(j);if("Announcement date".equalsIgnoreCase(d.optString("name")))announced=LocalDate.parse(d.getString("value"),DATE);}
     if(announced==null||announced.isAfter(day))continue;
     out.put(new JSONObject().put("type",e.optString("name")).put("date",date.toString()).put("announcement_date",announced.toString()).put("source","Upstox corporate actions; not independently verified"));
   }catch(Exception ignored){}}
   return out;
 }
 static JSONObject enrich(Upstox api,List<JSONObject> rows,Research.Progress p)throws Exception{
   int profiles=0,financials=0,actions=0,attempts=0,detailAttempts=0;boolean halted=false;
   long deadline=android.os.SystemClock.elapsedRealtime()+120000;
   Map<String,List<Double>> sectors=new HashMap<>();
   List<JSONObject> equities=new ArrayList<>();for(JSONObject row:rows)if(row.optString("key").startsWith("NSE_EQ|"))equities.add(row);
   for(JSONObject row:equities){
     if(Thread.currentThread().isInterrupted())throw new InterruptedException();
     if(halted||attempts>=PROFILE_LIMIT||android.os.SystemClock.elapsedRealtime()>=deadline)break;
     attempts++;String key=row.getString("key");p.update("Company context "+attempts+" • "+row.optString("symbol"));
     Map<String,String> args=Collections.singletonMap("instrument_key",key);
     try{
       JSONObject prof=(JSONObject)Intelligence.payload(api,"company_profile",args);String sector=prof.optString("sector").trim();
       if(!sector.isEmpty()&&!"null".equalsIgnoreCase(sector)){row.put("sector",sector).put("profile_source",Routes.BASE+Routes.path("company_profile",args));profiles++;double pct=row.optDouble("pct");if(Double.isFinite(pct))sectors.computeIfAbsent(sector,z->new ArrayList<>()).add(pct);}
     }catch(Exception e){row.put("profile_status","Unavailable");if(stop(e)){if(e instanceof InterruptedException)throw e;halted=true;}}
     if(halted||!row.has("technical_score")||detailAttempts>=FINANCIAL_LIMIT||android.os.SystemClock.elapsedRealtime()>=deadline)continue;
     detailAttempts++;
     try{
       JSONObject fin=latest((JSONObject)Intelligence.payload(api,"income_statement",args),LocalDate.now(Upstox.IST));
       row.put("financials",fin).put("financial_source",Routes.BASE+Routes.path("income_statement",args));if(fin.length()>0)financials++;
     }catch(Exception e){row.put("financial_status","Unavailable");if(stop(e)){if(e instanceof InterruptedException)throw e;halted=true;}}
     if(halted||android.os.SystemClock.elapsedRealtime()>=deadline)continue;
     try{
       JSONArray ev=events((JSONArray)Intelligence.payload(api,"corporate_actions",args),LocalDate.now(Upstox.IST));
       row.put("corporate_events",ev).put("event_source",Routes.BASE+Routes.path("corporate_actions",args));actions++;
     }catch(Exception e){row.put("event_status","Unavailable");if(stop(e)){if(e instanceof InterruptedException)throw e;halted=true;}}
   }
   for(JSONObject row:rows){List<Double> peers=sectors.get(row.optString("sector"));if(peers==null)continue;double median=ContextMath.median(peers);row.put("sector_sample",peers.size());if(Double.isFinite(median))row.put("sector_median_pct",median).put("relative_sector_pct",row.getDouble("pct")-median);}
   return new JSONObject().put("profiles",profiles).put("profile_attempts",attempts).put("financials",financials).put("corporate_action_responses",actions).put("halted",halted).put("scope","At most 60 equity profiles and 12 financial/corporate action requests each; sector median of sampled F&O names, not exchange sector index").put("note","Historical reported financials only; no verified future earnings date or forecast");
 }
}
