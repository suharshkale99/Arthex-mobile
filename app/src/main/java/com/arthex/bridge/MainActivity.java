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
 Button action(LinearLayout parent,String s,Runnable r,boolean primary){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(new android.content.res.ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{0xffa1a6ae,primary?BG:INK}));android.graphics.drawable.StateListDrawable states=new android.graphics.drawable.StateListDrawable();states.addState(new int[]{-android.R.attr.state_enabled},bg(0xff414852,14));states.addState(new int[]{},bg(primary?TEAL:PANEL,14));b.setBackground(states);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));lp.setMargins(0,dp(6),0,dp(6));parent.addView(b,lp);b.setOnClickListener(v->r.run());return b;}
 String number(double d){return String.format(Locale.ENGLISH,"%,.2f",d);}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
   root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(18),dp(12),dp(18),dp(8));root.setBackgroundColor(BG);setContentView(root);
   label(root,"ARTHEX",20,INK,true);live=label(root,"PAPER ONLY",12,TEAL,true);
   ScrollView scroll=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(1);scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
   nav=new LinearLayout(this);root.addView(nav);render();
   restoreScan();recoverSession();
 }
 void render(){body.removeAllViews();nav.removeAllViews();String[] names={"Overview","Scanner","Paper","Rejected","News","Settings"};for(int i=0;i<names.length;i++){String n=names[i];NavIcon b=new NavIcon(this,i,n.equals(page));b.setContentDescription(n+(n.equals(page)?", selected":""));b.setTooltipText(n);b.setFocusable(true);b.setClickable(true);nav.addView(b,new LinearLayout.LayoutParams(0,dp(54),1));b.setOnClickListener(v->{page=n;render();});}
   if(page.equals("Paper")){renderPaper();return;}
   if(page.equals("Rejected")){renderRejected();return;}
   if(page.equals("Settings")){label(body,"Settings",24,INK,true);LinearLayout c=card(body);label(c,"Upstox • encrypted local token",17,INK,true);label(c,"Local token • no real orders",13,MUTED,false);action(c,"Open provider diagnostics",()->startActivity(new Intent(this,DiagnosticsActivity.class)),true);action(c,"Historical replay",()->startActivity(new Intent(this,ReplayActivity.class)),false);action(c,"Corporate events",this::showEvents,false);action(c,"Research & performance",()->startActivity(new Intent(this,ResearchHubActivity.class)),false);LinearLayout u=card(body);label(u,"Software updates",18,INK,true);label(u,"Private GitHub Releases • signed APKs",13,MUTED,false);action(u,"Check for app updates",()->startActivity(new Intent(this,UpdateActivity.class)),true);return;}
   if((page.equals("Overview")||page.equals("Scanner")||page.equals("News"))&&report!=null){
     long stamp=report.optLong("saved_ms",report.optLong("completed_ms",0));String when=stamp>0?Instant.ofEpochMilli(stamp).atZone(Upstox.IST).format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm:ss"))+" IST":report.optString("as_of");
     label(body,(restored?"SAVED SNAPSHOT • HISTORICAL":"LAST SCAN SNAPSHOT")+" • "+when+" — not live; fresh validation required for entries",12,BLUE,true);
   }
   if(!scanError.isEmpty()&&(page.equals("Overview")||page.equals("Scanner")))label(body,scanError,12,RED,true);
   if(page.equals("News")){renderNews();return;}
   if(page.equals("Overview")){label(body,"Overview",26,INK,true);LinearLayout c=card(body);label(c,"DAILY PAPER ALLOCATION",12,MUTED,true);label(c,"₹20,000",38,TEAL,true);label(c,"₹6,000 planned stop-risk ceiling  •  1 position max",13,MUTED,false);label(c,"Paper only • evidence gates active",13,BLUE,true);
     LinearLayout s=card(body);label(s,"Market coverage",19,INK,true);label(s,report==null?"— / —":report.optInt("received")+" / "+report.optInt("universe"),30,INK,true);label(s,report==null?"Not scanned yet":report.optString("status")+" • "+report.optString("as_of"),12,MUTED,false);
     if(report!=null){JSONObject intel=report.optJSONObject("intelligence");if(intel!=null){label(s,"Technical coverage: "+intel.optInt("technical_completed")+" / "+report.optInt("universe")+" • contracts: "+intel.optInt("contracts_screened_in"),14,TEAL,true);label(s,intel.optString("scope"),12,MUTED,false);}label(s,report.optString("decision"),12,BLUE,true);if(!report.optString("error").isEmpty())label(s,report.optString("error"),13,RED,false);}
     action(body,busy?"Scanning…":"Scan market",()->scan(false),true).setEnabled(!busy);action(body,"Deep scan",()->scan(true),false).setEnabled(!busy);label(body,"Historical quotes • fresh checks required",13,MUTED,false);
   }else{label(body,"Market scanner",26,INK,true);label(body,"Research watchlist • tap for details",13,MUTED,false);action(body,busy?"Scanning…":"Refresh scanner",()->scan(false),true).setEnabled(!busy);}
   JSONArray rows=report==null?null:report.optJSONArray("rows");
   if(rows!=null){label(body,page.equals("Overview")?"Top stocks":"Ranked stocks",19,INK,true);for(int i=0;i<Math.min(rows.length(),page.equals("Overview")?5:rows.length());i++){JSONObject r=rows.optJSONObject(i);if(r!=null)stockCard(body,r,i+1);}}
   if(page.equals("Overview")&&report!=null){JSONArray news=report.optJSONArray("news");if(news!=null&&news.length()>0){label(body,"Recent news",19,INK,true);for(int i=0;i<Math.min(3,news.length());i++){JSONObject n=news.optJSONObject(i);if(n!=null)newsCard(body,n);}}}

 }
 private String newsQuery="";
 private Button startButton,stopButton;
 String metric(double d){return Double.isFinite(d)?number(d):"—";}
 void clickable(LinearLayout c,String description,Runnable tap){c.setContentDescription(description);c.setClickable(true);c.setFocusable(true);c.setOnClickListener(v->tap.run());}
 void stockCard(LinearLayout parent,JSONObject r,int rank){
  LinearLayout c=card(parent);double pct=r.optDouble("pct");
  LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);c.addView(top);
  TextView name=label(top,rank+"  "+r.optString("symbol"),17,INK,true);name.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  label(top,(pct>=0?"+":"")+metric(pct)+"%",17,pct>=0?TEAL:RED,true);
  label(c,"₹"+metric(r.optDouble("last"))+(r.has("technical_score")?"  •  "+r.optString("side")+"  •  "+r.optInt("research_confidence_score",r.optInt("technical_score"))+"/100":""),14,MUTED,false);
  String state=r.optBoolean("paper_entered")?"PAPER ENTRY":r.optString("validation","WATCH ONLY");
  JSONArray reasons=r.optJSONArray("validation_reasons");if(reasons!=null&&reasons.length()>0&&!r.optBoolean("paper_entered"))state="WATCH ONLY";
  if(r.has("early_gap_state")&&!r.isNull("early_gap_pct"))label(c,"Gap "+metric(r.optDouble("early_gap_pct"))+"% • "+r.optString("early_gap_state"),11,MUTED,false);
  label(c,state+"  •  "+r.optString("setup","Not analysed"),12,"PAPER ENTRY".equals(state)||"PASS".equals(state)?TEAL:BLUE,true);
  clickable(c,r.optString("symbol")+" details, "+state,()->stockDetails(r));
 }
 void detailDialog(String title,java.util.function.Consumer<LinearLayout> render){
  ScrollView scroll=new ScrollView(this);LinearLayout panel=new LinearLayout(this);panel.setOrientation(1);panel.setPadding(dp(20),dp(8),dp(20),dp(12));panel.setBackgroundColor(PANEL);scroll.addView(panel);render.accept(panel);
  AlertDialog dialog=new AlertDialog.Builder(this,AlertDialog.THEME_DEVICE_DEFAULT_DARK).setTitle(title).setView(scroll).setPositiveButton("Close",null).create();
  dialog.show();dialog.getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);
 }
 void stockDetails(JSONObject r){
  detailDialog(r.optString("symbol"),c->{label(c,"Research snapshot • not a live quote",12,BLUE,true);label(c,"₹"+metric(r.optDouble("last"))+"  •  "+metric(r.optDouble("pct"))+"%",20,INK,true);
  if(r.has("technical_score")){label(c,r.optString("side")+" • "+r.optString("setup")+" • "+r.optInt("technical_score")+"/100",15,BLUE,true);label(c,"Trigger ₹"+metric(r.optDouble("trigger"))+"   Invalidation ₹"+metric(r.optDouble("invalidation")),13,INK,false);label(c,"Support zone ₹"+metric(r.optDouble("support_zone_low"))+" – ₹"+metric(r.optDouble("support_zone_high")),13,INK,false);label(c,"Resistance zone ₹"+metric(r.optDouble("resistance_zone_low"))+" – ₹"+metric(r.optDouble("resistance_zone_high")),13,INK,false);label(c,"Fib 38.2 / 50 / 61.8: "+metric(r.optDouble("fib_382"))+" / "+metric(r.optDouble("fib_50"))+" / "+metric(r.optDouble("fib_618")),12,MUTED,false);label(c,"Fibonacci confluence "+(r.optBoolean("fib_confluence")?"YES":"NO")+" • MACD histogram "+metric(r.optDouble("macd_histogram")),12,MUTED,false);label(c,"RSI "+metric(r.optDouble("rsi"))+" • ATR "+metric(r.optDouble("atr")),12,MUTED,false);}JSONObject o=r.optJSONObject("option");if(o!=null){label(c,o.optString("symbol")+" • "+o.optString("expiry"),15,TEAL,true);label(c,"Bid ₹"+metric(o.optDouble("bid"))+" / Ask ₹"+metric(o.optDouble("ask"))+" • lot "+o.optInt("lot"),13,INK,false);label(c,"Debit estimate ₹"+metric(o.optDouble("debit_estimate"))+" • planned scenario risk ₹"+metric(o.optDouble("planned_risk_estimate")),13,INK,false);label(c,"Unvalidated scenario: stop ₹"+metric(o.optDouble("stop_scenario"))+" / target ₹"+metric(o.optDouble("target_scenario")),12,BLUE,false);label(c,"Full premium exposure ₹"+metric(o.optDouble("full_premium_exposure")),12,RED,false);label(c,"Option 5m • EMA9 ₹"+metric(o.optDouble("premium_ema9"))+" • RSI5 "+metric(o.optDouble("premium_rsi5"))+" • VWAP ₹"+metric(o.optDouble("premium_vwap")),12,MUTED,false);label(c,"Option ATR5 ₹"+metric(o.optDouble("premium_atr5"))+" • volume ratio "+metric(o.optDouble("premium_volume_ratio")),12,MUTED,false);label(c,"Option quote "+o.optString("quote_timestamp")+" • candle "+o.optLong("premium_candle_timestamp"),11,MUTED,false);}else label(c,r.optString("research_reason","Technical analysis not performed"),12,MUTED,false);JSONArray imported=r.optJSONArray("calendar_events");if(imported!=null)for(int z=0;z<imported.length();z++){JSONObject event=imported.optJSONObject(z);if(event!=null)label(c,"Imported meeting: "+event.optString("meeting_date")+" • "+event.optString("kind"),12,BLUE,false);}label(c,"Recent news: "+r.optInt("recent_news_count")+" • "+r.optString("sentiment","UNKNOWN")+" (unverified)",12,MUTED,false);if(r.has("sector"))label(c,"Sector: "+r.optString("sector")+(r.has("sector_median_pct")?" • sampled median "+metric(r.optDouble("sector_median_pct"))+"% ("+r.optInt("sector_sample")+" names)":" • insufficient peer sample"),12,MUTED,false);JSONObject fin=r.optJSONObject("financials");if(fin!=null){JSONObject profit=fin.optJSONObject("net_profit");if(profit!=null)label(c,"Net profit ₹"+metric(profit.optDouble("value_crore"))+" Cr • "+profit.optString("period")+(profit.has("yoy_pct")?" • YoY "+metric(profit.optDouble("yoy_pct"))+"%":""),12,MUTED,false);}JSONArray ev=r.optJSONArray("corporate_events");if(ev!=null)for(int j=0;j<ev.length();j++){JSONObject event=ev.optJSONObject(j);if(event!=null)label(c,"Corporate action: "+event.optString("type")+" • "+event.optString("date"),12,BLUE,false);}JSONArray reasons=r.optJSONArray("validation_reasons");if(reasons!=null)for(int j=0;j<reasons.length();j++)label(c,"• "+reasons.optString(j),11,MUTED,false);JSONArray warnings=r.optJSONArray("research_warnings");if(warnings!=null)for(int j=0;j<warnings.length();j++)label(c,"Research gap: "+warnings.optString(j),11,MUTED,false);label(c,r.optString("validation","WATCH ONLY")+" • "+r.optString("timestamp"),11,MUTED,false);
  });
 }
 void newsCard(LinearLayout parent,JSONObject n){
  LinearLayout c=card(parent);label(c,n.optString("symbol")+"  •  UPSTOX",12,TEAL,true);
  TextView headline=label(c,n.optString("heading"),16,INK,true);headline.setMaxLines(2);headline.setEllipsize(android.text.TextUtils.TruncateAt.END);
  label(c,newsTime(n),11,MUTED,false);clickable(c,n.optString("symbol")+" news details",()->detailDialog(n.optString("symbol"),p->{label(p,n.optString("heading"),19,INK,true);label(p,newsTime(n)+" • Upstox",12,MUTED,false);label(p,n.optString("summary","No summary available"),15,INK,false);String url=n.optString("article_link");if(url.startsWith("https://"))action(p,"Read source",()->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url)));}catch(Exception e){Toast.makeText(this,"No browser available",Toast.LENGTH_SHORT).show();}},false);}));
 }
 String newsTime(JSONObject n){long ms=n.optLong("published_time");return ms>0?Instant.ofEpochMilli(ms).atZone(Upstox.IST).format(java.time.format.DateTimeFormatter.ofPattern("dd MMM HH:mm"))+" IST":"Time unavailable";}
 void renderNews(){
  label(body,"News",26,INK,true);label(body,report==null?"No scan yet":report.optString("news_status"),12,MUTED,false);
  EditText search=new EditText(this);search.setSingleLine(true);search.setTextColor(INK);search.setHintTextColor(MUTED);search.setTextSize(15);search.setHint("Search stock name / symbol");search.setContentDescription("Search news by stock");search.setPadding(dp(14),dp(8),dp(14),dp(8));search.setBackground(bg(PANEL,12));search.setText(newsQuery);body.addView(search,new LinearLayout.LayoutParams(-1,dp(48)));
  LinearLayout results=new LinearLayout(this);results.setOrientation(1);body.addView(results);renderNewsResults(results,newsQuery);
  search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int count,int after){}public void onTextChanged(CharSequence s,int a,int before,int count){newsQuery=s.toString();renderNewsResults(results,newsQuery);}public void afterTextChanged(android.text.Editable e){}});
 }
 void renderNewsResults(LinearLayout parent,String query){
  parent.removeAllViews();JSONArray news=report==null?null:report.optJSONArray("news");int count=0;
  if(news!=null)for(int i=0;i<news.length();i++){JSONObject n=news.optJSONObject(i);if(n!=null&&UiPolicy.matchesNews(n,query)){newsCard(parent,n);count++;}}
  if(count==0)label(parent,"No matching news",14,MUTED,false);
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
  if(startButton!=null)startButton.setEnabled(!PaperService.running);if(stopButton!=null)stopButton.setEnabled(PaperService.running);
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
 void showEvents(){
  detailDialog("Corporate events",panel->{
   label(panel,"Provider-reported corporate actions only; earnings dates are not verified.",13,MUTED,false);
   JSONArray rows=report==null?null:report.optJSONArray("rows");int count=0;
   if(rows!=null)for(int i=0;i<rows.length();i++){JSONObject r=rows.optJSONObject(i);if(r==null)continue;JSONArray events=r.optJSONArray("corporate_events");if(events==null)continue;
    for(int j=0;j<events.length();j++){JSONObject e=events.optJSONObject(j);if(e==null)continue;count++;label(panel,r.optString("symbol")+" • "+e.optString("date"),15,INK,true);label(panel,e.optString("type")+" • announced "+e.optString("announcement_date"),12,MUTED,false);}
   }
   if(count==0)label(panel,"No verified dates in the available snapshot. Run a fresh research scan.",13,BLUE,false);
  });
 }
 void renderPaper(){
   label(body,"Paper trading",26,INK,true);label(body,"Paper only • ₹20,000 starting daily allocation • ₹6,000 planned risk",13,MUTED,false);
   paperStatus=label(body,PaperService.state,14,TEAL,true);paperNotifications=label(body,"Checking notification permissions",12,MUTED,false);refreshPaperStatus();
   label(body,"Mandatory checks required • paper only",13,BLUE,false);
   startButton=action(body,"Start session",this::requestPaperStart,true);
   action(body,"Test notification",this::testPaperNotification,false);
   stopButton=action(body,"Stop session",()->{new PaperSessionStore(this).disarm();if(PaperService.running){startService(new Intent(this,PaperService.class).setAction("STOP"));Toast.makeText(this,"Stop requested",Toast.LENGTH_SHORT).show();}else{Toast.makeText(this,"No active paper session",Toast.LENGTH_SHORT).show();}refreshPaperStatus();},false);
   refreshPaperStatus();action(body,"Refresh positions",()->render(),false);
   action(body,"Share paper report",()->worker.submit(()->{try{String reportText=ResearchExports.paper(this).toString(2);runOnUiThread(()->{Intent intent=new Intent(Intent.ACTION_SEND);intent.setType("text/plain");intent.putExtra(Intent.EXTRA_TEXT,reportText);startActivity(Intent.createChooser(intent,"Share private paper report"));});}catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Report unavailable",Toast.LENGTH_SHORT).show());}}),false);
   try(PaperLedger ledger=new PaperLedger(this)){JSONObject summary=ledger.summary();LinearLayout stats=card(body);
    label(stats,"Available paper cash ₹"+number(summary.getDouble("cash")),20,INK,true);
    double cumulative=summary.getDouble("cumulative_realized_pnl");label(stats,"Cumulative P&L ₹"+number(cumulative),16,cumulative>=0?TEAL:RED,true);
    double pnl=summary.getDouble("realized_pnl");label(stats,"Realized P&L ₹"+number(pnl),20,pnl>=0?TEAL:RED,true);
    label(stats,"Closed trades "+summary.getInt("closed")+" • wins "+summary.getInt("wins")+" • estimated ₹200 round-trip costs",12,MUTED,false);
    JSONObject p=ledger.active();LinearLayout c=card(body);
    label(c,p==null?"No open paper position":p.getString("name"),18,INK,true);
    if(p!=null){label(c,p.optString("status","OPEN"),13,BLUE,true);if(!p.isNull("last_bid")){label(c,"Last bid ₹"+number(p.getDouble("last_bid"))+" • "+Instant.ofEpochMilli(p.getLong("last_quote_ms")).atZone(Upstox.IST),12,MUTED,false);}label(c,"Entry ₹"+number(p.getDouble("entry_ask"))+" • lot "+p.getInt("lot"),14,INK,false);label(c,"Stop ₹"+number(p.getDouble("stop"))+" • target ₹"+number(p.getDouble("target")),14,MUTED,false);label(c,"Exit deadline "+Instant.ofEpochMilli(p.getLong("deadline_ms")).atZone(Upstox.IST),12,BLUE,false);if(System.currentTimeMillis()>=p.getLong("deadline_ms"))label(c,"CRITICAL • unresolved exit",14,RED,true);}
   JSONArray h=summary.getJSONArray("history");label(body,"Today's closed positions",19,INK,true);
    for(int i=0;i<h.length();i++){JSONObject x=h.getJSONObject(i);LinearLayout item=card(body);double gain=x.getDouble("pnl");label(item,x.getString("name")+" • "+x.getString("reason"),16,INK,true);label(item,"₹"+number(x.getDouble("entry"))+" → ₹"+number(x.getDouble("exit"))+" • lot "+x.getInt("lot"),13,MUTED,false);label(item,"Net estimated P&L ₹"+number(gain),15,gain>=0?TEAL:RED,true);label(item,Instant.ofEpochMilli(x.getLong("exit_ms")).atZone(Upstox.IST).toString(),11,MUTED,false);}
   }catch(Exception e){label(body,"Position database unavailable",14,RED,true);}
 }
 void renderRejected(){
   label(body,"Rejected trades",26,INK,true);
   label(body,"Latest 250 decisions • IST",12,MUTED,false);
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

