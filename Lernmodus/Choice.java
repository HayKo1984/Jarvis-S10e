package de.jarvis.lernmodus;
import java.util.*;
import java.util.regex.*;
import java.math.BigDecimal;
import static de.jarvis.lernmodus.Workpad.*;

final class Choice {
    static final String PRICE="(\\d{1,7}(?:[.,]\\d{1,2})?)";
    static Workpad solve(String s,boolean brief){
        if(!s.contains("euro")&&!s.contains("€"))return null;
        Matcher pass=match("^(?:ein tagespass|eine tageskarte|ein tagesticket) kostet "+PRICE+" euro\\. (?:die|eine) wochenkarte kostet "+PRICE+" euro\\. wie (?:viele? euro|viel) spare ich (?:mit (?:einer|der) wochenkarte )?bei (\\d{1,2}) tagen(?: mit (?:einer|der) wochenkarte)?$",s);
        if(pass.matches()){
            int days=Integer.parseInt(pass.group(3));
            if(days<1||days>7)return null;
            BigDecimal price=number(pass.group(1)),week=number(pass.group(2));
            BigDecimal saved=price.multiply(BigDecimal.valueOf(days)).subtract(week);
            BigDecimal check=week.negate();
            for(int i=0;i<days;i++)check=check.add(price);
            if(check.compareTo(saved)!=0)return null;
            return new Workpad(brief?value(saved):(saved.signum()<0?"Mehrkosten von ":"Ersparnis von ")+value(saved.abs())+" Euro, wenn alle Tage in die Gültigkeitswoche fallen.","Wochenkarte · Gegenprobe");
        }
        Matcher bundle=match("^(?:ein|eine) (einzelbesuch|einzelticket|eintritt|einzelfahrt|besuch|fahrt|ticket|einzeleintritt) kostet "+PRICE+" euro\\. (?:eine karte|ein paket|ein pass) für (\\d{1,5}) (\\p{L}+) kostet "+PRICE+" euro\\. wie (?:viele? euro|viel) spare ich bei (\\d{1,6}) (\\p{L}+)(?: mit den (?:karten|paketen|pässen))?$",s);
        if(bundle.matches()){
            String item=bundle.group(4);
            if(!bundle.group(7).matches(Pattern.quote(item)+"n?"))return null;
            if(!item.matches(bundle.group(1).contains("besuch")?"besuche":bundle.group(1).contains("eintritt")?"eintritte":bundle.group(1).contains("fahrt")?"fahrten":"tickets|fahrten|eintritte"))return null;
            int n=Integer.parseInt(bundle.group(6)),size=Integer.parseInt(bundle.group(3));
            if(size==0||n%size!=0)return null;
            BigDecimal single=number(bundle.group(2)),pack=number(bundle.group(5));
            BigDecimal a=single.multiply(BigDecimal.valueOf(n)),b=pack.multiply(BigDecimal.valueOf(n/size)),saving=a.subtract(b);
            if(saving.compareTo(single.multiply(BigDecimal.valueOf(size)).subtract(pack).multiply(BigDecimal.valueOf(n/size)))!=0)return null;
            String answer=value(saving);
            if(!brief)answer="Einzeln "+value(a)+" Euro, im Paket "+value(b)+" Euro. "+(saving.signum()<0?"Mehrkosten ":"Ersparnis ")+value(saving.abs())+" Euro.";
            return new Workpad(answer,"Preisvergleich · Gegenprobe");
        }
        String[] parts=s.split("[.;] ");
        if(parts.length<3||parts.length>14)return null;
        Matcher query=match("welches angebot ist bei (?:maximal|höchstens|bis zu) "+PRICE+" (tagen|euro|€) am (günstigsten|billigsten|schnellsten)",parts[parts.length-1]);
        if(!query.matches())return null;
        boolean cheap=!query.group(3).equals("schnellsten");
        if(cheap!=query.group(2).equals("tagen"))return null;
        BigDecimal cap=number(query.group(1));
        Map<String,BigDecimal> scores=new HashMap<>();
        Set<String> seen=new HashSet<>();
        for(int i=0;i<parts.length-1;i++){
            Matcher m=match("(?:angebot )?([a-z]) kostet "+PRICE+" (?:euro|€) und (?:dauert|braucht|benötigt) (\\d{1,5}) tage?",parts[i]);
            if(!m.matches()||!seen.add(m.group(1)))return null;
            BigDecimal price=number(m.group(2)),days=number(m.group(3));
            if((cheap?days:price).compareTo(cap)<=0)scores.put(m.group(1),cheap?price:days);
        }
        String label="Angebote · Grenze und Rang geprüft";
        if(scores.isEmpty())return new Workpad("Kein Angebot erfüllt die Bedingung.",label);
        BigDecimal best=Collections.min(scores.values());
        String winner=null;
        for(String key:scores.keySet())if(scores.get(key).compareTo(best)==0){
            if(winner!=null)return new Workpad("Mehrere Angebote sind gleich gut.",label);
            winner=key;
        }
        return new Workpad(winner.toUpperCase(Locale.ROOT)+(brief?"":" mit "+value(best)+(cheap?" Euro.":" Tagen.")),label);
    }
}

