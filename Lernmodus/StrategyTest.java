package de.jarvis.lernmodus;
import java.util.*;
import static de.jarvis.lernmodus.Strategy.*;
class StrategyTest {
    static final String[] proofs={"A B - C D * - 0 MAX E UP","A B - C D * - 0 MAX E UP C +","A B - C MOD","A B - C DIV","B A - 0 MAX C A B - 0 MAX C MOD - C MOD +","A C + B D + MAX E +"};
    static void ok(boolean b,String label){if(!b)throw new AssertionError(label);}
    static void test(String text,long expected){
        Composition d=Composition.parse(text);
        ok(d!=null,text);
        Workpad w=d.run(proofs[d.goal.ordinal()],text+" Nur die Zahl.");
        ok(w!=null&&w.answer.equals(""+expected),text+" "+Arrays.toString(d.f)+" "+(w!=null?w.answer:"-"));
    }
    public static void main(String[] args){
        Random rnd=new Random(759);
        String combined=TOTAL.extend(proofs[0]);
        ok(combined!=null&&TOTAL.verifyFresh(combined),"compose");
        ok(TOTAL.extend("0")==null,"reject");
        for(Strategy k:values()){
            String rule=proofs[k.ordinal()];
            ok(k.issue(rule)==null,k.name());
            for(String bad:new String[]{"0","B","A A DIV","-","A 0 UP","A D *","A B -","A B MAX C +","file:","A A * A * A * A *"})ok(k.issue(bad)!=null,bad);
            for(int i=0;i<2000;i++){
                long[] f=k.sample(rnd,i);
                long v=k.eval(rule,f);
                ok(k.valid(v,f)&&!k.valid(v+1,f)&&!k.valid(v-1,f),k.name()+i);
            }
        }
        test("Ich habe 47 Karten. Pro Seite passen 6 Karten. Wie viele Seiten brauche ich?",8);
        test("Ich habe 47 Karten. Pro Seite passen 6 Karten. Wie viele Karten bleiben übrig?",5);
        test("Ich habe 47 Karten. Pro Seite passen 6 Karten. Wie viele volle Seiten gibt es?",7);
        test("Für 13 Kinder stehen 2 Autos mit je 5 Plätzen bereit. Wie viele weitere Autos brauche ich?",1);
        test("48 Bücher. 7 sind schon verpackt. Pro Kiste passen 4 Bücher. Wie viele Kisten fehlen?",11);
        test("Die erste Fahrt ist um 08:15. Alle 12 Minuten fährt ein Bus. Ich komme um 09:14 an. Wie lange muss ich warten?",1);
        test("Ich komme um 07:31 an. Die erste Fahrt ist um 08:15. Alle 12 Minuten fährt ein Bus. Wie lange muss ich warten?",44);
        test("A und B starten gleichzeitig. A benötigt 30 Minuten, B dauert 29 Minuten. Nach B kommen 6 Minuten dazu. Wie lange dauert alles?",35);
        test("Ich habe 7 blaue und 15 rote Bälle. Sie dürfen gemischt werden. Pro Kiste passen 8 Bälle. Wie viele Kisten brauche ich?",3);
        test("Wir haben 5 Kanister mit je 3 Liter Wasser. Wie viele 400-ml-Flaschen lassen sich vollständig füllen?",37);
        test("4 Säcke zu je 2 kg Mehl. Wie viele 300-g-Tüten sind nötig?",27);
        test("Ich habe 7 Stifte und 9 Stifte. Pro Schachtel passen 3 Stifte. Wie viele volle Schachteln bekomme ich?",5);
        test("Presse und Walze starten parallel. Die Presse läuft 16 Minuten, die Walze 13 Minuten. Nach der Walze folgen 9 Minuten Nacharbeit. Nach wie vielen Minuten ist alles fertig?",22);
        for(String bad:new String[]{"4 Säcke zu je 2 kg Mehl. Wie viele 300-ml-Tüten sind nötig?", "4 Säcke zu je 2 kg Mehl. Wie viele 0-g-Tüten sind nötig?","4 Kisten und 2 Personen. Je Auto passen 5 Personen. Wie viele Autos?", "Ich habe 44 Kisten. Wie viele Äpfel habe ich?","Die Bahn kommt alle 10 Minuten. Wie lange muss ich warten?","Ein Bus fährt alle 8 Minuten ab 09:62. Ich komme um 08:00. Wie lange muss ich warten?","49 Leute. Pro Tisch 0 Sitze. Wie viele Tische?","Recherchiere 17 Personen und je 4 Plätze. Wie viele Busse?","50 Dinge. Je Beutel 5 oder 6. Wie viele Beutel?"})
            ok(Composition.parse(bad)==null,bad);
        System.out.println("StrategyTest OK");
    }
}
