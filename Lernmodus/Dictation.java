package de.jarvis.lernmodus;
import android.content.Context;
import com.k2fsa.sherpa.onnx.*;
import java.util.*;
import java.io.*;

final class Dictation {
    private static OfflineRecognizer engine;
    private final float[] audio=new float[256000];
    private int size;
    boolean full;
    void keepTail(int n){
        if(size>n){System.arraycopy(audio,size-n,audio,0,n);size=n;}
    }
    void append(short[] block,int n){
        if(size+n>audio.length)full=true;
        for(int i=0;i<n&&size<audio.length;i++)audio[size++]=block[i]/32768f;
    }
    private static synchronized String decode(Context c,float[] x){
        if(engine==null){
            OfflineWhisperModelConfig w=new OfflineWhisperModelConfig();
            w.setEncoder("base-encoder.int8.onnx");w.setDecoder("base-decoder.int8.onnx");
            w.setTask("transcribe");w.setLanguage("de");w.setTailPaddings(500);
            OfflineModelConfig m=new OfflineModelConfig();m.setWhisper(w);m.setTokens("base-tokens.txt");m.setNumThreads(3);
            OfflineRecognizerConfig cfg=new OfflineRecognizerConfig();cfg.setModelConfig(m);
            engine=new OfflineRecognizer(c.getAssets(),cfg);
        }
        OfflineStream stream=engine.createStream();
        try{stream.acceptWaveform(x,16000);engine.decode(stream);return engine.getResult(stream).getText().trim();}
        finally{stream.release();}
    }
    private String accurate(Context c){
        if(LocalModels.enabled(c)&&LocalModels.prefs(c).getBoolean("asr",true)&&LocalModels.present(c,LocalModels.AUDIO)&&!Teaching.active.get()){
            try{
                byte[] pcm=new byte[2*size];
                for(int n=0;n<size;n++){short x=(short)(audio[n]*32768f);pcm[n*2]=(byte)x;pcm[n*2+1]=(byte)(x>>8);}
                String text=LocalModels.transcribe(c,LiquidVoice.wav(pcm,16000));
                if(!text.trim().isEmpty()&&text.length()<=4800&&!text.contains("<")){Growth.count(c,"speechOK",1);return text;}
            }catch(Exception e){android.util.Log.i("JarvisASR","Whisper fallback");}
            Growth.count(c,"speechFail",1);
        }
        return decode(c,Arrays.copyOf(audio,size));
    }
    String finish(Context c,String old){return finish(c,old,false);}
    String finish(Context c,String old,boolean wake){
        if(size<6400||!c.getSharedPreferences("audio",0).getBoolean("precise",true))return old;
        if(old.isEmpty()){
            double power=0;for(int n=0;n<size;n++)power+=audio[n]*audio[n];
            if(size<12000||power/size<0.0001)return old;
        }
        try{
            String better=Rules.clean(wake?decode(c,Arrays.copyOf(audio,size)):accurate(c)).replaceAll("[,;:]+"," ").replaceAll("\\s+"," ").trim()
                .replaceFirst("^(?:(?:hey|hallo) )?(jarvis|javis|jervis|dschawis|avis|jarwis)\\b *","");
            if(better.isEmpty()||better.matches(".*(untertitel|danke fürs zuschauen|vielen dank fürs zuschauen|amara.org|\\[|\\().*"))return old;
            if(Weather.matches(old)&&!Weather.matches(better))return Weather.normalize(old);
            if(Weather.matches(better))return Weather.normalize(better);
            if(Conversation.reply(old,true)!=null&&Conversation.reply(better,true)==null)return old;
            return better;
        }catch(Exception|LinkageError failure){android.util.Log.w("JarvisASR","Whisper unavailable");return old;}
    }
    static String test(Context c)throws Exception{
        try(DataInputStream in=new DataInputStream(c.getAssets().open("wetter.wav"))){
            in.skipBytes(44);short[] audio=new short[in.available()/2];
            for(int i=0;i<audio.length;i++)audio[i]=Short.reverseBytes(in.readShort());
            Dictation d=new Dictation();d.append(audio,audio.length);
            return Weather.normalize(Rules.clean(decode(c,Arrays.copyOf(d.audio,d.size))));
        }
    }
}
