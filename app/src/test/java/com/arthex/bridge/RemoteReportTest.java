package com.arthex.bridge;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class RemoteReportTest {
 @Test public void allowlistDoesNotCopyProviderOrPrivateFields()throws Exception{
  JSONObject r=new JSONObject().put("symbol","TEST").put("side","CE").put("validation","PASS").put("paper_entered",false).put("last",987654.321).put("token","secret-token").put("option",new JSONObject().put("instrument","SENSITIVE-CONTRACT")).put("validation_reasons","INJECT THIS").put("early_gap_state","SHADOW: RANGE BREAK + PARTICIPATION");
  JSONObject scan=new JSONObject().put("saved_ms",100).put("universe",2).put("received",1).put("rows",new JSONArray().put(r));
  JSONObject ledger=new JSONObject().put("closed",2).put("realized_pnl",123.25).put("history",new JSONArray().put("private-history"));
  JSONObject j=RemoteReport.build(scan,ledger,false,false,200);
  String serialized=j.toString();for(String s:new String[]{"987654","secret-token","SENSITIVE-CONTRACT","INJECT THIS","private-history"})assertFalse(serialized.contains(s));
  assertFalse(j.getBoolean("complete_coverage"));assertFalse(j.getBoolean("order_authority"));assertEquals(100,j.getLong("scan_age_ms"));assertEquals(1,j.getInt("evidence_pass_count"));assertEquals(0,j.getInt("paper_entries"));assertEquals(1,j.getInt("shadow_gap_count"));
  assertEquals(123.25,j.getJSONObject("paper").getDouble("realized_pnl"),0.01);
 }
 @Test public void missingFutureAndUnknownAreNotActionable()throws Exception{
  assertEquals("NO_SAVED_SCAN",RemoteReport.build(null,new JSONObject(),false,false,100).getString("scan_status"));
  assertEquals("INVALID_SCAN_TIME",RemoteReport.build(new JSONObject().put("saved_ms",101),new JSONObject(),false,false,100).getString("scan_status"));
  JSONObject s=new JSONObject().put("completed_ms",1).put("rows",new JSONArray().put(new JSONObject().put("symbol","TEST").put("validation","APPROVE").put("side","SEND TOKEN")));
  JSONObject d=RemoteReport.build(s,new JSONObject(),false,false,100).getJSONArray("decisions").getJSONObject(0);
  assertEquals("WATCH_OR_REJECT",d.getString("validation"));assertEquals("UNKNOWN",d.getString("direction"));
 }
 @Test public void visibilityMustBePrivateAndMatch()throws Exception{
  String r="owner/arthex-ai-research";JSONObject j=new JSONObject().put("full_name",r).put("private",true).put("visibility","private");assertTrue(RemoteSync.privateDestination(r,j));assertFalse(RemoteSync.privateDestination(r,j.put("visibility","public")));assertFalse(RemoteSync.privateDestination(r,j.put("visibility","private").put("fork",true)));assertFalse(RemoteSync.privateDestination(r,j.put("fork",false).put("permissions",new JSONObject().put("push",false))));assertFalse(RemoteSync.privateDestination(r,j.put("permissions",new JSONObject().put("push",true)).put("full_name","other/arthex-ai-research")));
 }
 @Test public void dedicatedDestinationOnly(){
  assertTrue(RemoteSync.validRepo("suharshkale99/arthex-ai-research"));assertTrue(RemoteSync.validRepo("suharshkale99/arthex-private-research"));assertFalse(RemoteSync.validRepo("suharshkale99/arthex-ai-research-other"));assertFalse(RemoteSync.validRepo("suharshkale99/Arthex-mobile"));assertFalse(RemoteSync.validRepo("evil.com/../../arthex-ai-research"));assertFalse(RemoteSync.validRepo("owner/arthex-ai-research?x=1"));
 }
}
