package de.jarvis.lernmodus;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import android.content.*;
import android.net.*;
import android.graphics.*;
import android.os.*;
import android.app.AlertDialog;
import android.widget.*;
import android.provider.MediaStore;
import org.json.*;
final class Atelier {
 static final String[] N={"SDXS DreamShaper","DreamShaper 8 LCM","DreamLite Mobile","SANA Sprint"};
 static final String[] mode={"sdxs","lcm","dream","sana"};
 static File root(Context c){return new File(c.getExternalFilesDir(null),"atelier");}
 static File dir(Context c,int i){return new File(root(c),""+i);}
 static File encoder(Context c){return new File(dir(c,2),"text.gguf");}
 static boolean ready(Context c,int i){
  return new File(dir(c,i),new String[]{"sdxs-ds-unet.mnn","unet.mnn","dreamlite_weights.bin","dit.mnn.weight"}[i]).length()>100000000
   &&(i!=2||encoder(c).length()==1834428096L);
 }
 static void guard(Context c)throws Exception{
  if(Thread.currentThread().isInterrupted()||!LocalModels.enabled(c)||Kids.active(c))throw new InterruptedIOException();
  if(!Study.safe(c))throw new IOException("Bitte abkühlen lassen oder aufladen.");
 }
 static void condition(Context c,String prompt,File file)throws Exception{
  Object owner=new Object();
  String text="<|im_start|>system\nDescribe the image by detailing the color, shape, size, texture, quantity, text, spatial relationships of the objects and background:<|im_end|>\n<|im_start|>user\n"+prompt+"<|im_end|>\n<|im_start|>assistant\n";
  try{
   LocalModels.start(c,owner,14,false);
   byte[] data=new JSONObject().put("content",text).put("embd_normalize",-1).toString().getBytes(StandardCharsets.UTF_8);
   for(int attempt=0;attempt<120;attempt++){
    guard(c);
    try(LocalSocket s=LocalModels.connect(owner)){
     OutputStream out=s.getOutputStream();
     out.write(("POST /embedding HTTP/1.1\r\nHost: localhost\r\nAuthorization: Bearer "+LocalModels.key+"\r\nContent-Type: application/json\r\nConnection: close\r\nContent-Length: "+data.length+"\r\n\r\n").getBytes(StandardCharsets.UTF_8));out.write(data);out.flush();
     BufferedReader in=new BufferedReader(new InputStreamReader(s.getInputStream(),StandardCharsets.UTF_8));
     String status=in.readLine();if(status!=null&&status.contains(" 503 ")){Thread.sleep(300);continue;}
     if(status==null||!status.contains(" 200 "))throw new IOException("Textencoder HTTP "+status);
     String line;while((line=in.readLine())!=null&&!line.isEmpty()){}
     StringBuilder body=new StringBuilder();
     while((line=in.readLine())!=null&&body.length()<9000000)body.append(line);
     int a=body.indexOf("["),b=body.lastIndexOf("]");
     if(a<0||b<=a)throw new IOException("Encoder ohne Vektoren");
     JSONArray vec=new JSONArray(body.substring(a,b+1)).getJSONObject(0).getJSONArray("embedding");
     int len=vec.length()-34;
     if(len<1)throw new IOException("Textencoder liefert "+vec.length()+" Positionen");
     if(len>24)throw new IOException("DreamLite braucht eine kürzere Beschreibung.");
     ByteBuffer bytes=ByteBuffer.allocate(24*2049*4).order(ByteOrder.LITTLE_ENDIAN);
     for(int j=0;j<len;j++){
      JSONArray row=vec.getJSONArray(34+j);if(row.length()!=2048)throw new IOException("Vektorgröße");
      for(int k=0;k<2048;k++)bytes.putFloat((float)row.getDouble(k));
     }
     bytes.position(24*2048*4);for(int j=0;j<len;j++)bytes.putFloat(1);
     try(FileOutputStream f=new FileOutputStream(file)){f.write(bytes.array());}
     return;
    }
   }
   throw new IOException("Textencoder nicht bereit");
  }finally{LocalModels.release(owner);}
 }
 static Bitmap draw(Context c,int i,String prompt,int seed,int w,int steps)throws Exception{
  guard(c);
  if(!ready(c,i))throw new IOException("Das Modell ist noch nicht vollständig eingerichtet.");
  if(prompt.trim().isEmpty()||prompt.length()>360||prompt.contains("<|"))throw new IOException("Bitte eine kurze Bildbeschreibung eingeben.");
  File tmp=File.createTempFile("drawing",".rgb",c.getCacheDir()),tokens=File.createTempFile("prompt",".bin",c.getCacheDir());
  try{
   synchronized(LocalModels.LOCK){
    guard(c);LocalModels.release(null);
    if(Faculty.free(c)<(i<2?1150000000L:1850000000L))throw new IOException("Zu wenig freier Arbeitsspeicher.");
    if(i==2)condition(c,prompt,tokens);
    else{
     int[] ids=new ImageTokens(new File(dir(c,i==3?3:0),"tokens.bin")).encode(prompt);
     try(PrintStream stream=new PrintStream(tokens)){for(int id:ids)stream.println(id);}
    }
    guard(c);
    File lib=new File(c.getApplicationInfo().nativeLibraryDir,i==2?"libdream.so":"libpaint.so");
    ProcessBuilder pb=new ProcessBuilder(lib.getAbsolutePath(),mode[i],tokens.getAbsolutePath(),tmp.getAbsolutePath(),""+seed,""+w,""+steps).directory(dir(c,i));
    pb.environment().put("LD_LIBRARY_PATH",lib.getParent());
    pb.redirectErrorStream(true);java.lang.Process proc=pb.start();
    StringBuilder trace=new StringBuilder();
    Thread drain=new Thread(()->{
     try(BufferedReader r=new BufferedReader(new InputStreamReader(proc.getInputStream()))){
      String s;while((s=r.readLine())!=null)if(s.startsWith("stage ")||s.startsWith("error ")||s.startsWith("input ")||s.startsWith("range ")){
       android.util.Log.i("JarvisPaint",s);if(trace.length()<8000)trace.append(s).append('\n');
      }
     }catch(Exception ignored){}
    });
    drain.start();
    long start=SystemClock.elapsedRealtime();
    try{
     while(!proc.waitFor(1,TimeUnit.SECONDS)){
      guard(c);if(SystemClock.elapsedRealtime()-start>900000)throw new IOException("Zeitlimit für Bildgenerierung erreicht.");
     }
     drain.join(1500);
     if(proc.exitValue()!=0||tmp.length()!=w*w*3)throw new IOException("Bildberechnung fehlgeschlagen ("+proc.exitValue()+").");
    }finally{if(proc.isAlive())proc.destroyForcibly();}
   }
   guard(c);
   int[] pix=new int[w*w];byte[] rgb=new byte[w*w*3];
   try(DataInputStream s=new DataInputStream(new FileInputStream(tmp))){s.readFully(rgb);}
   for(int j=0;j<pix.length;j++)pix[j]=Color.rgb(rgb[j*3]&255,rgb[j*3+1]&255,rgb[j*3+2]&255);
   return Bitmap.createBitmap(pix,w,w,Bitmap.Config.ARGB_8888);
  }finally{tmp.delete();tokens.delete();}
 }
 static void menu(Main a,String prefill){
  if(Kids.active(a)||a.thinking||a.busy)return;
  LinearLayout b=new LinearLayout(a);b.setOrientation(1);int pad=a.dp(18);b.setPadding(pad,0,pad,0);
  EditText q=new EditText(a);q.setHint("Bildbeschreibung, möglichst auf Englisch");q.setText(prefill);b.addView(q);
  Spinner pick=new Spinner(a);ArrayList<String> names=new ArrayList<>();
  for(int i=0;i<4;i++)names.add(N[i]+(ready(a,i)?"":" · fehlt"));
  pick.setAdapter(new ArrayAdapter<>(a,android.R.layout.simple_spinner_dropdown_item,names));
  if(ready(a,1))pick.setSelection(1); // DreamShaper 8 LCM
  b.addView(pick);
  TextView info=new TextView(a);info.setText("Offline · experimentell · Vorschau vor dem Speichern\nQ-Dream models by Q-P1NG — https://huggingface.co/Q-P1NG/qdream-models");b.addView(info);
  new AlertDialog.Builder(a).setTitle("Bild erstellen").setView(b).setPositiveButton("Erstellen",(d,n)->start(a,pick.getSelectedItemPosition(),q.getText().toString())).setNegativeButton("Abbrechen",null).show();
 }
 static boolean command(Main a,String s,String raw){
  if(!s.matches("^(bild erstellen|zeichne|erstelle (mir )?ein bild|male (mir )?ein bild)( .*)?$"))return false;
  String prompt=raw.replaceFirst("(?iu)^(bild erstellen|zeichne|erstelle (mir )?ein bild|male (mir )?ein bild)\\s*(von |mit )?","").trim();
  menu(a,prompt);return true;
 }
 static void start(Main a,int i,String prompt){
  if(a.thinking||a.busy||Kids.active(a))return;
  if(!a.localEnabled()){a.show("Lokale Modelle sind ausgeschaltet.");return;}
  int ticket=++a.turn;a.thinking=true;a.show(N[i]+" zeichnet lokal. Zum Stoppen den Kreis antippen.");
  a.activeSearch=a.web.submit(()->{
   try{
    long now=SystemClock.elapsedRealtime();
    Bitmap image=draw(a,i,prompt,new Random().nextInt(),new int[]{384,384,512,1024}[i],new int[]{1,6,4,2}[i]);
    a.runOnUiThread(()->{
     if(ticket!=a.turn||a.isDestroyed()||Kids.active(a)){image.recycle();return;}
     a.thinking=false;a.show(N[i]+" · "+(SystemClock.elapsedRealtime()-now)/1000+" Sekunden");
     ImageView v=new ImageView(a);v.setImageBitmap(image);v.setAdjustViewBounds(true);
     new AlertDialog.Builder(a).setTitle("Vorschau · "+N[i]).setView(v).setPositiveButton("Speichern",(d,n)->save(a,image)).setNegativeButton("Schließen",null).show();
    });
   }catch(Exception e){a.runOnUiThread(()->{if(ticket==a.turn&&!a.isDestroyed()){a.thinking=false;a.show(e instanceof IOException&&e.getMessage()!=null?e.getMessage():"Bild nicht erstellt.");}});}
  });
 }
 static void save(Main a,Bitmap b){
  if(Kids.active(a))return;
  a.web.execute(()->{
   ContentResolver r=a.getContentResolver();Uri uri=null;
   try{
    ContentValues v=new ContentValues();v.put("_display_name","Jarvis-"+System.currentTimeMillis()+".png");v.put("mime_type","image/png");v.put("relative_path","Pictures/Jarvis");v.put("is_pending",1);
    uri=r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,v);if(uri==null)throw new IOException();
    try(OutputStream o=r.openOutputStream(uri)){if(!b.compress(Bitmap.CompressFormat.PNG,100,o))throw new IOException();}
    v.clear();v.put("is_pending",0);r.update(uri,v,null,null);
    a.runOnUiThread(()->{if(!a.isDestroyed())a.show("In Bilder / Jarvis gespeichert.");});
   }catch(Exception e){if(uri!=null)r.delete(uri,null,null);a.runOnUiThread(()->{if(!a.isDestroyed())a.show("Speichern fehlgeschlagen.");});}
  });
 }
}

