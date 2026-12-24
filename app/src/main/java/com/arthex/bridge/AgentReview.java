package com.arthex.bridge;
import org.json.*;
/** Deterministic status of existing research stages. No separate LLM agents or invented evidence. */
final class AgentReview {
 static JSONObject stage(String state,String note)throws JSONException{return new JSONObject().put("state",state).put("note",note);}
 static void annotate(JSONObject r)throws JSONException{
  JSONObject a=new JSONObject();boolean tech=r.has("technical_score"),equity=r.optString("key").startsWith("NSE_EQ|");
  a.put("universe",stage(r.has("screen_quote_ms")?"OBSERVED":"MISSING","Provider instrument master and timestamped quote; not an independent universe certification"));
  a.put("technical",stage(tech?"EVALUATED":"INCOMPLETE",r.optString("setup",r.optString("research_reason","No completed structure"))));
  a.put("gap",stage(r.has("early_gap_state")?"RESEARCH":"MISSING",r.optString("early_gap_state","Opening gap data unavailable")));
  JSONArray calendar=r.optJSONArray("calendar_events");a.put("events",stage(calendar!=null&&calendar.length()>0?"IMPORTED_REVIEW":r.optLong("calendar_imported_ms")>0?"NO_MATCH_IN_IMPORT":"MISSING","Imported board-meeting calendar only; no independently verified future earnings date"));
  JSONObject fin=r.optJSONObject("financials");
  a.put("fundamental",stage(!equity?"NOT_APPLICABLE":fin!=null&&fin.length()>0?"PROVIDER_REPORTED":"MISSING","No forecast inferred from historical results"));
  a.put("news",stage(r.optInt("recent_news_count")>0?"MATCHED":"NO_MATCH_OR_UNAVAILABLE","Provider coverage is bounded; sentiment is not independently corroborated"));
  a.put("options",stage(r.optJSONObject("option")!=null?"SCREENED":"NOT_SCREENED","Screened contract not an executable approval"));
  a.put("validation",stage("PASS".equals(r.optString("validation"))?"EVIDENCE_PASS":"WATCH_OR_REJECT","Fresh entry, full coverage and paper ledger policy still required"));
  r.put("agents",a);
 }
 static JSONObject summary(JSONObject report)throws JSONException{
  JSONObject result=new JSONObject().put("mode","DETERMINISTIC LOCAL STAGES — not an LLM or live market confirmation");
  if(report==null)return result.put("status","NO_SAVED_SNAPSHOT");
  JSONObject counts=new JSONObject();JSONArray rows=report.getJSONArray("rows");int entered=0;
  for(int i=0;i<rows.length();i++){JSONObject r=rows.getJSONObject(i);if(r.optBoolean("paper_entered"))entered++;JSONObject a=r.optJSONObject("agents");if(a==null)continue;
   for(java.util.Iterator<String> k=a.keys();k.hasNext();){String key=k.next(),state=a.getJSONObject(key).getString("state");JSONObject bucket=counts.optJSONObject(key);if(bucket==null){bucket=new JSONObject();counts.put(key,bucket);}bucket.put(state,bucket.optInt(state)+1);}
  }
  return result.put("saved_ms",report.optLong("saved_ms",report.optLong("completed_ms"))).put("universe",report.optInt("universe")).put("rows",rows.length()).put("paper_entries",entered).put("stage_counts",counts);
 }
}
