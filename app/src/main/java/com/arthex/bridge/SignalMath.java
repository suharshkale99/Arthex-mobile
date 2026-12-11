package com.arthex.bridge;
import java.util.*;
/** Deterministic research features; no trade approval or simulated execution. */
final class SignalMath {
 static final double CASH=20000, RISK=6000;
 static final class Bar {
   final long time; final double o,h,l,c,v;
   Bar(long time,double o,double h,double l,double c,double v){this.time=time;this.o=o;this.h=h;this.l=l;this.c=c;this.v=v;}
   boolean valid(){return time>0&&Double.isFinite(o)&&Double.isFinite(h)&&Double.isFinite(l)&&Double.isFinite(c)&&Double.isFinite(v)&&l>0&&h>=Math.max(o,c)&&l<=Math.min(o,c)&&v>=0;}
 }
 static double ema(List<Bar> b,int n){if(b.size()<n)return Double.NaN;double s=0;for(int i=0;i<n;i++)s+=b.get(i).c;s/=n;for(int i=n;i<b.size();i++)s+=(b.get(i).c-s)*2/(n+1.0);return s;}
 static double rsi(List<Bar> b,int n){if(b.size()<=n)return Double.NaN;double g=0,l=0;for(int i=1;i<b.size();i++){double d=b.get(i).c-b.get(i-1).c;if(i<=n){g+=Math.max(0,d)/n;l+=Math.max(0,-d)/n;}else{g=(g*(n-1)+Math.max(0,d))/n;l=(l*(n-1)+Math.max(0,-d))/n;}}return l==0?(g==0?50:100):100-100/(1+g/l);}
 static double atr(List<Bar> b,int n){if(b.size()<=n)return Double.NaN;double a=0;for(int i=1;i<b.size();i++){Bar x=b.get(i);double tr=Math.max(x.h-x.l,Math.max(Math.abs(x.h-b.get(i-1).c),Math.abs(x.l-b.get(i-1).c)));a=i<=n?a+tr/n:(a*(n-1)+tr)/n;}return a;}
 static double macdHistogram(List<Bar> b){if(b.size()<35)return Double.NaN;double[]m=new double[b.size()];double e12=0,e26=0;for(int i=0;i<b.size();i++){double c=b.get(i).c;if(i==0){e12=c;e26=c;}else{e12+=(c-e12)*2/13.0;e26+=(c-e26)*2/27.0;}m[i]=e12-e26;}double s=m[0];for(int i=1;i<m.length;i++)s+=(m[i]-s)*2/10.0;return m[m.length-1]-s;}
 static double vwap(List<Bar> b){double pv=0,v=0;for(Bar x:b){pv+=(x.h+x.l+x.c)/3*x.v;v+=x.v;}return v>0?pv/v:Double.NaN;}
 static double spread(double bid,double ask){return Double.isFinite(bid)&&Double.isFinite(ask)&&bid>0&&ask>=bid?100*(ask-bid)/((ask+bid)/2):Double.NaN;}
 static boolean affordable(double ask,int lot,double reserve){return Double.isFinite(ask)&&Double.isFinite(reserve)&&ask>0&&lot>0&&reserve>=0&&ask*lot+reserve<=CASH;}
 static boolean fresh(long t,long now,long maxAge){return t>0&&t<=now&&now-t<=maxAge;}
 static final class Setup{
   final String side,state; final double trigger,invalidation,ema20,ema50,rsi,atr,vwap,extension,volumeRatio;final int points;
   Setup(String s,String st,double t,double i,double e,double e50,double r,double a,double v,double ex,double vr,int p){side=s;state=st;trigger=t;invalidation=i;ema20=e;ema50=e50;rsi=r;atr=a;vwap=v;extension=ex;volumeRatio=vr;points=p;}
 }
 // Daily bars must be prior completed sessions; intraday bars must be closed, sorted and same session.
 static Setup setup(List<Bar> daily,List<Bar> intra,double spot,String side){
   if(daily.size()<50||intra.size()<7||!Double.isFinite(spot)||spot<=0||(!"CE".equals(side)&&!"PE".equals(side)))return null;
   double e=ema(daily,20),e50=ema(daily,50),r=rsi(daily,14),a=atr(daily,14),v=vwap(intra);
   if(!Double.isFinite(a)||a<=0)return null;
   int n=intra.size();double hi=0,lo=Double.POSITIVE_INFINITY,vol=0;
   // Establish the range from five completed candles before the breakout/retest pair.
   for(int j=n-7;j<n-2;j++){Bar x=intra.get(j);hi=Math.max(hi,x.h);lo=Math.min(lo,x.l);vol+=x.v;}
   Bar breakout=intra.get(n-2),last=intra.get(n-1);boolean ce="CE".equals(side);double trigger=ce?hi:lo,invalid=ce?lo:hi;
   double ex=(ce?spot-trigger:trigger-spot)/a,vr=vol>0?last.v/(vol/5):Double.NaN;
   boolean trend=ce?e>e50:e<e50;boolean rsiOk=ce?r>=50&&r<=75:r<=50&&r>=25;
   boolean vwapOk=Double.isFinite(v)&&(ce?spot>=v:spot<=v);boolean volume=Double.isFinite(vr)&&vr>=1.2;
   boolean previousBreak=ce?breakout.c>trigger:breakout.c<trigger;
   boolean broke=ce?last.c>trigger&&spot>trigger:last.c<trigger&&spot<trigger;
   boolean pullback=previousBreak&&(ce?last.l<=trigger+a*.20&&last.l>=trigger-a*.35&&last.c>trigger&&last.c>=last.o:last.h>=trigger-a*.20&&last.h<=trigger+a*.35&&last.c<trigger&&last.c<=last.o);
   boolean falseBreak=previousBreak&&!pullback&&(ce?last.c<=trigger:last.c>=trigger);
   boolean near=ex>=-0.25&&ex<=0.35;
   int pts=(trend?25:0)+(rsiOk?15:0)+(vwapOk?15:0)+(volume?20:0)+(near?15:0)+((broke||pullback)?10:0)-(falseBreak?20:0);
   pts=Math.max(0,Math.min(100,pts));
   String state=falseBreak?"FALSE BREAKOUT REJECTED":ex>0.35?"EXTENDED":!trend||!rsiOk||!near?"WEAK":pullback?"PULLBACK CONFIRMED":broke?"BREAKOUT OBSERVED":"NEAR TRIGGER";
   return new Setup(side,state,trigger,invalid,e,e50,r,a,v,ex,vr,pts);
 }
}
