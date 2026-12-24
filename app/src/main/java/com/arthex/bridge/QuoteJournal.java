package com.arthex.bridge;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import java.io.*;
import java.time.*;
import java.util.*;
import org.json.*;

/** Private, forward-only evidence capture. Samples actual accepted entries and their monitored quotes.
 * This is a selected-trade audit, NOT a full-universe historical data feed.
 */
final class QuoteJournal extends SQLiteOpenHelper {
 static final int MAX=250000;
 QuoteJournal(Context c){super(c.getApplicationContext(),"quote_journal.db",null,1);}
 @Override public void onCreate(SQLiteDatabase db){
  db.execSQL("CREATE TABLE observations(id INTEGER PRIMARY KEY, position_id TEXT NOT NULL, observed_ms INTEGER NOT NULL, contract TEXT NOT NULL, symbol TEXT NOT NULL, expiry TEXT NOT NULL, lot INTEGER NOT NULL, score INTEGER NOT NULL, entry_flag INTEGER NOT NULL, csv TEXT NOT NULL, UNIQUE(observed_ms,contract))");
  db.execSQL("CREATE INDEX journal_position ON observations(position_id,entry_flag)");
 }
 @Override public void onUpgrade(SQLiteDatabase db,int a,int b){throw new IllegalStateException("Migration required");}
 static String time(long ms){return Instant.ofEpochMilli(ms).atZone(PaperPolicy.IST).toOffsetDateTime().toString();}
 static boolean safe(String s){return s!=null&&!s.isEmpty()&&!s.contains(",")&&!s.contains("\n")&&!s.contains("\r")&&!s.contains("\"");}
 static long whole(JSONObject j,String key){
  double d=j.optDouble(key);return Double.isFinite(d)&&d>=0&&d<=Long.MAX_VALUE&&d==Math.floor(d)?(long)d:-1;
 }
 static String line(String symbol,String contract,String expiry,int lot,int score,boolean entry,JSONObject q,JSONObject session,long now)throws Exception{
  long ts=Research.quoteTime(q),start=session.optLong("start"),end=session.optLong("end");
  if(!safe(symbol)||!safe(contract)||!safe(expiry)||!contract.startsWith("NSE_FO|")||!contract.equals(q.optString("instrument_token"))||!PaperPolicy.fresh(ts,now)||!session.optBoolean("broker_session_open")||!EvidenceGate.regularSession(now,start,end)||lot<=0||score<0||score>100)throw new IOException("Unverified observation");
  JSONObject buy=PaperRunner.level(q,"buy"),sell=PaperRunner.level(q,"sell");
  double bid=buy.optDouble("price"),ask=sell.optDouble("price");long bq=whole(buy,"quantity"),aq=whole(sell,"quantity"),vol=whole(q,"volume"),oi=whole(q,"oi");
  if(!Double.isFinite(bid)||bid<=0||!Double.isFinite(ask)||ask<bid||bq<0||aq<0||vol<0||oi<0)throw new IOException("Incomplete bid/ask evidence");
  if(entry&&(bq<lot||aq<lot||vol<=0||oi<=0))throw new IOException("Entry depth or participation unavailable");
  String csv=String.join(",",time(now),time(ts),time(start),time(end),symbol,contract,expiry,String.valueOf(lot),Double.toString(bid),Double.toString(ask),String.valueOf(bq),String.valueOf(aq),String.valueOf(vol),String.valueOf(oi),String.valueOf(score),String.valueOf(entry),String.valueOf(entry),"Upstox-v2-private-forward-selected-position");
  HistoricalReplay.Quote.parse(csv);return csv;
 }
 private boolean write(String id,String symbol,String contract,String expiry,int lot,int score,boolean entry,JSONObject q,JSONObject session,long now)throws Exception{
  String csv=line(symbol,contract,expiry,lot,score,entry,q,session,now);
  SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
  try{
   try(Cursor c=db.rawQuery("SELECT COALESCE(MAX(id),0),COALESCE(MAX(observed_ms),0) FROM observations",null)){c.moveToFirst();if(c.getLong(0)>=MAX||now<c.getLong(1))return false;}
   ContentValues v=new ContentValues();v.put("position_id",id);v.put("observed_ms",now);v.put("contract",contract);v.put("symbol",symbol);v.put("expiry",expiry);v.put("lot",lot);v.put("score",score);v.put("entry_flag",entry?1:0);v.put("csv",csv);
   long result=db.insertWithOnConflict("observations",null,v,SQLiteDatabase.CONFLICT_IGNORE);db.setTransactionSuccessful();return result!=-1;
  }finally{db.endTransaction();}
 }
 boolean entry(String id,JSONObject row,JSONObject option,JSONObject q,JSONObject session,long now)throws Exception{
  return write(id,row.getString("symbol"),option.getString("instrument_key"),option.getString("expiry"),option.getInt("lot"),row.getInt("technical_score"),true,q,session,now);
 }
 boolean sample(String id,JSONObject q,JSONObject session,long now)throws Exception{
  String symbol,contract,expiry;int lot,score;
  try(Cursor c=getReadableDatabase().rawQuery("SELECT symbol,contract,expiry,lot,score FROM observations WHERE position_id=? AND entry_flag=1 LIMIT 1",new String[]{id})){
   if(!c.moveToFirst())return false;symbol=c.getString(0);contract=c.getString(1);expiry=c.getString(2);lot=c.getInt(3);score=c.getInt(4);
  }
  return write(id,symbol,contract,expiry,lot,score,false,q,session,now);
 }
 int count(){try(Cursor c=getReadableDatabase().rawQuery("SELECT COUNT(*) FROM observations",null)){c.moveToFirst();return c.getInt(0);}}
 void export(Writer out)throws IOException{
  out.write(HistoricalReplay.HEADER+"\n");
  try(Cursor c=getReadableDatabase().rawQuery("SELECT csv FROM observations ORDER BY observed_ms,contract",null)){
   while(c.moveToNext()){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();out.write(c.getString(0));out.write("\n");}
  }
  out.flush();
 }
}
