package com.arthex.bridge;
import java.net.*;
import java.io.*;
import java.time.*;
import java.util.Map;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;
final class Upstox {
    static final ZoneId IST=ZoneId.of("Asia/Kolkata");
    static String now(){return ZonedDateTime.now(IST).toOffsetDateTime().toString();}
    private final Vault vault;
    private static long nextRequestMs=0;
    private static synchronized void throttle() throws InterruptedException {
        long now=android.os.SystemClock.elapsedRealtime();
        if(nextRequestMs>now)Thread.sleep(nextRequestMs-now);
        nextRequestMs=android.os.SystemClock.elapsedRealtime()+250;
    }
    Upstox(Vault v){vault=v;}
    synchronized JSONObject request(String name,Map<String,String> args)throws Exception{
        String path=Routes.path(name,args);String t=vault.get("upstox");if(t==null||t.trim().isEmpty())throw new IllegalStateException("Analytics token not configured");
        throttle();
        HttpsURLConnection c=(HttpsURLConnection)new URL(Routes.BASE+path).openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setRequestMethod("GET");c.setRequestProperty("Accept","application/json");c.setRequestProperty("Authorization","Bearer "+t);
        String start=now();try{int status=c.getResponseCode();JSONObject out=new JSONObject().put("provider","Upstox").put("source",Routes.BASE+path).put("requested_at_ist",start).put("received_at_ist",now()).put("http_status",status).put("data_mode","provider snapshot; exchange freshness not independently verified");
        if(status!=200){out.put("ok",false).put("error",status==401||status==403?"Authorization denied":status==429?"Rate limit; wait before retrying":"Upstream request failed");String retry=c.getHeaderField("Retry-After");if(retry!=null)out.put("retry_after",retry);return out;}
        ByteArrayOutputStream b=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(b.size()+n>4_000_000)throw new IOException("Response too large; narrow request");b.write(buf,0,n);}}
        JSONObject payload=new JSONObject(b.toString("UTF-8"));out.put("received_at_ist",now()).put("ok","success".equals(payload.optString("status"))).put("provider_response",payload);return out;
        }finally{c.disconnect();}
    }
}
