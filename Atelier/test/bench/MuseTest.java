package de.jarvis.lernmodus;
import android.app.Instrumentation;
import android.content.Context;
import android.os.*;
import android.graphics.Bitmap;
import java.io.*;
public final class MuseTest extends Instrumentation{
 Bundle opts;
 public void onCreate(Bundle b){opts=b;start();}
 void log(String s){Bundle b=new Bundle();b.putString("result",s);sendStatus(1,b);}
 public void onStart(){
  Context c=getTargetContext();int rc=0;PowerManager.WakeLock lock=c.getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"jarvis:atelier");
  try{
   lock.acquire(1250000);
   int i=Integer.parseInt(opts.getString("id"));
   int w=Integer.parseInt(opts.getString("size",""+new int[]{512,384,512,1024}[i]));
   int steps=Integer.parseInt(opts.getString("steps",""+new int[]{1,6,2,1}[i]));
   String prompt=opts.getString("scene","0").equals("1")?"a red fox sitting in the snow under pine trees":"a red ceramic teapot on a wooden table near a window";
   if(opts.getString("scene","0").equals("2"))prompt="Wide photograph of one man in a red jacket standing in front of a white house, a large green tree on the right side of the picture, full body, sunny day";
   if(opts.getString("scene","0").equals("3"))prompt="Wide shot, man in red jacket standing facing a white house, green tree on the right";
   if(opts.getString("scene","0").equals("4"))prompt="A distant person standing outside a cottage with a tall tree on the right, landscape photography";
   if(opts.getString("scene","0").equals("5"))prompt="Front view photograph, a handsome man looking directly at the camera, visible smiling face, wearing a red jacket, standing in front of a white mansion, a large green tree on the right side of the picture, daylight, sharp focus";
   String name=opts.getString("name","sample"+i);
   if(!name.matches("[a-zA-Z0-9_-]+"))throw new IllegalArgumentException();
   log("start "+i+" "+w+" "+steps+" mem="+Faculty.free(c)+" heat="+Faculty.heat(c));
   long now=SystemClock.elapsedRealtime();
   Bitmap b=Atelier.draw(c,i,prompt,Integer.parseInt(opts.getString("seed","42")),w,steps);
   long ms=SystemClock.elapsedRealtime()-now;
   File pic=new File(Atelier.root(c),name+".png");
   try(FileOutputStream s=new FileOutputStream(pic)){if(!b.compress(Bitmap.CompressFormat.PNG,100,s))throw new IOException();}
   log("done "+i+" "+name+" "+ms+" ms size="+pic.length()+" mem="+Faculty.free(c));rc=-1;
  }catch(Throwable e){log("failed "+e+" "+e.getStackTrace()[0]);}
  finally{if(lock.isHeld())lock.release();finish(rc,new Bundle());}
 }
}




