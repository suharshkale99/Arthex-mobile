package com.arthex.bridge;
import org.json.*;
import java.util.*;
/** Allowlisted local decision metadata. Never copies raw provider fields or free-form text. */
final class RemoteReport {
 static final int MAX_ROWS=400;
 static String one(String s,String... allowed){for(String a:allowed)if(a.equals(s))return a;return "UNKNOWN";}
 static int count(JSONObject o,String k){return Math.max(0,o.optInt(k,0));}
 static JSONObject build(JSONObject scan,JSONObject ledger,boolean active,boolean unresolved,long now)throws JSONException{
  JSONObject out=new JSONObject().put("schema","arthex-research-v1").put("generated_ms",now).put("mode","PAPER_ONLY_REVIEW_NOT_LIVE").put("order_authority",false);
  JSONObject p=new JSONObject().put("closed",count(ledger,"closed")).put("wins",count(ledger,"wins")).put("losses",count(ledger,"losses")).put("open",active).put("unresolved",unresolved);
  for(String k:new String[]{"realized_pnl","cumulative_realized_pnl"}){double v=ledger.optDouble(k,Double.NaN);p.put(k,Double.isFinite(v)?Math.rint(v*100)/100:JSONObject.NULL);}
  out.put("paper",p);
  if(scan==null)return out.put("scan_status","NO_SAVED_SCAN");
  long stamp=scan.optLong("saved_ms",scan.optLong("completed_ms",0));
  if(stamp<=0||stamp>now)return out.put("scan_status","INVALID_SCAN_TIME");
  JSONArray all=scan.optJSONArray("rows");if(all==null)return out.put("scan_status","INVALID_SCAN_ROWS");
  JSONArray decisions=new JSONArray();int skipped=0,entries=0,pass=0,gaps=0;
  for(int i=0;i<all.length();i++){
   JSONObject r=all.optJSONObject(i);if(r==null){skipped++;continue;}
   boolean entered=r.optBoolean("paper_entered");if(entered)entries++;
   String validation="PASS".equals(r.optString("validation"))?"EVIDENCE_PASS":"WATCH_OR_REJECT";if(validation.equals("EVIDENCE_PASS"))pass++;
   String gap=one(r.optString("early_gap_state"),"OPEN UNVERIFIED","FLAT OPEN","OPENING RANGE INCOMPLETE","WATCH OPENING RANGE","SHADOW: RANGE BREAK + PARTICIPATION","SHADOW: RANGE BREAK, VOLUME UNCONFIRMED","WATCH / NO CONFIRMED RANGE BREAK");if(gap.startsWith("SHADOW: RANGE BREAK"))gaps++;
   String sym=r.optString("symbol");if(!sym.matches("[A-Z0-9&._ -]{1,32}")||decisions.length()>=MAX_ROWS){skipped++;continue;}
   JSONObject d=new JSONObject().put("symbol",sym).put("rank",i+1).put("direction",one(r.optString("side"),"CE","PE")).put("validation",validation).put("paper_entered",entered).put("technical_evaluated",r.has("technical_score")).put("option_screened",r.optJSONObject("option")!=null).put("gap_state",gap);
   decisions.put(d);
  }
  JSONObject intel=scan.optJSONObject("intelligence");int universe=count(scan,"universe"),received=count(scan,"received"),technical=intel==null?0:count(intel,"technical_completed");
  return out.put("scan_status","SAVED_OBSERVATION_REVALIDATE").put("scan_saved_ms",stamp).put("scan_age_ms",now-stamp).put("universe",universe).put("quote_coverage",received).put("technical_coverage",technical).put("complete_coverage",universe>0&&received==universe&&technical==universe).put("row_count",all.length()).put("omitted_rows",skipped).put("evidence_pass_count",pass).put("paper_entries",entries).put("shadow_gap_count",gaps).put("decisions",decisions);
 }
}
