package com.arthex.bridge;
import java.util.Map;
public class RoutesTest {
 static int n=0;
 static void ok(boolean b){if(!b)throw new AssertionError("Failed test "+n);n++;}
 static void reject(Runnable f){try{f.run();throw new AssertionError("Should reject");}catch(IllegalArgumentException e){n++;}catch(java.time.format.DateTimeParseException e){n++;}}
 public static void main(String[] args){
  ok(Routes.path("market_quotes",Map.of("instrument_keys","NSE_INDEX|Nifty 50,NSE_FO|123")).equals("/v2/market-quote/quotes?instrument_key=NSE_INDEX%7CNifty+50%2CNSE_FO%7C123"));
  ok(Routes.path("option_chain",Map.of("instrument_key","NSE_INDEX|Nifty 50","expiry_date","2026-12-15")).contains("expiry_date=2026-12-15"));
  ok(Routes.path("historical_minutes",Map.of("instrument_key","NSE_INDEX|Nifty 50","interval","3","from_date","2026-12-01","to_date","2026-12-11")).contains("/minutes/3/2026-12-11/2026-12-01"));
  ok(Routes.path("historical_minutes",Map.of("instrument_key","NSE_FO|123","interval","10","from_date","2026-12-01","to_date","2026-12-11")).contains("/minutes/10/"));
  ok(Routes.path("market_status",Map.of()).equals("/v2/market/status/NFO"));
  ok(Routes.path("option_contracts",Map.of("instrument_key","NSE_INDEX|Nifty Bank")).endsWith("NSE_INDEX%7CNifty+Bank"));
  ok(Routes.path("intraday_candles",Map.of("instrument_key","NSE_FO|123")).endsWith("/1minute"));
  ok(Routes.path("intraday_5m",Map.of("instrument_key","NSE_FO|123")).endsWith("/minutes/5"));
  reject(()->Routes.path("order_place",Map.of()));reject(()->Routes.path("market_quotes",Map.of("instrument_keys","https://evil.test")));reject(()->Routes.path("market_quotes",Map.of("instrument_keys","NSE_FO|123&evil=1")));reject(()->Routes.path("option_chain",Map.of("instrument_key","NSE_FO|123","expiry_date","2026-12-15")));reject(()->Routes.path("market_timings",Map.of("date","2026-13-40")));reject(()->Routes.path("historical_minutes",Map.of("instrument_key","NSE_FO|123","interval","1","from_date","2026-12-01","to_date","2026-12-11")));reject(()->Routes.path("historical_minutes",Map.of("instrument_key","NSE_FO|123","interval","3","from_date","2026-11-01","to_date","2026-12-11")));reject(()->Routes.path("intraday_candles",Map.of("instrument_key","NSE_FO|123","interval","../../orders")));reject(()->Routes.path("market_quotes",Map.of("instrument_keys",("NSE_FO|1,").repeat(100)+"NSE_FO|2")));
  String s="a".repeat(43);ok(Routes.auth("Bearer "+s,s));ok(!Routes.auth("Bearer wrong",s));ok(!Routes.auth(null,s));ok(!Routes.auth("Bearer short","short"));
  System.out.println(n+" route and auth checks passed");
 }
}
