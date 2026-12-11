package com.arthex.bridge;
import java.util.*;
import java.util.regex.Pattern;
/** Conservative text flags, not verified facts or a probability model. */
final class ContextMath {
 static final Pattern POS=Pattern.compile("\\b(beat estimates|beats estimates|profit (rises|rose|surges|jumps)|revenue (rises|rose|surges)|wins order|secured order|raises guidance|raised guidance)\\b");
 static final Pattern NEG=Pattern.compile("\\b(misses estimates|missed estimates|profit (falls|fell|drops|slumps)|revenue (falls|fell|drops)|cuts guidance|cut guidance|fraud|defaulted|regulatory penalty)\\b");
 static final Pattern UNCERTAIN=Pattern.compile("\\b(may|might|could|expected|forecast|rumor|rumour|denies|denied|not|no|if)\\b");
 static int flag(String h){String x=h.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]"," ").replaceAll(" +"," ");if(UNCERTAIN.matcher(x).find())return 0;boolean p=POS.matcher(x).find(),n=NEG.matcher(x).find();return p==n?0:p?1:-1;}
 static String sentiment(int p,int n){return p>0&&n>0?"MIXED":p>0?"POSITIVE TEXT FLAG":n>0?"NEGATIVE TEXT FLAG":"UNKNOWN";}
 static double median(List<Double> values){List<Double> x=new ArrayList<>();for(double v:values)if(Double.isFinite(v))x.add(v);if(x.size()<3)return Double.NaN;Collections.sort(x);int n=x.size();return n%2==0?(x.get(n/2-1)+x.get(n/2))/2:x.get(n/2);}
}
