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
    private static long nextRequestMs=0, blockedUntilMs=0;
    private static final java.util.ArrayDeque<Long> recent=new java.util.ArrayDeque<>();
    private static synchronized void throttle(String route) throws InterruptedException, IOException {
        long now=android.os.SystemClock.elapsedRealtime();
        if(blockedUntilMs>now)throw new IOException("Provider HTTP 429: cooldown active");
        while(!recent.isEmpty()&&now-recent.peekFirst()>=1800000)recent.removeFirst();
        boolean priority="market_quotes".equals(route)||"market_status".equals(route)||"market_timings".equals(route);
        if(recent.size()>=(priority?1950:1800))throw new IOException("Provider HTTP 429: local rolling request budget reached");
        if(nextRequestMs>now)Thread.sleep(nextRequestMs-now);
        recent.addLast(android.os.SystemClock.elapsedRealtime());
        nextRequestMs=android.os.SystemClock.elapsedRealtime()+250;
    }
    private static synchronized void coolDown(String retry){
        long delay=60000;
        try{delay=Math.max(1000,Math.multiplyExact(Long.parseLong(retry),1000));}catch(Exception ignored){
            try{delay=Math.max(1000,ZonedDateTime.parse(retry,java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli()-System.currentTimeMillis());}catch(Exception ignoredDate){}
        }
        long now=android.os.SystemClock.elapsedRealtime();
        blockedUntilMs=Math.max(blockedUntilMs,now+Math.min(delay,Long.MAX_VALUE-now));
    }
    Upstox(Vault v){vault=v;}
    synchronized JSONObject request(String name,Map<String,String> args)throws Exception{
        String path=Routes.path(name,args);String t=vault.get("upstox");if(t==null||t.trim().isEmpty())throw new IllegalStateException("Analytics token not configured");
        throttle(name);
        HttpsURLConnection c=(HttpsURLConnection)new URL(Routes.BASE+path).openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setRequestMethod("GET");c.setRequestProperty("Accept","application/json");c.setRequestProperty("Authorization","Bearer "+t);
        String start=now();try{int status=c.getResponseCode();JSONObject out=new JSONObject().put("provider","Upstox").put("source",Routes.BASE+path).put("requested_at_ist",start).put("received_at_ist",now()).put("http_status",status).put("data_mode","provider snapshot; exchange freshness not independently verified");
        if(status!=200){out.put("ok",false).put("error",status==401||status==403?"Authorization denied":status==429?"Rate limit; wait before retrying":"Upstream request failed");String retry=c.getHeaderField("Retry-After");if(retry!=null)out.put("retry_after",retry);if(status==429)coolDown(retry);return out;}
        ByteArrayOutputStream b=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(b.size()+n>4_000_000)throw new IOException("Response too large; narrow request");b.write(buf,0,n);}}
        JSONObject payload=new JSONObject(b.toString("UTF-8"));out.put("received_at_ist",now()).put("ok","success".equals(payload.optString("status"))).put("provider_response",payload);return out;
        }finally{c.disconnect();}
    }
}

