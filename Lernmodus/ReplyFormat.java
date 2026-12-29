package de.jarvis.lernmodus;
import java.util.*;
import java.util.regex.*;

/** Presentation rules for free-text requests. Does not select a multiple-choice option. */
final class ReplyFormat {
    static boolean discuss(String s){
        return s.matches(".*\\b(ohne (es |sie |ihn )?(auszuführen|ausführung)|nicht ausführen|nur simulieren|nur beschreiben|welches werkzeug|welche funktion|welcher befehl|welches tool|werkzeugwahl|wie würdest du vorgehen)\\b.*");
    }
    // Classify only the quoted task. Never execute it, or use labels in the surrounding question as evidence.
    static String toolName(String input){
        String s=Rules.clean(input);
        if(!discuss(s)||!s.contains("werkzeug")||!kind(s).equals("nur der Name"))return null;
        Matcher quote=Pattern.compile("[„«\"]([^“»\"]{2,500})[“»\"]").matcher(s);
        if(!quote.find())return null;
        String task=quote.group(1),choices=s.substring(0,quote.start())+" "+s.substring(quote.end());
        if(quote.find())return null;
        Set<String> labels=new LinkedHashSet<>();
        if(task.matches(".*\\b(umschreiben|übersetzen|übersetze|formuliere|umformulieren|paraphrasieren|kürzen|zusammenfassen|korrigiere|lektorieren)\\b.*"))labels.add("Sprache");
        if(task.matches(".*\\b(schlussfolgerung|folgerung|prämisse|widerspruch|beweis|ableiten)\\b.*"))labels.add("Logik");
        if(Weather.matches(task)||task.startsWith("wettervorhersage für "))labels.add("Wetter");
        else if(TaskDirector.needsWeb(task)||task.matches(".*\\b(internetrecherche|websuche|recherchieren)\\b.*"))labels.add("Web");
        if(NumericSkills.solve(task)!=null||task.matches(".*\\b(winkel zwischen|flächeninhalt|umfang eines|quadratwurzel|prozentwert|berechnen|berechne|addiere|multipliziere|dividiere|subtrahiere)\\b.*"))labels.add("Rechnen");
        if(labels.size()!=1)return null;
        String label=labels.iterator().next();
        return choices.matches(".*\\b"+label.toLowerCase(Locale.GERMAN)+"\\b.*")?label:null;
    }
    static String kind(String question){
        String s=Rules.clean(question);
        if(!s.matches(".*\\b(nur|ausschließlich|genau|antworte mit|gib mir)\\b.*"))return "";
        String end=s.substring(Math.max(0,s.length()-100));
        if(end.contains("unbekannt")&&end.contains("zahl")&&end.contains("oder"))return "Zahl oder unbekannt";
        if(end.matches(".*\\b(nur|ausschließlich) (mit )?((der|den|dem|ein|einen) )?buchstaben?\\b.*"))return "ein Buchstabe";
        if(end.matches(".*\\b(nur|ausschließlich) (mit )?((der|die|dem|das|eine|einer) )?(zahl|ergebnis|endprodukt|produkt|summe|endergebnis)( aus)?$")&&
            !end.contains("unbekannt")&&!end.contains("oder"))return "nur der Zahlenwert";
        if(end.matches(".*\\b(nur|ausschließlich) (mit )?ja (oder|/) nein$"))return "Ja oder Nein";
        if(end.matches(".*\\b(nur|ausschließlich) (mit )?((den|dem|der) )?(namen|name|werkzeugname|werkzeugnamen)$"))return "nur der Name";
        if(end.matches(".*\\bnur (a oder b|b oder a)$"))return "A oder B";
        if(end.matches(".*\\bnur (die )?(kommagetrennte zahlen|zahlenfolge|liste)$"))return "nur die Liste";
        if(end.matches(".*\\bnur (die )?korrekte (zahl|summe|differenz)( aus)?$")||end.matches(".*\\bnur das korrekte (produkt|ergebnis)( aus)?$"))return "nur der Zahlenwert";
        return "";
    }
    static String verifyCalculation(String q){
        if(!kind(q).equals("nur der Zahlenwert"))return null;
        String s=Rules.clean(q);
        if(!s.matches(".*\\b(prüfe|prüfen|korrigiere|überprüfe|kontrolliere|berichtige)\\b.*"))return null;
        // Only a single, fully specified calculation. Never accept the proposed result as evidence.
        Matcher m=Pattern.compile("(?<![\\d.,-])(-?\\d{1,8}(?:,\\d+)?)\\s*(mal|plus|minus|geteilt durch|[×·*/+\\-])\\s*(-?\\d{1,8}(?:,\\d+)?)\\s*(?:ergibt|ist gleich|=)\\s*(-?\\d+(?:,\\d+)?)(?![\\d,])").matcher(s);
        if(!m.find()||s.substring(0,m.start()).matches(".*\\d.*")||s.substring(m.end()).matches(".*\\d.*"))return null;
        String op=m.group(2).replace("mal","*").replace("geteilt durch","/").replace("plus","+").replace("minus","-");
        Double x=NumericSkills.solve(m.group(1)+op+m.group(3));
        if(x==null||!Double.isFinite(x)||s.matches(".*\\b(abweichung|fehlerbetrag|prozent|runden|differenz zum)\\b.*"))return null;
        return NumericSkills.fmt(x);
    }
    static String render(String q,String answer){
        if(Rules.clean(q).endsWith("nur die farbe")){
            Matcher color=Pattern.compile("(?iu)^(rot|blau|grün|gelb|weiß|schwarz|braun|grau|rosa|lila|orange) (?:steht|liegt|ist) (?:links|rechts|oben|unten|in der mitte)[.!]?$").matcher(answer.trim());
            if(color.matches())return color.group(1);
        }
        String type=kind(q);
        if(type.isEmpty())return answer;
        String t=answer.replace("**","").trim();
        if(type.equals("A oder B")&&t.matches("(?iu)nur\\s+[AB][.!]?"))
            return t.replaceFirst("(?iu)^nur\\s+","").substring(0,1).toUpperCase(Locale.ROOT);
        if(type.equals("Zahl oder unbekannt")&&t.matches("(?isu)^unbekannt\\b.*"))return "unbekannt";
        if(Routing.uncertain(answer)||answer.indexOf('?')>=0)return answer;
        String[] parts=t.split("\\R",2);
        String first=parts[0].trim();
        if(parts.length==2&&!parts[1].matches("(?isu).*\\b(stattdessen|korrektur|irrtum|verwechslung|widerruf)\\b.*")){
            // A repeated, identical final choice confirms a standalone first choice.
            // Mentions of alternatives inside the explanation alone are not votes.
            String end=parts[1].substring(parts[1].lastIndexOf('\n')+1).trim();
            if(first.equals(end)&&(type.equals("ein Buchstabe")&&first.matches("[A-Z]")||type.equals("A oder B")&&first.matches("[AB]")))return first;
        }
        if(parts.length==2&&!parts[1].matches("(?isu).*\\b(stattdessen|korrektur|allerdings|irrtum|falsch|doch|aber|verwechslung|eigentlich)\\b.*")){
            if(type.equals("ein Buchstabe")&&first.matches("[A-Z]")&&!parts[1].matches("(?s).*\\b(?!"+first+"\\b)[A-Z]\\b.*"))return first;
            if(type.equals("A oder B")&&first.matches("[AB]")&&parts[1].matches("(?isu)\\s*(quelle |option |antwort )?"+first+" ist (besser|richtig|korrekt|zutreffend)\\b.*")
                &&!parts[1].matches("(?isu).*\\b"+(first.equals("A")?"B":"A")+" ist (besser|richtig|korrekt|zutreffend)\\b.*"))return first;
            if(type.equals("A oder B")&&first.matches("[AB]")&&!parts[1].matches("(?s).*\\b"+(first.equals("A")?"B":"A")+"\\b.*"))return first;
            if(type.equals("Zahl oder unbekannt")&&first.matches("\\d+")&&parts[1].matches("(?s).*\\b"+first+"\\b.*"))return first;
            if(type.equals("nur der Zahlenwert")&&first.matches("[+−-]?\\d+(?:[.,]\\d+)?")&&parts[1].contains(first))return first;
        }
        if(type.equals("nur der Zahlenwert")||type.equals("Zahl oder unbekannt")){
            String number="([+−-]?\\d+(?:[.,]\\d+)?)";
            Matcher m=Pattern.compile("(?iu)(?:^|\\b(?:ergibt|beträgt|wird|ergebnis|antwort|produkt|summe)(?: ist)?[: ]+|=\\s*)"+number+"(?:,? nicht [+-]?\\d+(?:[.,]\\d+)?)?(?:\\.(?: Das ist ein Fehler[^\\n]*)?)?\\s*$").matcher(t);
            if(m.find())return m.group(1).replace('−','-');
        }
        if(type.equals("ein Buchstabe")||type.equals("A oder B")){
            Matcher clear=Pattern.compile("(?iu)^(?:quelle|option|antwort) ([a-z]) ist (?:besser|richtig|korrekt|zutreffend)\\b.*").matcher(t);
            if(clear.matches()&&(!type.equals("A oder B")||clear.group(1).matches("[ABab]")))return clear.group(1).toUpperCase(Locale.ROOT);
            Matcher m=Pattern.compile("(?iu)(?:^|\\b(?:buchstabe|antwort|auswahl|option|quelle)[: ]+)([a-z])[.)!]?\\s*$").matcher(t);
            if(m.find()){
                String letter=m.group(1).toUpperCase(Locale.ROOT);
                if(!type.equals("A oder B")||letter.matches("[AB]"))return letter;
            }
        }
        if(type.equals("Ja oder Nein")){
            Matcher m=Pattern.compile("(?iu)^(ja|nein)\\b.*").matcher(t);
            if(m.matches()&&!t.toLowerCase(Locale.GERMAN).matches(".*\\b(aber|vielleicht|unklar|unsicher|oder|weder)\\b.*"))return m.group(1);
        }
        return answer;
    }
}
