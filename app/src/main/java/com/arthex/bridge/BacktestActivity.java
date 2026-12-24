package com.arthex.bridge;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.*;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.concurrent.*;

/** On-device read-only historical research; existing token remains in the encrypted vault. */
public final class BacktestActivity extends Activity {
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private LinearLayout body;private TextView status,result;private Button fromButton,toButton,run,cancel;private Spinner scope;private LocalDate from,to;private Future<?> task;private int generation;private boolean busy;
 private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 private TextView text(LinearLayout parent,String value,int size,int color){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,dp(5),0,dp(5));parent.addView(t);return t;}
 private Button button(LinearLayout parent,String label,boolean primary,Runnable action){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextSize(13);b.setMinHeight(dp(48));b.setBackgroundTintList(new android.content.res.ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{MainActivity.DISABLED,primary?MainActivity.GOLD:MainActivity.SOFT}));b.setTextColor(new android.content.res.ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{MainActivity.MUTED,primary?MainActivity.BG:MainActivity.INK}));parent.addView(b);b.setOnClickListener(v->action.run());return b;}
 private LinearLayout card(){LinearLayout c=new LinearLayout(this);c.setOrientation(1);c.setPadding(dp(13),dp(10),dp(13),dp(10));android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setColor(MainActivity.PANEL);bg.setCornerRadius(dp(16));bg.setStroke(dp(1),MainActivity.LINE);c.setBackground(bg);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(6),0,dp(6));body.addView(c,lp);return c;}
 @Override public void onCreate(Bundle saved){
  super.onCreate(saved);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);body=new LinearLayout(this);body.setOrientation(1);body.setPadding(dp(16),dp(12),dp(16),dp(14));body.setBackgroundColor(MainActivity.BG);scroll.addView(body);setContentView(scroll);
  LocalDate today=LocalDate.now(Upstox.IST);to=today;from=today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));if(from.getYear()!=today.getYear())from=today.withDayOfYear(1);
  button(body,"‹ Settings",false,this::finish);text(body,"Backtesting",23,MainActivity.GOLD);
  text(body,"Historical technical signals • no options P&L",12,MainActivity.MUTED);
  LinearLayout filters=card();text(filters,"From date",12,MainActivity.MUTED);fromButton=button(filters,from.toString(),false,()->pick(true));
  text(filters,"To date",12,MainActivity.MUTED);toButton=button(filters,to.toString(),false,()->pick(false));
  text(filters,"Universe",12,MainActivity.MUTED);scope=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"All active NSE F&O underlyings","Indices only","F&O stocks only"});adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);scope.setAdapter(adapter);filters.addView(scope);
  text(filters,"Up to 28 calendar days in the current year. Existing Upstox token. Full-universe retrieval can take several minutes.",12,MainActivity.MUTED);
  run=button(filters,"Run Backtest",true,this::start);cancel=button(filters,"Cancel",false,this::cancel);cancel.setEnabled(false);
  LinearLayout report=card();status=text(report,"Ready",13,MainActivity.GOLD);result=text(report,"Select a completed period. Results are historical underlying signals; no paper entries or option returns are simulated.",13,MainActivity.INK);result.setTextIsSelectable(true);
 }
 private void pick(boolean first){LocalDate d=first?from:to;DatePickerDialog dialog=new DatePickerDialog(this,(view,y,m,day)->{LocalDate selected=LocalDate.of(y,m+1,day);if(first){from=selected;fromButton.setText(selected.toString());}else{to=selected;toButton.setText(selected.toString());}},d.getYear(),d.getMonthValue()-1,d.getDayOfMonth());dialog.getDatePicker().setMaxDate(System.currentTimeMillis());dialog.show();}
 private void lock(boolean running){busy=running;run.setEnabled(!running);cancel.setEnabled(running);fromButton.setEnabled(!running);toButton.setEnabled(!running);scope.setEnabled(!running);}
 private void start(){
  if(busy)return;if(PaperService.running){status.setText("Stop the active paper session before backtesting.");return;}
  final Instant now=Instant.now();final LocalDate f=from,t=to;try{AutoBacktest.validateRange(f,t,now);}catch(IllegalArgumentException e){status.setText(e.getMessage());return;}
  final AutoBacktest.Scope selected=AutoBacktest.Scope.values()[scope.getSelectedItemPosition()];final int id=++generation;lock(true);status.setText("Starting historical research…");result.setText("");
  task=worker.submit(()->{String output;try{output=AutoBacktest.run(new AutoBacktest.Provider(new Vault(this)),f,t,selected,now,msg->runOnUiThread(()->{if(!isDestroyed()&&id==generation)status.setText(msg);}));}catch(InterruptedException e){return;}catch(Exception e){output="Backtest blocked: verify your Upstox connection, permissions and historical calendar availability. No results invented.";}final String done=output;runOnUiThread(()->{if(!isDestroyed()&&id==generation){result.setText(done);status.setText("Review report");lock(false);}});});
 }
 private void cancel(){++generation;if(task!=null)task.cancel(true);lock(false);status.setText("Cancelled");result.setText("No completed result for this run.");}
 @Override protected void onStop(){if(busy)cancel();super.onStop();}
 @Override protected void onDestroy(){if(task!=null)task.cancel(true);worker.shutdownNow();super.onDestroy();}
}
