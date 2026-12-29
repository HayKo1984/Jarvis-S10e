package de.jarvis.lernmodus;

import android.app.*;
import android.content.*;
import android.os.*;
import android.text.TextUtils;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.*;
import android.widget.*;

final class Learning {
    static final AtomicBoolean running=new AtomicBoolean();
    static final String[] START={"spracherkennung","sprachsynthese","maschinelles lernen","neuronales netz","computerlinguistik","künstliche intelligenz","akustik","mikrofon","wettervorhersage","meteorologie","satellitennavigation","gps","wlan","bluetooth","android (betriebssystem)"};
    static SharedPreferences config(Context c){return c.getSharedPreferences("Main",0);}
    static SharedPreferences state(Context c){return c.getSharedPreferences("learning",0);}
    static boolean enabled(Context c){return config(c).getBoolean("learn_on",!config(c).getString("topic","").isEmpty());}
    static boolean safe(String q){
        return q.length()>=3&&q.length()<=88&&q.matches("[a-zäöüß -]+")&&!Knowledge.dynamic(q)&&!Weather.matches(q)
            && !Research.sensitive(q)&&!Routing.secret(q)&&!q.matches(".*\\b(mir|uns|meine|dein[a-z]*|wohnort|standort|familie|kind|sohn|tochter|arzt|nummer|straße|adresse|arbeitgeber|chat|patient|geheimnis|passwort|vertraulich|schule|datei|nachricht|termine|öffne|starte|lösche|schicke|kaufe|lokal|offline|nvidia|pc|windows)\\b.*");
    }
    static String concept(String raw){
        return Knowledge.key(raw).replaceFirst("^(?:was (?:genau )?(?:ist|sind|bedeutet)|erklär(?:e)?(?: mir)?|definiere|definition von|was versteht man unter|was heißt) (?:eigentlich )?","")
            .replaceFirst("^(?:ein|eine|der|das|die) ","").replaceFirst(" (?:bitte|kurz|einfach erklärt)$","").trim();
    }
    // Only general definitions share a key. Never merge unrelated questions by keyword overlap.
    static Knowledge.Note lookup(Knowledge db,String query){
        Knowledge.Note exact=db.get(query);
        if(exact!=null)return exact;
        String subject=concept(query);
        if(subject.length()<3||subject.matches("^(wie|wann|wo|wer|warum|woher|wieso|welche.*|ist|sind|was)\\b.*"))return null;
        Knowledge.Note best=null;
        for(Knowledge.Note n:db.list()){
            if(!concept(n.q).equals(subject))continue;
            if(best==null||!n.edit.isEmpty()&&best.edit.isEmpty())best=n;
        }
        return best;
    }
    // Record only short public definition requests that already entered web search.
    static synchronized void missed(Context c,String raw){
        if(!enabled(c)||Kids.active(c)||!config(c).getBoolean("web",true))return;
        String q=Knowledge.key(raw),term=concept(q);
        if(!safe(q)||!safe(term)||term.split(" ").length>4||!q.matches("^(was ist|was sind|was bedeutet|definiere|erkläre|was heißt) .+"))return;
        SharedPreferences p=state(c);
        if(p.getBoolean("skip:"+term,false))return;
        String key="gap:"+term;
        if(!p.contains(key)&&gaps(c).size()>=24)return;
        p.edit().putInt(key,Math.min(99,p.getInt(key,0)+1)).apply();
    }
    static List<String> gaps(Context c){
        SharedPreferences p=state(c);List<String> names=new ArrayList<>();
        for(String key:p.getAll().keySet())if(key.startsWith("gap:"))names.add(key.substring(4));
        names.sort(Comparator.<String>comparingInt(s->p.getInt("gap:"+s,0)).reversed().thenComparing(String::compareTo));
        return names;
    }
    static void resolved(Context c,String q){
        String term=concept(q);state(c).edit().remove("gap:"+term).remove("flag:"+term).remove("retry:"+term).apply();
    }
    static void ignore(Context c,String q){
        String term=concept(q);resolved(c,q);
        if(safe(term))state(c).edit().putBoolean("skip:"+term,true).apply();
        if(concept(config(c).getString("topic","")).equals(term))config(c).edit().remove("topic").apply();
        state(c).edit().remove("last").remove("history").apply();
        config(c).edit().remove("report").apply();
    }
    static String shortcut(Context c){
        SharedPreferences p=c.getSharedPreferences("workflows",0);
        int best=0,n=1;
        for(int i=1;i<=63;i++)if(Integer.bitCount(i)>1&&p.getInt("ok:"+i,0)>n){best=i;n=p.getInt("ok:"+i,0);}
        if(best==0)return "";
        List<String> names=new ArrayList<>();
        for(int i=0;i<6;i++)if((best&(1<<i))!=0)names.add(Workflows.TASKS.get(i));
        state(c).edit().putInt("shortcut",best).apply();
        return "„Mein Kurzcheck“ ruft "+String.join(", ",names)+" ab ("+n+" erfolgreiche Läufe).";
    }
    static LinkedHashMap<String,String> plan(Context c,Knowledge db,long now){
        LinkedHashMap<String,String> tasks=new LinkedHashMap<>();
        SharedPreferences p=state(c);
        for(String q:gaps(c)){
            Knowledge.Note note=lookup(db,q);
            if(note!=null&&!flagged(c,note)&&(!note.edit.isEmpty()||!note.expired(now))){resolved(c,q);continue;}
            if(safe(q)&&p.getLong("retry:"+q,0)<=now)tasks.put(q,"Offene Frage");
        }
        String topic=config(c).getString("topic","");
        if(!topic.isEmpty()&&!Research.sensitive(topic)&&!Routing.secret(topic)&&!Knowledge.dynamic(topic))
            tasks.putIfAbsent(topic,"Dein Thema");
        String follow=Studio.research(c,db,now);
        if(!follow.isEmpty())tasks.putIfAbsent(follow,"Anschlussfrage");
        String suggested=p.getString("suggestion","");
        if(safe(suggested)&&!suggested.isEmpty()&&c.getSharedPreferences("providers",0).getBoolean("tutor",false)&&lookup(db,suggested)==null&&!p.getBoolean("skip:"+suggested,false))
            tasks.putIfAbsent(suggested,"Vorschlag von "+p.getString("mentor","KI"));
        else if(!suggested.isEmpty())p.edit().remove("suggestion").remove("mentor").apply();
        List<Knowledge.Note> notes=db.list();
        for(Knowledge.Note n:notes)if(n.edit.isEmpty()&&safe(n.q)&&Lesson.weak(n.q,n.text))
            tasks.putIfAbsent(n.q,"Antwort nachbessern");
        notes.sort(Comparator.<Knowledge.Note>comparingInt(n->n.uses).reversed());
        for(Knowledge.Note n:notes)if(n.uses>0&&n.expired(now)&&n.edit.isEmpty()&&safe(n.q)&&
             (n.q.startsWith("was ist ")||Arrays.asList(START).contains(n.q)))tasks.putIfAbsent(n.q,"Wiederholt genutzt");
        // Follow related concepts only from a bounded public vocabulary.
        for(Knowledge.Note n:notes)if(n.edit.isEmpty()&&n.uses>0)
            for(String term:START)if(n.text.toLowerCase(Locale.GERMAN).contains(term))tasks.putIfAbsent(term,"Anschlussfrage");
        for(String term:START)tasks.putIfAbsent(term,"Grundwissen");
        for(String term:new String[]{"astronomie","sonnensystem","physik","elektrizität","optik","chemie","geologie","ozeanografie","ökologie","botanik","zoologie","evolution","geografie","archäologie","geschichte","philosophie","literatur","musiktheorie","kunstgeschichte","architektur","mathematik","geometrie","statistik","informatik","robotik","mechanik","energietechnik","photovoltaik","windenergie","batterietechnik","verkehrstechnik","raumfahrt","pädagogik","sprachwissenschaft","psychologie","wirtschaft","landwirtschaft","fotografie","kartografie","zeitmessung"})tasks.putIfAbsent(term,"Grundwissen");
        tasks.entrySet().removeIf(e->{
            String term=e.getKey();
            Knowledge.Note n=lookup(db,term);
            if(p.getBoolean("skip:"+concept(term),false)||p.getLong("retry:"+term,0)>now)return true;
            if(n==null)return false;
            if(!n.edit.isEmpty())return true;
            if(flagged(c,n))return false;
            if(e.getValue().equals("Dein Thema"))return now-n.saved<20*3600000L;
            return !n.expired(now)||(e.getValue().equals("Grundwissen")&&n.uses==0);
        });
        return tasks;
    }
    static boolean allowed(Context c,boolean manual,BooleanSupplier stop){
        PowerManager power=c.getSystemService(PowerManager.class);
        return enabled(c)&&!Kids.active(c)&&!stop.getAsBoolean()&&!Thread.currentThread().isInterrupted()
            &&(manual||Study.automatic(c))&&power.getCurrentThermalStatus()<2;
    }
    static String link(String url,String label){
        return "<a href='"+TextUtils.htmlEncode(url)+"'>"+TextUtils.htmlEncode(label)+"</a>";
    }
    static String today(Context c){
        String date=new SimpleDateFormat("dd.MM.yyyy",Locale.GERMANY).format(new Date());
        Set<String> learned=new LinkedHashSet<>(),refreshed=new LinkedHashSet<>();
        for(String report:state(c).getString("history","").split("\n\n")){
            if(!report.startsWith(date))continue;
            for(String line:report.split("\n")){
                if(!line.startsWith("Neu · ")&&!line.startsWith("Aktualisiert · "))continue;
                int end=line.lastIndexOf(" (");
                if(end>0)(line.startsWith("Neu")?learned:refreshed).add(line.substring(line.indexOf("· ")+2,end));
            }
        }
        refreshed.removeAll(learned);
        String message=learned.isEmpty()?"Heute kam noch kein neues Thema dazu.":
            "Heute habe ich etwas über "+titles(learned)+" gelernt.";
        if(!refreshed.isEmpty())message+=" Aktualisiert habe ich "+titles(refreshed)+".";
        return message;
    }
    static String titles(Set<String> names){
        List<String> list=new ArrayList<>();
        for(String name:names)if(!name.isEmpty())list.add(Lesson.title(name));
        if(list.size()<2)return String.join("",list);
        String last=list.remove(list.size()-1);
        return String.join(", ",list)+" und "+last;
    }
    static Research.Hit exact(Context c,String term){
        if(!term.matches("[a-zäöüß() -]{3,88}")||!config(c).getBoolean("web",true)||Kids.active(c))return null;
        try{
            String id=android.net.Uri.encode(Lesson.title(term).replace(' ','_'));
            String url="https://de.wikipedia.org/api/rest_v1/page/summary/"+id;
            org.json.JSONObject article=new org.json.JSONObject(WebSearch.fetch(new Nvidia(c).network(),url));
            if(!"standard".equals(article.optString("type"))||!term.equalsIgnoreCase(article.optString("title")))return null;
            String line=Lesson.definition(term,article.optString("extract"));
            if(line.isEmpty())return null;
            Research.Hit h=new Research.Hit(line);
            h.title=article.optString("title");h.url="https://de.wikipedia.org/wiki/"+id;
            return h;
        }catch(Exception e){return null;}
    }
    static void flag(Main a,Knowledge.Note n){
        String q=concept(n.q);
        if(!enabled(a)||!n.edit.isEmpty()||!safe(q)||!safe(n.q)||q.split(" ").length>4){
            a.show("Bitte nutze bei diesem Eintrag die lokale Korrektur.");return;
        }
        state(a).edit().putBoolean("flag:"+q,true).putInt("gap:"+q,1).remove("retry:"+q).remove("skip:"+q).apply();
        a.show("Zur Nachprüfung vorgemerkt. Die alte Antwort bleibt bis dahin ausgeblendet.");
    }
    static boolean flagged(Context c,Knowledge.Note n){
        return n.edit.isEmpty()&&(state(c).getBoolean("flag:"+concept(n.q),false)||Lesson.weak(concept(n.q),n.text));
    }
    static String run(Context c,boolean manual,BooleanSupplier stop,Consumer<String> progress){
        if(!running.compareAndSet(false,true))return "Ein Lernlauf ist bereits aktiv.";
        try(Knowledge db=new Knowledge(c);Rules rules=new Rules(c)){
            if(!allowed(c,manual,stop))return "Lernlauf pausiert. Prüfe Kindermodus, Temperatur und Freigabe.";
            SharedPreferences p=state(c),cfg=config(c);
            long now=System.currentTimeMillis();int saved=0,attempts=0;
            List<String> lines=new ArrayList<>();
            SharedPreferences lab=Growth.p(c);
            if(LocalModels.enabled(c)){
                Campus.weekly(c);
                String reviewed=Studio.review(lab,now);if(!reviewed.isEmpty())lines.add(reviewed);
                int encoder=Recall.preferred(c);
                if(!manual&&encoder>=0&&lab.getBoolean("headOn",true)&&lab.getInt("headDay",-1)!=Growth.day()){
                    progress.accept("Fachwahl trainieren");
                    try{lines.add(Practice.train(c,encoder,()->!allowed(c,false,stop)));}
                    catch(Exception failure){if(allowed(c,false,stop)){lab.edit().putInt("headDay",Growth.day()).apply();lines.add("Fachtraining heute nicht möglich.");}}
                }
                if(!manual&&lab.getBoolean("mobileFit",true)&&lab.getInt("mobileDay",-1)!=Growth.day()&&lab.getBoolean("validatedV1",false)
                   &&c.getSystemService(BatteryManager.class).isCharging()&&allowed(c,false,stop)){
                    progress.accept("Webcheck auf dem S10e anpassen");
                    try{lines.add(MobileFit.run(c,()->!allowed(c,false,stop)||!c.getSystemService(BatteryManager.class).isCharging()));}
                    catch(Exception failure){if(allowed(c,false,stop)){lab.edit().putInt("mobileDay",Growth.day()).apply();lines.add("Webcheck bleibt unverändert.");}}
                }
                if(lab.getBoolean("dreamOn",true))lines.add("Abgleich · "+Growth.dream(db,lab));
                if(lab.getBoolean("forge",true)){
                    if(!manual&&Faculty.active(c)&&Growth.sum(lab,"coderAttempts",1)<2&&allowed(c,false,stop)){
                        try{
                            String proposal=Faculty.coder(c,()->!allowed(c,false,stop));
                            if(!proposal.isEmpty())lines.add(proposal);
                        }catch(Exception e){if(allowed(c,false,stop))lines.add("Formelvorschlag nicht auswertbar.");}
                    }
                    String experiment=Forge.cycle(lab,now);
                    if(!experiment.isEmpty()){lines.add(experiment);progress.accept(experiment);}
                }
                if(!manual&&lab.getBoolean("probes",true)&&allowed(c,false,stop)){
                    String probe=Faculty.probe(c,lab,()->!allowed(c,false,stop));
                    if(!probe.isEmpty()){lines.add(probe);if(!probe.contains("nicht auswertbar"))progress.accept(probe);}
                }
            }
            if(!allowed(c,manual,stop))return "Lauf unterbrochen.";
            int activated=rules.review();
            if(activated>0)lines.add(activated+" eigene Befehle getestet und aktiviert.");
            String shortcut=shortcut(c);if(!shortcut.isEmpty())lines.add(shortcut);

            boolean online=cfg.getBoolean("web",true)&&Workshop.allowed(c,c.getSystemService(android.net.ConnectivityManager.class).getNetworkCapabilities(c.getSystemService(android.net.ConnectivityManager.class).getActiveNetwork()));
            if(!manual&&Teaching.enabled(c)&&allowed(c,false,stop)){
                lines.add(Faculty.school(c,stop,progress));
            }else if(online&&p.getString("suggestion","").isEmpty()&&allowed(c,manual,stop))
                Providers.tutor(c,db,lines,progress,()->!allowed(c,manual,stop)||!cfg.getBoolean("web",true));
            LinkedHashMap<String,String> planned=plan(c,db,now);
            if(!online)lines.add("Offline · Recherche wartet auf WLAN und Webfreigabe.");
            else for(Map.Entry<String,String> task:planned.entrySet()){
                if(attempts>=3||saved>=2||!allowed(c,manual,stop)||!cfg.getBoolean("web",true))break;
                String q=task.getKey();attempts++;
                if(q.equals(p.getString("suggestion","")))p.edit().remove("suggestion").remove("mentor").apply();
                progress.accept("Lerne · "+q+" ("+attempts+"/3)");
                String subject=concept(q);
                Research.Hit hit=exact(c,subject);
                if(hit==null&&!task.getValue().startsWith("Vorschlag von")&&allowed(c,manual,stop)&&cfg.getBoolean("web",true))hit=Research.find(c,q);
                if(hit==null){lines.add(q+" · keine passende Definition, verworfen.");continue;}
                if(!allowed(c,manual,stop)||!cfg.getBoolean("web",true))break;
                if(task.getValue().equals("Dein Thema")&&!q.equals(cfg.getString("topic","")))continue;
                if(p.getBoolean("skip:"+concept(q),false))continue;
                if(task.getValue().equals("Offene Frage")&&!p.contains("gap:"+q))continue;
                String answer="",links="";
                if(hit.url!=null){
                    String original=hit.spoken!=null?hit.spoken:hit.answer;
                    String plain=original.replaceFirst("^Wikipedia zu .*?: „","").replaceFirst("“$","");
                    String line=Lesson.definition(subject,plain);
                    if(!line.isEmpty()||task.getValue().equals("Dein Thema")){
                        answer=line.isEmpty()?original:line;
                        links=link(hit.url,hit.url.contains("grokipedia")?"Grokipedia":"Wikipedia");
                        if(hit.secondary!=null)links+="　"+link(hit.secondary,"Wikipedia");
                    }
                }
                if(answer.isEmpty()&&!hit.pages.isEmpty()&&Pages.difference(hit.pages.values()).isEmpty()){
                    for(Map.Entry<WebSearch.Item,String> page:hit.pages.entrySet()){
                        String snippet=Lesson.definition(subject,page.getValue());
                        if(snippet.isEmpty())continue;
                        answer="Ungeprüfter Webauszug · "+snippet;
                        links=link(page.getKey().url,page.getKey().host);break;
                    }
                }
                Knowledge.Note existing=lookup(db,q);
                if(existing!=null&&!existing.edit.isEmpty())continue;
                if(answer.isEmpty()||links.isEmpty()||(existing!=null&&p.getBoolean("flag:"+subject,false)&&answer.equals(existing.text))){
                    p.edit().putLong("retry:"+q,now+Knowledge.DAY).apply();
                    lines.add(q+" · keine passende Quelle, später erneut.");continue;
                }
                String key=existing==null?q:existing.q;
                db.save(key,answer,links);
                Knowledge.Note check=lookup(db,q);
                if(check==null||check.saved<now||!check.text.equals(answer)||!check.edit.isEmpty())continue;
                Knowledge.Note test=lookup(db,"was ist "+subject);
                boolean definition=test!=null&&test.q.equals(check.q)&&test.text.equals(answer);
                saved++;resolved(c,q);
                p.edit().putString("last",key).apply();
                lines.add((existing==null?"Neu":"Aktualisiert")+" · "+q+" ("+task.getValue()+")"+(definition?" · Abruf getestet":""));
            }
            if(!allowed(c,manual,stop))return "Lauf unterbrochen.";
            List<String> pending=gaps(c);
            String report=new SimpleDateFormat("dd.MM.yyyy · HH:mm",Locale.GERMANY).format(new Date())+
                "\n"+saved+(saved==1?" Eintrag":" Einträge")+" gespeichert · "+pending.size()+(pending.size()==1?" offene Frage\n":" offene Fragen\n")+
                (lines.isEmpty()?"Kein neues Thema fällig.":String.join("\n",lines));
            String history=report+"\n\n"+p.getString("history","").replace("1 Einträge gespeichert","1 Eintrag gespeichert");
            p.edit().putString("history",history.substring(0,Math.min(4000,history.length()))).putLong("ran",now).putBoolean("updated",saved>0||activated>0).apply();
            cfg.edit().putString("report",report).apply();
            Growth.count(c,"runs",1);Growth.count(c,"notes",saved);
            Growth.count(c,"seconds",(int)Math.max(0,(System.currentTimeMillis()-now)/1000));
            lab.edit().putString("last",report.split("\n")[0]+" · "+saved+" Wissenseinträge\n"+lines.stream().filter(v->!v.startsWith("Abgleich")).findFirst().orElse("Gedächtnis geprüft")).apply();
            return report;
        }catch(Exception e){
            android.util.Log.w("JarvisStudy",e.getClass().getSimpleName());
            return "Lernlauf unterbrochen · "+e.getClass().getSimpleName();
        }finally{running.set(false);}
    }
    static void now(Main a){
        if(a.thinking||a.busy||Kids.active(a))return;
        if(!enabled(a)){a.show("Aktiviere zuerst das automatische Lernen im Gedächtnis.");return;}
        a.dashboard.select(0);a.tts.stop();a.thinking=true;int ticket=++a.turn;a.show("Prüfe Wissenslücken …");
        a.activeSearch=a.web.submit(()->{
            String report=run(a,true,()->ticket!=a.turn,msg->a.runOnUiThread(()->{
                if(ticket==a.turn&&!a.isDestroyed())a.show(msg);
            }));
            a.runOnUiThread(()->{
                if(ticket!=a.turn||a.isDestroyed()||Kids.active(a))return;
                a.thinking=false;a.show(report);a.dashboard.learnStatus();
            });
        });
    }
    static void queue(Main a){
        List<String> list=gaps(a);
        if(list.isEmpty()){Toast.makeText(a,"Keine offenen Fragen.",Toast.LENGTH_SHORT).show();return;}
        new AlertDialog.Builder(a).setTitle("Offene Fragen").setItems(list.toArray(new String[0]),(d,i)->{
            String q=list.get(i);
            new AlertDialog.Builder(a).setTitle(q).setMessage("Fehlgeschlagene Suchen: "+state(a).getInt("gap:"+q,0))
              .setPositiveButton("Vergessen",(x,y)->{resolved(a,q);a.dashboard.learnStatus();}).setNegativeButton("Zurück",null).show();
        }).show();
    }
}


