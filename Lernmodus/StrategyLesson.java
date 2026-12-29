package de.jarvis.lernmodus;
import android.content.*;
import java.util.*;
import java.util.function.BooleanSupplier;

final class StrategyLesson {
    static String status(Context c){
        SharedPreferences p=Academy.common(c);
        StringBuilder b=new StringBuilder("Gelernte Rechenwege · "+(p.getBoolean("apply",true)?"aktiv":"ausgeschaltet"));
        for(Strategy k:Strategy.values()){
            String id=k.key();
            b.append("\n\n").append(k.label).append(" · ").append(p.getString(id+".teacher","offen"));
            if(p.contains(id))b.append("\n").append(p.getString(id,"")).append("\n").append(p.getInt(id+".used",0)).append(" geprüft, ").append(p.getInt(id+".fail",0)).append(" verworfen");
        }
        return b.toString();
    }
    static void derive(Teaching t,SharedPreferences p,EnumSet<Strategy> todo)throws InterruptedException{
        for(Strategy goal:EnumSet.copyOf(todo)){
            if(p.contains(goal.key())&&p.getInt(goal.key()+".fail",0)==0)continue;
            for(Strategy source:Strategy.values()){
                if(goal==source||source.vars!=goal.vars||!p.contains(source.key())||p.getInt(source.key()+".fail",0)>0)continue;
                // Only combine rules whose variables have identical meanings.
                if(goal==Strategy.JOIN||source==Strategy.JOIN||goal==Strategy.WAIT||source==Strategy.WAIT)continue;
                t.check();
                String candidate=goal.extend(p.getString(source.key(),""));
                if(candidate==null)continue;
                t.check();
                String id=goal.key(),teacher="Jarvis · lokal aus "+source.label;
                if(p.edit().putString(id,candidate).putString(id+".teacher",teacher).putInt(id+".used",0).putInt(id+".fail",0).commit()){
                    t.entry(Teaching.SYSTEM,goal.label+" · "+teacher+" · "+candidate+" · 128 Prüfungen und 512 zusätzliche Gegenproben bestanden.");
                    todo.remove(goal);break;
                }
            }
        }
    }
    static String train(Context c,BooleanSupplier stop){
        if(!Teaching.enabled(c)||Learning.running.get()||!Teaching.active.compareAndSet(false,true))return "Lernfreigabe oder laufendes Training prüfen.";
        Teaching t=new Teaching(c,true,stop,msg->{});
        try{
            t.title=Teaching.time("dd.MM.yyyy · HH:mm")+" · Rechenwege";
            SharedPreferences p=Academy.common(c);
            EnumSet<Strategy> todo=EnumSet.allOf(Strategy.class);
            t.check();
            for(Strategy k:Strategy.values())if(p.contains(k.key())&&p.getInt(k.key()+".fail",0)==0&&k.issue(p.getString(k.key(),""))==null)todo.remove(k);
            t.entry(Teaching.SYSTEM,"Vorhandene Regeln geprüft. Offen: "+todo);
            derive(t,p,todo);
            String feedback="";
            // Second attempt may correct a failed precondition. No private prompts or answers.
            for(int i:new int[]{0,0,1,2}){
                if(todo.isEmpty())break;
                t.check();
                if(!t.hub.available(i))continue;
                String name=Providers.NAMES[i]+" · "+t.hub.model(i);
                String request=Strategy.assignment()+feedback;
                t.entry("Jarvis an "+name,request);
                String reply;
                try{reply=t.hub.ask(i,request,true);}
                catch(Exception e){t.entry(Teaching.SYSTEM,name+" · "+Providers.error(e));continue;}
                finally{Academy.meter(Academy.prefs(c),i,t.hub.reportedTokens);}
                t.check();
                if(!t.hub.available(i)||reply.length()>1500||reply.contains("<think")||Routing.secret(Rules.clean(reply)))continue;
                t.entry(name,reply);
                StringBuilder note=new StringBuilder();
                for(String row:reply.split("\n")){
                    String[] parts=row.trim().replace(" \u007c ","|").split("[|]",-1);
                    if(parts.length!=2)continue;
                    Strategy k;
                    try{k=Strategy.valueOf(parts[0].trim());}catch(IllegalArgumentException ex){continue;}
                    if(!todo.contains(k))continue;
                    String expr=parts[1].trim().replaceAll(" +"," ");
                    String problem=k.issue(expr);
                    if(problem!=null){note.append(k.name()).append(" · ").append(problem).append('\n');continue;}
                    String id=k.key();
                    t.check();
                    if(p.contains(id)&&p.getInt(id+".fail",0)==0&&k.issue(p.getString(id,""))==null){
                        todo.remove(k);t.entry(Teaching.SYSTEM,k.label+" · bestandene Strategie beibehalten.");continue;
                    }
                    if(p.edit().putString(id,expr).putString(id+".teacher",name).putInt(id+".used",0).putInt(id+".fail",0).commit()){
                        todo.remove(k);
                        t.entry(Teaching.SYSTEM,k.label+" · 128/128 Proben bestanden, gespeichert.");
                    }
                }
                derive(t,p,todo);
                feedback="\nBitte nur diese Aufgaben erneut lösen: "+todo+". Hinweise der Prüfung in Variablenreihenfolge:\n"+note;
                if(note.length()>0)t.entry(Teaching.SYSTEM,note.toString());
            }
            String result=(Strategy.values().length-todo.size())+"/6 Strategien geprüft und verfügbar.";
            t.entry(Teaching.SYSTEM,result);return result;
        }catch(InterruptedException e){return "Unterricht unterbrochen.";}
        finally{t.hub.cancel();t.student.close();Teaching.active.set(false);}
    }
    static Workpad solve(Context c,String text){
        SharedPreferences p=Academy.common(c);
        if(!p.getBoolean("apply",true)||Kids.active(c))return null;
        Composition job=Composition.parse(text);
        if(job==null)return null;
        String id=job.goal.key();
        if(!p.contains(id)||p.getInt(id+".fail",0)>0)return null;
        Workpad answer=job.run(p.getString(id,""),text);
        String counter=id+(answer==null?".fail":".used");
        p.edit().putInt(counter,p.getInt(counter,0)+1).apply();
        if(answer==null)return new Workpad("Die Rechnung hat die Gegenprobe nicht bestanden. Ich habe den Rechenweg deaktiviert.","Prüfung fehlgeschlagen");
        return answer;
    }
    static void menu(Main a){
        if(Kids.active(a))return;
        new android.app.AlertDialog.Builder(a).setTitle("Rechenwege lernen")
          .setMessage(status(a)+"\n\nJarvis prüft vorhandene Regeln und sucht lokal nach Kombinationen. Bei Lücken erhalten freigegebene Lehrer abstrakte Aufgaben und synthetische Gegenbeispiele. Jeder Rechenweg muss 128 Proben bestehen.")
          .setNegativeButton("Zurück",null).setNeutralButton("Protokoll",(d,n)->Teaching.logs(a))
          .setPositiveButton("Üben",(d,n)->{
            if(a.thinking||a.busy||Kids.active(a))return;
            a.dashboard.select(0);a.thinking=true;int ticket=++a.turn;a.show("Jarvis prüft neue Rechenwege …");
            a.activeSearch=a.web.submit(()->{
                String report=train(a,()->ticket!=a.turn);
                a.runOnUiThread(()->{if(ticket==a.turn&&!a.isDestroyed()){a.thinking=false;if(!Kids.active(a))a.show(report);}});
            });
          }).show();
    }
}
