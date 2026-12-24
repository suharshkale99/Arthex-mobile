package com.arthex.bridge;
import android.app.*;
import android.os.*;
import android.text.InputType;
import android.view.WindowManager;
import android.widget.*;
import java.util.concurrent.*;
public final class RemoteReviewActivity extends Activity {
 private final ExecutorService worker=Executors.newSingleThreadExecutor();private RemoteSync sync;private LinearLayout body;private TextView status,preview;private EditText repo,token;private CheckBox consent;private Button enable,upload;private boolean busy;
 private TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(MainActivity.INK);body.addView(t);return t;}
 private Button button(String s,Runnable r){Button b=new Button(this);b.setAllCaps(false);b.setText(s);body.addView(b);b.setOnClickListener(v->r.run());return b;}
 private EditText field(String hint){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setTextColor(MainActivity.INK);e.setHintTextColor(MainActivity.MUTED);body.addView(e);return e;}
 interface Job{String run()throws Exception;}
 void work(Job j){if(busy)return;busy=true;enable.setEnabled(false);upload.setEnabled(false);status.setText("Working…");worker.submit(()->{String result;try{result=j.run();}catch(Exception e){result="Blocked — check private repository, fine-grained access and connection";}String r=result;runOnUiThread(()->{if(isDestroyed())return;busy=false;status.setText(r);enable.setEnabled(true);upload.setEnabled(sync.enabled());});});}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);sync=new RemoteSync(this);ScrollView scroll=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(1);body.setPadding(24,24,24,24);body.setBackgroundColor(MainActivity.BG);scroll.addView(body);setContentView(scroll);
  text("Remote AI review",24);text("Private GitHub snapshot • paper only • no live quote feed",14);status=text(sync.status(),14);
  text("Create a private, initialized repository named arthex-private-research. Use a separate fine-grained GitHub token scoped only to that repo, Contents: read and write. Never use the Upstox token.",14);
  repo=field("owner/arthex-private-research");repo.setText(sync.repo());token=field("Separate GitHub token");token.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);token.setSaveEnabled(false);
  consent=new CheckBox(this);consent.setTextColor(MainActivity.INK);consent.setText("I authorize private storage of decision labels, public symbols and paper-ledger totals. Git history retains previous summaries; do not make the repository public.");body.addView(consent);
  enable=button("Verify and enable automatic sharing",()->{if(!consent.isChecked()){status.setText("Review and accept the sharing scope first");return;}String r=repo.getText().toString().trim(),t=token.getText().toString().trim();token.setText("");long generation=sync.generation();work(()->{sync.configure(r,t,generation);return sync.status();});});
  upload=button("Upload current summary",()->work(()->{try{sync.sync(false);return sync.status();}catch(Exception e){sync.failure(e);throw e;}}));upload.setEnabled(sync.enabled());
  button("Disable sharing",()->{sync.disable();upload.setEnabled(false);status.setText(sync.status());});
  button("Preview exact report",()->work(()->{String data=sync.report().toString(2);runOnUiThread(()->{if(!isDestroyed())preview.setText(data);});return sync.status();}));
  preview=text("Preview before enabling. Nothing is sent automatically until enabled and a paper session runs.",13);preview.setTextIsSelectable(true);
 }
 @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
