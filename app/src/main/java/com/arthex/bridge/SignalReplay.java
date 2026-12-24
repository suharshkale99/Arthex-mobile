package com.arthex.bridge;

import java.io.*;
import java.time.*;
import java.util.*;

/** Underlying-only, chronological scanner evaluation; never called option P&L. */
final class SignalReplay {
 static final String HEADER="available_at,bar_close_at,symbol,timeframe,open,high,low,close,volume,source";
 static final int MAX_ROWS=250000,MAX_SYMBOLS=1000;
 static final class Symbol {
  final List<SignalMath.Bar> daily=new ArrayList<>(),intra=new ArrayList<>();
  LocalDate day;long dailyTime,intraTime;String pending;double priorClose;boolean holdout;
 }
 static final class Stats {
  int signals,evaluated,correct;double sum;
  String text(){return "signals "+signals+" | evaluated "+evaluated+" | directional accuracy "+(evaluated==0?"N/A":String.format(Locale.ROOT,"%.1f%%",100.0*correct/evaluated))+" | mean signed next-bar movement "+(evaluated==0?"N/A":String.format(Locale.ROOT,"%.3f%%",sum/evaluated));}
 }
 static String run(Reader input,LocalDate holdoutStart)throws IOException{
  BufferedReader r=new BufferedReader(input);if(!HEADER.equals(HistoricalReplay.boundedLine(r)))throw new IOException("Invalid signal CSV header");
  Map<String,Symbol> symbols=new HashMap<>();Stats training=new Stats(),holdout=new Stats();long previous=0;int rows=0;
  String line;
  while((line=HistoricalReplay.boundedLine(r))!=null){
   if(line.trim().isEmpty())continue;if(++rows>MAX_ROWS||line.length()>4096||Thread.currentThread().isInterrupted())throw new IOException("Replay interrupted or input limit");
   String[] a=line.split(",",-1);
   try{
    if(a.length!=10||a[2].isEmpty()||a[9].isEmpty())throw new IllegalArgumentException();
    long at=OffsetDateTime.parse(a[0]).toInstant().toEpochMilli(),close=OffsetDateTime.parse(a[1]).toInstant().toEpochMilli();
    if(at<previous||close>at)throw new IllegalArgumentException();previous=at;
    LocalDate day=HistoricalReplay.day(at),barDay=HistoricalReplay.day(close);
    SignalMath.Bar bar=new SignalMath.Bar(close,Double.parseDouble(a[4]),Double.parseDouble(a[5]),Double.parseDouble(a[6]),Double.parseDouble(a[7]),Double.parseDouble(a[8]));if(!bar.valid())throw new IllegalArgumentException();
    Symbol s=symbols.computeIfAbsent(a[2],x->new Symbol());if(symbols.size()>MAX_SYMBOLS)throw new IllegalArgumentException();
    if("D".equals(a[3])){
     // Daily bars may only inform later-day setups. Same-day daily rows are admitted only after the market closes.
     if(close<=s.dailyTime||barDay.isAfter(day)||Instant.ofEpochMilli(close).atZone(PaperPolicy.IST).toLocalTime().isBefore(LocalTime.of(15,30)))throw new IllegalArgumentException();
     s.dailyTime=close;s.daily.add(bar);if(s.daily.size()>130)s.daily.remove(0);continue;
    }
    if(!"5m".equals(a[3])||!barDay.equals(day)||close<=s.intraTime||at-close>60000)throw new IllegalArgumentException();
    LocalTime local=Instant.ofEpochMilli(close).atZone(PaperPolicy.IST).toLocalTime();if(local.isBefore(LocalTime.of(9,20))||local.isAfter(LocalTime.of(15,30))||local.getMinute()%5!=0||local.getSecond()!=0)throw new IllegalArgumentException();
    if(!day.equals(s.day)){s.day=day;s.intra.clear();s.pending=null;}
    // Evaluate only a previously emitted signal using the next actual contiguous bar, not the same bar.
    if(s.pending!=null&&close-s.intraTime==300000){
     Stats result=s.holdout?holdout:training;double change=100*(bar.c-s.priorClose)/s.priorClose*("CE".equals(s.pending)?1:-1);
     result.evaluated++;if(change>0)result.correct++;result.sum+=change;
    }
    s.pending=null;s.intraTime=close;s.intra.add(bar);
    if(local.isBefore(LocalTime.of(9,30))||!local.isBefore(LocalTime.of(14,30)))continue;
    List<SignalMath.Bar> daily=new ArrayList<>();for(SignalMath.Bar x:s.daily)if(HistoricalReplay.day(x.time).isBefore(day))daily.add(x);
    SignalMath.Setup a1=SignalMath.setup(daily,s.intra,bar.c,"CE"),a2=SignalMath.setup(daily,s.intra,bar.c,"PE");
    SignalMath.Setup best=eligible(a1)?a1:null;if(eligible(a2)&&(best==null||a2.points>best.points))best=a2;
    if(best!=null){s.pending=best.side;s.priorClose=bar.c;s.holdout=holdoutStart!=null&&!day.isBefore(holdoutStart);(s.holdout?holdout:training).signals++;}
   }catch(RuntimeException e){throw new IOException("Invalid chronological candle row "+rows,e);}
  }
  return "UNDERLYING-ONLY SIGNAL BACKTEST — no option P&L\nImported symbols: "+symbols.size()+" | bars: "+rows+"\n"+(holdoutStart==null?"Evaluation: "+training.text():"Development dates: "+training.text()+"\nHoldout from "+holdoutStart+": "+holdout.text())+"\nFrozen existing CE/PE setup rules, score >= 70; only prior completed daily bars and observed 5-minute candles. Next contiguous bar close measures direction, not executable return. No parameter tuning or point-in-time universe certification. Imported sources are not independently authenticated.";
 }
 static boolean eligible(SignalMath.Setup s){return s!=null&&s.points>=70&&("BREAKOUT OBSERVED".equals(s.state)||"PULLBACK CONFIRMED".equals(s.state));}
}
