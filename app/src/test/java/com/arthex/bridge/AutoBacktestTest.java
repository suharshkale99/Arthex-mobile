package com.arthex.bridge;
import java.time.*;
import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class AutoBacktestTest {
 @Test public void rejectsFutureAndExcessiveDates(){
  Instant now=Instant.parse("2026-12-24T12:00:00Z");
  AutoBacktest.validateRange(LocalDate.of(2026,12,21),LocalDate.of(2026,12,24),now);
  for(LocalDate end:new LocalDate[]{LocalDate.of(2026,12,25),LocalDate.of(2026,11,30)})try{AutoBacktest.validateRange(LocalDate.of(2026,12,1),end,now);fail("invalid range accepted");}catch(IllegalArgumentException expected){}
 }
 @Test public void localRouteKeepsBridgeIntervalsRestricted(){
  Map<String,String> args=Map.of("instrument_key","NSE_INDEX|Nifty 50","from_date","2026-12-21","to_date","2026-12-24","interval","1");
  assertTrue(Routes.path("historical_1m",args).contains("/minutes/1/"));
  try{Routes.path("historical_minutes",args);fail("Bridge interval expanded");}catch(IllegalArgumentException expected){}
 }
 @Test public void completeDayUsesExistingTechnicalEvaluator()throws Exception{
  LocalDate day=LocalDate.of(2026,12,24);List<SignalMath.Bar> daily=new ArrayList<>(),mins=new ArrayList<>();
  for(int i=60;i>=1;i--){double v=100+(60-i)*.1;daily.add(new SignalMath.Bar(AutoBacktest.ms(day.minusDays(i),LocalTime.MIDNIGHT),v,v+1,v-1,v,1000));}
  long start=AutoBacktest.ms(day,AutoBacktest.OPEN),end=AutoBacktest.ms(day,AutoBacktest.ENTRY_END);
  for(long t=start;t<end;t+=60000){double v=110+(t-start)/60000000.0;mins.add(new SignalMath.Bar(t,v,v+1,v-1,v,1000));}
  AutoBacktest.Stats result=AutoBacktest.replayDay(day,daily,mins);assertEquals(1,result.covered);assertTrue(result.checks>0);assertTrue(result.evaluated<=result.signals);
 }
 @Test public void missingMinuteIsNotReconstructed()throws Exception{
  LocalDate day=LocalDate.of(2026,12,24);List<SignalMath.Bar> daily=new ArrayList<>(),mins=new ArrayList<>();
  for(int i=60;i>=1;i--){double v=100+(60-i)*.1;daily.add(new SignalMath.Bar(AutoBacktest.ms(day.minusDays(i),LocalTime.MIDNIGHT),v,v+1,v-1,v,1000));}
  long s=AutoBacktest.ms(day,AutoBacktest.OPEN),e=AutoBacktest.ms(day,AutoBacktest.ENTRY_END);
  for(long t=s;t<e;t+=60000)if(t!=s+60000)mins.add(new SignalMath.Bar(t,110,111,109,110,1000));
  AutoBacktest.Stats result=AutoBacktest.replayDay(day,daily,mins);assertEquals(0,result.covered);assertEquals(0,result.signals);assertEquals(1,result.missing);
 }
 @Test public void verifiedHolidayAndFutureSessionAreExcluded()throws Exception{
  LocalDate day=LocalDate.of(2026,12,24);
  AutoBacktest.Source source=new AutoBacktest.Source(){
   public Map<String,String> universe(){throw new AssertionError("Must not fetch universe for incomplete session");}
   public JSONArray holidays(){return new JSONArray();}
   public JSONArray timings(LocalDate d)throws Exception{return new JSONArray().put(new JSONObject().put("exchange","NFO").put("start_time",AutoBacktest.ms(d,AutoBacktest.OPEN)).put("end_time",AutoBacktest.ms(d,LocalTime.of(15,45))));}
   public JSONArray candles(String k,boolean daily,LocalDate from,LocalDate to){throw new AssertionError("No candle fetch");}
  };
  String output=AutoBacktest.run(source,day,day,AutoBacktest.Scope.ALL,day.atTime(12,0).atZone(ZoneId.of("Asia/Kolkata")).toInstant(),x->{});
  assertTrue(output.contains("session not yet complete"));
 }
}
