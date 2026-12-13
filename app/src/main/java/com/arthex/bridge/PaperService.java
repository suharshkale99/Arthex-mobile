package com.arthex.bridge;
import android.app.*;
import android.content.*;
import android.os.*;
import java.time.*;
import java.util.concurrent.*;
/** Explicit user-started foreground session; no hidden boot or order execution. */
public class PaperService extends Service {
 static volatile String state="Stopped";
 static volatile boolean running=false;
 private ScheduledExecutorService scans,monitor;
 private PowerManager.WakeLock lock;
 private final Handler ui=new Handler(Looper.getMainLooper());
 private volatile String lastAlert="";
 private Notification notification(String text,boolean ongoing,String channel){
  PendingIntent open=PendingIntent.getActivity(this,20,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
  PendingIntent stop=PendingIntent.getService(this,21,new Intent(this,PaperService.class).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE);
  return new Notification.Builder(this,channel).setContentTitle("ARTHEX • paper only").setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).setSmallIcon(android.R.drawable.ic_menu_info_details).setContentIntent(open).addAction(new Notification.Action.Builder(null,"Stop",stop).build()).setOngoing(ongoing).build();
 }
 private void status(String s,boolean alert){
  state=s;if(!running)return;NotificationManager nm=getSystemService(NotificationManager.class);nm.notify(31,notification(s,true,"paper_session"));
  if(alert&&!s.equals(lastAlert)){lastAlert=s;nm.notify(32,notification(s,false,"paper_alerts"));}
 }
 @Override public int onStartCommand(Intent intent,int flags,int id){
  if(intent!=null&&"STOP".equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
  if(running)return START_NOT_STICKY;
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("paper_session","ARTHEX paper session",NotificationManager.IMPORTANCE_LOW));
  nm.createNotificationChannel(new NotificationChannel("paper_alerts","ARTHEX paper alerts",NotificationManager.IMPORTANCE_DEFAULT));
  startForeground(31,notification("Starting paper session",true,"paper_session"));running=true;
  lock=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"ARTHEX:paper");lock.acquire(8L*60*60*1000);
  scans=Executors.newSingleThreadScheduledExecutor();monitor=Executors.newSingleThreadScheduledExecutor();
  scans.scheduleAtFixedRate(()->{
   try{
    LocalTime t=LocalTime.now(Upstox.IST);if(t.isBefore(LocalTime.of(9,30))||!t.isBefore(LocalTime.of(14,30)))return;
    if(!EvidenceGate.session(new Upstox(new Vault(this))).optBoolean("broker_session_open")){status("Session closed or unverified — no entry",false);return;}
    org.json.JSONObject r=PaperRunner.scan(this,m->status(m,m.startsWith("PAPER ENTRY")),true,true);
    status("Scan complete • "+r.optString("status")+" • see Rejected tab",false);
   }catch(Exception e){status("Scan blocked — provider, evidence or database unavailable",true);}
  },0,10,TimeUnit.MINUTES);
  monitor.scheduleWithFixedDelay(()->{
   try{String result=PaperRunner.monitor(this);
    if(!"No open paper position".equals(result)&&!"HOLD".equals(result))status(result,!"WAITING_FOR_VALID_QUOTE".equals(result));
   }catch(Exception e){status("Monitor unavailable — no synthetic fill; check connection",true);}
   if(!LocalTime.now(Upstox.IST).isBefore(LocalTime.of(15,0)))ui.post(this::stopSelf);
  },0,5,TimeUnit.SECONDS);
  ui.postDelayed(this::stopSelf,8L*60*60*1000);
  return START_NOT_STICKY;
 }
 @Override public void onDestroy(){running=false;state="Stopped — check positions for unresolved exits";ui.removeCallbacksAndMessages(null);if(scans!=null)scans.shutdownNow();if(monitor!=null)monitor.shutdownNow();if(lock!=null&&lock.isHeld())lock.release();stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}
}
