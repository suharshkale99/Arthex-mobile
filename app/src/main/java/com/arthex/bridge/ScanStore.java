package com.arthex.bridge;
import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
/** Display-only snapshot. Never consumed by the execution or evidence validator. */
final class ScanStore {
 static final int MAX_BYTES=16*1024*1024;
 private static final Object LOCK=new Object();
 private final AtomicFile file;
 ScanStore(Context context){file=new AtomicFile(new File(context.getFilesDir(),"last_scan_v1.json"));}
 long revision(){synchronized(LOCK){return file.getBaseFile().lastModified();}}
 JSONObject load()throws Exception{
  synchronized(LOCK){
   try(FileInputStream in=file.openRead();ByteArrayOutputStream out=new ByteArrayOutputStream()){
    byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>MAX_BYTES)throw new IOException("Saved scan exceeds size limit");out.write(b,0,n);}
    JSONObject report=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
    if(report.getLong("saved_ms")<=0||report.getJSONArray("rows").length()==0)throw new IOException("Invalid saved scan");
    return report;
   }catch(FileNotFoundException e){return null;}
  }
 }
 /** Keep the last usable snapshot if a later attempt is empty or fails. */
 boolean save(JSONObject report,long now)throws Exception{
  if(!report.optString("error").isEmpty()||report.optJSONArray("rows")==null||report.getJSONArray("rows").length()==0)return false;
  synchronized(LOCK){
   JSONObject display=new JSONObject(report.toString());
   JSONArray rows=display.getJSONArray("rows");
   for(int i=0;i<rows.length();i++){JSONObject r=rows.getJSONObject(i);r.remove("exchange_evidence");}
   display.put("saved_ms",now).put("display_only",true);
   byte[] bytes=display.toString().getBytes(StandardCharsets.UTF_8);
   if(bytes.length>MAX_BYTES)throw new IOException("Scan snapshot exceeds storage limit");
   FileOutputStream stream=null;
   try{stream=file.startWrite();stream.write(bytes);file.finishWrite(stream);return true;}
   catch(Exception e){if(stream!=null)file.failWrite(stream);throw e;}
  }
 }
}
