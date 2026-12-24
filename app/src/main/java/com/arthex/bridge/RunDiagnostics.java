package com.arthex.bridge;
import android.content.*;
import android.os.*;
import org.json.*;
import java.util.*;
/** Local lightweight operational diagnostics. No tokens, market prices, or remote telemetry. */
final class RunDiagnostics {
 private final SharedPreferences p;
 RunDiagnostics(Context c){p=c.getApplicationContext().getSharedPreferences("run_diagnostics_v1",Context.MODE_PRIVATE);}
 synchronized void scan(JSONObject r,long elapsed)throws JSONException{
  JSONObject intel=r.optJSONObject("intelligence");int total=r.optInt("universe"),quoted=r.optInt("received"),technical=intel==null?0:intel.optInt("technical_completed");
  JSONObject row=new JSONObject().put("recorded_ms",System.currentTimeMillis()).put("elapsed_ms",elapsed).put("universe",total).put("quoted",quoted).put("technical",technical).put("finalists",intel==null?0:intel.optInt("finalists_reviewed")).put("options",intel==null?0:intel.optInt("contracts_screened_in")).put("provider_halted",intel==null||intel.optBoolean("provider_halted")).put("status",r.optString("status"));
  synchronized(RunDiagnostics.class){
   JSONArray old;try{old=new JSONArray(p.getString("scans","[]"));}catch(Exception e){old=new JSONArray();}
   JSONArray next=new JSONArray();for(int i=Math.max(0,old.length()-99);i<old.length();i++)next.put(old.get(i));next.put(row);
   if(!p.edit().putString("scans",next.toString()).commit())throw new IllegalStateException("Diagnostics write failed");
  }
 }
 static final class Heartbeat {
  private long last=0,anchor=0,maxGap=0,screenOff=0,largeGaps=0;
  void tick(Context c){
   long elapsed=SystemClock.elapsedRealtime();if(last!=0){long gap=elapsed-last;maxGap=Math.max(maxGap,gap);if(gap>15000)largeGaps++;}
   last=elapsed;PowerManager pm=c.getSystemService(PowerManager.class);if(pm!=null&&!pm.isInteractive())screenOff++;
   if(anchor==0||elapsed-anchor>=60000){anchor=elapsed;new RunDiagnostics(c).p.edit().putLong("heartbeat_ms",System.currentTimeMillis()).putLong("monitor_max_gap_ms",maxGap).putLong("large_gaps",largeGaps).putLong("screen_off_ticks",screenOff).apply();}
  }
 }
 String summary(){
  StringBuilder b=new StringBuilder("Private operational diagnostics — measured device evidence only\n");
  long heartbeat=p.getLong("heartbeat_ms",0);
  b.append("Last monitor heartbeat: ").append(heartbeat==0?"not observed":new java.util.Date(heartbeat)).append("\nMax monitor interval: ").append(p.getLong("monitor_max_gap_ms",0)).append(" ms\nIntervals over 15 seconds: ").append(p.getLong("large_gaps",0)).append("\nScreen-off monitor ticks observed: ").append(p.getLong("screen_off_ticks",0));
  try{JSONArray a=new JSONArray(p.getString("scans","[]"));b.append("\nRecorded scans: ").append(a.length());
   long[] times=new long[a.length()];int complete=0;for(int i=0;i<a.length();i++){JSONObject x=a.getJSONObject(i);times[i]=x.getLong("elapsed_ms");if(x.getInt("universe")>0&&x.getInt("quoted")==x.getInt("universe")&&x.getInt("technical")==x.getInt("universe")&&!x.getBoolean("provider_halted"))complete++;}
   if(times.length>0){Arrays.sort(times);b.append("\nComplete coverage: ").append(complete).append('/').append(times.length).append("\nMedian scan: ").append(times[(times.length-1)/2]/1000.0).append(" s; P95: ").append(times[(int)Math.ceil(.95*times.length)-1]/1000.0).append(" s\nLatest scan: ").append(a.getJSONObject(a.length()-1).toString(2));}
  }catch(Exception e){b.append("\nScan diagnostic records unavailable");}
  return b.append("\nScreen-off ticks do not prove uninterrupted background operation. Run a locked-screen session and check the timestamp, interval and coverage.").toString();
 }
}
