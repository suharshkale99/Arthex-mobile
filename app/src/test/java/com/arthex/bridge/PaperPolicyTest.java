package com.arthex.bridge;
import org.junit.Test;
import static org.junit.Assert.*;
import java.time.*;
public class PaperPolicyTest {
 final long now=ZonedDateTime.of(2026,12,14,10,0,0,0,PaperPolicy.IST).toInstant().toEpochMilli();
 @Test public void rejectsMissingEvidence(){assertFalse(PaperPolicy.reject(200,199,50,20000,now,now,false).isEmpty());}
 @Test public void validEntry(){assertEquals("",PaperPolicy.reject(200,199,50,20000,now,now,true));}
 @Test public void staleSpreadCapitalRisk(){
 assertTrue(PaperPolicy.reject(200,199,50,20000,now-61000,now,true).contains("stale"));
 assertTrue(PaperPolicy.reject(200,180,50,20000,now,now,true).contains("spread"));
 assertTrue(PaperPolicy.reject(500,499,50,20000,now,now,true).contains("capital"));
 assertTrue(PaperPolicy.reject(200,199,90,20000,now,now,true).contains("risk"));
 }
 @Test public void exitsAndGap(){
 PaperPolicy.Plan p=new PaperPolicy.Plan(200,50);
 assertEquals("TARGET",PaperPolicy.exitReason(p,241,now,now,now+1000));
 assertEquals("STOP_LOSS",PaperPolicy.exitReason(p,100,now,now,now+1000));
 assertEquals(-5100,PaperPolicy.pnl(p,100,100),.01);
 assertEquals("TIME_EXIT",PaperPolicy.exitReason(p,200,now,now,now));
 assertEquals("EXIT_DUE_NO_VALID_QUOTE",PaperPolicy.exitReason(p,0,0,now,now));
 }
 @Test public void sessionGates(){
 assertTrue(PaperPolicy.entryWindow(now,now-3600000,now+19800000,true));
 assertFalse(PaperPolicy.entryWindow(now,now-3600000,now+19800000,false));
 assertFalse(PaperPolicy.entryWindow(now,now-3600000,now+60000,true));
 assertEquals(now+900000,PaperPolicy.deadline(now,now+1200000));
 }
}
