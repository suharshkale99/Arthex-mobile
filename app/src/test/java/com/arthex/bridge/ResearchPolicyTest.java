package com.arthex.bridge;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class ResearchPolicyTest {
 @Test public void missingResearchIsWarningOnly()throws Exception{
  JSONObject r=new JSONObject().put("key","NSE_EQ|INE123").put("side","CE");
  JSONArray blocks=new JSONArray(),warnings=new JSONArray();
  EvidenceGate.researchContext(r,new JSONArray(),0,0,blocks,warnings);
  assertEquals(0,blocks.length());assertTrue(warnings.length()>=3);
 }
 @Test public void materialRisksStillBlock()throws Exception{
  JSONObject r=new JSONObject().put("key","NSE_EQ|INE123").put("side","CE").put("corporate_events",new JSONArray().put(new JSONObject().put("type","Split")));
  JSONArray blocks=new JSONArray(),warnings=new JSONArray();
  EvidenceGate.researchContext(r,new JSONArray().put("headline"),0,1,blocks,warnings);
  assertEquals(2,blocks.length());
 }
 @Test public void indexDoesNotRequireCompanyResearch()throws Exception{
  JSONArray blocks=new JSONArray(),warnings=new JSONArray();
  EvidenceGate.researchContext(new JSONObject().put("key","NSE_INDEX|Nifty 50").put("side","PE"),new JSONArray(),0,0,blocks,warnings);
  assertEquals(0,blocks.length());assertEquals(0,warnings.length());
 }
}
