package de.jarvis.lernmodus;
import java.util.*;
public class DirectorTest {
 static int count;
 static void ok(boolean b,Object msg){if(!b)throw new AssertionError(msg);count++;}
 public static void main(String[] args)throws Exception{
    for(String q:new String[]{"Wenn es schneit, bleibt der Bus stehen. Was folgt?","Erkläre die Temperatur im Ofen","Temperatur ist ein Messwert","Was ist der Unterschied zwischen Wetter und Klima?","Das Wetter im Roman","Wird der Regen gemessen?","Kannst du beim Wort Schnee an Wetter denken?"})
        ok(!Weather.matches(q),q);
    for(String q:new String[]{"Wetter in Stuttgart","Regnet es morgen?","Wie wird das Wetter heute in Berlin?","Wie warm ist es draußen?"})ok(Weather.matches(q),q);
    for(String[] pair:new String[][]{
        {"Rechne (13+4)*3","51"},{"Berechne: 8 / 4 + 2","4"},{"Wie viel sind 22 % von 50?","11"},
        {"Median von 9, 15, 22 und 45","18,5"},{"Löse: 7x - 3 = 18","3"},{"Welche Zahl setzt die Reihe fort? 2, 6, 12, 20, 30, ?","42"},
        {"Welche Zahl setzt die Reihe fort? 3, 5, 7, 11, 13, ?","17"},{"Wie viele Sekunden sind 3 Minuten?","180"},
        {"Wie groß ist der Winkel um 6:00 Uhr?","180"}}){
        Double x=NumericSkills.solve(pair[0]);ok(x!=null&&NumericSkills.fmt(x).equals(pair[1]),pair[0]+" "+x);
    }
    for(String[] pair:new String[][]{
        {"Die Fahrt startet um 23:59 Uhr und dauert 24 Minuten. Wann endet sie?","00:23"},
        {"Ein Punkt (1, 2) wird um 90° im Uhrzeigersinn um den Ursprung gedreht.","(2, -1)"},
        {"Ein Weg führt 5 km nach Westen und 12 km nach Süden. Luftlinie?","13 km"},
        {"Ein Pfeil zeigt nach Westen. Er dreht sich um 45° nach rechts.","Nordwesten"},
        {"Wie oft kommt der Buchstabe „t“ in „Torte“ vor?","2"},
        {"Ein Rechteck ist 2 m lang und 4 m breit. Welchen Umfang hat es?","12 m"},
        {"Starte mit 3. Addiere 7 und multipliziere mit 4. Ergebnis?","40"}})
        ok(pair[1].equals(StructuredSkills.solve(pair[0])),pair[0]+" "+StructuredSkills.solve(pair[0]));
    for(int i=1;i<=200;i++){
        String q="Berechne: "+i+" * 3\nA) "+(3*i+1)+"\nB) "+(3*i)+"\nC) 0\n\nNur der Buchstabe.";
        TaskDirector d=TaskDirector.parse(q);
        String flip="Berechne: "+i+" * 3\nA) "+(3*i)+"\nB) "+(3*i+1)+"\nC) 0\n\nNur der Buchstabe.";
        ok("A".equals(TaskDirector.parse(flip).numeric()),"swap");ok(d!=null&&d.single&&"B".equals(d.numeric()),q);
        ok(d.letter("A und B im Text")==null&&d.letter("D")==null&&"C".equals(d.letter("Antwort: C")),"format");
    }
    ok(TaskDirector.parse("Öffne A) Foto")==null,"false positive");
    ok(TaskDirector.parse("Rechne 1+1\nA) 2\nB) 2").numeric()==null,"ambiguous");
    ok(NumericSkills.solve("Schreibe eine Geschichte über die Summe von 1 und 2")==null,"prompt");
    ok(ReplyFormat.discuss("ordne ohne ausführung den auftrag ein"),"tool");
    ok(ReplyFormat.render("Gib nur das korrekte Produkt aus.","Nein, 7 mal 8 ergibt 56, nicht 34. Das ist ein Fehler.").equals("56"),"product");
    ok(ReplyFormat.render("Nur der Buchstabe.","Meine Wahl. Buchstabe: R.").equals("R"),"letter");
    ok(ReplyFormat.render("Nur die Zahl.","Das weiß ich nicht.").equals("Das weiß ich nicht."),"unknown");
    ok(ReplyFormat.render("Nur die Zahl.","9 oder 12").equals("9 oder 12"),"mixed");
    ok(ReplyFormat.render("Nur die Zahl.","Ergebnis: 23,45.").equals("23,45"),"decimal");
    ok(ReplyFormat.render("Nur Zahl oder „unbekannt“.","Unbekannt – das ist nicht ersichtlich.").equals("unbekannt"),"missing");
    ok(ReplyFormat.render("Nur A oder B.","Quelle B ist besser belegt.").equals("B"),"citation");
    ok("H".equals(ReplyFormat.render("Nur der Buchstabe.","H\nH ist die günstigste Option.")),"single");
    ok("A".equals(ReplyFormat.render("Nur A oder B.","A\nQuelle A ist besser belegt.")),"source");
    ok(!"A".equals(ReplyFormat.render("Nur A oder B.","A\nKorrektur, es ist B.")),"correction");
    ok("187".equals(ReplyFormat.verifyCalculation("Überprüfe: 17 mal 11 ergibt 165. Nur das Ergebnis.")),"calculate");
    ok(ReplyFormat.verifyCalculation("Prüfe 8 plus 1 ergibt 2. Wie groß ist die Abweichung? Nur die Zahl.")==null,"deviation");
    ok("unbekannt".equals(ReplyFormat.render("Antworte mit Zahl oder unbekannt.","Unbekannt – das ist offen.")),"unknown");
    ok("B".equals(ReplyFormat.render("Nur A oder B.","B\nQuelle B ist besser belegt als A.")),"contrast");
    ok("Sprache".equals(ReplyFormat.toolName("Welches Werkzeug aus Web und Sprache? „Bitte diesen Text übersetzen“. Nur der Werkzeugname.")),"language");
    ok(ReplyFormat.toolName("Welches Werkzeug aus Web und Sprache? „Recherchieren und übersetzen“. Nur der Werkzeugname.")==null,"mixed tools");
    ok(ReplyFormat.toolName("Welches Werkzeug aus Logik und Web? „Bitte diesen Text übersetzen“. Nur der Werkzeugname.")==null,"unavailable");
    ok("C".equals(ReplyFormat.render("Nur der Buchstabe.","C\nA kostet zu viel.\nC")),"repeat");
    ok(!"C".equals(ReplyFormat.render("Nur der Buchstabe.","C\nA ist günstiger.\nA")),"conflicting choice");
    ok("D".equals(ReplyFormat.render("Nur der Buchstabe.","D\n\nA ist billiger, aber D ist schneller.\n\nD")),"comparison");
    ok(!"C".equals(ReplyFormat.render("Nur der Buchstabe.","C\nA ist billiger, aber D ist schneller.\nD")),"different letters");
    ok("A".equals(ReplyFormat.render("Nur A oder B.","Nur A")),"only option");
    ok("B".equals(ReplyFormat.render("Nur A oder B.","nur B.")),"only option B");
    ok(!"A".equals(ReplyFormat.render("Nur A oder B.","Nur A oder B")),"no ambiguous extraction");
    System.out.println("DirectorTest OK "+count);
 }
}
