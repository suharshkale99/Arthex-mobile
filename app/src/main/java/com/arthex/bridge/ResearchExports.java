package com.arthex.bridge;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import org.json.*;

/** Local, explicit read-only research access. No credentials, account balance, or order calls. */
final class ResearchExports {
 static JSONObject paper(Context c)throws JSONException {
  try(PaperLedger ledger=new PaperLedger(c)){
   SQLiteDatabase db=ledger.getReadableDatabase();db.beginTransactionNonExclusive();
   try{
    JSONObject p=ledger.active();
    if(p!=null){long now=System.currentTimeMillis();boolean fresh="OPEN".equals(p.optString("status"))&&PaperPolicy.fresh(p.optLong("last_quote_ms"),now)&&!p.isNull("last_bid");p.put("mark_fresh",fresh);p.put("unrealized_net_pnl",fresh?PaperPolicy.pnl(new PaperPolicy.Plan(p.getDouble("entry_ask"),p.getInt("lot")),p.getDouble("last_bid"),PaperPolicy.RESERVE):JSONObject.NULL);}
    JSONObject result=new JSONObject().put("as_of",Upstox.now()).put("mode","LOCAL PAPER LEDGER — modeled costs").put("summary",ledger.summary()).put("active",p==null?JSONObject.NULL:p);
    db.setTransactionSuccessful();return result;
   }finally{db.endTransaction();}
  }
 }
 static JSONObject agents(Context c)throws Exception{return AgentReview.summary(new ScanStore(c).load());}
 static JSONObject scan(Context c)throws Exception {
  JSONObject r=new ScanStore(c).load();
  if(r==null)return new JSONObject().put("status","NO_SAVED_SNAPSHOT");
  JSONArray rows=new JSONArray();JSONArray all=r.getJSONArray("rows");
  for(int i=0;i<Math.min(20,all.length());i++){
   JSONObject original=all.getJSONObject(i),row=new JSONObject();
   for(String key:new String[]{"symbol","key","side","last","pct","timestamp","technical_score","research_confidence_score","trigger","invalidation","setup","validation","validation_reasons","option","early_gap_state","early_gap_pct","agents"}){
    if(original.has(key))row.put(key,original.get(key));
   }
   JSONObject option=row.optJSONObject("option");
   if(option!=null){option=new JSONObject(option.toString());option.remove("premium_candles");option.remove("chain_snapshot");row.put("option",option);}
   rows.put(row);
  }
  return new JSONObject().put("status","DISPLAY_ONLY_NOT_LIVE").put("saved_ms",r.getLong("saved_ms")).put("as_of",r.optString("as_of")).put("received",r.optInt("received")).put("universe",r.optInt("universe")).put("rows",rows);
 }
}
