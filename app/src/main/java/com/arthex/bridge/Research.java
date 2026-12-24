package com.arthex.bridge;
import android.util.JsonReader;
import java.io.*;
import java.net.*;
import java.time.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;
final class Research {
 static final String MASTER="https://assets.upstox.com/market-quote/instruments/exchange/NSE.json.gz";
 static final int NEWS_LIMIT=30;
 interface Progress {void update(String message);}
 static JSONObject data(JSONObject r)throws Exception{
   if(!r.optBoolean("ok"))throw new IOException("Provider HTTP "+r.optInt("http_status"));
   return r.getJSONObject("provider_response").getJSONObject("data");
 }
 static Map<String,String> universe()throws Exception{return universe(new HashMap<>());}
 static Map<String,String> universe(Map<String,String> companyNames)throws Exception{
   Map<String,String> u=new TreeMap<>(); HttpsURLConnection c=(HttpsURLConnection)new URL(MASTER).openConnection();
   c.setConnectTimeout(15000);c.setReadTimeout(30000);c.setInstanceFollowRedirects(false);
   try{if(c.getResponseCode()!=200)throw new IOException("Instrument master unavailable");
     try(JsonReader r=new JsonReader(new InputStreamReader(new GZIPInputStream(c.getInputStream()),"UTF-8"))){
       r.beginArray();int count=0;long now=System.currentTimeMillis();
       while(r.hasNext()){if(++count>500000)throw new IOException("Master too large");String seg="",type="",key="",sym="",instrumentKey="",name="";long expiry=0;
         r.beginObject();while(r.hasNext()){String n=r.nextName();switch(n){
           case "instrument_key":if(r.peek()==android.util.JsonToken.STRING)instrumentKey=r.nextString();else r.skipValue();break;case "name":if(r.peek()==android.util.JsonToken.STRING)name=r.nextString();else r.skipValue();break;case "segment":seg=r.nextString();break;case "instrument_type":type=r.nextString();break;
           case "underlying_key": if(r.peek()==android.util.JsonToken.STRING)key=r.nextString();else r.skipValue();break;
           case "underlying_symbol":if(r.peek()==android.util.JsonToken.STRING)sym=r.nextString();else r.skipValue();break;
           case "expiry":if(r.peek()==android.util.JsonToken.NUMBER)expiry=r.nextLong();else r.skipValue();break;default:r.skipValue();
         }}r.endObject();
         if(seg.equals("NSE_EQ")&&instrumentKey.startsWith("NSE_EQ|")&&!name.isEmpty())companyNames.put(instrumentKey,name);
         if(seg.equals("NSE_FO")&&(type.equals("CE")||type.equals("PE"))&&expiry>now&&(key.startsWith("NSE_EQ|")||key.startsWith("NSE_INDEX|"))&&!sym.isEmpty())u.put(key,sym);
       }r.endArray();
     }
   }finally{c.disconnect();}
   if(u.isEmpty())throw new IOException("No active option underlyings found");return u;
 }
 static long quoteTime(JSONObject q){return parseTime(q.optString("timestamp"));}
 static long parseTime(String value){try{if(value.matches("[0-9]{13}"))return Long.parseLong(value);return OffsetDateTime.parse(value).toInstant().toEpochMilli();}catch(Exception e){return 0;}}
 static JSONObject run(Vault v,Progress p)throws Exception{return run(v,p,false);}
 static JSONObject run(Vault v,Progress p,boolean full)throws Exception{
   p.update("Discovering active F&O instruments");Map<String,String> companyNames=new HashMap<>();Map<String,String> u=universe(companyNames);List<String> keys=new ArrayList<>(u.keySet());List<JSONObject> rows=new ArrayList<>();Upstox api=new Upstox(v);
   int received=0;String error="";long start=System.currentTimeMillis();
   Set<String> seen=new HashSet<>();
   for(int i=0;i<keys.size();i+=100){p.update("Market quotes "+i+" / "+keys.size());
     try{JSONObject d=data(api.request("market_quotes",Collections.singletonMap("instrument_keys",String.join(",",keys.subList(i,Math.min(i+100,keys.size()))))));
       Iterator<String> it=d.keys();while(it.hasNext()){JSONObject q=d.optJSONObject(it.next());if(q==null)continue;String key=q.optString("instrument_token");if(!u.containsKey(key)||!seen.add(key))continue;
         double last=q.optDouble("last_price"),change=q.optDouble("net_change"),prev=last-change;long ts=quoteTime(q),age=System.currentTimeMillis()-ts;
         if(!Double.isFinite(last)||!Double.isFinite(change)||prev<=0||last<=0||age<0||age>120000)continue;
         received++;rows.add(new JSONObject().put("symbol",u.get(key)).put("key",key).put("last",last).put("pct",100*change/prev).put("timestamp",q.optString("timestamp")).put("age_seconds",Math.max(0,age)/1000).put("screen_quote_px",last).put("screen_quote_ms",ts));
       }
     }catch(Exception ex){error=ex instanceof IOException?ex.getMessage():"Quote response invalid";break;}
   }
   rows.sort((a,b)->Double.compare(Math.abs(b.optDouble("pct")),Math.abs(a.optDouble("pct"))));
   // News selection uses initial quote ranking; intelligence subsequently reorders rows.
   JSONArray news=new JSONArray();String newsStatus="No equity candidates";List<String> nk=new ArrayList<>();for(JSONObject r:rows){String k=r.optString("key");if(k.startsWith("NSE_EQ|")&&nk.size()<NEWS_LIMIT)nk.add(k);}
   if(!nk.isEmpty()){p.update("Reading news for "+nk.size()+" equity movers");
     try{JSONObject wrapper=api.request("news",Collections.singletonMap("instrument_keys",String.join(",",nk)));JSONObject d=data(wrapper);Set<String> links=new HashSet<>();Iterator<String> it=d.keys();List<JSONObject> articles=new ArrayList<>();
       while(it.hasNext()){String k=it.next();JSONArray a=d.optJSONArray(k);if(a==null||!nk.contains(k))continue;for(int j=0;j<a.length();j++){JSONObject n=a.optJSONObject(j);if(n==null)continue;String link=n.optString("article_link");long ts=n.optLong("published_time");if(link.isEmpty()||ts<=0||ts>System.currentTimeMillis()||!links.add(k+"|"+link))continue;
         articles.add(new JSONObject().put("key",k).put("symbol",u.get(k)).put("company_name",companyNames.getOrDefault(k,"")).put("heading",n.optString("heading")).put("summary",n.optString("summary")).put("published_time",ts).put("article_link",link));
       }}articles.sort((a,b)->Long.compare(b.optLong("published_time"),a.optLong("published_time")));for(JSONObject a:articles)news.put(a);
       newsStatus="Provider news: first page, "+nk.size()+" equity keys; not exhaustive";
     }catch(Exception ex){newsStatus="News unavailable; check token entitlement or response";}
   }
   JSONObject intelligence=error.isEmpty()?Intelligence.enrich(api,rows,p,full):new JSONObject().put("verdict","BLOCKED — incomplete quote requests");
   JSONObject context=error.isEmpty()&&!intelligence.optBoolean("halted")?MarketContext.enrich(api,rows,p):new JSONObject().put("scope","Blocked by earlier provider error");
   if(context.optBoolean("halted"))intelligence.put("provider_halted",true);
   if(error.isEmpty())Intelligence.finalists(api,rows,intelligence,p);
   JSONObject session;try{session=EvidenceGate.session(api);}catch(Exception ex){session=new JSONObject().put("broker_session_open",false).put("status","UNVERIFIED");}
   EvidenceGate.annotate(rows,news,session);
   JSONObject calendar;try{calendar=new EventStore(v.context()).load();}catch(Exception e){calendar=new JSONObject().put("imported_ms",0).put("events",new JSONArray());}
   LocalDate today=LocalDate.now(Upstox.IST);
   for(JSONObject row:rows){
    row.put("calendar_imported_ms",calendar.optLong("imported_ms")).put("calendar_events",EventStore.relevant(calendar,row.optString("symbol"),today));
    AgentReview.annotate(row);
   }

   rows.sort((a,b)->Integer.compare(b.optInt("research_confidence_score",-1),a.optInt("research_confidence_score",-1)));
   JSONArray ranks=new JSONArray();for(JSONObject row:rows)ranks.put(row);
   return new JSONObject().put("context",context).put("session",session).put("intelligence",intelligence).put("as_of",Upstox.now()).put("started_ms",start).put("universe",u.size()).put("received",received).put("status",received==u.size()?"QUOTES COMPLETE":"PARTIAL").put("error",error).put("rows",ranks).put("news",news).put("news_status",newsStatus).put("decision","Paper candidates require mandatory evidence PASS; optional research gaps are warnings");
 }
}

