package com.arthex.bridge;
import android.content.Context;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.json.*;
import java.time.*;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class PaperDatabaseTest {
 Context context;
 final long now=ZonedDateTime.of(2026,12,14,10,0,0,0,PaperPolicy.IST).toInstant().toEpochMilli();
 @Before public void setup(){context=RuntimeEnvironment.getApplication();context.deleteDatabase("paper_positions.db");context.deleteDatabase("paper_audit.db");}
 String enter(PaperLedger l,String id,boolean pass){return l.enter(id,"NSE_FO|123","DEMO CE",200,199,50,now,now,now-3600000,now+19800000,true,pass);}
 @Test public void durablePositionDuplicateAndGap()throws Exception{
  try(PaperLedger l=new PaperLedger(context)){
   assertNotEquals("PAPER_ENTRY",enter(l,"blocked",false));assertNull(l.active());
   assertEquals("PAPER_ENTRY",enter(l,"one",true));assertNotEquals("PAPER_ENTRY",enter(l,"two",true));
  }
  try(PaperLedger l=new PaperLedger(context)){
   assertEquals("one",l.active().getString("id"));
   assertEquals("WAITING_FOR_VALID_QUOTE",l.observe("one","NSE_FO|123",90,now-100000,now+1000,200));
   assertEquals("STOP_LOSS",l.observe("one","NSE_FO|123",100,now+1000,now+1000,200));
   assertNull(l.active());assertNotEquals("PAPER_ENTRY",enter(l,"one",true));
  }
 }
 @Test public void targetAndTimeExit()throws Exception{
  try(PaperLedger l=new PaperLedger(context)){
   assertEquals("PAPER_ENTRY",enter(l,"target",true));
   assertEquals("TARGET",l.observe("target","NSE_FO|123",241,now+1000,now+1000,200));
   assertEquals("PAPER_ENTRY",enter(l,"timed",true));long deadline=l.active().getLong("deadline_ms");
   assertEquals("EXIT_DUE_NO_VALID_QUOTE",l.observe("timed","NSE_FO|123",0,now,deadline,200));
   assertNotNull(l.active());assertEquals("TIME_EXIT",l.observe("timed","NSE_FO|123",200,deadline,deadline,200));
  }
 }
 @Test public void rejectionHistoryIsPersistentAndDeduplicated()throws Exception{
  JSONObject rejected=new JSONObject().put("symbol","DEMO").put("side","CE").put("considered_ms",now).put("validation_reasons",new JSONArray().put("Stale quote"));
  JSONObject accepted=new JSONObject().put("symbol","DEMO2").put("considered_ms",now).put("paper_entered",true);
  JSONObject unconsidered=new JSONObject().put("symbol","DEMO3");
  JSONObject report=new JSONObject().put("started_ms",now-500).put("rows",new JSONArray().put(rejected).put(accepted).put(unconsidered));
  try(PaperAudit a=new PaperAudit(context)){a.record(report);a.record(report);}
  try(PaperAudit a=new PaperAudit(context)){JSONArray h=a.recent(10);assertEquals(1,h.length());assertEquals("DEMO",h.getJSONObject(0).getString("symbol"));assertEquals(now,h.getJSONObject(0).getLong("time"));assertEquals("Stale quote",h.getJSONObject(0).getString("reason"));}
 }
}
