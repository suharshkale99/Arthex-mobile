package com.arthex.bridge;

import java.time.*;
import java.util.*;
import org.json.*;

/** Deterministic, offline technical analysis. Never emits an executable order. */
final class TechnicalAnalysis {
    private TechnicalAnalysis() {}
    static final class Candle {
        final long time; final double open, high, low, close, volume, oi;
        Candle(long time,double open,double high,double low,double close,double volume,double oi) {
            if(time<=0 || !finite(open,high,low,close,volume,oi) || low<=0 || high<low || open<=0 || close<=0 || volume<0 || oi<0)
                throw new IllegalArgumentException("Invalid candle");
            this.time=time;this.open=open;this.high=high;this.low=low;this.close=close;this.volume=volume;this.oi=oi;
        }
    }
    static boolean finite(double... v){for(double x:v)if(!Double.isFinite(x))return false;return true;}
    static List<Candle> parse(JSONObject response) throws Exception {
        JSONObject data=response.getJSONObject("provider_response").getJSONObject("data");
        JSONArray a=data.getJSONArray("candles"); List<Candle> out=new ArrayList<>();
        for(int i=0;i<a.length();i++){
            JSONArray x=a.getJSONArray(i); if(x.length()<6)continue;
            long t=OffsetDateTime.parse(x.getString(0)).toInstant().toEpochMilli();
            out.add(new Candle(t,x.getDouble(1),x.getDouble(2),x.getDouble(3),x.getDouble(4),x.getDouble(5),x.length()>6?x.optDouble(6,0):0));
        }
        out.sort(Comparator.comparingLong(c->c.time));
        List<Candle> unique=new ArrayList<>();long last=0;
        for(Candle c:out)if(c.time>last){unique.add(c);last=c.time;}
        return unique;
    }
    static List<Candle> aggregate(List<Candle> src,int minutes) {
        if(minutes<1||minutes>60)throw new IllegalArgumentException("Invalid timeframe");
        TreeMap<Long,List<Candle>> buckets=new TreeMap<>();
        long width=minutes*60_000L;
        for(Candle c:src)buckets.computeIfAbsent(Math.floorDiv(c.time,width)*width,k->new ArrayList<>()).add(c);
        List<Candle> out=new ArrayList<>();
        for(Map.Entry<Long,List<Candle>> e:buckets.entrySet()){
            List<Candle> b=e.getValue();b.sort(Comparator.comparingLong(c->c.time));
            Candle first=b.get(0),last=b.get(b.size()-1);double hi=0,lo=Double.MAX_VALUE,vol=0,oi=last.oi;
            for(Candle c:b){hi=Math.max(hi,c.high);lo=Math.min(lo,c.low);vol+=c.volume;if(c.oi>0)oi=c.oi;}
            out.add(new Candle(e.getKey(),first.open,hi,lo,last.close,vol,oi));
        }
        return out;
    }
    static double ema(List<Candle> c,int period) {
        if(c.size()<period)return Double.NaN;
        double k=2.0/(period+1),v=0;int start=c.size()-period;
        for(int i=start;i<c.size();i++)v+=(c.get(i).close/period);
        for(int i=start+1;i<c.size();i++)v=c.get(i).close*k+v*(1-k);
        return v;
    }
    static double rsi(List<Candle> c,int period) {
        if(c.size()<=period)return Double.NaN;
        double gain=0,loss=0;
        for(int i=1;i<=period;i++){double d=c.get(i).close-c.get(i-1).close;if(d>0)gain+=d;else loss-=d;}
        gain/=period;loss/=period;
        for(int i=period+1;i<c.size();i++){double d=c.get(i).close-c.get(i-1).close;gain=(gain*(period-1)+Math.max(0,d))/period;loss=(loss*(period-1)+Math.max(0,-d))/period;}
        if(loss==0)return gain==0?50:100;
        return 100-(100/(1+gain/loss));
    }
    static double atr(List<Candle> c,int period) {
        if(c.size()<=period)return Double.NaN;double sum=0;
        for(int i=c.size()-period;i<c.size();i++){Candle x=c.get(i),p=c.get(i-1);sum+=Math.max(x.high-x.low,Math.max(Math.abs(x.high-p.close),Math.abs(x.low-p.close)));}
        return sum/period;
    }
    static double vwap(List<Candle> c) {
        double pv=0,v=0;for(Candle x:c){double typical=(x.high+x.low+x.close)/3;pv+=typical*x.volume;v+=x.volume;}
        return v>0?pv/v:Double.NaN;
    }
    static double volumeRatio(List<Candle> c,int period) {
        if(c.size()<=period)return Double.NaN;double avg=0;for(int i=c.size()-period-1;i<c.size()-1;i++)avg+=c.get(i).volume;
        avg/=period;return avg>0?c.get(c.size()-1).volume/avg:Double.NaN;
    }
    static double[] levels(List<Candle> c,int lookback) {
        int from=Math.max(0,c.size()-lookback);double hi=0,lo=Double.MAX_VALUE;
        for(int i=from;i<c.size();i++){hi=Math.max(hi,c.get(i).high);lo=Math.min(lo,c.get(i).low);}
        return new double[]{lo,hi};
    }
    static JSONObject analyse(List<Candle> oneMinute) throws JSONException {
        if(oneMinute==null||oneMinute.size()<60)throw new IllegalArgumentException("At least 60 one-minute candles required");
        List<Candle> m3=aggregate(oneMinute,3),m5=aggregate(oneMinute,5),m10=aggregate(oneMinute,10);
        if(m3.size()<20||m5.size()<20||m10.size()<20)throw new IllegalArgumentException("Insufficient completed timeframe history");
        double price=oneMinute.get(oneMinute.size()-1).close;
        double e9=ema(m5,9),e21=ema(m5,21),e50=ema(m5,50);
        double rsi=rsi(m5,14),atr=atr(m5,14),vw=vwap(oneMinute),vr=volumeRatio(m5,20);
        double[] sr=levels(m5,48);
        double swingHigh=sr[1],swingLow=sr[0],range=swingHigh-swingLow;
        double fib382=swingHigh-range*.382,fib500=swingHigh-range*.5,fib618=swingHigh-range*.618;
        boolean up3=ema(m3,9)>ema(m3,21),up5=e9>e21,up10=ema(m10,9)>ema(m10,21);
        boolean down3=ema(m3,9)<ema(m3,21),down5=e9<e21,down10=ema(m10,9)<ema(m10,21);
        int score=0;if(up3&&up5&&up10)score+=25;if(down3&&down5&&down10)score+=25;
        if(Double.isFinite(vw)&&((up5&&price>vw)||(down5&&price<vw)))score+=15;
        if(Double.isFinite(rsi)&&((up5&&rsi>=50&&rsi<=72)||(down5&&rsi>=28&&rsi<=50)))score+=15;
        if(Double.isFinite(vr)&&vr>=1.5)score+=15;
        if(Double.isFinite(atr)&&atr>0)score+=10;
        boolean bull=up3&&up5&&up10,bear=down3&&down5&&down10;
        String direction=bull?"CE_BIAS":bear?"PE_BIAS":"NO_TRADE";
        String setup="NO_CONFIRMED_BREAKOUT";
        if(bull&&price>sr[1]&&Double.isFinite(vr)&&vr>=1.5)setup="BULLISH_BREAKOUT_PENDING_PULLBACK";
        else if(bear&&price<sr[0]&&Double.isFinite(vr)&&vr>=1.5)setup="BEARISH_BREAKDOWN_PENDING_PULLBACK";
        else if(bull&&price>=fib618&&price<=fib382)setup="BULLISH_PULLBACK_ZONE";
        else if(bear&&price<=fib618&&price>=fib382)setup="BEARISH_PULLBACK_ZONE";
        JSONObject out=new JSONObject().put("last_price",price).put("direction",direction).put("setup",setup)
          .put("score",score).put("timeframes",new JSONObject().put("3m",up3?"UP":down3?"DOWN":"SIDEWAYS").put("5m",up5?"UP":down5?"DOWN":"SIDEWAYS").put("10m",up10?"UP":down10?"DOWN":"SIDEWAYS"))
          .put("indicators",new JSONObject().put("ema9",e9).put("ema21",e21).put("ema50",e50).put("rsi14",rsi).put("atr14",atr).put("vwap",vw).put("volume_ratio",vr))
          .put("support",sr[0]).put("resistance",sr[1]).put("fibonacci",new JSONObject().put("0.382",fib382).put("0.5",fib500).put("0.618",fib618))
          .put("candles_1m",oneMinute.size()).put("candles_3m",m3.size()).put("candles_5m",m5.size()).put("candles_10m",m10.size())
          .put("decision","RESEARCH ONLY — wait for a confirmed pullback; no order execution");
        return out;
    }
}
