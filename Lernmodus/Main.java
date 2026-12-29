package de.jarvis.lernmodus;
import android.app.*;
import android.app.job.JobScheduler;
import android.content.*;
import android.widget.*;
import android.view.*;
import android.os.Bundle;
import java.util.*;
import java.text.SimpleDateFormat;

public class Main extends Activity {
    Rules rules;
    LinearLayout page;
    TextView status,result;
    EditText input;
    String last="";
    Nvidia cloud;
    Providers providers;
    Desk desk=new Desk();
    Intent preview;
    boolean pendingStorage,wake;
    volatile boolean foreground;
    final Kids kids=new Kids();
    String pendingWeather="";
    long weatherUntil;
    Switch nearby;
    Runnable resumeWeather;
    android.net.Uri original;
    Switch ear;
    void enableWake(boolean on){
        if(on && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=0){
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},9);return;
        }
        wake=on;
        Wake.enable(this,on);
    }
    protected void onActivityResult(int request,int code,Intent data){
        super.onActivityResult(request,code,data);
        if(request==Care.PICK_APK){
            if(!Kids.active(this)&&code==RESULT_OK&&data!=null)Care.install(this,data.getData());
            return;
        }
        if(!Kids.active(this)&&code==RESULT_OK&&data!=null&&data.getData()!=null)Documents.selected(this,request,data.getData());
    }
    Switch master,autoCloud,qwen;
    boolean localEnabled(){return getPreferences(0).getBoolean("qwen",true);}
    void updateMode(){
        if(!cloud.enabled())autoCloud.setText("NVIDIA-Automatik");
        else autoCloud.setText(localEnabled()?"Automatische Auswahl":"NVIDIA automatisch nutzen");
    }
    boolean syncing,usingCloud;
    void syncCloud(){
        syncing=true;
        master.setChecked(cloud.enabled());
        autoCloud.setChecked(cloud.automatic());
        autoCloud.setEnabled(cloud.enabled()&&cloud.ready());
        updateMode();syncing=false;
    }
    void cloudControls(){
        qwen=new Switch(this);qwen.setText("Lokale KI erlauben");qwen.setChecked(localEnabled());
        master=new Switch(this);autoCloud=new Switch(this);
        master.setText("NVIDIA erlauben");autoCloud.setText("NVIDIA-Automatik");
        for(Switch sw:new Switch[]{master,qwen,autoCloud}){
            sw.setMinHeight(dp(40));sw.setTextColor(white);page.addView(sw);
        }
        syncCloud();autoCloud.setVisibility(View.GONE);
        qwen.setOnCheckedChangeListener((v,on)->{
            getPreferences(0).edit().putBoolean("qwen",on).apply();
            if(!on){if(!usingCloud)cancel();brain.reset();LocalModels.release(null);}
            updateMode();
            if(!thinking&&!busy)show(on?"Lokale KI verfügbar.":providers.auto()>=0?"Lokale KI aus. Automatische Cloud-Auswahl aktiv.":"Lokale KI aus. Keine automatische KI-Antwort.");
        });
        master.setOnCheckedChangeListener((v,on)->{
            if(syncing)return;
            cloud.enabled(on);
            if(!on&&usingCloud)cancel();
            syncCloud();
            if(!thinking&&!busy)show(!on?"NVIDIA ist aus. Lokale KI und Websuche bleiben unabhängig.":cloud.automatic()?"NVIDIA-Automatik aktiv.":"NVIDIA erlaubt. Automatik aus.");
        });
        autoCloud.setOnCheckedChangeListener((v,on)->{
            if(syncing)return;
            cloud.auto(on);
            if(!on&&usingCloud)cancel();
            if(!thinking&&!busy)show(on?(localEnabled()?"Komplexe Aufgaben und unsichere Anfragen können an NVIDIA gehen.":"Geeignete Anfragen gehen an NVIDIA."):"NVIDIA nur auf direkten Wunsch.");
        });
    }
    void settings(){
        if(thinking||busy)return;
        LinearLayout form=new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(20),dp(10),dp(20),0);
        TextView help=new TextView(this);
        help.setText((cloud.ready()?"Zugang gespeichert. Leeres Schlüsselfeld behält den Zugang.":"Noch kein Schlüssel gespeichert.")+
            "\nNur die aktuelle Anfrage geht über WLAN an NVIDIA. Der Test sendet „Antworte nur mit OK.“ und kann Kontingent verbrauchen.");
        form.addView(help);
        EditText token=new EditText(this);token.setHint("NVIDIA API-Key");
        token.setInputType(129);token.setSingleLine(true);token.setSaveEnabled(false);
        token.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        token.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        form.addView(token);
        EditText model=new EditText(this);model.setSingleLine(true);model.setText(cloud.model());model.setHint("Modell-ID");form.addView(model);
        CheckBox automatic=new CheckBox(this);automatic.setText("Komplexe Aufgaben automatisch an NVIDIA senden");
        automatic.setChecked(cloud.automatic());
        Button ping=new Button(this);ping.setText("Modell ohne Schlüssel prüfen");form.addView(ping);
        ScrollView scroll=new ScrollView(this);scroll.addView(form);
        AlertDialog dlg=new AlertDialog.Builder(this).setTitle("NVIDIA · Cloud").setView(scroll)
            .setPositiveButton("Testen und speichern",null).setNegativeButton("Schließen",null)
            .setNeutralButton(cloud.ready()?"Zugang entfernen":null,null).create();
        dlg.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dlg.show();
        ping.setEnabled(cloud.enabled());dlg.getButton(-1).setEnabled(cloud.enabled());
        if(!cloud.enabled())help.setText("NVIDIA ist vollständig ausgeschaltet. Zum Testen zuerst auf der Startseite erlauben.");
        dlg.getButton(-1).setOnClickListener(v->{
            String secret=token.getText().toString().trim(),id=model.getText().toString().trim();
            if(secret.isEmpty()&&!cloud.ready()){token.setError("Schlüssel erforderlich");return;}
            boolean auto=automatic.isChecked();token.setText("");dlg.dismiss();
            if(secret.isEmpty()&&id.equals(cloud.model())){
                cloud.auto(auto);syncCloud();show("Cloud-Automatik "+(auto?"aktiv.":"aus."));return;
            }
            cloudTask(null,false,secret,id,auto);
        });
        ping.setOnClickListener(v->{String id=model.getText().toString().trim();dlg.dismiss();cloudTask(null,false,null,id,false);});
        if(cloud.ready())dlg.getButton(-3).setOnClickListener(v->{
            dlg.dismiss();new AlertDialog.Builder(this).setMessage("NVIDIA-Zugang auf diesem Gerät entfernen?")
            .setPositiveButton("Entfernen",(x,y)->{try{cloud.remove();syncCloud();show("Zugang entfernt.");}catch(Exception e){show("Entfernen fehlgeschlagen.");}})
            .setNegativeButton("Abbrechen",null).show();
        });
        dlg.setOnDismissListener(d->token.setText(""));
    }
    void cloudTask(String q, boolean speak,String newKey,String model,boolean auto){
        cloudTask(q,speak,newKey,model,auto,null);
    }
    void cloudTask(String q, boolean speak,String newKey,String model,boolean auto,String picture){
        if(!cloud.enabled()){show("NVIDIA ist ausgeschaltet. Es wurde nichts gesendet.");return;}
        boolean setup=q==null,probe=setup&&newKey==null;
        boolean review=!setup&&picture==null&&getPreferences(0).getBoolean("review",false)&&Routing.complex(Rules.clean(q));
        if(!setup&&!cloud.ready()){show("Kein NVIDIA-Zugang. Öffne „NVIDIA einrichten“ oder frage ohne Cloud-Präfix.");return;}
        if(!setup&&q.isEmpty()){show("Bitte stelle eine Frage.");return;}
        int ticket=++turn;thinking=true;usingCloud=true;
        show(probe?"Prüfe Modellkatalog …":setup?"Prüfe NVIDIA-Zugang …":"NVIDIA wird gefragt …");
        activeSearch=web.submit(()->{
            String value;boolean success=false;
            try{
                String secret=probe?null:newKey!=null&&!newKey.isEmpty()?newKey:cloud.unlock();
                value=cloud.request(probe?null:setup?"Antworte nur mit OK.":q,secret,model,picture,setup?null:part->runOnUiThread(()->{
                    if(ticket==turn&&!isDestroyed())result.setText(part);
                }));
                if(review&&value.length()<=6000&&!Thread.currentThread().isInterrupted()){
                    runOnUiThread(()->{if(ticket==turn&&!isDestroyed())result.setText("NVIDIA prüft den Entwurf …");});
                    try{value=cloud.request(Conversation.review(q,value),secret,model,null,null);}
                    catch(Exception ignored){value="Zweitprüfung fehlgeschlagen. Erste Antwort:\n"+value;}
                }
                if(setup&&!probe){
                    if(Thread.currentThread().isInterrupted())return;
                    cloud.save(secret,model,auto);
                    if(!secret.equals(cloud.unlock()))throw new java.io.IOException();
                    value="NVIDIA-Test erfolgreich. Zugang verschlüsselt gespeichert. Automatik "+(auto?"aktiv.":"aus.");
                }
                success=true;
            }catch(Nvidia.Problem e){value=e.getMessage();}
            catch(Exception e){value="Verbindung oder Schlüsselspeicher nicht verfügbar.";}
            boolean ok=success;String response=value;
            runOnUiThread(()->{
                if(ticket!=turn||isDestroyed())return;
                usingCloud=false;syncCloud();
                thinking=false;
                if(!setup)Growth.count(this,ok?"cloud":"fail",1);
                if(!ok&&!setup&&auto&&localEnabled()){local(q,speak,"NVIDIA nicht verfügbar · lokale Antwort\n");return;}
                show((setup||ok?"":"NVIDIA · ")+response);
                if(speak&&!isFinishing()){
                    voice.setText("Antwort wird vorbereitet …");
                    tts.say(response.substring(0,Math.min(600,response.length())),false,msg->runOnUiThread(()->{voice.setText(msg);}));
                }
            });
        });
    }

    Brain brain;
    Knowledge knowledge;
    String selected="";
    String date(long at){return new SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.GERMANY).format(new Date(at));}
    void remember(String q,String answer,String links){
        knowledge.save(q,answer,links);
        Knowledge.Note n=knowledge.get(q);
        if(n==null)return;
        selected=n.q;Learning.resolved(this,q);
        if(!n.edit.isEmpty())result.setText("Deine Korrektur · "+date(n.edited)+"\n"+n.edit+"\n\nNeue Recherche · ungeprüft\n"+answer);
    }
    void recall(Knowledge.Note n){
        if(Learning.flagged(this,n)){show("Diese Antwort muss noch nachgeprüft werden.");return;}
        knowledge.touch(n);
        String msg=n.edit.isEmpty()?"":"Deine Korrektur · "+date(n.edited)+"\n"+n.edit;
        if(n.edit.isEmpty()&&!n.text.isEmpty())msg+=(msg.isEmpty()?"":"\n\n")+"Gespeicherte Recherche · "+date(n.saved)+(n.expired(System.currentTimeMillis())?" · veraltet":"")+"\n"+n.text;
        show(msg);selected=n.q;
        if(!n.links.isEmpty()){
            sources.setText(android.text.Html.fromHtml((n.edit.isEmpty()?"":"Quellen der ursprünglichen Recherche<br>")+n.links,0));sources.setVisibility(View.VISIBLE);
        }
    }
    void memoryMenu(){
        if(thinking||busy)return;
        List<Knowledge.Note> rows=knowledge.list();
        if(rows.isEmpty()){show("Noch keine gespeicherten Recherchen.");return;}
        String[] names=new String[rows.size()];
        for(int i=0;i<rows.size();i++)names[i]=(rows.get(i).edit.isEmpty()?"":"✓ ")+rows.get(i).q;
        new AlertDialog.Builder(this).setTitle("Gedächtnis · lokal").setItems(names,(d,i)->{
            Knowledge.Note n=rows.get(i);
            new AlertDialog.Builder(this).setTitle(n.q).setItems(new String[]{"Anzeigen","Neu recherchieren","Korrigieren","Vergessen","Antwort passt nicht"},(dlg,action)->{
                if(action==4)Learning.flag(this,n);
                if(action==0)recall(n);
                if(action==1){
                    if(!online.isChecked()){show("WLAN-Recherche ist aus.");return;}
                    research(n.q,false);
                }
                if(action==2){
                    EditText field=new EditText(this);field.setText(n.edit);field.setHint("Deine Korrektur");
                    field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(600)});
                    new AlertDialog.Builder(this).setTitle("Korrektur nur lokal speichern").setView(field)
                    .setPositiveButton("Speichern",(dialog,which)->{
                        String t=field.getText().toString().trim();
                        if(!t.isEmpty()){knowledge.correct(n.q,t);Learning.resolved(this,n.q);recall(knowledge.get(n.q));}
                    }).setNegativeButton("Abbrechen",null).show();
                }
                if(action==3)new AlertDialog.Builder(this).setMessage("Recherche und Korrektur vergessen?")
                    .setPositiveButton("Vergessen",(x,y)->{knowledge.forget(n.q);Learning.ignore(this,n.q);show("Eintrag gelöscht.");}).setNegativeButton("Abbrechen",null).show();
            }).show();
        }).setNegativeButton("Schließen",null).show();
    }
    Switch online;
    TextView sources;
    final java.util.concurrent.ExecutorService web=java.util.concurrent.Executors.newSingleThreadExecutor();
    java.util.concurrent.Future<?> activeSearch;
    String link(String href,String text){
        return "<a href='"+android.text.TextUtils.htmlEncode(href)+"'>"+android.text.TextUtils.htmlEncode(text)+"</a>";
    }
    void research(String q, boolean speak){
        int token=++turn;
        thinking=true;show("Ich suche und lese passende Webseiten …");
        activeSearch=web.submit(()->{
            Research.Hit hit=Research.find(getApplicationContext(),q);
            runOnUiThread(()->{
                if(token!=turn||isDestroyed())return;
                if(localEnabled()&&hit.url==null&&hit.pages.isEmpty()&&hit.items.isEmpty()&&!TaskDirector.needsWeb(Rules.clean(q))){
                    local(q,speak,"Ohne Webbeleg · ");return;
                }
                thinking=localEnabled()&&!hit.pages.isEmpty();
                if(hit.url==null&&!thinking)Learning.missed(this,q);
                show(thinking?"Lokale KI fasst die gelesenen Seiten zusammen …":hit.answer);
                StringBuilder links=new StringBuilder();
                if(hit.url!=null){
                    links.append(link(hit.url,hit.url.contains("grokipedia")?"Grokipedia öffnen":"Wikipedia öffnen"));
                    if(hit.secondary!=null)links.append("　 ").append(link(hit.secondary,"Wikipedia öffnen"));
                }
                if(!hit.pages.isEmpty()){
                    if(links.length()>0)links.append("<br><br>");
                    links.append("<b>Gelesene Seiten</b>");
                    for(WebSearch.Item item:hit.pages.keySet())
                        links.append("<br>").append(link(item.url,item.host+" · "+item.title));
                }else if(!hit.items.isEmpty())links.append("<br>Keine passende Seite lesbar. Nur Suchauszüge verfügbar.");
                if(!hit.items.isEmpty()){
                    if(links.length()>0)links.append("<br><br>");
                    links.append("<b>Suchauszüge · ").append(hit.engine).append("</b>");
                    for(WebSearch.Item item:hit.items){
                        links.append("<br><br>").append(link(item.url,item.host+" · "+item.title));
                        if(!item.excerpt.isEmpty()&&(hit.url!=null||item!=hit.items.get(0)))
                            links.append("<br>").append(android.text.TextUtils.htmlEncode(item.excerpt));
                    }
                }
                if(hit.searchLink!=null)links.append("<br><br>").append(link(hit.searchLink,"Weitere Treffer im Browser"));
                if(links.length()>0){
                    sources.setText(android.text.Html.fromHtml(links.toString(),0));
                    sources.setVisibility(View.VISIBLE);
                }
                if(!thinking&&hit.url!=null)remember(q,hit.answer,links.toString());
                if(thinking){
                    String difference=Pages.difference(hit.pages.values());
                    if(!difference.isEmpty()){
                        thinking=false;
                        if(hit.url==null)Learning.missed(this,q);
                        result.setText((hit.url==null?"":hit.answer+"\n\n")+difference);
                        if(speak&&!isFinishing())readAnswer(false);
                        return;
                    }
                    brain.summarize(q,hit.pages.values(),(summary,done,ok)->{
                        if(!done)return;
                        runOnUiThread(()->{
                            if(token!=turn||isDestroyed())return;
                            thinking=false;
                            boolean usable=ok&&Pages.usable(summary,hit.pages.values())&&!summary.toLowerCase(Locale.GERMAN).contains("nicht ausreichend belegt");
                            String answer=usable?summary:hit.answer;
                            if(hit.url!=null&&usable)answer=hit.answer+"\n\n"+answer;
                            result.setText(answer);
                            if(usable)remember(q,answer,links.toString());else if(hit.url==null)Learning.missed(this,q);
                            if(speak&&!isFinishing()){
                                voice.setText("Antwort wird vorbereitet …");
                                tts.say(usable?summary:hit.spoken!=null?hit.spoken:hit.answer,false,msg->runOnUiThread(()->{voice.setText(msg);}));
                            }
                        });
                    });
                    return;
                }
                if(speak&&!isFinishing()){
                    voice.setText("Antwort wird vorbereitet …");
                    tts.say(hit.spoken!=null?hit.spoken:hit.url!=null&&hit.url.contains("grokipedia")?"Ich habe einen englischen Hinweis bei Grokipedia gefunden. Den Auszug siehst du auf dem Bildschirm.":hit.answer,false,msg->runOnUiThread(()->{voice.setText(msg);}));
                }
            });
        });
    }
    volatile boolean thinking;
    volatile int turn;
    void cancel(){
        reasoning.stop();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if(activeSearch!=null)activeSearch.cancel(true);turn++;thinking=false;usingCloud=false;cloud.cancel();providers.cancel();brain.stop();tts.stop();speech.cancelled=true;
        dashboard.updateSound();
    }
    void ask(String q, boolean speak){
        if(q.isEmpty()||q.length()>4800){show("Bitte stelle eine Frage mit bis zu 4800 Zeichen.");return;}
        if(localEnabled()&&LocalModels.shortTask(q)&&LocalModels.prefs(this).getBoolean("fast",true)){local(q,speak,"");return;}
        int token=++turn;
        if(providers.auto()>=0&&Routing.complex(Rules.clean(q))){providers.chat(this,providers.auto(),q,speak,true);return;}
        String normalized=Rules.clean(q);
        if(localEnabled()&&!Research.explicit(normalized)&&(TaskDirector.reasoning(normalized)||Research.sensitive(normalized)||!ReplyFormat.kind(q).isEmpty()&&!TaskDirector.needsWeb(normalized))){
            local(q,speak,"");return;
        }
        if(Research.fact(Rules.clean(q))||q.endsWith("?")&&!Rules.clean(q).matches(".*(speicher|gerät|handy|smartphone|ladestand|kannst du|bist du).*")){
            if(online.isChecked()){research(q,speak);return;}
            if(localEnabled()&&!TaskDirector.needsWeb(normalized)){local(q,speak,"");return;}
            show("Das kann ich offline nicht sicher überprüfen.");return;
        }
        if(!localEnabled()&&providers.auto()>=0&&Routing.eligible(Rules.clean(q))){
            providers.chat(this,providers.auto(),q,speak,true);return;
        }
        local(q,speak,"");
    }
    void local(String q,boolean speak,String prefix){
        local(q,speak,prefix,-1);
    }
    void local(String q,boolean speak,String prefix,int forced){
        if(!localEnabled()){
            show(!cloud.enabled()?"Beide Sprachmodelle sind aus.":"Lokale KI ist aus. Keine automatische Weitergabe. Für NVIDIA bitte „Cloud …“ verwenden.");return;
        }
        boolean review=getPreferences(0).getBoolean("review",false)&&Routing.complex(Rules.clean(q));
        if(forced<0&&q.length()<=1400&&Growth.p(this).getBoolean("team",true)&&Routing.complex(Rules.clean(q))&&!ReplyFormat.discuss(Rules.clean(q))&&ReplyFormat.kind(q).isEmpty()&&Problem.story(q)==0&&!TaskDirector.needsWeb(Rules.clean(q))){
            Team.start(this,q,speak);return;
        }
        int target=forced>=0?forced:LocalModels.route(this,q,false,false,review);
        int token=++turn;thinking=true;show(prefix+LocalModels.NAME[target]+" antwortet …");
        brain.ask(q,review,forced,(answer,done,ok)->runOnUiThread(()->{
            if(token!=turn||isDestroyed())return;
            if(!done)return;
            if(forced<0&&prefix.isEmpty()&&!ReplyFormat.discuss(Rules.clean(q))&&providers.auto()>=0&&Routing.eligible(Rules.clean(q))&&(!ok||Routing.uncertain(answer))){
                providers.chat(this,providers.auto(),q,speak,true);return;
            }
            if(forced<0&&prefix.isEmpty()&&ok&&!ReplyFormat.discuss(Rules.clean(q))&&!TaskDirector.reasoning(Rules.clean(q))&&ReplyFormat.kind(q).isEmpty()&&online.isChecked()&&answer.toLowerCase(Locale.GERMAN).matches("(?s).*(nicht sicher|weiß ich nicht|weiß es nicht|keine informationen).*")&&!Research.sensitive(Rules.clean(q))){research(q,speak);return;}
            Growth.count(this,ok?"local":"fail",1);
            thinking=false;result.setText(prefix+answer);
            if(ok){sources.setText((brain.fallback?"Lokaler Ersatz · ":"Lokal · ")+brain.name());sources.setVisibility(View.VISIBLE);}
            if(done){
                thinking=false;
                if(speak&&!isFinishing())readAnswer(false);
            }
        }));
    }
    String speechText(){
        String s=result.getText().toString();
        if(s.startsWith("Gespeicherte Recherche · ")&&!s.contains(" · veraltet")&&s.contains("\n")){
            s=s.substring(s.indexOf('\n')+1);
            if(s.startsWith("Wikipedia zu „"))s=s.replaceFirst("^Wikipedia zu .*?: „","").replaceFirst("“$","");
        }
        return s.replaceFirst("^(?:NVIDIA|Gemini|Z[.]ai) · [^\\n]+\\n","");
    }
    void readAnswer(boolean demo){
        voice.setText("Antwort wird vorbereitet …");
        tts.say(speechText(),demo,msg->runOnUiThread(()->{voice.setText(msg);}));
    }
    Speech speech;
    Voice tts;
    volatile boolean busy;
    TextView voice;
    void textCommand(String cmd){
        input.setText("");dashboard.question.setText(Routing.secret(cmd)?"":cmd);
        if(!Kids.active(this)&&(cmd.startsWith("vergiss ")||cmd.startsWith("mit ")||cmd.startsWith("korrektur "))){
            input.setText(cmd);show("Zum Ändern bitte auf den Pfeil tippen.");return;
        }
        handle(cmd,true,true);
        if(!thinking&&hasWindowFocus())readAnswer(false);
    }
    void listen(boolean demo){
        if(thinking){cancel();show("Gestoppt.");return;}
        dashboard.question.setText("");
        if(busy){speech.cancelled=true;return;}
        if(tts.playing||tts.preparing||voice.getText().toString().startsWith("Antwort wird")){tts.stop();dashboard.updateSound();return;}
        if(!demo && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=0){
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},8);return;
        }
        sources.setVisibility(View.GONE);busy=true;last="";tts.stop();{result.setText("Sprachmodell wird geladen …");voice.setText("Mikrofon startet …");}
        speech.start(demo,new Speech.Listener(){
            public void ready(){runOnUiThread(()->{voice.setText("Ich höre zu …");result.setText("");});}
            public void done(String text,String error){runOnUiThread(()->{
                busy=false;if(isDestroyed()||isFinishing())return;
                if(!error.isEmpty()){dashboard.updateSound();
                    show(error);return;
                }
                dashboard.question.setText(Routing.secret(text)?"":text);input.setText("");
                String s=Rules.clean(text);
                if(!Kids.active(Main.this)&&(s.startsWith("mit ")||s.startsWith("vergiss ")||s.startsWith("korrektur "))){
                    input.setText(text);show("Zum Bestätigen bitte auf den Pfeil tippen.");return;
                }
                tts.dialog=!demo;
                handle(text,true,true);
                if(thinking)return;
                if(!demo && !hasWindowFocus())return;
                voice.setText("Antwort wird vorbereitet …");
                tts.say(speechText(),demo,msg->runOnUiThread(()->{voice.setText(msg);}));
            });}
        });
    }
    public void onRequestPermissionsResult(int code,String[] p,int[] grants){
        super.onRequestPermissionsResult(code,p,grants);
        if(code==11){
            boolean ok=checkSelfPermission(Weather.PERM)==0;
            nearby.setChecked(ok);getPreferences(0).edit().putBoolean("nearby",ok).apply();
            if(resumeWeather!=null){
                Runnable retry=resumeWeather;resumeWeather=null;
                nearby.post(()->{if(!isDestroyed()&&!Kids.active(this))retry.run();});return;
            }
            if(!ok)show("Ohne Standort verwende ich Berlin.");
            return;
        }
        if(code==9&&grants.length>0&&grants[0]==0)enableWake(true);
        else if(code==8 && grants.length>0 && grants[0]==0)listen(false);
        else {ear.setChecked(false);show("Mikrofon aus. Texteingabe bleibt möglich.");}
    }
    public void onUserInteraction(){super.onUserInteraction();Study.activity(this);}
    protected void onPause(){foreground=false;Wake.cancelTurn();tts.dialog=false;if(Study.worker==null||getSystemService(android.os.PowerManager.class).isInteractive())Study.activity(this);super.onPause();}
    protected void onStop(){memory.clear();if(thinking)show("Gestoppt.");cancel();super.onStop();}
    final int mint=0xff79e6ce, white=0xfff0f6ff, muted=0xffadbcd1;
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    TextView label(String t,int size,int color){
        TextView v=new TextView(this);v.setText(t);v.setTextSize(size);v.setTextColor(color);
        v.setPadding(0,dp(6),0,dp(6));page.addView(v);return v;
    }
    Dashboard dashboard;
    @Override public void onBackPressed(){
        if(dashboard.index!=0){dashboard.select(0);return;}
        super.onBackPressed();
    }
    public void onCreate(Bundle b){
        super.onCreate(b);
        providers=new Providers(this);rules=new Rules(this);cloud=new Nvidia(this);knowledge=new Knowledge(this);brain=new Brain(this);
        speech=new Speech(this);tts=new Voice(this);dashboard=new Dashboard(this);dashboard.build();
    }
    protected void onResume(){super.onResume();foreground=true;
        Skills.init(this);
        Growth.morning(this);
        Study.schedule(this);
        Wake.screen=new java.lang.ref.WeakReference<>(this);
        boolean enabled=getSharedPreferences("audio",0).getBoolean("wakeWord",false);
        if(ear.isChecked()!=enabled)ear.setChecked(enabled);
        else if(enabled&&!Wake.running)enableWake(true);
        status.setText(rules.status());
        if(pendingStorage&&!Kids.active(this)){pendingStorage=false;if(Agent.access(this))Agent.storage(this,false);}
    }
    protected void onDestroy(){web.shutdownNow();knowledge.close();brain.close();speech.close();tts.close();rules.close();super.onDestroy();}
    void submit(){
        if(thinking||busy||input.getText().toString().trim().isEmpty())return;
        tts.stop();dashboard.updateSound();String query=input.getText().toString();
        dashboard.question.setText(Routing.secret(Rules.clean(query))?"":query);
        result.setText("");input.setText("");handle(query,true);
        if(!thinking&&result.length()>0&&dashboard.audio.isChecked())readAnswer(false);
        getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0);
    }
    void show(String msg){if(dashboard.index!=0)Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();preview=null;selected="";sources.setVisibility(View.GONE);last="";result.setText(msg);status.setText(rules.status());}
    final OrderMemory memory=new OrderMemory();
    final Reasoning reasoning=new Reasoning();
    void handle(String text){handle(text,false);}
    void handle(String text,boolean speak){handle(text,speak,false);}
    void handle(String text,boolean speak,boolean heard){
        if(thinking||busy)return;
        String s=Rules.clean(text);
        if(Kids.active(this)){memory.clear();show(kids.answer(s));return;}
        if(Routing.secret(s)){show("Keine Zugangsdaten im Chat. Nutze NVIDIA einrichten.");return;}
        if(text.length()>4800){show("Bitte teile die Aufgabe in Abschnitte mit maximal 4800 Zeichen auf.");return;}
        if(heard&&(s.startsWith("lernkorrektur ")||s.startsWith("baue liste ")||s.equals("webcheck zurücksetzen"))){input.setText(text);show("Zum Ändern bitte auf den Pfeil tippen.");return;}
        if(s.matches("(jarvis optimieren|handy optimieren|gerätepflege|optimiere dich)")){Care.menu(this);return;}
        if(Atelier.command(this,s,text))return;
        if(Campus.command(this,s,text,speak)||Growth.command(this,s,text,speak))return;
        TaskDirector task=TaskDirector.parse(text);
        if(task!=null&&!Routing.manual(s)&&Providers.provider(s)<0){
            pendingWeather="";task.run(this,speak);return;
        }
        if(task==null&&ReplyFormat.discuss(s)){
            pendingWeather="";
            String tool=ReplyFormat.toolName(text);
            if(tool!=null){show(tool);if(speak)readAnswer(false);return;}
            if(localEnabled())local(text,speak,"");else show("Die lokale KI ist deaktiviert.");
            return;
        }
        if(task==null&&!s.startsWith("auftrag ")&&!s.startsWith("pc ")&&!s.startsWith("windows ")&&!s.startsWith("korrektur ")&&!s.startsWith("erinnere dich an ")&&!s.startsWith("vergiss ")){
        Workpad pad=Portfolio.solve(text);if(pad==null&&localEnabled()&&!Routing.manual(s)&&Providers.provider(s)<0)pad=LabAdapter.schedule(text);if(pad==null)pad=localEnabled()&&Academy.common(this).getBoolean("apply",true)?Deduction.solve(text):null;if(pad==null)pad=Problem.extract(text);if(pad==null)pad=PlanLesson.solve(this,text);if(pad==null)pad=Workpad.solve(text);if(pad==null&&localEnabled())pad=StrategyLesson.solve(this,text);
        if(pad!=null){
            pendingWeather="";
            show(pad.answer);
            sources.setText("Lokal · "+pad.method);sources.setVisibility(View.VISIBLE);
            if(speak)readAnswer(false);
            return;
        }
        String computed=ReplyFormat.verifyCalculation(text);
        if(computed==null)computed=StructuredSkills.solve(text);
        if(computed!=null){show(computed);if(speak)readAnswer(false);return;}
        Double value=NumericSkills.solve(text);
        if(value!=null&&Double.isFinite(value)){show(NumericSkills.fmt(value));if(speak)readAnswer(false);return;}
        }
        if(s.matches("(öffne (den )?)?auftragsmanager")){Orders.menu(this);return;}
        if(s.startsWith("auftrag ")||s.startsWith("auftrag:")){Orders.start(this,text.trim(),speak);return;}
        if(Outing.match(s)){Outing.handle(this,s,speak);return;}
        if(reasoning.handle(this,text.trim(),speak))return;
        if(!s.matches("^(cloud|gemini|nvidia|z[.]?ai|suche|recherchiere) .*")){
            String order=memory.answer(text,android.os.SystemClock.elapsedRealtime());
            if(order!=null){show(order);if(speak)readAnswer(false);return;}
        }
        if(s.equals("lokale modelle")){LocalPanel.menu(this);return;}
        if(s.equals("modelltest")){LocalPanel.test(this);return;}
        if(s.matches("(bild|foto|video) analysieren")){LocalPanel.pick(this,s.startsWith("video"));return;}
        if(s.matches("^(lokal|lfm|qwen|schnell) .+")){
            int role=s.startsWith("schnell ")?LocalModels.FAST:s.startsWith("qwen ")?LocalModels.BACKUP:s.startsWith("lfm ")?LocalModels.MAIN:LocalModels.primary(this);
            local(text.trim().replaceFirst("^\\S+\\s+",""),speak,"",role);return;
        }
        if(s.matches("(öffne (die )?)?(ki[ -]?)?akademie")){Academy.menu(this);return;}
        if(s.matches("(öffne )?(die )?(direktion|lernplan|tageszeugnis|lehrerkonferenz)")){Council.menu(this);return;}
        if(s.matches("(öffne )?((das|dein) )?(lerntagebuch|lern tagebuch|lern journal|lernjournal)")){Diary.menu(this);return;}
        if(s.matches("(öffne )?(deine )?(eigenen? lernziele|freie aufgaben)")){FreeTask.menu(this);return;}
        if(s.equals("akademiebericht")){show(Teaching.prefs(this).getString(Academy.report(this),"Noch keine Akademieprüfung für dieses Modell."));return;}
        if(s.matches("starte (die )?(ki[ -]?)?akademie")){Teaching.start(this,Academy.next(Academy.prefs(this)));return;}
        if(Skills.handle(this,s))return;
        if(s.equals("ki gespräche")||s.equals("ki-gespräche")||s.equals("gesprächsprotokoll")){show("Hier sind die KI-Gespräche.");Teaching.logs(this);return;}
        if(s.matches("lernziele|was lernst du als nächstes|was willst du lernen")){show(Goals.overview(this));return;}
        if(s.equals("trainingsbericht")){show(Teaching.prefs(this).getString("report","Noch kein Training."));return;}
        if(s.matches("was hast du heute (neu |dazu)?gelernt")){show(Learning.today(this));return;}
        if(s.matches("(was hast du (zuletzt |neu )?gelernt|lernprotokoll|lernbericht)")){
            show(getPreferences(0).getString("report","Noch kein Lernlauf."));return;
        }
        if(s.equals("zuletzt gelernt")){
            Knowledge.Note note=knowledge.get(Learning.state(this).getString("last",""));
            if(note!=null)recall(note);else show("Noch kein neuer Eintrag.");return;
        }
        if(s.equals("jetzt lernen")||s.equals("lerne jetzt")||s.equals("starte einen lernlauf")){
            Learning.now(this);return;
        }
        int provider=Providers.provider(s);
        if(provider>0){providers.chat(this,provider,Providers.strip(text.trim()),speak,false);return;}
        pendingWeather="";
        if(!s.startsWith("lokal ")&&!s.startsWith("qwen ")&&!Routing.manual(s)&&s.matches(".*(akku|batterie|handy|gerät).*")&&Teaching.predict(this,s)==5&&Teaching.route(this,s))return;
        if(Weather.matches(s)){
            Weather.ask(this,s,speak,heard);return;
        }
        String direct=Conversation.reply(s,heard);
        if(direct!=null){show(direct);return;}
        if(Routing.manual(s)){cloudTask(text.trim().substring(s.indexOf(' ')+1).trim(),speak,null,cloud.model(),false);return;}
        if(s.startsWith("korrektur ")){
            String t=text.trim().substring(10).trim();
            if(selected.isEmpty()||t.isEmpty()||t.length()>600){show("Bitte zuerst eine gespeicherte Recherche öffnen und bis zu 600 Zeichen korrigieren.");return;}
            knowledge.correct(selected,t);Learning.resolved(this,selected);recall(knowledge.get(selected));return;
        }
        if(s.startsWith("vergiss recherche ")){
            Knowledge.Note forgotten=Learning.lookup(knowledge,s.substring(18));if(forgotten==null){show("Kein passender Eintrag.");return;}knowledge.forget(forgotten.q);Learning.ignore(this,forgotten.q);show("Recherche und Korrektur entfernt.");return;
        }
        if(s.startsWith("erinnere dich an ")){
            Knowledge.Note n=Learning.lookup(knowledge,s.substring(17));
            if(n==null&&Growth.p(this).getBoolean("aliases",true))n=Growth.related(knowledge,s.substring(17));
            if(n!=null)recall(n);else show("Dazu habe ich keine gespeicherte Recherche.");return;
        }
        if(Research.explicit(s)){ask(text.trim(),speak);return;}
        if(s.startsWith("vergiss ")){rules.forget(Rules.noun(s.substring(8)));show("Regel entfernt.");return;}
        if(s.startsWith("mit ") && s.contains(" meine ich ")){
            String[] parts=s.substring(4).split(" meine ich ",2);
            if(parts.length==2 && rules.stage(Rules.noun(parts[0]),Rules.noun(parts[1]))){
                Review.schedule(this);show("Zum Test vorgemerkt.");return;
            }
        }
        if(s.startsWith("pc ")||s.startsWith("windows ")){
            desk.send(this,s.substring(s.indexOf(' ')+1));return;
        }
        if(Goals.combined(this,s)||Agent.plan(this,text,speak)||Workflows.run(this,s))return;
        Knowledge.Note known=Learning.lookup(knowledge,s);
        if(known==null&&Growth.p(this).getBoolean("aliases",true))known=Growth.related(knowledge,s);
        if(known!=null){
            if(!known.edit.isEmpty()||!online.isChecked()||!known.expired(System.currentTimeMillis()))recall(known);
            else research(text,speak);
            return;
        }
        if(Teaching.route(this,s))return;
        Goals.miss(this,s);
        String info=s.startsWith("öffne ")?"":Tools.answer(this,s);
        if(!info.isEmpty()){show(info);return;}
        String v=Rules.resolve(s,rules.current());
        if(v.equals("Uhrzeit"))show("Es ist "+new SimpleDateFormat("HH:mm",Locale.GERMANY).format(new Date())+" Uhr.");
        else if(v.isEmpty())ask(text.trim(),speak);
        else {show("Vorschau → "+v);last=v;}
    }
    void launch(){
        if(Kids.active(this))return;
        if(preview!=null){try{startActivity(preview);}catch(Exception e){show("App nicht verfügbar.");}return;}
        Intent i=null;
        switch(last){
            case "Wecker":i=new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS);break;
            case "Uhr":i=getPackageManager().getLaunchIntentForPackage("com.sec.android.app.clockpackage");break;
            case "Einstellungen":i=new Intent(android.provider.Settings.ACTION_SETTINGS);break;
            case "Rechner":i=getPackageManager().getLaunchIntentForPackage("com.sec.android.app.popupcalculator");break;
            default:show("Bitte zuerst einen Befehl prüfen.");return;
        }
        try{if(i!=null)startActivity(i);else show("App nicht gefunden.");}
        catch(ActivityNotFoundException|SecurityException e){show("App nicht verfügbar.");}
    }
}




