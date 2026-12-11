package com.arthex.bridge;
import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.Color;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
public class DiagnosticsActivity extends Activity {
    private Vault vault;private LinearLayout layout;private TextView status,result;private EditText token,key,expiry;private Spinner tools;private final ExecutorService executor=Executors.newSingleThreadExecutor();private final Handler h=new Handler();private final Runnable refresh=new Runnable(){public void run(){if(status!=null)status.setText("SERVER  •  "+BridgeService.state);h.postDelayed(this,1500);}};
    private static final int INK=Color.rgb(226,232,240), MUTED=Color.rgb(148,163,184), BG=Color.rgb(13,21,34);
    private int dp(int x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(String s,int size,int color){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setPadding(0,dp(5),0,dp(5));layout.addView(v);return v;}
    private EditText field(String hint,String initial){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setText(initial);e.setTextColor(INK);e.setHintTextColor(MUTED);layout.addView(e);return e;}
    private void button(String label,Runnable action){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setOnClickListener(v->action.run());layout.addView(b);}
    private void note(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    @Override public void onCreate(Bundle b){super.onCreate(b);vault=new Vault(this);getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setPadding(dp(20),dp(24),dp(20),dp(24));layout.setBackgroundColor(BG);scroll.addView(layout);setContentView(scroll);
        text("ARTHEX  /  MOBILE BRIDGE",24,INK);text("v0.2  •  Provider diagnostics",14,MUTED);text("PAPER ONLY  |  ₹20,000 daily allocation  |  ₹6,000 planned risk cap",13,MUTED);status=text("SERVER  •  "+BridgeService.state,15,INK);text("01  Upstox Analytics Token",18,INK);token=field("Paste read-only Analytics Token here","");token.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);token.setSaveEnabled(false);
        button("Save token securely",()->{try{String t=token.getText().toString().trim();if(t.length()<20||t.matches(".*\\s.*")){note("Invalid token format");return;}vault.put("upstox",t);token.setText("");note("Saved in encrypted storage");}catch(Exception e){note("Secure storage failed");}});
        button("Delete credentials and stop",()->{stopService(new Intent(this,BridgeService.class));vault.clear();token.setText("");result.setText("Credentials deleted");note("Credentials removed; prior bridge key revoked");});
        text("02  Local server",18,INK);text("Loopback only. External access requires a separate authenticated tunnel. Auto-stops after 8 hours; start again next session.",13,MUTED);
        button("Start background bridge",()->{if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},7);}try{startForegroundService(new Intent(this,BridgeService.class));}catch(Exception e){note("Unable to start background service");}});
        button("Stop background bridge",()->stopService(new Intent(this,BridgeService.class)));
        button("Copy separate bridge key",()->{try{ClipboardManager c=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);ClipData d=ClipData.newPlainText("ARTHEX bridge key",vault.bridgeKey());if(Build.VERSION.SDK_INT>=33){android.os.PersistableBundle extras=new android.os.PersistableBundle();extras.putBoolean("android.content.extra.IS_SENSITIVE",true);d.getDescription().setExtras(extras);}c.setPrimaryClip(d);note("Sensitive key copied; use only with trusted connector");}catch(Exception e){note("Unable to access bridge key");}});
        button("Battery settings",()->startActivity(new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));
        text("03  Market-data test",18,INK);tools=new Spinner(this);String[] options={"market_quotes","option_contracts","option_chain","intraday_candles","market_status","market_timings","market_holidays","news"};ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,options);tools.setAdapter(adapter);layout.addView(tools);key=field("Instrument key(s)","NSE_INDEX|Nifty 50");expiry=field("Expiry/date YYYY-MM-DD","");
        button("Fetch live provider snapshot",()->{String tool=tools.getSelectedItem().toString(), k=key.getText().toString().trim(),d=expiry.getText().toString().trim();Map<String,String>a=new HashMap<>();if(tool.equals("market_quotes")||tool.equals("news"))a.put("instrument_keys",k);else if(Arrays.asList("option_contracts","option_chain","intraday_candles").contains(tool))a.put("instrument_key",k);if(!d.isEmpty())a.put(tool.equals("market_timings")?"date":"expiry_date",d);result.setText("Requesting provider…");executor.submit(()->{try{String response=new Upstox(vault).request(tool,a).toString(2);runOnUiThread(()->result.setText(response));}catch(Exception e){runOnUiThread(()->result.setText("Request failed: "+e.getClass().getSimpleName()+". No verified data."));}});});
        button("Share market snapshot (manual; permission required)",()->{String s=result.getText().toString();try{JSONObject j=new JSONObject(s);if(!j.optBoolean("ok")){note("No successful snapshot to share");return;}if(s.length()>180000){note("Snapshot too large; fetch fewer instruments");return;}Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,s);startActivity(Intent.createChooser(i,"Share private market snapshot"));}catch(Exception e){note("Fetch a successful snapshot first");}});
        result=text("No market data retrieved yet.",12,INK);result.setTextIsSelectable(true);text("No live orders, automated trade fills, or guaranteed market freshness. Verify exchange calendar and source timestamps independently.",13,MUTED);h.post(refresh);
    }
    @Override protected void onDestroy(){h.removeCallbacks(refresh);executor.shutdownNow();super.onDestroy();}
}
