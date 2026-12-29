package de.jarvis.lernmodus;
import android.app.Instrumentation;
import android.os.*;
import android.content.*;
import java.io.*;
import java.util.*;
import org.vosk.Recognizer;
public class MuseTest extends Instrumentation{
 public void onCreate(Bundle b){start();}
 void log(String s){Bundle b=new Bundle();b.putString("result",s);sendStatus(1,b);}
 public void onStart(){
  Context c=getTargetContext();int rc=0;Speech speech=new Speech(c);
  try{
   for(String filler:new String[]{"und","Jarvis, und","Hey Jarvis!","ähm","Jarvis, äh und"})if(!Wake.phrase(filler).isEmpty())throw new AssertionError(filler);
   for(String question:new String[]{"wie spät ist es","stopp","hallo","wie viel akku"})if(!Wake.phrase("Jarvis, "+question).equals(question))throw new AssertionError(question);
   for(String file:new String[]{"test.wav","wetter.wav"}){
    try(Recognizer rec=new Recognizer(speech.load(),16000);DataInputStream wav=new DataInputStream(c.getAssets().open(file))){
     wav.skipBytes(44);
     int delay=file.equals("test.wav")?0:40000;
     short[] pcm=new short[delay+wav.available()/2+48000];
     for(int i=delay;wav.available()>=2;i++)pcm[i]=Short.reverseBytes(wav.readShort());
     Wake.Turn t=new Wake.Turn();
     for(int i=0;i<pcm.length;i+=800)if(t.accept(rec,Arrays.copyOfRange(pcm,i,i+800),800))break;
     long start=SystemClock.elapsedRealtime();
     String q=t.finish(c,rec);
     log(file+" delay="+delay/16+" input="+t.elapsed/16+" ms decode="+(SystemClock.elapsedRealtime()-start)+" ms "+q);
     if(q.isEmpty()||t.elapsed<=delay)throw new AssertionError(file);
    }
   }
   try(Recognizer rec=new Recognizer(speech.load(),16000);DataInputStream wav=new DataInputStream(c.getAssets().open("test.wav"))){
    wav.skipBytes(44);
    short[] samples=new short[wav.available()/2];
    for(int i=0;i<samples.length;i++)samples[i]=Short.reverseBytes(wav.readShort());
    Wake.Turn t=new Wake.Turn();
    for(int i=0;i<samples.length*6+80000;i+=800){
     short[] block=new short[800];
     for(int j=0;j<800&&i+j<samples.length*6;j++)block[j]=samples[(i+j)%samples.length];
     if(t.accept(rec,block,800)||t.expired())break;
    }
    String q=t.finish(c,rec);
    log("long input="+t.elapsed/16+" ms text="+q);
    if(t.elapsed<300000||q.length()<100)throw new AssertionError("long");
   }
   Main a=(Main)startActivitySync(new Intent(c,Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   Thread.sleep(1600);
   android.graphics.Bitmap sheet=android.graphics.Bitmap.createBitmap(900,600,android.graphics.Bitmap.Config.ARGB_8888);
   int[] modes=new int[6];
   runOnMainSync(()->{
    Orb o=new Orb(a);o.layout(0,0,300,300);
    android.graphics.Canvas canvas=new android.graphics.Canvas(sheet);canvas.drawColor(0xff050d19);
    for(int i=0;i<6;i++){
     Wake.listening=i==1;Wake.processing=i==2;a.tts.playing=i==3;
     if(i==4)Learning.running.set(true);
     if(i==5){Learning.running.set(false);a.tts.dialog=true;Wake.afterReply(a.tts);}
     modes[i]=o.state();
     canvas.save();canvas.translate(i%3*300,i/3*300);o.draw(canvas);canvas.restore();
    }
   });
   log("modes "+Arrays.toString(modes)+" followMs="+(Wake.followUntil-SystemClock.elapsedRealtime()));
   try(FileOutputStream file=new FileOutputStream(new File(c.getExternalFilesDir(null),"orb-test.png"))){sheet.compress(android.graphics.Bitmap.CompressFormat.PNG,100,file);}
   if(!Arrays.equals(modes,new int[]{0,1,2,3,4,5}))throw new AssertionError("colors");
   Thread.sleep(20500);
   log("expired="+!Wake.following(a));
   if(Wake.following(a))throw new AssertionError("expiry");
   rc=-1;
  }catch(Throwable e){log("failed "+e+" "+Arrays.toString(e.getStackTrace()));}
  finally{speech.close();finish(rc,new Bundle());}
 }
}

