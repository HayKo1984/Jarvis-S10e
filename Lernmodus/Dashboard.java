package de.jarvis.lernmodus;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.content.*;
import android.os.*;
import android.text.*;
import android.text.method.*;

final class Dashboard {
    final Main a;
    final int base=0xff050d19,panel=0xff101f32,ink=0xfff0f7ff,blue=0xff79dfff,dim=0xff99acc3;
    FrameLayout body;LinearLayout nav,compose;ScrollView[] screens=new ScrollView[4];
    TextView[] tabs=new TextView[4];
    TextView mute,play,launch,question;
    Switch audio,learning;
    TextView studyState;
    void learnStatus(){
        if(studyState==null||Kids.active(a))return;
        int n=Learning.gaps(a).size();
        String last=a.getPreferences(0).getString("report","Noch kein Lernlauf.").split("\\n")[0];
        studyState.setText((Learning.running.get()?"Läuft gerade":Learning.enabled(a)?"Nach 30 Minuten Ruhe · fortlaufend":"Pausiert")+" · "+n+" offen\n"+last);
    }
    int index;
    boolean empty=true;
    int d(int n){return a.dp(n);}
    Dashboard(Main a){this.a=a;}
    GradientDrawable bg(int color,int radius,int border){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(d(radius));g.setStroke(1,border);return g;
    }
    TextView text(String title,int size,int color){
        TextView t=new TextView(a);t.setText(title);t.setTextColor(color);t.setTextSize(size);t.setGravity(Gravity.CENTER_VERTICAL);return t;
    }
    TextView action(String title,Runnable run){
        TextView b=text(title,15,ink);b.setGravity(Gravity.CENTER);b.setMinHeight(d(44));b.setPadding(d(8),0,d(8),0);
        b.setBackground(bg(panel,14,0xff253b52));b.setOnClickListener(v->run.run());return b;
    }
    LinearLayout row(){LinearLayout r=new LinearLayout(a);r.setGravity(Gravity.CENTER_VERTICAL);return r;}
    void add(LinearLayout row,View v){row.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    void item(String title,Runnable run){
        TextView b=action(title,run);b.setGravity(Gravity.CENTER_VERTICAL);b.setPadding(d(16),0,d(12),0);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,d(51));lp.bottomMargin=d(6);a.page.addView(b,lp);
    }
    void group(String title){TextView h=a.label(title,13,blue);h.setPadding(0,d(18),0,d(9));h.setLetterSpacing(.05f);}
    void option(String title,int n){item(title,()->{if(n!=4&&n!=8&&n!=9&&n!=14)select(0);Workshop.action(a,n);});}
    void screen(int i,String title){
        ScrollView s=new ScrollView(a);s.setFillViewport(true);screens[i]=s;body.addView(s,-1,-1);
        LinearLayout p=new LinearLayout(a);p.setOrientation(LinearLayout.VERTICAL);p.setPadding(d(20),d(12),d(20),d(14));s.addView(p,-1,-2);a.page=p;
        if(i>0){TextView heading=a.label(title,27,ink);heading.setTypeface(Typeface.DEFAULT_BOLD);}
    }
    void select(int i){
        if(i==2)learnStatus();
        if(i!=0&&Kids.active(a))return;
        
        if(i!=0&&a.input!=null)a.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(a.input.getWindowToken(),0);
        if(i==0&&index!=0&&!a.thinking)question.setText("");
        if(compose!=null)compose.setVisibility(i==0?View.VISIBLE:View.GONE);
        index=i;
        for(int j=0;j<4;j++){
            screens[j].setVisibility(i==j?View.VISIBLE:View.GONE);
            tabs[j].setTextColor(i==j?blue:dim);
            tabs[j].setBackground(i==j?bg(0xff102b40,15,0xff1a3e57):null);
            tabs[j].setSelected(i==j);
        }
        screens[i].scrollTo(0,0);
    }
    void updateSound(){
        mute.setText(audio.isChecked()?"Ton an":"Stumm");
        a.voice.setText(audio.isChecked()?"Bereit":"Stumm");
    }
    void build(){
        LinearLayout outer=new LinearLayout(a);outer.setOrientation(LinearLayout.VERTICAL);outer.setBackgroundColor(base);
        a.getWindow().setStatusBarColor(base);a.getWindow().setNavigationBarColor(base);
        body=new FrameLayout(a);outer.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        nav=row();nav.setPadding(d(6),d(6),d(6),d(6));nav.setBackgroundColor(0xff091421);
        String[] names={"Stimme","Werkzeuge","Gedächtnis","Einstellungen"};
        for(int i=0;i<4;i++){
            int n=i;tabs[i]=text(names[i],12,dim);tabs[i].setGravity(Gravity.CENTER);tabs[i].setSingleLine();
            tabs[i].setAutoSizeTextTypeUniformWithConfiguration(9,13,1,2);
            tabs[i].setOnClickListener(v->select(n));nav.addView(tabs[i],new LinearLayout.LayoutParams(0,-1,1));
        }
        outer.addView(nav,-1,d(60));a.setContentView(outer);
        screen(0,"");
        LinearLayout top=row();
        TextView brand=text(Kids.active(a)?"Jarvis · 5+":"J A R V I S",19,ink);brand.setTypeface(Typeface.DEFAULT_BOLD);add(top,brand);
        mute=action("Ton an",()->audio.toggle());mute.setTextSize(13);top.addView(mute,d(73),d(40));
        TextView fresh=action("＋",()->{a.cancel();a.brain.reset();a.input.setText("");a.show("");question.setText("");screens[0].scrollTo(0,0);a.result.setVisibility(View.GONE);play.setVisibility(View.GONE);launch.setVisibility(View.GONE);updateSound();});
        fresh.setContentDescription("Neues Gespräch");fresh.setTextSize(21);top.addView(new View(a),d(7),d(1));top.addView(fresh,d(45),d(40));
        a.page.addView(top,-1,d(46));
        int height=Math.max(175,Math.min(295,(int)(a.getResources().getDisplayMetrics().heightPixels/a.getResources().getDisplayMetrics().density*.38)));
        Orb orb=new Orb(a);a.page.addView(orb,new LinearLayout.LayoutParams(-1,d(height),1));
        a.voice=a.label("Bereit",21,ink);a.voice.setGravity(Gravity.CENTER);
        TextView hint=a.label("Kreis antippen zum Sprechen oder Stoppen",13,dim);hint.setGravity(Gravity.CENTER);orb.hint=hint;
        question=a.label("",14,dim);question.setGravity(Gravity.CENTER);question.setMaxLines(2);
        a.result=a.label("",17,ink);a.result.setLineSpacing(d(3),1);a.result.setTextIsSelectable(true);a.result.setVisibility(View.GONE);
        a.sources=a.label("",15,blue);a.sources.setLinkTextColor(blue);a.sources.setMovementMethod(LinkMovementMethod.getInstance());a.sources.setVisibility(View.GONE);
        LinearLayout answers=row();
        play=action("Vorlesen",()->{if(a.tts.playing||a.voice.getText().toString().startsWith("Antwort wird")){a.tts.stop();updateSound();return;}audio.setChecked(true);a.readAnswer(false);});
        launch=action("App öffnen",a::launch);add(answers,play);add(answers,launch);
        play.setVisibility(View.GONE);launch.setVisibility(View.GONE);a.page.addView(answers);answers.setPadding(0,d(4),0,d(8));
        a.result.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int p,int c,int x){}
            public void onTextChanged(CharSequence s,int p,int b,int c){}
            public void afterTextChanged(Editable s){
                boolean present=s.length()>0;
                a.result.setVisibility(present?View.VISIBLE:View.GONE);
                if(index==0&&present&&s.length()>105)screens[0].post(()->screens[0].smoothScrollTo(0,Math.max(0,a.result.getTop()-d(75))));
                play.setVisibility(present&&!a.thinking&&!a.busy?View.VISIBLE:View.GONE);
                launch.setVisibility(s.toString().startsWith("Vorschau →")?View.VISIBLE:View.GONE);
            }
        });
        compose=row();compose.setBackground(bg(panel,22,0xff254360));compose.setPadding(d(8),d(4),d(4),d(4));
        a.input=new EditText(a);a.input.setSingleLine(true);a.input.setTextSize(15);a.input.setBackground(null);a.input.setPadding(d(8),0,d(5),0);
        a.input.setHint("Frage oder Auftrag");a.input.setHintTextColor(dim);a.input.setTextColor(ink);
        a.input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEND);
        a.input.setOnEditorActionListener((v,x,e)->{if(e==null||e.getAction()==KeyEvent.ACTION_DOWN)a.submit();return true;});
        compose.addView(a.input,new LinearLayout.LayoutParams(0,d(46),1));
        TextView send=action("↑",a::submit);send.setTextColor(base);send.setTextSize(23);send.setBackground(bg(blue,19,blue));send.setContentDescription("Frage senden");
        compose.addView(send,d(40),d(40));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,d(54));
        cp.setMargins(d(18),d(4),d(18),d(9));outer.addView(compose,1,cp);
        screen(1,"Werkzeuge");
        item("Auftragsmanager",()->Orders.menu(a));
        item("Familienausflug planen",()->Outing.menu(a));
        item("Bild erstellen · offline",()->Atelier.menu(a,""));
        item("Denkwerkzeuge",()->Reasoning.menu(a));
        group("LOKAL · LFM3 OMNI");
        item("Foto analysieren",()->LocalPanel.pick(a,false));
        item("Video · drei Einzelbilder",()->LocalPanel.pick(a,true));
        group("GERÄT");
        item("Jarvis optimieren",()->Care.menu(a));
        item("Gerätestatus",()->{select(0);Workflows.run(a,"gerätestatus");});
        item("Eigene Abläufe",()->Workflows.manage(a));option("Speicher und größte Apps",0);option("Datei öffnen oder kopieren",6);option("Bild mit NVIDIA besprechen",7);
        item("Windows per USB",()->{select(0);a.desk.menu(a);});
        group("ANDROID");
        item("WLAN und mobile Daten",()->a.startActivity(new android.content.Intent(android.provider.Settings.Panel.ACTION_INTERNET_CONNECTIVITY)));
        item("Bluetooth",()->a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)));
        item("Anzeige und Helligkeit",()->a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_DISPLAY_SETTINGS)));
        group("BILDSCHIRM");option("Vorige App lesen",1);option("Nach unten scrollen",2);option("Nach oben scrollen",3);
        a.label("Zum Tippen sage „Tippe auf“ und dann den genauen Text der Schaltfläche.",14,dim);
        screen(2,"Gedächtnis");
        learning=new Switch(a);learning.setText("Automatisch lernen");learning.setTextColor(ink);
        learning.setChecked(Learning.enabled(a));a.page.addView(learning,-1,d(48));
        learning.setOnCheckedChangeListener((v,on)->{Study.set(a,on);learnStatus();});
        studyState=a.label("",14,dim);learnStatus();
        item("Entwicklung",()->Growth.menu(a));
        item("Modellvergleich und Einzeltest",()->Campus.menu(a));
        item("Lernwerkstatt · Beispiele",()->{select(0);a.handle("lernwerkstatt");});
        item("Jetzt lernen",()->Learning.now(a));
        item("Fähigkeitenbibliothek",()->Skills.menu(a));
        item("KI-Akademie",()->Academy.menu(a));
        group("LOKALES TRAINING");
        item("Jetzt mit den KIs trainieren",()->Teaching.start(a));
        item("KI-Gespräche",()->Teaching.logs(a));
        item("Lernziele und Fortschritt",()->{select(0);a.show(Goals.overview(a));});
        item("Training und Modellversion",()->Teaching.options(a));
        a.label("Gerätefragen · ein Lehrer im täglichen Lauf, bis zu drei beim Soforttraining. Die Antworten der KIs bleiben als Gesprächsprotokoll auf dem Handy. Der Austausch kostet ggf. API-Kontingent. Der Kindermodus ist ausgeschlossen.",13,dim);
        item("Lernprotokoll",()->{select(0);a.show(Learning.state(a).getString("history",a.getPreferences(0).getString("report","Noch kein Lernlauf.")));});
        item("Offene Fragen",()->Learning.queue(a));
        item("Zuletzt gelernt",()->{select(0);a.handle("zuletzt gelernt");});
        a.label("Bis zu zwei Einträge je Lauf. Bei aktiver Websuche werden offene öffentliche Begriffsfragen erneut gesucht. Keine Kindergespräche.",13,dim);
        group("WISSEN");item("Gespeicherte Recherchen",()->{select(0);a.memoryMenu();});option("Lernthema festlegen",9);
        group("ABLÄUFE");
        item("Erfolgreiche Schritte wiederverwenden",()->Workflows.manage(a));
        item("Letzter Ablauf",()->{select(0);a.show(a.getSharedPreferences("workflows",0).getString("report","Noch kein Ablauf ausgeführt."));});
        group("GELERNTE BEFEHLE");a.status=a.label("",16,ink);
        a.label("Beispiel für eine neue Regel: „Mit Mathe meine ich den Rechner“.",14,dim);
        item("Regeln testen und aktivieren",()->{try{a.rules.review();a.status.setText(a.rules.status());}catch(Exception e){a.status.setText("Regeltest fehlgeschlagen.");}});
        item("Letzte Regel zurücknehmen",()->{a.rules.undo();a.status.setText(a.rules.status());});
        screen(3,"Einstellungen");
        item("Lokale Modelle und Gerätetest",()->LocalPanel.menu(a));
        item("Kindermodus · ab 5 Jahren",()->Kids.gate(a));
        group("STIMME");
        audio=new Switch(a);audio.setMinHeight(d(44));audio.setText("Antworten vorlesen");audio.setTextColor(ink);
        SharedPreferences prefs=a.getSharedPreferences("audio",0);audio.setChecked(prefs.getBoolean("enabled",true));
        audio.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean("enabled",on).apply();if(!on)a.tts.stop();updateSound();});a.page.addView(audio);
        TextView output=action("Ausgabe · "+CloudSpeech.NAMES[a.tts.remote.selected()],()->{});
        output.setOnClickListener(v->a.tts.remote.dialog(a,output));a.page.addView(output,-1,d(48));
        a.label("LFM3 Audio spricht kurze Texte bis 125 Zeichen offline. Für längere Texte übernimmt Piper. Pocket TTS bleibt verfügbar. Bei NVIDIA wird der Antworttext übertragen. Piper bleibt die Ersatzstimme.",13,dim);
        TextView picker=action("Piper · "+Voice.NAMES[a.tts.selected()]+"   ›",()->{});
        picker.setOnClickListener(v->chooseVoice(picker,prefs));
        a.page.addView(picker,-1,d(48));
        TextView tempo=a.label("Sprechtempo · "+prefs.getInt("speed",100)+" %",14,dim);
        SeekBar speed=new SeekBar(a);speed.setMin(75);speed.setMax(125);speed.setProgress(prefs.getInt("speed",100));a.page.addView(speed,-1,d(42));
        speed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int p,boolean user){if(user){tempo.setText("Sprechtempo · "+p+" %");prefs.edit().putInt("speed",p).apply();}}
        });
        TextView level=a.label("Stimmpegel · "+prefs.getInt("level",45)+" %",14,dim);
        SeekBar volume=new SeekBar(a);volume.setMin(5);volume.setMax(100);volume.setProgress(prefs.getInt("level",45));a.page.addView(volume,-1,d(44));
        volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int p,boolean user){if(user){level.setText("Stimmpegel · "+p+" %");prefs.edit().putInt("level",p).apply();}}
        });
        item("Stimme testen",()->{select(0);audio.setChecked(true);a.show("Ja, ich höre dich und kann dir antworten.");a.readAnswer(false);});
        item("Sprachtest ohne Mikrofon",()->{select(0);a.listen(true);});
        TextView check=action("Stimmen prüfen · lautlos",()->{});
        check.setOnClickListener(v->checkVoice(check,0,0));
        a.page.addView(check,-1,d(48));
        item("Sprachmodule prüfen · lautlos",()->diagnostics());
        Switch precise=new Switch(a);precise.setText("Genauere Erkennung · LFM3 oder Whisper");precise.setTextColor(ink);
        precise.setChecked(prefs.getBoolean("precise",true));precise.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean("precise",on).apply());
        a.page.addView(precise,-1,d(48));
        option("Antwortstil",14);
        a.ear=new Switch(a);a.ear.setText("Auf „Jarvis“ hören · auch bei Sperre");a.ear.setTextColor(ink);a.ear.setMinHeight(d(48));a.page.addView(a.ear);
        a.ear.setOnCheckedChangeListener((v,on)->a.enableWake(on));
        a.label("Sag „Jarvis“ und dann deine Frage. Nach dem Vibrieren hast du acht Sekunden Zeit. Erkennung lokal, Stopp über die Benachrichtigung. Erhöht den Akkuverbrauch.",14,dim);
        group("KI-MODELLE");a.cloudControls();item("NVIDIA-Zugang",a::settings);a.providers.ui(this);
        Switch review=new Switch(a);
        review.setText("Komplexe Antworten nachprüfen");review.setTextColor(ink);
        review.setChecked(a.getPreferences(0).getBoolean("review",false));
        review.setOnCheckedChangeListener((v,on)->a.getPreferences(0).edit().putBoolean("review",on).apply());
        a.page.addView(review,-1,d(48));
        a.label("Das gleiche Modell prüft seinen Entwurf einmal. Dauert länger und kann in der Cloud einen weiteren API-Aufruf kosten.",14,dim);
        group("WETTER");
        a.nearby=new Switch(a);a.nearby.setText("Ungefähren Standort nutzen");a.nearby.setTextColor(ink);
        a.nearby.setChecked(a.checkSelfPermission(Weather.PERM)==0&&a.getPreferences(0).getBoolean("nearby",false));
        a.nearby.setOnCheckedChangeListener((v,on)->{
            a.getPreferences(0).edit().putBoolean("askedLocation",true).apply();
            if(on&&a.checkSelfPermission(Weather.PERM)!=0){a.requestPermissions(new String[]{Weather.PERM},11);return;}
            a.getPreferences(0).edit().putBoolean("nearby",on).apply();
        });a.page.addView(a.nearby,-1,d(48));
        a.label("Nur bei Wetterfragen ohne Ortsnamen in der geöffneten App. Gerundete Koordinaten gehen an Open-Meteo. Ohne Standort gilt Berlin.",14,dim);
        group("INTERNET");a.online=new Switch(a);a.online.setText("Websuche erlauben");a.online.setTextColor(ink);a.online.setMinHeight(d(42));
        a.online.setChecked(a.getPreferences(0).getBoolean("web",true));a.page.addView(a.online);
        a.online.setOnCheckedChangeListener((v,on)->{a.getPreferences(0).edit().putBoolean("web",on).apply();if(!on)a.cancel();});
        a.label("Öffentliche Suchbegriffe gehen an Suchanbieter. Recherchen werden lokal gespeichert.",14,dim);
        option("USB-Internet über VPN erlauben",12);option("Nur WLAN nutzen",13);
        group("ANDROID");option("Startbildschirm auswählen",8);option("Bedienungshilfen",4);option("Root prüfen",5);
        a.label("Miro und Dii · OpenVoiceOS · CC BY-NC-SA 4.0",12,dim);
        select(0);updateSound();Kids.layout(a,this);
    }
    void diagnostics(){
        new android.app.AlertDialog.Builder(a).setTitle("Sprachmodule testen")
        .setMessage("Lokaler Test mit einer Wetterfrage und Pocket TTS. Bei aktiviertem NVIDIA-Zugang wird ein fester Beispielsatz an NVIDIA geschickt.")
        .setNegativeButton("Zurück",null).setPositiveButton("Test starten",(d,i)->{
            select(0);a.cancel();int token=++a.turn;a.thinking=true;a.show("Prüfe Whisper und Stimmen …");
            a.activeSearch=a.web.submit(()->{
                StringBuilder out=new StringBuilder("Whisper · ");
                try{out.append(Dictation.test(a));}catch(Exception e){out.append("Fehler");}
                for(int j=1;j<=2;j++){
                    if(j==2&&!Thread.currentThread().isInterrupted()&&!Kids.active(a)){
                        try{out.append("\nNVIDIA-Katalog · ").append(a.tts.remote.catalog());}
                        catch(Exception e){out.append(e instanceof Nvidia.Problem?e.getMessage():e.getClass().getSimpleName());}
                        String progress=out.toString();
                        a.runOnUiThread(()->{if(token==a.turn&&!a.isDestroyed())a.show(progress+"\nErzeuge Stimme …");});
                    }
                    if(Thread.currentThread().isInterrupted()||Kids.active(a))return;
                    out.append("\n").append(CloudSpeech.NAMES[j]).append(" · ");
                    try{long start=System.currentTimeMillis();CloudSpeech.Clip clip=a.tts.remote.synth(j,"Hallo, ich bin Jarvis.");
                        out.append(clip.samples.length).append(" Samples in ").append(System.currentTimeMillis()-start).append(" ms");}
                    catch(Exception e){out.append(e instanceof Nvidia.Problem?e.getMessage():e.getClass().getSimpleName());}
                }
                a.runOnUiThread(()->{if(token==a.turn&&!a.isDestroyed()){a.thinking=false;a.show(out.toString());}});
            });
        }).show();
    }

    void chooseVoice(TextView picker,SharedPreferences prefs){
        int[] next={a.tts.selected()};
        android.app.AlertDialog dlg=new android.app.AlertDialog.Builder(a)
            .setTitle("Deutsche Offline-Stimme")
            .setSingleChoiceItems(Voice.NAMES,next[0],(dialog,i)->{
                a.tts.stop();next[0]=i;
                ((android.app.AlertDialog)dialog).getButton(-3).setText("Anhören");
            })
            .setNeutralButton("Anhören",null)
            .setNegativeButton("Zurück",null)
            .setPositiveButton("Speichern",(dialog,which)->{
                prefs.edit().putInt("speaker",next[0]).apply();
                picker.setText("Piper · "+Voice.NAMES[next[0]]+"   ›");
            }).create();
        dlg.setOnDismissListener(d->a.tts.stop());
        dlg.show();
        Button play=dlg.getButton(-3);
        play.setOnClickListener(v->{
            if(!play.getText().toString().equals("Anhören")){
                a.tts.stop();play.setText("Anhören");return;
            }
            play.setText("Stopp");
            a.tts.render(Voice.SAMPLE,false,next[0],true,msg->a.runOnUiThread(()->{
                if(!dlg.isShowing()||msg.equals("Jarvis spricht"))return;
                play.setText("Anhören");
                if(!msg.equals("Bereit"))Toast.makeText(a,msg,Toast.LENGTH_SHORT).show();
            }));
        });
    }
    void checkVoice(TextView button,int i,int ok){
        if(a.isDestroyed()||a.isFinishing())return;
        if(i==Voice.NAMES.length){
            button.setText(ok+" von "+i+" Stimmen geprüft · erneut");
            return;
        }
        button.setText("Prüfe "+Voice.NAMES[i]+" …");
        a.tts.render("Guten Morgen.",true,i,true,msg->a.runOnUiThread(()->{
            boolean pass=msg.startsWith("Sprachtest bestanden");
            android.util.Log.i("JarvisCheck","voice="+i+" ok="+pass);
            checkVoice(button,i+1,ok+(pass?1:0));
        }));
    }
}
