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
 private TextView output;private Button pick;private EditText holdout;
 @Override public void onCreate(Bundle b){
  super.onCreate(b);getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);
  ScrollView scroll=new ScrollView(this);LinearLayout panel=new LinearLayout(this);panel.setOrientation(1);panel.setPadding(24,24,24,24);panel.setBackgroundColor(MainActivity.BG);scroll.addView(panel);setContentView(scroll);
  TextView title=new TextView(this);title.setText("Historical replay");title.setTextSize(26);title.setTextColor(MainActivity.INK);panel.addView(title);
  TextView note=new TextView(this);note.setText("Import timestamped option quote CSV. Imported validation flags are not independently verified. No historical data is bundled.");note.setTextColor(MainActivity.MUTED);panel.addView(note);
  holdout=new EditText(this);holdout.setHint("Optional holdout start YYYY-MM-DD (compare policies)");holdout.setTextColor(MainActivity.INK);holdout.setHintTextColor(MainActivity.MUTED);panel.addView(holdout);
  pick=new Button(this);pick.setText("Choose CSV");panel.addView(pick);pick.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("text/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,40);});
  output=new TextView(this);output.setTextColor(MainActivity.INK);output.setTextIsSelectable(true);output.setText("Option quote CSV header:\n"+HistoricalReplay.HEADER+"\n\nUnderlying candle CSV header:\n"+SignalReplay.HEADER);panel.addView(output);
 }
 @Override protected void onActivityResult(int req,int result,Intent data){
  super.onActivityResult(req,result,data);if(req!=40||result!=RESULT_OK||data==null||data.getData()==null)return;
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
