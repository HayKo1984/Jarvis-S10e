package de.jarvis.lernmodus;

import android.media.*;
import android.content.Context;
import android.os.SystemClock;
import org.vosk.*;
import org.json.JSONObject;
import java.io.*;
import java.util.concurrent.*;
import java.util.zip.*;

final class Speech {
    private final Context app;
    private final ExecutorService queue=Executors.newSingleThreadExecutor();
    private Model model;
    volatile boolean cancelled;
    Speech(Context c){app=c.getApplicationContext();}
    synchronized Model load() throws IOException{
        if(model!=null)return model;
        File root=new File(app.getFilesDir(),"speech");
        File ready=new File(root,"complete");
        if(!ready.exists()){
            try(ZipInputStream zip=new ZipInputStream(app.getAssets().open("de.zip"))){
                ZipEntry entry;
                while((entry=zip.getNextEntry())!=null){
                    if(entry.isDirectory())continue;
                    File f=new File(root,entry.getName());
                    if(!f.getCanonicalPath().startsWith(root.getCanonicalPath()+"/"))throw new IOException();
                    f.getParentFile().mkdirs();
                    try(FileOutputStream out=new FileOutputStream(f)){
                        byte[] buf=new byte[32768]; int n;
                        while((n=zip.read(buf))>0)out.write(buf,0,n);
                    }
                }
            }
            ready.createNewFile();
        }
        model=new Model(new File(root,"vosk-model-small-de-0.15").getPath());
        return model;
    }
    interface Listener {void ready();void done(String text,String error);}
    void start(boolean demo,Listener listener){
        cancelled=false;
        queue.execute(()->{
            try(Recognizer rec=new Recognizer(load(),16000)){
                if(cancelled){listener.done("","Gestoppt.");return;}
                String text="";Wake.Turn turn=new Wake.Turn();
                if(demo){
                    try(InputStream in=app.getAssets().open("test.wav")){
                        byte[] buffer=new byte[4096]; int n;
                        while((n=in.read(buffer))>0)rec.acceptWaveForm(buffer,n);
                    }
                }else{
                    synchronized(Wake.MIC){
                    int format=AudioFormat.ENCODING_PCM_16BIT,channel=AudioFormat.CHANNEL_IN_MONO;
                    int size=Math.max(16000,AudioRecord.getMinBufferSize(16000,channel,format));
                    AudioRecord mic=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,channel,format,size);
                    try{
                        mic.startRecording();listener.ready();
                        
                        short[] samples=new short[1600];
                        while(!cancelled){
                            int n=mic.read(samples,0,samples.length);
                            if(n<=0)throw new IOException();
                            if(turn.accept(rec,samples,n)||turn.expired())break;
                        }
                    }finally{mic.release();}}
                }
                if(demo)text=new JSONObject(rec.getFinalResult()).optString("text");
                if(!cancelled&&!demo)text=turn.finish(app,rec);
                listener.done(cancelled?"":text,cancelled?"Gestoppt.":text.isEmpty()?"Nichts verstanden. Bitte erneut sprechen.":"");
            }catch(Exception|LinkageError e){
                android.util.Log.e("JarvisSpeech","Speech failed",e);
                listener.done("","Sprachmodul nicht verfügbar. "+e.getClass().getSimpleName());
            }
        });
    }
    void close(){cancelled=true;queue.execute(()->{if(model!=null)model.close();});queue.shutdown();}
}
