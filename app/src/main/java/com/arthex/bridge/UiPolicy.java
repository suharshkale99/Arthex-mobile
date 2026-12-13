package com.arthex.bridge;
import org.json.JSONObject;
import java.util.Locale;
final class UiPolicy {
 private static String normalize(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}
 static boolean matchesNews(JSONObject n,String query){
  String q=normalize(query);if(q.isEmpty())return true;
  return normalize(n.optString("symbol")).contains(q)||normalize(n.optString("company_name")).contains(q)||normalize(n.optString("heading")).contains(q);
 }
}
