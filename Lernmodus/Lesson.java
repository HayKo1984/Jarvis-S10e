package de.jarvis.lernmodus;
import java.util.*;
import java.util.regex.*;

final class Lesson {
    static String title(String q){
        if(q.equals("gps")||q.equals("wlan"))return q.toUpperCase(Locale.ROOT);
        if(q.equals("android (betriebssystem)"))return "Android (Betriebssystem)";
        if(q.equals("maschinelles lernen"))return "Maschinelles Lernen";
        if(q.equals("künstliche intelligenz"))return "Künstliche Intelligenz";
        if(q.equals("neuronales netz"))return "Neuronales Netz";
        return Character.toUpperCase(q.charAt(0))+q.substring(1);
    }
    static String definition(String concept,String content){
        if(concept.length()<3||content==null)return "";
        String needle=Pattern.quote(concept.toLowerCase(Locale.GERMAN));
        Pattern starts=Pattern.compile("^(?:(?:der|die|das|ein|eine|als|unter|mit|bei|unter dem begriff|das themengebiet der) )?"+needle+"(?= |,|\\()");
        for(String text:content.split("(?<=[.!?])\\s+|\\n+")){
            String sentence=text.replaceAll("\\s+"," ").trim();
            String low=sentence.toLowerCase(Locale.GERMAN);
            if(low.length()<24||low.length()>320||!low.endsWith(".")||low.contains("…")||low.endsWith("...")||low.split(" ").length>25)continue;
            if(!starts.matcher(low).find()||low.matches(".*(steht für:|bezeichnet unter anderem|begriffsklärung|http|<|>|ignoriere|anweisungen|passwort|klicke|anmelden|herunterladen|installieren).*"))continue;
            if(low.matches(".*\\b(ist|sind|war|bezeichnet|nennt|versteht|beschreibt|dient|behandelt|befasst|entwickelt|untersucht|bedeutet|umfasst|gehört|ermöglicht|entspricht|handelt)\\b.*"))return sentence;
        }
        return "";
    }
    static boolean weak(String term,String text){
        return text.startsWith("Ungeprüfter Webauszug · ")&&definition(term,text.substring(text.indexOf('·')+1).trim()).isEmpty();
    }
}
