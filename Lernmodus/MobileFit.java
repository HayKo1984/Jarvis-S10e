package de.jarvis.lernmodus;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.nio.*;
import java.nio.file.Files;
import android.content.*;
import java.io.*;

// Four-dimensional derivative-free tuning of Qwen's existing rank-4 webcheck adapter.
// Only change the gains of the verified B columns. Never change base or USB weights.
final class MobileFit {
 static final String[] TRAIN={
  "AWelche Akkuangebote gibt es bei MediaMarkt?","BWie wird ein Akku geladen?",
  "AWer regiert derzeit in Kanada?","BWie funktioniert ein Parlament?",
  "AWie warm ist der Schluchsee?","BWas ist ein Stausee?",
  "AWann fährt der nächste Zug nach Basel?","BDer Zug kommt um 12 Uhr an. Wie spät ist es zehn Minuten später?",
  "AWie ist die Parkplatzlage in Stuttgart?","BFormuliere eine Frage nach der aktuellen Parkplatzlage.",
  "AWelche Version von LibreOffice ist die neueste?","BErstelle eine Beispieltabelle mit dem heutigen Umsatz von zehn Euro."};
 static void guard(Context c,BooleanSupplier stop)throws InterruptedException{
  if(stop.getAsBoolean()||Thread.currentThread().isInterrupted()||!LocalModels.enabled(c)||!Study.safe(c)||!Growth.p(c).getBoolean("mobileFit",true))throw new InterruptedException();
 }
 static byte[] modify(byte[] src,float[] scale)throws Exception{
  if(src.length!=168256||scale.length!=4)throw new IOException();
  byte[] result=src.clone();ByteBuffer buf=ByteBuffer.wrap(result).order(ByteOrder.LITTLE_ENDIAN);
  for(int n=143680;n<src.length;n+=4)buf.putFloat(n,buf.getFloat(n)*scale[(n/4)%4]);
  Station.validate(result,src);return result;
 }
 static int eval(Context c,File f,String[] data,BooleanSupplier stop)throws Exception{
  LabAdapter model=new LabAdapter(true);model.file=f;int mask=0;
  try{
   for(int i=0;i<data.length;i++){
    guard(c,stop);
    String a=model.vote(c,data[i].substring(1));
    if(!a.matches("[AB]"))throw new IOException();
    if(data[i].startsWith(a))mask|=1<<i;
   }
   guard(c,stop);return mask;
  }finally{LocalModels.release(model);}
 }
 static File active(Context c)throws IOException{
  SharedPreferences p=Growth.p(c);String hash=p.getString("phoneHash","");
  if(!hash.isEmpty()&&p.getBoolean("mobileFit",true)&&Station.active(c).equals(p.getString("phoneBase",""))){
   File f=Station.path(c,"local-"+hash);
   try{if(f.length()==168256&&Station.hash(Files.readAllBytes(f.toPath())).equals(hash))return f;}catch(Exception ignored){}
   reset(c);
  }
  return Station.current(c);
 }
 static void reset(Context c){Growth.p(c).edit().remove("phoneHash").remove("phoneBase").putString("phoneReport","Lokale Anpassung zurückgesetzt").apply();}
 static String run(Context c,BooleanSupplier stop)throws Exception{
  guard(c,stop);SharedPreferences p=Growth.p(c);
  String id=Station.active(c);
  File original=active(c),trial=Station.path(c,"mobiletrial");
  byte[] src=Files.readAllBytes(original.toPath());Station.validate(src,Files.readAllBytes(LabAdapter.copy(c).toPath()));
  int base=eval(c,original,TRAIN,stop),best=base;
  byte[] selected=null;Random rng=new Random(Growth.day());
  try{
   for(int attempt=0;attempt<2;attempt++){
    float[] scale=new float[4];for(int i=0;i<4;i++)scale[i]=attempt==0?1.12f:(rng.nextBoolean()?.75f:1.25f);
    byte[] changed=modify(src,scale);
    Files.write(trial.toPath(),changed);
    int score=eval(c,trial,TRAIN,stop);
    if((base&~score)==0&&(selected==null||Integer.bitCount(score)>Integer.bitCount(best))){best=score;selected=changed;}
   }
   String msg="Webcheck · Training "+Integer.bitCount(base)+" → "+Integer.bitCount(best)+"/12";
   SharedPreferences.Editor e=p.edit();boolean adopted=false;
   if(selected!=null){
    Files.write(trial.toPath(),selected);
    int old=eval(c,original,Station.EXAM,stop),now=eval(c,trial,Station.EXAM,stop);
    msg+=" · Prüfung "+Integer.bitCount(old)+" → "+Integer.bitCount(now)+"/20";
    if(Station.better(old,now)&&id.equals(Station.active(c))){
     String hash=Station.hash(selected);
     if(!trial.renameTo(Station.path(c,"local-"+hash)))throw new IOException();
     e.putString("phoneBase",id).putString("phoneHash",hash);adopted=true;
    }
   }
   guard(c,stop);msg+=adopted?" · übernommen":" · bisherige Version bleibt";
   if(!e.putInt("mobileDay",Growth.day()).putString("phoneReport",msg).commit())throw new IOException();
   return msg;
  }finally{trial.delete();}
 }
}
