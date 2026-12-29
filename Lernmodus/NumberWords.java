package de.jarvis.lernmodus;
import java.util.*;
import java.util.regex.*;

/** German cardinal and ordinal words for bounded numerical operations only. */
final class NumberWords {
    private static final Map<String,Integer> cardinal=new HashMap<>(),ordinal=new HashMap<>();
    static {
        String[] small="null eins zwei drei vier fünf sechs sieben acht neun zehn elf zwölf dreizehn vierzehn fünfzehn sechzehn siebzehn achtzehn neunzehn".split(" ");
        String[] tens="null zehn zwanzig dreißig vierzig fünfzig sechzig siebzig achtzig neunzig".split(" ");
        String[] ord="nullt erst zweit dritt viert fünft sechst siebt acht neunt".split(" ");
        for(int i=0;i<100;i++){
            int u=i%10;
            String name=i<20?small[i]:(u==0?"":(u==1?"ein":small[u])+"und")+tens[i/10];
            cardinal.put(name,i);
            String base=i<10?ord[i]:name+(i<20?"t":"st");
            for(String suffix:new String[]{"e","en","es","er","em"})ordinal.put(base+suffix,i);
        }
        cardinal.put("hundert",100);cardinal.put("einhundert",100);
    }
    static String translate(String s){
        Matcher word=Pattern.compile("\\b\\p{L}+\\b").matcher(s);
        StringBuffer out=new StringBuffer();
        while(word.find()){
            Integer n=cardinal.get(word.group());
            if(n!=null)word.appendReplacement(out,n.toString());
        }
        word.appendTail(out);
        return out.toString();
    }
    static String list(String input){
        String s=translate(input).replaceFirst("^(?:ich habe |hier (?:sind|ist) )?(?:die |diese |folgende )?(?:zahlen|werte|elemente)(?: sind)?[: ]+","liste: ");
        s=s.replaceAll("(\\d) und (-?\\d+)(?=\\]|[.;:])","$1, $2");
        Matcher m=Pattern.compile("\\b(entferne|lösche|streiche|lass|lasse|nimm) (?:die |den |das )?(\\p{L}+|\\d+\\.?) (?:zahl|wert|eintrag|element|position|stelle)(?: (weg|heraus|raus|aus))?(?=,|;|\\.| und |$)").matcher(s);
        StringBuffer out=new StringBuffer();
        while(m.find()){
            if(m.group(1).matches("lass|lasse|nimm")&&m.group(3)==null)continue;
            String index=m.group(2);
            if(index.matches("\\d+[.]"))index=index.substring(0,index.length()-1);
            else if(ordinal.containsKey(index))index=""+ordinal.get(index);
            else continue;
            m.appendReplacement(out,"entferne position "+index);
        }
        m.appendTail(out);
        return out.toString().replaceAll("(?:lies|gib|schreibe|zeige) (?:die |den )?(?:rest|restlichen zahlen|restliche liste|übrigen werte|liste|folge|zahlen) (?:rückwärts|in umgekehrter reihenfolge)(?: aus)?","umkehren");
    }
    static String calculation(String s){
        if(!s.matches(".*\\b(mal|plus|minus|geteilt durch)\\b.*")||s.matches(".*\\b(nicht|kein|ohne|statt|falsch|außer|differenz|prozent)\\b.*"))return null;
        String t=translate(s);
        Matcher m=Pattern.compile("^(?:(?:jemand behauptet|ist es richtig, dass|angeblich|kontrolliere|prüfe|stimmt es, dass|berechne|was ist|wie viel ist|wieviel ist)[,: ]+)?("+Workpad.DEC+") (mal|plus|minus|geteilt durch) ("+Workpad.DEC+")(?: (?:sei|ist|ergibt|wäre|gleich) ("+Workpad.DEC+")(?:[.?!] (?:rechne nach|prüfe das|kontrolliere das))?)?$").matcher(t);
        if(!m.matches())return null;
        if(m.group(4)!=null&&!t.matches(".*\\b(rechne nach|kontrolliere|prüfe)\\b.*"))return null;
        String op=m.group(2).replace("mal","*").replace("geteilt durch","/").replace("plus","+").replace("minus","-");
        Double x=NumericSkills.solve(m.group(1)+op+m.group(3));
        return x==null||!Double.isFinite(x)?null:NumericSkills.fmt(x);
    }
}

