package com.arthex.bridge;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;

/** Imports an explicitly selected private dataset; never submits orders or exports broker data. */
public final class ReplayActivity extends Activity {
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private TextView output;private Button pick,export;private EditText holdout;private android.net.Uri manifestUri;
 @Override public void onCreate(Bundle b){
  super.onCreate(b);getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);
  ScrollView scroll=new ScrollView(this);LinearLayout panel=new LinearLayout(this);panel.setOrientation(1);panel.setPadding((int)(16*getResources().getDisplayMetrics().density),(int)(16*getResources().getDisplayMetrics().density),(int)(16*getResources().getDisplayMetrics().density),(int)(16*getResources().getDisplayMetrics().density));panel.setBackgroundColor(MainActivity.BG);scroll.addView(panel);setContentView(scroll);
  TextView title=new TextView(this);title.setText("Historical replay");title.setTextSize(23);title.setTextColor(MainActivity.INK);panel.addView(title);
  TextView note=new TextView(this);note.setText("Import timestamped option quote CSV. Imported validation flags are not independently verified. No historical data is bundled.");note.setTextColor(MainActivity.MUTED);panel.addView(note);
  holdout=new EditText(this);holdout.setHint("Optional holdout start YYYY-MM-DD (compare policies)");holdout.setTextColor(MainActivity.INK);holdout.setHintTextColor(MainActivity.MUTED);panel.addView(holdout);
  pick=new Button(this);pick.setText("Choose CSV");panel.addView(pick);pick.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("text/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,40);});
  Button coverage=new Button(this);coverage.setText("Historical universe coverage check");panel.addView(coverage);coverage.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("text/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,42);});
  export=new Button(this);export.setText("Export private forward quote audit");panel.addView(export);
  export.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("Selected-position evidence only").setMessage("Exports locally captured Upstox bid/ask samples for your own private analysis. Not full-universe historical coverage. Do not upload or publicly redistribute. Alternative exits beyond the original position are not captured.").setNegativeButton("Cancel",null).setPositiveButton("Choose private file",(d,w)->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("text/csv");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"ARTHEX_private_forward_audit.csv");startActivityForResult(i,41);}).show());
  worker.submit(()->{try(QuoteJournal j=new QuoteJournal(this)){int n=j.count();runOnUiThread(()->{if(!isFinishing())export.setText("Export private quote audit ("+n+" rows)");});}catch(Exception ignored){}});
  Button bench=new Button(this);bench.setText("Scanner & background diagnostics");panel.addView(bench);bench.setOnClickListener(v->output.setText(new RunDiagnostics(this).summary()));
  output=new TextView(this);output.setTextColor(MainActivity.INK);output.setTextIsSelectable(true);output.setText("Option quote CSV header:\n"+HistoricalReplay.HEADER+"\n\nUnderlying candle CSV header:\n"+SignalReplay.HEADER);panel.addView(output);
 }
 @Override protected void onActivityResult(int req,int result,Intent data){
  super.onActivityResult(req,result,data);
  if(req==42&&result==RESULT_OK&&data!=null&&data.getData()!=null){manifestUri=data.getData();output.setText("Manifest selected. Now choose option quote CSV. Required manifest header: "+HistoricalCoverage.HEADER);Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("text/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,43);return;}
  if(req==43&&result==RESULT_OK&&data!=null&&data.getData()!=null&&manifestUri!=null){android.net.Uri manifest=manifestUri,quotes=data.getData();manifestUri=null;pick.setEnabled(false);
   worker.submit(()->{String msg;try(InputStream mi=getContentResolver().openInputStream(manifest);InputStream qi=getContentResolver().openInputStream(quotes)){if(mi==null||qi==null)throw new IOException("File unavailable");msg=HistoricalCoverage.analyze(new InputStreamReader(mi,StandardCharsets.UTF_8),new InputStreamReader(qi,StandardCharsets.UTF_8));}catch(Exception e){msg="Coverage check blocked: invalid or missing CSV.";}String text=msg;runOnUiThread(()->{if(!isFinishing()){output.setText(text);pick.setEnabled(true);}});});return;}
  if(req==41&&result==RESULT_OK&&data!=null&&data.getData()!=null){
   android.net.Uri target=data.getData();export.setEnabled(false);worker.submit(()->{
    String msg;try(QuoteJournal j=new QuoteJournal(this);OutputStream stream=getContentResolver().openOutputStream(target,"wt")){
     if(stream==null)throw new IOException("Destination unavailable");try(Writer writer=new OutputStreamWriter(stream,StandardCharsets.UTF_8)){j.export(writer);}msg="Private selected-position audit exported; not an all-market backtest.";
    }catch(Exception e){msg="Export failed; check destination. Partial file may exist.";}
    String text=msg;runOnUiThread(()->{if(!isFinishing()){output.setText(text);export.setEnabled(true);}});
   });return;
  }
  if(req!=40||result!=RESULT_OK||data==null||data.getData()==null)return;
  pick.setEnabled(false);output.setText("Replaying imported evidence…");
  android.net.Uri uri=data.getData();String split=holdout.getText().toString().trim();worker.submit(()->{
   String message;
   try(InputStream input=getContentResolver().openInputStream(uri)){
    if(input==null)throw new IOException("File unavailable");
    BufferedReader reader=new BufferedReader(new InputStreamReader(input,StandardCharsets.UTF_8));reader.mark(4096);String header=HistoricalReplay.boundedLine(reader);reader.reset();
    if(SignalReplay.HEADER.equals(header))message=SignalReplay.run(reader,split.isEmpty()?null:java.time.LocalDate.parse(split));
    else message=split.isEmpty()?HistoricalReplay.run(reader).report():HistoricalReplay.compare(reader,java.time.LocalDate.parse(split));
   }catch(Exception e){message="Replay blocked: "+e.getClass().getSimpleName()+". Check chronological CSV and evidence schema.";}
   final String resultText=message;runOnUiThread(()->{if(!isFinishing()){output.setText(resultText);pick.setEnabled(true);}});
  });
 }
 @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
