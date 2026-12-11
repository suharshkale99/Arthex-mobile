package com.arthex.bridge;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.Build;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;
final class Updater {
 static final String API="https://api.github.com/repos/suharshkale99/Arthex-mobile";
 static final long MAX=100L*1024*1024;
 final Context ctx; final Vault vault;
 interface Progress {void update(int percent);}
 static final class Release {
   final long id,size; final int code; final String version,notes,digest;
   Release(long id,long size,int code,String version,String notes,String digest){this.id=id;this.size=size;this.code=code;this.version=version;this.notes=notes;this.digest=digest;}
 }
 Updater(Context c){ctx=c.getApplicationContext();vault=new Vault(ctx);}
 String token()throws Exception{String t=vault.get("github_read");if(t==null||t.isEmpty())throw new IOException("Configure the read-only GitHub token first");return t;}
 static long version(PackageInfo p){return Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;}
 PackageInfo installed()throws Exception{return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(),flags());}
 static int flags(){return Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;}
 static HttpsURLConnection connect(URL u,String accept,String token)throws Exception{
   if(!"https".equals(u.getProtocol())||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))throw new IOException("Unsafe download URL");
   HttpsURLConnection c=(HttpsURLConnection)u.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(30000);
   c.setRequestProperty("Accept",accept);c.setRequestProperty("User-Agent","ARTHEX-Android-Updater");
   if(token!=null){if(!"api.github.com".equals(u.getHost()))throw new IOException("Unsafe authentication destination");c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("X-GitHub-Api-Version","2022-11-28");}
   return c;
 }
 static byte[] read(InputStream in,int max)throws Exception{try(InputStream stream=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=stream.read(b))!=-1){if(out.size()+n>max)throw new IOException("Release response too large");out.write(b,0,n);}return out.toByteArray();}}
 Release check()throws Exception{
   HttpsURLConnection c=connect(new URL(API+"/releases/latest"),"application/vnd.github+json",token());
   try{int s=c.getResponseCode();if(s==404)throw new IOException("No signed release found, or token lacks repository access");if(s!=200)throw new IOException("GitHub HTTP "+s);
     JSONObject r=new JSONObject(new String(read(c.getInputStream(),1024*1024),"UTF-8"));if(r.optBoolean("draft")||r.optBoolean("prerelease"))return null;
     JSONArray a=r.getJSONArray("assets");Release best=null;long current=version(installed());
     for(int i=0;i<a.length();i++){JSONObject x=a.getJSONObject(i);String name=x.optString("name"),digest=x.optString("digest");long size=x.optLong("size"),id=x.optLong("id");int code=UpdatePolicy.code(name);
       if(!UpdatePolicy.newer(name,current)||!"uploaded".equals(x.optString("state"))||id<=0||size<=0||size>MAX||!UpdatePolicy.digest(digest))continue;
       if(best==null||code>best.code)best=new Release(id,size,code,r.optString("tag_name"),r.optString("body"),digest);
     }return best;
   }finally{c.disconnect();}
 }
 static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte x:b)s.append(String.format(Locale.ROOT,"%02x",x&255));return s.toString();}
 static Set<String> certs(PackageInfo p)throws Exception{
   Signature[] sig=Build.VERSION.SDK_INT>=28?(p.signingInfo==null?null:p.signingInfo.getApkContentsSigners()):p.signatures;
   if(sig==null||sig.length==0)throw new IOException("APK signing certificate unavailable");Set<String> out=new HashSet<>();for(Signature s:sig)out.add(hex(MessageDigest.getInstance("SHA-256").digest(s.toByteArray())));return out;
 }
 File download(Release r,Progress progress)throws Exception{
   if(r.code<=version(installed()))throw new IOException("Update is not newer");
   File dir=new File(ctx.getCacheDir(),"updates");if(!dir.exists()&&!dir.mkdirs())throw new IOException("Cannot create update cache");
   File tmp=new File(dir,"download.tmp"),apk=new File(dir,"update.apk");if(apk.exists()&&!apk.delete())throw new IOException("Cannot clear old APK");
   HttpsURLConnection c=connect(new URL(API+"/releases/assets/"+r.id),"application/octet-stream",token());
   try{
     int status=c.getResponseCode();
     if(status==302||status==301||status==303||status==307||status==308){String location=c.getHeaderField("Location");c.disconnect();if(location==null)throw new IOException("Missing download location");URL u=new URL(location);if(!UpdatePolicy.redirectHost(u.getHost()))throw new IOException("Untrusted asset host");c=connect(u,"application/octet-stream",null);status=c.getResponseCode();}
     if(status!=200)throw new IOException("Download HTTP "+status);
     MessageDigest digest=MessageDigest.getInstance("SHA-256");long total=0;int last=-1;
     try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(tmp)){byte[] buf=new byte[32768];int n;while((n=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted())throw new IOException("Download cancelled");total+=n;if(total>r.size||total>MAX)throw new IOException("Unexpected APK size");out.write(buf,0,n);digest.update(buf,0,n);int pct=(int)(100*total/r.size);if(pct!=last){progress.update(pct);last=pct;}}}
     if(total!=r.size||!r.digest.equalsIgnoreCase("sha256:"+hex(digest.digest())))throw new IOException("APK checksum mismatch");
     if(!tmp.renameTo(apk))throw new IOException("Could not save verified APK");
     PackageInfo p=ctx.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(),flags());PackageInfo installed=installed();
     if(p==null||!ctx.getPackageName().equals(p.packageName)||version(p)!=r.code||version(p)<=version(installed)||!certs(p).equals(certs(installed))){apk.delete();throw new IOException("Package, version or signing certificate mismatch");}
     return apk;
   }catch(Exception e){tmp.delete();apk.delete();throw e;}finally{c.disconnect();}
 }
 void install(ActivityHost host)throws Exception{
   File apk=new File(new File(ctx.getCacheDir(),"updates"),"update.apk");PackageInfo p=ctx.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(),flags());PackageInfo i=installed();
   if(p==null||!ctx.getPackageName().equals(p.packageName)||version(p)<=version(i)||!certs(p).equals(certs(i)))throw new IOException("No compatible verified APK");
   Intent intent=new Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("content://"+ctx.getPackageName()+".updates/update.apk"),"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
   intent.setClipData(ClipData.newRawUri("ARTHEX update",intent.getData()));host.open(intent);
 }
 interface ActivityHost{void open(Intent i);}
}
