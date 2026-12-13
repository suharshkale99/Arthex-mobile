package com.arthex.bridge;
import org.junit.Test;
import java.time.*;
import static org.junit.Assert.*;
public class PaperSessionStatusTest {
 final ZoneId ist=ZoneId.of("Asia/Kolkata");
 ZonedDateTime time(int day,int hour,int minute){return ZonedDateTime.of(2026,12,day,hour,minute,0,0,ist);}
 @Test public void weekendIsExplicit(){assertTrue(PaperService.closedReason(time(13,10,0)).contains("weekend"));}
 @Test public void cutoffIsExplicit(){assertTrue(PaperService.closedReason(time(14,15,0)).contains("after 3 PM"));}
 @Test public void regularMorningCanRequestSession(){assertEquals("",PaperService.closedReason(time(14,9,0)));}
 @Test public void afternoonCanMonitor(){assertEquals("",PaperService.closedReason(time(14,14,55)));}
}
