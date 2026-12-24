package com.arthex.bridge;
import android.app.*;
import android.os.*;
import android.text.InputType;
import android.view.WindowManager;
import android.widget.*;
import java.util.concurrent.*;
public final class RemoteReviewActivity extends Activity {
 private final ExecutorService worker=Executors.newSingleThreadExecutor();private RemoteSync sync;private LinearLayout body,setup,root;private TextView status;private EditText repo,token;private CheckBox consent;private Button enable,upload,configure;private boolean busy;
 private int dp(int x){return (int)(getResources().getDisplayMetrics().density*x+.5f);}
 private TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(MainActivity.compactSize(size));t.setTextColor(MainActivity.INK);t.setPadding(0,dp(5),0,dp(5));body.addView(t);return t;}
 private Button button(String s,Runnable r){Button b=new Button(this);b.setAllCaps(false);b.setTextSize(13);b.setBackgroundTintList(null);b.setText(s);b.setTextColor(MainActivity.INK);android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setColor(MainActivity.SOFT);bg.setCornerRadius(dp(12));android.graphics.drawable.GradientDrawable off=new android.graphics.drawable.GradientDrawable();off.setColor(MainActivity.DISABLED);off.setCornerRadius(dp(12));android.graphics.drawable.StateListDrawable states=new android.graphics.drawable.StateListDrawable();states.addState(new int[]{-android.R.attr.state_enabled},off);states.addState(new int[]{},bg);b.setBackground(states);b.setMinHeight(dp(48));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(4),0,dp(4));body.addView(b,lp);b.setOnClickListener(v->r.run());return b;}
 private EditText field(String hint){EditText e=new EditText(this);e.setSingleLine(true);e.setTextSize(13);e.setHint(hint);e.setTextColor(MainActivity.INK);e.setHintTextColor(MainActivity.MUTED);body.addView(e);return e;}
 interface Job{String run()throws Exception;}
 void work(Job j){if(busy)return;busy=true;enable.setEnabled(false);upload.setEnabled(false);status.setText("Working…");worker.submit(()->{String result;try{result=j.run();}catch(Exception e){result="Blocked — check private repository, fine-grained access and connection";}String r=result;runOnUiThread(()->{if(isDestroyed())return;busy=false;status.setText(r);enable.setEnabled(true);upload.setEnabled(sync.enabled());});});}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);sync=new RemoteSync(this);ScrollView scroll=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(1);body.setPadding(dp(16),dp(16),dp(16),dp(16));body.setBackgroundColor(MainActivity.BG);scroll.addView(body);setContentView(scroll);
  button("‹ Settings",this::finish);text("AI research sync",24);text("Private summaries · paper only",14);status=text(sync.status(),14);
  root=body;upload=button("Upload current summary",()->work(()->{try{sync.sync(false);return sync.status();}catch(Exception e){sync.failure(e);throw e;}}));upload.setEnabled(sync.enabled());
  button("Preview exact report",()->work(()->{String data=sync.report().toString(2);runOnUiThread(()->{if(!isDestroyed()){TextView out=new TextView(this);out.setText(data);out.setTextColor(MainActivity.INK);out.setTextIsSelectable(true);ScrollView dialogScroll=new ScrollView(this);dialogScroll.addView(out);AlertDialog d=new AlertDialog.Builder(this).setTitle("Private report preview").setView(dialogScroll).setPositiveButton("Close",null).create();d.show();d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);}});return sync.status();}));
  button("Disable sharing",()->{sync.disable();upload.setEnabled(false);status.setText(sync.status());});
  configure=button(sync.enabled()?"Connection settings":"Hide connection setup",()->{boolean show=setup.getVisibility()!=android.view.View.VISIBLE;setup.setVisibility(show?android.view.View.VISIBLE:android.view.View.GONE);configure.setText(show?"Hide connection setup":"Connection settings");});
  setup=new LinearLayout(this);setup.setOrientation(1);root.addView(setup);body=setup;setup.setVisibility(sync.enabled()?android.view.View.GONE:android.view.View.VISIBLE);
  text("Create a private, initialized repository named arthex-ai-research. Use a separate fine-grained GitHub token scoped only to that repo, Contents: read and write. Never use the Upstox token.",14);
  repo=field("owner/arthex-ai-research");repo.setText(sync.repo());token=field("Separate GitHub token");token.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);token.setSaveEnabled(false);
  consent=new CheckBox(this);consent.setTextColor(MainActivity.INK);consent.setTextSize(13);consent.setText("I authorize private storage of decision labels, public symbols and paper-ledger totals. Git history retains previous summaries; do not make the repository public.");body.addView(consent);
  enable=button("Verify and enable automatic sharing",()->{if(!consent.isChecked()){status.setText("Review and accept the sharing scope first");return;}String r=repo.getText().toString().trim(),t=token.getText().toString().trim();token.setText("");long generation=sync.generation();work(()->{sync.configure(r,t,generation);return sync.status();});});
  body=root;

 }
 @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
