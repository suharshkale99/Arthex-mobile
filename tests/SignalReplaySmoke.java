package com.arthex.bridge;
import java.io.*;
import java.time.*;
final class SignalReplaySmoke {
 public static void main(String[] args)throws Exception{
  String row="2026-12-24T09:20:00+05:30,2026-12-24T09:20:00+05:30,NIFTY,5m,100,102,99,101,100,synthetic-fixture\n";
  String result=SignalReplay.run(new StringReader(SignalReplay.HEADER+"\n"+row),LocalDate.parse("2026-12-24"));
  if(!result.contains("no option P&L")||!result.contains("Holdout from 2026-12-24"))throw new AssertionError();
  try{SignalReplay.run(new StringReader(SignalReplay.HEADER+"\n"+row.replace("09:20:00+05:30,2026","09:19:00+05:30,2026")),null);throw new AssertionError("Future bar admitted");}catch(IOException expected){}
  try{SignalReplay.run(new StringReader(SignalReplay.HEADER+"\n"+row+row),null);throw new AssertionError("Duplicate bar admitted");}catch(IOException expected){}
  System.out.println("3 signal replay checks passed (synthetic fixtures only)");
 }
}
