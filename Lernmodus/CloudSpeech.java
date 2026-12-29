package de.jarvis.lernmodus;
import android.content.*;
import android.app.AlertDialog;
import android.widget.*;
import android.speech.tts.*;
import java.util.concurrent.*;
import okhttp3.*;

import java.util.concurrent.TimeUnit;
import java.io.*;
import java.nio.*;

final class CloudSpeech {
    static final String[] NAMES={"Piper · offline","Pocket TTS · offline","NVIDIA · Pascal","LFM3 Audio · Deutsch, männlich"};
    static final String HOST="https://877104f7-e885-42b9-8de8-f6e4c6303969.invocation.api.nvcf.nvidia.com/v1/audio/";
    final Context app;
    final Nvidia nv;
    final SharedPreferences prefs;
    volatile Call current;
    CloudSpeech(Context c){
        app=c.getApplicationContext();nv=new Nvidia(app);
        prefs=app.getSharedPreferences("audio",0);
    }
    int selected(){int i=prefs.getInt("remoteVoice",0);return Kids.active(app)&&i>=2?0:i;}
    volatile TextToSpeech pocket;
    void stop(){LocalModels.release(this);TextToSpeech t=pocket;if(t!=null)t.stop();Call call=current;if(call!=null)call.cancel();}
    static class Clip{
        float[] samples;int rate;
        Clip(byte[] data)throws Exception{
            ByteBuffer b=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
            if(b.remaining()<44||b.getInt()!=0x46464952||b.getInt(8)!=0x45564157)throw new IOException("Kein WAV-Audio");
            b.position(12);int channels=0;
            while(b.remaining()>=8){
                int kind=b.getInt(),n=b.getInt(),pos=b.position();
                if(kind==0x61746164&&rate>0){
                    int len=(n<=0?b.remaining():Math.min(n,b.remaining()))/2;
                    if(len<1000||channels!=1)throw new IOException("Audioformat");
                    samples=new float[len];
                    for(int i=0;i<len;i++)samples[i]=b.getShort()/32768f;
                    return;
                }
                if(n<0||n>b.remaining())break;
                if(kind==0x20746d66&&n>=16){
                    if(b.getShort()!=1)throw new IOException("Kein PCM");
                    channels=b.getShort();rate=b.getInt();
                    if(b.getShort(pos+14)!=16||rate<8000||rate>96000)throw new IOException("Abtastrate");
                }
                b.position(pos+n+(n%2));
            }
            throw new IOException("Keine Sprache");
        }
    }
    Clip local(String text)throws Exception{
        File file=File.createTempFile("utterance-",".wav",app.getCacheDir());
        CompletableFuture<Integer> ready=new CompletableFuture<>(),done=new CompletableFuture<>();
        String pkg="org.pockettts.android.engine";
        TextToSpeech t=new TextToSpeech(app,ready::complete,pkg);pocket=t;
        try{
            if(ready.get(6,TimeUnit.SECONDS)!=0)throw new IOException();
            android.speech.tts.Voice chosen=null;
            for(android.speech.tts.Voice v:t.getVoices()){
                if(!v.isNetworkConnectionRequired()&&v.getName().contains("::")&&v.getLocale().getLanguage().equals("de")){
                    chosen=v;if(v.getName().toLowerCase(java.util.Locale.ROOT).contains("jurgen"))break;
                }
            }
            if(chosen==null||t.setVoice(chosen)!=0)throw new IOException();
            t.setOnUtteranceProgressListener(new UtteranceProgressListener(){
                public void onStart(String id){}
                public void onDone(String id){done.complete(0);}
                public void onStop(String id,boolean interrupted){done.complete(-1);}
                public void onError(String id){done.complete(-1);}
            });
            if(t.synthesizeToFile(text,new android.os.Bundle(),file,"Jarvis")!=0||done.get(70,TimeUnit.SECONDS)!=0)throw new IOException();
            return new Clip(java.nio.file.Files.readAllBytes(file.toPath()));
        }finally{pocket=null;t.stop();t.shutdown();file.delete();}
    }
    byte[] send(Request request)throws Exception{
        android.net.Network net=nv.network();
        OkHttpClient client=new OkHttpClient.Builder().socketFactory(net.getSocketFactory())
          .dns(h->java.util.Arrays.asList(net.getAllByName(h))).followRedirects(false).followSslRedirects(false)
          .retryOnConnectionFailure(false).readTimeout(60,TimeUnit.SECONDS).callTimeout(70,TimeUnit.SECONDS).build();
        Call call=client.newCall(request);current=call;
        try{
            if(Kids.active(app))throw new IOException();
            try(Response r=call.execute()){
                if(!r.isSuccessful())throw new Nvidia.Problem("HTTP "+r.code());
                if(r.body().contentLength()>16000000)throw new IOException();
                return r.body().bytes();
            }
        }finally{current=null;}
    }
    String catalog()throws Exception{
        if(!nv.enabled()||!nv.ready())return "inaktiv";
        String catalog=new String(send(new Request.Builder().url(HOST+"list_voices")
          .header("Authorization","Bearer "+nv.unlock()).build()),"UTF-8");
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("Magpie-Multilingual[.]DE-DE[.][a-zA-Z.]+").matcher(catalog);
        java.util.Set<String> voices=new java.util.LinkedHashSet<>();
        while(m.find())voices.add(m.group());
        if(voices.contains("Magpie-Multilingual.DE-DE.Pascal"))return "Pascal verfügbar";
        return voices.isEmpty()?"Kein DE-Eintrag":voices.iterator().next();
    }
    Clip synth(int index,String text)throws Exception{
        if(index==1)return local(text);
        if(index==3){
            try{return LiquidVoice.say(app,this,text);}
            finally{LocalModels.release(this);}
        }
        if(Kids.active(app)||Routing.secret(Rules.clean(text)))throw new Nvidia.Problem("Nur lokal");
        Request.Builder r=new Request.Builder();
        if(index==2){
            if(!nv.enabled()||!nv.ready())throw new Nvidia.Problem("NVIDIA-Zugang inaktiv");
            RequestBody form=new MultipartBody.Builder().setType(MultipartBody.FORM)
             .addFormDataPart("text",text).addFormDataPart("language","de-DE")
             .addFormDataPart("voice","Magpie-Multilingual.DE-DE.Pascal")
             .addFormDataPart("encoding","LINEAR_PCM").addFormDataPart("sample_rate_hz","44100").build();
            return new Clip(send(r.url(HOST+"synthesize").header("Authorization","Bearer "+nv.unlock()).post(form).build()));
        }
        throw new IOException();
    }
    void dialog(Main a,TextView button){
        int[] ix={selected()};
        AlertDialog dlg=new AlertDialog.Builder(a).setTitle("Sprachausgabe")
         .setSingleChoiceItems(NAMES,ix[0],(d,i)->{a.tts.stop();ix[0]=i;})
         .setNegativeButton("Zurück",null).setNeutralButton("Anhören",null)
         .setPositiveButton("Speichern",(d,i)->{
            if(ix[0]==2&&(!nv.enabled()||!nv.ready())){a.show("NVIDIA-Zugang aktivieren.");return;}
            prefs.edit().putInt("remoteVoice",ix[0]).apply();button.setText("Ausgabe · "+NAMES[ix[0]]);
         }).create();
        dlg.setOnDismissListener(d->a.tts.stop());dlg.show();
        dlg.getButton(-3).setOnClickListener(v->{
            a.tts.stop();
            a.tts.output(Voice.SAMPLE,false,a.tts.selected(),true,ix[0],msg->a.runOnUiThread(()->{
                if(!msg.equals("Bereit")&&!msg.equals("Jarvis spricht"))Toast.makeText(a,msg,Toast.LENGTH_LONG).show();
            }));
        });
    }
}