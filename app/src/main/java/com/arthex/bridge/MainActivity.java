package com.arthex.bridge;
import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.util.Locale;
import java.util.concurrent.*;
import org.json.*;
public class MainActivity extends Activity {
 static final int BG=0xff08111f,PANEL=0xff111f31,INK=0xffedf5ff,MUTED=0xff9aacbf,TEAL=0xff45e3bc,RED=0xffff7c8c,BLUE=0xff87aaff;
 LinearLayout root,body,nav; TextView live; JSONObject report; String page="Overview"; boolean busy,cacheReading,restored; long seenRevision=-1; String scanError=""; final ExecutorService worker=Executors.newSingleThreadExecutor();
 int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 GradientDrawable bg(int c,int radius){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(radius));return d;}
 TextView label(LinearLayout parent,String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextColor(color);v.setTextSize(size);v.setPadding(0,dp(3),0,dp(3));if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);parent.addView(v);return v;}
 LinearLayout card(LinearLayout parent){LinearLayout c=new LinearLayout(this);c.setOrientation(1);c.setBackground(bg(PANEL,18));c.setPadding(dp(16),dp(14),dp(16),dp(14));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(6),0,dp(8));parent.addView(c,lp);return c;}
 void action(LinearLayout parent,String s,Runnable r,boolean primary){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(primary?BG:INK);b.setBackground(bg(primary?TEAL:PANEL,14));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));lp.setMargins(0,dp(8),0,dp(8));parent.addView(b,lp);b.setOnClickListener(v->r.run());}
 String number(double d){return String.format(Locale.ENGLISH,"%,.2f",d);}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
   root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(18),dp(12),dp(18),dp(8));root.setBackgroundColor(BG);setContentView(root);
   label(root,"ARTHEX   /   MARKET INTELLIGENCE",20,INK,true);live=label(root,"PRIVATE  •  PAPER RESEARCH ONLY",12,TEAL,true);
   ScrollView scroll=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(1);scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
   nav=new LinearLayout(this);root.addView(nav);render();
   restoreScan();recoverSession();
 }
 void render(){body.removeAllViews();nav.removeAllViews();for(String n:new String[]{"Overview","Scanner","Paper","Rejected","News","Settings"}){Button b=new Button(this);b.setAllCaps(false);b.setText(n);b.setTextSize(12);b.setTextColor(n.equals(page)?TEAL:MUTED);b.setBackgroundColor(BG);nav.addView(b,new LinearLayout.LayoutParams(0,dp(52),1));b.setOnClickListener(v->{page=n;render();});}
   if(page.equals("Paper")){renderPaper();return;}
   if(page.equals("Rejected")){renderRejected();return;}
   if(page.equals("Settings")){label(body,"Provider & security",24,INK,true);LinearLayout c=card(body);label(c,"Upstox • encrypted local token",17,INK,true);label(c,"No GitHub market-data uploads. No order routes. Existing token retained if installed as a compatible update.",13,MUTED,false);action(c,"Open provider diagnostics",()->startActivity(new Intent(this,DiagnosticsActivity.class)),true);LinearLayout u=card(body);label(u,"Software updates",18,INK,true);label(u,"Private GitHub Releases • signed APKs",13,MUTED,false);action(u,"Check for app updates",()->startActivity(new Intent(this,UpdateActivity.class)),true);return;}
   if((page.equals("Overview")||page.equals("Scanner")||page.equals("News"))&&report!=null){
     long stamp=report.optLong("saved_ms",report.optLong("completed_ms",0));String when=stamp>0?Instant.ofEpochMilli(stamp).atZone(Upstox.IST).format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm:ss"))+" IST":report.optString("as_of");
     label(body,(restored?"SAVED SNAPSHOT • HISTORICAL":"LAST SCAN SNAPSHOT")+" • "+when+" — not live; fresh validation required for entries",12,BLUE,true);
   }
   if(!scanError.isEmpty()&&(page.equals("Overview")||page.equals("Scanner")))label(body,scanError,12,RED,true);
   if(page.equals("News")){label(body,"Market brief",26,INK,true);label(body,report==null?"Run a scan to retrieve news.":report.optString("news_status"),13,MUTED,false);JSONArray news=report==null?null:report.optJSONArray("news");if(news!=null)for(int i=0;i<news.length();i++){JSONObject n=news.optJSONObject(i);LinearLayout c=card(body);label(c,n.optString("symbol")+"  /  UPSTOX",12,TEAL,true);label(c,n.optString("heading"),17,INK,true);label(c,n.optString("summary"),14,MUTED,false);label(c,Instant.ofEpochMilli(n.optLong("published_time")).atZone(Upstox.IST).toString(),11,MUTED,false);}return;}
   if(page.equals("Overview")){label(body,"Your research desk",26,INK,true);LinearLayout c=card(body);label(c,"DAILY PAPER ALLOCATION",12,MUTED,true);label(c,"₹20,000",38,TEAL,true);label(c,"₹6,000 planned stop-risk ceiling  •  1 position max",13,MUTED,false);label(c,"Paper session available • mandatory evidence gates apply",13,BLUE,true);
     LinearLayout s=card(body);label(s,"Market coverage",19,INK,true);label(s,report==null?"— / —":report.optInt("received")+" / "+report.optInt("universe"),30,INK,true);label(s,report==null?"Not scanned yet":report.optString("status")+" • "+report.optString("as_of"),12,MUTED,false);
     if(report!=null){JSONObject intel=report.optJSONObject("intelligence");if(intel!=null){label(s,"Technical coverage: "+intel.optInt("technical_completed")+" / "+report.optInt("universe")+" • contracts: "+intel.optInt("contracts_screened_in"),14,TEAL,true);label(s,intel.optString("scope"),12,MUTED,false);}label(s,report.optString("decision"),12,BLUE,true);if(!report.optString("error").isEmpty())label(s,report.optString("error"),13,RED,false);}
     action(body,busy?"Scan running…":"Run market scan",()->scan(false),true);action(body,"Deep scan • all available F&O",()->scan(true),false);label(body,"Research signals are not trade recommendations. Quotes are provider snapshots; exchange freshness is not independently confirmed.",13,MUTED,false);
   }else{label(body,"Market scanner",26,INK,true);label(body,"Technical watchlist • ranked by research score; unanalysed symbols follow. No trade approval.",13,MUTED,false);action(body,busy?"Scan running…":"Refresh scanner",()->scan(false),true);}
   JSONArray rows=report==null?null:report.optJSONArray("rows");if(rows!=null){label(body,page.equals("Overview")?"Leading movers":"Ranked underlyings",19,INK,true);for(int i=0;i<Math.min(rows.length(),page.equals("Overview")?5:rows.length());i++){JSONObject r=rows.optJSONObject(i);if(r==null)continue;LinearLayout c=card(body);double pct=r.optDouble("pct");label(c,String.format(Locale.ENGLISH,"%02d   %s",i+1,r.optString("symbol")),17,INK,true);label(c,"₹"+number(r.optDouble("last"))+"    "+(pct>=0?"+":"")+number(pct)+"%",22,pct>=0?TEAL:RED,true);if(r.has("technical_score")){label(c,r.optString("side")+" • "+r.optString("setup")+" • "+r.optInt("technical_score")+"/100",15,BLUE,true);label(c,"Trigger ₹"+number(r.optDouble("trigger"))+"   Invalidation ₹"+number(r.optDouble("invalidation")),13,INK,false);label(c,"Support zone ₹"+number(r.optDouble("support_zone_low"))+" – ₹"+number(r.optDouble("support_zone_high")),13,INK,false);label(c,"Resistance zone ₹"+number(r.optDouble("resistance_zone_low"))+" – ₹"+number(r.optDouble("resistance_zone_high")),13,INK,false);label(c,"Fib 38.2 / 50 / 61.8: "+number(r.optDouble("fib_382"))+" / "+number(r.optDouble("fib_50"))+" / "+number(r.optDouble("fib_618")),12,MUTED,false);label(c,"Fibonacci confluence "+(r.optBoolean("fib_confluence")?"YES":"NO")+" • MACD histogram "+number(r.optDouble("macd_histogram")),12,MUTED,false);label(c,"RSI "+number(r.optDouble("rsi"))+" • ATR "+number(r.optDouble("atr")),12,MUTED,false);}JSONObject o=r.optJSONObject("option");if(o!=null){label(c,o.optString("symbol")+" • "+o.optString("expiry"),15,TEAL,true);label(c,"Bid ₹"+number(o.optDouble("bid"))+" / Ask ₹"+number(o.optDouble("ask"))+" • lot "+o.optInt("lot"),13,INK,false);label(c,"Debit estimate ₹"+number(o.optDouble("debit_estimate"))+" • planned scenario risk ₹"+number(o.optDouble("planned_risk_estimate")),13,INK,false);label(c,"Unvalidated scenario: stop ₹"+number(o.optDouble("stop_scenario"))+" / target ₹"+number(o.optDouble("target_scenario")),12,BLUE,false);label(c,"Full premium exposure ₹"+number(o.optDouble("full_premium_exposure")),12,RED,false);label(c,"Option 5m • EMA9 ₹"+number(o.optDouble("premium_ema9"))+" • RSI5 "+number(o.optDouble("premium_rsi5"))+" • VWAP ₹"+number(o.optDouble("premium_vwap")),12,MUTED,false);label(c,"Option ATR5 ₹"+number(o.optDouble("premium_atr5"))+" • volume ratio "+number(o.optDouble("premium_volume_ratio")),12,MUTED,false);label(c,"Option quote "+o.optString("quote_timestamp")+" • candle "+o.optLong("premium_candle_timestamp"),11,MUTED,false);}else label(c,r.optString("research_reason","Technical analysis not performed"),12,MUTED,false);label(c,"Recent news: "+r.optInt("recent_news_count")+" • "+r.optString("sentiment","UNKNOWN")+" (unverified)",12,MUTED,false);if(r.has("sector"))label(c,"Sector: "+r.optString("sector")+(r.has("sector_median_pct")?" • sampled median "+number(r.optDouble("sector_median_pct"))+"% ("+r.optInt("sector_sample")+" names)":" • insufficient peer sample"),12,MUTED,false);JSONObject fin=r.optJSONObject("financials");if(fin!=null){JSONObject profit=fin.optJSONObject("net_profit");if(profit!=null)label(c,"Net profit ₹"+number(profit.optDouble("value_crore"))+" Cr • "+profit.optString("period")+(profit.has("yoy_pct")?" • YoY "+number(profit.optDouble("yoy_pct"))+"%":""),12,MUTED,false);}JSONArray ev=r.optJSONArray("corporate_events");if(ev!=null)for(int j=0;j<ev.length();j++){JSONObject event=ev.optJSONObject(j);if(event!=null)label(c,"Corporate action: "+event.optString("type")+" • "+event.optString("date"),12,BLUE,false);}JSONArray reasons=r.optJSONArray("validation_reasons");if(reasons!=null)for(int j=0;j<reasons.length();j++)label(c,"• "+reasons.optString(j),11,MUTED,false);JSONArray warnings=r.optJSONArray("research_warnings");if(warnings!=null)for(int j=0;j<warnings.length();j++)label(c,"Research gap: "+warnings.optString(j),11,MUTED,false);label(c,r.optString("validation","WATCH ONLY")+" • "+r.optString("timestamp"),11,MUTED,false);}}
 }
 private TextView paperStatus,paperNotifications;
 private final Handler paperUi=new Handler(Looper.getMainLooper());
 private final Runnable paperTick=new Runnable(){public void run(){refreshPaperStatus();restoreScan();paperUi.postDelayed(this,1000);}};
 @Override protected void onResume(){super.onResume();paperUi.removeCallbacks(paperTick);paperUi.post(paperTick);}
 @Override protected void onPause(){paperUi.removeCallbacks(paperTick);super.onPause();}
 private void restoreScan(){
  if(cacheReading||busy||worker.isShutdown())return;
  ScanStore store=new ScanStore(this);long revision=store.revision();
  if(revision==seenRevision)return;
  cacheReading=true;
  worker.submit(()->{try{JSONObject saved=store.load();runOnUiThread(()->{cacheReading=false;seenRevision=revision;if(isFinishing()||isDestroyed()||busy)return;if(saved!=null){report=saved;restored=true;if(page.equals("Overview")||page.equals("Scanner")||page.equals("News"))render();}});}
   catch(Exception e){runOnUiThread(()->{cacheReading=false;seenRevision=revision;scanError="Saved scan unavailable — run a fresh scan";if(!isFinishing()&&!isDestroyed()&&(page.equals("Overview")||page.equals("Scanner")))render();});}});
 }
 private void recoverSession(){
  PaperSessionStore saved=new PaperSessionStore(this);
  if(PaperService.running)return;
  if(saved.shouldResume(ZonedDateTime.now(Upstox.IST))){
   try{PaperService.setState("Recovering today’s previously started session — awaiting confirmation");startForegroundService(new Intent(this,PaperService.class));}
   catch(Exception e){PaperService.setState("Session recovery failed — tap Start paper session");}
  }else if(!saved.lastState().isEmpty()){
   PaperService.setState("Previous session: "+saved.lastState()+" — not running");
  }
 }
 private boolean notificationsAllowed(){return getSystemService(NotificationManager.class).areNotificationsEnabled();}
 private void refreshPaperStatus(){
  if(!"Paper".equals(page)||paperStatus==null)return;
  String state=PaperService.state;
  if((state.startsWith("Start requested")||state.startsWith("Recovering"))&&System.currentTimeMillis()-PaperService.stateAt>15000&&!PaperService.running)state="Start not confirmed — retry or check Android settings";
  String time=Instant.ofEpochMilli(PaperService.stateAt).atZone(Upstox.IST).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"));
  paperStatus.setText((PaperService.running?"SERVICE ACTIVE • ":"SERVICE INACTIVE • ")+state+"\nLast status: "+time+" IST");
  paperStatus.setTextColor(PaperService.running?TEAL:BLUE);
  NotificationManager nm=getSystemService(NotificationManager.class);NotificationChannel channel=nm.getNotificationChannel("paper_alerts");
  boolean allowed=notificationsAllowed()&&(channel==null||channel.getImportance()!=NotificationManager.IMPORTANCE_NONE);
  paperNotifications.setText(allowed?"Notifications enabled":"Notifications blocked — enable in Android Settings");
  paperNotifications.setTextColor(allowed?MUTED:RED);
 }
 private void requestPaperStart(){
  if(PaperService.running){Toast.makeText(this,"Paper session already active",Toast.LENGTH_SHORT).show();return;}
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},51);return;}
  startPaper();
 }
 private void startPaper(){
  String closed=PaperService.closedReason(ZonedDateTime.now(Upstox.IST));
  if(!closed.isEmpty()){PaperService.setState(closed);refreshPaperStatus();Toast.makeText(this,closed,Toast.LENGTH_LONG).show();return;}
  try{PaperService.setState("Start requested — awaiting service confirmation");startForegroundService(new Intent(this,PaperService.class));Toast.makeText(this,"Start requested",Toast.LENGTH_SHORT).show();}
  catch(Exception e){PaperService.setState("Start failed — Android did not allow service");Toast.makeText(this,PaperService.state,Toast.LENGTH_LONG).show();}
  refreshPaperStatus();
 }
 private void testPaperNotification(){
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},52);return;}
  sendPaperTest();
 }
 private void sendPaperTest(){
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("paper_alerts","ARTHEX paper alerts",NotificationManager.IMPORTANCE_DEFAULT));
  if(!notificationsAllowed()||nm.getNotificationChannel("paper_alerts").getImportance()==NotificationManager.IMPORTANCE_NONE){Toast.makeText(this,"Notifications blocked. Enable ARTHEX alerts in Android Settings.",Toast.LENGTH_LONG).show();refreshPaperStatus();return;}
  nm.notify(33,new Notification.Builder(this,"paper_alerts").setSmallIcon(android.R.drawable.ic_menu_info_details).setContentTitle("ARTHEX notification test").setContentText("Test only — no paper session or trade started.").setAutoCancel(true).build());
  Toast.makeText(this,"Test notification sent — check notification shade",Toast.LENGTH_LONG).show();refreshPaperStatus();
 }
 @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
  super.onRequestPermissionsResult(request,permissions,results);
  if(request==51){if(results.length==0||results[0]!=android.content.pm.PackageManager.PERMISSION_GRANTED)Toast.makeText(this,"Notifications denied — status remains visible in the Paper tab",Toast.LENGTH_LONG).show();startPaper();}
  else if(request==52)sendPaperTest();
 }
 void renderPaper(){
   label(body,"Paper trading",26,INK,true);label(body,"Paper only • ₹20,000 starting daily allocation • ₹6,000 planned risk",13,MUTED,false);
   paperStatus=label(body,PaperService.state,14,TEAL,true);paperNotifications=label(body,"Checking notification permissions",12,MUTED,false);refreshPaperStatus();
   label(body,"Automatic entries require mandatory checks PASS. Optional research gaps reduce confidence. No fabricated fills.",13,BLUE,false);
   action(body,"Start paper session",this::requestPaperStart,true);
   action(body,"Test notification",this::testPaperNotification,false);
   action(body,"Stop paper session",()->{new PaperSessionStore(this).disarm();if(PaperService.running){startService(new Intent(this,PaperService.class).setAction("STOP"));Toast.makeText(this,"Stop requested",Toast.LENGTH_SHORT).show();}else{Toast.makeText(this,"No active paper session",Toast.LENGTH_SHORT).show();}refreshPaperStatus();},false);
   action(body,"Refresh positions",()->render(),false);
   try(PaperLedger ledger=new PaperLedger(this)){JSONObject summary=ledger.summary();LinearLayout stats=card(body);
    label(stats,"Available paper cash ₹"+number(summary.getDouble("cash")),20,INK,true);
    double pnl=summary.getDouble("realized_pnl");label(stats,"Realized P&L ₹"+number(pnl),20,pnl>=0?TEAL:RED,true);
    label(stats,"Closed trades "+summary.getInt("closed")+" • wins "+summary.getInt("wins")+" • estimated ₹200 round-trip costs",12,MUTED,false);
    JSONObject p=ledger.active();LinearLayout c=card(body);
    label(c,p==null?"No open paper position":p.getString("name"),18,INK,true);
    if(p!=null){label(c,"Entry ₹"+number(p.getDouble("entry_ask"))+" • lot "+p.getInt("lot"),14,INK,false);label(c,"Stop ₹"+number(p.getDouble("stop"))+" • target ₹"+number(p.getDouble("target")),14,MUTED,false);label(c,"Exit deadline "+Instant.ofEpochMilli(p.getLong("deadline_ms")).atZone(Upstox.IST),12,BLUE,false);if(System.currentTimeMillis()>=p.getLong("deadline_ms"))label(c,"CRITICAL • unresolved exit",14,RED,true);}
   JSONArray h=summary.getJSONArray("history");label(body,"Today's closed positions",19,INK,true);
    for(int i=0;i<h.length();i++){JSONObject x=h.getJSONObject(i);LinearLayout item=card(body);double gain=x.getDouble("pnl");label(item,x.getString("name")+" • "+x.getString("reason"),16,INK,true);label(item,"₹"+number(x.getDouble("entry"))+" → ₹"+number(x.getDouble("exit"))+" • lot "+x.getInt("lot"),13,MUTED,false);label(item,"Net estimated P&L ₹"+number(gain),15,gain>=0?TEAL:RED,true);label(item,Instant.ofEpochMilli(x.getLong("exit_ms")).atZone(Upstox.IST).toString(),11,MUTED,false);}
   }catch(Exception e){label(body,"Position database unavailable",14,RED,true);}
 }
 void renderRejected(){
   label(body,"Rejected trades",26,INK,true);
   label(body,"Actual candidates considered by the scanner • newest 250 • IST",12,MUTED,false);
   try(PaperAudit audit=new PaperAudit(this)){
    JSONArray data=audit.recent(250);
    if(data.length()==0){label(body,"No candidate decisions recorded yet. Run a market scan.",14,MUTED,false);return;}
    LinearLayout table=card(body);auditRow(table,"Name / contract","Time (IST)","Reason",true);
    for(int i=0;i<data.length();i++){JSONObject r=data.getJSONObject(i);String contract=r.optString("contract");String time=Instant.ofEpochMilli(r.getLong("time")).atZone(Upstox.IST).format(java.time.format.DateTimeFormatter.ofPattern("dd MMM HH:mm:ss"));
     auditRow(table,r.getString("symbol")+(contract.isEmpty()?"":"\n"+contract),time,r.getString("reason"),false);}
   }catch(Exception e){label(body,"Audit database unavailable; do not assume candidates were saved.",14,RED,true);}
 }
 void auditRow(LinearLayout parent,String name,String time,String reason,boolean header){
   LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setPadding(0,dp(8),0,dp(8));
   String[] values={name,time,reason};float[] weights={1.05f,.85f,2f};
   for(int i=0;i<3;i++){TextView v=new TextView(this);v.setText(values[i]);v.setTextColor(header?TEAL:INK);v.setTextSize(11);v.setPadding(dp(3),0,dp(3),0);if(header)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);row.addView(v,new LinearLayout.LayoutParams(0,-2,weights[i]));}
   parent.addView(row);View line=new View(this);line.setBackgroundColor(0xff304158);parent.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));
 }
 void scan(boolean full){if(busy)return;busy=true;scanError="";live.setText("SCANNING • starting");render();worker.submit(()->{try{JSONObject r=PaperRunner.scan(this,m->runOnUiThread(()->live.setText(m)),full,false);runOnUiThread(()->{busy=false;if(r.optBoolean("snapshot_saved")){report=r;restored=false;seenRevision=new ScanStore(this).revision();scanError="";}else{scanError="Latest scan not saved — "+r.optString("snapshot_error","empty or failed scan")+". Previous snapshot retained.";if(report==null)report=r;}live.setText("SCAN FINISHED • RESEARCH SNAPSHOT");render();});}catch(Exception e){runOnUiThread(()->{busy=false;scanError="Scan failed — previous snapshot retained";live.setText("SCAN BLOCKED • "+(e instanceof java.io.IOException?e.getMessage():"check provider token or data"));render();});}});}
 @Override protected void onDestroy(){paperUi.removeCallbacksAndMessages(null);worker.shutdownNow();super.onDestroy();}
}
