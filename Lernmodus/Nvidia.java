package de.jarvis.lernmodus;

import android.content.*;
import android.net.*;
import android.security.keystore.*;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.util.concurrent.TimeUnit;
import okhttp3.*;
import org.json.*;

final class Nvidia {
    static final String DEFAULT="nvidia/nemotron-3.5-super-vl-120b-a12b";
    final String ALIAS;
    private final Context app;
    private final SharedPreferences prefs;
    private volatile Call call;
    Nvidia(Context c){this(c,"cloud");}
    Nvidia(Context c,String name){app=c.getApplicationContext();prefs=app.getSharedPreferences(name,0);
        ALIAS=name.equals("cloud")?"jarvis.nvidia.v1":"jarvis."+name+".v1";}
    boolean ready(){return prefs.contains("cipher");}
    boolean enabled(){return prefs.getBoolean("enabled",true);}
    synchronized void enabled(boolean on){
        prefs.edit().putBoolean("enabled",on).apply();
        if(!on)cancel();
    }
    boolean automatic(){return enabled()&&ready()&&prefs.getBoolean("auto",false);}
    String model(){return prefs.getString("model",DEFAULT);}
    void auto(boolean on){prefs.edit().putBoolean("auto",on).apply();}
    void cancel(){Call pending=call;if(pending!=null)pending.cancel();}
    private KeyStore store()throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);return ks;
    }
    void remove()throws Exception{
        cancel();store().deleteEntry(ALIAS);prefs.edit().clear().putBoolean("enabled",false).commit();
    }
    private SecretKey key(boolean create)throws Exception{
        KeyStore ks=store();
        if(!ks.containsAlias(ALIAS)&&create){
            KeyGenerator gen=KeyGenerator.getInstance("AES","AndroidKeyStore");
            gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
            return gen.generateKey();
        }
        return (SecretKey)ks.getKey(ALIAS,null);
    }
    void save(String token,String model,boolean auto)throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key(true));
        byte[] ciphertext=c.doFinal(token.getBytes("UTF-8"));
        if(!prefs.edit().putString("iv",Base64.encodeToString(c.getIV(),Base64.NO_WRAP))
            .putString("cipher",Base64.encodeToString(ciphertext,Base64.NO_WRAP))
            .putString("model",model).putBoolean("auto",auto).commit())throw new java.io.IOException();
    }
    String unlock()throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Base64.decode(prefs.getString("iv",""),Base64.NO_WRAP)));
        return new String(c.doFinal(Base64.decode(prefs.getString("cipher",""),Base64.NO_WRAP)),"UTF-8");
    }
    static class Problem extends Exception{Problem(String msg){super(msg);}}
    Network network()throws Problem{
        ConnectivityManager cm=app.getSystemService(ConnectivityManager.class);
        Network n=cm.getActiveNetwork();
        NetworkCapabilities cap=cm.getNetworkCapabilities(n);
        if(!Workshop.allowed(app,cap))throw new Problem("Kein WLAN verfügbar.");
        return n;
    }
    interface Stream {void partial(String value);}
    int reportedTokens=-1;
    static String decode(java.io.BufferedReader in,Stream stream)throws Exception{return decode(in,stream,null);}
    static String decode(java.io.BufferedReader in,Stream stream,Nvidia owner)throws Exception{
        StringBuilder content=new StringBuilder();
        boolean complete=false;
        long last=0;
        for(String line;(line=in.readLine())!=null;){
            if(!line.startsWith("data:"))continue;
            String data=line.substring(5).trim();
            if(data.equals("[DONE]")){complete=true;break;}
            if(data.isEmpty())continue;
            JSONObject event=new JSONObject(data);
            if(owner!=null&&event.optJSONObject("usage")!=null)owner.reportedTokens=event.optJSONObject("usage").optInt("total_tokens",-1);
            if(event.has("error"))throw new Problem("NVIDIA meldet einen Fehler im Datenstrom.");
            JSONArray choices=event.optJSONArray("choices");
            if(choices==null||choices.length()==0)continue;
            JSONObject choice=choices.getJSONObject(0),delta=choice.optJSONObject("delta");
            if(delta!=null&&!delta.isNull("content")){
                content.append(delta.getString("content"));
                if(content.indexOf("<think")>=0)throw new Problem("Antwortformat nicht unterstützt.");
                long now=System.nanoTime();
                if(stream!=null&&now-last>180000000L){last=now;stream.partial(content.toString());}
            }
            if(!choice.isNull("finish_reason")){
                complete="stop".equals(choice.optString("finish_reason"));break;
            }
        }
        String answer=content.toString().trim();
        if(!complete||answer.isEmpty())throw new Problem("Keine vollständige NVIDIA-Antwort erhalten.");
        return answer;
    }
    String request(String text,String token,String model,String picture,Stream stream)throws Exception{
        return request(text,token,model,picture,stream,false);
    }
    String request(String text,String token,String model,String picture,Stream stream,boolean lesson)throws Exception{
        reportedTokens=-1;
        if(!enabled()||Thread.currentThread().isInterrupted())throw new Problem("NVIDIA ist ausgeschaltet.");
        Network n=network();
        if(!model.matches("[a-zA-Z0-9._-]+/[a-zA-Z0-9._-]+"))throw new Problem("Modell-ID prüfen.");
        boolean probe=text==null;
        String endpoint="https://integrate.api.nvidia.com/v1/";
        Request.Builder req=new Request.Builder().header("Accept","application/json");
        if(probe)req.url(endpoint+"models");
        else{
            if(token==null||token.length()<16||!token.matches("[!-~]+"))throw new Problem("API-Schlüssel prüfen.");
            Object payload=picture==null?text:new JSONArray().put(new JSONObject().put("type","text").put("text",text))
                .put(new JSONObject().put("type","image_url").put("image_url",new JSONObject().put("url",picture)));
            JSONArray messages=new JSONArray().put(new JSONObject().put("role","system").put("content",
                lesson?"Du unterrichtest auf Deutsch. Halte das verlangte Ausgabeformat genau ein.":Conversation.instructions(Workshop.tone(app))))
                .put(new JSONObject().put("role","user").put("content",payload));
            JSONObject body=new JSONObject().put("model",model).put("messages",messages).put("max_tokens",16384).put("stream",true)
                .put("temperature",1).put("top_p",0.95).put("seed",42).put("parallel_tool_calls",true)
                .put("chat_template_kwargs",new JSONObject().put("enable_thinking",true));
            if(lesson){
                boolean compact=Academy.common(app).getBoolean("compact"+model,false);
                JSONArray exercise=compact?new JSONArray().put(new JSONObject().put("role","user").put("content",text)):messages;
                body=new JSONObject().put("model",model).put("messages",exercise).put("max_tokens",2048).put("stream",true);
                if(compact&&(model.startsWith("nvidia/nemotron-3-ultra")||model.contains("lightning")||model.equals(DEFAULT)))
                    body.put("chat_template_kwargs",new JSONObject().put("enable_thinking",false));
            }
            req.header("Accept","text/event-stream");
            req.url(endpoint+"chat/completions").header("Authorization","Bearer "+token)
                .post(RequestBody.create(MediaType.parse("application/json; charset=utf-8"),body.toString()));
        }
        OkHttpClient client=new OkHttpClient.Builder().socketFactory(n.getSocketFactory())
            .dns(host->java.util.Arrays.asList(n.getAllByName(host))).followRedirects(false).followSslRedirects(false)
            .retryOnConnectionFailure(false).callTimeout(lesson?60:240,TimeUnit.SECONDS).readTimeout(120,TimeUnit.SECONDS).build();
        Call current=client.newCall(req.build());
        synchronized(this){
            if(!enabled()||Thread.currentThread().isInterrupted())throw new Problem("NVIDIA ist ausgeschaltet.");
            call=current;
        }
        try(Response r=current.execute()){
            switch(r.code()){
                case 401:case 403:throw new Problem("Zugang abgelehnt. Schlüssel und Modellzugriff prüfen.");
                case 429:throw new Problem("NVIDIA-Limit erreicht.");
                case 400:case 404:case 422:throw new Problem("HTTP "+r.code()+" · Modell oder Anfrage nicht verfügbar.");
            }
            if(!r.isSuccessful())throw new Problem("NVIDIA meldet HTTP "+r.code()+".");
            if(probe){
                JSONObject json=new JSONObject(r.body().string());
                JSONArray data=json.getJSONArray("data");
                for(int i=0;i<data.length();i++)if(model.equals(data.getJSONObject(i).optString("id")))return "NVIDIA erreichbar. Modell gelistet. Kein Schlüssel getestet.";
                throw new Problem("Modell fehlt im NVIDIA-Katalog.");
            }
            return decode(new java.io.BufferedReader(r.body().charStream()),stream,this);
        }finally{if(call==current)call=null;}
    }
}
