package com.arthex.bridge;
import java.io.*;
import java.time.*;
import java.util.*;
/** Point-in-time manifest comparison only; presence of a symbol isn't sufficient quote coverage or source authentication. */
final class HistoricalCoverage {
 static final String HEADER="session_date,symbol,source";
 static String analyze(Reader manifest,Reader quotes)throws IOException{
  BufferedReader r=new BufferedReader(manifest);
  if(!HEADER.equals(HistoricalReplay.boundedLine(r)))throw new IOException("Universe manifest header mismatch");
  TreeMap<LocalDate,Set<String>> expected=new TreeMap<>(),observed=new TreeMap<>();String line;int n=0;
  while((line=HistoricalReplay.boundedLine(r))!=null){
   if(line.isBlank())continue;if(++n>250000)throw new IOException("Manifest too large");
   String[] x=line.split(",",-1);try{if(x.length!=3||x[1].isBlank()||x[2].isBlank()||x[1].length()>80||!expected.computeIfAbsent(LocalDate.parse(x[0]),z->new TreeSet<>()).add(x[1].toUpperCase(Locale.ROOT)))throw new IllegalArgumentException();}catch(RuntimeException e){throw new IOException("Invalid/duplicate manifest row "+n,e);}
  }
  if(expected.isEmpty())throw new IOException("No historical universe");
  HistoricalReplay.read(quotes,g->{for(HistoricalReplay.Quote q:g)if(q.entryExecutable()&&q.expiry.isAfter(HistoricalReplay.day(q.now)))observed.computeIfAbsent(HistoricalReplay.day(q.now),z->new TreeSet<>()).add(q.symbol.toUpperCase(Locale.ROOT));});
  int total=0,covered=0,extra=0;StringBuilder b=new StringBuilder("Point-in-time universe coverage — imported manifest, not independently authenticated\n");
  for(Map.Entry<LocalDate,Set<String>> e:expected.entrySet()){Set<String> actual=observed.getOrDefault(e.getKey(),Collections.emptySet());Set<String> missing=new TreeSet<>(e.getValue());missing.removeAll(actual);total+=e.getValue().size();covered+=e.getValue().size()-missing.size();
   if(b.length()<16000)b.append(e.getKey()).append(": ").append(e.getValue().size()-missing.size()).append("/").append(e.getValue().size()).append(" symbol-days with executable quote evidence; missing ").append(new ArrayList<>(missing).subList(0,Math.min(20,missing.size()))).append(missing.size()>20?" …":"").append("\n");
  }
  for(Map.Entry<LocalDate,Set<String>> e:observed.entrySet())for(String symbol:e.getValue())if(!expected.getOrDefault(e.getKey(),Collections.emptySet()).contains(symbol))extra++;
  return b.append(String.format(Locale.ROOT,"\nTotal presence: %d/%d (%.1f%%); extra symbol-days: %d.\n",covered,total,100.0*covered/total,extra)).append("A present symbol-day only has at least one executable quote record. It does not establish continuous depth, historical eligibility, all strikes, candidate fairness or unbiased profitability. Verify NIFTY/BANKNIFTY/FINNIFTY and every eligible stock in the manifest before a full-market claim.").toString();
 }
}
