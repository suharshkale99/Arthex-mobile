package com.arthex.bridge;
import android.content.*;
import android.database.Cursor;
import java.util.*;
/** Actual paper-ledger outcomes, not forecast or backtest. */
final class PerformanceReport {
 static String report(Context c)throws Exception{
  try(PaperLedger l=new PaperLedger(c);Cursor rows=l.getReadableDatabase().rawQuery("SELECT day,pnl,costs,exit_reason FROM positions WHERE exit_ms IS NOT NULL ORDER BY exit_ms,id",null)){
   int closed=0,wins=0,losses=0,flat=0;double net=0,peak=0,dd=0,gain=0,loss=0,costs=0;Map<String,Double> daily=new TreeMap<>();Map<String,Integer> reasons=new TreeMap<>();
   while(rows.moveToNext()){double p=rows.getDouble(1);if(!Double.isFinite(p))continue;closed++;net+=p;peak=Math.max(peak,net);dd=Math.max(dd,peak-net);if(p>0){wins++;gain+=p;}else if(p<0){losses++;loss-=p;}else flat++;costs+=rows.getDouble(2);daily.merge(rows.getString(0),p,Double::sum);reasons.merge(rows.isNull(3)?"UNKNOWN":rows.getString(3),1,Integer::sum);}
   org.json.JSONObject active=l.active();
   StringBuilder b=new StringBuilder(String.format(Locale.ROOT,"PAPER LEDGER • all recorded closed positions\nClosed: %d | wins %d | losses %d | flat %d\nNet: ₹%.2f | modeled costs ₹%.2f\nRealized drawdown ₹%.2f\nWin rate: %s | expectancy: %s | profit factor: %s\nOpen/unresolved: %s\n",closed,wins,losses,flat,net,costs,dd,closed==0?"N/A":String.format(Locale.ROOT,"%.1f%%",wins*100.0/closed),closed==0?"N/A":String.format(Locale.ROOT,"₹%.2f",net/closed),loss==0?"N/A":String.format(Locale.ROOT,"%.2f",gain/loss),active==null?"None":active.optString("status")));
   b.append("\nExit reasons: ").append(reasons);b.append("\n\nDaily realized net (fixed daily ₹20,000 allocation):");for(Map.Entry<String,Double> e:daily.entrySet())b.append(String.format(Locale.ROOT,"\n%s: ₹%.2f (%.2f%%)",e.getKey(),e.getValue(),100*e.getValue()/PaperPolicy.CAPITAL));
   return b.append("\n\nClosed positions only. No inferred fills. No annualized return or calibrated probability.").toString();
  }
 }
}
