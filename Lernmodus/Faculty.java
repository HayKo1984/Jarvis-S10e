package de.jarvis.lernmodus;
import java.util.*;
import android.content.*;
import android.os.*;
import android.app.*;
import java.util.function.*;
import org.json.*;

final class Faculty {
 // Scoped to the calling lesson. Inference queues receive the id explicitly.
 static final ThreadLocal<Integer> pupil=new ThreadLocal<>();
 static final int[] ORDER={9,10,11,12,13,8,1,3,4,0};
 static boolean active(Context c){return LocalModels.enabled(c)&&Growth.p(c).getBoolean("specialists",true);}
 static boolean available(Context c,int i){return i>=0&&LocalModels.present(c,i)&&(i!=1||LocalModels.prefs(c).getBoolean("fast",true));}
 static SharedPreferences book(Context c,int i){
  return i==4?Academy.common(c):c.getSharedPreferences(i==0?"academy_lfm3":"academy_student_"+i,0);
 }
 static boolean fits(long free,long size,boolean low,int heat,boolean resident){
  if(heat>=PowerManager.THERMAL_STATUS_MODERATE||low)return false;
  return free>0&&(resident||free>size+300000000L);
 }
 static long free(Context c){
  ActivityManager.MemoryInfo m=new ActivityManager.MemoryInfo();
  c.getSystemService(ActivityManager.class).getMemoryInfo(m);
  return m.lowMemory?0:m.availMem;
 }
 static int heat(Context c){return c.getSystemService(PowerManager.class).getCurrentThermalStatus();}
 static boolean room(Context c,int id){
  return fits(free(c),LocalModels.SIZE[id],false,heat(c),LocalModels.loaded==id);
 }
 static double merit(int grade,int wins,int n,long ms,boolean loaded,int heat,int failures){
  double quality=(Math.max(0,grade)+wins+1.5)/(Math.max(0,n)+6.);
  return quality-Math.min(.10,ms/60000.)*(heat==0?1:1.6)+(loaded?.04:0)-Math.min(3,failures)*.11;
 }
 static double progress(SharedPreferences b,int f){
  int points=0,n=0;
  for(int i=0;i<Academy.rows.length;i++){
   int domain=i==15||i==16?1:i==17?2:0;
   if(domain!=f||!b.contains("score"+i))continue;
   points+=b.getInt("score"+i,0)-2;n++;
  }
  return .04*points/(n+2.);
 }
 static int pick(Context c,int f,int exclude,int exclude2,int fallback){
  return pick(c,f,exclude,exclude2,fallback,-1);
 }
 static int pick(Context c,int f,int exclude,int exclude2,int fallback,int topic){
  if(!active(c))return fallback;
  SharedPreferences p=Growth.p(c);
  long mem=free(c);int heat=heat(c);
  int best=-1;double high=-100;
  for(int id:Campus.CHAT){
   if(id==exclude||id==exclude2||!available(c,id)||!fits(mem,LocalModels.SIZE[id],false,heat,LocalModels.loaded==id))continue;
   String k="sample."+id+"."+f;
   int grade=p.getInt("skill"+f+"."+id,-1),n=p.getInt(k,0);
   if(grade<0&&n<2)continue;
   long ms=p.getLong("delay"+id,p.getLong("speed"+id,54000)/18);
   double value=merit(grade,p.getInt(k+"ok",0),n,ms,LocalModels.loaded==id,heat,p.getInt("err"+id,0));
   // The short probes are useful for speed and availability. For a known
   // subject, give the broader ten-item subject score greater influence.
   if(topic>=0)value=value*.55+Expertise.weight(id,topic);
   value+=progress(book(c,id),f);
   if(value>high){high=value;best=id;}
  }
  if(best>=0)return best;
  return fallback>=0&&fallback!=exclude&&fallback!=exclude2&&available(c,fallback)&&room(c,fallback)?fallback:-1;
 }
 static int route(Context c,String q,boolean summary){
  int base=LocalModels.primary(c);
  if(Kids.active(c)||!active(c)||LocalModels.prefs(c).getBoolean("backup",false))return base;
  int f=summary?0:Campus.domain(q);
  int topic=summary?3:Expertise.subject(q);
  if(topic<0&&!summary&&f==0&&!TaskDirector.reasoning(Rules.clean(q))&&!Routing.complex(Rules.clean(q))&&room(c,base))return base;
  int id=pick(c,f,-1,-1,base,topic);
  if(id>=0)return id;
  return available(c,1)?1:base;
 }
 static synchronized void performance(Context c,int id,long elapsed,boolean success){
  SharedPreferences p=Growth.p(c);SharedPreferences.Editor e=p.edit();
  e.putInt("err"+id,success?0:Math.min(5,p.getInt("err"+id,0)+1));
  if(success)e.putLong("delay"+id,(p.getLong("delay"+id,elapsed)*3+elapsed)/4);
  e.apply();
 }
 static int weak(SharedPreferences b,int id){
  int w=Reflection.target(b);if(w>=0)return w;
  int first=id==10||id==11?15:id==12?17:id==8||id==13?0:3;
  for(int offset=0;offset<Academy.rows.length;offset++){
   int i=(first+offset)%Academy.rows.length;
   if(!b.contains("score"+i))return i;
  }
  return Academy.rotation(b);
 }
 static int next(Context c,int cursor){
  for(int j=0;j<ORDER.length;j++){
   int i=ORDER[(cursor+j)%ORDER.length];
   if(available(c,i)){
    if(room(c,i)&&!Care.paused(Growth.p(c),i))return i;
   }
  }
  return -1;
 }
 static String school(Context c,BooleanSupplier stop,Consumer<String> progress){
  SharedPreferences original=Academy.prefs(c),g=Growth.p(c);
  boolean academy=Academy.common(c).getBoolean("daily",true)&&(original.getBoolean("turn",true)||Care.switchLesson(g));
  boolean rotate=active(c)&&academy&&Council.pending(original)<0;
  int cursor=g.getInt("schoolCursor",0);
  int id=rotate?next(c,cursor):LocalModels.primary(c);
  if(id<0)return "Unterricht wartet auf freie Ressourcen.";
  pupil.set(id);
  try{
   SharedPreferences b=Academy.prefs(c);
   boolean advance=academy&&b.getBoolean("reflectOn",true)&&Council.pending(b)<0;
   int selected=-1;
   if(academy){
    selected=Reflection.schedule(b);
    if(rotate&&Council.pending(b)<0){
     if(b.getInt("classCount",0)==0&&selected!=Reflection.ID)selected=weak(b,id);
     if(b==original)selected=Campus.next(c,selected);
    }
   }
   String msg=Teaching.session(c,false,stop,progress,selected);
   if(stop.getAsBoolean()||!Teaching.enabled(c))return msg;
   boolean completed=!msg.startsWith("Training ")&&!msg.startsWith("Keine freigegebenen")&&!msg.startsWith("Ein Training läuft");
   if(rotate||selected<0)msg+=Care.record(g,id,selected,msg);
   if(!completed)advance=false;
   if(advance)b.edit().putInt("reflectCycle",(b.getInt("reflectCycle",0)+1)%4).apply();
   if(rotate){
    for(int j=0;j<ORDER.length;j++)if(ORDER[j]==id)g.edit().putInt("schoolCursor",(j+1)%ORDER.length).apply();
    b.edit().putInt("classCount",b.getInt("classCount",0)+(completed?1:0)).putString("lastLesson",msg.split("\n")[0]).apply();
   }
   original.edit().putBoolean("turn",!academy).apply();
   return LocalModels.NAME[id]+" · "+msg;
  }finally{pupil.remove();}
 }
 static String probe(Context c,SharedPreferences p,BooleanSupplier stop){
  int step=p.getInt("rotation",0),slot=step%13,id=slot<10?ORDER[slot]:slot-5;
  if(!active(c))return Team.probe(c,p,stop);
  if(!available(c,id)||!room(c,id)){p.edit().putInt("rotation",step+1).apply();return "Modellprobe verschoben · "+LocalModels.NAME[id];}
  Object owner=new Object();String report="";long start=SystemClock.elapsedRealtime();
  try{
   Team.check(c,stop);
   if(slot>=10){
    int n=Recall.benchmark(c,owner,id);
    Team.check(c,stop);
    p.edit().putInt("vector"+id,n).putLong("speed"+id,SystemClock.elapsedRealtime()-start).apply();
    report="Suche "+n+"/6";
   }else{
    int f=(step/13)%3;
    int a=5+new Random().nextInt(50),b=a/2;
    String[] item=f==0?new String[]{"Du hast "+a+" und gibst "+b+" ab. Rest?",""+(a-b),""+(a+b)}:
     f==1?new String[]{"Python: "+a+" // 3 ergibt?",""+(a/3),""+(a/3+1)}:
     Campus.QUESTIONS[2][(step/39+slot)%3].split("[|]");
    int correct=0;
    for(int flip=0;flip<2;flip++){
     Team.check(c,stop);
     String value=Team.answer(c,owner,id,"Nur A oder B.",item[0]+"\nA) "+item[1+flip]+"\nB) "+item[2-flip],10,"root ::= [AB]");
     if(value.equals(flip==0?"A":"B"))correct++;
    }
    Team.check(c,stop);String k="sample."+id+"."+f;
    p.edit().putInt(k,p.getInt(k,0)+1).putInt(k+"ok",p.getInt(k+"ok",0)+(correct==2?1:0)).apply();
    performance(c,id,(SystemClock.elapsedRealtime()-start)/2,true);
    report=Campus.GROUP[f]+" · "+correct+"/2";
   }
  }catch(Exception e){
   if(stop.getAsBoolean())return "";
   performance(c,id,0,false);report="nicht auswertbar";
  }finally{LocalModels.release(owner);}
  p.edit().putInt("rotation",step+1).putString("recent"+id,report).apply();
  return LocalModels.NAME[id]+" · "+report;
 }
 static void rerank(Context c,String query,Research.Hit hit){
  if(Kids.active(c)||hit.items.size()<2||!active(c)||!Growth.p(c).getBoolean("semantic",true)||!available(c,7)||!room(c,7)||Growth.p(c).getInt("vector7",0)<4)return;
  Object token=new Object();
  try{
   List<String> docs=new ArrayList<>();
   for(WebSearch.Item item:hit.items){if(docs.size()>=4)break;String text=item.title+" "+item.excerpt;docs.add(text.substring(0,Math.min(230,text.length())));}
   int i=Recall.rank(c,token,query,docs);
   if(i<0||i>=docs.size()||Thread.currentThread().isInterrupted())return;
   hit.items.add(0,hit.items.remove(i));
   hit.engine=(hit.engine==null?"Suche":hit.engine)+" · lokal nach Relevanz sortiert";
   if(hit.url==null)WebSearch.preview(hit);
   Growth.count(c,"rank",1);
  }catch(Exception ignored){}finally{LocalModels.release(token);}
 }
 static String coder(Context c,BooleanSupplier stop)throws Exception{
  SharedPreferences p=Growth.p(c);
  int turn=p.getInt("coderTurn",0),id=turn%2==0?10:11,k=(turn/2)%Forge.N.length;
  if(!active(c)||Kids.active(c))return "";
  if(!available(c,id)){p.edit().putInt("coderTurn",turn+1).apply();return "";}
  if(!room(c,id))return "";
  Object token=new Object();
  try{
   Team.check(c,stop);
   Growth.count(c,"coderAttempts",1);
   p.edit().putInt("coderTurn",turn+1).apply();
   String expr=formula(c,token,id,k);
   Team.check(c,stop);long seed=new Random().nextLong();
   boolean ok=Forge.test(k,expr,seed,64)&&Forge.test(k,expr,~seed,512);
   String raw=expr;
   if(!ok){
    String fixed=Forge.repair(k,raw,seed);
    Team.check(c,stop);
    long fresh=new Random().nextLong();
    if(fixed!=null&&Forge.test(k,fixed,fresh,64)&&Forge.test(k,fixed,~fresh,512)){
     expr=fixed;ok=true;
    }
   }
   return consider(p,id,k,expr,ok,raw);
  }finally{LocalModels.release(token);}
 }
 static String formula(Context c,Object token,int id,int k)throws Exception{
   String prompt=Forge.N[k]+". A, B, C bedeuten "+Forge.DESC[k]+". Schreibe nur eine Postfixformel. Nutze jede Variable einmal. UP teilt aufgerundet, DIV abgerundet. Postfix bedeutet, dass der Operator hinter beiden Operanden steht. Für A=11 B=4 C=2 muss "+Forge.oracle(k,11,4,2)+" herauskommen, für A=3 B=5 C=7 ergibt sich "+Forge.oracle(k,3,5,7)+".";
   return Team.answer(c,token,id,"Gib nur den Ausdruck aus.",prompt,36,"root ::= var var (op \" \" var | var op \" \") op (\" 0 MAX\")?\nvar ::= [ABC] \" \"\nop ::= \"+\" | \"-\" | \"*\" | \"UP\" | \"MAX\" | \"DIV\" | \"MOD\"");
 }
 private static String consider(SharedPreferences p,int id,int k,String expr,boolean ok,String raw){
   String key="tool"+k;
   boolean install=ok&&(!p.contains(key)||expr.length()<p.getString(key,"").length());
   SharedPreferences.Editor edit=p.edit();
   if(install)edit.putString(key,expr).putLong("due"+k,System.currentTimeMillis()+Knowledge.DAY).putInt("stage"+k,1);
   String msg=LocalModels.NAME[id]+" · "+Forge.N[k]+" · "+(expr.equals(raw)?"":"lokal korrigiert · ")+(install?"übernommen":ok?"gleichwertig oder länger":"verworfen");
   edit.putString("proposal"+id,raw).putString("checkedFormula"+id,expr).putString("coding"+id,msg).apply();return msg;
 }
 static String report(Context c){
  SharedPreferences p=Growth.p(c);StringBuilder b=new StringBuilder("Individuelle Lernpläne\n");
  for(int id:ORDER){
   SharedPreferences book=book(c,id);int w=weak(book,id),n=0;
   for(int f=0;f<Academy.rows.length;f++)n+=book.getInt("runs"+f,0);
   b.append("\n").append(LocalModels.NAME[id]).append(" · ").append(n).append(" Fachprüfungen\nZiel · ").append(Academy.rows[w][0]);
   if(book.contains("lastLesson"))b.append("\nLetzte Stunde · ").append(book.getString("lastLesson",""));
   if(p.contains("recent"+id))b.append("\nProbe · ").append(p.getString("recent"+id,""));
   if(p.contains("coding"+id))b.append("\n").append(p.getString("coding"+id,""));
   b.append("\n");
  }
  b.append("\nSprachmodell Audio · ").append(Growth.sum(p,"speechOK",7)).append(" Transkriptionen, ").append(Growth.sum(p,"speechFail",7)).append(" Rückgriffe in 7 Tagen\nWebtreffer neu sortiert · ").append(Growth.sum(p,"rank",7)).append(" Suchläufe in 7 Tagen");
  return b.toString();
 }
}
