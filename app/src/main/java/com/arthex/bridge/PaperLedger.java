package com.arthex.bridge;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import org.json.*;
/** Durable paper positions. All fills are local; never calls broker order endpoints. */
final class PaperLedger extends SQLiteOpenHelper {
 PaperLedger(Context c){super(c.getApplicationContext(),"paper_positions.db",null,2);}
 @Override public void onCreate(SQLiteDatabase db){
  db.execSQL("CREATE TABLE positions(id TEXT PRIMARY KEY, day TEXT NOT NULL, instrument TEXT NOT NULL, name TEXT NOT NULL, entry_ms INTEGER NOT NULL, deadline_ms INTEGER NOT NULL, entry_ask REAL NOT NULL, lot INTEGER NOT NULL, stop REAL NOT NULL, target REAL NOT NULL, exit_ms INTEGER, exit_bid REAL, costs REAL, pnl REAL, exit_reason TEXT, entry_quote_ms INTEGER, exit_quote_ms INTEGER, last_bid REAL, last_quote_ms INTEGER)");
  db.execSQL("CREATE UNIQUE INDEX one_open_position ON positions((1)) WHERE exit_ms IS NULL");
 }
 @Override public void onUpgrade(SQLiteDatabase db,int old,int current){if(old==1&&current==2){db.execSQL("ALTER TABLE positions ADD COLUMN entry_quote_ms INTEGER");db.execSQL("ALTER TABLE positions ADD COLUMN exit_quote_ms INTEGER");db.execSQL("ALTER TABLE positions ADD COLUMN last_bid REAL");db.execSQL("ALTER TABLE positions ADD COLUMN last_quote_ms INTEGER");}else throw new IllegalStateException("Migration required");}
 static String day(long now){return java.time.Instant.ofEpochMilli(now).atZone(PaperPolicy.IST).toLocalDate().toString();}
 double available(SQLiteDatabase db,String day){
  try(Cursor c=db.rawQuery("SELECT COALESCE(SUM(CASE WHEN exit_ms IS NULL THEN -(entry_ask*lot+200) WHEN day=? THEN pnl ELSE 0 END),0) FROM positions",new String[]{day})){
   c.moveToFirst();return PaperPolicy.CAPITAL+c.getDouble(0);
  }
 }
 /** Caller must provide independently approved evidence and current market session. */
 String enter(String id,String instrument,String name,double ask,double bid,int lot,long quote,long now,long sessionStart,long sessionEnd,boolean open,boolean approved){
  if(id==null||id.isEmpty()||instrument==null||!instrument.startsWith("NSE_FO|"))return "Invalid contract or decision identifier";
  if(!PaperPolicy.entryWindow(now,sessionStart,sessionEnd,open))return "Outside approved entry window";
  SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
  try{
   try(Cursor c=db.rawQuery("SELECT 1 FROM positions WHERE exit_ms IS NULL OR id=?",new String[]{id})){if(c.moveToFirst())return "Duplicate decision or existing open position";}
   String rejection=PaperPolicy.reject(ask,bid,lot,available(db,day(now)),quote,now,approved);if(!rejection.isEmpty())return rejection;
   PaperPolicy.Plan plan=new PaperPolicy.Plan(ask,lot);long deadline=PaperPolicy.deadline(now,sessionEnd);if(deadline<=now)return "Insufficient session time";
   ContentValues v=new ContentValues();v.put("id",id);v.put("day",day(now));v.put("instrument",instrument);v.put("name",name);v.put("entry_ms",now);v.put("entry_quote_ms",quote);v.put("deadline_ms",deadline);v.put("entry_ask",ask);v.put("lot",lot);v.put("stop",plan.stop);v.put("target",plan.target);
   db.insertOrThrow("positions",null,v);db.setTransactionSuccessful();return "PAPER_ENTRY";
  }finally{db.endTransaction();}
 }
 JSONObject summary()throws JSONException{
  SQLiteDatabase db=getReadableDatabase();String date=day(System.currentTimeMillis());JSONArray history=new JSONArray();double net=0;int closed=0,wins=0,losses=0;
  try(Cursor c=db.rawQuery("SELECT name,entry_ms,exit_ms,entry_ask,exit_bid,lot,costs,pnl,exit_reason,id,entry_quote_ms,exit_quote_ms FROM positions WHERE day=? AND exit_ms IS NOT NULL ORDER BY exit_ms DESC",new String[]{date})){
   while(c.moveToNext()){double result=c.getDouble(7);net+=result;closed++;if(result>0)wins++;else if(result<0)losses++;if(history.length()<250)history.put(new JSONObject().put("name",c.getString(0)).put("entry_ms",c.getLong(1)).put("exit_ms",c.getLong(2)).put("entry",c.getDouble(3)).put("exit",c.getDouble(4)).put("lot",c.getInt(5)).put("estimated_costs",c.getDouble(6)).put("pnl",result).put("reason",c.getString(8)).put("id",c.getString(9)).put("entry_quote_ms",c.isNull(10)?JSONObject.NULL:c.getLong(10)).put("exit_quote_ms",c.isNull(11)?JSONObject.NULL:c.getLong(11)));}
  }
  double cumulative=0;try(Cursor c=db.rawQuery("SELECT COALESCE(SUM(pnl),0) FROM positions WHERE exit_ms IS NOT NULL",null)){c.moveToFirst();cumulative=c.getDouble(0);}
  return new JSONObject().put("cash",available(db,date)).put("realized_pnl",net).put("cumulative_realized_pnl",cumulative).put("closed",closed).put("wins",wins).put("losses",losses).put("breakeven",closed-wins-losses).put("history",history);
 }
 JSONObject active()throws JSONException{
  try(Cursor c=getReadableDatabase().rawQuery("SELECT id,instrument,name,entry_ms,deadline_ms,entry_ask,lot,stop,target,entry_quote_ms,last_bid,last_quote_ms FROM positions WHERE exit_ms IS NULL LIMIT 1",null)){
   if(!c.moveToFirst())return null;
   return new JSONObject().put("id",c.getString(0)).put("instrument",c.getString(1)).put("name",c.getString(2)).put("entry_ms",c.getLong(3)).put("deadline_ms",c.getLong(4)).put("entry_ask",c.getDouble(5)).put("lot",c.getInt(6)).put("stop",c.getDouble(7)).put("target",c.getDouble(8)).put("entry_quote_ms",c.isNull(9)?JSONObject.NULL:c.getLong(9)).put("last_bid",c.isNull(10)?JSONObject.NULL:c.getDouble(10)).put("last_quote_ms",c.isNull(11)?JSONObject.NULL:c.getLong(11)).put("status",day(System.currentTimeMillis()).equals(day(c.getLong(3)))&&java.time.LocalTime.now(PaperPolicy.IST).isBefore(java.time.LocalTime.of(15,0))?"OPEN":"UNRESOLVED");
  }
 }
 /** Never creates a fill without an observed fresh bid. A missed deadline stays visible and unresolved. */
 String observe(String id,String instrument,double bid,long quote,long now,double costs)throws JSONException{
  SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
  try{JSONObject p=active();if(p==null||!id.equals(p.getString("id"))||!instrument.equals(p.getString("instrument")))return "NO_MATCHING_OPEN_POSITION";
   if(!day(now).equals(day(p.getLong("entry_ms")))||!java.time.Instant.ofEpochMilli(now).atZone(PaperPolicy.IST).toLocalTime().isBefore(java.time.LocalTime.of(15,0)))return "UNRESOLVED";
   if(quote<p.getLong("entry_ms")||quote<p.optLong("last_quote_ms",0)||quote>now)return "WAITING_FOR_VALID_QUOTE";
   PaperPolicy.Plan plan=new PaperPolicy.Plan(p.getDouble("entry_ask"),p.getInt("lot"));
   String reason=PaperPolicy.exitReason(plan,bid,quote,now,p.getLong("deadline_ms"));
   if(!reason.equals("TARGET")&&!reason.equals("STOP_LOSS")&&!reason.equals("TIME_EXIT")){if("HOLD".equals(reason)){ContentValues mark=new ContentValues();mark.put("last_bid",bid);mark.put("last_quote_ms",quote);db.update("positions",mark,"id=? AND exit_ms IS NULL",new String[]{id});db.setTransactionSuccessful();}return reason;}
   ContentValues v=new ContentValues();v.put("exit_ms",now);v.put("exit_quote_ms",quote);v.put("last_bid",bid);v.put("last_quote_ms",quote);v.put("exit_bid",bid);v.put("costs",costs);v.put("pnl",PaperPolicy.pnl(plan,bid,costs));v.put("exit_reason",reason);
   if(db.update("positions",v,"id=? AND exit_ms IS NULL",new String[]{id})!=1)return "NO_MATCHING_OPEN_POSITION";
   db.setTransactionSuccessful();return reason;
  }finally{db.endTransaction();}
 }
}

