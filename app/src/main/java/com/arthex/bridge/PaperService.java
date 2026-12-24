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
 static volatile long stateAt=System.currentTimeMillis();
 private volatile String stopReason="Service interrupted — reopen app to recover today’s session";
 private volatile boolean deliberateStop=false;
 static void setState(String s){state=s;stateAt=System.currentTimeMillis();}
 static String closedReason(ZonedDateTime now){
  DayOfWeek day=now.getDayOfWeek();if(day==DayOfWeek.SATURDAY||day==DayOfWeek.SUNDAY)return "Not started: weekend — regular NSE market closed";
  if(!now.toLocalTime().isBefore(LocalTime.of(15,0)))return "Not started: after 3 PM IST — paper session closed";
  return "";
 }
 private ScheduledExecutorService scans,monitor,remote;
 private PowerManager.WakeLock lock;
 private final Handler ui=new Handler(Looper.getMainLooper());
 private volatile String lastAlert="";
 private RunDiagnostics.Heartbeat heartbeat;
 private Notification notification(String text,boolean ongoing,String channel){
  PendingIntent open=PendingIntent.getActivity(this,20,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
  PendingIntent stop=PendingIntent.getService(this,21,new Intent(this,PaperService.class).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE);
  return new Notification.Builder(this,channel).setContentTitle("ARTHEX • paper only").setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).setSmallIcon(android.R.drawable.ic_menu_info_details).setContentIntent(open).addAction(new Notification.Action.Builder(null,"Stop",stop).build()).setOngoing(ongoing).build();
 }
 private void status(String s,boolean alert){
  if(!running)return;setState(s);new PaperSessionStore(this).record(s,stateAt);NotificationManager nm=getSystemService(NotificationManager.class);nm.notify(31,notification(s,true,"paper_session"));
  if(alert&&!s.equals(lastAlert)){lastAlert=s;nm.notify(32,notification(s,false,"paper_alerts"));}
 }
 @Override public int onStartCommand(Intent intent,int flags,int id){
  if(intent!=null&&"STOP".equals(intent.getAction())){deliberateStop=true;new PaperSessionStore(this).disarm();stopReason="Stopped by user";stopSelf();return START_NOT_STICKY;}
  if(running)return START_NOT_STICKY;
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("paper_session","ARTHEX paper session",NotificationManager.IMPORTANCE_LOW));
  nm.createNotificationChannel(new NotificationChannel("paper_alerts","ARTHEX paper alerts",NotificationManager.IMPORTANCE_DEFAULT));
  startForeground(31,notification("Starting paper session",true,"paper_session"));running=true;
  String closed=closedReason(ZonedDateTime.now(Upstox.IST));
  if(!closed.isEmpty()){deliberateStop=true;stopReason=closed;status(closed,true);stopSelf();return START_NOT_STICKY;}
  new PaperSessionStore(this).arm(LocalDate.now(Upstox.IST));
  status("Paper session started — checking market hours and evidence",true);
  lock=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"ARTHEX:paper");lock.acquire(8L*60*60*1000);
  heartbeat=new RunDiagnostics.Heartbeat();
  scans=Executors.newSingleThreadScheduledExecutor();monitor=Executors.newSingleThreadScheduledExecutor();
  scans.scheduleAtFixedRate(()->{
   try{
    LocalTime t=LocalTime.now(Upstox.IST);if(t.isBefore(LocalTime.of(9,30))){status("Session active — waiting for 9:30 AM IST",false);return;}
    if(!t.isBefore(LocalTime.of(14,30))){status("Session active — new entries closed; monitoring exits",false);return;}
    if(!EvidenceGate.session(new Upstox(new Vault(this))).optBoolean("broker_session_open")){status("Session closed or unverified — no entry",false);return;}
    org.json.JSONObject r=PaperRunner.scan(this,m->status(m,m.startsWith("PAPER ENTRY")),true,true);
    org.json.JSONObject intel=r.optJSONObject("intelligence");int covered=intel==null?0:intel.optInt("technical_completed");int total=r.optInt("universe");
    status("Scan • technical "+covered+"/"+total+(covered==total?" • all screened":" • partial; no new entries")+" • see Rejected tab",false);
   }catch(Exception e){status("Scan blocked — provider, evidence or database unavailable",true);}
  },0,10,TimeUnit.MINUTES);
  remote=Executors.newSingleThreadScheduledExecutor();
  remote.scheduleWithFixedDelay(()->{RemoteSync sync=new RemoteSync(this);try{sync.sync(true);}catch(Exception e){sync.failure(e);}},2,10,TimeUnit.MINUTES);
  monitor.scheduleWithFixedDelay(()->{
   try{heartbeat.tick(this);}catch(Exception ignored){}
   try{String result=PaperRunner.monitor(this);
    if(!"No open paper position".equals(result)&&!"HOLD".equals(result))status(result,!"WAITING_FOR_VALID_QUOTE".equals(result));
   }catch(Exception e){status("Monitor unavailable — no synthetic fill; check connection",true);}
   if(!LocalTime.now(Upstox.IST).isBefore(LocalTime.of(15,0))){deliberateStop=true;stopReason="Session ended at 3 PM IST — check for unresolved exits";try(PaperLedger ledger=new PaperLedger(this)){org.json.JSONObject summary=ledger.summary();status("Session ended • closed "+summary.optInt("closed")+" • net ₹"+String.format(java.util.Locale.ROOT,"%.2f",summary.optDouble("realized_pnl"))+(ledger.active()!=null?" • UNRESOLVED EXIT":""),true);}catch(Exception e){status("Session ended • ledger unavailable",true);}ui.post(this::stopSelf);}
  },0,5,TimeUnit.SECONDS);
  ui.postDelayed(()->{deliberateStop=true;stopReason="Session timeout — check for unresolved exits";stopSelf();},8L*60*60*1000);
  return START_NOT_STICKY;
 }
 @Override public void onDestroy(){running=false;setState(stopReason);PaperSessionStore saved=new PaperSessionStore(this);if(deliberateStop)saved.disarm();saved.record(state,stateAt);ui.removeCallbacksAndMessages(null);if(scans!=null)scans.shutdownNow();if(monitor!=null)monitor.shutdownNow();if(remote!=null)remote.shutdownNow();if(lock!=null&&lock.isHeld())lock.release();stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}
}

