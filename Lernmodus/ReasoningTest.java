package de.jarvis.lernmodus;
import java.util.*;
public class ReasoningTest {
    static void expect(boolean v,String info){if(!v)throw new AssertionError(info);}
    public static void main(String[] args){
        String res=Reasoning.check();expect(res.contains("10/10"),res);
        expect(Reasoning.draft("Tisch decken | 10\nEssen kochen | 25").contains("35 Minuten"),"draft");
        expect(!Reasoning.draft("Freunde einladen und einladen | 10\nTisch decken | 20").contains("und einladen"),"duplicate");
        for(String bad:new String[]{"Tätigkeit 1 | 30\nTätigkeit 2 | 40","Tisch decken | 10\nFreunde einladen | 20","Teil A | 5\nTeil B\nTeil C | 10"}){
            try{Reasoning.draft(bad);throw new AssertionError(bad);}catch(IllegalArgumentException expected){}
        }
        expect(Reasoning.gap("Simulation: Test 1; Test plus 5, Test plus 2")==3,"multiple");
        expect(Reasoning.gap("Logik: Wenn A dann B")==4,"inference");
        expect(Reasoning.gap("Ablauf: Essen 10 um 09:00")==0,"clock");
        expect(Reasoning.gap("Vergleich: Budget 100")==2,"budget");
        expect(Reasoning.gap("Ablauf: 3 Personen")==1,"people");
        expect(Reasoning.type("Welches Projekt planen wir?")==-1,"unrelated");
        expect(Reasoning.solve("Logik: Start nach Test, Test nach Aufbau").endsWith("Aufbau → Test → Start"),"after");
        Random r=new Random(214);
        for(int i=0;i<500;i++){
            int a=1+r.nextInt(300),b=1+r.nextInt(300),c=1+r.nextInt(300),delay=r.nextInt(200);
            String q="Simulation: Ende "+c+" nach A und B, B "+b+", A "+a+"; B plus "+delay;
            String result=Reasoning.solve(q);
            expect(result.startsWith((Math.max(a,b)+c)+" → "+(Math.max(a,b+delay)+c)+" Minuten"),result);
        }
        System.out.println("OK 500 simulations, 10 local checks, routing, gaps and project draft");
    }
}
