package de.jarvis.lernmodus;
import android.content.*;
import java.util.*;
import java.io.*;
import java.util.function.BooleanSupplier;

// Train a small residual head on the phone. The encoder and original prototypes stay frozen.
final class Practice {
 static final String[] TOPICS={"Logik","Planung","Programmierung","Quellenkritik"};
 static final String[][] DATA={
  {"Prüfe eine logische Folgerung","Welche Aussage ist zwingend wahr","Untersuche den Schluss auf Widersprüche","Finde ein Gegenbeispiel zur Behauptung","Ist der Umkehrschluss zulässig","Alle Hunde sind Tiere aber sind alle Tiere Hunde","Welche Folgerung ergibt sich aus den Prämissen","Kann beides gleichzeitig wahr sein"},
  {"Aufgaben und Termine planen","Entwirf einen Zeitplan","Wie verteile ich die Arbeit bis Freitag","Ordne die Schritte eines Projekts","Berücksichtige Budget und Dauer","Wann muss ich mit den Vorbereitungen beginnen","Drei Termine überschneiden sich was hat Vorrang","Erstelle einen Ablauf für den Umzug"},
  {"Programm schreiben oder testen","Suche einen Fehler im Python Code","Wie sortiere ich eine Liste in Java","Prüfe diese Funktion auf Randfälle","Schreibe einen Algorithmus","Erkläre die Endlosschleife","Wieso meldet der Compiler einen Syntaxfehler","Was gibt dieses Skript aus"},
  {"Verlässlichkeit einer Quelle","Überprüfe den Wahrheitsgehalt der Meldung","Sind die Artikel voneinander unabhängig","Wo finde ich die Originalstudie","Welche Belege stützen den Bericht","Wer hat die Nachricht zuerst veröffentlicht","Ist diese Webseite glaubwürdig","Wie seriös ist das Zitat"}};
 static final String[][] TRANSFER={
 {"Schließt die Behauptung die andere aus","Darf ich Ursache und Wirkung einfach vertauschen"},
 {"Lege die Reihenfolge der Meilensteine fest","Verteile meine freien Stunden auf zwei Projekte"},
 {"Was bedeutet IndexError in einer Schleife","Schreibe mir einen Parser in Kotlin"},
 {"Hat die Zeitung nur abgeschrieben","Woher stammt die ursprüngliche Behauptung"}};
 static final int K=4,R=3;
 final int d;
 float[][] base,a,b;
 Practice(int dim){d=dim;base=new float[K][d];a=new float[R][d];b=new float[K][R];Random r=new Random(157);for(float[] row:a)for(int j=0;j<d;j++)row[j]=(r.nextFloat()-.5f)*.1f;}
 float[] hidden(float[] x){float[] h=new float[R];for(int i=0;i<R;i++)h[i]=(float)Recall.dot(x,a[i]);return h;}
 double[] logits(float[] x){
  float[] h=hidden(x);double[] l=new double[K];
  for(int i=0;i<K;i++)l[i]=8*Recall.dot(x,base[i])+Recall.dot(h,b[i]);
  return l;
 }
 int predict(float[] x){double[] v=logits(x);int best=0;for(int i=1;i<K;i++)if(v[i]>v[best])best=i;return best;}
 void step(float[] x,int y,float rate){
  double[] l=logits(x);double sum=0;for(int k=0;k<K;k++)sum+=l[k]=Math.exp(l[k]);
  float[] h=hidden(x),grad=new float[R];
  for(int k=0;k<K;k++){
   float e=(float)((y==k?1:0)-l[k]/sum);
   for(int j=0;j<R;j++){grad[j]+=e*b[k][j];b[k][j]+=rate*e*h[j];}
  }
  for(int j=0;j<R;j++)for(int i=0;i<d;i++)a[j][i]+=rate*grad[j]*x[i];
 }
 int score(float[][][] rows){
  int result=0;
  for(int i=0;i<K;i++)for(int j=5;j<8;j++)if(predict(rows[i][j])==i)result|=1<<(i*3+j-5);
  return result;
 }
 byte[] save()throws IOException{
  ByteArrayOutputStream buf=new ByteArrayOutputStream();
  try(DataOutputStream out=new DataOutputStream(buf)){
   out.writeInt(d);for(float[][] m:new float[][][]{base,a,b})for(float[] v:m)for(float w:v)out.writeFloat(w);
  }
  return buf.toByteArray();
 }
 static Practice load(byte[] bytes)throws IOException{
  DataInputStream in=new DataInputStream(new ByteArrayInputStream(bytes));
  int d=in.readInt();if(d<1||d>4096)throw new IOException();
  Practice p=new Practice(d);
  for(float[][] m:new float[][][]{p.base,p.a,p.b})for(float[] v:m)for(int i=0;i<v.length;i++){
   float val=in.readFloat();if(!Float.isFinite(val))throw new IOException();v[i]=val;
  }
  if(in.available()!=0)throw new IOException();return p;
 }
 static String train(Context c,int model,BooleanSupplier stop)throws Exception{
  SharedPreferences p=Growth.p(c);Object token=new Object();
  float[][][] rows=new float[K][8][];
  try{
   for(int i=0;i<K;i++)for(int j=0;j<8;j++){
    if(stop.getAsBoolean()||!LocalModels.enabled(c))throw new InterruptedException();
    rows[i][j]=Recall.vector(c,token,model,DATA[i][j],j!=0);
   }
  }finally{LocalModels.release(token);}
  Practice fixed=new Practice(rows[0][0].length);
  for(int i=0;i<K;i++)fixed.base[i]=rows[i][0];
  String key="headV1."+model;
  Practice current=p.contains(key)?load(android.util.Base64.decode(p.getString(key,""),2)):fixed;
  int before=current.score(rows),best=before;
  Practice winner=null;int method=-1;
  for(int m=0;m<3;m++){
   Practice candidate=load(current.save());int[] mistakes=new int[16];
   for(int epoch=0;epoch<30;epoch++){
    if(stop.getAsBoolean())throw new InterruptedException();
    for(int q=0;q<16;q++){
     int i=q%4,j=1+q/4;
     if(m==1&&epoch%3==1&&mistakes[q]==0)continue;
     if(m==2&&epoch<10&&j>2)continue;
     float[] x=rows[i][j];mistakes[q]=candidate.predict(x)==i?0:1;
     candidate.step(x,i,.14f);
    }
   }
   int after=candidate.score(rows);
   if(Station.better(before,after)&&Integer.bitCount(after)>Integer.bitCount(best)){winner=candidate;best=after;method=m;}
  }
  if(stop.getAsBoolean()||!LocalModels.enabled(c))throw new InterruptedException();
  String msg="Fachwahl · "+LocalModels.NAME[model]+" · "+Integer.bitCount(before)+" → "+Integer.bitCount(best)+"/12 · "+(winner==null?"keine Änderung":new String[]{"gemischte Übungen","Fehlerwiederholung","stufenweise Übungen"}[method]);
  if(winner!=null){
   int v=0,w=0;
   try{
    for(int k=0;k<K;k++)for(int j=0;j<2;j++){
     if(stop.getAsBoolean())throw new InterruptedException();
     float[] x=Recall.vector(c,token,model,TRANSFER[k][j],true);
     if(current.predict(x)==k)v|=1<<(k*2+j);
     if(winner.predict(x)==k)w|=1<<(k*2+j);
    }
   }finally{LocalModels.release(token);}
   msg+=" · Transfer "+Integer.bitCount(v)+" → "+Integer.bitCount(w)+"/8";
   if((v&~w)!=0||Integer.bitCount(w)<6){winner=null;msg+=" · verworfen";}else msg+=" · übernommen";
  }
  if(stop.getAsBoolean()||!LocalModels.enabled(c))throw new InterruptedException();
  SharedPreferences.Editor e=p.edit().putString("headReport",msg).putInt("headDay",Growth.day());
  if(winner!=null&&load(winner.save()).score(rows)==best)e.putString(key,android.util.Base64.encodeToString(winner.save(),2));
  if(!e.commit())throw new IOException();
  return msg;
 }
 static int subject(Context c,Object token,String q,int original)throws Exception{
  SharedPreferences p=Growth.p(c);int model=Recall.preferred(c);String key="headV1."+model;
  if(original>=0||model<0||!p.getBoolean("headOn",true)||!Academy.common(c).getBoolean("apply",true))return original;
  Practice cls;
  if(p.contains(key))cls=load(android.util.Base64.decode(p.getString(key,""),2));else return original;
  float[] x=Recall.vector(c,token,model,q.substring(0,Math.min(q.length(),260)),true);
  int k=cls.predict(x);double[] s=cls.logits(x);
  for(int j=0;j<K;j++)if(j!=k&&s[k]-s[j]<.5)return original;
  return new int[]{0,13,15,9}[k];
 }
}
