package com.arthex.bridge;
import java.util.*;
/** Completed, session-anchored bars from one observed 1-minute stream. */
final class ScanFrames {
 static List<SignalMath.Bar> aggregate(List<SignalMath.Bar> minutes,long start,long cutoff,int size){
  if(size<=0||start<=0||cutoff<start)throw new IllegalArgumentException("Invalid frame");
  List<SignalMath.Bar> out=new ArrayList<>();Map<Long,SignalMath.Bar> byTime=new HashMap<>();
  for(SignalMath.Bar b:minutes)if(b.valid()&&b.time>=start&&b.time<cutoff&&(b.time-start)%60000==0){
   if(byTime.put(b.time,b)!=null)throw new IllegalArgumentException("Duplicate minute");
  }
  long width=size*60000L;
  for(long t=start;t<=cutoff-width;t+=width){
   SignalMath.Bar first=byTime.get(t);if(first==null)continue;
   double hi=first.h,lo=first.l,vol=0,close=first.c;boolean complete=true;
   for(int i=0;i<size;i++){SignalMath.Bar b=byTime.get(t+i*60000L);if(b==null){complete=false;break;}hi=Math.max(hi,b.h);lo=Math.min(lo,b.l);vol+=b.v;close=b.c;}
   if(complete)out.add(new SignalMath.Bar(t,first.o,hi,lo,close,vol));
  }
  return out;
 }
 static boolean contiguous(List<SignalMath.Bar> bars,int size,long start,long cutoff,int min){
  if(bars.size()<min)return false;
  long width=size*60000L, expected=start+((cutoff-start)/width-1)*width;
  for(int i=bars.size()-1;i>=bars.size()-min;i--,expected-=width)if(bars.get(i).time!=expected)return false;
  return true;
 }
 static boolean confirmed(SignalMath.Setup s){return "BREAKOUT OBSERVED".equals(s.state)||"PULLBACK CONFIRMED".equals(s.state);}
 static double openingGap(List<SignalMath.Bar> daily,List<SignalMath.Bar> minutes,long start){
  if(daily.isEmpty()||minutes.isEmpty()||minutes.get(0).time!=start)return Double.NaN;
  return (minutes.get(0).o/daily.get(daily.size()-1).c-1)*100;
 }
}
