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
public class ScanRecoveryTest {
 Context c;
 @Before public void setup(){c=RuntimeEnvironment.getApplication();new java.io.File(c.getFilesDir(),"last_scan_v1.json").delete();new PaperSessionStore(c).disarm();}
 @Test public void snapshotPersistsAndFailedScanDoesNotOverwrite()throws Exception{
  JSONObject row=new JSONObject().put("symbol","DEMO").put("exchange_evidence",new JSONObject().put("private_details",true));
  JSONObject report=new JSONObject().put("rows",new JSONArray().put(row)).put("error","");
  assertTrue(new ScanStore(c).save(report,1234));
  JSONObject loaded=new ScanStore(c).load();
  assertTrue(loaded.getBoolean("display_only"));assertEquals(1234,loaded.getLong("saved_ms"));
  assertFalse(loaded.getJSONArray("rows").getJSONObject(0).has("exchange_evidence"));
  assertTrue(row.has("exchange_evidence"));
  assertFalse(new ScanStore(c).save(new JSONObject().put("rows",new JSONArray()),5678));
  assertFalse(new ScanStore(c).save(new JSONObject().put("error","Offline").put("rows",new JSONArray().put(row)),5678));
  assertEquals(1234,new ScanStore(c).load().getLong("saved_ms"));
 }
 @Test public void recoveryRequiresSameDayUserIntent(){
  ZoneId zone=ZoneId.of("Asia/Kolkata");ZonedDateTime now=ZonedDateTime.of(2026,12,14,10,0,0,0,zone);
  PaperSessionStore store=new PaperSessionStore(c);assertFalse(store.shouldResume(now));store.arm(now.toLocalDate());
  assertTrue(new PaperSessionStore(c).shouldResume(now));assertFalse(store.shouldResume(now.plusDays(1)));
  assertFalse(store.shouldResume(now.withHour(15)));store.disarm();assertFalse(store.shouldResume(now));
 }
}
