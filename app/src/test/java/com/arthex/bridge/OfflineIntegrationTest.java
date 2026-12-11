package com.arthex.bridge;
import java.time.*;
import java.util.*;
import java.io.IOException;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
/** Synthetic fixtures based on public Upstox schemas, not historical prices. */
public class OfflineIntegrationTest {
 static JSONObject wrap(Object data)throws Exception{return new JSONObject().put("ok",true).put("http_status",200).put("provider_response",new JSONObject().put("status","success").put("data",data));}
 static JSONArray bar(String time)throws Exception{return new JSONArray().put(time).put(100).put(103).put(99).put(102).put(1000).put(0);}
 @Test public void payloadSuccessAndFailure()throws Exception{
   JSONArray a=new JSONArray().put(1);assertEquals(1,((JSONArray)Intelligence.unwrap(wrap(a))).length());
   for(int status:new int[]{401,403,429,500}){try{Intelligence.unwrap(new JSONObject().put("ok",false).put("http_status",status));fail("Expected failure");}catch(IOException e){assertTrue(e.getMessage().contains(""+status));}}
   try{Intelligence.unwrap(wrap(JSONObject.NULL));fail("Missing data accepted");}catch(IOException expected){}
 }
 @Test public void closedCandlesAndDuplicateRejection()throws Exception{
   Instant cutoff=Instant.parse("2026-12-11T04:00:00Z");
   JSONArray a=new JSONArray().put(bar("2026-12-11T09:30:00+05:30")).put(bar("2026-12-11T09:20:00+05:30")).put(bar("2026-12-11T09:15:00+05:30")).put(bar("2026-12-10T09:15:00+05:30"));
   List<SignalMath.Bar> b=Intelligence.bars(a,false,cutoff);assertEquals(2,b.size());assertTrue(b.get(0).time<b.get(1).time);
   assertEquals(1,Intelligence.bars(a,true,cutoff).size());
   a.put(bar("2026-12-11T09:20:00+05:30"));try{Intelligence.bars(a,false,cutoff);fail("Duplicate accepted");}catch(IOException expected){}
 }
 @Test public void financialsAndCorporateDates()throws Exception{
   JSONObject f=new JSONObject("{\"type\":\"consolidated\",\"time_period\":\"quarterly\",\"units_in\":\"crore\",\"income_statement\":[{\"category\":\"net_profit\",\"history\":[{\"period\":\"Sep 2026\",\"value\":120},{\"period\":\"Sep 2025\",\"value\":100},{\"period\":\"Dec 2026\",\"value\":999}]}]}");
   JSONObject p=MarketContext.latest(f,LocalDate.of(2026,12,11)).getJSONObject("net_profit");assertEquals(120,p.getDouble("value_crore"),0.001);assertEquals(20,p.getDouble("yoy_pct"),0.001);
   JSONArray a=new JSONArray("[{\"name\":\"Dividend\",\"expiry_date\":\"14 Dec 2026\",\"event_details\":[{\"name\":\"Announcement date\",\"value\":\"10 Dec 2026\"}]},{\"name\":\"Split\",\"expiry_date\":\"15 Dec 2026\",\"event_details\":[{\"name\":\"Announcement date\",\"value\":\"12 Dec 2026\"}]}]");
   assertEquals(1,MarketContext.events(a,LocalDate.of(2026,12,11)).length());
 }
 @Test public void intervalAwareClosedCandles()throws Exception{
   Instant cutoff=Instant.parse("2026-12-11T04:00:00Z");
   JSONArray a=new JSONArray().put(bar("2026-12-11T09:30:00+05:30")).put(bar("2026-12-11T09:20:00+05:30")).put(bar("2026-12-11T09:15:00+05:30"));
   assertEquals(2,Intelligence.bars(a,false,cutoff,3).size());assertEquals(2,Intelligence.bars(a,false,cutoff,5).size());assertEquals(1,Intelligence.bars(a,false,cutoff,10).size());
 }
 @Test public void timestampsAndFailClosed()throws Exception{
   long t=Instant.parse("2026-12-11T04:00:00Z").toEpochMilli();assertEquals(t,Research.parseTime(""+t));assertEquals(t,Research.parseTime("2026-12-11T09:30:00+05:30"));assertEquals(0,Research.parseTime("unknown"));
   JSONObject row=new JSONObject().put("key","NSE_EQ|TEST");EvidenceGate.annotate(Collections.singletonList(row),new JSONArray(),new JSONObject());
   assertEquals("WATCH ONLY",row.getString("validation"));assertTrue(row.getJSONArray("validation_reasons").length()>=5);
 }
}
