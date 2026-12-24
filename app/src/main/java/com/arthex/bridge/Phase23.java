package com.arthex.bridge;
import java.time.*;import java.util.*;import org.json.*;
/** Independent 3m/5m/10m confirmation from completed V3 candles. */
final class Phase23{
 static JSONObject analyze(List<SignalMath.Bar>daily,List<SignalMath.Bar> minutes,double spot,LocalDate day,Instant cutoff)throws Exception{
  long start=day.atTime(9,15).atZone(Upstox.IST).toInstant().toEpochMilli();Map<Integer,SignalMath.Setup[]>all=new LinkedHashMap<>();
  for(int tf:new int[]{3,5,10}){
   List<SignalMath.Bar>b=ScanFrames.aggregate(minutes,start,cutoff.toEpochMilli(),tf);
   if(!ScanFrames.contiguous(b,tf,start,cutoff.toEpochMilli(),7))throw new java.io.IOException("Recent contiguous "+tf+"m candles unavailable");
   SignalMath.Setup c=SignalMath.setup(daily,b,spot,"CE"),p=SignalMath.setup(daily,b,spot,"PE");if(c==null||p==null)throw new java.io.IOException("Insufficient "+tf+"m technical data");all.put(tf,new SignalMath.Setup[]{c,p});
  }
  int cs=0,ps=0,cb=0,pb=0;JSONArray frames=new JSONArray();for(Map.Entry<Integer,SignalMath.Setup[]>e:all.entrySet()){SignalMath.Setup c=e.getValue()[0],p=e.getValue()[1];cs+=c.points;ps+=p.points;if(ScanFrames.confirmed(c))cb++;if(ScanFrames.confirmed(p))pb++;frames.put(new JSONObject().put("minutes",e.getKey()).put("CE",pack(c)).put("PE",pack(p)));}
  boolean call=cs>=ps;int score=(call?cs:ps)/3,breaks=call?cb:pb;SignalMath.Setup best=all.get(5)[call?0:1];boolean aligned=true;for(SignalMath.Setup[]v:all.values())if(call?v[0].ema20<=v[0].ema50:v[1].ema20>=v[1].ema50)aligned=false;
  double sup=Double.POSITIVE_INFINITY,res=Double.NEGATIVE_INFINITY,hi=Double.NEGATIVE_INFINITY,lo=Double.POSITIVE_INFINITY;int fromBar=Math.max(0,daily.size()-30);
  for(int i=fromBar;i<daily.size();i++){SignalMath.Bar b=daily.get(i);hi=Math.max(hi,b.h);lo=Math.min(lo,b.l);if(i<2||i+2>=daily.size())continue;boolean pivotL=true,pivotH=true;for(int j=i-2;j<=i+2;j++)if(j!=i){if(daily.get(j).l<b.l)pivotL=false;if(daily.get(j).h>b.h)pivotH=false;}if(pivotL&&b.l<=spot)sup=Math.max(sup,b.l);if(pivotH&&b.h>=spot)res=Math.min(res,b.h);}
  if(!Double.isFinite(sup))sup=lo;if(!Double.isFinite(res))res=hi;double range=hi-lo;if(!(range>0))throw new java.io.IOException("Fibonacci range unavailable");
  double dailyAtr=SignalMath.atr(daily,14),zone=Math.max(dailyAtr*.20,spot*.001);
  double fib382=hi-range*.382,fib50=hi-range*.5,fib618=hi-range*.618;
  double fibDistance=Math.min(Math.abs(spot-fib382),Math.min(Math.abs(spot-fib50),Math.abs(spot-fib618)));
  boolean fibConfluence=fibDistance<=dailyAtr*.35;if(fibConfluence)score=Math.min(100,score+5);
  return new JSONObject().put("timeframes",frames).put("side",call?"CE":"PE").put("score",score).put("aligned",aligned).put("breakout_timeframes",breaks)
   .put("verdict",aligned&&score>=70&&breaks>=2&&ScanFrames.confirmed(best)?"MULTI_TIMEFRAME_CONFIRMATION":"NO_MULTI_TIMEFRAME_CONFIRMATION")
   .put("setup",best.state).put("opening_gap_pct",finite(ScanFrames.openingGap(daily,minutes,start))).put("trigger",best.trigger).put("invalidation",best.invalidation).put("support",sup).put("resistance",res).put("support_zone_low",sup-zone).put("support_zone_high",sup+zone).put("resistance_zone_low",res-zone).put("resistance_zone_high",res+zone)
   .put("fib_382",fib382).put("fib_50",fib50).put("fib_618",fib618).put("fib_confluence",fibConfluence).put("fib_confluence_distance",fibDistance).put("macd_histogram",SignalMath.macdHistogram(daily));
 }
 static Object finite(double x){return Double.isFinite(x)?x:JSONObject.NULL;}
 static JSONObject pack(SignalMath.Setup s)throws Exception{return new JSONObject().put("score",s.points).put("setup",s.state).put("trigger",s.trigger).put("invalidation",s.invalidation).put("ema20",s.ema20).put("ema50",s.ema50).put("rsi",s.rsi).put("atr",s.atr).put("vwap",finite(s.vwap)).put("volume_ratio",finite(s.volumeRatio));}
}
