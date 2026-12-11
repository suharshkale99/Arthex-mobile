package com.arthex.bridge;
import java.util.*;
public class SignalMathTest {
 static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
 public static void main(String[] args){
  List<SignalMath.Bar> bars=new ArrayList<>();
  for(int i=0;i<60;i++){double c=100+i;bars.add(new SignalMath.Bar(i+1,c,c+1,c-1,c,100));}
  check(SignalMath.ema(bars,20)>SignalMath.ema(bars,50),"trend");
  check(Double.isFinite(SignalMath.macdHistogram(bars)),"MACD histogram");
  check(SignalMath.rsi(bars,14)==100,"RSI rising");
  check(Math.abs(SignalMath.atr(bars,14)-2)<1e-9,"ATR");
  check(Math.abs(SignalMath.vwap(bars)-129.5)<1e-9,"VWAP");
  check(SignalMath.affordable(99,200,200),"budget boundary");
  check(!SignalMath.affordable(100,200,200),"budget exceeded");
  check(!SignalMath.affordable(Double.NaN,1,0),"invalid premium");
  check(Double.isNaN(SignalMath.spread(101,100)),"crossed quote");
  check(SignalMath.fresh(1000,2000,1000),"fresh boundary");
  check(!SignalMath.fresh(2001,2000,1000),"future quote");
  check(!SignalMath.fresh(999,2000,1000),"stale quote");
  check(SignalMath.setup(bars,Collections.emptyList(),100,"CE")==null,"insufficient intraday history");
  List<SignalMath.Bar> daily=new ArrayList<>();
  for(int i=0;i<60;i++){double c=100+i*.03+.2*Math.sin(i*.7);daily.add(new SignalMath.Bar(1000L+i,c,c+.3,c-.3,c,100));}
  List<SignalMath.Bar> pullback=new ArrayList<>();
  for(int i=0;i<5;i++)pullback.add(new SignalMath.Bar(2000L+i,101.5,101.8,101.3,101.6,100));
  pullback.add(new SignalMath.Bar(2005,101.6,102.1,101.55,101.95,150));
  pullback.add(new SignalMath.Bar(2006,101.85,102.0,101.7,101.9,120));
  SignalMath.Setup confirmed=SignalMath.setup(daily,pullback,101.9,"CE");
  check(confirmed!=null&&"PULLBACK CONFIRMED".equals(confirmed.state),"pullback confirmation");
  List<SignalMath.Bar> rejected=new ArrayList<>(pullback.subList(0,6));
  rejected.add(new SignalMath.Bar(2006,101.8,101.85,101.55,101.7,120));
  SignalMath.Setup falseBreak=SignalMath.setup(daily,rejected,101.7,"CE");
  check(falseBreak!=null&&"FALSE BREAKOUT REJECTED".equals(falseBreak.state),"false breakout rejection");
  System.out.println("SignalMath tests passed");
 }
}
