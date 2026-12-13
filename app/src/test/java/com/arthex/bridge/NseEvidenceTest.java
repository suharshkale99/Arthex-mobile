package com.arthex.bridge;
import org.junit.Test;
import org.json.*;
import java.time.*;
import static org.junit.Assert.*;
public class NseEvidenceTest {
 final LocalDate day=LocalDate.of(2026,12,14);
 JSONObject calendar()throws Exception{
  JSONArray a=new JSONArray();for(String d:new String[]{"26-Jan-2026","03-Mar-2026","03-Apr-2026","02-Oct-2026","25-Dec-2026"})a.put(new JSONObject().put("tradingDate",d));
  return new JSONObject().put("FO",a);
 }
 @Test public void calendarCases()throws Exception{
  assertTrue(NseEvidence.calendarOpen(calendar(),day));
  assertFalse(NseEvidence.calendarOpen(calendar(),day.minusDays(1)));
  assertFalse(NseEvidence.calendarOpen(calendar(),LocalDate.of(2026,12,25)));
  try{NseEvidence.calendarOpen(calendar(),day.plusYears(1));fail();}catch(java.io.IOException expected){}
 }
 @Test public void datedBanCases()throws Exception{
  assertTrue(NseEvidence.parseBan("Date,Symbol\n14-Dec-2026,ABB",day).contains("ABB"));
  assertTrue(NseEvidence.parseBan("SR NO,SYMBOL\n1,ABB",day).contains("ABB"));
  assertTrue(NseEvidence.parseBan("SR NO,SYMBOL\n1,NIL",day).isEmpty());
  assertTrue(NseEvidence.parseBan("Date,Symbol\n14-Dec-2026,NIL",day).isEmpty());
  for(String bad:new String[]{"Date,Symbol\n11-Dec-2026,ABB","Symbol\nABB","Date,Symbol","<html>"}){
   try{NseEvidence.parseBan(bad,day);fail(bad);}catch(Exception expected){}
  }
 }
 @Test public void primaryEvidenceNeverSilentlyPasses()throws Exception{
  long now=System.currentTimeMillis();JSONObject src=new JSONObject().put("day",day.toString()).put("checked_ms",now).put("calendar_verified",true).put("calendar_open",true).put("ban_verified",true).put("banned",new JSONArray().put("ABB")).put("suspensions_verified",true).put("suspended",new JSONArray());
  JSONArray reasons=new JSONArray();NseEvidence.reasons(src,new JSONObject().put("key","NSE_EQ|INE123").put("symbol","ABB"),reasons,day,now);
  assertTrue(reasons.toString().contains("NSE F&O ban"));
  assertEquals(1,reasons.length());
  JSONArray clear=new JSONArray();NseEvidence.reasons(src,new JSONObject().put("key","NSE_EQ|INE456").put("symbol","TCS"),clear,day,now);assertEquals(0,clear.length());
  src.put("suspensions_verified",false);NseEvidence.reasons(src,new JSONObject().put("key","NSE_INDEX|Nifty 50"),clear,day,now);assertTrue(clear.toString().contains("suspended-instrument"));
  src.put("suspensions_verified",true).put("suspended",new JSONArray().put("NSE_FO|123"));JSONArray blocked=new JSONArray();NseEvidence.reasons(src,new JSONObject().put("key","NSE_INDEX|Nifty 50").put("option",new JSONObject().put("instrument_key","NSE_FO|123")),blocked,day,now);assertTrue(blocked.toString().contains("Instrument suspended"));
 }
}
