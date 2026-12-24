package com.arthex.bridge;
import android.app.*;
import android.os.*;
import android.content.*;
import android.net.Uri;
import android.provider.Settings;
import android.text.InputType;
import android.widget.*;
import java.util.concurrent.*;
public final class UpdateActivity extends Activity {
 final ExecutorService worker=Executors.newSingleThreadExecutor();Updater updater;LinearLayout body;TextView status,notes;EditText secret;Button update,check,save,remove;ProgressBar bar;Updater.Release release;boolean busy,ready;
 int dp(int x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
 TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(MainActivity.compactSize(size));t.setTextColor(color);t.setPadding(0,dp(8),0,dp(8));body.addView(t);return t;}
 Button button(String s,Runnable r){Button b=new Button(this);b.setAllCaps(false);b.setTextSize(13);b.setBackgroundTintList(new android.content.res.ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{MainActivity.DISABLED,MainActivity.GOLD}));b.setTextColor(new android.content.res.ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{0xffa1a6ae,MainActivity.BG}));body.addView(b);b.setText(s);b.setOnClickListener(v->r.run());return b;}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);updater=new Updater(this);ScrollView scroll=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(1);body.setBackgroundColor(MainActivity.BG);body.setPadding(dp(22),dp(20),dp(22),dp(20));scroll.addView(body);setContentView(scroll);
   text("Software update",24,MainActivity.INK);try{text("Installed "+updater.installed().versionName,16,MainActivity.GOLD);}catch(Exception ignored){}
   status=text("Checking for signed releases",15,MainActivity.INK);notes=text("",13,MainActivity.MUTED);bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(100);body.addView(bar);
   check=button("Check for updates",()->check());update=button("Update now",()->download());update.setEnabled(false);
   text("Private repository access",18,MainActivity.INK);text("GitHub read-only token • Arthex-mobile only. Not your Upstox token.",13,MainActivity.MUTED);
   secret=new EditText(this);secret.setSingleLine();secret.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);secret.setSaveEnabled(false);secret.setHint("GitHub read-only token");body.addView(secret);
   save=button("Save update access",()->{try{String t=secret.getText().toString().trim();if(!t.startsWith("github_pat_")||t.matches(".*\\s.*"))throw new IllegalArgumentException();updater.vault.put("github_read",t);secret.setText("");check();}catch(Exception e){status.setText("Enter a fine-grained GitHub token");}});
   remove=button("Remove update access",()->{try{updater.vault.put("github_read","");secret.setText("");release=null;ready=false;update.setEnabled(false);status.setText("Update access removed");}catch(Exception e){status.setText("Could not clear access");}});
   button("Create read-only token",()->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/settings/personal-access-tokens/new"))));check();
 }
 void lock(boolean b){busy=b;check.setEnabled(!b);save.setEnabled(!b);remove.setEnabled(!b);update.setEnabled(!b&&(release!=null||ready));}
 void check(){if(busy)return;release=null;ready=false;notes.setText("");bar.setProgress(0);status.setText("Checking GitHub Releases…");lock(true);worker.submit(()->{try{Updater.Release r=updater.check();runOnUiThread(()->{release=r;status.setText(r==null?"No newer compatible release listed":"Update available: "+r.version);notes.setText(r==null?"":r.notes.substring(0,Math.min(r.notes.length(),2000)));update.setText("Update now");lock(false);});}catch(Exception e){runOnUiThread(()->{status.setText(e instanceof java.io.IOException?e.getMessage():"Update check failed");lock(false);});}});}
 void download(){if(busy)return;if(ready){install();return;}Updater.Release r=release;if(r==null)return;lock(true);status.setText("Downloading and verifying APK…");worker.submit(()->{try{updater.download(r,p->runOnUiThread(()->bar.setProgress(p)));runOnUiThread(()->{ready=true;status.setText("Verified APK ready for Android installation");update.setText("Install verified update");lock(false);install();});}catch(Exception e){runOnUiThread(()->{ready=false;status.setText(e instanceof java.io.IOException?e.getMessage():"APK verification failed");lock(false);});}});}
 void install(){try{if(!getPackageManager().canRequestPackageInstalls()){status.setText("Allow installation from ARTHEX, then tap Install verified update");startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));return;}updater.install(i->startActivity(i));}catch(Exception e){status.setText("Installation unavailable; check APK and permission");}}
 @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
