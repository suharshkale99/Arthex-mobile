package com.arthex.bridge;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import java.util.*;
import org.json.*;
/** Consecutive observed same-day scans only; actual underlying movement, never missed option P&L. */
final class OpportunityAudit extends SQLiteOpenHelper {
 OpportunityAudit(Context c){super(c.getApplicationContext(),"opportunity_audit.db",null,1);}
 @Override public void onCreate(SQLiteDatabase db){
  db.execSQL("CREATE TABLE baseline(symbol TEXT PRIMARY KEY,day TEXT NOT NULL,ts INTEGER NOT NULL,price REAL NOT NULL,reason TEXT NOT NULL,entered INTEGER NOT NULL)");
  db.execSQL("CREATE TABLE observations(id INTEGER PRIMARY KEY,day TEXT NOT NULL,symbol TEXT NOT NULL,prior_ts INTEGER NOT NULL,current_ts INTEGER NOT NULL,move REAL NOT NULL,reason TEXT NOT NULL,entered INTEGER NOT NULL,UNIQUE(symbol,prior_ts,current_ts))");
 }
 @Override public void onUpgrade(SQLiteDatabase db,int a,int b){throw new IllegalStateException("Migration required");}
 static String reason(JSONObject r){
  JSONArray x=r.optJSONArray("validation_reasons");StringBuilder b=new StringBuilder(r.optString("research_reason","No candidate reason recorded"));
  if(x!=null)for(int i=0;i<x.length()&&b.length()<1500;i++)b.append("; ").append(x.optString(i));
  return b.substring(0,Math.min(1500,b.length()));
 }
 void record(JSONObject report)throws Exception{
  JSONArray rows=report.getJSONArray("rows");SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
  try{
   for(int i=0;i<rows.length();i++){
    JSONObject r=rows.getJSONObject(i);String symbol=r.getString("symbol");long ts=r.optLong("screen_quote_ms");double px=r.optDouble("screen_quote_px");
    if(ts<=0||ts>report.optLong("completed_ms")||!Double.isFinite(px)||px<=0)continue;
    String day=PaperLedger.day(ts);
    try(Cursor c=db.rawQuery("SELECT day,ts,price,reason,entered FROM baseline WHERE symbol=?",new String[]{symbol})){
     if(c.moveToFirst()){
      long prior=c.getLong(1);if(ts<=prior)continue;
      if(day.equals(c.getString(0))){
       double move=100*(px/c.getDouble(2)-1);if(Double.isFinite(move)){
        ContentValues v=new ContentValues();v.put("day",day);v.put("symbol",symbol);v.put("prior_ts",prior);v.put("current_ts",ts);v.put("move",move);v.put("reason",c.getString(3));v.put("entered",c.getInt(4));db.insertWithOnConflict("observations",null,v,SQLiteDatabase.CONFLICT_IGNORE);
       }
      }
     }
    }
    ContentValues v=new ContentValues();v.put("symbol",symbol);v.put("day",day);v.put("ts",ts);v.put("price",px);v.put("reason",reason(r));v.put("entered",r.optBoolean("paper_entered")?1:0);db.insertWithOnConflict("baseline",null,v,SQLiteDatabase.CONFLICT_REPLACE);
   }
   // Bounded rolling audit, keep latest 30k observed intervals (not simulated trades).
   db.execSQL("DELETE FROM observations WHERE id <= (SELECT MAX(id)-30000 FROM observations)");
   db.setTransactionSuccessful();
  }finally{db.endTransaction();}
 }
 String report(){
  StringBuilder b=new StringBuilder("Observed underlying movers — not missed option profits\nConsecutive same-day quote snapshots, prior scan decision only. No data between observations is inferred.\n");
  try(Cursor c=getReadableDatabase().rawQuery("SELECT symbol,move,prior_ts,current_ts,reason FROM observations WHERE entered=0 ORDER BY ABS(move) DESC,current_ts DESC LIMIT 20",null)){
   if(c.getCount()==0)b.append("\nNo observed missed-mover intervals yet. Run at least two scans in one session.");
   while(c.moveToNext())b.append(String.format(Locale.ROOT,"\n%s %+.2f%% | %s → %s\n%s\n",c.getString(0),c.getDouble(1),new java.util.Date(c.getLong(2)),new java.util.Date(c.getLong(3)),c.getString(4)));
  }
  return b.toString();
 }
}
