package de.jarvis.lernmodus;
import java.util.*;
import java.io.*;
public class WorkpadTest {
    static int n;
    static void check(String q,String want){
        Workpad w=Workpad.solve(q);String answer=w==null?null:w.answer;
        if(!Objects.equals(answer,want))throw new AssertionError(q+" -> "+answer+" expected "+want);
        n++;
    }
    public static void main(String[] args)throws Exception{
        if(args.length!=0){
            BufferedReader r=new BufferedReader(new InputStreamReader(System.in,"UTF-8"));
            String line;while((line=r.readLine())!=null){
                Workpad w=Workpad.solve(new String(Base64.getDecoder().decode(line),"UTF-8"));
                System.out.println(w==null?"-":w.method+"|"+w.answer);
            }
            return;
        }
        check("Liste: 9, 7, 9, 3. Entferne Position 3 und kehre die Liste um.","3, 7, 9");
        check("Folge: 4,7,9. Entferne Index 0 (ab 0), dann sortiere absteigend.","9, 7");
        check("Liste: 1, 2, 3. Entferne Position 9.","Diese Position gibt es in der Liste nicht.");
        check("Liste: 1, 2, 3. Entferne Position 1 und sende eine Mail.",null);
        check("Starte mit 3, addiere 2, dann multipliziere mit 7 und subtrahiere 4.","31");
        check("Beginne mit 0,7. Verdopple und addiere 0,2.","1,6");
        check("Startwert: 9. Teile durch 0.","Eine Division durch null ist nicht definiert.");
        check("Starte mit 5. Addiere 10 und öffne die Uhr.",null);
        check("Lineare Zuordnung: -3 -> 12, 0 -> 6, 4 -> -2. Was wird aus 5?","-4");
        check("Linear: 2 → 1, 4 → 2, 8 → 7. Wert für 6?","Die Beispiele widersprechen einer gemeinsamen linearen Regel.");
        check("Linear: 1 → 6, 1 → 6. Wert für 2?",null);
        check("Berechne die Summe von -8, 4 und 19.","15");
        check("Nacheinander 2, 7, 5 Minuten. Parallel 17 Minuten. Danach 3 Minuten. Gesamtdauer?","20");
        check("Wähle nach niedrigstem Preis mit maximal 3 Tagen: P kostet 11 Euro und braucht 4 Tage. Q kostet 13 Euro und braucht 2 Tage.","Q");
        check("Jana ist älter als Bea. Alex ist älter als Jana. Ist Bea älter als Alex?","Nein");
        check("Jana ist älter als Bea. Ist Alex älter als Jana?","Nicht bestimmbar");
        check("Jana ist älter als Bea. Bea ist älter als Jana. Ist Bea älter als Alex?","Die Angaben widersprechen sich.");
        check("Erkläre die Summe von 5 und 8.",null);
        check("Öffne die Einstellungen",null);
        check("Wie wird das Wetter heute?",null);
        check("Die Zahlen sind vier, zwei, acht und elf. Streiche den dritten Eintrag und lies den Rest rückwärts.","11, 2, 4");
        check("Werte: 22, 38, 90. Lass die erste Zahl weg und sortiere absteigend.","90, 38");
        check("Berechne einundzwanzig mal sieben.","147");
        check("Ist es richtig, dass acht mal drei gleich 17?",null);
        check("Startwert: elf. Addiere neunzehn und teile durch fünf.","6");
        check("Die Funktion bildet 3 auf 11 und 5 auf 15 ab. Die Funktion ist linear. Welche Ausgabe gehört zur Eingabe 12?","29");
        check("Liste: 3, 5, 7. Entferne den Wert 5.",null);
        check("Jemand behauptet, acht mal drei sei 20. Rechne nach. Nur die Zahl.","24");
        Random r=new Random(13);
        for(int i=0;i<100;i++){
            int a=r.nextInt(20)-10,b=r.nextInt(20)-10,x=r.nextInt(40)-20;
            check("Affine Regel: 0 → "+b+", 2 → "+(2*a+b)+", 5 → "+(5*a+b)+". Wert für "+x+"?",Integer.toString(a*x+b));
            check("Startwert: "+x+". Addiere "+a+" und multipliziere mit "+b+".",Integer.toString((x+a)*b));
        }
        System.out.println(n+" Workpad checks OK");
    }
}
