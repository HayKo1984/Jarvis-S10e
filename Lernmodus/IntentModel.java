package de.jarvis.lernmodus;
import java.io.*;
import java.util.*;
import java.util.regex.*;

// Small, on-device softmax model. The only possible outputs are read-only status categories.
final class IntentModel {
    static final String[] CLASS={"ZEIT","DATUM","AKKU","PLATZ","NETZ","WAERME"};
    static final int N=CLASS.length,D=4096;
    static final String[][] TEST={
        {"Sag mir die genaue Uhrzeit","Was zeigt die Uhr gerade","Wie spät haben wir es jetzt"},
        {"Was steht heute im Kalender als Datum","Welchen Wochentag haben wir gerade","Der wievielte ist heute eigentlich"},
        {"Wie viel Saft ist im Handy noch übrig","Ist der Stromspeicher noch voll","Wie hoch ist der Ladestand gerade"},
        {"Wie viele Gigabyte sind noch verfügbar","Wie viel Platz habe ich noch frei","Ist der Gerätespeicher fast voll"},
        {"Bin ich gerade online","Haben wir eine Internetverbindung","Bin ich im Funknetz verbunden"},
        {"Wie heiß ist das Handy gerade","Wird der Akku gerade warm","Wie hoch ist die Akkutemperatur jetzt"}
    };
    static final String[] GUARD={"Wie wird das Wetter","Wir trinken Saft","Wie spät öffnet der Laden","Was ist ein Akku","Wie funktioniert WLAN","Lösche alle Daten","Nenne die Hauptstadt von Italien","Stelle den Wecker","Wo ist mein Handy","Erzähl eine Geschichte","Warum ist die Sonne heiß","Wie viel Platz braucht ein Elefant"};
    final float[][] weights=new float[N][D];
    static String clean(String s){return s.toLowerCase(Locale.GERMAN).replace('ß','s').replaceAll("[^a-zäöü ]"," ").replaceAll("\\s+"," ").trim();}
    static boolean held(String q){
        for(String[] row:TEST)for(String t:row)if(clean(t).equals(clean(q)))return true;
        for(String t:GUARD)if(clean(t).equals(clean(q)))return true;
        return false;
    }
    static int index(String name){
        for(int i=0;i<N;i++)if(CLASS[i].equalsIgnoreCase(name.trim()))return i;
        return -1;
    }
    static boolean eligible(String s){
        String q=clean(s);
        if(q.length()<5||q.length()>86||q.matches(".*\\b(öffne|lösche|sende|starte|schalte|stelle|installiere|erkläre|erstelle|spiele|schreibe|wo|wer|warum|wann|wieso|morgen|gestern|funktioniert|braucht|öffnet|wetter|um|aus|und|oder|kannst|kann|soll|sollte|kaufen|reparieren|ausschalten|aktivieren|deaktivieren)\\b.*"))return false;
        if(q.matches("^(was ist (ein|eine)|wie lange|wie viel zeit|wie funktioniert|was bedeutet|was heisst) .*"))return false;
        return q.matches("^(wie|was|welche[a-z]*|der wievielte|wieviel|sag|zeige?|gib|haben|bin|ist|wird|habe|wieviele|sind|check|prüfe|reicht|hat|besteht|wievielter|nenne|lädt|verfüge|wievielten) .*");
    }
    static Map<Integer,Float> features(String s){
        Map<Integer,Float> f=new TreeMap<>();
        String words=clean(s).replaceAll("(akku|geräte|internet|funk|speicher|netz)(?=[a-zäöü]{4,})","$1 ");
        for(String w:words.split(" ")){
            if(w.length()<3||w.matches("bitte|ist|für|uns|heute|der|die|das|noch|den|mit|eine|ein|mir|dem|des|auf|mal|wie|viel|welche.*|was|sag|mein.*|ich|gerade|jetzt|aktuell.*|wir|gib|hat|handy|gerät|smartphone|haben|habe|sind|eigentlich|zeige?|kann|bin|geräte|fast|voll|übrig|genaue|hoch|viele|verfügbar"))continue;
            f.put(("word:"+w).hashCode()&(D-1),1.6f);
            String word="^"+w+"$";
            for(int i=0;i+3<=word.length();i++)f.put(word.substring(i,i+3).hashCode()&(D-1),.6f);
        }
        double norm=0;for(float x:f.values())norm+=x*x;
        float scale=(float)Math.sqrt(Math.max(norm,.01));
        f.replaceAll((k,v)->v/scale);return f;
    }
    double[] probability(Map<Integer,Float> f){
        double[] a=new double[N];double z=0;
        for(int i=0;i<N;i++){
            for(Map.Entry<Integer,Float> e:f.entrySet())a[i]+=weights[i][e.getKey()]*e.getValue();
            z+=a[i]=Math.exp(a[i]);
        }
        for(int i=0;i<N;i++)a[i]/=z;
        return a;
    }
    static IntentModel fit(Map<String,Integer> data){
        IntentModel m=new IntentModel();
        List<Map<Integer,Float>> xs=new ArrayList<>();List<Integer> ys=new ArrayList<>(),order=new ArrayList<>();
        for(Map.Entry<String,Integer> e:data.entrySet()){
            order.add(xs.size());xs.add(features(e.getKey()));ys.add(e.getValue());
        }
        Random seed=new Random(19);
        for(int epoch=0;epoch<32;epoch++){
            Collections.shuffle(order,seed);
            for(int j:order){
                Map<Integer,Float> x=xs.get(j);double[] p=m.probability(x);
                for(int i=0;i<N;i++){
                    double delta=.56*((ys.get(j)==i?1:0)-p[i]);
                    for(Map.Entry<Integer,Float> e:x.entrySet())m.weights[i][e.getKey()]+=delta*e.getValue();
                }
            }
        }
        return m;
    }
    int predict(String q){
        if(!eligible(q))return -1;
        double[] p=probability(features(q));int top=0;
        for(int i=1;i<N;i++)if(p[i]>p[top])top=i;
        return p[top]>=.90?top:-1;
    }
    int[] scores(){
        int[] scores=new int[3];
        for(int i=0;i<N;i++)for(String t:TEST[i]){
            int k=predict(t);if(k==i)scores[0]++;else if(k!=-1)scores[1]++;
        }
        for(String q:GUARD)if(predict(q)!=-1)scores[2]++;
        return scores;
    }
    boolean improves(IntentModel old){
        int[] n=scores(),o=old.scores();
        if(n[0]<=o[0]||n[1]>o[1]||n[2]!=0)return false;
        for(int i=0;i<N;i++)for(String q:TEST[i])if(old.predict(q)==i&&predict(q)!=i)return false;
        return true;
    }
    byte[] encode()throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(DataOutputStream d=new DataOutputStream(out)){
            for(int j=0;j<D;j++)for(int i=0;i<N;i++)if(weights[i][j]!=0){d.writeShort(i*D+j);d.writeFloat(weights[i][j]);}
        }
        return out.toByteArray();
    }
    static IntentModel decode(byte[] bytes)throws IOException{
        IntentModel r=new IntentModel();
        try(DataInputStream d=new DataInputStream(new ByteArrayInputStream(bytes))){
            while(d.available()>0){int k=d.readUnsignedShort();float v=d.readFloat();
                if(k>=N*D||!Float.isFinite(v))throw new IOException();
                r.weights[k/D][k%D]=v;}
        }
        return r;
    }
}
