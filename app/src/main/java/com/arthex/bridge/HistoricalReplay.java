package com.arthex.bridge;

import java.io.*;
import java.time.*;
import java.util.*;

/** Offline quote replay, never a broker order or an assertion that imported data is genuine. */
final class HistoricalReplay {
 static final String HEADER="observed_at,quote_at,session_start,session_end,symbol,contract,expiry,lot,bid,ask,bid_qty,ask_qty,volume,oi,score,triggered,validated,source";
 static final int MAX_ROWS=250000;
 static final class Quote {
  long now, timestamp, start, end; String symbol, contract, source; LocalDate expiry;
  int lot, score; double bid,ask; long bidQty,askQty,volume,oi; boolean triggered,validated;
  static boolean bool(String s){if("true".equals(s))return true;if("false".equals(s))return false;throw new IllegalArgumentException("Invalid boolean");}
  static long time(String s){return OffsetDateTime.parse(s).toInstant().toEpochMilli();}
  static Quote parse(String line){
   String[] a=line.split(",",-1);if(a.length!=18)throw new IllegalArgumentException("Expected 18 CSV columns (unquoted)");
   Quote q=new Quote();q.now=time(a[0]);q.timestamp=time(a[1]);q.start=time(a[2]);q.end=time(a[3]);q.symbol=a[4];q.contract=a[5];q.expiry=LocalDate.parse(a[6]);q.lot=Integer.parseInt(a[7]);q.bid=Double.parseDouble(a[8]);q.ask=Double.parseDouble(a[9]);q.bidQty=Long.parseLong(a[10]);q.askQty=Long.parseLong(a[11]);q.volume=Long.parseLong(a[12]);q.oi=Long.parseLong(a[13]);q.score=Integer.parseInt(a[14]);q.triggered=bool(a[15]);q.validated=bool(a[16]);q.source=a[17];
   if(q.symbol.isEmpty()||!q.contract.startsWith("NSE_FO|")||q.source.isEmpty()||q.lot<=0||q.score<0||q.score>100||q.bidQty<0||q.askQty<0||q.volume<0||q.oi<0||q.timestamp>q.now||q.start>=q.end||!day(q.start).equals(day(q.now))||!day(q.end).equals(day(q.now)))throw new IllegalArgumentException("Invalid evidence record");
   return q;
  }
  boolean executable(){return PaperPolicy.fresh(timestamp,now)&&Double.isFinite(bid)&&bid>0&&bidQty>=lot&&now>=start&&now<end;}
  boolean entryExecutable(){return executable()&&Double.isFinite(ask)&&ask>=bid&&askQty>=lot&&volume>0&&oi>0;}
 }
 static LocalDate day(long now){return Instant.ofEpochMilli(now).atZone(PaperPolicy.IST).toLocalDate();}
 static final class Result {
  int rows, entries, exits,wins,rejections,unresolved; double net, peak,drawdown,grossWins,grossLosses;
  final Set<String> symbols=new TreeSet<>(); final Map<LocalDate,Double> daily=new TreeMap<>();
  String report(){
   StringBuilder b=new StringBuilder("OFFLINE REPLAY — imported evidence, not live or independently authenticated\n");
   b.append("Rows: ").append(rows).append(" | Symbols: ").append(symbols.size()).append("\nEntries: ").append(entries).append(" | Exits: ").append(exits).append(" | Unresolved: ").append(unresolved).append("\nRejected entry records: ").append(rejections);
   b.append(String.format(Locale.ROOT,"\nNet closed P&L: INR %.2f | Realized drawdown: INR %.2f\n",net,drawdown));
   b.append(exits==0?"Win rate: N/A":String.format(Locale.ROOT,"Win rate: %.1f%%",100.0*wins/exits));
   b.append(String.format(Locale.ROOT,"\nExpectancy: %s | Profit factor: %s",exits==0?"N/A":String.format(Locale.ROOT,"INR %.2f",net/exits),grossLosses==0?"N/A (no realized losses)":String.format(Locale.ROOT,"%.2f",grossWins/grossLosses)));
   for(Map.Entry<LocalDate,Double> d:daily.entrySet())b.append(String.format(Locale.ROOT,"\n%s: INR %.2f (%.2f%%)",d.getKey(),d.getValue(),100*d.getValue()/PaperPolicy.CAPITAL));
   return b.append("\nCosts: INR 200 modeled round trip; observed ask/bid fills. No inferred intrabar hits. Missing exits block subsequent entries. Coverage is imported symbols only; full point-in-time universe and source authenticity require independent validation.").toString();
  }
 }
 static final class Position {
  final Quote entry;final PaperPolicy.Plan plan;final long deadline;
  Position(Quote q,double stop,double target){entry=q;plan=new PaperPolicy.Plan(q.ask,q.lot,stop,target);deadline=PaperPolicy.deadline(q.now,q.end);}
 }
 static final class State {
  final Result result=new Result();Position open;LocalDate date;double cash=PaperPolicy.CAPITAL;
  final double stop,target;
  State(){this(PaperPolicy.STOP,PaperPolicy.TARGET);}
  State(double stop,double target){this.stop=stop;this.target=target;}
  void batch(List<Quote> group){
   Quote first=group.get(0);LocalDate d=day(first.now);
   if(!d.equals(date)){date=d;cash=PaperPolicy.CAPITAL;result.daily.putIfAbsent(d,0.0);}
   boolean hadOpen=open!=null;
   if(open!=null){
    for(Quote q:group){
     if(!day(open.entry.now).equals(d)||!q.contract.equals(open.entry.contract)||!q.expiry.equals(open.entry.expiry)||q.lot!=open.entry.lot||q.timestamp<open.entry.now||q.now>=open.entry.end||!Instant.ofEpochMilli(q.now).atZone(PaperPolicy.IST).toLocalTime().isBefore(LocalTime.of(15,0))||!q.executable())continue;
     String reason=PaperPolicy.exitReason(open.plan,q.bid,q.timestamp,q.now,open.deadline);
     if(Arrays.asList("TARGET","STOP_LOSS","TIME_EXIT").contains(reason)){
      double pnl=PaperPolicy.pnl(open.plan,q.bid,PaperPolicy.RESERVE);
      cash+=open.plan.debit+pnl;result.exits++;if(pnl>0){result.wins++;result.grossWins+=pnl;}else if(pnl<0)result.grossLosses-=pnl;
      result.net+=pnl;result.peak=Math.max(result.peak,result.net);result.drawdown=Math.max(result.drawdown,result.peak-result.net);
      result.daily.merge(d,pnl,Double::sum);open=null;break;
     }
    }
   }
   if(hadOpen||open!=null)return; // no re-entry on the same instant
   group.sort(Comparator.comparingInt((Quote q)->q.score).reversed().thenComparing(q->q.contract));
   for(Quote q:group){
    if(!q.validated||!q.triggered||!q.expiry.isAfter(d)||!q.entryExecutable()||!PaperPolicy.entryWindow(q.now,q.start,q.end,true)||!PaperPolicy.reject(q.ask,q.bid,q.lot,cash,q.timestamp,q.now,true,stop,target).isEmpty()){
     result.rejections++;continue;
    }
    open=new Position(q,stop,target);cash-=open.plan.debit;result.entries++;break;
   }
  }
 }
 static String boundedLine(BufferedReader r)throws IOException{
  StringBuilder s=new StringBuilder();int c;
  while((c=r.read())!=-1){if(c=='\n')break;if(c=='\r')continue;if(s.length()>=4096)throw new IOException("CSV line exceeds limit");s.append((char)c);}
  return c==-1&&s.length()==0?null:s.toString();
 }
 static Result run(Reader source)throws IOException{
  State state=new State();read(source,(group)->process(state,group));return finish(state);
 }
 interface Batch {void accept(List<Quote> group);}
 static void process(State state,List<Quote> group){
  for(Quote q:group){state.result.rows++;state.result.symbols.add(q.symbol);}
  state.batch(new ArrayList<>(group));
 }
 static Result finish(State state){if(state.open!=null)state.result.unresolved=1;return state.result;}
 // Fixed research hypotheses only. No automated selection or live policy change.
 static String compare(Reader source,LocalDate holdout)throws IOException{
  if(holdout==null)throw new IllegalArgumentException("Holdout date required");
  double[][] policies={{PaperPolicy.STOP,PaperPolicy.TARGET},{.25,.25},{.20,.30}};
  State[][] states=new State[3][2];
  for(int i=0;i<3;i++)for(int j=0;j<2;j++)states[i][j]=new State(policies[i][0],policies[i][1]);
  final boolean[] selectedOnly={false};
  read(source,group->{for(Quote q:group)if(q.source.equals("Upstox-v2-private-forward-selected-position"))selectedOnly[0]=true;int part=day(group.get(0).now).isBefore(holdout)?0:1;for(State[] pair:states)process(pair[part],group);});
  if(selectedOnly[0])return "Comparison blocked: selected-position forward audit stops sampling when the original position exits. Alternative-policy outcomes would be censored. Use an independent full candidate quote dataset instead.";
  StringBuilder report=new StringBuilder("OFFLINE POLICY COMPARISON — not a strategy recommendation\nHoldout start: "+holdout+"\nEach period starts independently; unresolved entries are reported, not priced synthetically.\n");
  if(states[0][0].result.rows==0||states[0][1].result.rows==0)report.append("WARNING: development or holdout records missing; comparison is inconclusive.\n");
  for(int i=0;i<3;i++){
   report.append(String.format(Locale.ROOT,"\n%s stop %.0f%% / target %.0f%%\n",i==0?"Current policy":"Research hypothesis",policies[i][0]*100,policies[i][1]*100));
   for(int j=0;j<2;j++){Result r=finish(states[i][j]);report.append(String.format(Locale.ROOT,"%s: %d rows, %d closed, %d unresolved, net INR %.2f, drawdown INR %.2f, expectancy %s\n",j==0?"Development":"Holdout",r.rows,r.exits,r.unresolved,r.net,r.drawdown,r.exits==0?"N/A":String.format(Locale.ROOT,"%.2f",r.net/r.exits)));}
  }
  return report.append("\nAll results use the imported candidate stream, observed bid/ask, modeled INR 200 costs and the same capital/risk gates. A holdout is not proof if its results influenced hypothesis selection. No policy is promoted.").toString();
 }
 static void read(Reader source,Batch handle)throws IOException{
  BufferedReader r=new BufferedReader(source);String header=boundedLine(r);if(!HEADER.equals(header))throw new IOException("CSV header mismatch");
  List<Quote> group=new ArrayList<>();long prior=0;Set<String> batchIds=new HashSet<>();String line;int rows=0;
  while((line=boundedLine(r))!=null){
   if(line.trim().isEmpty())continue;if(++rows>MAX_ROWS||line.length()>4096||Thread.currentThread().isInterrupted())throw new IOException("Input limit exceeded");
   Quote q;try{q=Quote.parse(line);}catch(RuntimeException e){throw new IOException("Invalid row "+rows+": "+e.getMessage());}
   if(q.now<prior)throw new IOException("Rows must be ordered by observed_at");
   if(q.now!=prior&&!group.isEmpty()){handle.accept(group);group.clear();batchIds.clear();}
   if(!batchIds.add(q.contract))throw new IOException("Duplicate contract at same observation time");
   group.add(q);prior=q.now;
  }
  if(!group.isEmpty())handle.accept(group);
 }
}
