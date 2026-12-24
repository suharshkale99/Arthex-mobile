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
 static final int BG=0xff071426,PANEL=0xff10233d,INK=0xffeef2fa,MUTED=0xffa4b5ce,GOLD=0xffd9b765,TEAL=0xff70dba9,RED=0xffff8797,BLUE=0xff91b8ff;
 static final int LINE=0xff263b55,SOFT=0xff203650,DISABLED=0xff414852;
 static int compactSize(int size){return size>=24?size-3:size>=18?size-2:size>=14?size-1:Math.max(11,size);}
 static int pnlColor(double pnl){return pnl>0?TEAL:pnl<0?RED:INK;}
 LinearLayout root,body,nav; ScrollView scroll; NavIcon settingsIcon; TextView live,homeStatus; String settingsFrom="Overview",rejectedFrom="Paper"; boolean advancedOpen; String stockQuery=""; int stockLimit=30; JSONObject report; String page="Overview"; boolean busy,cacheReading,restored; long seenRevision=-1; String scanError=""; final ExecutorService worker=Executors.newSingleThreadExecutor();
 int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 GradientDrawable bg(int c,int radius){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(radius));return d;}
 GradientDrawable outline(int c,int radius,int border){GradientDrawable d=bg(c,radius);d.setStroke(dp(1),border);return d;}
 LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
 LinearLayout row(LinearLayout parent){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);parent.addView(r,new LinearLayout.LayoutParams(-1,-2));return r;}
 void line(LinearLayout p){View v=new View(this);v.setBackgroundColor(LINE);p.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));}
 void section(String title){TextView t=label(body,title,19,INK,true);t.setPadding(0,dp(16),0,dp(5));}
 void metricTile(LinearLayout r,String name,String value,int color){LinearLayout c=column();c.setPadding(dp(13),dp(12),dp(12),dp(12));c.setBackground(outline(PANEL,15,LINE));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),dp(3),dp(3),dp(3));r.addView(c,lp);label(c,name,12,MUTED,false);TextView amount=label(c,value,22,color,true);amount.setMaxLines(1);amount.setAutoSizeTextTypeUniformWithConfiguration(12,20,1,android.util.TypedValue.COMPLEX_UNIT_SP);}
 void listLink(LinearLayout parent,String title,String subtitle,Runnable click){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);r.setPadding(dp(2),dp(12),dp(2),dp(12));r.setMinimumHeight(dp(52));parent.addView(r,new LinearLayout.LayoutParams(-1,-2));LinearLayout main=column();r.addView(main,new LinearLayout.LayoutParams(0,-2,1));label(main,title,15,INK,true);if(!subtitle.isEmpty())label(main,subtitle,12,MUTED,false);label(r,"›",24,GOLD,false);clickable(r,title,click);line(parent);}
 void go(String target){if(!page.equals(target)){page=target;scroll.scrollTo(0,0);render();}}
 void openSettings(){if(page.equals("Settings"))go(settingsFrom);else{settingsFrom=page;go("Settings");}}
 void openDecisions(){rejectedFrom=page;go("Rejected");}
 @Override public void onBackPressed(){if(page.equals("Settings")){go(settingsFrom);return;}if(page.equals("Rejected")){go(rejectedFrom);return;}if(!page.equals("Overview")){go("Overview");return;}super.onBackPressed();}

 TextView label(LinearLayout parent,String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextColor(color);v.setTextSize(compactSize(size));v.setPadding(0,dp(3),0,dp(3));if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);parent.addView(v);return v;}
 LinearLayout card(LinearLayout parent){LinearLayout c=new LinearLayout(this);c.setOrientation(1);c.setBackground(outline(PANEL,18,LINE));c.setPadding(dp(16),dp(14),dp(16),dp(14));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(6),0,dp(8));parent.addView(c,lp);return c;}
 Button action(LinearLayout parent,String s,Runnable r,boolean primary){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextSize(13);b.setBackgroundTintList(null);b.setTextColor(new android.content.res.ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{0xffa1a6ae,primary?BG:INK}));android.graphics.drawable.StateListDrawable states=new android.graphics.drawable.StateListDrawable();states.addState(new int[]{-android.R.attr.state_enabled},bg(DISABLED,14));states.addState(new int[]{},bg(primary?GOLD:SOFT,14));b.setBackground(states);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);b.setMinHeight(dp(48));lp.setMargins(0,dp(6),0,dp(6));parent.addView(b,lp);b.setOnClickListener(v->r.run());return b;}
 String number(double d){return String.format(Locale.ENGLISH,"%,.2f",d);}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
   root=column();root.setPadding(dp(14),dp(7),dp(14),dp(5));root.setBackgroundColor(BG);setContentView(root);
   LinearLayout top=row(root);top.setPadding(dp(2),dp(3),dp(2),dp(7));LinearLayout brand=column();top.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
   label(brand,"ARTHEX · PAPER",21,GOLD,true);live=label(brand,"Ready",11,MUTED,true);live.setMaxLines(2);live.setEllipsize(android.text.TextUtils.TruncateAt.END);
   settingsIcon=new NavIcon(this,5,false);settingsIcon.setContentDescription("Settings");settingsIcon.setTooltipText("Settings");settingsIcon.setFocusable(true);settingsIcon.setClickable(true);settingsIcon.setBackground(outline(PANEL,14,LINE));top.addView(settingsIcon,new LinearLayout.LayoutParams(dp(48),dp(48)));settingsIcon.setOnClickListener(v->openSettings());
   line(root);
   scroll=new ScrollView(this);scroll.setFillViewport(true);body=column();body.setPadding(0,dp(10),0,dp(12));scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
   line(root);nav=new LinearLayout(this);nav.setGravity(Gravity.CENTER);nav.setPadding(0,dp(5),0,0);root.addView(nav);render();
   restoreScan();recoverSession();
 }
 void render(){
   body.removeAllViews();nav.removeAllViews();homeStatus=null;paperStatus=null;paperNotifications=null;startButton=null;stopButton=null;
   String[] names={"Overview","Scanner","Paper","News"},titles={"Home","Scan","Paper","News"};int[] kinds={0,1,2,4};
   for(int i=0;i<names.length;i++){String n=names[i];boolean active=n.equals(page);LinearLayout tab=column();tab.setGravity(Gravity.CENTER);tab.setBackground(bg(active?SOFT:BG,14));NavIcon icon=new NavIcon(this,kinds[i],active);icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);tab.addView(icon,new LinearLayout.LayoutParams(-1,dp(32)));
    TextView caption=label(tab,titles[i],10,active?GOLD:MUTED,active);caption.setGravity(Gravity.CENTER);caption.setPadding(0,0,0,dp(4));caption.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);tab.setContentDescription(titles[i]+(active?", selected":""));tab.setSelected(active);tab.setFocusable(true);tab.setClickable(true);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,Math.max(dp(52),dp(32)+(int)(18*getResources().getDisplayMetrics().scaledDensity)),1);lp.setMargins(dp(3),0,dp(3),0);nav.addView(tab,lp);tab.setOnClickListener(v->go(n));}
   settingsIcon.setContentDescription(page.equals("Settings")?"Close settings":"Settings");settingsIcon.setSelected(page.equals("Settings"));settingsIcon.invalidate();
   nav.setVisibility(page.equals("Settings")||page.equals("Rejected")?View.GONE:View.VISIBLE);
   if(page.equals("Settings")){renderSettings();return;}
   if(page.equals("Rejected")){renderRejected();return;}
   if(page.equals("Paper")){renderPaper();return;}
   if(page.equals("News")){renderNews();return;}
   if(page.equals("Overview")){renderHome();return;}
   renderScanner();
 }
 String snapshotTime(){if(report==null)return "Not scanned yet";long stamp=report.optLong("saved_ms",report.optLong("completed_ms",0));return stamp>0?Instant.ofEpochMilli(stamp).atZone(Upstox.IST).format(java.time.format.DateTimeFormatter.ofPattern("dd MMM · HH:mm"))+" IST":"Time unavailable";}
 void snapshotStatus(LinearLayout parent){
  label(parent,"Saved scan · "+snapshotTime(),12,BLUE,true);label(parent,"Not a live quote • fresh validation required",11,MUTED,false);
  if(!scanError.isEmpty())label(parent,scanError,12,RED,true);
 }
 void coverage(LinearLayout parent){
  int total=report==null?0:report.optInt("universe");JSONObject intel=report==null?null:report.optJSONObject("intelligence");
  int quotes=report==null?0:report.optInt("received"),technical=intel==null?0:intel.optInt("technical_completed");
  LinearLayout r=row(parent);metricTile(r,"Quotes",total>0?quotes+"/"+total:"—",total>0&&quotes==total?TEAL:INK);metricTile(r,"Technical",total>0?technical+"/"+total:"—",total>0&&technical==total?TEAL:INK);
  if(report!=null){String decision=report.optString("decision");if(!decision.isEmpty()){TextView t=label(parent,decision,12,BLUE,true);t.setMaxLines(3);t.setEllipsize(android.text.TextUtils.TruncateAt.END);}String error=report.optString("error");if(!error.isEmpty())label(parent,error,12,RED,false);}
 }
 void renderHome(){
  label(body,"Dashboard",26,INK,true);
  LinearLayout balance=card(body);
  GradientDrawable hero=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff173454,PANEL});hero.setCornerRadius(dp(18));hero.setStroke(dp(1),LINE);balance.setBackground(hero);
  label(balance,"Available paper cash",13,MUTED,false);
  try(PaperLedger ledger=new PaperLedger(this)){JSONObject p=ledger.summary();JSONObject active=ledger.active();double net=p.getDouble("realized_pnl");
   label(balance,"₹"+number(p.getDouble("cash")),30,GOLD,true);line(balance);
   LinearLayout stats=row(balance);metricTile(stats,"Today's P&L","₹"+number(net),pnlColor(net));metricTile(stats,"Open positions",active==null?"0":"1",INK);
  }catch(Exception e){label(balance,"—",30,MUTED,true);label(balance,"Paper ledger unavailable",12,RED,false);}
  LinearLayout session=card(body);label(session,"Paper session",16,INK,true);homeStatus=label(session,PaperService.state,13,PaperService.running?TEAL:BLUE,false);refreshHomeStatus();
  action(session,"Open paper trading",()->go("Paper"),true);
  section("Market scanner");LinearLayout market=card(body);snapshotStatus(market);coverage(market);action(market,"Open scanner",()->go("Scanner"),false);
  JSONArray rows=report==null?null:report.optJSONArray("rows");
  section("Watchlist · saved scan");if(rows==null||rows.length()==0){LinearLayout empty=card(body);label(empty,"No saved scan",15,MUTED,false);return;}
  for(int i=0;i<Math.min(rows.length(),3);i++){JSONObject r=rows.optJSONObject(i);if(r!=null)stockCard(body,r,i+1);}
 }
 void refreshHomeStatus(){if(homeStatus!=null&&page.equals("Overview")){homeStatus.setText((PaperService.running?"Running · ":"Inactive · ")+PaperService.state);homeStatus.setTextColor(PaperService.running?TEAL:BLUE);}}
 void renderSettings(){
  label(body,"Settings",27,INK,true);
  section("Connections");LinearLayout c=card(body);
  listLink(c,"Market data","Upstox connection and diagnostics",()->startActivity(new Intent(this,DiagnosticsActivity.class)));
  listLink(c,"AI research sync","Private GitHub research summaries",()->startActivity(new Intent(this,RemoteReviewActivity.class)));
  section("App");LinearLayout a=card(body);
  listLink(a,"Notifications","Send a test alert",this::testPaperNotification);
  listLink(a,"Software update","Check for signed app updates",()->startActivity(new Intent(this,UpdateActivity.class)));
  section("Research");LinearLayout x=card(body);
  listLink(x,"Backtesting","Historical candles · no CSV required",()->startActivity(new Intent(this,BacktestActivity.class)));
  listLink(x,"Research & performance","Paper results and agent review",()->startActivity(new Intent(this,ResearchHubActivity.class)));
  listLink(x,advancedOpen?"Hide advanced tools":"Advanced tools","Historical replay and company events",()->{advancedOpen=!advancedOpen;render();});
  if(advancedOpen){listLink(x,"Historical replay","Import authorized data",()->startActivity(new Intent(this,ReplayActivity.class)));listLink(x,"Corporate events","Provider-reported corporate actions",this::showEvents);}
 }
 void renderScanner(){
  label(body,"Scanner",27,INK,true);LinearLayout s=card(body);snapshotStatus(s);coverage(s);
  action(s,busy?"Scanning…":"Deep scan",()->scan(true),true).setEnabled(!busy);action(s,"Quick scan",()->scan(false),false).setEnabled(!busy);
  label(s,"Deep: technical + options · Quick: quote overview",11,MUTED,false);
  LinearLayout decisions=card(body);listLink(decisions,"Trade decisions","Full considered and rejected history",this::openDecisions);
  section("Ranked stocks");
  EditText search=new EditText(this);search.setSingleLine(true);search.setTextColor(INK);search.setHintTextColor(MUTED);search.setHint("Search symbol");search.setContentDescription("Search ranked stocks");search.setText(stockQuery);search.setTextSize(13);search.setPadding(dp(14),dp(5),dp(14),dp(5));search.setBackground(outline(PANEL,13,LINE));body.addView(search,new LinearLayout.LayoutParams(-1,dp(48)));
  LinearLayout results=column();body.addView(results);renderStockResults(results);
  search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int d){}public void onTextChanged(CharSequence s,int a,int b,int c){stockQuery=s.toString();stockLimit=30;renderStockResults(results);}public void afterTextChanged(android.text.Editable e){}});
 }
 void renderStockResults(LinearLayout parent){
  parent.removeAllViews();JSONArray rows=report==null?null:report.optJSONArray("rows");String q=stockQuery.trim().toUpperCase(Locale.ROOT);int matches=0;
  if(rows!=null)for(int i=0;i<rows.length();i++){JSONObject r=rows.optJSONObject(i);if(r==null||!r.optString("symbol").toUpperCase(Locale.ROOT).contains(q))continue;if(matches++<stockLimit)stockCard(parent,r,i+1);}
  if(matches==0)label(parent,rows==null?"Run a scan to see stocks":"No matching stocks",14,MUTED,false);
  if(matches>stockLimit)action(parent,"Show more ("+(matches-stockLimit)+")",()->{stockLimit+=30;renderStockResults(parent);},false);
 }
 private String newsQuery="";
 private Button startButton,stopButton;
 String metric(double d){return Double.isFinite(d)?number(d):"—";}
 void clickable(LinearLayout c,String description,Runnable tap){c.setContentDescription(description);c.setClickable(true);c.setFocusable(true);c.setOnClickListener(v->tap.run());}
 void stockCard(LinearLayout parent,JSONObject r,int rank){
  LinearLayout c=card(parent);c.setPadding(dp(13),dp(10),dp(13),dp(10));
  double pct=r.optDouble("pct");LinearLayout top=row(c);TextView sym=label(top,r.optString("symbol"),16,INK,true);sym.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));label(top,Double.isFinite(pct)?(pct>=0?"+":"")+metric(pct)+"%":"—",15,Double.isFinite(pct)?(pct>=0?TEAL:RED):MUTED,true);
  LinearLayout bottom=row(c);TextView price=label(bottom,"₹"+metric(r.optDouble("last")),13,MUTED,false);price.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
  String state=stockState(r);
  label(bottom,state,12,r.optBoolean("paper_entered")?TEAL:BLUE,true);
  clickable(c,r.optString("symbol")+" details, "+state,()->stockDetails(r));
 }
 String stockState(JSONObject r){JSONArray reasons=r.optJSONArray("validation_reasons");if(r.optBoolean("paper_entered"))return "Paper entry";if("PASS".equals(r.optString("validation"))&&(reasons==null||reasons.length()==0))return "Evidence pass";return r.has("technical_score")?"Watch / reject":"Not analysed";}
 void stockDetails(JSONObject r){
  detailDialog(r.optString("symbol"),c->{
   label(c,"Saved research · not live",12,BLUE,true);label(c,"₹"+metric(r.optDouble("last"))+"  ·  "+metric(r.optDouble("pct"))+"%",23,INK,true);
   label(c,stockState(r),15,r.optBoolean("paper_entered")?TEAL:BLUE,true);
   label(c,r.optString("setup",r.optString("research_reason","Not analysed")),14,MUTED,false);
   if(r.has("technical_score")){label(c,"Direction "+r.optString("side","Unknown")+"  ·  Score "+r.optInt("technical_score")+"/100",13,INK,false);label(c,"Trigger ₹"+metric(r.optDouble("trigger"))+"  ·  Invalidation ₹"+metric(r.optDouble("invalidation")),13,INK,false);}
   JSONObject o=r.optJSONObject("option");if(o!=null)label(c,"Option scenario: "+o.optString("symbol")+" · "+o.optString("expiry"),13,BLUE,false);
   JSONArray reasons=r.optJSONArray("validation_reasons");if(reasons!=null&&reasons.length()>0){label(c,"Why not confirmed",15,INK,true);for(int i=0;i<Math.min(reasons.length(),3);i++)label(c,reasons.optString(i),12,MUTED,false);}
   if(r.has("early_gap_state"))label(c,"Gap research: "+r.optString("early_gap_state"),12,MUTED,false);
   action(c,"Full evidence",()->stockEvidence(r),false);
  });
 }
 void detailDialog(String title,java.util.function.Consumer<LinearLayout> render){
  ScrollView scroll=new ScrollView(this);LinearLayout panel=new LinearLayout(this);panel.setOrientation(1);panel.setPadding(dp(20),dp(8),dp(20),dp(12));panel.setBackgroundColor(PANEL);scroll.addView(panel);render.accept(panel);
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle(title).setView(scroll).setPositiveButton("Close",null).create();
  dialog.show();dialog.getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);
 }
 void stockEvidence(JSONObject r){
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
  label(body,"News",27,INK,true);label(body,report==null?"No scan yet":"Saved scan · "+snapshotTime()+" · "+report.optString("news_status"),12,MUTED,false);
  EditText search=new EditText(this);search.setSingleLine(true);search.setTextColor(INK);search.setHintTextColor(MUTED);search.setTextSize(13);search.setHint("Search stock name / symbol");search.setContentDescription("Search news by stock");search.setPadding(dp(14),dp(8),dp(14),dp(8));search.setBackground(bg(PANEL,12));search.setText(newsQuery);body.addView(search,new LinearLayout.LayoutParams(-1,dp(48)));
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
 private final Runnable paperTick=new Runnable(){public void run(){refreshHomeStatus();refreshPaperStatus();restoreScan();paperUi.postDelayed(this,1000);}};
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
  paperStatus.setText((PaperService.running?"Running · ":"Inactive · ")+state+"\nUpdated "+time+" IST");
  paperStatus.setTextColor(PaperService.running?TEAL:BLUE);
  if(startButton!=null){startButton.setEnabled(!PaperService.running);startButton.setVisibility(PaperService.running?View.GONE:View.VISIBLE);}if(stopButton!=null){stopButton.setEnabled(PaperService.running);stopButton.setVisibility(PaperService.running?View.VISIBLE:View.GONE);}
  NotificationManager nm=getSystemService(NotificationManager.class);NotificationChannel channel=nm.getNotificationChannel("paper_alerts");
  boolean allowed=notificationsAllowed()&&(channel==null||channel.getImportance()!=NotificationManager.IMPORTANCE_NONE);
  paperNotifications.setText(allowed?"Notifications enabled":"Notifications blocked — enable in Android Settings");
  paperNotifications.setTextColor(allowed?MUTED:RED);paperNotifications.setVisibility(allowed?View.GONE:View.VISIBLE);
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
   label(body,"Paper trading",27,INK,true);LinearLayout session=card(body);label(session,"Session",16,INK,true);
   paperStatus=label(session,PaperService.state,14,TEAL,false);paperNotifications=label(session,"Checking notification permissions",12,MUTED,false);
   startButton=action(session,"Start paper session",this::requestPaperStart,true);
   stopButton=action(session,"Stop paper session",()->{new PaperSessionStore(this).disarm();if(PaperService.running){startService(new Intent(this,PaperService.class).setAction("STOP"));Toast.makeText(this,"Stop requested",Toast.LENGTH_SHORT).show();}else{Toast.makeText(this,"No active paper session",Toast.LENGTH_SHORT).show();}refreshPaperStatus();},false);
   label(session,"₹20,000 daily allocation · ₹6,000 planned risk",12,MUTED,false);refreshPaperStatus();
   try(PaperLedger ledger=new PaperLedger(this)){JSONObject summary=ledger.summary();LinearLayout stats=card(body);
    label(stats,"Available paper cash",12,MUTED,false);label(stats,"₹"+number(summary.getDouble("cash")),24,GOLD,true);
    double cumulative=summary.getDouble("cumulative_realized_pnl");label(stats,"Cumulative P&L ₹"+number(cumulative),16,pnlColor(cumulative),true);
    double pnl=summary.getDouble("realized_pnl");label(stats,"Realized P&L ₹"+number(pnl),20,pnlColor(pnl),true);
    label(stats,"Closed trades "+summary.getInt("closed")+" • wins "+summary.getInt("wins")+" • estimated ₹200 round-trip costs",12,MUTED,false);
    JSONObject p=ledger.active();LinearLayout c=card(body);
    label(c,p==null?"No open paper position":p.getString("name"),18,INK,true);
    if(p!=null){label(c,p.optString("status","OPEN"),13,BLUE,true);if(!p.isNull("last_bid")){label(c,"Last bid ₹"+number(p.getDouble("last_bid"))+" • "+Instant.ofEpochMilli(p.getLong("last_quote_ms")).atZone(Upstox.IST),12,MUTED,false);}label(c,"Entry ₹"+number(p.getDouble("entry_ask"))+" • lot "+p.getInt("lot"),14,INK,false);label(c,"Stop ₹"+number(p.getDouble("stop"))+" • target ₹"+number(p.getDouble("target")),14,MUTED,false);label(c,"Exit deadline "+Instant.ofEpochMilli(p.getLong("deadline_ms")).atZone(Upstox.IST),12,BLUE,false);if(System.currentTimeMillis()>=p.getLong("deadline_ms"))label(c,"CRITICAL • unresolved exit",14,RED,true);}
   JSONArray h=summary.getJSONArray("history");label(body,"Today's closed positions",19,INK,true);
    for(int i=0;i<h.length();i++){JSONObject x=h.getJSONObject(i);LinearLayout item=card(body);double gain=x.getDouble("pnl");label(item,x.getString("name")+" • "+x.getString("reason"),16,INK,true);label(item,"₹"+number(x.getDouble("entry"))+" → ₹"+number(x.getDouble("exit"))+" • lot "+x.getInt("lot"),13,MUTED,false);label(item,"Net estimated P&L ₹"+number(gain),15,pnlColor(gain),true);label(item,Instant.ofEpochMilli(x.getLong("exit_ms")).atZone(Upstox.IST).toString(),11,MUTED,false);}
   }catch(Exception e){label(body,"Position database unavailable",14,RED,true);}
   paperMenu();
 }
 void paperMenu(){
   LinearLayout menu=card(body);listLink(menu,"Trade decisions","Considered and rejected trades",this::openDecisions);listLink(menu,"More actions","Refresh, test alert or share report",this::paperMore);
 }
 void paperMore(){
  new AlertDialog.Builder(this).setTitle("Paper tools").setItems(new String[]{"Refresh positions","Test notification","Share paper report"},(d,i)->{
   if(i==0)render();else if(i==1)testPaperNotification();else worker.submit(()->{try{String reportText=ResearchExports.paper(this).toString(2);runOnUiThread(()->{Intent intent=new Intent(Intent.ACTION_SEND);intent.setType("text/plain");intent.putExtra(Intent.EXTRA_TEXT,reportText);startActivity(Intent.createChooser(intent,"Share private paper report"));});}catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Report unavailable",Toast.LENGTH_SHORT).show());}});
  }).show();
 }
 void renderRejected(){
   action(body,"‹ Back",()->go(rejectedFrom),false);label(body,"Trade decisions",26,INK,true);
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
   for(int i=0;i<3;i++){TextView v=new TextView(this);v.setText(values[i]);v.setTextColor(header?GOLD:INK);v.setTextSize(11);v.setPadding(dp(3),0,dp(3),0);if(header)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);row.addView(v,new LinearLayout.LayoutParams(0,-2,weights[i]));}
   parent.addView(row);View line=new View(this);line.setBackgroundColor(LINE);parent.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));
 }
 void scan(boolean full){if(busy)return;busy=true;scanError="";live.setText("SCANNING • starting");render();worker.submit(()->{try{JSONObject r=PaperRunner.scan(this,m->runOnUiThread(()->live.setText(m)),full,false);runOnUiThread(()->{busy=false;if(r.optBoolean("snapshot_saved")){report=r;restored=false;seenRevision=new ScanStore(this).revision();scanError="";}else{scanError="Latest scan not saved — "+r.optString("snapshot_error","empty or failed scan")+". Previous snapshot retained.";if(report==null)report=r;}live.setText("SCAN FINISHED • RESEARCH SNAPSHOT");render();});}catch(Exception e){runOnUiThread(()->{busy=false;scanError="Scan failed — previous snapshot retained";live.setText("SCAN BLOCKED • "+(e instanceof java.io.IOException?e.getMessage():"check provider token or data"));render();});}});}
 @Override protected void onDestroy(){paperUi.removeCallbacksAndMessages(null);worker.shutdownNow();super.onDestroy();}
}

