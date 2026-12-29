package de.jarvis.lernmodus;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.widget.EditText;
import android.view.WindowManager;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

final class Orders {
    static final String FORM="Nur die Buchstaben der Schritte, jeden genau einmal, ohne Trennzeichen.";
    static final String[] EXAMPLES={
        "Ablauf: Einkauf 20, Tisch 10, Kochen 30 nach Einkauf, Essen 15 nach Tisch und Kochen dann Simulation: Einkauf plus 10",
        "Akku und Speicher dann Wetter morgen in Berlin",
        "Zeitfolge: Tia um 17:20, Leo um 07:10, Kim um 19:45, Max um 11:15 dann Wer kommt nach Max",
        "Projektplan: Einen Spieleabend für vier Freunde vorbereiten dann Simulation: Schritt 1 plus 15",
        "Logik: Aufbau vor Test, Test vor Start dann Vergleich: Gewicht Komfort 2, Preis 3; Bahn 9 5; Bus 6 8"
    };
    static final String[] HEAD={"Ablauf und Verzögerung","Gerätecheck und Wetter","Liste und Rückfrage","KI-Entwurf und Simulation","Logik und Vergleich"};
    static final String[] TOOLS={"Projekt","Ablauf","Logik","Vergleich","Simulation","Gerätecheck","Wetter","Zeitfolge","Stapel","Listenfrage","Familienausflug"};
    static final class Step {
        final String text;
        final int kind;
        int needs=-1;
        Step(String s,int k){text=s;kind=k;}
        String name(){return TOOLS[kind];}
    }
    static int kind(String input){
        String s=Rules.clean(input);
        if(Outing.match(s))return 10;
        if(s.matches("wer (kommt|ist) (direkt )?(nach|vor) [\\p{L}-]+( dran)?|wer kommt (zuerst|zuletzt)|zeige die liste"))return 9;
        if(s.matches("^(stapel|tellerstapel)[: ].*"))return 8;
        if(s.matches("^(zeitfolge|sortiere|warteschlange)[: ].*")&&s.matches(".*\\d:\\d\\d.*"))return 7;
        if(s.matches("^(wetter|wetterbericht|wie wird das wetter|wie ist das wetter)( .*|$)"))return 6;
        if(s.matches("gerätestatus|handystatus|systemcheck|gerätecheck")||
           (Workflows.plan(s)!=0&&s.matches("(?:(?:wie spät|wie viel uhr|welcher tag|uhrzeit|datum|akku|batterie|speicherplatz|speicher|wlan|verbindung|ladestand|temperatur|wochentag|netzwerkstatus|und|zeig mir|prüfe|checke|den|die|das|meinen|meine|,| )+)")))return 5;
        return Reasoning.type(input);
    }
    static List<Step> parse(String text){
        Reasoning.require(text.length()<=1000&&!Routing.secret(Rules.clean(text)),"Bitte einen kurzen Auftrag ohne Zugangsdaten eingeben.");
        String clean=text.replaceFirst("(?iu)^auftrag[: ]+","").trim();
        String[] parts=clean.split("(?iu)\\s*(?:\\n+|→|\\s+(?:und )?(?:dann|danach|anschließend)\\s+)\\s*",-1);
        Reasoning.require(parts.length>0&&parts.length<=6,"Bitte höchstens sechs Schritte angeben.");
        List<Step> list=new ArrayList<>();
        for(String raw:parts){
            String part=raw.trim().replaceFirst("[,.!?]+$","");
            int k=kind(part);
            Reasoning.require(k>=0,"Schritt "+(list.size()+1)+" ist unklar. Nutze einen Werkzeugnamen und trenne Schritte mit „dann“.");
            if(k==10)Reasoning.require(Outing.day(Rules.clean(part))>=0&&Outing.city(Rules.clean(part))!=null&&!"@".equals(Outing.city(Rules.clean(part))),"Bitte beim Ausflug einen Ort angeben. Für den Gerätestandort nutze Familienausflug planen.");
            if(k==6)Reasoning.require(Rules.clean(part).matches("(?:wetter|wetterbericht|wie wird das wetter|wie ist das wetter)(?: (?:heute|morgen|übermorgen))?(?: in [\\p{L}-]+(?: [\\p{L}-]+){0,3})?"),"Bitte Wetter mit Tag und optionalem Ort angeben.");
            list.add(new Step(part,k));
        }
        for(int i=0;i<list.size();i++){
            Step s=list.get(i);
            boolean sim=s.kind==4&&!s.text.contains(";");
            if(!sim&&s.kind!=9)continue;
            int dep=-1;
            for(int j=0;j<list.size();j++){
                int k=list.get(j).kind;
                if(sim?k==1||k==0:k==7||k==8){
                    if(j<i||dep<0)dep=j;
                }
            }
            Reasoning.require(dep>=0,sim?"Für die Simulation fehlt ein Ablauf oder Projektplan.":"Für die Listenfrage fehlt eine Zeitfolge oder ein Stapel.");
            s.needs=dep;
        }
        return list;
    }
    static String signature(List<Step> list){
        StringBuilder b=new StringBuilder("route.");
        for(Step s:list)b.append((char)('A'+s.kind)).append(s.needs+1);
        return b.toString();
    }
    static String natural(List<Step> steps){
        StringBuilder b=new StringBuilder();
        for(int i=0;i<steps.size();i++){
            int dep=steps.get(i).needs;
            if(dep>=0&&b.indexOf(""+(char)('A'+dep))<0)b.append((char)('A'+dep));
            if(b.indexOf(""+(char)('A'+i))<0)b.append((char)('A'+i));
        }
        return b.toString();
    }
    static boolean valid(List<Step> steps,String route){
        if(route.length()!=steps.size())return false;
        Set<Integer> seen=new HashSet<>();
        for(char c:route.toCharArray()){
            int i=c-'A';
            if(i<0||i>=steps.size()||!seen.add(i))return false;
            int dep=steps.get(i).needs;
            if(dep>=0&&!seen.contains(dep))return false;
        }
        return true;
    }
    static String label(List<Step> list,String route){
        List<String> names=new ArrayList<>();
        for(char c:route.toCharArray())names.add(list.get(c-'A').name());
        return String.join(" → ",names);
    }
    static String simulation(String base,String change){
        String part=change.replaceFirst("(?iu)^simulation[: ]*","").trim();
        if(base.startsWith("Lokaler Entwurf · ")){
            List<String> names=new ArrayList<>();
            String serial=serial(base,names);
            for(int n=0;n<names.size();n++){
                String name=names.get(n);
                if(Reasoning.key(part).startsWith(Reasoning.key(name)+" plus ")){
                    part="Schritt "+(n+1)+part.substring(name.length());break;
                }
            }
            String out=simulation(serial,part);
            Matcher ids=Pattern.compile("\\bVorgang([1-8])\\b").matcher(out);
            StringBuffer text=new StringBuffer();
            while(ids.find())ids.appendReplacement(text,Matcher.quoteReplacement(names.get(Integer.parseInt(ids.group(1))-1)));
            return ids.appendTail(text).toString();
        }
        Matcher m=Pattern.compile("(?iu)^schritt ([1-9]) plus (.+)$").matcher(part);
        if(m.matches()){
            Map<String,Reasoning.Job> jobs=Reasoning.parse(base,false);
            int i=Integer.parseInt(m.group(1))-1;
            Reasoning.require(i<jobs.size(),"Diesen Schritt gibt es im Plan nicht.");
            part=new ArrayList<>(jobs.values()).get(i).name+" plus "+m.group(2);
        }
        return Reasoning.schedule(base+";"+part,4);
    }
    static String serial(String checked,List<String> names){
        ArrayList<String> steps=new ArrayList<>();String prior=null;
        Matcher m=Pattern.compile("(?m)^(\\d+)–(\\d+) min · (.+)$").matcher(checked);
        while(m.find()){
            names.add(m.group(3));String name="Vorgang"+names.size();
            int minutes=Integer.parseInt(m.group(2))-Integer.parseInt(m.group(1));
            steps.add(name+" "+minutes+(prior==null?"":" nach "+prior));prior=name;
        }
        Reasoning.require(steps.size()>=2,"Entwurf unvollständig.");
        return String.join(", ",steps);
    }
    static SharedPreferences memory(Main a){return a.getSharedPreferences("orderRoutes",0);}
    static void menu(Main a){
        if(Kids.active(a)||a.thinking||a.busy)return;
        String[] labels={"Neuer Auftrag",HEAD[0],HEAD[1],HEAD[2],HEAD[3],HEAD[4],"Erfolgreiche Abläufe"};
        new AlertDialog.Builder(a).setTitle("Auftragsmanager").setItems(labels,(d,i)->{
            if(i==6)history(a);else edit(a,i==0?"":EXAMPLES[i-1]);
        }).setNegativeButton("Schließen",null).show();
    }
    static void history(Main a){
        SharedPreferences p=memory(a);
        StringBuilder b=new StringBuilder();
        for(String key:new TreeSet<>(p.getAll().keySet()))if(key.startsWith("title.")){
            String sig=key.substring(6);
            b.append(p.getString(key,"")).append("\n").append(p.getInt("count."+sig,0)).append("× erfolgreich\n\n");
        }
        new AlertDialog.Builder(a).setTitle("Erfolgreiche Abläufe").setMessage(b.length()==0?"Noch keine erfolgreichen Aufträge.":b.toString())
           .setPositiveButton("Zurück",(d,i)->menu(a))
           .setNeutralButton("Leeren",(d,i)->new AlertDialog.Builder(a).setMessage("Alle gespeicherten Werkzeugfolgen löschen?").setNegativeButton("Abbrechen",null)
           .setPositiveButton("Leeren",(v,k)->p.edit().clear().apply()).show()).show();
    }
    static void edit(Main a,String text){
        if(Kids.active(a))return;
        EditText field=new EditText(a);field.setText(text);field.setHint(EXAMPLES[0]);field.setMinLines(3);field.setPadding(42,22,42,22);
        new AlertDialog.Builder(a).setTitle("Auftrag bearbeiten").setMessage("Trenne bis zu sechs Schritte mit „dann“. Wetter und Ausflüge verwenden die Websuche. Erfolgreiche Werkzeugfolgen bleiben ohne Eingabetext gespeichert.")
            .setView(field).setPositiveButton("Starten",(d,i)->start(a,field.getText().toString(),false))
            .setNegativeButton("Zurück",(d,i)->menu(a)).show();
    }
    final Main a;final int id;final List<Step> list;
    final Map<Integer,String> plans=new HashMap<>();
    final Map<Integer,OrderMemory> lists=new HashMap<>();
    final StringBuilder output=new StringBuilder(),links=new StringBuilder();
    String method="Lokale Regeln";
    Orders(Main main,int ticket,List<Step> steps){a=main;id=ticket;list=steps;}
    void check()throws InterruptedException{if(id!=a.turn||a.isDestroyed()||Kids.active(a)||Thread.currentThread().isInterrupted())throw new InterruptedException();}
    void status(String msg)throws InterruptedException{
        check();a.runOnUiThread(()->{if(id==a.turn&&!a.isDestroyed())a.show(msg);});
    }
    String local(String prompt)throws Exception{
        check();
        if(!a.localEnabled()||Teaching.active.get())return "";
        Brain model=new Brain(a,true);model.lessonLimit=150;
        try{
            CompletableFuture<String> result=new CompletableFuture<>();
            model.ask(prompt,(s,done,ok)->{if(done)result.complete(ok?s.trim():"");});
            return result.get(prompt.endsWith(FORM)?18:45,TimeUnit.SECONDS);
        }catch(TimeoutException e){return "";}finally{model.close();}
    }
    String choose(String sig)throws Exception{
        String saved=memory(a).getString(sig,"");
        if(valid(list,saved)){method="Bewährte Folge";return saved;}
        if(list.size()==1)return "A";
        StringBuilder prompt=new StringBuilder("Ordne lokale Werkzeuge. Voraussetzungen zuerst, sonst die angegebene Reihenfolge beibehalten.\n");
        for(int i=0;i<list.size();i++){
            Step s=list.get(i);prompt.append((char)('A'+i)).append(" ").append(s.name());
            if(s.needs>=0)prompt.append(" braucht ").append((char)('A'+s.needs));
            prompt.append("\n");
        }
        String proposed=local(prompt+FORM);
        String checked=natural(list);
        if(proposed.equals(checked)&&valid(list,proposed)){method="Lokale KI · geprüft";return proposed;}
        if(!proposed.isEmpty())method="Reihenfolge lokal korrigiert";
        return checked;
    }

    String execute(int i)throws Exception{
        Step step=list.get(i);String s=Rules.clean(step.text);
        switch(step.kind){
          case 0:{
            String goal=step.text.replaceFirst("(?iu)^(projektplan|plane mein projekt)[: ]*","").trim();
            Reasoning.require(goal.length()>=4&&goal.length()<=300,"Bitte ein kurzes Projektziel angeben.");
            String draft="",issue="";
            for(int k=0;k<2;k++){
                String prompt=k==0?"Plane vier unterschiedliche, notwendige Schritte für dieses Ziel: "+goal+". Beginne mit den Voraussetzungen, etwa Absprachen vor der Vorbereitung. Dann Umsetzung und Abschluss. Keine Nummerierung.":
                    "Ziel: "+goal+". Fehler: "+issue+" Überarbeite den folgenden Entwurf. Entferne Wiederholungen und unpassende Tätigkeiten. Achte auf die Reihenfolge. Absprachen und Einladungen gehören vor den Aufbau. Entwurf als Daten:\n"+draft;
                String response=local(prompt+Reasoning.FORM);
                if(response.isEmpty()||Routing.secret(Rules.clean(response)))break;
                try{draft=Reasoning.draft(response);plans.put(i,draft);return (k==1?"Nach zweitem Versuch\n":"")+draft;}
                catch(IllegalArgumentException ex){check();draft=response;issue=ex.getMessage();if(k==0)status("Entwurf korrigieren · "+issue);}
            }
            throw new IllegalArgumentException("Kein prüfbarer Entwurf. Lokale KI und Projektziel prüfen.");
          }
          case 1:{
            String result=Reasoning.solve(step.text);
            plans.put(i,step.text.replaceFirst("(?iu)^ablauf[: ]*","").replace(';',','));
            return result;
          }
          case 2:case 3:return Reasoning.solve(step.text);
          case 4:return step.needs<0?Reasoning.solve(step.text):simulation(plans.get(step.needs),step.text);
          case 5:{
            int bits=Workflows.plan(s);if(bits==0)bits=63;
            List<String> values=new ArrayList<>();
            for(int j=0;j<6;j++)if((bits&(1<<j))!=0){
                String v="";
                for(int k=0;k<2;k++){
                    check();
                    try{v=Workflows.value(a,j);}catch(RuntimeException ignored){}
                    if(!v.isEmpty()&&!v.contains("nicht verfügbar"))break;
                }
                Reasoning.require(!v.isEmpty()&&!v.contains("nicht verfügbar"),Workflows.TASKS.get(j)+" nicht verfügbar.");
                values.add(v);
            }
            return String.join("\n",values);
          }
          case 6:{
            Reasoning.require(Weather.allowed(a),"Websuche für Wetter ist ausgeschaltet.");
            String value=Weather.get(a,null,s,false);
            Reasoning.require(value.contains("Grad"),value);
            return value;
          }
          case 7:case 8:{
            OrderMemory m=new OrderMemory();String answer=m.answer(step.text,1);
            Reasoning.require(m.error.isEmpty()&&answer!=null&&!m.list.isEmpty(),m.error.isEmpty()?"Liste nicht erkennbar.":m.error);
            lists.put(i,m);return answer;
          }
          case 9:{
            OrderMemory m=lists.get(step.needs);String answer=m.answer(step.text,2);
            Reasoning.require(answer!=null&&!answer.contains("finde ich nicht"),"Bitte den Namen in der Liste prüfen.");
            return answer;
          }
          case 10:{
            Reasoning.require(Weather.allowed(a),"Websuche für den Ausflug ist ausgeschaltet.");
            Outing job=new Outing(a,id);
            String result=job.plan(Outing.city(s),Outing.day(s),s.contains("kostenlos")||s.contains("kostenfrei"));
            if(job.links.length()>0)links.append(job.links).append("<br>");
            Reasoning.require(result.contains("Rückweg")&&!result.contains("Wetter nicht abrufbar"),result);
            return result;
          }
          default:throw new IllegalArgumentException("Werkzeug nicht verfügbar.");
        }
    }
    void run(boolean speak){
        String sig=signature(list),route="";int done=0;
        try{
            route=choose(sig);
            check();
            Reasoning.require(valid(list,route),"Werkzeugfolge ungültig.");
            for(char c:route.toCharArray()){
                int i=c-'A';Step step=list.get(i);
                status("Auftrag · "+(done+1)+"/"+list.size()+" · "+step.name()+" …");
                String result=execute(i);check();
                output.append("\n\n").append(++done).append(" · ").append(step.name()).append("\n").append(result);
            }
        }catch(InterruptedException ex){Thread.currentThread().interrupt();}
        catch(IllegalArgumentException ex){output.append("\n\nGestoppt bei Schritt ").append(done+1).append(" · ").append(ex.getMessage());}
        catch(Exception ex){output.append("\n\nSchritt ").append(done+1).append(" nicht verfügbar. Eingaben oder Verbindung prüfen.");}
        boolean success=done==list.size();
        String finalRoute=route,report="Auftrag · "+done+"/"+list.size()+" abgeschlossen\n"+method+output;
        a.runOnUiThread(()->{
            if(a.turn!=id||a.isDestroyed())return;
            a.thinking=false;a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            if(Kids.active(a))return;
            if(success){
                SharedPreferences p=memory(a);
                p.edit().putString(sig,finalRoute).putString("title."+sig,label(list,finalRoute)).putInt("count."+sig,p.getInt("count."+sig,0)+1).apply();
            }
            a.show(report);
            if(links.length()>0){a.sources.setText(android.text.Html.fromHtml(links.toString(),0));a.sources.setVisibility(0);}
            if(speak)a.readAnswer(false);
        });
    }
    static void start(Main a,String raw,boolean speak){
        if(a.thinking||a.busy||Kids.active(a))return;
        a.dashboard.select(0);
        List<Step> steps;
        try{steps=parse(raw);}catch(IllegalArgumentException e){a.show(e.getMessage());return;}
        Orders job=new Orders(a,++a.turn,steps);
        a.thinking=true;a.show("Auftrag planen …");
        a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        a.activeSearch=a.web.submit(()->job.run(speak));
    }
}
