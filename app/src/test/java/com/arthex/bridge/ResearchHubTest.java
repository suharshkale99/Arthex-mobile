package com.arthex.bridge;
import android.content.Context;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import java.time.*;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
public class ResearchHubTest {
 static JSONObject scan(long ts,double price,String reason)throws Exception{
  return new JSONObject().put("completed_ms",ts+1).put("universe",1).put("rows",new JSONArray().put(new JSONObject().put("symbol","TEST").put("screen_quote_ms",ts).put("screen_quote_px",price).put("research_reason",reason)));
 }
 @Test public void missedMoverIsObservedAndKeepsPriorReason()throws Exception{
  Context c=RuntimeEnvironment.getApplication();c.deleteDatabase("opportunity_audit.db");
  long t=LocalDate.of(2026,12,24).atTime(10,30).atZone(PaperPolicy.IST).toInstant().toEpochMilli();
  try(OpportunityAudit a=new OpportunityAudit(c)){
   a.record(scan(t,100,"First prior reason"));a.record(scan(t+600000,110,"Later reason"));
   String r=a.report();assertTrue(r.contains("+10.00%"));assertTrue(r.contains("First prior reason"));assertFalse(r.contains("Later reason"));
   a.record(scan(t+86400000,130,"Next date"));assertFalse(a.report().contains("18.18%"));
  }finally{c.deleteDatabase("opportunity_audit.db");}
 }
 @Test public void agentReviewDoesNotInventApproval()throws Exception{
  JSONObject row=new JSONObject().put("symbol","TEST").put("key","NSE_EQ|TEST");AgentReview.annotate(row);
  JSONObject result=AgentReview.summary(new JSONObject().put("universe",1).put("rows",new JSONArray().put(row)));
  assertEquals(1,result.getJSONObject("stage_counts").getJSONObject("validation").getInt("WATCH_OR_REJECT"));assertEquals(0,result.getInt("paper_entries"));
 }
}
