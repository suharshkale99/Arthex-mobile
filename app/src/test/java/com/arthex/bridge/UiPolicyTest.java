package com.arthex.bridge;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
public class UiPolicyTest {
 @Test public void filtersByNameAndTicker()throws Exception{
  JSONObject n=new JSONObject().put("symbol","TCS").put("company_name","Tata Consultancy Services").put("heading","Quarterly update");
  assertTrue(UiPolicy.matchesNews(n,"tcs"));assertTrue(UiPolicy.matchesNews(n,"Tata Consultancy"));
  assertTrue(UiPolicy.matchesNews(n,"  "));assertFalse(UiPolicy.matchesNews(n,"Infosys"));
 }
 @Test public void olderSnapshotsSupportHeadlineAndSymbol()throws Exception{
  JSONObject n=new JSONObject().put("symbol","HDFCBANK").put("heading","HDFC Bank announces update");
  assertTrue(UiPolicy.matchesNews(n,"HDFC BANK"));assertFalse(UiPolicy.matchesNews(n,"ABB"));
 }
}
