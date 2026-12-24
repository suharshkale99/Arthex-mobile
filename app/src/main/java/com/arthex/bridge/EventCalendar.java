package com.arthex.bridge;
import java.io.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
/** Import-only board meeting research. A generic meeting is not an earnings date. */
final class EventCalendar {
 static final String SOURCE="https://www.nseindia.com/companies-listing/corporate-filings-board-meetings";
 static final int MAX_ROWS=10000;
 static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd-MMM-uuuu",Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT);
 static final DateTimeFormatter STAMP=DateTimeFormatter.ofPattern("dd-MMM-uuuu HH:mm:ss",Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT);
 static final class Event{
  final String symbol,company,purpose;final LocalDate date;final LocalDateTime announced;
  Event(String s,String c,String p,LocalDate d,LocalDateTime a){symbol=s;company=c;purpose=p;date=d;announced=a;}
  String kind(){String x=purpose.toLowerCase(Locale.ROOT);if(x.contains("cancel")||x.contains("reschedul")||x.contains("postpon"))return "REVISION — CHECK SOURCE";if(x.contains("financial results")||x.contains("financial result")||x.contains("quarterly results")||x.contains("annual results"))return "RESULTS-RELATED MEETING";return "BOARD MEETING — PURPOSE NOT CONFIRMED AS RESULTS";}
 }
 static List<String> csv(PushbackReader r)throws IOException{
  List<String> row=new ArrayList<>();StringBuilder field=new StringBuilder();boolean quoted=false,closed=false,any=false;int v,chars=0;
  while((v=r.read())!=-1){any=true;if(++chars>65536)throw new IOException("CSV record too long");char c=(char)v;
   if(quoted){if(c=='"'){int n=r.read();if(n=='"')field.append('"');else{quoted=false;closed=true;if(n!=-1)r.unread(n);}}else field.append(c);continue;}
   if(c=='"'){if(field.length()!=0||closed)throw new IOException("Malformed quoted field");quoted=true;continue;}
   if(c==','){row.add(field.toString());field.setLength(0);closed=false;if(row.size()>50)throw new IOException("Too many fields");continue;}
   if(c=='\r'||c=='\n'){if(c=='\r'){int n=r.read();if(n!=-1&&n!='\n')r.unread(n);}row.add(field.toString());return row;}
   if(closed&&!Character.isWhitespace(c))throw new IOException("Unexpected data after quote");
   if(!closed)field.append(c);
  }
  if(quoted)throw new IOException("Unclosed quoted field");if(!any)return null;row.add(field.toString());return row;
 }
 static String norm(String s){return s.replace("\uFEFF","").toUpperCase(Locale.ROOT).replaceAll("[^A-Z]","");}
 static int col(List<String> h,String... names)throws IOException{for(int i=0;i<h.size();i++)for(String n:names)if(norm(h.get(i)).equals(n))return i;throw new IOException("Required NSE CSV column missing: "+names[0]);}
 static LocalDate date(String s){try{return LocalDate.parse(s.trim(),DATE);}catch(Exception ignored){return LocalDate.parse(s.trim());}}
 static LocalDateTime stamp(String s){try{return LocalDateTime.parse(s.trim(),STAMP);}catch(Exception ignored){return LocalDateTime.parse(s.trim());}}
 static List<Event> read(Reader input,LocalDateTime asOf)throws IOException{
  PushbackReader r=new PushbackReader(new BufferedReader(input),1);List<String> h=csv(r);if(h==null)throw new IOException("Empty export");
  int sy=col(h,"SYMBOL","NSESYMBOL"),co=col(h,"COMPANYNAME","COMPANY"),pu=col(h,"PURPOSE","MEETINGPURPOSE"),dt=col(h,"MEETINGDATE","DATEOFMEETING"),at=col(h,"BROADCASTDATETIME","BROADCASTDATE","ANNOUNCEMENTDATETIME");
  Map<String,Event> events=new HashMap<>();List<String> row;int rows=0;
  while((row=csv(r))!=null){if(row.size()==1&&row.get(0).isBlank())continue;if(++rows>MAX_ROWS||row.size()!=h.size())throw new IOException("Unsupported NSE CSV row "+rows);
   try{String symbol=row.get(sy).trim().toUpperCase(Locale.ROOT),company=row.get(co).trim(),purpose=row.get(pu).trim();LocalDate day=date(row.get(dt));LocalDateTime announced=stamp(row.get(at));
    if(!symbol.matches("[A-Z0-9&_.-]{1,40}")||company.isEmpty()||company.length()>250||purpose.isEmpty()||purpose.length()>2000||announced.isAfter(asOf))throw new IllegalArgumentException("Invalid or future announcement");
    Event e=new Event(symbol,company,purpose,day,announced);String key=symbol+"|"+day;Event old=events.get(key);
    if(old==null||announced.isAfter(old.announced)||announced.equals(old.announced)&&e.kind().startsWith("REVISION"))events.put(key,e);
   }catch(Exception e){throw new IOException("Invalid NSE CSV row "+rows,e);}
  }
  List<Event> out=new ArrayList<>(events.values());out.sort(Comparator.comparing((Event e)->e.date).thenComparing(e->e.symbol));return out;
 }
}
