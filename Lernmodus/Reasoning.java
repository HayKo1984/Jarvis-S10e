package de.jarvis.lernmodus;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.widget.EditText;
import java.util.*;
import java.util.regex.*;

final class Reasoning {
    static final String FORM="\nVier Zeilen. Format je Zeile: Tätigkeit | Minuten als Zahl";
    static final String[] LABEL={"Projekt aus Ziel entwerfen","Ablauf planen","Widersprüche prüfen","Optionen vergleichen","Verzögerung simulieren"};
    static final String[] SAMPLE={
        "Projektplan: Einen Spieleabend für vier Freunde vorbereiten",
        "Ablauf: Einkauf 20, Tisch 10, Kochen 30 nach Einkauf, Essen 15 nach Tisch und Kochen",
        "Logik: Aufbau vor Test, Test vor Start, Start vor Aufbau",
        "Vergleich: Gewicht Komfort 2, Preis 3; Bahn 9 5; Bus 6 8",
        "Simulation: Einkauf 20, Tisch 10, Kochen 30 nach Einkauf, Essen 15 nach Tisch und Kochen; Tisch plus 15"
    };
    static final String[] HELP={"Ein Ziel in einem Satz. Das lokale Modell schätzt Schritte und Minuten für einen seriellen Ablauf.",
        "Je Schritt Name und Minuten. Unabhängige Schritte dürfen parallel laufen.",
        "Jede Regel hat die Form A vor B oder A nach B. Trenne Regeln mit Kommas.",
        "Gewichte von 1 bis 100. Bewerte jede Option von 0 bis 10. Höher ist besser, auch beim Preis.",
        "Nach dem Strichpunkt steht die zusätzliche Dauer eines Schritts in Minuten."};
    static final String[] EXT={"Terminplanung mit festen Uhrzeiten","Planung mit begrenzten Personen","Vergleich mit harten Budgetgrenzen","Simulation mehrerer Änderungen","Logik für Wenn-dann-Regeln"};
    static final String[] PROOF={"Start 09:40 plus 30 Minuten ergibt 10:10.","Zwei Aufgaben für dieselbe Person dürfen sich nicht überschneiden.","Eine Option über dem Budget scheidet trotz hoher Punktzahl aus.","Bei zwei parallelen Verzögerungen zählt das spätere Ende.","Aus A folgt B und A gilt, also muss B gelten."};
    static final String N="[\\p{L}][\\p{L}0-9 -]{0,40}?";
    static String key(String s){return s.trim().replaceAll("\\s+"," ").toLowerCase(Locale.GERMAN);}
    static void require(boolean ok,String msg){if(!ok)throw new IllegalArgumentException(msg);}
    static int gap(String s){
        String x=key(s);
        if(x.startsWith("vergleich")&&x.matches(".*(budget|maximal|höchstens).*"))return 2;
        if(x.startsWith("simulation")&&x.split(" plus ",-1).length>2)return 3;
        if(x.startsWith("logik")&&x.contains("wenn "))return 4;
        if(x.startsWith("ablauf")||x.startsWith("simulation")){
            if(x.matches(".*\\d:\\d\\d.*"))return 0;
            if(x.matches(".*(mitarbeiter|personen|personal|ressourcen).*"))return 1;
        }
        return -1;
    }
    static int type(String s){
        String x=key(s);
        for(int i=0;i<SAMPLE.length;i++){
            String prefix=key(SAMPLE[i].split(":")[0]);
            if(x.startsWith(prefix+":")||x.startsWith(prefix+" ")||x.equals(prefix))return i;
        }
        if(x.startsWith("plane mein projekt "))return 0;
        if(x.startsWith("prüfe die reihenfolge "))return 2;
        return -1;
    }
    static final class Job {
        String name;int duration,start=-1;
        Set<String> needs=new LinkedHashSet<>();
        Job(String n,int d){name=n;duration=d;}
        int end(){return start+duration;}
    }
    static Map<String,Job> parse(String text,boolean logic){
        Map<String,Job> jobs=new LinkedHashMap<>();
        for(String x:text.split("[,;\\n]",-1)){
            Matcher m=Pattern.compile(logic?"("+N+") (vor|nach) ("+N+")":"("+N+") ([0-9]{1,4})(?: min(?:uten)?)?(?: nach (.+))?",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE).matcher(x.trim());
            require(m.matches(),"Ein Schritt ist unklar. Prüfe die Schreibweise.");
            String id=key(m.group(1));
            if(logic){
                String other=key(m.group(3));
                jobs.putIfAbsent(id,new Job(m.group(1),1));jobs.putIfAbsent(other,new Job(m.group(3),1));
                boolean before=m.group(2).equalsIgnoreCase("vor");
                jobs.get(before?other:id).needs.add(before?id:other);
            }else{
                int d=Integer.parseInt(m.group(2));require(d>0&&!jobs.containsKey(id),"Jeder Schritt braucht einen eindeutigen Namen und eine positive Dauer.");
                Job j=new Job(m.group(1),d);jobs.put(id,j);
                if(m.group(3)!=null)for(String dep:m.group(3).split("(?iu) und |\\+",-1))j.needs.add(key(dep));
            }
            require(jobs.size()<=30,"Höchstens 30 Schritte.");
        }
        for(Job j:jobs.values())for(String dep:j.needs)require(jobs.containsKey(dep),"Fehlender Schritt · "+dep);
        return jobs;
    }
    static int duration(Map<String,Job> jobs){
        for(Job j:jobs.values())j.start=-1;
        int left=jobs.size(),end=0;
        while(left>0){
            int before=left;
            outer:for(Job j:jobs.values()){
                if(j.start>=0)continue;
                int start=0;
                for(String id:j.needs){
                    Job dep=jobs.get(id);if(dep.start<0)continue outer;start=Math.max(start,dep.end());
                }
                j.start=start;end=Math.max(end,j.end());left--;
            }
            if(left==before){
                String at=null;
                for(String k:jobs.keySet())if(jobs.get(k).start<0){at=k;break;}
                List<String> chain=new ArrayList<>();
                while(!chain.contains(at)){
                    chain.add(at);
                    for(String dep:jobs.get(at).needs)if(jobs.get(dep).start<0){at=dep;break;}
                }
                chain=new ArrayList<>(chain.subList(chain.indexOf(at),chain.size()));chain.add(at);Collections.reverse(chain);
                throw new IllegalArgumentException("Widerspruch · "+String.join(" → ",chain)+". Diese Reihenfolge bildet einen Kreis.");
            }
        }
        // Independent backward pass over all edges computes the longest remaining path.
        Map<String,Integer> tails=new HashMap<>();
        for(String id:jobs.keySet())tails.put(id,jobs.get(id).duration);
        for(int pass=0;pass<jobs.size();pass++)for(String id:jobs.keySet()){
            Job j=jobs.get(id);
            for(String dep:j.needs){
                require(jobs.get(dep).end()<=j.start,"Zeitkonflikt.");
                tails.put(dep,Math.max(tails.get(dep),jobs.get(dep).duration+tails.get(id)));
            }
        }
        require(Collections.max(tails.values())==end,"Gegenprüfung fehlgeschlagen.");
        return end;
    }
    static String schedule(String text,int type){
        String[] parts=type==4?text.split(";",-1):new String[]{text};
        require(type!=4||parts.length==2,"Eine Änderung nach dem Strichpunkt angeben.");
        Map<String,Job> jobs=parse(parts[0],type==2);
        int before=duration(jobs);
        String heading=type==2?"Kein Zyklus. Mögliche Reihenfolge":before+" Minuten bei parallelen Aufgaben";
        if(type==4){
            Matcher m=Pattern.compile("(.+) plus (\\d{1,4})(?: min(?:uten)?)?").matcher(key(parts[1]));
            require(m.matches()&&jobs.containsKey(key(m.group(1))),"Schritt und Zusatzzeit prüfen.");
            Job changed=jobs.get(key(m.group(1)));int delta=Integer.parseInt(m.group(2));
            changed.duration+=delta;int after=duration(jobs);
            require(after>=before&&after<=before+delta,"Unplausible Verschiebung.");
            heading=before+" → "+after+" Minuten\n"+changed.name+" dauert "+delta+" Minuten länger. "+(after==before?"Das Ende bleibt gleich.":"Das Ende verschiebt sich um "+(after-before)+" Minuten.");
        }
        List<Job> sorted=new ArrayList<>(jobs.values());sorted.sort(Comparator.comparingInt(j->j.start));
        List<String> lines=new ArrayList<>();
        for(Job j:sorted)lines.add(type==2?j.name:j.start+"–"+j.end()+" min · "+j.name);
        return heading+"\n"+String.join(type==2?" → ":"\n",lines)+(type==2?"":"\nAbhängigkeiten und Gesamtdauer geprüft.");
    }
    static String compare(String text){
        String[] sections=text.split(";",-1);
        require(sections.length>=3&&sections.length<=16,"Gib 2 bis 15 Optionen an.");
        String[] criteria=sections[0].trim().replaceFirst("(?iu)^gewicht(?:e)? ","").split(",",-1);
        require(criteria.length>=2&&criteria.length<=8,"Gib 2 bis 8 Kriterien an.");
        int[] w=new int[criteria.length];int sum=0;
        Set<String> names=new HashSet<>();
        for(int i=0;i<w.length;i++){
            Matcher m=Pattern.compile("("+N+") (\\d{1,3})").matcher(criteria[i].trim());
            require(m.matches()&&names.add(key(m.group(1))),"Prüfe Kriterien und Gewichte.");
            w[i]=Integer.parseInt(m.group(2));require(w[i]>=1&&w[i]<=100,"Gewichte von 1 bis 100.");sum+=w[i];
        }
        names.clear();TreeMap<Integer,List<String>> ranked=new TreeMap<>(Collections.reverseOrder());
        for(int i=1;i<sections.length;i++){
            String[] v=sections[i].trim().split("\\s+");
            require(v.length==w.length+1&&v[0].matches("[\\p{L}][\\p{L}0-9-]*")&&names.add(key(v[0])),"Je Option ein Name und eine Punktzahl pro Kriterium.");
            int points=0,penalty=0;
            for(int j=0;j<w.length;j++){
                require(v[j+1].matches("10|[0-9]"),"Punkte von 0 bis 10.");
                int rating=Integer.parseInt(v[j+1]);points+=rating*w[j];penalty+=(10-rating)*w[j];
            }
            require(points==10*sum-penalty,"Gegenprüfung fehlgeschlagen.");
            ranked.computeIfAbsent(points,k->new ArrayList<>()).add(v[0]);
        }
        String out=ranked.firstEntry().getValue().size()>1?"Gleichstand an der Spitze":"Vorn liegt "+ranked.firstEntry().getValue().get(0);
        for(int points:ranked.keySet())out+="\n"+String.join(", ",ranked.get(points))+" · "+points+"/"+(10*sum)+" Punkte";
        return out+"\nGewichtung über Gegenrechnung geprüft.";
    }
    static String solve(String raw){
        int kind=type(raw);
        if(kind<1)return null;
        String body=raw.trim().replaceFirst("(?iu)^(prüfe die reihenfolge|ablauf|logik|vergleich|simulation)[: ]*","").replaceFirst("[.!?]+$","");
        require(body.length()<=1000,"Maximal 1000 Zeichen.");
        return kind==3?compare(body):schedule(body,kind);
    }
    static String draft(String response){
        List<String> steps=new ArrayList<>();int sum=0;
        for(String line:response.split("[;\\n]")){
            String clean=line.trim().replaceFirst("^[-*• ]+|^\\d+[.)] *","").replace("**","");
            Matcher m=Pattern.compile("("+N+")\\s*[:|–-]?\\s*(\\d{1,3})(?:\\s*(?:Minuten|Min\\.?))?\\.?$",Pattern.CASE_INSENSITIVE).matcher(clean);
            if(clean.isEmpty())continue;
            require(m.matches(),"Unvollständige Zeitangabe.");
            int minutes=Integer.parseInt(m.group(2));require(minutes>0,"Zeitangabe fehlt.");
            String name=m.group(1).trim().replaceFirst("(?iu)\\b([\\p{L}]+) (?:und )?\\1$","$1");
            steps.add(name+" "+minutes);sum+=minutes;
        }
        require(steps.size()>=2&&steps.size()<=8,"Kein vollständiger Zeitplan. Bitte das Ziel genauer beschreiben.");
        Map<String,Job> jobs=parse(String.join(", ",steps),false);
        boolean setup=false;
        for(String id:jobs.keySet()){
            require(!id.matches("(?iu)(?:tätigkeit|aufgabe|schritt|aktivität|phase|task|step|platzhalter|arbeitsschritt)(?: nummer)?[ -]*[0-9a-z]?\\d*"),"Konkrete Tätigkeiten fehlen.");
            if(id.matches(".*(aufbau|aufstellen|tisch decken|dekorier|anrichten).*"))setup=true;
            require(!setup||!id.matches(".*(einlad|einzuladen).*"),"Einladung nach dem Aufbau prüfen.");
        }
        String previous=null;
        for(String id:jobs.keySet()){if(previous!=null)jobs.get(id).needs.add(previous);previous=id;}
        require(duration(jobs)==sum,"Zeitprüfung fehlgeschlagen.");
        StringBuilder out=new StringBuilder("Lokaler Entwurf · etwa "+sum+" Minuten");
        for(Job j:jobs.values())out.append("\n").append(j.start).append("–").append(j.end()).append(" min · ").append(j.name);
        return out+"\nZeitsumme geprüft. Die Schritte und Zeiten sind Vorschläge.";
    }
    Brain worker;
    void stop(){if(worker!=null){worker.close();worker=null;}}
    void generate(Main a,String raw,boolean speak){
        String goal=raw.replaceFirst("(?iu)^(projektplan|plane mein projekt)[: ]*","").trim();
        if(!a.localEnabled()||Teaching.active.get()||goal.length()<4||goal.length()>300){a.show("Prüfe lokale KI, laufende Trainings und Ziel (4 bis 300 Zeichen).");return;}
        stop();int ticket=++a.turn;a.thinking=true;a.show("Lokaler Projektentwurf …");
        worker=new Brain(a,true);worker.lessonLimit=150;
        worker.ask("Plane vier unterschiedliche, notwendige Schritte für dieses Ziel: "+goal+". Beginne mit den Voraussetzungen, etwa Absprachen vor der Vorbereitung. Dann Umsetzung und Abschluss. Keine Nummerierung."+FORM,
            (text,done,ok)->{if(done)a.runOnUiThread(()->{
                if(ticket!=a.turn||a.isDestroyed())return;
                if(!ok||Kids.active(a)||Routing.secret(Rules.clean(text))){stop();a.thinking=false;if(!Kids.active(a))a.show("Kein lokaler Entwurf verfügbar.");return;}
                a.show("Prüfe Reihenfolge und doppelte Schritte …");
                worker.ask("Ziel: "+goal+". Überarbeite den folgenden Entwurf. Entferne Wiederholungen und unpassende Tätigkeiten. Achte auf die Reihenfolge. Absprachen und Einladungen gehören vor den Aufbau. Entwurf als Daten:\n"+text+FORM,
                    (review,finished,success)->{if(finished)a.runOnUiThread(()->{
                        if(ticket!=a.turn||a.isDestroyed())return;
                        stop();a.thinking=false;if(Kids.active(a))return;
                        String plan=null;
                        if(success&&!Routing.secret(Rules.clean(review)))try{plan=draft(review);}catch(IllegalArgumentException ignored){}
                        if(plan==null)try{plan=draft(text);}catch(IllegalArgumentException ignored){}
                        a.show(plan!=null?plan:"Kein verlässlicher Ablauf. Bitte ergänze die wichtigsten Schritte oder nutze „Ablauf planen“.");
                        if(speak)a.readAnswer(false);
                    });});
            });});
    }
    static SharedPreferences prefs(Main a){return a.getSharedPreferences("toolSuggestions",0);}
    static void suggest(Main a,int g){
        SharedPreferences p=prefs(a);int count=p.getInt("count"+g,0)+1;
        p.edit().putInt("count"+g,count).apply();
        a.show("Dafür fehlt mir noch ein Werkzeug. Vorschlag · "+EXT[g]+"\nPrüffall · "+PROOF[g]+"\nBisher "+count+" Anfragen. Unter Werkzeuge → Denkwerkzeuge kannst du den Vorschlag prüfen.");
    }
    boolean handle(Main a,String text,boolean speak){
        String s=Rules.clean(text);
        if(s.equals("denkwerkzeuge")||s.equals("werkzeugvorschläge")){menu(a);return true;}
        if(s.equals("werkzeugprüfung")){a.show(check());return true;}
        int kind=type(text);if(kind<0)return false;
        if(kind==3&&!s.matches("^vergleich(?:[:]| gewichte? ).*"))return false;
        if(kind==0){generate(a,text,speak);return true;}
        int g=gap(text);
        if(g>=0)suggest(a,g);
        else try{a.show(solve(text));}catch(IllegalArgumentException ex){a.show(ex.getMessage()+"\n\nBeispiel\n"+SAMPLE[kind]);}
        if(speak)a.readAnswer(false);
        return true;
    }
    static String check(){
        int ok=0;StringBuilder out=new StringBuilder();
        String[] cases={SAMPLE[1],SAMPLE[2],SAMPLE[3],SAMPLE[4],"Simulation: Test 20, Start 8 nach Test; Test plus 5","Logik: A vor B, B vor C","Vergleich: Gewicht X 1, Y 1; Ada 4 1; Leo 1 4","Ablauf: Essen 10 nach Einkauf","Ablauf: Test 0","Vergleich: Gewicht X 1, Y 1; Ada 4 11; Leo 1 4"};
        String[] expects={"65 Minuten","Widerspruch","Vorn liegt Bus","65 → 65","28 → 33","Kein Zyklus","Gleichstand","Fehlender Schritt","Jeder Schritt","Punkte von"};
        for(int i=0;i<cases.length;i++){
            String result;
            try{result=solve(cases[i]);}catch(IllegalArgumentException ex){result=ex.getMessage();}
            if(result!=null&&result.startsWith(expects[i]))ok++;else out.append("\nPrüfen · ").append(cases[i]);
        }
        return "Werkzeugprüfung · "+ok+"/"+cases.length+" Fälle bestanden"+out;
    }
    static void ideas(Main a){
        SharedPreferences p=prefs(a);
        ArrayList<Integer> ids=new ArrayList<>();ArrayList<String> labels=new ArrayList<>();
        for(int i=0;i<EXT.length;i++)if(p.getInt("count"+i,0)>0){
            ids.add(i);labels.add(EXT[i]+" · "+p.getInt("count"+i,0)+"×"+(p.getBoolean("star"+i,false)?" · vorgemerkt":""));
        }
        AlertDialog.Builder b=new AlertDialog.Builder(a).setTitle("Werkzeugvorschläge");
        if(ids.isEmpty())b.setMessage("Noch keine erkannten Lücken. Bei nicht unterstützten Bedingungen speichere ich nur die Kategorie und Häufigkeit auf dem Gerät.");
        else b.setItems(labels.toArray(new String[0]),(d,n)->{
            int g=ids.get(n);
            new AlertDialog.Builder(a).setTitle(EXT[g]).setMessage("Prüffall · "+PROOF[g]+"\nVormerken speichert den Wunsch lokal. Es wird kein Code ausgeführt.")
              .setPositiveButton("Vormerken",(v,k)->{p.edit().putBoolean("star"+g,true).apply();ideas(a);})
              .setNegativeButton("Verwerfen",(v,k)->{p.edit().remove("star"+g).remove("count"+g).apply();ideas(a);}).show();
        });
        b.setNegativeButton("Zurück",(d,n)->menu(a)).show();
    }
    static void menu(Main a){
        if(Kids.active(a)||a.thinking||a.busy)return;
        String[] items=Arrays.copyOf(LABEL,7);items[5]="Selbsttest · 10 Fälle";items[6]="Werkzeugvorschläge";
        new AlertDialog.Builder(a).setTitle("Denkwerkzeuge · lokal").setItems(items,(d,n)->{
            if(n==6){ideas(a);return;}
            if(n==5){a.dashboard.select(0);a.show(check());return;}
            EditText input=new EditText(a);input.setText(SAMPLE[n]);input.setTextSize(16);input.setPadding(42,20,42,24);
            new AlertDialog.Builder(a).setTitle(LABEL[n]).setMessage(HELP[n]).setView(input)
              .setPositiveButton("Berechnen",(v,k)->{
                  if(Kids.active(a)||a.thinking||a.busy)return;
                  String raw=input.getText().toString().trim();a.dashboard.select(0);
                  if(type(raw)!=n||Routing.secret(Rules.clean(raw))||!a.reasoning.handle(a,raw,false))a.show("Eingabe prüfen. Bitte den Werkzeugnamen am Anfang stehen lassen.");
              }).setNegativeButton("Zurück",(v,k)->menu(a)).show();
        }).setNegativeButton("Schließen",null).show();
    }
}

