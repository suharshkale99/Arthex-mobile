package com.arthex.bridge;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;
/** Independent exchange sources. No cached or ambiguous response may approve a trade. */
final class NseEvidence {
 static final String CALENDAR="https://www.nseindia.com/api/holiday-master?type=trading";
 static final String ARCHIVE="https://nsearchives.nseindia.com/archives/fo/sec_ban/";
 static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd-MMM-uuuu",Locale.ENGLISH);
 static final DateTimeFormatter FILE=DateTimeFormatter.ofPattern("ddMMuuuu",Locale.ENGLISH);
 static String fetch(String address)throws Exception{
  HttpsURLConnection conn=(HttpsURLConnection)new URL(address).openConnection();
  conn.setConnectTimeout(8000);conn.setReadTimeout(10000);conn.setInstanceFollowRedirects(false);
  conn.setRequestProperty("Accept","application/json, text/csv, text/plain");conn.setRequestProperty("Cache-Control","no-cache");
  try{
   if(conn.getResponseCode()!=200)throw new IOException("NSE source HTTP "+conn.getResponseCode());
   try(InputStream in=conn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
    byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(out.size()+n>2_000_000)throw new IOException("NSE response exceeds limit");out.write(buf,0,n);}
    String s=new String(out.toByteArray(),StandardCharsets.UTF_8).replace("\uFEFF","").trim();
    if(s.isEmpty()||s.startsWith("<"))throw new IOException("NSE response missing or HTML");return s;
   }
  }finally{conn.disconnect();}
 }
 static boolean calendarOpen(JSONObject root,LocalDate day)throws Exception{
  JSONArray fo=root.getJSONArray("FO");if(fo.length()<5)throw new IOException("Incomplete F&O holiday calendar");
  Set<LocalDate> seen=new HashSet<>();boolean found=false;
  for(int i=0;i<fo.length();i++){LocalDate d=LocalDate.parse(fo.getJSONObject(i).getString("tradingDate"),DATE);
   if(d.getYear()!=day.getYear()||!seen.add(d))throw new IOException("Calendar year mismatch or duplicate date");if(d.equals(day))found=true;}
  return !found&&day.getDayOfWeek()!=DayOfWeek.SATURDAY&&day.getDayOfWeek()!=DayOfWeek.SUNDAY;
 }
 static String banUrl(LocalDate day){return ARCHIVE+"fo_secban_"+day.format(FILE)+".csv";}
 /** Official file date is in the requested filename; supports the published SR NO,SYMBOL schema and explicit dated rows. */
 static Set<String> parseBan(String csv,LocalDate day)throws Exception{
  String[] lines=csv.split("\\R");if(lines.length<2)throw new IOException("Ban report lacks records");
  String[] header=lines[0].split(",",-1);int sym=-1,date=-1,serial=-1;
  for(int i=0;i<header.length;i++){String h=header[i].trim().replace("\"","").toUpperCase(Locale.ROOT);if(h.equals("SYMBOL"))sym=i;if(h.equals("SR NO")||h.equals("SR. NO.")||h.equals("SR.NO.")||h.equals("SR. NO")||h.equals("SR.NO"))serial=i;if(h.equals("DATE")||h.equals("TRADE DATE")||h.equals("BAN DATE"))date=i;}
  if(sym<0||(date<0&&serial<0))throw new IOException("Unrecognized ban report format");
  Set<String> result=new HashSet<>();int valid=0;
  for(int i=1;i<lines.length;i++){if(lines[i].trim().isEmpty())continue;String[] fields=lines[i].split(",",-1);if(fields.length!=header.length)throw new IOException("Malformed ban row");
   if(date>=0){String d=fields[date].trim().replace("\"","");LocalDate rd;
    try{rd=LocalDate.parse(d,DATE);}catch(Exception e){rd=LocalDate.parse(d);}
    if(!rd.equals(day))throw new IOException("Ban report date mismatch");}
   if(serial>=0&&!fields[serial].trim().replace("\"","").matches("[0-9]+"))throw new IOException("Invalid ban serial");
   String name=fields[sym].trim().replace("\"","").toUpperCase(Locale.ROOT);
   if(name.equals("NIL")||name.equals("NO SECURITIES")){if(valid!=0||lines.length!=2)throw new IOException("Ambiguous empty ban report");valid++;continue;}
   if(!name.matches("[A-Z0-9][A-Z0-9&_.-]{0,39}")||!result.add(name))throw new IOException("Invalid ban symbol");valid++;
  }
  if(valid==0)throw new IOException("Empty ban report not verified");return result;
 }
 static final String SUSPENDED="https://assets.upstox.com/market-quote/instruments/exchange/suspended-instrument.json.gz";
 static Set<String> parseSuspended(JSONArray data)throws JSONException{
  Set<String> keys=new HashSet<>();
  for(int i=0;i<data.length();i++){JSONObject item=data.getJSONObject(i);String key=item.getString("instrument_key");
   if(key.isEmpty()||!key.contains("|"))throw new JSONException("Invalid suspended instrument key");keys.add(key);}
  return keys;
 }
 static Set<String> suspended()throws Exception{
  HttpsURLConnection conn=(HttpsURLConnection)new URL(SUSPENDED).openConnection();
  conn.setConnectTimeout(8000);conn.setReadTimeout(10000);conn.setInstanceFollowRedirects(false);conn.setRequestProperty("Cache-Control","no-cache");
  try{if(conn.getResponseCode()!=200)throw new IOException("Suspended list HTTP "+conn.getResponseCode());
   try(InputStream in=new java.util.zip.GZIPInputStream(conn.getInputStream());ByteArrayOutputStream out=new ByteArrayOutputStream()){
    byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(out.size()+n>8_000_000)throw new IOException("Suspended list too large");out.write(buf,0,n);}
    return parseSuspended(new JSONArray(new String(out.toByteArray(),StandardCharsets.UTF_8)));
   }
  }finally{conn.disconnect();}
 }
 static JSONObject snapshot(LocalDate day){
  JSONObject out=new JSONObject();
  try{out.put("day",day.toString()).put("calendar_source",CALENDAR).put("ban_source",banUrl(day)).put("calendar_verified",false).put("ban_verified",false);
   try{out.put("calendar_open",calendarOpen(new JSONObject(fetch(CALENDAR)),day)).put("calendar_verified",true);}catch(Exception e){out.put("calendar_error","Official F&O calendar unavailable or invalid");}
   try{Set<String> banned=parseBan(fetch(banUrl(day)),day);out.put("banned",new JSONArray(banned)).put("ban_verified",true);}catch(Exception e){out.put("ban_error","Dated exchange ban report unavailable or unrecognized");}
   out.put("suspension_source",SUSPENDED).put("suspensions_verified",false);
   try{out.put("suspended",new JSONArray(suspended())).put("suspensions_verified",true);}catch(Exception e){out.put("suspension_error","Suspended-instrument list unavailable or invalid");}
   out.put("checked_ms",System.currentTimeMillis());
  }catch(JSONException e){throw new IllegalStateException(e);}return out;
 }
 static void reasons(JSONObject source,JSONObject row,JSONArray out,LocalDate day,long now)throws JSONException{
  if(!day.toString().equals(source.optString("day"))||!PaperPolicy.fresh(source.optLong("checked_ms"),now)){out.put("NSE snapshot missing or stale");return;}
  if(!source.optBoolean("calendar_verified"))out.put("Official F&O calendar unverified");
  else if(!source.optBoolean("calendar_open"))out.put("NSE calendar closed");
  if(row.optString("key").startsWith("NSE_EQ|")){
   if(!source.optBoolean("ban_verified"))out.put("Dated NSE F&O ban report unverified");
   else{JSONArray banned=source.getJSONArray("banned");for(int i=0;i<banned.length();i++)if(banned.getString(i).equalsIgnoreCase(row.optString("symbol")))out.put("NSE F&O ban: "+row.optString("symbol"));}
  }
  JSONObject option=row.optJSONObject("option");
  if(!source.optBoolean("suspensions_verified"))out.put("Broker suspended-instrument list unverified");
  else{JSONArray suspended=source.getJSONArray("suspended");for(int i=0;i<suspended.length();i++){String k=suspended.getString(i);if(k.equals(row.optString("key"))||(option!=null&&k.equals(option.optString("instrument_key"))))out.put("Instrument suspended: "+k);}}
  if(!row.optString("key").startsWith("NSE_EQ|")&&!row.optString("key").startsWith("NSE_INDEX|"))out.put("Unsupported underlying segment");
 }
}
