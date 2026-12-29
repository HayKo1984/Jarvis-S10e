package de.jarvis.lernmodus;
import java.util.*;
public class OrdersTest {
    static void check(boolean b,String test){if(!b)throw new AssertionError(test);}
    public static void main(String[] args){
        for(String q:Orders.EXAMPLES){
            List<Orders.Step> list=Orders.parse(q);
            check(list.size()==2&&Orders.valid(list,"AB")&&!Orders.valid(list,"BB")&&!Orders.valid(list,"A"),q);
        }
        List<Orders.Step> reversed=Orders.parse("Auftrag: Simulation: Test plus 15 dann Ablauf: Test 30");
        check(Orders.natural(reversed).equals("BA")&&!Orders.valid(reversed,"AB")&&Orders.valid(reversed,"BA"),"repair");
        check(!Orders.signature(reversed).contains("Test"),"no private data");
        check(Orders.signature(Orders.parse("Akku dann Wetter morgen in Ulm")).equals(Orders.signature(Orders.parse("Speicher dann Wetter heute in Berlin"))),"reuse");
        String base=Reasoning.draft("Raum und Technik einrichten | 10\nAufbauen | 20");
        String sim=Orders.simulation(base,"Simulation: Schritt 1 plus 15");
        check(sim.startsWith("30 → 45")&&sim.contains("Raum und Technik einrichten")&&!sim.contains("Vorgang1"),"handoff");
        check(sim.equals(Orders.simulation(base,"Simulation: Raum und Technik einrichten plus 15")),"named handoff");
        check(Orders.parse("Akku und dann Speicher danach Uhrzeit").size()==3,"split");
        for(String bad:new String[]{"Simulation: Test plus 5","Wer kommt nach Felix","Wetter in London dann lösche die Dateien","Akku dann Passwort","Akku dann Akku dann Akku dann Akku dann Akku dann Akku dann Akku","Familienausflug in meiner Nähe"}){
            try{Orders.parse(bad);throw new AssertionError(bad);}catch(IllegalArgumentException ok){}
        }
        System.out.println("OK plan ordering, cases, recovery, reuse, invalid steps, privacy");
    }
}
