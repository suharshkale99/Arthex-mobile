package com.arthex.bridge;
import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.json.*;
/** Imported source stays private; observed import time is not the exchange publication time. */
final class EventStore {
 private final AtomicFile f;
 EventStore(Context c){f=new AtomicFile(new File(c.getFilesDir(),"board_meeting_calendar.json"));}
 void save(List<EventCalendar.Event> events,long imported)throws Exception{
  JSONArray rows=new JSONArray();for(EventCalendar.Event e:events)rows.put(new JSONObject().put("symbol",e.symbol).put("company",e.company).put("purpose",e.purpose).put("meeting_date",e.date.toString()).put("announced_ist",e.announced.toString()).put("kind",e.kind()));
  byte[] data=new JSONObject().put("source",EventCalendar.SOURCE).put("imported_ms",imported).put("events",rows).toString().getBytes(StandardCharsets.UTF_8);
  if(data.length>8000000)throw new IOException("Calendar too large");synchronized(EventStore.class){FileOutputStream o=f.startWrite();try{o.write(data);f.finishWrite(o);}catch(Exception e){f.failWrite(o);throw e;}}
 }
 JSONObject load()throws Exception{
  synchronized(EventStore.class){if(!f.getBaseFile().exists())return new JSONObject().put("imported_ms",0).put("events",new JSONArray());byte[] data=f.readFully();if(data.length>8000000)throw new IOException("Calendar too large");return new JSONObject(new String(data,StandardCharsets.UTF_8));}
 }
 static JSONArray relevant(JSONObject store,String symbol,LocalDate date)throws Exception{
  JSONArray result=new JSONArray(),rows=store.getJSONArray("events");
  for(int i=0;i<rows.length();i++){JSONObject x=rows.getJSONObject(i);if(!symbol.equalsIgnoreCase(x.optString("symbol")))continue;LocalDate d=LocalDate.parse(x.getString("meeting_date"));if(!d.isBefore(date)&&!d.isAfter(date.plusDays(7)))result.put(x);}
  return result;
 }
}
