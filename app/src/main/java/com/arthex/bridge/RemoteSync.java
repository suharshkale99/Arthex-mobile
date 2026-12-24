package com.arthex.bridge;
import android.content.*;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;
/** Outbound-only, explicit opt-in. Fixed GitHub host/path; no remote control or order calls. */
final class RemoteSync {
 static final String PREF="remote_review", FILE="latest.json";
 private static final Object GATE=new Object(), CONSENT_GATE=new Object();
 private final Context c; private final SharedPreferences p;
 RemoteSync(Context c){this.c=c.getApplicationContext();p=this.c.getSharedPreferences(PREF,0);}
 static boolean validRepo(String s){return s!=null&&s.matches("[A-Za-z0-9][A-Za-z0-9-]{0,38}/(arthex-ai-research|arthex-private-research)");}
 boolean enabled(){return p.getBoolean("enabled",false);}
 String status(){return p.getString("status","Not configured");}
 String repo(){return p.getString("repo","");}
 long generation(){return p.getLong("generation",0);}
 void disable(){synchronized(CONSENT_GATE){p.edit().putLong("generation",generation()+1).putBoolean("enabled",false).putString("status","Disabled — revoke token / delete private repository to remove stored history").commit();}}
 void configure(String repo,String token,long expectedGeneration)throws Exception{
  if(!validRepo(repo)||!token.matches("github_pat_[A-Za-z0-9_]+"))throw new IOException("Use the dedicated private repository and a fine-grained token");
  synchronized(GATE){verify(repo,token);synchronized(CONSENT_GATE){if(generation()!=expectedGeneration)throw new IOException("Consent withdrawn");new Vault(c).put("remote_review_token",token);if(!p.edit().putString("repo",repo).putBoolean("enabled",true).putString("status","Enabled — no upload yet").commit())throw new IOException("Configuration not saved");}}
 }
 JSONObject report()throws Exception{
  try(PaperLedger l=new PaperLedger(c)){
   JSONObject active=l.active();return RemoteReport.build(new ScanStore(c).load(),l.summary(),active!=null,active!=null&&"UNRESOLVED".equals(active.optString("status")),System.currentTimeMillis());
  }
 }
 void sync(boolean auto)throws Exception{
  synchronized(GATE){
   if(!enabled()||(auto&&!PaperService.running))return;
   long expectedGeneration=generation();String r=repo(), t=new Vault(c).get("remote_review_token");if(!validRepo(r)||t==null||t.isEmpty())throw new IOException("Remote access not configured");
   verify(r,t);
   byte[] data=report().toString(2).getBytes(StandardCharsets.UTF_8);if(data.length>160000)throw new IOException("Report too large");
   JSONObject existing=get("repos/"+r+"/contents/"+FILE,t,true);
   JSONObject payload=new JSONObject().put("message","Update paper research summary").put("content",Base64.encodeToString(data,Base64.NO_WRAP));
   if(existing!=null){String sha=existing.optString("sha");if(!sha.matches("[a-fA-F0-9]{40}")||!"file".equals(existing.optString("type")))throw new IOException("Unexpected repository file");payload.put("sha",sha);}
   // Recheck visibility and consent immediately before the single fixed-path write.
   verify(r,t);
   if(!enabled()||generation()!=expectedGeneration||!r.equals(repo())||(auto&&!PaperService.running)||Thread.currentThread().isInterrupted())return;
   request("PUT","repos/"+r+"/contents/"+FILE,t,payload,false);
   if(enabled()&&generation()==expectedGeneration)p.edit().putString("status","Uploaded private research summary at "+java.time.Instant.now().atZone(Upstox.IST)).apply();
  }
 }
 void failure(Exception e){if(enabled())p.edit().putString("status","Sync blocked — verify private repository, token and connection").apply();}
 private static void verify(String repo,String token)throws Exception{
  if(!validRepo(repo))throw new IOException("Dedicated repository required");
  JSONObject j=get("repos/"+repo,token,false);
  if(!privateDestination(repo,j))throw new IOException("Repository must be private, dedicated and writable");
 }
 static boolean privateDestination(String repo,JSONObject j){
  return validRepo(repo)&&j!=null&&Boolean.TRUE.equals(j.opt("private"))&&"private".equals(j.optString("visibility"))&&repo.equalsIgnoreCase(j.optString("full_name"))&&!j.optBoolean("archived")&&!j.optBoolean("fork")&&(j.optJSONObject("permissions")==null||j.optJSONObject("permissions").optBoolean("push"));
 }
 static JSONObject get(String path,String token,boolean absent)throws Exception{return request("GET",path,token,null,absent);}
 static JSONObject request(String method,String path,String token,JSONObject body,boolean absent)throws Exception{
  if(!path.matches("repos/[A-Za-z0-9][A-Za-z0-9-]{0,38}/(arthex-ai-research|arthex-private-research)(/contents/latest\\.json)?"))throw new IOException("Invalid remote path");
  HttpsURLConnection h=(HttpsURLConnection)new URL("https://api.github.com/"+path).openConnection();
  h.setInstanceFollowRedirects(false);h.setConnectTimeout(8000);h.setReadTimeout(12000);h.setRequestMethod(method);
  h.setRequestProperty("Accept","application/vnd.github+json");h.setRequestProperty("Authorization","Bearer "+token);h.setRequestProperty("User-Agent","ARTHEX-Private-Review");h.setRequestProperty("X-GitHub-Api-Version","2022-11-28");
  try{
   if(body!=null){byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);h.setDoOutput(true);h.setRequestProperty("Content-Type","application/json");h.setFixedLengthStreamingMode(bytes.length);try(OutputStream out=h.getOutputStream()){out.write(bytes);}}
   int code=h.getResponseCode();if(absent&&code==404)return null;
   if(code!=200&&code!=201)throw new IOException("GitHub HTTP "+code);
   try(InputStream in=h.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>600000)throw new IOException("Remote response limit");out.write(b,0,n);}return new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));}
  }finally{h.disconnect();}
 }
}
