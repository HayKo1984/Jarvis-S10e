package de.jarvis.lernmodus;
import android.content.*;
import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

final class LocalModels {
    static final int MAIN=0,FAST=1,AUDIO=2,OMNI=3,BACKUP=4;
    static final String[] NAME={"LFM3 1,7B","Qwen3.5 0,8B","LFM3 Audio 2B","LFM3 Omni 2B","Qwen2.5 1,5B","EmbeddingGemma 2","Qwen3 Embedding","Qwen3 Reranker","LFM2.5 Thinking","Qwen3.5 2B","Qwen2.5 Coder","AJ LFM3 Coder","Qwen3 Tools v4","Jackrong 0,8B"};
    static final String[] FILE={"LFM3-1.7B-Q4_K_M.gguf","Qwen3.5-0.8B-Q4_K_M.gguf","LFM3-Audio-2B-Q4_K_M.gguf","LFM3-Omni-2B-Q4_K_M.gguf","qwen.gguf","slot0.gguf","slot1.gguf","slot2.gguf","slot3.gguf","slot4.gguf","slot5.gguf","slot6.gguf","slot7.gguf","slot8.gguf"};
    static final long[] SIZE={1099627808L,532517120L,1099626016L,1099630080L,1117320736L,309855456L,639150592L,639153184L,730899072L,1280835840L,1117320768L,1099627136L,1107409248L,527499200L};
    static final long[] PROJECTOR={0,0,172418048,291586720,0,0,0,0,0,0,0,0,0,0};
    static final Object LOCK=new Object();
    static volatile Process process;
    static volatile Object owner;
    static volatile int loaded=-1;
    static boolean projection;
    static File socket;
    static String key;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("local_models",0);}
    static boolean enabled(Context c){return !Kids.active(c)&&Learning.config(c).getBoolean("qwen",true);}
    static File file(Context c,int i,boolean mm){return new File(c.getExternalFilesDir(null),(mm?"mmproj-":"")+FILE[i]);}
    static boolean present(Context c,int i){return file(c,i,false).length()==SIZE[i]&&(PROJECTOR[i]==0||file(c,i,true).length()==PROJECTOR[i]);}
    static int primary(Context c){Integer id=Faculty.pupil.get();if(id!=null)return id;return prefs(c).getBoolean("backup",false)||!present(c,MAIN)?BACKUP:MAIN;}
    static boolean shortTask(String s){
        return s.length()<=100&&Rules.clean(s).matches("^(sortiere|kategorisiere|klassifiziere|kürze|übersetze|formuliere kurz|ordne|korrigiere|wiederhole) .+");
    }
    static int route(Context c,String s,boolean lesson,boolean summary,boolean review){
        if(!lesson&&!summary&&!review&&prefs(c).getBoolean("fast",true)&&shortTask(s)&&present(c,FAST))return FAST;
        return lesson?primary(c):Faculty.route(c,s,summary);
    }
    static int serverPid=-1;
    // Some Android runtimes map destroyForcibly to a signal ignored by the native server.
    // Only the live process on our app-private socket may be stopped here.
    static void stopServer(){
        if(process==null||!process.isAlive())return;
        if(serverPid>1&&serverPid!=android.os.Process.myPid()&&process.isAlive())android.os.Process.killProcess(serverPid);
        else process.destroyForcibly();
    }
    static synchronized void release(Object token){
        if(token!=null&&token!=owner)return;
        stopServer();
        loaded=-1;owner=null;
    }
    static synchronized void start(Context c,Object token,int i)throws Exception{start(c,token,i,PROJECTOR[i]>0);}
    static synchronized void start(Context c,Object token,int i,boolean media)throws Exception{
        if(!enabled(c)||(i==14?!Atelier.ready(c,2):!present(c,i)))throw new IOException("Modell deaktiviert oder Datei fehlt");
        if(process!=null&&process.isAlive()&&loaded==i&&owner==token&&media==projection)return;
        if(process!=null){
            stopServer();
            if(!process.waitFor(2500,TimeUnit.MILLISECONDS))throw new IOException("Modellwechsel läuft noch");
        }
        loaded=-1;
        socket=new File(c.getFilesDir(),"models.sock");socket.delete();
        key=UUID.randomUUID().toString();
        List<String> args=new ArrayList<>(Arrays.asList(c.getApplicationInfo().nativeLibraryDir+"/libllama_server.so",
            "-m",(i==14?Atelier.encoder(c):file(c,i,false)).getPath(),"--host",socket.getPath(),"-c",i==OMNI?"4096":"2048","-t","4","-np","1",
            "--cache-ram","0","--api-key",key,"--no-webui","--no-warmup","--reasoning","off"));
        if(token instanceof LabAdapter&&((LabAdapter)token).tuned&&i==BACKUP)Collections.addAll(args,"--lora",(((LabAdapter)token).file==null?Station.current(c):((LabAdapter)token).file).getPath());
        if(i==5||i==6)Collections.addAll(args,"--embeddings","--pooling",i==5?"mean":"last","-ub","512");
        if(i==14)Collections.addAll(args,"--embeddings","--pooling","none","--embd-normalize","-1","-ub","512");
        if(i==13)Collections.addAll(args,"--chat-template","chatml");
        if(i==7)Collections.addAll(args,"--reranking","-ub","512");
        projection=media;
        if(media&&PROJECTOR[i]>0)Collections.addAll(args,"--mmproj",file(c,i,true).getPath());
        serverPid=-1;
        process=new ProcessBuilder(args).directory(c.getFilesDir()).redirectErrorStream(true).start();
        owner=token;loaded=i;
        Process p=process;
        new Thread(()->{
            try(InputStream in=p.getInputStream()){byte[] b=new byte[4096];while(in.read(b)!=-1){}}
            catch(IOException ignored){}
        },"LocalModelLog").start();
    }
    static LocalSocket connect(Object token)throws Exception{
        for(int n=0;n<200;n++){
            if(owner!=token||process==null||!process.isAlive())throw new IOException("Modell beendet");
            LocalSocket s=new LocalSocket();
            try{
                s.connect(new LocalSocketAddress(socket.getPath(),LocalSocketAddress.Namespace.FILESYSTEM));
                android.net.Credentials peer=s.getPeerCredentials();
                synchronized(LocalModels.class){
                    if(owner!=token||peer==null||peer.getUid()!=android.os.Process.myUid()||peer.getPid()==android.os.Process.myPid())throw new IOException("Modellverbindung ungültig");
                    serverPid=peer.getPid();
                }
                s.setSoTimeout(90000);return s;
            }catch(IOException e){s.close();Thread.sleep(150);}
        }
        throw new IOException("Start dauert zu lange");
    }
    static String examGrammar(String prompt){
        if(prompt.endsWith(Orders.FORM))return "root ::= [A-F]{2,6}";
        if(prompt.endsWith(Outing.FORM))return "root ::= \"Wetter Karte\" | \"Karte Wetter\" | \"Wetter Bad Karte\" | \"Wetter Karte Bad\" | \"Karte Wetter Bad\"";
        if(prompt.endsWith(Reasoning.FORM))return "root ::= step \"\\n\" step \"\\n\" step \"\\n\" step\nstep ::= [A-Za-zÄÖÜäöüß] [A-Za-zÄÖÜäöüß0-9 -]{3,37} \" | \" [1-9] [0-9]?";
        if(prompt.endsWith(OrderMemory.ROUTE))return "root ::= \"Zeitfolge\" | \"Stapel\" | \"Keines\"";
        if(prompt.endsWith("Antworte nur mit einer einzelnen Ziffer zwischen 1 und 6."))return "root ::= [1-6]";
        String[] parts=prompt.split("\n");
        int n=parts.length;
        if(n<4||!parts[n-1].equals("Welche Antwort passt besser? Kopiere nur ihren Wortlaut."))return "";
        StringJoiner options=new StringJoiner(" | ","root ::= ","");
        for(int i=n-3;i<n-1;i++){
            if(!parts[i].startsWith("- ")||parts[i].length()<=2||parts[i].length()>155)return "";
            options.add("\""+parts[i].substring(2).replace("\\","\\\\").replace("\"","\\\"")+"\"");
        }
        return options.toString();
    }
    static String chat(Context c,Object token,int role,JSONArray messages,int max,boolean exact)throws Exception{
        return chat(c,token,role,messages,max,exact,"");
    }
    static String chat(Context c,Object token,int role,JSONArray messages,int max,boolean exact,String grammar)throws Exception{
        synchronized(LOCK){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            boolean media=false;
            if(PROJECTOR[role]>0)for(int j=0;j<messages.length();j++)if(messages.getJSONObject(j).optJSONArray("content")!=null)media=true;
            start(c,token,role,media);
            JSONObject spec=new JSONObject().put("messages",messages).put("temperature",exact?0.0:0.2)
                .put("chat_template_kwargs",new JSONObject().put("enable_thinking",false))
                .put("max_tokens",max).put("stream",true);
            if(!grammar.isEmpty())spec.put("grammar",grammar);
            byte[] body=spec.toString().getBytes(StandardCharsets.UTF_8);
            for(int attempt=0;attempt<180;attempt++){
                if(owner!=token||!enabled(c))throw new InterruptedIOException();
                try(LocalSocket s=connect(token)){
                    String header="POST /v1/chat/completions HTTP/1.1\r\nHost: localhost\r\nAuthorization: Bearer "+key+
                        "\r\nContent-Type: application/json\r\nContent-Length: "+body.length+"\r\nConnection: close\r\n\r\n";
                    OutputStream os=s.getOutputStream();os.write(header.getBytes(StandardCharsets.US_ASCII));os.write(body);os.flush();
                    BufferedReader in=new BufferedReader(new InputStreamReader(s.getInputStream(),StandardCharsets.UTF_8));
                    String line=in.readLine();
                    if(line!=null&&line.contains(" 503 ")){Thread.sleep(240);continue;}
                    if(line==null||!line.contains(" 200 "))throw new IOException("Lokale Anfrage fehlgeschlagen");
                    StringBuilder answer=new StringBuilder();boolean complete=false;
                    while((line=in.readLine())!=null&&owner==token){
                        if(!line.startsWith("data:"))continue;
                        String data=line.substring(5).trim();
                        if(data.equals("[DONE]")){complete=true;break;}
                        JSONArray choices=new JSONObject(data).optJSONArray("choices");
                        if(choices==null||choices.length()==0)continue;
                        JSONObject choice=choices.getJSONObject(0),delta=choice.optJSONObject("delta");
                        if(delta!=null&&!delta.isNull("content"))answer.append(delta.optString("content"));
                        if(!choice.isNull("finish_reason")){complete="stop".equals(choice.optString("finish_reason"));break;}
                    }
                    String text=answer.toString().trim();
                    if(text.contains("</think>"))text=text.substring(text.lastIndexOf("</think>")+8).trim();
                    if(!complete||text.isEmpty()||text.contains("<think")||text.contains("<|")||text.contains("</think>"))throw new IOException("Antwort unvollständig");
                    if(!enabled(c)||owner!=token)throw new InterruptedIOException();
                    return text;
                }
            }
            throw new IOException("Modellstart überschritten");
        }
    }
    static JSONArray user(Object data)throws JSONException{return new JSONArray().put(new JSONObject().put("role","user").put("content",data));}
    static String transcribe(Context c,byte[] wav)throws Exception{
        Object token=new Object();
        JSONArray parts=new JSONArray().put(new JSONObject().put("type","input_audio").put("input_audio",new JSONObject()
            .put("format","wav").put("data",android.util.Base64.encodeToString(wav,2))));
        JSONArray msgs=new JSONArray().put(new JSONObject().put("role","system").put("content","Perform ASR in German."))
            .put(new JSONObject().put("role","user").put("content",parts));
        try{return chat(c,token,AUDIO,msgs,120,true);}finally{release(token);}
    }
}

