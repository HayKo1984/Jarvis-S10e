package de.jarvis.lernmodus;
import android.content.*;
import java.util.*;

final class Goals {
    static final String[] TOPICS={"Uhrzeit","Datum und Wochentag","Akkuladung","freier Speicherplatz","Internetverbindung","Akkutemperatur"};
    static final String[] WORDS={"Zeiger und Uhr","Kalender und Wochentag","Saft und Ladestand","Platz und Gigabyte","online und Empfang","warm und heiß"};
    static final String[] SIGNAL={"uhr|uhrzeit|spät|stundenzeiger","datum|kalender|wochentag","akku|saft|ladestand|batterie|akkustand","speicher|speicherplatz|platz|gigabyte|gerätespeicher","online|internet|verbindung|netzwerk|wlan|internetverbindung","warm|heiß|heiss|temperatur|akkutemperatur"};
    static int signal(String s){
        if(!IntentModel.eligible(s))return -1;
        int mask=0;
        for(int i=0;i<6;i++)if(s.matches(".*\\b("+SIGNAL[i]+")\\b.*"))mask|=1<<i;
        if((mask&32)!=0)mask&=~4;
        return Integer.bitCount(mask)==1?Integer.numberOfTrailingZeros(mask):-1;
    }
    static void miss(Context c,String s){
        if(!Teaching.enabled(c)||!Teaching.prefs(c).getBoolean("use",true))return;
        int k=signal(s);if(k<0)return;
        SharedPreferences p=Teaching.prefs(c);
        p.edit().putInt("miss"+k,Math.min(20,p.getInt("miss"+k,0)+1)).apply();
    }
    final int[] hits=new int[6],miss=new int[6];
    final int focus;
    Goals(IntentModel m,int[] counts,int start){
        int best=-1,winner=0;
        for(int j=0;j<6;j++){
            int i=(j+start)%6;
            for(String q:IntentModel.TEST[i])if(m.predict(q)==i)hits[i]++;
            miss[i]=counts[i];
            int rank=3-hits[i]+Math.min(4,miss[i])*2;
            if(rank>best){best=rank;winner=i;}
        }
        focus=winner;
    }
    static Goals next(SharedPreferences p,IntentModel m){
        int[] counts=new int[6];
        for(int i=0;i<6;i++)counts[i]=p.getInt("miss"+i,0);
        return new Goals(m,counts,p.getInt("start",0));
    }
    String goal(){
        return "Ich übe das Thema "+TOPICS[focus]+". Bisher erkenne ich "+hits[focus]+" von 3 Testfragen. Im Alltag war ich hier "+miss[focus]+" Mal unsicher.";
    }
    static String overview(Context c){
        SharedPreferences p=Teaching.prefs(c);
        Goals g=next(p,Teaching.stored(c));
        StringBuilder b=new StringBuilder(Teaching.enabled(c)?"Nächstes Ziel":"Training pausiert · nächstes Ziel");
        b.append("\n").append(g.goal()).append("\n\nErkannte Testfragen");
        for(int i=0;i<6;i++)b.append("\n").append(TOPICS[i]).append(" · ").append(g.hits[i]).append("/3");
        return b+"\n\nOffene Wissensfragen für die Websuche · "+Learning.gaps(c).size()+"\n\n"+p.getString("lastGoal","");
    }
    static int[] pair(IntentModel m,String s){
        String[] parts=s.split(" und ",-1);
        if(parts.length!=2)return null;
        int a=m.predict(parts[0]),b=m.predict(parts[1]);
        if(a<0||b<0||a==b||signal(parts[0])!=a||signal(parts[1])!=b)return null;
        return new int[]{a,b};
    }
    static boolean combined(Main a,String s){
        if(!s.contains(" und ")||Kids.active(a)||!Learning.config(a).getBoolean("qwen",true)
            ||!Teaching.prefs(a).getBoolean("use",true)||a.getSharedPreferences("workflows",0).contains("task:"+s))return false;
        int[] ids=pair(Teaching.stored(a),s);if(ids==null)return false;
        String x=Workflows.value(a,ids[0]),y=Workflows.value(a,ids[1]);
        if(x.isEmpty()||y.isEmpty()||x.contains("nicht verfügbar")||y.contains("nicht verfügbar"))return false;
        a.show(x+"\n"+y);a.sources.setText("Lokal gelernt · Doppelfrage");a.sources.setVisibility(android.view.View.VISIBLE);return true;
    }
}
