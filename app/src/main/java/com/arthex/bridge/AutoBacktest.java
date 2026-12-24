package com.arthex.bridge;

import java.io.IOException;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.json.*;

/** Read-only historical underlying replay. Never calls the paper ledger or order endpoints. */
final class AutoBacktest {
 static final LocalTime OPEN=LocalTime.of(9,15), ENTRY_END=LocalTime.of(14,30);
 static final long MINUTE=60000;
 enum Scope { ALL, INDICES, STOCKS }
 interface Source {
  Map<String,String> universe() throws Exception;
  JSONArray holidays() throws Exception;
  JSONArray timings(LocalDate day) throws Exception;
  JSONArray candles(String key,boolean daily,LocalDate from,LocalDate to) throws Exception;
 }
 static final class Provider implements Source {
  private final Upstox api;
  Provider(Vault v){api=new Upstox(v);}
  private Object get(String route,Map<String,String> args)throws Exception{
   if(Thread.currentThread().isInterrupted())throw new InterruptedException();
   if(PaperService.running)throw new IOException("Stop the active paper session before running historical research");
   return Intelligence.payload(api,route,args);
  }
  public Map<String,String> universe()throws Exception{return Research.universe();}
  public JSONArray holidays()throws Exception{return (JSONArray)get("market_holidays",Collections.emptyMap());}
  public JSONArray timings(LocalDate day)throws Exception{return (JSONArray)get("market_timings",Collections.singletonMap("date",day.toString()));}
  public JSONArray candles(String key,boolean daily,LocalDate from,LocalDate to)throws Exception{
   Map<String,String> args=new HashMap<>();args.put("instrument_key",key);args.put("from_date",from.toString());args.put("to_date",to.toString());
   return ((JSONObject)get(daily?"daily_history":"historical_1m",args)).getJSONArray("candles");
  }
 }
 static final class Stats {
  int covered,signals,evaluated,correct,shadow,missing,checks;double signedMove;
  void add(Stats x){covered+=x.covered;signals+=x.signals;evaluated+=x.evaluated;correct+=x.correct;shadow+=x.shadow;missing+=x.missing;checks+=x.checks;signedMove+=x.signedMove;}
  String accuracy(){return evaluated==0?"N/A":String.format(Locale.ROOT,"%.1f%%",100.0*correct/evaluated);}
  String mean(){return evaluated==0?"N/A":String.format(Locale.ROOT,"%+.3f%%",signedMove/evaluated);}
 }
 static long ms(LocalDate d,LocalTime t){return d.atTime(t).atZone(Upstox.IST).toInstant().toEpochMilli();}
 static void validateRange(LocalDate from,LocalDate to,Instant now){
  LocalDate today=now.atZone(Upstox.IST).toLocalDate();
  if(from.getYear()!=today.getYear()||to.isAfter(today)||from.isAfter(to)||ChronoUnit.DAYS.between(from,to)>27)throw new IllegalArgumentException("Choose up to 28 calendar days, within the current year, ending no later than today");
 }
 static List<SignalMath.Bar> parse(JSONArray data)throws Exception{
  TreeMap<Long,SignalMath.Bar> sorted=new TreeMap<>();
  for(int i=0;i<data.length();i++){JSONArray row=data.getJSONArray(i);long t=OffsetDateTime.parse(row.getString(0)).toInstant().toEpochMilli();SignalMath.Bar b=new SignalMath.Bar(t,row.getDouble(1),row.getDouble(2),row.getDouble(3),row.getDouble(4),row.getDouble(5));if(!b.valid()||sorted.put(t,b)!=null)throw new IOException("Invalid or duplicate historical candle");}
  return new ArrayList<>(sorted.values());
 }
 static LocalDate date(long t){return Instant.ofEpochMilli(t).atZone(Upstox.IST).toLocalDate();}
 static Stats replayDay(LocalDate day,List<SignalMath.Bar> daily,List<SignalMath.Bar> minute)throws Exception{
  Stats s=new Stats();long start=ms(day,OPEN),end=ms(day,ENTRY_END);
  List<SignalMath.Bar> prior=new ArrayList<>();Set<LocalDate> dates=new HashSet<>();
  for(SignalMath.Bar b:daily)if(date(b.time).isBefore(day)){if(!dates.add(date(b.time)))throw new IOException("Duplicate daily date");prior.add(b);}
  if(prior.size()<50){s.missing++;return s;}
  if(prior.size()>130)prior=new ArrayList<>(prior.subList(prior.size()-130,prior.size()));
  TreeMap<Long,SignalMath.Bar> byTime=new TreeMap<>();
  for(SignalMath.Bar b:minute)if(b.time>=start&&b.time<end){if((b.time-start)%MINUTE!=0||byTime.put(b.time,b)!=null)throw new IOException("Invalid minute alignment");}
  // Do not fill absent candles or claim complete coverage from a partial session.
  for(long t=start;t<end;t+=MINUTE)if(!byTime.containsKey(t)){s.missing++;return s;}
  List<SignalMath.Bar> bars=new ArrayList<>(byTime.values());s.covered=1;boolean shadowSeen=false;
  for(long cutoff=ms(day,LocalTime.of(9,30));cutoff<end;cutoff+=10*MINUTE){
   if(Thread.currentThread().isInterrupted())throw new InterruptedException();
   List<SignalMath.Bar> known=new ArrayList<>(byTime.headMap(cutoff,false).values());
   if(known.isEmpty())continue;
   double spot=known.get(known.size()-1).c;
   GapResearch.Result gap=GapResearch.assess(prior,known,start,cutoff);
   if(!shadowSeen&&"SHADOW: RANGE BREAK + PARTICIPATION".equals(gap.state)){s.shadow++;shadowSeen=true;}
   if(cutoff<start+70*MINUTE)continue;
   JSONObject mt;try{mt=Phase23.analyze(prior,known,spot,day,Instant.ofEpochMilli(cutoff));}catch(IOException e){continue;}
   s.checks++;
   if(!"MULTI_TIMEFRAME_CONFIRMATION".equals(mt.optString("verdict")))continue;
   s.signals++;SignalMath.Bar next=byTime.get(cutoff+4*MINUTE);
   if(next!=null){double direction="CE".equals(mt.getString("side"))?1:-1;double move=100*(next.c-spot)/spot*direction;s.evaluated++;if(move>0)s.correct++;s.signedMove+=move;}
  }
  if(s.checks==0){s.covered=0;s.missing++;}
  return s;
 }
 static String run(Source source,LocalDate from,LocalDate to,Scope scope,Instant now,Research.Progress progress)throws Exception{
  validateRange(from,to,now);progress.update("Checking historical session calendar…");
  JSONArray holidays=source.holidays();List<LocalDate> days=new ArrayList<>();List<String> excluded=new ArrayList<>();
  for(LocalDate day=from;!day.isAfter(to);day=day.plusDays(1)){
   if(day.getDayOfWeek()==DayOfWeek.SATURDAY||day.getDayOfWeek()==DayOfWeek.SUNDAY||EvidenceGate.brokerHolidayClosed(holidays,day)){excluded.add(day+" • non-trading day");continue;}
   JSONArray timings;try{timings=source.timings(day);}catch(Exception e){if(e instanceof InterruptedException||Intelligence.terminal(e))throw e;excluded.add(day+" • session unverified");continue;}
   long start=0,end=0;for(int i=0;i<timings.length();i++){JSONObject t=timings.getJSONObject(i);if("NFO".equals(t.optString("exchange"))||"NSE_FO".equals(t.optString("exchange"))){start=t.optLong("start_time");end=t.optLong("end_time");break;}}
   if(start!=ms(day,OPEN)||end<ms(day,LocalTime.of(15,0))||!date(end).equals(day)){excluded.add(day+" • nonstandard or unverified session");continue;}
   if(now.toEpochMilli()<end){excluded.add(day+" • session not yet complete");continue;}
   days.add(day);
  }
  if(days.isEmpty())return "No verified completed regular sessions in range.\n"+String.join("\n",excluded);
  Map<String,String> universe=new TreeMap<>(source.universe());
  universe.entrySet().removeIf(e->scope==Scope.INDICES&&!e.getKey().startsWith("NSE_INDEX|")||scope==Scope.STOCKS&&!e.getKey().startsWith("NSE_EQ|"));
  if(universe.isEmpty()||universe.size()>500)throw new IOException("Requested instrument universe unavailable or exceeds safe bound");
  Map<LocalDate,Stats> perDay=new LinkedHashMap<>();for(LocalDate d:days)perDay.put(d,new Stats());
  List<String> errors=new ArrayList<>();int processed=0;String halt="";
  for(Map.Entry<String,String> entry:universe.entrySet()){
   if(Thread.currentThread().isInterrupted())throw new InterruptedException();
   progress.update("Historical candles "+(processed+1)+"/"+universe.size()+" • "+entry.getValue());
   try{
    List<SignalMath.Bar> daily=parse(source.candles(entry.getKey(),true,from.minusDays(120),to.minusDays(1)));
    List<SignalMath.Bar> minutes=parse(source.candles(entry.getKey(),false,from,to));
    for(LocalDate d:days){Stats s=replayDay(d,daily,minutes);perDay.get(d).add(s);if(s.missing>0&&errors.size()<20)errors.add(entry.getValue()+" "+d+" • incomplete candles or warm-up");}
   }catch(Exception e){
    if(e instanceof InterruptedException)throw e;
    if(errors.size()<20)errors.add(entry.getValue()+" • historical data unavailable");
    if(Intelligence.terminal(e)||(e.getMessage()!=null&&e.getMessage().contains("Stop the active paper session"))){halt="Provider authorization, rate-limit or active-session protection halted retrieval";break;}
   }
   processed++;
  }
  Stats total=new Stats();StringBuilder report=new StringBuilder("UNDERLYING SIGNAL BACKTEST — no option P&L\n").append(from).append(" to ").append(to).append(" IST\nCurrent active F&O universe (not historical membership): ").append(universe.size()).append("\nVerified completed sessions: ").append(days.size()).append("\nInstruments processed: ").append(processed).append("/").append(universe.size()).append("\n");
  for(Map.Entry<LocalDate,Stats> item:perDay.entrySet()){Stats s=item.getValue();total.add(s);report.append("\n").append(item.getKey()).append(" • coverage ").append(s.covered).append("/").append(universe.size()).append("\nTechnical confirmations ").append(s.signals).append(" • evaluated ").append(s.evaluated).append(" • directional accuracy ").append(s.accuracy()).append("\nShadow gap symbol-days ").append(s.shadow).append("\n");}
  int expected=universe.size()*days.size();report.append("\n").append(total.covered==expected&&halt.isEmpty()?"Complete candle coverage for selected current universe":"PARTIAL — missing symbol-days or halted retrieval").append("\nCovered symbol-days: ").append(total.covered).append("/").append(expected).append("\nTechnical checks: ").append(total.checks).append("\nTechnical confirmations: ").append(total.signals).append("\nEvaluated next 5m moves: ").append(total.evaluated).append("\nDirectional accuracy: ").append(total.accuracy()).append("\nMean signed underlying movement: ").append(total.mean()).append("\nShadow gap symbol-days: ").append(total.shadow).append("\n");
  if(!halt.isEmpty())report.append(halt).append("\n");if(!excluded.isEmpty())report.append("\nExcluded dates:\n").append(String.join("\n",excluded));if(!errors.isEmpty())report.append("\n\nCoverage examples (up to 20):\n").append(String.join("\n",errors));
  return report.append("\n\nUses prior completed daily bars and the existing 3/5/10-minute technical evaluator at 10-minute checkpoints. Provider historical candles may be revised; current membership may introduce survivorship bias. Next 5m close is a directional observation, not an executable fill. No historical news, restrictions, option quotes, full risk gate, strategy tuning or option P&L. No paper positions created.").toString();
 }
}
