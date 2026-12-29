package de.jarvis.lernmodus;
import android.content.*;
import android.app.AlertDialog;
import java.util.*;

final class Academy {
    static final String[][] rows=Curriculum.ROWS;
    static final String[] styles={"","Prüfe zuerst ein Gegenbeispiel.","Vergleiche jede Möglichkeit mit den genannten Bedingungen.","Trenne Fakten, Annahmen und fehlende Angaben."};
    static SharedPreferences common(Context c){return c.getSharedPreferences("academy",0);}
    static SharedPreferences prefs(Context c){
        return Faculty.book(c,LocalModels.primary(c));
    }
    static String report(Context c){int id=LocalModels.primary(c);return id==4?"academyReport":id==0?"academyReportLfm3":"academyReportStudent"+id;}
    static int next(SharedPreferences p){
        int plan=Council.pending(p);
        return plan>=0?plan:rotation(p);
    }
    static int rotation(SharedPreferences p){
        int due=Diary.due(p);
        if(due>=0)return due;
        int winner=0,best=Integer.MAX_VALUE;
        for(int i=0;i<rows.length;i++){
            int rank=5*p.getInt("runs"+i,0)+p.getInt("score"+i,0);
            if(rank<best){best=rank;winner=i;}
        }
        return winner;
    }
    static String method(int i,int id){return id==0?"":rows[i][2]+" "+styles[id];}
    static boolean retryLocally(int runs,int score,boolean learned){
        return runs%2==1&&score<3&&!learned;
    }
    static int scheduled(SharedPreferences p){
        int i=next(p);
        return retryLocally(p.getInt("runs"+i,0),p.getInt("score"+i,0),
            p.contains("example"+i)||p.getInt("method"+i,0)>0)?Teaching.WORKSHOP+i:i;
    }
    static String hint(Context c,String text){return hint(c,text,LocalModels.primary(c));}
    static String hint(Context c,String text,int model){
        if(Kids.active(c))return "";
        SharedPreferences p=Faculty.book(c,model);
        if(!common(c).getBoolean("apply",true))return "";
        String s=text.toLowerCase(Locale.GERMAN);
        for(int i=0;i<rows.length;i++){
            int id=p.getInt("method"+i,0);
            if(id>0)for(String w:rows[i][1].split("[|]"))if(s.contains(w))return method(i,id);
        }
        return "";
    }
    static String exampleFor(Context c,String text){return exampleFor(c,text,LocalModels.primary(c));}
    static String exampleFor(Context c,String text,int model){
        if(Kids.active(c))return "";
        SharedPreferences p=Faculty.book(c,model);
        if(!common(c).getBoolean("apply",true))return "";
        String s=text.toLowerCase(Locale.GERMAN);
        for(int i=0;i<rows.length;i++){
            String data=p.getString("example"+i,"");
            if(!data.isEmpty())for(String w:rows[i][1].split("[|]"))if(s.contains(w))return data;
        }
        return "";
    }
    static boolean accept(int before,int after){
        return Integer.bitCount(after)>=3&&before!=after&&(before&after)==before;
    }
    static void meter(SharedPreferences p,int k,int tokens){
        SharedPreferences.Editor e=p.edit().putInt("calls"+k,p.getInt("calls"+k,0)+1);
        if(tokens>=0)e.putLong("tokens"+k,p.getLong("tokens"+k,0)+tokens);
        else e.putInt("missing"+k,p.getInt("missing"+k,0)+1);
        e.apply();
    }
    static String usage(SharedPreferences p){
        StringBuilder b=new StringBuilder("Nur Akademie · Anfrageversuche und gemeldete Token, keine Kostenabrechnung.\n");
        for(int i=0;i<3;i++){
            int calls=p.getInt("calls"+i,0),missing=p.getInt("missing"+i,0);
            b.append("\n").append(Providers.NAMES[i]).append(" · ").append(calls).append(calls==1?" Versuch":" Versuche");
            if(calls>missing)b.append(" · ").append(p.getLong("tokens"+i,0)).append(" Token");
            if(missing>0)b.append(" · ").append(missing).append(" ohne Angabe");
            b.append("\nEmpfehlungen übernommen · ").append(p.getInt("won"+i,0)).append("/").append(p.getInt("judged"+i,0)).append(" geprüft\n");
        }
        return b.toString();
    }
    static String allUsage(Context c){
        StringBuilder text=new StringBuilder();
        for(int id:Faculty.ORDER){
            SharedPreferences p=Faculty.book(c,id);
            if(p.contains("calls0")||p.contains("calls1")||p.contains("calls2"))
                text.append(LocalModels.NAME[id]).append("\n").append(usage(p)).append("\n");
        }
        return text.length()==0?"Noch keine Anfragen erfasst.":text.toString();
    }
    static void menu(Main a){
        if(Kids.active(a))return;
        SharedPreferences p=prefs(a);int target=next(p);
        SharedPreferences controls=common(a);
        List<String> labels=new ArrayList<>(Arrays.asList("Jetzt üben · "+rows[target][0],"KI-Gespräche","API-Verbrauch","Automatisch im Wechsel · "+(controls.getBoolean("daily",true)?"an":"aus"),"Strategien im lokalen Modell · "+(controls.getBoolean("apply",true)?"an":"aus")));
        labels.add(1,"Lehrerzimmer · NVIDIA");
        labels.add(2,"Direktion · Lernplan und Zeugnis");
        labels.add(3,"Lerntagebuch");
        labels.add(4,"Eigene Lernziele · freie Aufgaben");
        labels.add(5,"Arbeitsgedächtnis · Werkzeugtest");labels.add(6,"Kontrollregeln · Zeit, Kosten und Kapazität");labels.add(7,"Rechenwege lernen · kombinieren und prüfen");labels.add(8,"Selbstprüfung · Lernbedarf erkennen");
        for(int i=0;i<rows.length;i++){
            String score=p.contains("score"+i)?p.getInt("textFirst"+i,p.getInt("first"+i,0))+" → "+p.getInt("score"+i,0)+"/4":"offen";
            labels.add(rows[i][0]+" · "+score);
        }
        new AlertDialog.Builder(a).setTitle("Akademie · "+LocalModels.NAME[LocalModels.primary(a)]).setItems(labels.toArray(new String[0]),(d,n)->{
            if(n==1){Director.menu(a);return;}
            if(n==2){Council.menu(a);return;}
            if(n==3){Diary.menu(a);return;}
            if(n==4){FreeTask.menu(a);return;}
            if(n==5){OrderMemory.menu(a);return;}
            if(n==6){PlanLesson.menu(a);return;} if(n==7){StrategyLesson.menu(a);return;} if(n==8){Reflection.menu(a);return;} if(n>8)n-=8;
            if(n==0)Teaching.start(a,target);
            else if(n==1)Teaching.logs(a);
            else if(n==2)new AlertDialog.Builder(a).setTitle("API-Verbrauch").setMessage(allUsage(a)).setPositiveButton("Zurück",(x,y)->menu(a)).show();
            else if(n<=4){String key=n==3?"daily":"apply";controls.edit().putBoolean(key,!controls.getBoolean(key,true)).apply();menu(a);}
            else details(a,n-5);
        }).setNegativeButton("Schließen",null).show();
    }
    static void details(Main a,int i){
        SharedPreferences p=prefs(a);int id=p.getInt("method"+i,0);
        String info="Beispiel · "+rows[i][3].split("[|]")[0]+"\n\nVier feste Auswahlfälle mit ausgeschriebenen Antworten. Ein Punkt nur bei richtiger Wahl in beiden Reihenfolgen. Übernahme ab drei Punkten bei Verbesserung gegenüber der Kontrolle und der bisherigen Methode ohne verlorene Fälle.\n\n"+
            (p.contains("example"+i)?"Geprüfte Methode · "+p.getString("example"+i,"")+"\n"+p.getString("solution"+i,""):id==0?"Noch keine Strategie übernommen.":"Gespeicherte Strategie · "+method(i,id))+"\n\n"+p.getString("history"+i,"Noch keine Prüfung.");
        info="Lernwerkstatt · lokal mit Beispiel und zweitem Versuch."+(rows[i][0].equals("Problemlösung")?" Zusätzlich vier Transferfälle. Mindestens drei müssen gelingen, ohne bisherige Treffer zu verlieren.":"")+"\n\n"+info;
        new AlertDialog.Builder(a).setTitle(rows[i][0]).setMessage(info).setPositiveButton("Jetzt üben",(d,n)->Teaching.start(a,i))
          .setNeutralButton("Gastlehrer",(d,n)->Teaching.start(a,i,true))
          .setNegativeButton("Lernwerkstatt",(d,n)->Teaching.start(a,Teaching.WORKSHOP+i)).show();
    }
}

final class Director {
    static final String[] ID={Nvidia.DEFAULT,"nvidia/nemotron-3-ultra-550b-a55b",
        "nvidia/nemotron-3.5-lightning-30b-a3b","nvidia/nemotron-3-nano-omni-30b-a3b-reasoning",
        "moonshotai/kimi-k3.1-pro","z-ai/glm-5.3-flash","poolside/laguna-xs-2.1","minimaxai/minimax-m3.1-flash",
        "stepfun-ai/step-5-preview","nvidia/nemotron-3.5-bolt-e4b","thinkingmachines/inkling-2-small","thinkingmachines/inkling-2-mini"};
    static final String[] NAME={"Super VL","Ultra 550B","Lightning","Nano Omni","Kimi K3.1 Pro","GLM 5.3 Flash","Laguna XS","MiniMax M3.1","Step 5","Bolt E4B","Inkling Small","Inkling Mini"};
    static final int[] FIRST={1,10,8,1,11,3,7,4,8,5,0,3,7,4,2,6,6,9,10,5};
    static String key(int i,int j){return "teacher."+i+"."+ID[j];}
    static double rating(int wins,int tests,boolean first){
        return (1.0+wins)/(2.0+tests)+(first?0.08:0);
    }
    static int choose(Context c,int i){
        SharedPreferences cfg=Academy.common(c),p=Academy.prefs(c);
        int fixed=Arrays.asList(ID).indexOf(cfg.getString("fixedTeacher",""));
        if(fixed>=0)return fixed;
        int best=-1;double high=-1;
        for(int j=0;j<ID.length;j++){
            if(cfg.getLong("rest"+ID[j],0)>System.currentTimeMillis())continue;
            String k=key(i,j);
            double score=rating(p.getInt(k+"wins",0),p.getInt(k+"tests",0),FIRST[i]==j);
            if(score>high){best=j;high=score;}
        }
        return best;
    }
    static void status(SharedPreferences cfg,int j,String result,boolean ok){
        cfg.edit().putString("status"+ID[j],result).putLong("rest"+ID[j],ok?0:System.currentTimeMillis()+3600000L).apply();
    }
    static void menu(Main a){
        if(Kids.active(a))return;
        SharedPreferences cfg=Academy.common(a),p=Academy.prefs(a);
        String[] list=new String[ID.length+1];
        int i=Academy.next(p),next=choose(a,i);
        list[0]="Direktor · automatisch nach Fach und Erfolgen";
        for(int j=0;j<ID.length;j++){
            int wins=0,tests=0;
            for(int f=0;f<Academy.rows.length;f++){
                wins+=p.getInt(key(f,j)+"wins",0);tests+=p.getInt(key(f,j)+"tests",0);
            }
            list[j+1]=NAME[j]+" · "+wins+"/"+tests+" übernommen\n"+cfg.getString("status"+ID[j],"noch offen");
        }
        new AlertDialog.Builder(a).setTitle("NVIDIA · "+Academy.rows[i][0]+"\n"+(!a.providers.available(0)?"Zugang aus oder fehlt":next<0?"Pause":NAME[next]))
            .setSingleChoiceItems(list,1+Arrays.asList(ID).indexOf(cfg.getString("fixedTeacher","")),(d,n)->{
                cfg.edit().putString("fixedTeacher",n==0?"":ID[n-1]).apply();d.dismiss();menu(a);
            }).setNegativeButton("Zurück",(d,n)->Academy.menu(a))
            .setNeutralButton("Offene",(d,n)->test(a,true))
            .setPositiveButton("12 testen",(d,n)->test(a,false)).show();
    }
    static void test(Main a,boolean retry){
        if(a.thinking||a.busy||Kids.active(a)||!a.providers.available(0)||!Teaching.enabled(a)||Teaching.active.get()){
            android.widget.Toast.makeText(a,"Lernfreigaben und NVIDIA prüfen oder laufende Aufgabe abwarten.",1).show();return;
        }
        SharedPreferences cfg=Academy.common(a),p=Academy.prefs(a);
        a.dashboard.select(0);int ticket=++a.turn;a.thinking=true;a.usingCloud=true;
        a.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        a.activeSearch=a.web.submit(()->{
            StringBuilder log=new StringBuilder("Lehrerzimmer · NVIDIA");
            try{
                for(int j=0;j<ID.length;j++){
                    if(ticket!=a.turn||!Teaching.enabled(a)||!a.providers.available(0)||Thread.currentThread().isInterrupted())break;
                    if(retry&&"Merksatz gültig".equals(cfg.getString("status"+ID[j],"")))continue;
                    if(retry)cfg.edit().putBoolean("compact"+ID[j],true).apply();
                    String msg="Lehrertest "+(j+1)+"/12 · "+NAME[j]+"\n"+log;
                    a.runOnUiThread(()->{if(ticket==a.turn)a.show(msg);});
                    boolean ok=false,stop=false;String result;
                    try{
                        String reply=a.providers.ask(0,"Schreibe genau eine Zeile. Beginne mit IDEE| und ergänze einen deutschen Merksatz zur Fehlersuche unter 80 Zeichen ohne Sonderzeichen außer Punkt.",true,ID[j]);
                        ok=!Coaching.rule(reply).isEmpty();
                        result=ok?"Merksatz gültig":"Antwort ohne gültige Regel";
                    }catch(Exception e){
                        result=Providers.error(e);stop=result.contains("Limit")||result.contains("WLAN")||result.contains("abgelehnt");
                    }finally{Academy.meter(p,0,a.providers.reportedTokens);}
                    if(ticket!=a.turn||!Teaching.enabled(a))break;
                    if(!stop)status(cfg,j,result,ok);
                    log.append("\n").append(NAME[j]).append(" · ").append(result);
                    if(stop)break;
                }
            }finally{
                a.runOnUiThread(()->{if(ticket==a.turn&&!a.isDestroyed()){
                    a.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    a.thinking=false;a.usingCloud=false;if(!Kids.active(a))a.show(log.indexOf("\n")<0?"Keine offenen Tests.":log.toString());
                }});
            }
        });
    }
}

final class Council {
    static int pending(SharedPreferences p){
        int i=p.getInt("planIndex",-1);
        return i>=0&&i<Academy.rows.length&&p.getInt("planRound",-1)==p.getInt("runs"+i,0)
            &&p.getLong("planUntil",0)>System.currentTimeMillis()?i:-1;
    }
    static int[] shortlist(SharedPreferences p){
        List<Integer> ids=new ArrayList<>();
        ids.add(Academy.rotation(p));
        List<Integer> rest=new ArrayList<>();
        for(int i=0;i<Academy.rows.length;i++)if(i!=ids.get(0))rest.add(i);
        rest.sort(Comparator.comparingInt((Integer i)->p.getInt("score"+i,5))
            .thenComparingInt(i->p.getInt("runs"+i,0)));
        return new int[]{ids.get(0),rest.get(0),rest.get(1)};
    }
    static String line(SharedPreferences p,int i){
        int runs=p.getInt("runs"+i,0);
        return Academy.rows[i][0]+" · "+(p.contains("score"+i)?p.getInt("score"+i,0)+"/4":"offen")+" · "+runs+(runs==1?" Runde":" Runden");
    }
    static String summary(SharedPreferences p,SharedPreferences journal){
        int done=0,passed=0,methods=0,today=0;
        String date=Teaching.time("dd.MM.yyyy");
        for(int i=0;i<Academy.rows.length;i++){
            if(p.contains("score"+i))done++;
            if(p.getInt("score"+i,0)>=3)passed++;
            if(p.contains("example"+i)||p.getInt("method"+i,0)>0)methods++;
            for(String s:p.getString("history"+i,"").split("\n"))
                if(s.startsWith(date+" ")&&s.substring(date.length()).matches(" [0-9]{2}:[0-9]{2} · .*"))today++;
        }
        int i=Academy.next(p);
        String msg=date+" · "+today+(today==1?" Runde":" Runden")+" heute im Verlauf\n"+done+" von "+Academy.rows.length+" Fächern geprüft\n"+passed+" mit mindestens 3/4 · "+methods+" mit Methode\n\nNächstes Ziel\n"+line(p,i);
        if(pending(p)>=0)msg+="\nKonferenzplan für eine Runde · bis "+p.getString("planEnd","");
        else msg+=Diary.due(p)>=0?"\nWiederholung ist fällig.":"\nWenigste Runden, dann niedrigster Punktestand.";
        msg+="\n\nLernziele zur Auswahl";
        for(int j:shortlist(p))msg+="\n"+line(p,j);
        String last=p.getString("councilLast","Noch keine Konferenz.");
        if(last.contains("1 von 1 gültigen Stimmen")){
            String report=last.substring(last.indexOf("Konferenz · "));
            last=last.split(" · 1 von 1 gültigen Stimmen")[0]+" · Einzelempfehlung";
            for(Map.Entry<String,?> entry:journal.getAll().entrySet()){
                if(!entry.getKey().startsWith("session:"))continue;
                String log=String.valueOf(entry.getValue());
                if(!log.endsWith(report)||!log.contains(" · Lehrerkonferenz\n"))continue;
                String[] lines=log.split("\n");
                for(int n=1;n<lines.length;n++)if(lines[n].matches("[123]\\|[^|]{8,180}")){
                    last+="\n"+lines[n-1]+"\n"+lines[n].substring(2);break;
                }
                break;
            }
        }
        return msg+"\n\n"+last+"\n\nKonferenz lädt je ein freigegebenes Modell von NVIDIA, Gemini und Z.ai ein. Nur Fachnamen und Lernzahlen werden übertragen.";
    }
    static void menu(Main a){
        if(Kids.active(a))return;
        SharedPreferences p=Academy.prefs(a);
        AlertDialog.Builder b=new AlertDialog.Builder(a).setTitle("Direktion · "+LocalModels.NAME[LocalModels.primary(a)])
            .setMessage(summary(p,Teaching.prefs(a))).setPositiveButton("Konferenz",(d,n)->run(a))
            .setNegativeButton("Zurück",(d,n)->Academy.menu(a));
        if(pending(p)>=0)b.setNeutralButton("Plan lösen",(d,n)->{p.edit().remove("planIndex").apply();menu(a);});
        b.show();
    }
    static int vote(String s){
        String x=s.trim().replace("**","").replaceFirst("^([123])[ .)]*[:|–-] *","$1|");
        if(!x.matches("[123][|][^|\r\n]{8,180}")||x.contains("<")||x.contains("://"))return -1;
        return x.charAt(0)-'1';
    }
    static int winner(int[] votes){
        int[] counts=new int[3];
        int best=-1;
        for(int v:votes)if(v>=0&&v<3)counts[v]++;
        for(int v:votes)if(v>=0&&v<3&&(best<0||counts[v]>counts[best]))best=v;
        return best;
    }
    static int chair(Main a){
        SharedPreferences cfg=Academy.common(a);
        int fixed=Arrays.asList(Director.ID).indexOf(cfg.getString("fixedTeacher",""));
        if(fixed>=0)return fixed;
        for(int j:new int[]{1,0,2,3,11,6,4,5,7,8,9,10})
            if("Merksatz gültig".equals(cfg.getString("status"+Director.ID[j],""))&&cfg.getLong("rest"+Director.ID[j],0)<=System.currentTimeMillis())return j;
        return Director.choose(a,Academy.next(Academy.prefs(a)));
    }
    static void run(Main a){
        if(a.thinking||a.busy||!Teaching.enabled(a)||Learning.running.get()||Teaching.active.get()){
            a.show("Lernfreigaben prüfen oder laufende Runde abwarten.");return;
        }
        SharedPreferences p=Academy.prefs(a);
        int[] ids=shortlist(p);
        StringBuilder q=new StringBuilder("Lehrerkonferenz. Wähle das nächste Fach für ein kleines Sprachmodell. Option 1 ist laut Lernplan dran, die übrigen sind Alternativen. Offen bedeutet ungeprüft. Ein Fall zählt nur in beiden Reihenfolgen.\n");
        for(int j=0;j<3;j++)q.append(j+1).append(") ").append(line(p,ids[j])).append("\n");
        q.append("Antworte in einer Zeile mit der Ziffer, dann | und einem kurzen deutschen Satz mit Grund und Übungsidee unter 150 Zeichen. Kein Markdown.");
        int nv=chair(a);
        int model=LocalModels.primary(a);
        a.dashboard.select(0);int ticket=++a.turn;a.thinking=true;a.usingCloud=true;
        a.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        a.activeSearch=a.web.submit(()->{
            String title=Teaching.time("dd.MM.yyyy · HH:mm")+" · "+LocalModels.NAME[model]+" · Lehrerkonferenz";
            String key="session:"+System.currentTimeMillis();
            StringBuilder log=new StringBuilder(title+"\n\n"+q+"\n");
            int[] votes={-1,-1,-1};
            String[] reasons=new String[3];
            String report="Konferenz beendet. Kein neuer Plan.";
            try{
                if(!Teaching.active.compareAndSet(false,true))return;
                try{
                    for(int k=0;k<3;k++){
                        if(!valid(a,ticket,model))return;
                        if(!a.providers.available(k)||k==0&&nv<0)continue;
                        String teacher=k==0?Director.ID[nv]:Providers.NAMES[k]+" · "+a.providers.model(k);
                        a.runOnUiThread(()->{if(ticket==a.turn)a.show("Lehrerkonferenz · "+teacher);});
                        String reply;
                        try{
                            reply=a.providers.ask(k,q.toString(),true,k==0?Director.ID[nv]:null);
                            if(!valid(a,ticket,model))return;
                            if(!a.providers.available(k)||vote(reply)<0||Routing.secret(Rules.clean(reply)))reply="Keine auswertbare Stimme.";
                            else{
                                votes[k]=vote(reply);
                                reasons[k]=Providers.NAMES[k]+" · "+reply.trim().replace("**","").replaceFirst("^[123][ .)]*[:|–-] *","");
                            }
                        }catch(Exception e){reply=Providers.error(e);}
                        finally{Academy.meter(p,k,a.providers.reportedTokens);}
                        log.append("\n").append(teacher).append("\n").append(reply).append("\n");
                    }
                    if(!valid(a,ticket,model))return;
                    int choice=winner(votes);
                    int validCount=0,support=0;
                    for(int v:votes)if(v>=0){validCount++;if(v==choice)support++;}
                    SharedPreferences.Editor edit=p.edit();
                    if(choice>=0){
                        int i=ids[choice];
                        long until=System.currentTimeMillis()+86400000L;
                        edit.putInt("planIndex",i).putInt("planRound",p.getInt("runs"+i,0)).putLong("planUntil",until)
                            .putString("planEnd",new java.text.SimpleDateFormat("dd.MM. HH:mm",Locale.GERMANY).format(new java.util.Date(until)));
                        report="Konferenz · "+Academy.rows[i][0]+" · "+(validCount==1?"Einzelempfehlung":support+" von "+validCount+" gültigen Stimmen");
                        if(support*2<=validCount)report+="\nGleichstand. Vorrang in der Reihenfolge NVIDIA, Gemini, Z.ai.";
                        for(int k=0;k<3;k++)if(votes[k]==choice){report+="\n"+reasons[k];break;}
                        report+="\nZiel für eine Runde, höchstens 24 Stunden.";
                    }
                    edit.putString("councilLast",Teaching.time("dd.MM. HH:mm")+" · "+report).apply();
                    Teaching.prefs(a).edit().putString(key,log+"\n"+report).apply();
                }finally{Teaching.active.set(false);}
            }finally{
                String result=report;
                a.runOnUiThread(()->{if(ticket==a.turn&&!a.isDestroyed()){
                    a.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    a.thinking=false;a.usingCloud=false;if(!Kids.active(a))a.show(result+"\n\n"+log);
                }});
            }
        });
    }
    static boolean valid(Main a,int ticket,int model){
        return ticket==a.turn&&Teaching.enabled(a)&&LocalModels.primary(a)==model&&!Thread.currentThread().isInterrupted();
    }
}

final class Diary {
    static final int LIMIT=60;
    static final int[] DAYS={1,3,7,30};
    static int repeat(int prior,int now){return prior<0?0:15&~(prior|now);}
    static int stage(int old,boolean ready,int mask,boolean loss){
        if(old<0||loss||Integer.bitCount(mask)<3)return 0;
        return Math.min(3,old+(ready?1:0));
    }
    static String date(long at){
        return new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.GERMANY).format(new Date(at));
    }
    static int due(SharedPreferences p){
        long now=System.currentTimeMillis(),earliest=Long.MAX_VALUE;
        int target=-1;
        for(int i=0;i<Academy.rows.length;i++){
            long when=p.getLong("due"+i,Long.MAX_VALUE);
            if(when<=now&&when<earliest){target=i;earliest=when;}
        }
        return target;
    }
    static String cases(int i,int mask){
        StringBuilder text=new StringBuilder();
        for(int j=0;j<4;j++)if((mask&(1<<j))!=0)
            text.append("\n• ").append(Academy.rows[i][4+j].split("[|]")[0]);
        return text.toString();
    }
    static void record(SharedPreferences p,SharedPreferences.Editor e,int i,Coaching.Result base,
                       int current,int best,String teacher,String report,boolean loss){
        long now=System.currentTimeMillis(),oldDue=p.getLong("due"+i,0);
        int old=p.getInt("soloMask"+i,-1),again=repeat(old,base.mask);
        int step=stage(p.getInt("stage"+i,-1),now>=oldDue,base.mask,loss);
        Calendar cal=Calendar.getInstance();cal.setTimeInMillis(now);cal.add(Calendar.DAY_OF_YEAR,DAYS[step]);
        long next=cal.getTimeInMillis();
        if(oldDue>now)next=Math.min(next,oldDue);
        int count=p.getInt("diaryCount",0);
        String title=Academy.rows[i][0]+" · "+Integer.bitCount(best)+"/4";
        StringBuilder note=new StringBuilder(title+"\n"+date(now)+"\n\nOhne Hilfe · ");
        if(old>=0)note.append(Integer.bitCount(old)).append("/4 → ");
        note.append(Integer.bitCount(base.mask)).append("/4");
        if(old>=0&&(base.mask&~old)!=0)note.append("\nNeu selbstständig gelöst").append(cases(i,base.mask&~old));
        if(again!=0)note.append("\n\nWiederholt ohne Hilfe verfehlt").append(cases(i,again));
        if((15&~base.mask&~again)!=0)note.append("\n\nWeitere offene Fälle ohne Hilfe").append(cases(i,15&~base.mask&~again));
        if(base.invalid>0)note.append("\nUngültige Antworten · ").append(base.invalid);
        if(Math.max(base.first,base.second)>=7)note.append("\nAuffällige Positionswahl · ").append(Math.max(base.first,base.second)).append(" von 8 an derselben Stelle.");
        note.append("\n\n").append(teacher.isEmpty()?"Keine neue Methode übernommen.":"Übernommen von "+teacher+" · "+Integer.bitCount(current)+"/4 → "+Integer.bitCount(best)+"/4");
        if(loss)note.append("\nBeim Transfer gingen bisher gelöste Fälle verloren.");
        note.append("\n\nWiederholen ab ").append(date(next)).append("\n").append(Academy.rows[i][2]);
        note.append("\n\nPrüfbericht\n").append(report);
        e.putString("diary"+(count%LIMIT),note.toString()).putInt("diaryCount",count+1)
            .putLong("due"+i,next).putInt("stage"+i,step).putInt("soloMask"+i,base.mask);
    }
    static void menu(Main a){
        if(Kids.active(a))return;
        SharedPreferences p=Academy.prefs(a);
        int count=p.getInt("diaryCount",0);
        List<String> labels=new ArrayList<>(),notes=new ArrayList<>();
        List<Integer> schedule=new ArrayList<>();
        for(int i=0;i<Academy.rows.length;i++)if(p.contains("due"+i))schedule.add(i);
        schedule.sort(Comparator.comparingLong(i->p.getLong("due"+i,0)));
        StringBuilder plan=new StringBuilder("Wiederholungen\n\n");
        for(int i:schedule)plan.append(Academy.rows[i][0]).append("\n").append(date(p.getLong("due"+i,0))).append("\n\n");
        plan.append("Abstände · 1, 3, 7 oder 30 Tage. Ab drei selbstständig gelösten Fällen kann der Abstand bei einer fälligen Prüfung wachsen. Ein Verlust beim Transfer setzt ihn zurück. Ein Konferenzplan hat Vorrang.");
        labels.add(schedule.isEmpty()?"So funktionieren Wiederholungen":"Nächste Wiederholung · "+Academy.rows[schedule.get(0)][0]+"\n"+date(p.getLong("due"+schedule.get(0),0)));
        notes.add(plan.toString());
        for(int n=count-1;n>=Math.max(0,count-LIMIT);n--){
            String note=p.getString("diary"+(n%LIMIT),"");
            if(note.isEmpty())continue;
            labels.add(note.split("\n\n",2)[0]);notes.add(note);
        }
        StringBuilder earlier=new StringBuilder("Bisheriger Stand aus der Akademie\n\n");
        for(int i=0;i<Academy.rows.length;i++)if(p.contains("score"+i))earlier.append(Council.line(p,i)).append("\n");
        labels.add("Fächerübersicht · alle bisherigen Runden");notes.add(earlier.toString());
        new AlertDialog.Builder(a).setTitle("Lerntagebuch · "+LocalModels.NAME[LocalModels.primary(a)])
            .setItems(labels.toArray(new String[0]),(d,n)->{
                if(!Kids.active(a))new AlertDialog.Builder(a).setTitle("Lerntagebuch").setMessage(notes.get(n))
                    .setPositiveButton("Zurück",(x,y)->menu(a)).show();
            }).setNegativeButton("Akademie",(d,n)->Academy.menu(a)).show();
    }
}



