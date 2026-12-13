package com.arthex.bridge;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import org.json.*;
/** Device-local, append-only candidate decisions. No credentials stored. */
final class PaperAudit extends SQLiteOpenHelper {
 PaperAudit(Context c){super(c.getApplicationContext(),"paper_audit.db",null,1);}
 @Override public void onCreate(SQLiteDatabase db){
  db.execSQL("CREATE TABLE decisions (id INTEGER PRIMARY KEY, scan_ms INTEGER NOT NULL, considered_ms INTEGER NOT NULL, symbol TEXT NOT NULL, contract TEXT NOT NULL, side TEXT NOT NULL, reason TEXT NOT NULL, UNIQUE(scan_ms,symbol,contract))");
 }
 @Override public void onUpgrade(SQLiteDatabase db,int a,int b){throw new IllegalStateException("Migration required");}
 void record(JSONObject report)throws JSONException{
  long scan=report.getLong("started_ms");JSONArray rows=report.getJSONArray("rows");
  SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
  try{for(int i=0;i<rows.length();i++){
   JSONObject row=rows.getJSONObject(i);if(!row.has("considered_ms")||row.optBoolean("paper_entered")||row.optBoolean("paper_not_attempted"))continue;
   JSONObject option=row.optJSONObject("option");JSONArray reasons=row.optJSONArray("validation_reasons");
   StringBuilder why=new StringBuilder();String research=row.optString("research_reason");
   if(!research.isEmpty())why.append(research);
   if(reasons!=null)for(int j=0;j<reasons.length();j++){if(why.length()>0)why.append("; ");why.append(reasons.getString(j));}
   if(why.length()==0)why.append(row.optBoolean("paper_not_attempted")?"Manual research scan; no paper entry requested":"No paper entry recorded; check execution status");
   ContentValues v=new ContentValues();v.put("scan_ms",scan);v.put("considered_ms",row.getLong("considered_ms"));v.put("symbol",row.getString("symbol"));v.put("contract",option==null?"":option.optString("symbol"));v.put("side",row.optString("side"));v.put("reason",why.toString());
   db.insertWithOnConflict("decisions",null,v,SQLiteDatabase.CONFLICT_IGNORE);
  }db.setTransactionSuccessful();}finally{db.endTransaction();}
 }
 JSONArray recent(int limit)throws JSONException{
  JSONArray a=new JSONArray();try(Cursor c=getReadableDatabase().query("decisions",new String[]{"considered_ms","symbol","contract","side","reason"},null,null,null,null,"considered_ms DESC,id DESC",String.valueOf(Math.max(1,Math.min(1000,limit))))){
   while(c.moveToNext())a.put(new JSONObject().put("time",c.getLong(0)).put("symbol",c.getString(1)).put("contract",c.getString(2)).put("side",c.getString(3)).put("reason",c.getString(4)));
  }return a;
 }
}
