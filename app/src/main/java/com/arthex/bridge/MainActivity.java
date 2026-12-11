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
 LinearLayout root,body,nav; TextView live; JSONObject report; String page="Overview"; boolean busy; final ExecutorService worker=Executors.newSingleThreadExecutor();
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
 }
 void render(){body.removeAllViews();nav.removeAllViews();for(String n:new String[]{"Overview","Scanner","News","Settings"}){Button b=new Button(this);b.setAllCaps(false);b.setText(n);b.setTextSize(12);b.setTextColor(n.equals(page)?TEAL:MUTED);b.setBackgroundColor(BG);nav.addView(b,new LinearLayout.LayoutParams(0,dp(52),1));b.setOnClickListener(v->{page=n;render();});}
   if(page.equals("Settings")){label(body,"Provider & security",24,INK,true);LinearLayout c=card(body);label(c,"Upstox • encrypted local token",17,INK,true);label(c,"No GitHub market-data uploads. No order routes. Existing token retained if installed as a compatible update.",13,MUTED,false);action(c,"Open provider diagnostics",()->startActivity(new Intent(this,DiagnosticsActivity.class)),true);LinearLayout u=card(body);label(u,"Software updates",18,INK,true);label(u,"Private GitHub Releases • signed APKs",13,MUTED,false);action(u,"Check for app updates",()->startActivity(new Intent(this,UpdateActivity.class)),true);return;}
   if(page.equals("News")){label(body,"Market brief",26,INK,true);label(body,report==null?"Run a scan to retrieve news.":report.optString("news_status"),13,MUTED,false);JSONArray news=report==null?null:report.optJSONArray("news");if(news!=null)for(int i=0;i<news.length();i++){JSONObject n=news.optJSONObject(i);LinearLayout c=card(body);label(c,n.optString("symbol")+"  /  UPSTOX",12,TEAL,true);label(c,n.optString("heading"),17,INK,true);label(c,n.optString("summary"),14,MUTED,false);label(c,Instant.ofEpochMilli(n.optLong("published_time")).atZone(Upstox.IST).toString(),11,MUTED,false);}return;}
   if(page.equals("Overview")){label(body,"Your research desk",26,INK,true);LinearLayout c=card(body);label(c,"DAILY PAPER ALLOCATION",12,MUTED,true);label(c,"₹20,000",38,TEAL,true);label(c,"₹6,000 planned stop-risk ceiling  •  1 position max",13,MUTED,false);label(c,"No simulated entries enabled in this build",13,BLUE,true);
     LinearLayout s=card(body);label(s,"Market coverage",19,INK,true);label(s,report==null?"— / —":report.optInt("received")+" / "+report.optInt("universe"),30,INK,true);label(s,report==null?"Not scanned yet":report.optString("status")+" • "+report.optString("as_of"),12,MUTED,false);
     if(report!=null){label(s,report.optString("decision"),12,BLUE,true);if(!report.optString("error").isEmpty())label(s,report.optString("error"),13,RED,false);}
     action(body,busy?"Scan running…":"Run market scan",()->scan(),true);label(body,"Research signals are not trade recommendations. Quotes are provider snapshots; exchange freshness is not independently confirmed.",13,MUTED,false);
   }else{label(body,"Market scanner",26,INK,true);label(body,"Ranked by absolute move versus previous close; watchlist, not breakout confirmation.",13,MUTED,false);action(body,busy?"Scan running…":"Refresh scanner",()->scan(),true);}
   JSONArray rows=report==null?null:report.optJSONArray("rows");if(rows!=null){label(body,page.equals("Overview")?"Leading movers":"Ranked underlyings",19,INK,true);for(int i=0;i<Math.min(rows.length(),page.equals("Overview")?5:rows.length());i++){JSONObject r=rows.optJSONObject(i);if(r==null)continue;LinearLayout c=card(body);double pct=r.optDouble("pct");label(c,String.format(Locale.ENGLISH,"%02d   %s",i+1,r.optString("symbol")),17,INK,true);label(c,"₹"+number(r.optDouble("last"))+"    "+(pct>=0?"+":"")+number(pct)+"%",22,pct>=0?TEAL:RED,true);label(c,"WATCH • "+r.optString("timestamp"),11,MUTED,false);}}
 }
 void scan(){if(busy)return;busy=true;live.setText("SCANNING • starting");render();worker.submit(()->{try{JSONObject r=Research.run(new Vault(this),m->runOnUiThread(()->live.setText(m)));runOnUiThread(()->{report=r;busy=false;live.setText("SCAN FINISHED • WATCH ONLY");render();});}catch(Exception e){runOnUiThread(()->{busy=false;report=null;live.setText("SCAN BLOCKED • "+(e instanceof java.io.IOException?e.getMessage():"check provider token or data"));render();});}});}
 @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
