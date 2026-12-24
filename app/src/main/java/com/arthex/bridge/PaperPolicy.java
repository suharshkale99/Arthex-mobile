package com.arthex.bridge;
import java.time.*;
/** Deterministic paper-only policy; no broker order calls. Monetary values in INR. */
final class PaperPolicy {
 static final double CAPITAL=20000,MAX_RISK=6000,STOP=.35,TARGET=.20,RESERVE=200,MAX_SPREAD=3;
 static final ZoneId IST=ZoneId.of("Asia/Kolkata");
 static final long MAX_AGE=60000;
 static boolean fresh(long ts,long now){return ts>0&&ts<=now&&now-ts<=MAX_AGE;}
 static boolean entryWindow(long now,long start,long end,boolean verifiedOpen){
  LocalTime t=Instant.ofEpochMilli(now).atZone(IST).toLocalTime();
  return verifiedOpen&&start>0&&end>start&&now>=start&&now<end-300000&&!t.isBefore(LocalTime.of(9,30))&&t.isBefore(LocalTime.of(14,30));
 }
 static long deadline(long now,long sessionEnd){
  long regular=Instant.ofEpochMilli(now).atZone(IST).toLocalDate().atTime(14,55).atZone(IST).toInstant().toEpochMilli();
  return Math.min(regular,sessionEnd-300000);
 }
 static final class Plan {
  final double ask,stop,target,debit,risk; final int lot;
  Plan(double a,int q){this(a,q,STOP,TARGET);}
  Plan(double a,int q,double stopPct,double targetPct){if(!(stopPct>0&&stopPct<1&&targetPct>0&&targetPct<1))throw new IllegalArgumentException("Invalid research parameters");ask=a;lot=q;stop=a*(1-stopPct);target=a*(1+targetPct);debit=a*q+RESERVE;risk=(a-stop)*q+RESERVE;}
 }
 static String reject(double ask,double bid,int lot,double cash,long ts,long now,boolean approved){
  return reject(ask,bid,lot,cash,ts,now,approved,STOP,TARGET);
 }
 static String reject(double ask,double bid,int lot,double cash,long ts,long now,boolean approved,double stop,double target){
  if(!approved)return "Evidence validator did not approve";
  if(!fresh(ts,now))return "Option quote stale or missing";
  if(!Double.isFinite(ask)||!Double.isFinite(bid)||bid<=0||ask<bid||lot<=0||!Double.isFinite(cash))return "Invalid quote or lot";
  if(100*(ask-bid)/((ask+bid)/2)>MAX_SPREAD)return "Bid-ask spread exceeds 3%";
  Plan p=new Plan(ask,lot,stop,target);
  if(p.debit>Math.min(cash,CAPITAL))return "Insufficient capital for one lot";
  if(p.risk>MAX_RISK||bid<=p.stop)return "Planned stop risk exceeds policy";
  return "";
 }
 static String exitReason(Plan p,double bid,long quoteTime,long now,long deadline){
  if(!fresh(quoteTime,now)||!Double.isFinite(bid)||bid<=0)return now>=deadline?"EXIT_DUE_NO_VALID_QUOTE":"WAITING_FOR_VALID_QUOTE";
  if(now>=deadline)return "TIME_EXIT";
  if(bid<=p.stop)return "STOP_LOSS";
  if(bid>=p.target)return "TARGET";
  return "HOLD";
 }
 static double pnl(Plan p,double exitBid,double actualCosts){
  if(!Double.isFinite(exitBid)||exitBid<=0||!Double.isFinite(actualCosts)||actualCosts<0)throw new IllegalArgumentException("Invalid fill or costs");
  return (exitBid-p.ask)*p.lot-actualCosts;
 }
}

