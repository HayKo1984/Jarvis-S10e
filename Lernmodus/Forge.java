package de.jarvis.lernmodus;
import java.util.*;
import android.content.*;

// Enumerate bounded pure programs, select on development data, validate on a fresh stream.
final class Forge {
 static final String[] N={"Paketkosten","Seriendauer","Parallelkosten","Restbudget","Tagesbedarf","Sicherheitsbestand"};
 static final String[] DESC={"Stück, Packungsgröße, Preis je Packung","Stück, Stückzeit, Rüstzeit","Dauer A, Dauer B, Preis pro Zeiteinheit bei parallelem Betrieb","Budget, Menge, Stückpreis (mindestens null übrig)","Menge, Reserve, Tage (aufgerundet pro Tag)","Mindestmenge, Verbrauch, Bestand (fehlende Menge)"};
 static long oracle(int k,long a,long b,long c){
  switch(k){
   case 0:return ((a+b-1)/b)*c;
   case 1:return a*b+c;
   case 2:return (a>=b?a:b)*c;
   case 3:return a>b*c?a-b*c:0;
   case 4:return (a+b+c-1)/c;
   case 5:return Math.max(0,a+b-c);
   default:throw new IllegalArgumentException();
  }
 }
 static final String[] OPS={"+","-","*","DIV","UP","MAX","MOD"};
 static boolean test(int k,String expr,long seed,int count){
  Random rand=new Random(seed);
  try{
   for(int j=0;j<count;j++){
    int size=count<50?17:9999;
    long a=j%11==0?0:rand.nextInt(size),b=1+rand.nextInt(size),c=1+rand.nextInt(size);
    if(j%4==0)a=b*c%size;
    if(j%5==1)a=b;
    if(j%7==3)c=1;
    if(Strategy.FULL.eval(expr,a,b,c)!=oracle(k,a,b,c))return false;
   }
   return true;
  }catch(RuntimeException e){return false;}
 }
 // Preserve the model's operand order and expression tree. Try two operator slots only.
 static String repair(int k,String expr,long seed){
  String[] words=expr.trim().split(" ");
  if(words.length!=5&&words.length!=7)return null;
  if(words.length==7&&(!words[5].equals("0")||!words[6].equals("MAX")))return null;
  int i=words[2].matches("[ABC]")?3:2;
  if(!words[0].matches("[ABC]")||!words[1].matches("[ABC]")||!words[5-i].matches("[ABC]"))return null;
  if(!Arrays.asList(OPS).contains(words[i])||!Arrays.asList(OPS).contains(words[4]))return null;
  for(String x:OPS)for(String y:OPS){
   words[i]=x;words[4]=y;
   String candidate=String.join(" ",words);
   if(test(k,candidate,seed,32))return candidate;
  }
  return null;
 }
 static String find(int k,long seed,int[] attempts){
  for(String suffix:new String[]{""," 0 MAX"})
   for(String vars:new String[]{"ABC","ACB","BAC","BCA","CAB","CBA"})
    for(String x:OPS)for(String y:OPS){
     char a=vars.charAt(0),b=vars.charAt(1),c=vars.charAt(2);
     for(String e:new String[]{a+" "+b+" "+x+" "+c+" "+y,a+" "+b+" "+c+" "+x+" "+y}){
      attempts[0]++;
      if(test(k,e+suffix,seed,32))return e+suffix;
     }
    }
  return null;
 }
 static String cycle(SharedPreferences p,long now){
  int k=-1;long min=Long.MAX_VALUE;
  for(int i=0;i<N.length;i++){
   long due=p.getLong("due"+i,0);
   if(due<=now&&due<min){k=i;min=due;}
  }
  if(k<0)return "";
  long seed=new Random().nextLong();
  String key="tool"+k,expr=p.getString(key,null);
  boolean repeat=expr!=null;
  int[] count={0};
  if(!repeat)expr=find(k,seed,count);
  boolean pass=expr!=null&&test(k,expr,~seed,256);
  int stage=pass?Math.min(3,p.getInt("stage"+k,0)+1):0;
  String result=N[k]+" · "+(repeat?"Wiederholung":count[0]+" Varianten geprüft")+" · "+(pass?"256 neue Fälle bestanden":"verworfen");
  SharedPreferences.Editor edit=p.edit().putLong("due"+k,now+Knowledge.DAY*(stage<=1?1:stage==2?3:7))
    .putInt("stage"+k,stage).putLong("seed"+k,seed).putString("lastTool",result);
  if(pass)edit.putString(key,expr);else edit.remove(key);
  edit.apply();
  return result;
 }
 static Long compute(SharedPreferences p,int k,long a,long b,long c){
  if(a<0||b<=0||c<=0||Math.max(a,Math.max(b,c))>1000000)return null;
  String e=p.getString("tool"+k,null);if(e==null)return null;
  try{
   long v=Strategy.FULL.eval(e,a,b,c);
   if(v==oracle(k,a,b,c))return v;
  }catch(RuntimeException ignored){}
  p.edit().remove("tool"+k).putLong("due"+k,0).putInt("stage"+k,0).apply();
  return null;
 }
 static String tools(SharedPreferences p){
  StringBuilder b=new StringBuilder("Beispiel · Werkzeug Paketkosten 53 12 7\nNur ganze Zahlen, Wert 2 und 3 positiv, maximal eine Million.");
  for(int i=0;i<N.length;i++)b.append("\n\n").append(N[i]).append(p.contains("tool"+i)?" · geprüft × "+p.getInt("stage"+i,0):" · offen").append("\n").append(DESC[i]);
  return b.toString();
 }
 static String run(SharedPreferences p,String s){
  String[] words=s.split(" ");
  if(words.length==5)for(int k=0;k<N.length;k++)if(words[1].equalsIgnoreCase(N[k])){
   try{
    Long v=compute(p,k,Long.parseLong(words[2]),Long.parseLong(words[3]),Long.parseLong(words[4]));
    if(v!=null)return N[k]+" · "+v;
   }catch(NumberFormatException ignored){}
  }
  return tools(p);
 }
}

