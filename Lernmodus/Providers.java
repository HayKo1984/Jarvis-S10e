package de.jarvis.lernmodus;
import android.app.*;
import android.content.*;
import android.widget.*;
import android.view.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.*;
import okhttp3.*;
import org.json.*;

final class Providers {
    static final String[] NAMES={"NVIDIA","Gemini","Z.ai"};
    static final String[] MODELS={"","gemini-3.5-flash-lite","glm-4.7-flash"};
    static final String[] IDS={"cloud","gemini","zai"};
    final Nvidia[] stores=new Nvidia[3];
    final Context app;
    final SharedPreferences prefs;
    volatile Call pending;
    int reportedTokens=-1;
    Providers(Context c){
        app=c.getApplicationContext();prefs=app.getSharedPreferences("providers",0);
        for(int i=0;i<3;i++)stores[i]=new Nvidia(app,IDS[i]);
    }
    boolean available(int i){return stores[i].enabled()&&stores[i].ready()&&!Kids.active(app);}
    String model(int i){return i==0?stores[0].model():app.getSharedPreferences(IDS[i],0).getString("model",MODELS[i]);}
    void cancel(){for(Nvidia n:stores)n.cancel();Call call=pending;if(call!=null)call.cancel();}
    int auto(){
        int i=prefs.getInt("auto",0);
        if(i<0||i>2)return -1;
        return (i==0?stores[0].automatic():available(i))?i:-1;
    }
    static int provider(String s){
        if(s.matches("^(gemini|gemini ki|dschämini|jemini) .+"))return 1;
        if(s.matches("^(z[. ]?ai|z[. ]?ki|zett ai|zett a i|glm) .+"))return 2;
        return -1;
    }
    static String strip(String s){return s.replaceFirst("(?iu)^(gemini ki|gemini|dschämini|jemini|z[. ]?ai|z[. ]?ki|zett ai|zett a i|glm) +","");}
    static boolean valid(int i,String s){return i==1?s.matches("(AQ\\.|AIza)[a-zA-Z0-9._-]{24,200}"):s.matches("[a-zA-Z0-9_-]{16,80}\\.[a-zA-Z0-9_-]{12,128}");}
    static String error(Exception e){return e instanceof Nvidia.Problem?e.getMessage():e instanceof java.io.InterruptedIOException?"Zeitlimit erreicht":"Verbindung oder Antwortformat prüfen";}
    static JSONObject part(String text){try{return new JSONObject().put("parts",new JSONArray().put(new JSONObject().put("text",text)));}catch(Exception e){throw new IllegalArgumentException();}}
    String ask(int i,String q,boolean brief)throws Exception{
        return ask(i,q,brief,null);
    }
    String ask(int i,String q,boolean brief,String teacher)throws Exception{
        reportedTokens=-1;
        if(!available(i)||Thread.currentThread().isInterrupted())throw new Nvidia.Problem("Zugang fehlt oder ist ausgeschaltet.");
        if(q.isEmpty()||q.length()>8500||Routing.secret(Rules.clean(q)))throw new Nvidia.Problem("Anfrage prüfen.");
        Nvidia store=stores[i];String key=store.unlock(),id=model(i);
        if(i==0){
            if(teacher!=null&&!java.util.Arrays.asList(Director.ID).contains(teacher))throw new Nvidia.Problem("Lehrkraft unbekannt.");
            try{return store.request(q,key,teacher==null?id:teacher,null,null,teacher!=null);}
            finally{reportedTokens=store.reportedTokens;}
        }
        if(!id.matches("[A-Za-z0-9._-]{3,90}"))throw new Nvidia.Problem("Modell-ID prüfen.");
        android.net.Network net=store.network();
        String system=brief?"Antworte exakt im angeforderten Format, ohne Erläuterung.":Conversation.instructions(Workshop.tone(app));
        JSONObject body=new JSONObject();Request.Builder rb=new Request.Builder();
        if(i==1){
            rb.url("https://generativelanguage.googleapis.com/v1beta/models/"+id+":generateContent").header("x-goog-api-key",key);
            body.put("systemInstruction",part(system)).put("contents",new JSONArray().put(part(q)))
                .put("generationConfig",new JSONObject().put("maxOutputTokens",brief?512:2048));
        }else{
            rb.url("https://api.z.ai/api/paas/v4/chat/completions").header("Authorization","Bearer "+key);
            body.put("model",id).put("stream",false).put("max_tokens",brief?512:1536)
                .put("thinking",new JSONObject().put("type","disabled"))
                .put("messages",new JSONArray().put(new JSONObject().put("role","system").put("content",system))
                    .put(new JSONObject().put("role","user").put("content",q)));
        }
        OkHttpClient client=new OkHttpClient.Builder().socketFactory(net.getSocketFactory())
          .dns(h->Arrays.asList(net.getAllByName(h))).retryOnConnectionFailure(false).followRedirects(false).followSslRedirects(false)
          .readTimeout(50,TimeUnit.SECONDS).callTimeout(65,TimeUnit.SECONDS).build();
        Call call=client.newCall(rb.post(RequestBody.create(MediaType.parse("application/json"),body.toString())).build());
        pending=call;
        try{
            if(!available(i)||Thread.currentThread().isInterrupted())throw new Nvidia.Problem("Gestoppt.");
            try(Response r=call.execute()){
                if(!r.isSuccessful()){
                    String code="";
                    try{
                        JSONObject err=new JSONObject(r.body().string()).getJSONObject("error");
                        String tag=err.optString(i==1?"status":"code","");
                        if(tag.matches("[A-Z_0-9]{2,36}"))code=" · "+tag;
                    }catch(Exception ignored){}
                    throw new Nvidia.Problem("HTTP "+r.code()+code);
                }
                JSONObject j=new JSONObject(r.body().string());String text;
                JSONObject usage=j.optJSONObject(i==1?"usageMetadata":"usage");
                if(usage!=null)reportedTokens=usage.optInt(i==1?"totalTokenCount":"total_tokens",-1);
                if(i==1){
                    JSONObject pick=j.getJSONArray("candidates").getJSONObject(0);
                    if(!"STOP".equals(pick.optString("finishReason")))throw new Nvidia.Problem("Keine vollständige Antwort.");
                    JSONArray parts=pick.getJSONObject("content").getJSONArray("parts");StringBuilder out=new StringBuilder();
                    for(int n=0;n<parts.length();n++){JSONObject item=parts.getJSONObject(n);if(!item.optBoolean("thought"))out.append(item.optString("text",""));}
                    text=out.toString();
                }else{
                    JSONObject pick=j.getJSONArray("choices").getJSONObject(0);
                    if(!"stop".equals(pick.optString("finish_reason")))throw new Nvidia.Problem("Keine vollständige Antwort.");
                    text=pick.getJSONObject("message").getString("content");
                }
                text=text.trim();
                if(text.isEmpty()||text.contains("<think")||text.contains(key))throw new Nvidia.Problem("Antwortformat nicht unterstützt.");
                return text;
            }
        }finally{if(pending==call)pending=null;}
    }
    void chat(Main a,int i,String q,boolean speak,boolean automatic){
        if(i==0){a.cloudTask(q,speak,null,a.cloud.model(),automatic);return;}
        if(!available(i)){a.show(NAMES[i]+" ist aus oder nicht eingerichtet.");return;}
        int t=++a.turn;a.thinking=true;a.usingCloud=true;a.show(NAMES[i]+" wird gefragt …");
        boolean review=a.getPreferences(0).getBoolean("review",false)&&Routing.complex(Rules.clean(q));
        a.activeSearch=a.web.submit(()->{
            String result;boolean ok=false;
            try{
                result=ask(i,q,false);
                if(review&&result.length()<6000){
                    try{result=ask(i,Conversation.review(q,result),false);}
                    catch(Exception ignored){result="Zweitprüfung fehlgeschlagen. Erste Antwort:\n"+result;}
                }
                ok=true;
            }catch(Exception e){result=error(e);}
            String value=result;boolean pass=ok;
            a.runOnUiThread(()->{
                if(t!=a.turn||a.isDestroyed()||Kids.active(a))return;
                a.thinking=false;a.usingCloud=false;
                Growth.count(a,pass?"cloud":"fail",1);
                if(!pass&&automatic&&a.localEnabled()){a.local(q,speak,NAMES[i]+" nicht verfügbar · lokale Antwort\n");return;}
                a.show(NAMES[i]+" · "+model(i)+"\n"+value);
                if(speak)a.readAnswer(false);
            });
        });
    }
    void test(Main a){
        if(a.thinking||a.busy||Kids.active(a))return;
        a.dashboard.select(0);int t=++a.turn;a.usingCloud=true;a.thinking=true;a.show("Prüfe KI-Zugänge …");
        a.activeSearch=a.web.submit(()->{
            StringBuilder report=new StringBuilder();
            for(int i:new int[]{1,2,0}){
                if(Thread.currentThread().isInterrupted()||Kids.active(a))return;
                String status;
                if(!available(i))status=stores[i].ready()?"ausgeschaltet":"kein Zugang";
                else try{String res=ask(i,"Antworte nur mit dem Ergebnis von 13 plus 16 als Ziffern.",true);
                    status=res.replaceAll("[* .]","").equals("29")?"Antwort korrekt":"Unerwartete Antwort";
                }catch(Exception e){status=error(e);}
                report.append(NAMES[i]).append(" · ").append(model(i)).append("\n").append(status).append("\n");
                String msg=report.toString();
                a.runOnUiThread(()->{if(t==a.turn&&!a.isDestroyed())a.show(msg);});
            }
            a.runOnUiThread(()->{if(t==a.turn&&!a.isDestroyed()){a.usingCloud=false;a.thinking=false;a.show(report.toString().trim());}});
        });
    }
    void manage(Main a,int i){
        Nvidia store=stores[i];LinearLayout form=new LinearLayout(a);form.setOrientation(1);form.setPadding(35,12,35,0);
        Switch on=new Switch(a);on.setText(NAMES[i]+" erlauben");on.setChecked(store.enabled());form.addView(on);
        EditText token=new EditText(a);token.setInputType(129);token.setSingleLine(true);token.setSaveEnabled(false);
        token.setImportantForAutofill(2);token.setHint(store.ready()?"Schlüssel gespeichert":"API-Schlüssel");form.addView(token);
        EditText id=new EditText(a);id.setSingleLine(true);id.setText(model(i));form.addView(id);
        AlertDialog dlg=new AlertDialog.Builder(a).setTitle(NAMES[i]).setView(form).setPositiveButton("Speichern",null)
           .setNegativeButton("Zurück",null).setNeutralButton(store.ready()?"Entfernen":null,null).create();
        dlg.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);dlg.show();
        dlg.setOnDismissListener(d->token.setText(""));
        dlg.getButton(-1).setOnClickListener(v->{
            String newKey=token.getText().toString().trim(),name=id.getText().toString().trim();
            if((!newKey.isEmpty()&&!valid(i,newKey))||name.isEmpty()||(!store.ready()&&newKey.isEmpty()&&on.isChecked())){token.setError("Zugang prüfen");return;}
            try{
                if(!newKey.isEmpty()||store.ready()&&!name.equals(model(i)))store.save(newKey.isEmpty()?store.unlock():newKey,name,false);
                store.enabled(on.isChecked());if(!on.isChecked())a.cancel();dlg.dismiss();a.recreate();
            }catch(Exception e){token.setError("Speichern fehlgeschlagen");}
        });
        if(store.ready())dlg.getButton(-3).setOnClickListener(v->new AlertDialog.Builder(a).setMessage("Zugang löschen?")
            .setNegativeButton("Zurück",null).setPositiveButton("Entfernen",(d,b)->{
                try{a.cancel();store.remove();dlg.dismiss();a.recreate();}catch(Exception e){token.setError("Löschen fehlgeschlagen");}
            }).show());
    }
    static void tutor(Context c,Knowledge db,List<String> lines,Consumer<String> progress,BooleanSupplier stop){
        Providers hub=new Providers(c);
        if(!hub.prefs.getBoolean("tutor",false)||Kids.active(c)||stop.getAsBoolean())return;
        android.content.SharedPreferences p=Learning.state(c);
        int start=p.getInt("rotation",0);
        for(int k=0;k<3;k++){
            int i=(start+k)%3;
            if(!hub.available(i))continue;
            int pos=p.getInt("seed",0)%Learning.START.length;
            String seed=Learning.START[pos];
            p.edit().putInt("rotation",(i+1)%3).putInt("seed",pos+1).apply();
            progress.accept(NAMES[i]+" sucht ein Folgethema …");
            try{
                String request="Zu "+seed+": Wähle fünf verwandte, unterschiedliche und allgemein bekannte Begriffe mit eindeutigem eigenem Artikel in der deutschen Wikipedia. Zwei Oberbegriffe aus Wissenschaft und Technik, drei speziellere Begriffe. Nur deutsche Substantive mit je einem Wort, getrennt durch Kommas. Keine Abkürzungen oder Erklärungen.";
                String result=Rules.clean(hub.ask(i,request,true));
                if(Kids.active(c)||stop.getAsBoolean()||!hub.available(i)||!hub.prefs.getBoolean("tutor",false))return;
                int tried=0;
                for(String part:result.split("[,;\\n]")){
                    String term=part.trim();
                    if(!term.matches("[a-zäöüß]{5,42}")||!Learning.safe(term)||term.equals(seed)||p.getBoolean("skip:"+term,false)||Learning.lookup(db,term)!=null)continue;
                    if(stop.getAsBoolean()||!hub.available(i)||!hub.prefs.getBoolean("tutor",false)||tried>=5)return;
                    tried++;
                    progress.accept("Prüfe Vorschlag "+tried+" · "+term);
                    if(Learning.exact(c,term)==null)continue;
                    if(stop.getAsBoolean()||!hub.available(i)||!hub.prefs.getBoolean("tutor",false))return;
                    p.edit().putString("suggestion",term).putString("mentor",NAMES[i]).apply();
                    lines.add(NAMES[i]+" · zu "+seed+" passt „"+term+"“.");return;
                }
                lines.add(NAMES[i]+" · kein neues passendes Stichwort.");
            }catch(Exception e){lines.add(NAMES[i]+" · "+error(e));}
            return;
        }
    }
    void ui(Dashboard d){
        Main a=d.a;
        for(int j=1;j<=2;j++){
            int i=j;d.item(NAMES[i]+" · "+(!stores[i].ready()?"Einrichten":stores[i].enabled()?"erlaubt":"aus"),()->manage(a,i));
        }
        int which=auto();
        d.item("Cloud-Automatik · "+(which<0?"aus":NAMES[which]),()->{
            String[] options={"NVIDIA","Gemini","Z.ai","Nur auf Zuruf"};
            new AlertDialog.Builder(a).setTitle("Komplexe Anfragen automatisch an").setSingleChoiceItems(options,which<0?3:which,(dlg,n)->{
                if(n<3&&!available(n)){Toast.makeText(a,"Anbieter ist aus oder nicht eingerichtet.",Toast.LENGTH_SHORT).show();return;}
                prefs.edit().putInt("auto",n==3?-1:n).apply();a.cloud.auto(n==0);dlg.dismiss();a.recreate();
            }).show();
        });
        Switch tutor=new Switch(a);tutor.setText("KI als Lernhilfe");tutor.setTextColor(d.ink);tutor.setChecked(prefs.getBoolean("tutor",false));
        tutor.setOnCheckedChangeListener((v,on)->{
            prefs.edit().putBoolean("tutor",on).apply();
            if(!on)Learning.state(a).edit().remove("suggestion").remove("mentor").apply();
        });a.page.addView(tutor,-1,d.d(48));
        a.label("Bei der Themenrecherche hilft ein Anbieter. Im Training erhalten aktive Lehrer künstliche Übungen und die dazugehörigen KI-Antworten. Keine Nutzergespräche. API-Aufrufe können Kosten verursachen.",13,d.dim);
        d.item("KI-Zugänge testen",()->test(a));
        d.item("Schlüssel per USB einrichten",()->Pairing.start(a));
    }
}
