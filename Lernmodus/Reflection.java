package de.jarvis.lernmodus;
import android.content.*;
import java.util.*;

final class Reflection {
    static final int ID=401;
    static final long DAY=86400000L;
    // Never included in teacher messages, saved prompts or hints.
    static final String[][] CHECK={
      {"Alle Trams sind Fahrzeuge. Ist jedes Fahrzeug eine Tram?|Nein|Ja","Kein Fisch ist ein Baum. Eine Eiche ist ein Baum. Ist sie ein Fisch?|Nein|Ja"},
      {"Du hast Meter mit Zentimetern verwechselt. Was tun?|Einheiten angleichen und neu rechnen|Ergebnis runden","Du hast zwei Personen verwechselt. Was zuerst prüfen?|Zuordnung der Namen|Anzahl der Wörter"},
      {"Nach einem Plakat steigen Verkäufe. Beweis für seine Wirkung?|Nein|Ja","Hohe Temperaturen und hohe Limonadenverkäufe. Was zusätzlich prüfen?|Jahreszeit|Schriftart der Tabelle"},
      {"Seit einem Wechsel der Fernbedienung reagiert nur ein Gerät nicht. Was zuerst testen?|Alte Fernbedienung ausprobieren|Alle Geräte ersetzen","Beim Drucken fehlt nur Blau. Was zuerst prüfen?|Blauen Farbstand|Papierformat"},
      {"Die Stichprobe ist winzig. Wie sicher ist eine Verallgemeinerung?|Unsicher|Garantiert","Ein Messwert fehlt. Was tun?|Lücke benennen|Wert als gemessen ausgeben"},
      {"Ein Lager bearbeitet die älteste Bestellung zuerst. Was passt dazu?|Warteschlange|Tellerstapel","Ein Editor nimmt die letzte Eingabe zuerst zurück. Welches Prinzip?|Stapel|Losverfahren"},
      {"Erfinde einen Rhythmus ohne Ton. Was passt?|Lichtzeichen|Trommeln","Ein Spiel ohne Gegenstände. Was passt?|Pantomime|Kartenspiel"},
      {"Welcher Vergleich prüft die Haltbarkeit zweier Stifte fair?|Gleiche Strichlänge|Unterschiedliche Schreibdauer ohne Messung","Welches Ziel lässt sich direkt messen?|Zeit bis zum Start|Einfach besser"},
      {"Welche Vermutung ist überprüfbar?|Der Akku hält im Flugmodus länger|Magie ist immer unsichtbar","Nur der Standort soll getestet werden. Was bleibt gleich?|Messgerät|Standort"},
      {"Welche Quelle für ein Wahlergebnis ist direkter?|Amtliches Endergebnis|Kommentar ohne Quelle","Drei Zeitungen kopieren dieselbe Meldung. Wie viele unabhängige Ursprünge?|Einer|Drei"},
      {"Was verbindet Wind und Strom im Windpark?|Drehung des Generators|Farbe des Turms","Warum hilft ein Deckel beim Warmhalten?|Weniger Wärmeverlust|Mehr Masse des Tisches"},
      {"Alle Befragten stammen aus einer Schulklasse. Was ist begrenzt?|Übertragbarkeit|Lesbarkeit","Was macht eine Messung nachvollziehbar?|Dokumentiertes Verfahren|Unbekannte Einheit"},
      {"Eine Lieferung könnte ausfallen. Was vorbereiten?|Alternative Bezugsquelle|Ausfall ausschließen","Was macht eine Prognose prüfbar?|Annahmen offenlegen|Gewissheit behaupten"},
      {"Was kommt vor einem Anstrich?|Untergrund vorbereiten|Endabnahme","Welcher Meilenstein ist eindeutig?|Prototyp besteht Test|Irgendwann verbessern"},
      {"Maximal 30 Euro, günstigste passende Option. Was wählen?|28 Euro|31 Euro","Nur heute lieferbar ist zulässig. Was wählen?|Heute für acht Euro|Morgen für drei Euro"},
      {"Welche Eingabe prüft eine Division am Rand?|Divisor null|Divisor zehn","Wie einen Fehler zuverlässig nachstellen?|Kleiner reproduzierbarer Test|Zufällig Code ändern"},
      {"Stationen schaffen 14 und 6 Stück je Stunde. Wo liegt der Engpass?|Bei sechs|Bei vierzehn","Zeit halbiert, Fehler verdreifacht. Was mitbewerten?|Nacharbeit|Logo"},
      {"Eine Erinnerung hat kein Datum. Was tun?|Datum erfragen|Heute annehmen","Nur vormittags verfügbar. Wann planen?|Neun Uhr morgens|Drei Uhr nachmittags"},
      {"Ein Freund will nur erzählen. Was hilft?|Zuhören|Sofort Lösungen vorgeben","Jemand schweigt. Was ist angemessen?|Vorsichtig nachfragen|Ärger unterstellen"},
      {"Wie prüft ein zweites Modell unabhängig?|Mit der Originalaufgabe starten|Erstes Urteil kopieren","Widersprüchliche Ergebnisse. Was zählt?|Prüfbare Belege|Längere Antwort"}
    };
    static int priority(int runs,int score,int miss,int last){
        if(runs<=0||score<0||score>4)return 0;
        return (4-score)*10+Integer.bitCount(miss&3)*4+(last<0?0:Math.max(0,last-score)*3);
    }
    static int target(SharedPreferences p){
        int winner=-1,high=0,fewest=Integer.MAX_VALUE;
        long now=System.currentTimeMillis();
        for(int i=0;i<CHECK.length;i++){
            if(p.getLong("reflectDue"+i,0)>now)continue;
            int rank=priority(p.getInt("runs"+i,0),p.getInt("score"+i,-1),p.getInt("freeMiss"+i,0),p.getInt("reflectBefore"+i,-1));
            int visits=p.getInt("reflectRound"+i,0);
            if(rank>0&&(visits<fewest||visits==fewest&&rank>high)){winner=i;high=rank;fewest=visits;}
        }
        return winner;
    }
    static int choose(int regular,int plan,int turn,int weakness,int open){
        if(plan>=0)return regular;
        if(turn%2==0&&weakness>=0)return ID;
        if(turn==3&&open>=0)return open;
        return regular;
    }
    static int schedule(SharedPreferences p){
        int regular=Academy.scheduled(p);
        if(!p.getBoolean("reflectOn",true))return regular;
        int open=-1;
        for(int i=0;i<CHECK.length;i++)if(!p.contains("score"+i)){open=i;break;}
        return choose(regular,Council.pending(p),p.getInt("reflectCycle",0),target(p),open);
    }
    static int paired(int responses){
        int mask=0;
        for(int j=0;j<6;j++)if(((responses>>(2*j))&3)==3)mask|=1<<j;
        return mask;
    }
    static boolean accept(int before,int after){
        int a=paired(before),b=paired(after);
        return (before&~after)==0&&Integer.bitCount(b&15)>=3&&Integer.bitCount(b)>Integer.bitCount(a)
            &&(b&48)==48;
    }
    static String stats(int responses){
        int mask=paired(responses);
        return Integer.bitCount(mask&15)+"/4 Kernfälle, "+Integer.bitCount(mask&48)+"/2 Transferfälle, "+Integer.bitCount(responses)+"/12 Antworten";
    }
    static int exam(Teaching t,int i,String hint,String label)throws Exception{
        int result=0;
        for(int j=0;j<6;j++){
            String triple=j<4?Academy.rows[i][4+j]:CHECK[i][j-4];
            for(int k=0;k<2;k++){
                t.progress.accept(label+" · "+(2*j+k+1)+"/12");
                String reply=t.local(Coaching.task(triple,(j+k)%2==1,hint));
                if(Coaching.clean(reply).equals(Coaching.clean(triple.split("[|]")[1])))result|=1<<(2*j+k);
            }
        }
        t.entry(Teaching.SYSTEM,label+" · "+stats(result));
        return result;
    }
    static String diagnosis(int x){
        int changed=0;
        for(int j=0;j<6;j++)if(Integer.bitCount((x>>(2*j))&3)==1)changed++;
        return stats(x)+". Bei "+changed+" Fällen war nur eine der beiden Reihenfolgen richtig.";
    }
    static String train(Teaching t)throws Exception{
        t.check();
        int model=LocalModels.primary(t.app);
        SharedPreferences p=Academy.prefs(t.app);
        int i=target(p);
        if(i<0)return "Keine gemessene Schwäche ohne laufende Übungspause.";
        String[] row=Academy.rows[i];
        t.student.lessonLimit=48;
        t.title=Teaching.time("dd.MM.yyyy · HH:mm")+" · Selbstprüfung · "+row[0];
        String active=p.getString("example"+i,Academy.method(i,p.getInt("method"+i,0)));
        t.entry(Teaching.SYSTEM,"Ausgewählt nach bisherigen Ergebnissen · "+row[0]+" "+p.getInt("score"+i,0)+"/4. Geprüft wird das lokale Sprachmodell mit zwei Antwortreihenfolgen.");
        int base=exam(t,i,active,"Ausgangslage"),best=base;
        String source="",data="";
        String diagnosis=diagnosis(base);
        String tracked="";boolean gained=false;
        StringBuilder report=new StringBuilder(row[0]+" · "+diagnosis);
        if(base!=4095){
            int round=p.getInt("reflectRound"+i,0);
            String prompt=Team.lesson(i)+"Hilf einem kleinen Sprachmodell im Fach "+row[0]+". "+diagnosis+" Übung mit Musterantwort: "+Coaching.sample(i)+
                " Gib einen allgemeinen methodischen Merksatz, keine Lösung. Nur eine Zeile IDEE| gefolgt von 12 bis 95 deutschen Buchstaben und Leerzeichen.";
            String advice="",nvKey="";
            int teacher=-1;
            for(int n=0;n<3;n++){
                int k=(round+n)%3;
                if(!t.hub.available(k))continue;
                t.check();
                int specialist=k==0?Director.choose(t.app,i):-1;
                if(k==0&&specialist<0)continue;
                if(specialist>=0)nvKey=Director.key(i,specialist);
                String name=Providers.NAMES[k]+" · "+(specialist>=0?Director.ID[specialist]:t.hub.model(k));
                t.entry("Jarvis an "+name,prompt);
                try{
                    String reply=specialist>=0?t.hub.ask(k,prompt,true,Director.ID[specialist]):t.hub.ask(k,prompt,true);
                    t.check();
                    if(t.hub.available(k)&&reply.length()<=1000&&!reply.contains("<think")&&!Routing.secret(Rules.clean(reply))){
                        t.entry(name,reply);
                        advice=Coaching.rule(reply);
                        teacher=k;
                    }
                }catch(InterruptedException e){throw e;}
                catch(Exception e){t.entry(Teaching.SYSTEM,Providers.error(e));}
                finally{Academy.meter(p,k,t.hub.reportedTokens);}
                break;
            }
            String local=Coaching.worked(i,round%2==0);
            for(String proposal:new String[]{advice,local}){
                if(proposal.isEmpty()||proposal.equals(active)||best==4095)continue;
                String label=proposal.equals(local)?"Lokales Lernbeispiel":Providers.NAMES[teacher];
                int x=exam(t,i,proposal,label);
                if(teacher==0&&!proposal.equals(local)){tracked=nvKey;gained=accept(base,x);}
                report.append("\n").append(label).append(" · ").append(stats(x));
                if(accept(base,x)&&Integer.bitCount(paired(x))>Integer.bitCount(paired(best))){
                    best=x;data=proposal;source=label;
                }
            }
        }
        t.check();
        if(model!=LocalModels.primary(t.app))throw new InterruptedException();
        SharedPreferences.Editor edit=p.edit();
        if(!tracked.isEmpty()){
            edit.putInt(tracked+"tests",p.getInt(tracked+"tests",0)+1);
            if(gained&&source.equals(Providers.NAMES[0]))edit.putInt(tracked+"wins",p.getInt(tracked+"wins",0)+1);
        }
        if(!data.isEmpty())edit.putString("example"+i,data).putString("solution"+i,Coaching.sample(i)).remove("method"+i);
        report.append("\n").append(source.isEmpty()?"Keine Strategie geändert.":"Übernommen · "+source);
        int runs=p.getInt("runs"+i,0);
        String history=Teaching.time("dd.MM.yyyy HH:mm")+" · "+report+"\n"+p.getString("history"+i,"");
        edit.putInt("reflectBefore"+i,Integer.bitCount(paired(base)&15)).putInt("reflectRound"+i,p.getInt("reflectRound"+i,0)+1)
            .putLong("reflectDue"+i,System.currentTimeMillis()+DAY*(source.isEmpty()?2:1))
            .putString("reflectReport",report.toString()).putString("history"+i,history.substring(0,Math.min(3000,history.length())))
            .putInt("score"+i,Integer.bitCount(paired(best)&15)).putInt("runs"+i,runs+1);
        if(!edit.commit())throw new java.io.IOException();
        t.entry(Teaching.SYSTEM,report.toString());
        return report.toString();
    }
    static void menu(Main a){
        if(Kids.active(a))return;
        SharedPreferences p=Academy.prefs(a);
        boolean on=p.getBoolean("reflectOn",true);
        int i=target(p),open=0;
        for(int n=0;n<CHECK.length;n++)if(!p.contains("score"+n))open++;
        String note=(i<0?"Kein offenes Defizit ohne Übungspause.":"Nächstes Ziel · "+Academy.rows[i][0]+" · "+p.getInt("score"+i,0)+"/4")+
            "\nNoch ungeprüft · "+open+" von "+CHECK.length+"\n\nIm automatischen Akademielauf wechseln sich Selbstprüfung und regulärer Unterricht ab. Ein Direktionsplan hat Vorrang. Jeder vierte freie Akademietermin ist für ein ungeprüftes Fach reserviert. Unter den Schwächen haben seltener geprüfte Fächer Vorrang. Pro Selbstprüfung höchstens eine Lehreranfrage mit Übungsbeispiel und Fehlerstatistik."+
            "\n\n"+p.getString("reflectReport","Noch keine Selbstprüfung.");
        new android.app.AlertDialog.Builder(a).setTitle("Selbstprüfung · "+LocalModels.NAME[LocalModels.primary(a)]).setMessage(note)
          .setNeutralButton(on?"Automatik aus":"Automatik an",(d,n)->{p.edit().putBoolean("reflectOn",!on).apply();menu(a);})
          .setNegativeButton("Protokoll",(d,n)->Teaching.logs(a)).setPositiveButton("Jetzt prüfen",(d,n)->Teaching.start(a,ID)).show();
    }
}
