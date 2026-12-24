package com.arthex.bridge;
import java.io.*;
final class ReplaySmoke {
 static String row(String d,String t,String contract,String bid,String ask,int score,boolean gate){
  String at=d+"T"+t+"+05:30";return String.join(",",at,at,d+"T09:15:00+05:30",d+"T15:30:00+05:30","NIFTY",contract,"2027-01-05","50",bid,ask,"100","100","20","20",String.valueOf(score),"true",String.valueOf(gate),"synthetic-test")+"\n";
 }
 static HistoricalReplay.Result run(String s)throws Exception{return HistoricalReplay.run(new StringReader(HistoricalReplay.HEADER+"\n"+s));}
 static void check(boolean x){if(!x)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  String d="2026-12-24",a="NSE_FO|A",b="NSE_FO|B";
  HistoricalReplay.Result r=run(row(d,"10:00:00",a,"99","100",90,true)+row(d,"10:00:00",b,"99","100",95,true)+row(d,"10:10:00",a,"120","121",90,true)+row(d,"10:20:00",b,"120","121",95,true));
  check(r.entries==1&&r.exits==1&&r.net==800&&r.wins==1);
  r=run(row(d,"10:00:00",a,"99","100",95,false));check(r.entries==0);
  r=run(row(d,"10:00:00",a,"399","400",95,true));check(r.entries==0);
  r=run(row(d,"14:30:00",a,"99","100",95,true));check(r.entries==0);
  r=run(row(d,"10:00:00",a,"99","100",95,true)+row("2026-12-28","10:00:00",a,"120","121",95,true));check(r.entries==1&&r.exits==0&&r.unresolved==1);
  r=run(row(d,"10:00:00",a,"99","100",95,true)+row(d,"14:55:00",a,"90","91",95,true));check(r.exits==1&&r.net==-700);
  r=run(row(d,"10:00:00",a,"99","100",95,true)+row(d,"10:01:00",a,"60","61",95,true));check(r.exits==1&&r.net==-2200);
  boolean failed=false;try{run(row(d,"10:01:00",a,"99","100",95,true)+row(d,"10:00:00",a,"99","100",95,true));}catch(IOException e){failed=true;}check(failed);
  String csv=HistoricalReplay.HEADER+"\n"+row(d,"10:00:00",a,"99","100",95,true)+row(d,"10:10:00",a,"120","121",95,true)+row(d,"14:55:00",a,"120","121",95,true)+row("2026-12-28","10:00:00",a,"99","100",95,true)+row("2026-12-28","10:20:00",a,"130","131",95,true);
  String cmp=HistoricalReplay.compare(new StringReader(csv),java.time.LocalDate.parse("2026-12-28"));
  check(cmp.contains("Current policy stop 35% / target 20%")&&cmp.contains("Research hypothesis stop 20% / target 30%")&&cmp.contains("Holdout: 2 rows, 1 closed"));
  check(HistoricalReplay.compare(new StringReader(csv),java.time.LocalDate.parse("2027-01-01")).contains("inconclusive"));
  String manifest=HistoricalCoverage.HEADER+"\n2026-12-24,NIFTY,synthetic-test\n2026-12-24,BANKNIFTY,synthetic-test\n";
  String cov=HistoricalCoverage.analyze(new StringReader(manifest),new StringReader(HistoricalReplay.HEADER+"\n"+row(d,"10:00:00",a,"99","100",95,true)));
  check(cov.contains("1/2 (50.0%)")&&cov.contains("BANKNIFTY"));
  System.out.println("11 replay checks passed (synthetic fixtures only)");
 }
}
