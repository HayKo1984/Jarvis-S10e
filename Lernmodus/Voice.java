package de.jarvis.lernmodus;
import com.k2fsa.sherpa.onnx.*;
import java.util.concurrent.*;
import java.io.*;
import java.util.zip.*;
import android.content.Context;
import android.media.*;

final class Voice {
    private final ExecutorService queue=Executors.newSingleThreadExecutor();
    volatile boolean playing,preparing,dialog;
    private OfflineTts engine;
    private volatile int generation;
    private static volatile long retryLiquidAt;
    private final Context app;
    final CloudSpeech remote;
    Voice(Context c){app=c.getApplicationContext();remote=new CloudSpeech(c);}
    void stop(){dialog=false;generation++;if(streaming)LocalModels.release(audioOwner);remote.stop();playing=false;preparing=false;}
    void close(){stop();LocalModels.release(audioOwner);queue.execute(()->{if(engine!=null)engine.release();});queue.shutdown();}
    static final String[] IDS={"miro","dii","thorsten","thorsten-high","karlsson-low","kerstin-low","pavoque-low","ramona-low",
        "thorsten_emotional-medium","thorsten_emotional-medium","thorsten_emotional-medium","thorsten_emotional-medium"};
    static final String[] NAMES={"Miro","Dii","Thorsten","Thorsten HD","Karlsson","Kerstin","Pavoque","Ramona",
        "Thorsten · amüsiert","Thorsten · neutral","Thorsten · überrascht","Thorsten · flüsternd"};
    static final int[] SPEAKERS={0,0,0,0,0,0,0,0,0,4,6,7};
    static final String SAMPLE="Hallo, ich bin Jarvis. Wie kann ich dir heute helfen?";
    String loaded="";
    int selected(){int i=app.getSharedPreferences("audio",0).getInt("speaker",0);return i>=0&&i<IDS.length?i:0;}
    void init(int choice) throws IOException{
        String name=IDS[choice];
        if(engine!=null&&loaded.equals(name))return;
        if(engine!=null){engine.release();engine=null;loaded="";}
        String file=name.equals("thorsten")?"voice.zip":name+".zip";
        File dir=new File(app.getFilesDir(),name+(choice==2?"1":"2"));
        File ready=new File(dir,"complete");
        if(!ready.exists()){
            try(ZipInputStream zip=new ZipInputStream(app.getAssets().open(file))){
                ZipEntry entry;
                while((entry=zip.getNextEntry())!=null){
                    if(entry.isDirectory())continue;
                    File f=new File(dir,entry.getName());
                    if(!f.getCanonicalPath().startsWith(dir.getCanonicalPath()+"/"))throw new IOException();
                    f.getParentFile().mkdirs();
                    try(FileOutputStream out=new FileOutputStream(f)){
                        byte[] buf=new byte[32768]; int n;
                        while((n=zip.read(buf))>0)out.write(buf,0,n);
                    }
                }
            }
            ready.createNewFile();
        }
        OfflineTtsVitsModelConfig v=new OfflineTtsVitsModelConfig();
        v.setModel(dir+"/de_DE-"+name+(choice==2?"-medium.onnx":choice<2?"-high.onnx":".onnx"));v.setTokens(dir+"/tokens.txt");v.setDataDir(dir+"/espeak-ng-data");
        OfflineTtsModelConfig m=new OfflineTtsModelConfig();m.setVits(v);m.setNumThreads(3);
        OfflineTtsConfig c=new OfflineTtsConfig();c.setModel(m);engine=new OfflineTts(null,c);loaded=name;
    }
    private final Object audioOwner=new Object();
    private final android.os.Handler expiry=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable unload=()->LocalModels.release(audioOwner);
    private volatile boolean streaming;
    private static long now(){return android.os.SystemClock.elapsedRealtime();}
    // A block is normally generated more slowly than it plays on the S10e.
    // Buffer most of the expected sentence before starting the speaker.
    final class Output implements LiquidVoice.Sink,AutoCloseable {
        final int id,threshold;
        final java.util.function.Consumer<String> status;
        final ByteArrayOutputStream waiting=new ByteArrayOutputStream();
        final long start=now();
        volatile long progress=start;
        volatile boolean started;
        int bytes;
        AudioTrack track;
        Output(int id,String text,java.util.function.Consumer<String> status){
            this.id=id;this.status=status;
            int units=text.replaceAll("[0-9]+","zehn").length();
            threshold=48*Math.max(900,Math.min(12000,units*70));
        }
        boolean closed;
        public synchronized void write(byte[] data)throws IOException{
            if(closed||id!=generation||Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            progress=now();
            if(!started){
                waiting.write(data);
                if(waiting.size()<threshold)return;
                begin();return;
            }
            send(data);
        }
        void send(byte[] data)throws IOException{
            if(track.write(data,0,data.length,AudioTrack.WRITE_BLOCKING)!=data.length)throw new IOException();
            bytes+=data.length;
        }
        void begin()throws IOException{
            if(waiting.size()<2000||id!=generation)throw new IOException();
            track=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setSampleRate(24000).build())
                .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(Math.max(96000,waiting.size()+24000)).build();
            track.setVolume(app.getSharedPreferences("audio",0).getInt("level",45)/100f);
            if(android.os.Build.VERSION.SDK_INT>=31)track.setStartThresholdInFrames(Math.min(track.getBufferSizeInFrames(),waiting.size()/2));
            send(waiting.toByteArray());
            if(id!=generation)throw new InterruptedIOException();
            track.play();started=true;playing=true;preparing=false;status.accept("Jarvis spricht");
            android.util.Log.i("JarvisStream","startMs="+(now()-start)+" bufferMs="+bytes/48);
        }
        void drain()throws Exception{
            if(!started)begin();
            // Pad the queue beyond the last voiced frame. Stop at the original
            // frame count so normal end-of-stream isn't counted as starvation.
            byte[] tail=new byte[12000];
            if(track.write(tail,0,tail.length,AudioTrack.WRITE_BLOCKING)!=tail.length)throw new IOException();
            long until=now()+bytes/48+2500;
            while(id==generation&&track.getPlaybackHeadPosition()<bytes/2-8&&now()<until)Thread.sleep(25);
            if(id!=generation||track.getPlaybackHeadPosition()<bytes/2-8)throw new InterruptedIOException();
            android.util.Log.i("JarvisStream","doneMs="+(now()-start)+" audioMs="+bytes/48+" gaps="+track.getUnderrunCount());
        }
        public synchronized void close(){closed=true;if(track!=null)track.release();}
    }
    boolean stream(int id,String text,java.util.function.Consumer<String> status)throws Exception{
        expiry.removeCallbacks(unload);
        streaming=true;
        boolean ok=false;
        try(Output out=new Output(id,text,status)){
            FutureTask<CloudSpeech.Clip> task=new FutureTask<>(()->LiquidVoice.say(app,audioOwner,text,out));
            new Thread(task,"JarvisAudioReply").start();
            try{
                while(true){
                    try{task.get(250,TimeUnit.MILLISECONDS);break;}
                    catch(TimeoutException wait){
                        if(id!=generation||now()-out.progress>(out.progress==out.start?15000:6000))throw wait;
                    }
                }
                android.util.Log.i("JarvisStream","generatedMs="+(now()-out.start));
                out.drain();
                ok=true;retryLiquidAt=0;
                if(id==generation){Wake.afterReply(this);status.accept("Bereit");}
                return true;
            }catch(Exception e){
                task.cancel(true);LocalModels.release(audioOwner);
                if(out.started){
                    if(id==generation)status.accept("Sprachausgabe unterbrochen. Zum Wiederholen auf Vorlesen tippen.");
                    return true;
                }
                throw e;
            }
        }finally{
            streaming=false;playing=false;
            if(ok&&Faculty.free(app)>750000000L&&Faculty.heat(app)<2)expiry.postDelayed(unload,30000);
            else LocalModels.release(audioOwner);
        }
    }
    void say(String text,boolean silent,java.util.function.Consumer<String> status){
        output(text,silent,selected(),false,silent?0:remote.selected(),status);
    }
    void render(String text,boolean silent,int choice,boolean preview,java.util.function.Consumer<String> status){
        output(text,silent,choice,preview,0,status);
    }
    void output(String text,boolean silent,int choice,boolean preview,int cloud,java.util.function.Consumer<String> status){
        if(!silent&&!preview&&!app.getSharedPreferences("audio",0).getBoolean("enabled",true)){status.accept("Stumm");return;}
        int id=++generation;
        preparing=!silent;
        String cleaned=text.replaceAll("https?://[^ ]+","").replaceAll("[*#_]"," ").trim();
        final String spoken=cleaned.length()>560?cleaned.substring(0,560):cleaned;
        queue.execute(()->{
            try{
                if(id!=generation)return;
                CloudSpeech.Clip clip=null;
                boolean skipLiquid=cloud==3&&!preview&&(spoken.length()>125||
                    android.os.SystemClock.elapsedRealtime()<retryLiquidAt);
                if(skipLiquid)android.util.Log.i("JarvisCloudVoice","Direct Piper fallback");
                if(!skipLiquid&&cloud!=0&&(cloud==1||!Kids.active(app))){
                    try{
                        if(cloud==3&&!preview&&!silent){
                            if(stream(id,spoken,status))return;
                            throw new IOException("Keine Sprachdaten");
                        }else clip=remote.synth(cloud,spoken);
                        if(cloud==3)retryLiquidAt=0;
                    }catch(Exception e){
                        String problem=e instanceof Nvidia.Problem?e.getMessage():e.getClass().getSimpleName();
                        android.util.Log.i("JarvisCloudVoice","provider="+cloud+" "+problem);
                        if(id!=generation)return;
                        if(preview){status.accept("Stimme nicht verfügbar · "+problem);return;}
                        if(cloud==3&&e instanceof TimeoutException)
                            retryLiquidAt=android.os.SystemClock.elapsedRealtime()+300000L;
                    }
                }
                if(id!=generation)return;
                float[] pcm;int hz;
                if(clip!=null){pcm=clip.samples;hz=clip.rate;}
                else{
                    init(choice);if(id!=generation)return;
                    float speed=app.getSharedPreferences("audio",0).getInt("speed",100)/100f;
                    GeneratedAudio audio=engine.generate(spoken.replace("→",": "),SPEAKERS[choice],speed);
                    pcm=audio.getSamples();hz=audio.getSampleRate();
                }
                double power=0;for(float x:pcm)power+=x*x;
                if(pcm.length<1000||!(power>0.1))throw new IOException();
                if(id!=generation)return;
                if(!silent){

                    short[] sound=new short[pcm.length];
                    // Reduce low-frequency rumble and fade quiet gaps without clipping peaks.
                    float prev=0,y=0,peak=1f,env=0;
                    float pole=(float)Math.exp(-2*Math.PI*55/hz);
                    float decay=(float)Math.exp(-1.0/(hz*.045));
                    for(int i=0;i<pcm.length;i++){
                        float x=pcm[i];y=x-prev+pole*y;prev=x;
                        env=Math.max(Math.abs(y),env*decay);
                        pcm[i]=y*Math.min(1f,env/.009f);
                        peak=Math.max(peak,Math.abs(pcm[i]));
                    }
                    for(int i=0;i<pcm.length;i++)sound[i]=(short)(30000*pcm[i]/peak);
                    AudioTrack player=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                        .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setSampleRate(hz).build())
                        .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(sound.length*2).build();
                    try{
                        int count=player.write(sound,0,sound.length);
                        if(count!=sound.length)throw new IOException();
                        if(id!=generation)return;
                        player.setVolume(app.getSharedPreferences("audio",0).getInt("level",45)/100f);
                        playing=true;preparing=false;player.play();status.accept("Jarvis spricht");
                        long deadline=android.os.SystemClock.elapsedRealtime()+3000L+1000L*count/hz;
                        while(id==generation&&player.getPlaybackHeadPosition()<count-8&&android.os.SystemClock.elapsedRealtime()<deadline)
                            Thread.sleep(35);
                        int frames=player.getPlaybackHeadPosition();
                        AudioDeviceInfo device=player.getRoutedDevice();
                        android.util.Log.i("JarvisAudio","speaker="+(clip==null?loaded:CloudSpeech.NAMES[cloud])+" frames="+frames+"/"+count+" output="+(device==null?-1:device.getType()));
                        if(id==generation&&frames<count-8)throw new IOException();
                        player.stop();
                        if(id==generation&&!preview)Wake.afterReply(this);
                    }finally{playing=false;player.release();}
                }
                if(id==generation)status.accept(silent?"Sprachtest bestanden · "+pcm.length+" Audiowerte erzeugt":"Bereit");
            }catch(Exception|LinkageError e){
                android.util.Log.e("JarvisVoice","Voice failed",e);
                if(id==generation)status.accept("Sprachausgabe fehlgeschlagen. Tippe auf Vorlesen.");
            }finally{if(id==generation)preparing=false;}
        });
    }
}
