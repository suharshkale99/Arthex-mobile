package com.arthex.bridge;
import java.time.*;
import java.io.*;
import java.util.*;
class ResearchSmoke {
 static void ok(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  String h="SYMBOL,COMPANY NAME,Purpose,MEETING DATE,BROADCAST DATE/TIME\n";
  String s=h+"ABC,\"ABC, Limited\",Financial Results,24-Dec-2026,21-Dec-2026 19:25:04\nABC,ABC Limited,Board meeting Rescheduled,24-Dec-2026,22-Dec-2026 19:25:04\nXYZ,XYZ Limited,Board Meeting Intimation,29-Dec-2026,21-Dec-2026 19:25:04\n";
  List<EventCalendar.Event> events=EventCalendar.read(new StringReader(s),LocalDateTime.of(2026,12,24,10,0));
  ok(events.size()==2);ok(events.get(0).kind().startsWith("REVISION"));ok(events.get(1).kind().contains("NOT CONFIRMED"));
  boolean rejected=false;try{EventCalendar.read(new StringReader(h+"ABC,ABC,Financial Results,30-Feb-2027,21-Dec-2026 19:25:04\n"),LocalDateTime.of(2026,12,24,10,0));}catch(IOException e){rejected=true;}ok(rejected);
  long start=1800000000000L;List<SignalMath.Bar> daily=List.of(new SignalMath.Bar(start-86400000,98,100,95,98,100));
  List<SignalMath.Bar> m=new ArrayList<>();for(int i=0;i<20;i++)m.add(new SignalMath.Bar(start+i*60000,i<15?100:103,i<15?101:104,i<15?99:102,i<15?100:103,10));
  GapResearch.Result g=GapResearch.assess(daily,m,start,start+20*60000);ok(g.pct>0&&g.state.contains("SHADOW: RANGE BREAK"));
  g=GapResearch.assess(daily,m,start,start+14*60000);ok(g.state.contains("INCOMPLETE"));
  m.remove(0);ok(GapResearch.assess(daily,m,start,start+20*60000).state.equals("OPEN UNVERIFIED"));
  System.out.println("7 research checks passed (synthetic fixtures only)");
 }
}
