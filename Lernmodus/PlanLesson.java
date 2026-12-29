package de.jarvis.lernmodus;
import android.content.*;
import java.util.function.BooleanSupplier;
import java.util.regex.*;

final class PlanLesson {
    static final String REQUEST="Entwirf drei allgemeine mathematische Kontrollformeln in umgekehrter polnischer Notation (Postfix). Nur Variablen und binäre Operatoren + - * / MAX. Jedes Symbol mit Leerzeichen trennen. Beispiel für die Differenz von X und Y: X Y -. Keine Zahlen, keine Klammern. Gib genau drei Zeilen aus.\n"+
      "ZEIT|Formel für die Gesamtdauer. Ein Zweig dauert zuerst A, dann B. Parallel dazu läuft C ab dem gleichen Start. Nach beiden folgt D.\n"+
      "PREIS|Formel für den Gesamtpreis. A Minuten kosten B Euro, C Minuten kosten D Euro. Feste Gebühr je Vorgang plus gleichbleibender Minutenpreis. F separate Vorgänge mit jeweils E Minuten.\nKAPAZITAET|Minimale Behälterzahl für A Stück bei B Plätzen je Behälter. Nur hier ist CEIL als unärer Operator zum Aufrunden erlaubt.";
    static String key(int i){return "proof1."+i;}
    static Workpad solve(Context c,String text){
        Plan p=Plan.parse(text);if(p==null)return null;
        SharedPreferences cfg=Academy.common(c);
        String code=cfg.getBoolean("apply",true)&&!Kids.active(c)?cfg.getString(key(p.type),""):"";
        if(!code.isEmpty()&&!p.passes(code))return new Workpad("Die Gegenprobe ist fehlgeschlagen. Bitte prüfe die Angaben.","Kontrollregel");
        return p.result(code,text);
    }
    static String train(Context c,BooleanSupplier stop){
        if(!Teaching.enabled(c)||Learning.running.get()||!Teaching.active.compareAndSet(false,true))return "Lernfreigabe oder laufendes Training prüfen.";
        Teaching t=new Teaching(c,true,stop,msg->{});
        try{
            t.title=Teaching.time("dd.MM.yyyy · HH:mm")+" · Kontrollregeln";
            SharedPreferences cfg=Academy.common(c);
            boolean[] found=new boolean[3];int count=0;
            for(int i=0;i<3;i++){
                t.check();
                if(!t.hub.available(i))continue;
                String name=Providers.NAMES[i]+" · "+t.hub.model(i);
                t.entry("Jarvis an "+name,REQUEST);
                String reply;
                try{reply=t.hub.ask(i,REQUEST,true);}
                catch(Exception e){t.entry(Teaching.SYSTEM,name+" · "+Providers.error(e));continue;}
                finally{Academy.meter(Academy.prefs(c),i,t.hub.reportedTokens);}
                t.check();
                if(!t.hub.available(i)||reply.length()>1200||reply.contains("<think")||Routing.secret(Rules.clean(reply)))continue;
                t.entry(name,reply);
                Matcher m=Pattern.compile("(?m)^(ZEIT|PREIS|KAPAZITAET)\\s*\\|\\s*([A-FMAXIL+*/ -]{3,110})\\s*$").matcher(reply);
                while(m.find()){
                    int k=m.group(1).equals("ZEIT")?0:m.group(1).equals("PREIS")?1:2;
                    String code=m.group(2).trim().replaceAll(" +"," ");
                    if(!found[k]&&Plan.qualify(k,code)){
                        t.check();
                        if(cfg.edit().putString(key(k),code).putString(key(k)+".teacher",name).commit()){
                            found[k]=true;count++;
                            t.entry(Teaching.SYSTEM,Plan.names[k]+" · 64/64 Gegenproben bestanden. Gespeichert.");
                        }
                    }else if(!found[k])t.entry(Teaching.SYSTEM,Plan.names[k]+" · verworfen.");
                }
                if(count==3)break;
            }
            String result=count+"/3 Kontrollregeln in dieser Sitzung bestätigt.";
            t.entry(Teaching.SYSTEM,result);return result;
        }catch(InterruptedException e){return "Unterricht unterbrochen.";}
        finally{t.hub.cancel();t.student.close();Teaching.active.set(false);}
    }
    static void menu(Main a){
        SharedPreferences cfg=Academy.common(a);
        String msg="Die Lehrer erhalten nur abstrakte Aufgaben. Jarvis prüft jede Regel an 64 Zahlenkombinationen. Die Strategien der Akademie sind "+(cfg.getBoolean("apply",true)?"aktiv.":"ausgeschaltet.");
        for(int i=0;i<3;i++)msg+="\n\n"+Plan.names[i]+" · "+cfg.getString(key(i)+".teacher","offen");
        new android.app.AlertDialog.Builder(a).setTitle("Kontrollregeln").setMessage(msg)
          .setNegativeButton("Zurück",null).setNeutralButton("Protokoll",(d,n)->Teaching.logs(a))
          .setPositiveButton("Üben",(d,n)->{
            if(a.thinking||a.busy||Kids.active(a))return;
            a.dashboard.select(0);a.thinking=true;int ticket=++a.turn;a.show("Jarvis prüft die Kontrollregeln …");
            a.activeSearch=a.web.submit(()->{
                String report=train(a,()->ticket!=a.turn);
                a.runOnUiThread(()->{if(ticket==a.turn&&!a.isDestroyed()){a.thinking=false;if(!Kids.active(a))a.show(report);}});
            });
          }).show();
    }
}
