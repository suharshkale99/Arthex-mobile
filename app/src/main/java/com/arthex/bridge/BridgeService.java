package com.arthex.bridge;
import android.app.*;
import android.content.*;
import android.os.*;
public class BridgeService extends Service {
    static volatile String state="Stopped"; private BridgeServer server;private PowerManager.WakeLock lock;private final Handler handler=new Handler(Looper.getMainLooper());
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(server!=null)return START_NOT_STICKY;
        NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("bridge","ARTHEX server",NotificationManager.IMPORTANCE_LOW));
        PendingIntent pi=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
        startForeground(11,new Notification.Builder(this,"bridge").setContentTitle("ARTHEX read-only bridge").setContentText("Local service active • tap to manage").setSmallIcon(android.R.drawable.ic_menu_share).setContentIntent(pi).setOngoing(true).build());
        try{Vault v=new Vault(this);if(v.get("upstox")==null)throw new IllegalStateException();v.bridgeKey();server=new BridgeServer(v);server.start(10000,false);lock=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"ARTHEX:bridge");lock.acquire(8L*60*60*1000);state="Running on 127.0.0.1:8765";handler.postDelayed(this::stopSelf,8L*60*60*1000);}catch(Exception e){state="Start failed";stopSelf();}return START_NOT_STICKY;
    }
    @Override public void onDestroy(){handler.removeCallbacksAndMessages(null);if(server!=null)server.stop();if(lock!=null&&lock.isHeld())lock.release();if(!state.equals("Start failed"))state="Stopped";stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
    @Override public IBinder onBind(Intent i){return null;}
}
