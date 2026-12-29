package de.jarvis.lernmodus;
import android.content.*;
import android.database.Cursor;
import android.net.*;
import android.os.*;
import android.util.Base64;
import org.json.*;
import java.util.*;
import java.nio.*;
import java.nio.file.Files;
import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;

// USB bridge for the paired ADB shell. No commands, arbitrary filenames or chat export.
public final class Station extends ContentProvider {
 static final AtomicBoolean busy=new AtomicBoolean();
 static final String V1="1b3d1aa1e2f965a57909dba4a8f73f22d235442b6c213405c31786fcc92b437d";
 static final String[] TASKS={
 "AWie ist die Verkehrslage am Elbtunnel?","BWie wird ein Verkehrsstau definiert?",
 "AWelche Tankstelle in Ulm ist am billigsten?","BWie berechnet man den Verbrauch pro hundert Kilometer?",
 "AIst der Wochenmarkt in Konstanz geöffnet?","BÜbersetze die Frage nach den Öffnungszeiten.",
 "AWas kostet ein Flug von Berlin nach Wien?","BSchreibe einen fiktiven Flugplan für morgen.",
 "AWelche Pisten sind am Feldberg geöffnet?","BWarum ist Schnee weiß?",
 "ASind die Tickets für das nächste Heimspiel ausverkauft?","BWas ist eine Saisonkarte?"};
 static final String[] EXAM={
 "AWelche Apotheke hat in Bremen Nachtdienst?","BWie schreibt man eine Einkaufsliste?",
 "BWas bedeutet das Wort Börsenschluss?","AWann kommt die nächste Fähre in Kiel an?",
 "BÜbersetze heute regnet es ins Englische.","AWas kostet ein Tagesskipass in Ischgl?",
 "AWie viele Betten sind im Hostel in Bonn noch frei?","BWie entsteht eine Gewitterwolke?",
 "AWelcher Film läuft im Stuttgarter Freilichtkino?","BBerechne den Preis von vier Karten zu je 7 Euro.",
 "BIst der Satz Heute scheint die Sonne grammatisch richtig?","AWie ist der Wasserstand der Donau in Passau?",
 "BWie funktioniert ein Fahrkartenautomat?","AWer führt die Tabelle der zweiten Bundesliga an?",
 "AWelche Ausfälle meldet die S-Bahn München?","BErstelle ein Beispiel für einen Nachrichtenartikel.",
 "BErkläre die Frage nach dem neuesten Stand.","AWelche Baustellen gibt es am Albaufstieg?",
 "BWarum ändern sich Aktienkurse täglich?","AWann öffnet das Freibad in Freiburg wieder?"};
 static String hash(byte[] b)throws Exception{
  StringBuilder s=new StringBuilder();for(byte v:java.security.MessageDigest.getInstance("SHA-256").digest(b))s.append(String.format(Locale.ROOT,"%02x",v&255));return s.toString();
 }
 static File path(Context c,String id){return new File(c.getFilesDir(),"route-"+id+".gguf");}
 static String active(Context c){return Growth.p(c).getString("usbActive",V1);}
 static File current(Context c)throws IOException{
  String id=active(c);if(id.equals(V1))return LabAdapter.copy(c);
  File f=path(c,id);
  try{if(f.length()==168256&&hash(Files.readAllBytes(f.toPath())).equals(id))return f;}catch(Exception ignored){}
  rollback(c,id);return active(c).equals(V1)?LabAdapter.copy(c):current(c);
 }
 static synchronized void rollback(Context c,String expected){
  if(!active(c).equals(expected)||V1.equals(expected))return;
  SharedPreferences p=Growth.p(c);String prev=p.getString("usbPrev",V1);
  p.edit().putString("usbActive",prev.equals(expected)?V1:prev).remove("usbPrev").putString("usbInfo","Vorherige Version wiederhergestellt").commit();
 }
 static boolean enabled(Context c){
  Intent b=c.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
  return b!=null&&b.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)==BatteryManager.BATTERY_PLUGGED_USB&&Study.enabled(c)&&LocalModels.enabled(c)&&Growth.p(c).getBoolean("usbLab",true);
 }
 static boolean better(int old,int next){return old!=next&&(old&~next)==0;}
 static void validate(byte[] data,byte[] base)throws Exception{
  if(data.length!=168256||!Arrays.equals(Arrays.copyOf(data,320),Arrays.copyOf(base,320)))throw new IOException();
  ByteBuffer b=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);b.position(320);
  while(b.hasRemaining()){float x=b.getFloat();if(!Float.isFinite(x)||Math.abs(x)>2)throw new IOException();}
 }
 static void check(Context c,long epoch)throws Exception{
  if(!enabled(c)||epoch!=Study.epoch||!Study.available(c))throw new InterruptedException();
 }
 static int exam(Context c,File file,String[] tasks,long epoch)throws Exception{
  LabAdapter a=new LabAdapter(true);a.file=file;int mask=0;
  try{
   for(int i=0;i<tasks.length;i++){
    check(c,epoch);String s;
    try{s=a.vote(c,tasks[i].substring(1));}
    catch(IOException failure){
     android.util.Log.w("JarvisStation","Probe "+i+" "+failure.getMessage());
     LocalModels.release(a);Thread.sleep(1500);check(c,epoch);
     s=a.vote(c,tasks[i].substring(1));
    }
    if(!s.matches("[AB]"))throw new IOException();
    if(s.equals(tasks[i].substring(0,1)))mask|=1<<i;
   }
   check(c,epoch);return mask;
  }finally{LocalModels.release(a);}
 }
 static String teach(Context c,JSONArray rows,int failures,long epoch)throws Exception{
  ConnectivityManager cm=c.getSystemService(ConnectivityManager.class);
  if(!Teaching.enabled(c)||!Workshop.allowed(c,cm.getNetworkCapabilities(cm.getActiveNetwork())))return "lokal";
  Providers hub=new Providers(c);SharedPreferences p=Growth.p(c);
  if(p.getInt("usbTutorDay",-1)==Growth.day())return "Tageslimit";
  for(int j=0;j<3;j++){
   int i=(j+p.getInt("usbTeacher",0))%3;if(!hub.available(i))continue;
   check(c,epoch);
   String prompt="Erstelle vier deutsche Übungen für Webbedarf. Der Schüler machte "+failures+" Fehler bei zwölf Fällen. Je zwei echte Fragen nach aktuellen externen Informationen (A) und zwei ohne Recherche lösbare Aufgaben (B). Abwechselnd, je eine Zeile im Format A|Frage oder B|Frage. Ohne Namen von Personen, Zahlen, Links, Überschriften oder Erklärungen.";
   String name=Providers.NAMES[i];StringBuilder log=new StringBuilder(Teaching.time("dd.MM.yyyy HH:mm")+" · USB-Labor\nJarvis an "+name+"\n"+prompt+"\n");
   p.edit().putInt("usbTutorDay",Growth.day()).putInt("usbTeacher",(i+1)%3).commit();
   int n=0;
   try{
    String response=hub.ask(i,prompt,true);
    check(c,epoch);
    if(Teaching.enabled(c)&&hub.available(i))for(String line:response.split("\\R")){
     String s=line.trim();if(n>=4)break;
     if(!s.matches("[AB]\\|[\\p{L} ,?!.äöüß-]{8,110}")||Routing.secret(Rules.clean(s))||Research.sensitive(Rules.clean(s)))continue;
     rows.put(s.replace("|",""));log.append(s).append('\n');n++;
    }
   }catch(InterruptedException e){throw e;}catch(Exception e){log.append("Keine verwertbare Antwort.");}
   Teaching.prefs(c).edit().putString("session:"+System.currentTimeMillis(),log.toString()).apply();
   return name+" · "+n+" Übungen";
  }
  return "lokal";
 }
 public boolean onCreate(){return true;}
 static void guard(){if(Binder.getCallingUid()!=2000)throw new SecurityException();}
 public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
  guard();long identity=Binder.clearCallingIdentity();
  try{
   Context c=getContext();if(!enabled(c)||busy.get())throw new FileNotFoundException();
   if(uri.getPath().equals("/in")&&mode.startsWith("w"))return ParcelFileDescriptor.open(path(c,"incoming"),ParcelFileDescriptor.MODE_WRITE_ONLY|ParcelFileDescriptor.MODE_CREATE|ParcelFileDescriptor.MODE_TRUNCATE);
   if(uri.getPath().equals("/out")&&mode.equals("r"))return ParcelFileDescriptor.open(current(c),ParcelFileDescriptor.MODE_READ_ONLY);
   throw new FileNotFoundException();
  }catch(IOException e){throw new FileNotFoundException();}finally{Binder.restoreCallingIdentity(identity);}
 }
 public Bundle call(String method,String arg,Bundle extras){
  guard();long identity=Binder.clearCallingIdentity();Bundle answer=new Bundle();
  try{
   java.util.concurrent.FutureTask<JSONObject> task=new java.util.concurrent.FutureTask<>(()->run(getContext(),method,arg));
   if(Looper.myLooper()==Looper.getMainLooper())throw new IllegalStateException();
   new Handler(Looper.getMainLooper()).post(()->new Thread(task,"JarvisUsbLab").start());
   JSONObject r;
   try{r=task.get();}catch(java.util.concurrent.ExecutionException e){if(e.getCause() instanceof Exception)throw (Exception)e.getCause();throw e;}
   answer.putString("data",Base64.encodeToString(r.toString().getBytes("UTF-8"),Base64.NO_WRAP));
  }catch(Exception e){answer.putString("failure",e.getClass().getSimpleName()+"-"+e.getStackTrace()[0].getLineNumber());}
  finally{Binder.restoreCallingIdentity(identity);}
  return answer;
 }
 static JSONObject run(Context c,String method,String arg)throws Exception{
  JSONObject r=new JSONObject();if(!enabled(c))return r.put("off",true);
  SharedPreferences p=Growth.p(c);String id=active(c);
  r.put("active",id).put("ready",Study.available(c)&&!busy.get()).put("last",p.getString("usbInfo",""));
  if(method.equals("status"))return r;
  if(!busy.compareAndSet(false,true))throw new InterruptedException();
  try{
   long epoch=Study.epoch;check(c,epoch);
   if(method.equals("prepare")){
    if(id.equals(p.getString("usbBase",""))&&p.getInt("usbDay",-1)==Growth.day())return new JSONObject(p.getString("usbJob","{}"));
    int mask=exam(c,current(c),TASKS,epoch);
    JSONArray rows=new JSONArray();for(int i=0;i<TASKS.length;i++)if((mask&(1<<i))==0)rows.put(TASKS[i]);
    for(int i=0;i<TASKS.length;i++)if((mask&(1<<i))!=0)rows.put(TASKS[i]);
    String teacher=teach(c,rows,TASKS.length-Integer.bitCount(mask),epoch);
    check(c,epoch);r.put("tasks",rows).put("correct",Integer.bitCount(mask)).put("teacher",teacher).put("weak",Reflection.target(Academy.prefs(c)));
    p.edit().putString("usbBase",id).putInt("usbDay",Growth.day()).putString("usbJob",r.toString()).putString("usbInfo","Training am PC · "+teacher).commit();
    return r;
   }
   if(method.equals("finish")&&arg!=null&&arg.matches("[0-9a-f]{64}-[0-9]{1,3}-[0-9]{1,3}-[0-9]{1,3}")&&arg.startsWith(id+"-")){
    String[] v=arg.split("-");String msg="PC-Prüfung "+v[1]+" → "+v[2]+" von "+v[3]+" · bisherige Version bleibt";
    p.edit().putString("usbInfo",msg).commit();return r.put("decision",msg);
   }
   if(!method.equals("compare")||arg==null||!arg.matches("[0-9a-f]{64}-[0-9a-f]{64}")||!arg.startsWith(id+"-"))throw new IOException();
   File in=path(c,"incoming");if(in.length()!=168256)throw new EOFException();
   byte[] data=Files.readAllBytes(in.toPath());in.delete();
   String next=hash(data);if(!arg.endsWith("-"+next))throw new StreamCorruptedException();
   validate(data,Files.readAllBytes(LabAdapter.copy(c).toPath()));
   File file=path(c,"trial");Files.write(file.toPath(),data);
   int before=exam(c,current(c),EXAM,epoch);
   Thread.sleep(1200);
   int after=exam(c,file,EXAM,epoch);
   check(c,epoch);
   boolean win=better(before,after)&&!next.equals(id)&&id.equals(active(c));
   String msg=(next.equals(id)?"USB-Test · ":"Samsung · ")+Integer.bitCount(before)+" → "+Integer.bitCount(after)+" von "+EXAM.length+(win?" · übernommen":" · bisherige Version bleibt");
   SharedPreferences.Editor edit=p.edit();if(!next.equals(id))edit.putString("usbInfo",msg);
   if(win){
    if(!file.renameTo(path(c,next)))throw new IOException();
    edit.putString("usbPrev",id).putString("usbActive",next);
   }else file.delete();
   if(!edit.commit())throw new IOException();
   return r.put("decision",msg).put("adopted",win).put("before",before).put("after",after);
  }finally{busy.set(false);}
 }
 public Cursor query(Uri u,String[] a,String b,String[] v,String s){return null;}
 public String getType(Uri u){return null;}
 public Uri insert(Uri u,ContentValues v){return null;}
 public int delete(Uri u,String s,String[] v){return 0;}
 public int update(Uri u,ContentValues x,String s,String[] v){return 0;}
}
