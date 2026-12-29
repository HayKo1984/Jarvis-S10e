package de.jarvis.lernmodus;
import java.util.*;
final class DeductionTest {
 static void check(String q,String answer){
    Workpad w=Deduction.solve(q);
    if(!Objects.equals(answer,w==null?null:w.answer))throw new AssertionError(q+" -> "+(w==null?"null":w.answer));
 }
 public static void main(String[] args){
    if(Deduction.learned!=((1<<2)|(1<<13)))throw new AssertionError();
    Random r=new Random(4711);
    for(int i=0;i<2000;i++){
        Deduction d=new Deduction();
        d.atoms.addAll(Arrays.asList("a","b","c","d","e"));
        for(int j=0;j<6;j++)d.rules.add(new int[]{r.nextInt(10),r.nextInt(10)});
        d.facts.add(r.nextInt(10));d.facts.add(r.nextInt(10));
        Set<Integer> k=d.derive(Deduction.learned);
        for(int j:k)if(d.check(j)==2)throw new AssertionError();
    }
    check("Wenn A gilt, dann gilt B. B gilt nicht. Folgt zwingend, dass A nicht gilt? Nur Ja oder Nein.","Ja");
    check("Wenn A gilt, dann gilt B. B gilt. Folgt zwingend, dass A gilt? Nur Ja oder Nein.","Nein");
    check("Wenn A gilt, dann gilt B. A gilt. B gilt nicht. Folgt zwingend B? Nur Ja oder Nein.","Die Voraussetzungen widersprechen sich.");
    check("Wenn der Wind weht, dann läuft der Rotor. Der Wind weht. Folgt zwingend, dass der Rotor läuft? Nur Ja oder Nein.","Ja");
    check("Wenn A gilt, dann gilt B. C gilt. Folgt zwingend D? Nur Ja oder Nein.",null);
    check("Tom liegt vor Jens. Jens liegt vor Tom. Wer ist Erster? Nur den Namen.","Die Reihenfolge widerspricht sich.");
    check("Max liegt vor Zoe. Max liegt vor Tom. Wer ist Letzter? Nur den Namen.","unbekannt");
    check("A kostet 3 Euro und dauert 4 Tage. B kostet 3 Euro und dauert 3 Tage. Welches Angebot ist bei maximal 5 Tagen am günstigsten? Nur der Buchstabe.","Mehrere Angebote sind gleich gut.");
    check("A kostet 3 Euro und dauert 4 Tage. B kostet 3 Euro und dauert 3 Tage. Welches Angebot ist bei maximal 2 Tagen am günstigsten? Nur der Buchstabe.","Kein Angebot erfüllt die Bedingung.");
    check("Eine Fahrt kostet 2,50 Euro. Eine Karte für 3 Fahrten kostet 6 Euro. Wie viel spare ich bei 6 Fahrten? Nur die Zahl.","3");
    System.out.println("DeductionTest OK");
 }
}
