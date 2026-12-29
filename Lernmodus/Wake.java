package de.jarvis.lernmodus;
import android.app.*;
import android.content.*;
import android.media.*;
import android.os.*;
import com.k2fsa.sherpa.onnx.*;
import org.vosk.Recognizer;
import org.json.JSONObject;
import java.io.*;
import java.lang.ref.WeakReference;
import java.util.*;

public final class Wake extends Service {
    static WeakReference<Main> screen=new WeakReference<>(null);
    static final Object MIC=new Object();
    static volatile boolean running,listening,processing;
    static volatile long followUntil;
    static volatile int epoch;
    static void cancelTurn(){epoch++;followUntil=0;listening=false;processing=false;}
    static boolean following(Main m){
        return m!=null&&running&&m.foreground&&SystemClock.elapsedRealtime()<followUntil;
    }
    static void afterReply(Voice voice){
        Main a=screen.get();
        if(a==null||a.tts!=voice||!running||!voice.dialog)return;
        voice.dialog=false;
        a.runOnUiThread(()->{
            if(a.foreground&&a.hasWindowFocus()&&a.dashboard.index==0&&!Kids.active(a)&&running&&
                !a.getSystemService(KeyguardManager.class).isDeviceLocked()){
                followUntil=SystemClock.elapsedRealtime()+20000;
            }
        });
    }
    private volatile boolean quit,answering;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock power;
    private Speech speech;
    private Voice speaker;
    private Thread worker;
    private static final String CHANNEL="wake";
    public IBinder onBind(Intent i){return null;}
    static void enable(Main a,boolean on){
        a.getSharedPreferences("audio",0).edit().putBoolean("wakeWord",on).apply();
        Intent service=new Intent(a,Wake.class);
        try{
            if(on)a.startForegroundService(service);
            else a.stopService(service);
        }catch(RuntimeException e){if(on){a.ear.setChecked(false);a.show("Mikrofonstart fehlgeschlagen.");}}
    }
    void disable(String message){
        getSharedPreferences("audio",0).edit().putBoolean("wakeWord",false).apply();
        Main a=screen.get();
        if(a!=null&&!a.isDestroyed()){
            a.ear.setChecked(false);
            if(!message.isEmpty())a.show(message);
        }
        stopSelf();
    }
    public int onStartCommand(Intent intent,int flags,int id){
        if((intent!=null&&"stop".equals(intent.getAction()))||!getSharedPreferences("audio",0).getBoolean("wakeWord",false)){
            disable("");return START_NOT_STICKY;
        }
        if(worker!=null)return START_STICKY;
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Aktivierungswort",NotificationManager.IMPORTANCE_LOW));
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,Wake.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
        PendingIntent open=PendingIntent.getActivity(this,2,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Jarvis · Mikrofon aktiv").setContentText("Hört lokal auf „Jarvis“")
            .setOngoing(true).setContentIntent(open).addAction(0,"Zuhören beenden",stop).build();
        try{
            startForeground(37,n);
            power=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Jarvis:Wake");
            power.acquire();
            speech=new Speech(this);speaker=new Voice(this);
            running=true;
            worker=new Thread(this::runLoop,"JarvisWake");worker.start();
        }catch(RuntimeException e){disable("Mikrofon nicht verfügbar.");return START_NOT_STICKY;}
        return START_STICKY;
    }
    public void onDestroy(){
        quit=true;running=false;cancelTurn();
        if(worker!=null)worker.interrupt();
        if(power!=null&&power.isHeld())power.release();
        if(speaker!=null)speaker.close();
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
    private boolean pause(){
        Main a=screen.get();
        return answering||(a!=null&&(a.busy||a.thinking||a.tts.preparing));
    }
    private KeywordSpotter detector(){
        OnlineTransducerModelConfig t=new OnlineTransducerModelConfig();
        t.setEncoder("kws-encoder.onnx");t.setDecoder("kws-decoder.onnx");t.setJoiner("kws-joiner.onnx");
        OnlineModelConfig m=new OnlineModelConfig();m.setTransducer(t);m.setTokens("kws-tokens.txt");m.setNumThreads(1);
        KeywordSpotterConfig c=new KeywordSpotterConfig();c.setModelConfig(m);c.setKeywordsFile("kws-keywords.txt");
        c.setKeywordsScore(3f);c.setKeywordsThreshold(.08f);c.setNumTrailingBlanks(1);
        return new KeywordSpotter(getAssets(),c);
    }
    private boolean hit(KeywordSpotter k,OnlineStream s,float[] audio){
        s.acceptWaveform(audio,16000);
        while(k.isReady(s)){
            k.decode(s);
            if(!k.getResult(s).getKeyword().isEmpty())return true;
        }
        return false;
    }
    private void check(KeywordSpotter k)throws IOException{
        OnlineStream s=k.createStream("");
        try(InputStream in=getAssets().open("kws-check.wav")){
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            byte[] buf=new byte[4096];int n;
            while((n=in.read(buf))>0)out.write(buf,0,n);
            byte[] b=out.toByteArray();float[] x=new float[b.length/2+16000];
            for(int j=44;j+1<b.length;j+=2)x[j/2]=((b[j+1]<<8)|(b[j]&255))/32768f;
            android.util.Log.i("JarvisWake","synthetic="+hit(k,s,x));
        }finally{s.release();}
    }
    private void runLoop(){
        KeywordSpotter k=null;
        try{
            k=detector();check(k);
            speech.load();
            while(!quit){
                if(pause()){Thread.sleep(150);continue;}
                synchronized(MIC){
                    if(!quit&&!pause())capture(k);
                }
                if(!quit)Thread.sleep(250);
            }
        }catch(Exception|LinkageError e){
            if(!quit){
                android.util.Log.e("JarvisWake","Audio failed",e);
                ui.post(()->{if(!quit)disable("Aktivierungswort gestoppt. Bitte Mikrofon prüfen.");});
            }
        }finally{if(k!=null)k.release();speech.close();}
    }
    private void capture(KeywordSpotter k)throws Exception{
        int ch=AudioFormat.CHANNEL_IN_MONO,fmt=AudioFormat.ENCODING_PCM_16BIT;
        AudioRecord mic=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,ch,fmt,
            Math.max(64000,AudioRecord.getMinBufferSize(16000,ch,fmt)));
        OnlineStream s=k.createStream("");
        try{
            short[] block=new short[800],tail=new short[9600];float[] x=new float[800];
            mic.startRecording();
            if(mic.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IOException();
            android.util.Log.i("JarvisWake","armed");
            Main front=screen.get();
            if(following(front)&&!front.tts.playing&&!Kids.active(this)){
                dispatch(mic,new short[0],block,true);
                return;
            }
            while(!quit&&!pause()){
                if(following(screen.get()))return;
                int n=mic.read(block,0,block.length);
                if(n<=0)throw new IOException();
                System.arraycopy(tail,n,tail,0,tail.length-n);
                System.arraycopy(block,0,tail,tail.length-n,n);
                for(int j=0;j<n;j++)x[j]=block[j]/32768f;
                if(!hit(k,s,n==x.length?x:Arrays.copyOf(x,n)))continue;
                if(quit||pause())return;
                getSystemService(Vibrator.class).vibrate(VibrationEffect.createOneShot(65,VibrationEffect.DEFAULT_AMPLITUDE));
                ui.post(()->{Study.activity(this);status("Ich höre zu …");});
                Main a=screen.get();
                if(a!=null&&a.tts.playing)a.tts.stop();
                dispatch(mic,tail,block,false);
                return;
            }
        }finally{mic.release();s.release();ui.post(()->status("Bereit"));}
    }
    void dispatch(AudioRecord mic,short[] tail,short[] block,boolean follow)throws Exception{
        int ticket=epoch;
        listening=!follow;
        try{
            String cmd=command(mic,tail,block,follow,ticket);
            if(!quit&&!pause()&&ticket==epoch&&(!follow||!cmd.isEmpty())){
                answering=true;
                ui.post(()->{if(ticket==epoch)respond(cmd);else answering=false;});
            }
        }finally{listening=false;processing=false;followUntil=0;}
    }
    void status(String msg){
        Main a=screen.get();
        if(!quit&&a!=null&&a.hasWindowFocus()&&!a.busy&&!a.thinking&&!a.tts.playing){
            if(msg.equals("Bereit")){if(a.voice.getText().toString().matches("Ich höre zu …|Ich verarbeite deine Frage …"))a.dashboard.updateSound();}
            else a.voice.setText(msg);
        }
    }
    static String phrase(String text){
        String s=Rules.clean(text).replaceAll("[,;:!?…]+"," ").trim().replaceAll("\\s+"," ")
            .replaceFirst("^(?:(?:hey|hallo|ok|okay) )?(?:avis|jarvis|javis|jervis|jarwis|dschawis|chavis|dschervis|service)\\b *","")
            .replaceFirst("^(die|du|willst) (?=wie spät|bist du)","");
        return s.matches("(?:(?:und|äh|ähm|hm|also|ist|der|die|das|ich|du|kannst|wie|was|bitte|hey|ähh|ja also) *)+")?"":s;
    }
    static final class Turn {
        final Dictation words=new Dictation();
        int elapsed,quietAt=-1,lastSpeech=0;
        String text="",partial="";
        boolean started;
        static int silence(String text){
            return text.matches(".*\\b(und|oder|aber|weil|wenn|dass|für|mit|von|im|den|eine|ein|kannst du|ich möchte|wie viel|wie ist) *$")?64000:32000;
        }
        boolean accept(Recognizer rec,short[] block,int n)throws Exception{
            words.append(block,n);
            elapsed+=n;
            long power=0;
            for(int i=0;i<n;i++)power+=(long)block[i]*block[i];
            boolean loud=power>n*300L*300;
            if(rec.acceptWaveForm(block,n)){
                String part=phrase(new JSONObject(rec.getResult()).optString("text"));
                partial="";
                if(!part.isEmpty()){
                    started=true;text=(text+" "+part).trim();
                    quietAt=Math.max(lastSpeech,elapsed-9600);
                }else if(text.isEmpty()){
                    words.keepTail(4800);
                }else quietAt=elapsed;
            }else if(elapsed%3200<n){
                String next=new JSONObject(rec.getPartialResult()).optString("partial").trim();
                if(!next.isEmpty()&&!next.equals(partial)){
                    started=true;lastSpeech=elapsed;quietAt=-1;
                }
                partial=next;
            }
            if(loud&&quietAt<0)lastSpeech=elapsed;
            if(quietAt>=0&&loud&&elapsed-quietAt<silence(text))lastSpeech=elapsed;
            return text.length()>4800||quietAt>=0&&partial.isEmpty()&&elapsed-quietAt>=silence(text)
                &&(elapsed-lastSpeech>=16000||elapsed-quietAt>=silence(text)+32000);
        }
        boolean expired(){
            return !started&&elapsed>=160000||started&&quietAt<0&&partial.isEmpty()&&elapsed-lastSpeech>=128000;
        }
        String finish(Context c,Recognizer rec)throws Exception{
            String last=phrase(new JSONObject(rec.getFinalResult()).optString("text"));
            String old=(text+" "+last).trim();
            if(words.full)return old;
            String better=phrase(words.finish(c,old,true));
            return better.isEmpty()?old:better;
        }
    }
    private String command(AudioRecord mic,short[] tail,short[] block,boolean follow,int ticket)throws Exception{
        try(Recognizer rec=new Recognizer(speech.load(),16000)){
            Turn turn=new Turn();
            if(tail.length>0){turn.words.append(tail,tail.length);rec.acceptWaveForm(tail,tail.length);}
            long start=SystemClock.elapsedRealtime();
            while(!quit&&!pause()&&ticket==epoch){
                if(follow){
                    Main m=screen.get();
                    if(m==null||!m.foreground||m.tts.playing||Kids.active(this)||getSystemService(KeyguardManager.class).isDeviceLocked())return "";
                    if(!turn.started&&!following(m))return "";
                }
                int n=mic.read(block,0,block.length);
                if(n<=0)throw new IOException();
                if(follow&&!turn.started&&turn.elapsed>32000)turn.words.keepTail(32000);
                boolean done=turn.accept(rec,block,n);
                if(follow&&turn.started&&!listening){
                    listening=true;followUntil=0;
                    ui.post(()->{Study.activity(this);status("Ich höre zu …");});
                }
                if(done||(!follow||turn.started)&&turn.expired())break;
            }
            if(quit||pause()||ticket!=epoch)return "";
            listening=false;processing=true;
            ui.post(()->status("Ich verarbeite deine Frage …"));
            String result=turn.finish(this,rec);
            android.util.Log.i("JarvisWake","captureMs="+turn.elapsed/16+" totalMs="+(SystemClock.elapsedRealtime()-start)+" accepted="+!result.isEmpty());
            return result;
        }
    }
    private void respond(String cmd){
        answering=false;
        if(quit||pause())return;
        if(cmd.isEmpty()){
            status("Nicht verstanden. Sag noch einmal Jarvis.");
            ui.postDelayed(()->{
                Main m=screen.get();
                if(!quit&&m!=null&&!m.isDestroyed()&&m.voice.getText().toString().startsWith("Nicht verstanden."))m.dashboard.updateSound();
            },3500);
            return;
        }
        if(cmd.matches("(stopp|stop|zuhören beenden)")){disable("");return;}
        Main a=screen.get();
        boolean visible=a!=null&&!a.isDestroyed()&&a.hasWindowFocus()&&!getSystemService(KeyguardManager.class).isDeviceLocked();
        if(Kids.active(this)){
            if(visible)a.textCommand(cmd);
            return;
        }
        if(!visible&&Weather.matches(cmd)&&!Routing.secret(cmd)){
            answering=true;
            new Thread(()->{
                String answer=Weather.get(this,null,cmd,true);
                ui.post(()->{if(!quit&&!Kids.active(this))speakReply(answer);else answering=false;});
            },"JarvisWeather").start();return;
        }
        String reply=Conversation.reply(cmd,true);
        if(cmd.matches(".*(wie spät|wie viel uhr|wieviel uhr|uhrzeit).*"))
            reply=new java.text.SimpleDateFormat("'Es ist' H 'Uhr' mm'.'",Locale.GERMANY).format(new Date());
        if(cmd.matches(".*(akkustand|wie viel akku|wie voll ist der akku).*"))
            reply="Der Akku hat "+getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)+" Prozent.";
        if(visible){
            a.tts.dialog=true;
            a.dashboard.select(0);
            if(reply==null)a.textCommand(cmd);
            else{a.dashboard.question.setText(cmd);a.show(reply);a.readAnswer(false);}
            return;
        }
        speakReply(reply);
    }
    private void speakReply(String reply){
        answering=true;
        speaker.say(reply==null?"Öffne Jarvis für diese Anfrage.":reply,false,msg->{
            if(!speaker.playing)ui.postDelayed(()->answering=false,350);
        });
    }
}

