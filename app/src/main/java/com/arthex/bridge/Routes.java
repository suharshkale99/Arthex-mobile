package com.arthex.bridge;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;
import java.security.MessageDigest;
final class Routes {
    static final String BASE="https://api.upstox.com";
    static String enc(String s){ try{return URLEncoder.encode(s,"UTF-8");}catch(java.io.UnsupportedEncodingException e){throw new AssertionError(e);} }
    static String require(Map<String,String> a,String k){ String s=a.get(k); if(s==null||s.trim().isEmpty())throw new IllegalArgumentException("Missing "+k); return s; }
    static String key(String s){ if(!s.matches("NSE_(EQ|FO|INDEX)\\|[A-Za-z0-9 .&_-]{1,80}"))throw new IllegalArgumentException("Invalid NSE key"); return s; }
    static String underlying(String s){ key(s); if(s.startsWith("NSE_FO|"))throw new IllegalArgumentException("Underlying key required"); return s; }
    static String date(String s){ return LocalDate.parse(s).toString(); }
    static String path(String name,Map<String,String> a){
        switch(name){
            case "market_quotes": {
                String[] keys=require(a,"instrument_keys").split(",",-1); if(keys.length>100)throw new IllegalArgumentException("Maximum 100 keys per call");
                for(String k:keys)key(k); return "/v2/market-quote/quotes?instrument_key="+enc(String.join(",",keys));
            }
            case "news": {String[] keys=require(a,"instrument_keys").split(",",-1);if(keys.length>30)throw new IllegalArgumentException("Maximum 30 news keys");for(String k:keys)if(!key(k).startsWith("NSE_EQ|"))throw new IllegalArgumentException("Equities only");return "/v2/news?category=instrument_keys&instrument_keys="+enc(String.join(",",keys))+"&page_number=1&page_size=100";}
            case "option_contracts": return "/v2/option/contract?instrument_key="+enc(underlying(require(a,"instrument_key")))+(a.containsKey("expiry_date")?"&expiry_date="+enc(date(a.get("expiry_date"))):"");
            case "option_chain": return "/v2/option/chain?instrument_key="+enc(underlying(require(a,"instrument_key")))+"&expiry_date="+enc(date(require(a,"expiry_date")));
            case "daily_history": {
                LocalDate to=LocalDate.parse(require(a,"to_date")),from=LocalDate.parse(require(a,"from_date"));
                if(from.isAfter(to)||java.time.temporal.ChronoUnit.DAYS.between(from,to)>180)throw new IllegalArgumentException("Invalid daily range");
                return "/v3/historical-candle/"+enc(key(require(a,"instrument_key")))+"/days/1/"+to+"/"+from;
            }
            case "historical_1m": // Device-local backtesting only; not exposed by BridgeServer.
            case "historical_minutes": {
                String interval=name.equals("historical_1m")?"1":require(a,"interval");if(!name.equals("historical_1m")&&!interval.matches("3|5|10"))throw new IllegalArgumentException("Only 3m, 5m and 10m history enabled");
                LocalDate to=LocalDate.parse(require(a,"to_date")),from=LocalDate.parse(require(a,"from_date"));long days=java.time.temporal.ChronoUnit.DAYS.between(from,to);
                if(days<0||days>31)throw new IllegalArgumentException("Minute history limited to 31 days");
                return "/v3/historical-candle/"+enc(key(require(a,"instrument_key")))+"/minutes/"+interval+"/"+to+"/"+from;
            }
            case "intraday_1m": return "/v3/historical-candle/intraday/"+enc(key(require(a,"instrument_key")))+"/minutes/1";
            case "intraday_5m": return "/v3/historical-candle/intraday/"+enc(key(require(a,"instrument_key")))+"/minutes/5";
            case "intraday_candles": {String i=a.getOrDefault("interval","1minute"); if(!i.equals("1minute")&&!i.equals("30minute"))throw new IllegalArgumentException("Use 1minute or 30minute"); return "/v2/historical-candle/intraday/"+enc(key(require(a,"instrument_key")))+"/"+i;}
            case "company_profile":
            case "income_statement":
            case "corporate_actions": {
                String k=require(a,"instrument_key");
                if(!k.startsWith("NSE_EQ|")||!k.substring(7).matches("INE[A-Z0-9]{9}"))throw new IllegalArgumentException("Equity ISIN required");
                String endpoint=name.equals("company_profile")?"profile":name.equals("income_statement")?"income-statement?type=consolidated&time_period=quarterly&fs=false":"corporate-actions";
                return "/v2/fundamentals/"+k.substring(7)+"/"+endpoint;
            }
            case "market_status": return "/v2/market/status/NFO";
            case "market_timings": return "/v2/market/timings/"+date(require(a,"date"));
            case "market_holidays": return "/v2/market/holidays";
            default: throw new IllegalArgumentException("Tool not allowed");
        }
    }
    static boolean auth(String h,String secret){return secret!=null&&secret.length()>=32&&h!=null&&MessageDigest.isEqual(h.getBytes(StandardCharsets.UTF_8),("Bearer "+secret).getBytes(StandardCharsets.UTF_8));}
}

