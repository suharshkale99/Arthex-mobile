package com.arthex.bridge;
import java.util.*;
public class ScanFramesSmoke {
 static void check(boolean v,String msg){if(!v)throw new AssertionError(msg);}
 public static void main(String[] args){
  long start=1800000000000L;List<SignalMath.Bar> bars=new ArrayList<>();
  for(int i=0;i<72;i++)bars.add(new SignalMath.Bar(start+i*60000,100+i,102+i,99+i,101+i,10));
  List<SignalMath.Bar> ten=ScanFrames.aggregate(bars,start,start+71*60000,10);
  check(ten.size()==7,"exclude incomplete block");
  check(ten.get(0).o==100&&ten.get(0).c==110&&ten.get(0).h==111&&ten.get(0).l==99&&ten.get(0).v==100,"aggregate OHLCV");
  check(ScanFrames.contiguous(ten,10,start,start+71*60000,7),"seven complete blocks");
  List<SignalMath.Bar> missing=new ArrayList<>(bars);missing.remove(32);
  check(!ScanFrames.contiguous(ScanFrames.aggregate(missing,start,start+71*60000,10),10,start,start+71*60000,7),"missing minute invalidates frame");
  check(ScanFrames.aggregate(bars,start,start+2*60000,3).isEmpty(),"no future minute");
  check(!PaperPolicy.fresh(start+1,start),"future quote rejected");
  SignalMath.Bar prior=new SignalMath.Bar(start-86400000,98,100,95,98,50);
  check(Math.abs(ScanFrames.openingGap(List.of(prior),bars,start)-2.0408163265)<1e-6,"opening gap");
  check(Double.isNaN(ScanFrames.openingGap(List.of(prior),bars.subList(1,bars.size()),start)),"no invented open");
  System.out.println("8 scanner checks passed");
 }
}
