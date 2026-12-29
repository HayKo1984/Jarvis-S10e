package de.jarvis.lernmodus;
import java.util.*;
import java.util.regex.*;
import static de.jarvis.lernmodus.Workpad.*;

final class Problem {
    static final String NUM="(\\d{1,8})", UNIT="(pakete|kisten|personen|gäste|kinder|kartons|flaschen|bücher|teile|säcke|paletten|schüler|fahrgäste|stücke|dosen|seiten|tickets)";
    static final String[][] TYPES={{"fahrt","fahrten"},{"bus","busse"},{"karton","kartons"},{"kiste","kisten"},{"gruppe","gruppen"},{"tisch","tische"},{"tour","touren"},{"seite","seiten"},{"auto","autos"},{"runde","runden"},{"regal","regale"},{"beutel","beutel"},{"schachtel","schachteln"}};
    static Plan capacity(String s){
        if(!s.contains("wie viele")||s.length()>500)return null;
        s=NumberWords.translate(s);
        Matcher facts=match("^(?:für (?:projekt [\\p{L}-]+|den ausflug|die feier|den umzug) )?(?:(?:es )?sind |es gibt |wir haben |ich habe |wir müssen |ich muss )?"+NUM+" "+UNIT+
          "(?: zu transportieren| zu verteilen| zu verpacken| transportieren| verteilen| verpacken| sollen mit| müssen mit| warten| fahren mit)?[.,;] "+
          "(?:(?:pro|je|in (?:einen|eine|ein|jedes|jeden|jede)) ([\\p{L}]+) (?:passen|dürfen|gehen|sind möglich)|(?:ein|eine) ([\\p{L}]+) (?:fasst|transportiert|bietet platz für|hat|nimmt)) "+
          "(?:maximal |höchstens |bis zu |jeweils )?"+NUM+"(?: \\2| sitzplätze| plätze| personen)?(?: ins fahrzeug| hinein| mit| auf)?[.;] wie viele ([\\p{L}]+)(?: brauche ich| benötigen wir| brauchen wir| sind| muss ich einplanen)?(?: mindestens)?(?: nötig| erforderlich| notwendig)?$",s);
        if(!facts.matches())return null;
        String unit=facts.group(3)!=null?facts.group(3):facts.group(4);
        for(String[] pair:TYPES)if(unit.equals(pair[0])&&facts.group(6).equals(pair[1])){
            if((s.contains(" plätze")||s.contains(" sitzplätze")||s.contains(" personen"))&&!facts.group(2).matches("personen|gäste|kinder|schüler|fahrgäste"))return null;
            return batch(Integer.parseInt(facts.group(1)),Integer.parseInt(facts.group(5)));
        }
        return null;
    }
    static Plan batch(int amount,int size){
        if(amount<0||size<=0)return null;
        long count=amount/size+(amount%size==0?0:1);
        if(count*size<amount||count>0&&(count-1)*size>=amount)return null;
        String reason=count==0?"Es gibt nichts zu verteilen.":"Bei "+size+" pro Einheit reichen "+(count-1)+" nur für "+((count-1)*size)+". Benötigt werden "+amount+" Plätze.";
        return new Plan(2,Plan.num(count),reason,Plan.num(amount),Plan.num(size));
    }
    static Workpad extract(String text){
        if(text.length()>1300)return null;
        String s=text.trim().replaceAll("\\s+"," ");
        String name="(\\p{Lu}\\p{Ll}{1,24}(?:-\\p{Lu}\\p{Ll}{1,24})?)";
        Matcher transfer=match("^"+name+" (gibt|übergibt|schenkt|reicht|schickt) "+name+" (?:den|die|das|ein|einen|eine) ([\\p{L}-]+)(?: [\\p{L}0-9-]+)?\\. (?:Raum \\d+ ist (?:frei|belegt)\\. )*(?:Wer (?:erhielt|bekam|erhält|bekommt) (?:den|die|das) \\4|Wer ist (?:der )?Empfänger)\\? Nur (?:den )?Namen\\.?$",s);
        if(transfer.matches()&&!transfer.group(3).matches("Herr|Frau|Doktor|Professor|Onkel|Tante"))return new Workpad(transfer.group(3),"Satzanalyse · Empfänger");
        return null;
    }
    static int story(String text){
        String s=clean(text);
        if(!s.matches("^(?:(?:schreib|erfind|erzähl|verfass|dicht)e?)\\b.*\\b(geschichte|kurzgeschichte|märchen|erzählung|abenteuer)\\b.*"))return 0;
        Matcher m=match("\\b(?:genau |in |mit )?(\\d{1,2}) (?:kurze[n]? )?(?:sätze|sätzen)\\b",NumberWords.translate(s));
        if(!m.find())return -1;int n=Integer.parseInt(m.group(1));return n>16?-1:n;
    }
    static String grammar(int n){
        if(n<2||n>16)return "";
        StringBuilder rule=new StringBuilder("root ::= sentence");
        for(int i=1;i<n;i++)rule.append(" \" \" sentence");
        return rule+"\nsentence ::= [A-ZÄÖÜ] [a-zA-ZäöüÄÖÜß0-9 ,:–'-]+ [.!?]";
    }
}



