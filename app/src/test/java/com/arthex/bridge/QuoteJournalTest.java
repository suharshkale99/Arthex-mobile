package com.arthex.bridge;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
import java.time.*;
public class QuoteJournalTest {
 @Test public void actualQuoteRoundTrip() throws Exception {
  long now=ZonedDateTime.of(2026,12,24,10,30,0,0,PaperPolicy.IST).toInstant().toEpochMilli();
  JSONObject session=new JSONObject().put("broker_session_open",true).put("start",now-4500000).put("end",now+18000000);
  JSONObject q=new JSONObject().put("instrument_token","NSE_FO|TEST").put("timestamp",String.valueOf(now)).put("volume",1000).put("oi",500)
   .put("depth",new JSONObject().put("buy",new JSONArray().put(new JSONObject().put("price",99).put("quantity",50))).put("sell",new JSONArray().put(new JSONObject().put("price",100).put("quantity",50))));
  HistoricalReplay.Quote e=HistoricalReplay.Quote.parse(QuoteJournal.line("NIFTY","NSE_FO|TEST","2027-01-05",50,90,true,q,session,now));
  assertTrue(e.triggered&&e.validated);assertEquals(99,e.bid,0);assertEquals(100,e.ask,0);
  HistoricalReplay.Quote m=HistoricalReplay.Quote.parse(QuoteJournal.line("NIFTY","NSE_FO|TEST","2027-01-05",50,90,false,q,session,now));
  assertFalse(m.triggered);assertFalse(m.validated);
  q.remove("oi");try{QuoteJournal.line("NIFTY","NSE_FO|TEST","2027-01-05",50,90,true,q,session,now);fail("Missing OI");}catch(java.io.IOException expected){}
  q.put("oi",500).put("timestamp",String.valueOf(now+1));try{QuoteJournal.line("NIFTY","NSE_FO|TEST","2027-01-05",50,90,true,q,session,now);fail("Future quote");}catch(java.io.IOException expected){}
 }
}
