package com.arthex.bridge;
import java.util.*;
/** Early opening-range research only; never an entry validator. */
final class GapResearch {
 static final class Result{final double pct,high,low;final String state,side;Result(double p,double h,double l,String s,String d){pct=p;high=h;low=l;state=s;side=d;}}
 static Result assess(List<SignalMath.Bar> daily,List<SignalMath.Bar> minutes,long start,long cutoff){
  double pct=ScanFrames.openingGap(daily,minutes,start);if(!Double.isFinite(pct))return new Result(pct,Double.NaN,Double.NaN,"OPEN UNVERIFIED","");
  String side=pct>0?"CE":pct<0?"PE":"";
  if(side.isEmpty())return new Result(pct,Double.NaN,Double.NaN,"FLAT OPEN","");
  List<SignalMath.Bar> b=ScanFrames.aggregate(minutes,start,cutoff,5);
  if(b.size()<3||b.get(0).time!=start||b.get(1).time!=start+300000||b.get(2).time!=start+600000)return new Result(pct,Double.NaN,Double.NaN,"OPENING RANGE INCOMPLETE",side);
  double hi=Math.max(b.get(0).h,Math.max(b.get(1).h,b.get(2).h)),lo=Math.min(b.get(0).l,Math.min(b.get(1).l,b.get(2).l));
  if(b.size()<4||!ScanFrames.contiguous(b,5,start,cutoff,2))return new Result(pct,hi,lo,"WATCH OPENING RANGE",side);
  SignalMath.Bar last=b.get(b.size()-1);boolean ce="CE".equals(side),broke=ce?last.c>hi:last.c<lo;
  double base=(b.get(0).v+b.get(1).v+b.get(2).v)/3;
  String state=broke&&base>0&&last.v>=base?"SHADOW: RANGE BREAK + PARTICIPATION":broke?"SHADOW: RANGE BREAK, VOLUME UNCONFIRMED":"WATCH / NO CONFIRMED RANGE BREAK";
  return new Result(pct,hi,lo,state,side);
 }
}
