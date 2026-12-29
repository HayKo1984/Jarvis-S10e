package de.jarvis.lernmodus;
import java.util.*;
import java.util.regex.*;

// Exhaustive project selection, deterministic tie break and independent recomputation.
final class Portfolio {
 static final String EXAMPLE="Optimiere Projekte: 90 Minuten, 20 Euro; Lesen 40 0 4; Basteln 50 12 7; Spielen 60 10 5";
 static final String FORMAT="Pro Projekt bitte Name, Minuten, Euro und Nutzen angeben. Maximal 16 Projekte.\n"+EXAMPLE;
 static Workpad solve(String text){
  if(!Rules.clean(text).startsWith("optimiere projekte"))return null;
  String[] rows=text.trim().split("[;\\n]+");
  Matcher h=Pattern.compile("(?iu)optimiere projekte\\s*:?\\s*(\\d{1,5})\\s*(?:minuten|min)\\s*,?\\s*(\\d{1,6})\\s*(?:€|euro)").matcher(rows[0].trim());
  if(!h.matches()||rows.length<2||rows.length>17)return new Workpad(FORMAT,"Projektplan");
  int time=Integer.parseInt(h.group(1)),cost=Integer.parseInt(h.group(2)),n=rows.length-1;
  int[] t=new int[n],c=new int[n],u=new int[n];String[] names=new String[n];Set<String> seen=new HashSet<>();
  for(int i=0;i<n;i++){
   Matcher m=Pattern.compile("([\\p{L}][\\p{L} -]{0,40}?)\\s+(\\d{1,5})\\s+(\\d{1,6})\\s+(\\d{1,5})[.!]?").matcher(rows[i+1].trim());
   if(!m.matches()||!seen.add(Rules.clean(m.group(1))))return new Workpad(FORMAT,"Projektplan");
   names[i]=m.group(1);t[i]=Integer.parseInt(m.group(2));c[i]=Integer.parseInt(m.group(3));u[i]=Integer.parseInt(m.group(4));
  }
  int best=0,score=0,minutes=0,price=0,count=0;
  for(int bits=1;bits<(1<<n);bits++){
   int a=0,b=0,d=0;
   for(int mask=bits;mask>0;mask&=mask-1){int i=Integer.numberOfTrailingZeros(mask);a+=t[i];b+=c[i];d+=u[i];}
   if(a>time||b>cost)continue;
   count++;
   if(best==0||d>score||d==score&&(b<price||b==price&&a<minutes)){best=bits;score=d;minutes=a;price=b;}
  }
  if(best==0)return new Workpad("Kein Projekt passt in beide Grenzen.","Projektplan");
  StringJoiner chosen=new StringJoiner(", ");int left=time,money=cost,points=score;
  for(int j=0;j<n;j++)if((best&(1<<j))!=0){chosen.add(names[j]);left-=t[j];money-=c[j];points-=u[j];}
  if(left<0||money<0||points!=0||left+minutes!=time||money+price!=cost)throw new IllegalStateException();
  return new Workpad(chosen+" · "+score+" Nutzenpunkte. "+minutes+" Minuten, "+price+" Euro. Übrig bleiben "+left+" Minuten und "+money+" Euro.",count+" passende Kombinationen · höchster Nutzen, dann Preis und Zeit");
 }
}

