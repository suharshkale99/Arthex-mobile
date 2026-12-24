package com.arthex.bridge;
import android.content.Context;
import java.time.*;
import java.util.*;
import java.util.concurrent.locks.ReentrantLock;
import org.json.*;
/** Shared single-flight scanner. Only an independently validated PASS may create a paper fill. */
final class PaperRunner {
 static final ReentrantLock SCAN=new ReentrantLock();
 static JSONObject monitorSession;
 static synchronized JSONObject currentMonitorSession(Upstox api)throws Exception{long now=System.currentTimeMillis();if(monitorSession==null||!SignalMath.fresh(monitorSession.optLong("checked_at"),now,15000)||!monitorSession.optBoolean("broker_session_open"))monitorSession=EvidenceGate.session(api);return monitorSession;}
 static JSONObject quote(Upstox api,String key)throws Exception{
  JSONObject data=(JSONObject)Intelligence.payload(api,"market_quotes",Map.of("instrument_keys",key));
  for(Iterator<String> it=data.keys();it.hasNext();){JSONObject q=data.optJSONObject(it.next());if(q!=null&&key.equals(q.optString("instrument_token")))return q;}
  throw new java.io.IOException("Matching provider quote missing");
 }
 static JSONObject level(JSONObject q,String side)throws JSONException{return q.getJSONObject("depth").getJSONArray(side).getJSONObject(0);}
 static JSONObject scan(Context context,Research.Progress progress,boolean full,boolean auto)throws Exception{
  if(!SCAN.tryLock())throw new java.io.IOException("Another market scan is active");
  long scanStart=android.os.SystemClock.elapsedRealtime();
  try{
   if(auto){
    JSONArray holidays=(JSONArray)Intelligence.payload(new Upstox(new Vault(context)),"market_holidays",Collections.emptyMap());
    if(EvidenceGate.brokerHolidayClosed(holidays,LocalDate.now(Upstox.IST)))throw new java.io.IOException("Broker holiday calendar reports NFO closed");
   }
   JSONObject report=Research.run(new Vault(context),progress,full);
   JSONArray rows=report.getJSONArray("rows");Upstox api=new Upstox(new Vault(context));
   try(PaperLedger ledger=new PaperLedger(context);PaperAudit audit=new PaperAudit(context)){
    for(int i=0;i<rows.length();i++){
     JSONObject row=rows.getJSONObject(i);if(!row.has("considered_ms"))continue;
     JSONArray reasons=row.optJSONArray("validation_reasons");JSONObject option=row.optJSONObject("option");
     if(!"PASS".equals(row.optString("validation"))||reasons==null||reasons.length()!=0||option==null)continue;
     if(!auto){row.put("paper_not_attempted",true);continue;}
     String verdict;
     try{
      if(!report.optString("error").isEmpty()||report.optInt("received")!=report.optInt("universe")||report.optJSONObject("intelligence")==null||report.optJSONObject("intelligence").optBoolean("provider_halted",true)||report.optJSONObject("intelligence").optInt("technical_completed")!=report.optInt("universe"))throw new java.io.IOException("Provider scan blocked");
      JSONObject exchange=row.getJSONObject("exchange_evidence");JSONArray restrictionReasons=new JSONArray();NseEvidence.reasons(exchange,row,restrictionReasons,LocalDate.now(Upstox.IST),System.currentTimeMillis());
      if(restrictionReasons.length()>0){for(int j=0;j<restrictionReasons.length();j++)reasons.put(restrictionReasons.getString(j));continue;}
      JSONObject session=EvidenceGate.session(api);
      JSONObject underlying=quote(api,row.getString("key"));JSONObject q=quote(api,option.getString("instrument_key"));
      long now=System.currentTimeMillis();double spot=underlying.optDouble("last_price"),trigger=row.optDouble("trigger"),invalid=row.optDouble("invalidation");String side=row.optString("side");int lot=option.getInt("lot");
      double atr=row.optDouble("atr");double extension=("CE".equals(side)?spot-trigger:trigger-spot)/atr;
      if(!Double.isFinite(extension)||extension>0.35)throw new java.io.IOException("Entry is already extended; do not chase");
      // Completed structure must have been reviewed within the last two minutes.
      long screened=row.optLong("finalist_checked_ms");if(screened<=0||now-screened>120000||screened>now)throw new java.io.IOException("Technical finalist review expired");
      if(!PaperPolicy.fresh(Research.quoteTime(underlying),now)||!Double.isFinite(spot)||!(("CE".equals(side)&&spot>trigger&&trigger>invalid)||("PE".equals(side)&&spot<trigger&&trigger<invalid)))throw new java.io.IOException("Entry trigger no longer valid");
      if(Research.quoteTime(q)>now||Research.quoteTime(underlying)>now)throw new java.io.IOException("Future quote timestamp");
      JSONObject buy=level(q,"buy"),sell=level(q,"sell");
      if(buy.optLong("quantity")<lot||sell.optLong("quantity")<lot)throw new java.io.IOException("Insufficient current market depth");
      if(!LocalDate.parse(option.getString("expiry")).isAfter(LocalDate.now(Upstox.IST)))throw new java.io.IOException("Expiry unsuitable");
      String id=report.getLong("started_ms")+":"+option.getString("instrument_key");
      verdict=ledger.enter(id,option.getString("instrument_key"),option.getString("symbol"),sell.getDouble("price"),buy.getDouble("price"),lot,Research.quoteTime(q),now,session.optLong("start"),session.optLong("end"),session.optBoolean("broker_session_open"),true);
      if("PAPER_ENTRY".equals(verdict)){try(QuoteJournal journal=new QuoteJournal(context)){row.put("journal_recorded",journal.entry(id,row,option,q,session,now));}catch(Exception ignored){row.put("journal_recorded",false);}}
     }catch(java.io.IOException e){verdict=e.getMessage()==null?"Entry refresh failed":e.getMessage();}catch(Exception e){verdict="Entry refresh failed or unverified";}
     if("PAPER_ENTRY".equals(verdict)){row.put("paper_entered",true);progress.update("PAPER ENTRY • "+option.optString("symbol"));}
     else reasons.put(verdict);
    }
    audit.record(report);
   }
   report.put("completed_ms",System.currentTimeMillis()).put("elapsed_ms",android.os.SystemClock.elapsedRealtime()-scanStart);
   try(OpportunityAudit missed=new OpportunityAudit(context)){missed.record(report);}catch(Exception ignored){report.put("opportunity_audit_saved",false);}
   try{new RunDiagnostics(context).scan(report,report.getLong("elapsed_ms"));}catch(Exception ignored){report.put("benchmark_saved",false);}
   try{boolean saved=new ScanStore(context).save(report,report.getLong("completed_ms"));report.put("snapshot_saved",saved);}
   catch(Exception e){report.put("snapshot_saved",false).put("snapshot_error","Local snapshot could not be saved");}
   return report;
  }finally{SCAN.unlock();}
 }
 static String monitor(Context c)throws Exception{
  try(PaperLedger ledger=new PaperLedger(c)){
   JSONObject p=ledger.active();if(p==null)return "No open paper position";
   long now=System.currentTimeMillis();String key=p.getString("instrument");
   // Never manufacture a fill from a stale quote or after the recorded trading date.
   if(!PaperLedger.day(now).equals(PaperLedger.day(p.getLong("entry_ms")))||Instant.ofEpochMilli(now).atZone(Upstox.IST).toLocalTime().compareTo(LocalTime.of(15,0))>=0)return "CRITICAL: exit unresolved; no same-session valid fill";
   Upstox api=new Upstox(new Vault(c));JSONObject session=currentMonitorSession(api);
   if(!session.optBoolean("broker_session_open")||!EvidenceGate.regularSession(now,session.optLong("start"),session.optLong("end")))return now>=p.getLong("deadline_ms")?"CRITICAL: exit due; session unverified":"Session unverified; waiting";
   JSONObject q=quote(api,key),buy=level(q,"buy");now=System.currentTimeMillis();
   if(buy.optLong("quantity")<p.getInt("lot"))return now>=p.getLong("deadline_ms")?"CRITICAL: exit due; insufficient bid depth":"Insufficient bid depth";
   try(QuoteJournal journal=new QuoteJournal(c)){journal.sample(p.getString("id"),q,session,now);}catch(Exception ignored){/* evidence collection must never prevent a required exit */}
   return ledger.observe(p.getString("id"),key,buy.optDouble("price"),Research.quoteTime(q),now,PaperPolicy.RESERVE);
  }
 }
}

