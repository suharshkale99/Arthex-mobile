package com.arthex.bridge;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.WindowManager;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Private research tools, independently from automated entry decisions. */
public final class ResearchHubActivity extends Activity {
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private TextView output;private EditText filter;private Button importCsv;private boolean busy;
 private LinearLayout panel,root,events;
 private int dp(int x){return (int)(getResources().getDisplayMetrics().density*x+.5f);}
 private void action(String text,Runnable fn){Button b=new Button(this);b.setAllCaps(false);b.setTextSize(13);b.setBackgroundTintList(null);b.setText(text);b.setTextColor(MainActivity.INK);android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setColor(MainActivity.SOFT);bg.setCornerRadius(dp(12));android.graphics.drawable.GradientDrawable off=new android.graphics.drawable.GradientDrawable();off.setColor(MainActivity.DISABLED);off.setCornerRadius(dp(12));android.graphics.drawable.StateListDrawable states=new android.graphics.drawable.StateListDrawable();states.addState(new int[]{-android.R.attr.state_enabled},off);states.addState(new int[]{},bg);b.setBackground(states);b.setMinHeight(dp(48));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(4),0,dp(4));panel.addView(b,lp);b.setOnClickListener(v->fn.run());}
 private TextView label(String text,int size,int color){TextView t=new TextView(this);t.setText(text);t.setTextColor(color);t.setTextSize(MainActivity.compactSize(size));panel.addView(t);return t;}
 interface Job{String run()throws Exception;}
 private void work(Job task){if(busy)return;busy=true;output.setText("Loading…");worker.submit(()->{String msg;try{msg=task.run();}catch(Exception e){msg="Research unavailable: "+e.getClass().getSimpleName()+". Existing data retained.";}String result=msg;runOnUiThread(()->{busy=false;if(!isFinishing()&&!isDestroyed())output.setText(result);});});}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);ScrollView scroll=new ScrollView(this);panel=new LinearLayout(this);panel.setOrientation(1);panel.setPadding(dp(16),dp(16),dp(16),dp(16));panel.setBackgroundColor(MainActivity.BG);scroll.addView(panel);setContentView(scroll);
  action("‹ Settings",this::finish);label("Research & performance",24,MainActivity.INK);label("Private research • paper only",13,MainActivity.GOLD);
  label("Performance",18,MainActivity.INK);
  action("Paper performance report",()->work(()->PerformanceReport.report(this)));
  action("Observed missed movers",()->work(()->{try(OpportunityAudit a=new OpportunityAudit(this)){return a.report();}}));
  label("Agent research",18,MainActivity.INK);
  action("Agent coverage & evidence",()->work(()->ResearchExports.agents(this).toString(2)));
  action("Early gap research",()->work(()->{
   JSONObject snapshot=new ScanStore(this).load();if(snapshot==null)return "No saved scan";
   StringBuilder text=new StringBuilder("Opening-range shadow research only — not trade signals\n");
   JSONArray rows=snapshot.getJSONArray("rows");int count=0;
   for(int i=0;i<rows.length();i++){JSONObject r=rows.getJSONObject(i);if(!r.has("early_gap_state")||r.isNull("early_gap_pct"))continue;
    if(count++==30)break;text.append(String.format(Locale.ROOT,"\n%s  %+.2f%%  %s\n%s",r.optString("symbol"),r.optDouble("early_gap_pct"),r.optString("early_gap_side"),r.optString("early_gap_state")));
   }
   return text.append("\n\nFull entry gates remain unchanged.").toString();
  }));
  action("AI research sync",()->startActivity(new Intent(this,RemoteReviewActivity.class)));
  root=panel;action("Calendar & board meetings",()->events.setVisibility(events.getVisibility()==android.view.View.VISIBLE?android.view.View.GONE:android.view.View.VISIBLE));
  events=new LinearLayout(this);events.setOrientation(1);root.addView(events);events.setVisibility(android.view.View.GONE);panel=events;
  label("Board meetings & results",20,MainActivity.INK);label("Import the NSE board-meetings CSV. Generic meetings are not confirmed earnings dates.",13,MainActivity.MUTED);
  action("Open official NSE calendar",()->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(EventCalendar.SOURCE)));}catch(Exception e){output.setText("Browser unavailable.");}});
  importCsv=new Button(this);importCsv.setAllCaps(false);importCsv.setText("Import official CSV");panel.addView(importCsv);
  importCsv.setOnClickListener(v->{if(busy)return;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,60);});
  filter=new EditText(this);filter.setSingleLine(true);filter.setTextSize(13);filter.setHint("Search symbol or company");filter.setTextColor(MainActivity.INK);filter.setHintTextColor(MainActivity.MUTED);panel.addView(filter);
  action("Show upcoming meetings",()->{String query=filter.getText().toString();work(()->calendar(query));});
  panel=root;output=label("Choose a report or import a calendar.",14,MainActivity.INK);output.setTextIsSelectable(true);
 }
 private String calendar(String query)throws Exception{
  JSONObject data=new EventStore(this).load();long imported=data.optLong("imported_ms");if(imported==0)return "No calendar was imported. Open the official NSE page and download its CSV.";
  LocalDate today=LocalDate.now(Upstox.IST);JSONArray rows=data.getJSONArray("events");StringBuilder b=new StringBuilder("Imported NSE-format calendar • not independently authenticated\nImported: "+Instant.ofEpochMilli(imported).atZone(Upstox.IST)+"\nCheck amendments on the exchange before relying on a meeting.\n");
  int count=0;String q=query.trim().toLowerCase(Locale.ROOT);
  for(int i=0;i<rows.length();i++){JSONObject x=rows.getJSONObject(i);if(LocalDate.parse(x.getString("meeting_date")).isBefore(today))continue;if(!(x.optString("symbol")+" "+x.optString("company")).toLowerCase(Locale.ROOT).contains(q))continue;
   if(count++>=100){b.append("\nMore entries; use search.");break;}
   b.append("\n").append(x.optString("meeting_date")).append(" • ").append(x.optString("symbol")).append("\n").append(x.optString("kind")).append("\n").append(x.optString("purpose")).append("\nPublished: ").append(x.optString("announced_ist")).append(" IST\n");
  }
  return count==0?b.append("\nNo upcoming matching meetings in this import. This does not prove no events.").toString():b.toString();
 }
 @Override protected void onActivityResult(int req,int res,Intent data){super.onActivityResult(req,res,data);if(req!=60||res!=RESULT_OK||data==null||data.getData()==null)return;android.net.Uri uri=data.getData();
  work(()->{try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("No file");List<EventCalendar.Event> rows=EventCalendar.read(new InputStreamReader(in,StandardCharsets.UTF_8),LocalDateTime.now(Upstox.IST));new EventStore(this).save(rows,System.currentTimeMillis());return "Imported "+rows.size()+" unique meeting records.\n"+calendar("");}});
 }
 @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
