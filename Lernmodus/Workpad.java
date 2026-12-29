package de.jarvis.lernmodus;
import java.math.*;
import java.util.*;
import java.util.regex.*;

/** Ephemeral, per-request calculator. Only execute recognized, complete operations. */
final class Workpad {
    final String answer,method;
    Workpad(String a,String m){answer=a;method=m;}
    static Matcher match(String pattern,String s){return Pattern.compile(pattern).matcher(s);}
    static String value(BigDecimal n){return n.stripTrailingZeros().toPlainString().replace('.',',');}
    static final String INT="-?\\d{1,9}";
    static final String DEC=INT+"(?:[.,]\\d{1,6})?";
    static BigDecimal number(String x){return new BigDecimal(x.replace(',','.'));}
    static String clean(String input){
        return input.toLowerCase(Locale.GERMAN).trim().replaceAll("\\s+"," ").replaceFirst("^bitte ","")
            .replaceFirst("[.!? ]+$","").replaceFirst("[.?! ]+(?:antworte |gib )?(?:nur|ausschließlich) (?:mit )?(?:(?:den|der|das|die|dem) )?(?:zahl|ergebnis|endergebnis|buchstaben?|kommagetrennte zahlen|liste|ja oder nein)(?: aus)?$","").replaceFirst("[.?! ]+$","");
    }
    static Workpad solve(String text){
        if(text.length()>2000||text.contains("://")||text.contains("@"))return null;
        String s=clean(text);
        if(s.matches("^(?:cloud|nvidia|gemini|suche|recherchiere|übersetze|schreibe|erkläre|öffne|lokal|wiederhole|wenn|z\\.ai|zai)\\b.*"))return null;
        try{
            Workpad w;
            if(s.matches(".*\\b(liste|folge|zahlenliste|zahlenfolge|zahlen|werte|elemente|nimm)\\b.*")&&(w=list(NumberWords.list(s)))!=null)return w;
            String calc=NumberWords.calculation(s);
            if(calc!=null)return new Workpad(calc,"Zahlwörter · Rechnung");
            if(s.matches("^(starte|beginne|anfangswert|startwert|fang an)\\b.*")&&(w=arithmetic(NumberWords.translate(s)))!=null)return w;
            if((w=affine(s))!=null)return w;
            if((w=total(s))!=null)return w;
            if((w=timeline(s))!=null)return w;
            if((w=decision(s))!=null)return w;
            return order(s);
        }catch(ArithmeticException|IllegalArgumentException ex){return null;}
    }
    static Workpad list(String s){
        Matcher m=match("^(?:(?:die |meine )?(?:liste|folge|zahlenliste|zahlenfolge)(?: [a-zäöüß-]{1,30})?(?: enthält| lautet| ist)?[: ]+|nimm )\\[?("+INT+"(?:\\s*[,;] "+INT+"){1,59})\\]?[.;:] +(.+)$",s.replaceAll("([,;])(?=-?\\d)","$1 "));
        if(!m.matches())return null;
        List<Integer> data=new ArrayList<>();
        for(String x:m.group(1).split("\\s*[,;] "))data.add(Integer.parseInt(x));
        String[] ops=m.group(2).split("(?:, |; |\\. | und )(?:dann |danach |anschließend )?");
        if(ops.length>24)return null;
        for(String op:ops){
            Matcher del=match("(?:entferne|lösche|streiche) (?:(?:den eintrag|die zahl|das element|den wert) )?(?:an |auf )?(position|stelle|index) (\\d{1,3})(?: \\(ab ([01])\\))?",op);
            if(del.matches()){
                if(del.group(1).equals("index")&&del.group(3)==null)return null;
                int at=Integer.parseInt(del.group(2))-("0".equals(del.group(3))?0:1);
                if(at<0||at>=data.size())return new Workpad("Diese Position gibt es in der Liste nicht.","Listenprüfung");
                data.remove(at);
            }else if(op.matches("(?:kehre|drehe)(?: (?:die|sie|den))?(?: (?:übrige|restliche|verbleibende|aktuelle))?(?: (?:liste|folge|reihenfolge|zahlen))? um|umkehren"))Collections.reverse(data);
            else if(op.matches("sortiere(?: die liste)? (auf|ab)steigend"))data.sort(op.endsWith("absteigend")?Comparator.reverseOrder():Comparator.naturalOrder());
            else if(op.equals("entferne duplikate"))data=new ArrayList<>(new LinkedHashSet<>(data));
            else return null;
        }
        StringJoiner j=new StringJoiner(", ");for(int v:data)j.add(""+v);
        return new Workpad(data.isEmpty()?"Leere Liste":j.toString(),"Liste · "+ops.length+" Schritte");
    }
    static Workpad arithmetic(String s){
        Matcher start=match("^(?:starte|beginne|anfangswert|startwert|fang an)(?: (?:im|in|bei) [\\p{L} -]{1,50}?)?(?: mit |[: ]+)("+DEC+")[.,;:] +(.+)$",s);
        if(!start.matches())return null;
        BigDecimal x=number(start.group(1));
        String steps=start.group(2).replaceFirst("^(?:führe (?:die schritte )?nacheinander aus|nacheinander|danach|dann)[.: ]+","");
        String[] ops=steps.split("(?:[,;.] | und )(?:dann |danach |anschließend )?");
        if(ops.length>50)return null;
        for(String op:ops){
            if(op.matches("verdopple|verdoppele|verdoppeln"))x=x.multiply(BigDecimal.valueOf(2));
            else if(op.matches("halbiere|halbieren"))x=x.divide(BigDecimal.valueOf(2));
            else{
                Matcher m=match("(addiere|plus|subtrahiere|minus|multipliziere|mal|dividiere|teile|geteilt) (?:das ergebnis )?(?:mit |durch )?("+DEC+")(?: hinzu)?",op);
                if(!m.matches())return null;
                BigDecimal y=number(m.group(2));
                switch(m.group(1)){
                    case "addiere":case "plus":x=x.add(y);break;
                    case "subtrahiere":case "minus":x=x.subtract(y);break;
                    case "multipliziere":case "mal":x=x.multiply(y);break;
                    default:if(y.signum()==0)return new Workpad("Eine Division durch null ist nicht definiert.","Rechenprüfung");x=x.divide(y);
                }
            }
            if(x.precision()>100||Math.abs(x.scale())>60)return null;
        }
        return new Workpad(value(x),"Rechenfolge · "+ops.length+" Schritte");
    }
    static Workpad total(String s){
        Matcher m=match("^(?:(?:prüfe|kontrolliere) [\\p{L} -]{1,70}\\. )?(?:(?:bestimme|berechne|ermittle|was ist|wie groß ist)(?: für [\\p{L}-]+)? (?:die )?)?summe (?:von|der zahlen) ("+INT+"(?:(?:, | und |; )"+INT+"){1,60})(?: (?:noch einmal |erneut )?(?:unabhängig )?(?:und (?:korrigiere|berichtige) sie(?: bei bedarf)?)?)?$",s);
        if(!m.matches())return null;
        String[] items=m.group(1).split(", | und |; ");
        long sum=0;BigInteger check=BigInteger.ZERO;
        for(int i=0;i<items.length;i++){
            sum=Math.addExact(sum,Long.parseLong(items[i]));
            check=check.add(new BigInteger(items[items.length-1-i]));
        }
        if(!BigInteger.valueOf(sum).equals(check))return null;
        return new Workpad(""+sum,"Summe · Gegenprobe");
    }
    static Workpad affine(String s){
        if(!s.matches(".*\\b(?:linear(?:e|en|er|es)?|affin(?:e|en|er|es)?)\\b.*"))return null;
        if(s.matches(".*\\b(nicht|kein|keine|keiner|quadratisch|exponentiell|vielleicht|oder|womöglich)\\b.*"))return null;
        s=NumberWords.translate(s).replaceAll("(\\d) auf (-?\\d)","$1 → $2");
        Matcher pairs=match("("+INT+")\\s*(?:→|->|wird zu|wird|ergibt|entspricht)\\s*("+INT+")",s);
        List<BigDecimal[]> samples=new ArrayList<>();int end=0;
        while(pairs.find()){
            String gap=s.substring(end,pairs.start());
            if(samples.isEmpty()?gap.matches(".*[0-9].*"):!gap.matches("[,;. ]*(?:und )?"))return null;
            samples.add(new BigDecimal[]{number(pairs.group(1)),number(pairs.group(2))});end=pairs.end();
        }
        if(samples.size()<2)return null;
        BigDecimal x0=samples.get(0)[0],y0=samples.get(0)[1],dx=null,dy=null;
        for(BigDecimal[] pair:samples)if(pair[0].compareTo(x0)!=0){dx=pair[0].subtract(x0);dy=pair[1].subtract(y0);break;}
        if(dx==null)return null;
        for(BigDecimal[] pair:samples)
            if(pair[1].subtract(y0).multiply(dx).compareTo(pair[0].subtract(x0).multiply(dy))!=0)
                return new Workpad("Die Beispiele widersprechen einer gemeinsamen linearen Regel.","Regelprüfung");
        String rest=s.substring(end).replaceFirst("^[. ;]+","");
        rest=rest.replaceFirst("^(?:ab[.] )?(?:(?:der zusammenhang|die regel|die funktion|die abbildung) ist (?:linear|affin)[.] )?","")
            .replaceFirst("^(?:welche ausgabe gehört (?:zur eingabe|zu)|welche zahl gehört zu|was kommt heraus bei) ","wert für ");
        Matcher q=match("(?:was (?:wird(?: aus)?|ergibt)|welcher wert gehört zu|berechne (?:den wert )?für|wert für|wie lautet das ergebnis für) ("+INT+")",rest);
        BigDecimal x,copies=BigDecimal.ONE;
        if(q.matches())x=number(q.group(1));
        else{
            Matcher batch=match("(?:ein|eine|jede|jedes) ([\\p{L}-]+) (?:enthält|hat|umfasst) ("+INT+") [\\p{L}-]+\\. (?:[\\p{L} -]{0,80} )?(?:einmal |einzeln )?(?:je|pro|für jedes|für jede) \\1\\. (?:was (?:liefern|ergeben|bringen)|gesamtwert für) (\\d{1,7}) (?:solche |dieser )?([\\p{L}-]+)(?: zusammen| insgesamt)?",rest);
            if(!batch.matches()||rest.matches(".*\\b(halb|doppelt|zweimal|dreimal|zusätzlich|mehrfach|jeweils doppelt)\\b.*")||!batch.group(4).startsWith(batch.group(1)))return null;
            x=number(batch.group(2));copies=number(batch.group(3));
        }
        BigDecimal y=dy.multiply(x.subtract(x0)).add(y0.multiply(dx)).multiply(copies).divide(dx);
        return new Workpad(value(y),"Lineare Regel · "+samples.size()+" Beispiele geprüft");
    }

    static Workpad timeline(String s){
        if(!s.contains("parallel")||!s.contains("nacheinander"))return null;
        Matcher plan=match("^(?:projekt [\\p{L}-]+\\. )?(?:[\\p{L} -]{0,60} )?nacheinander[: ]+(\\d{1,5}(?:, \\d{1,5}){1,23}) (stunden|minuten|tage)\\. (?:daneben |dazu )?(?:läuft )?parallel[\\p{L} :\\-]{0,75}(\\d{1,6}) \\2(?:\\. (?:danach|anschließend|zum schluss) [\\p{L} :\\-]{0,50}(\\d{1,6}) \\2(?: [\\p{L}-]+)?)?\\. (?:minimale |kürzeste |wie lang ist die |wie lange ist die )?(?:gesamtdauer|dauer|gesamtzeit)$",s);
        if(!plan.matches()||s.matches(".*\\b(nicht|außer|pause|später|verzögerung)\\b.*"))return null;
        Map<String,Reasoning.Job> jobs=new LinkedHashMap<>();
        String last=null;int sum=0;
        for(String v:plan.group(1).split(", ")){
            String name="S"+jobs.size();int duration=Integer.parseInt(v);
            Reasoning.Job job=new Reasoning.Job(name,duration);
            if(last!=null)job.needs.add(last);
            jobs.put(name,job);last=name;sum+=duration;
        }
        int parallel=Integer.parseInt(plan.group(3)),tail=plan.group(4)==null?0:Integer.parseInt(plan.group(4));
        jobs.put("parallel",new Reasoning.Job("parallel",parallel));
        Reasoning.Job fin=new Reasoning.Job("Ende",tail);fin.needs.add(last);fin.needs.add("parallel");jobs.put("Ende",fin);
        int duration=Reasoning.duration(jobs);
        if(duration!=Math.max(sum,parallel)+tail)return null;
        return new Workpad(""+duration,"Ablauf · kritischer Pfad");
    }
    static Workpad decision(String s){
        Matcher head=match("^(?:entscheide|wähle|suche aus|vergleiche)[\\p{L} -]{0,65}(?:niedrigstem preis|günstigsten preis|niedrigsten preis|geringsten kosten) (?:bei|mit) (?:höchstens|maximal|bis zu) (\\d{1,4}) tage[n]?(?: lieferzeit)?[.:] (.+)$",s);
        if(!head.matches()||s.contains("nicht ")||s.contains("oder "))return null;
        int limit=Integer.parseInt(head.group(1));String best=null;BigDecimal cost=null;
        Set<String> names=new HashSet<>();boolean tie=false;
        for(String option:head.group(2).split("[.;] ")){
            Matcher row=match("(?:angebot )?([\\p{L}\\d-]{1,24}) (?:kostet |für )?(\\d{1,8}(?:[.,]\\d{1,2})?) (?:euro|€)(?: und braucht| und benötigt| in|,) (\\d{1,4}) tage?(?: lieferzeit)?",option);
            if(!row.matches()||!names.add(row.group(1)))return null;
            if(Integer.parseInt(row.group(3))>limit)continue;
            BigDecimal price=number(row.group(2));
            if(cost==null||price.compareTo(cost)<0){cost=price;best=row.group(1);tie=false;}
            else if(price.compareTo(cost)==0)tie=true;
        }
        if(names.size()<2)return null;
        return new Workpad(best==null?"Kein Angebot erfüllt die Frist.":tie?"Mehrere zulässige Angebote sind gleich günstig.":best.toUpperCase(Locale.GERMAN),"Preisvergleich · Lieferfrist geprüft");
    }
    static boolean reaches(Map<String,Set<String>> graph,String source,String target){
        Set<String> seen=new HashSet<>();Deque<String> queue=new ArrayDeque<>();queue.add(source);
        while(!queue.isEmpty()){
            String v=queue.remove();
            if(!seen.add(v))continue;
            for(String next:graph.getOrDefault(v,Collections.emptySet())){
                if(target.equals(next))return true;
                queue.add(next);
            }
        }
        return false;
    }
    static Workpad order(String s){
        if(!s.contains(" als "))return null;
        String name="([\\p{L}-]{1,32})",kind="(schneller|größer|älter|höher|länger|schwerer|früher|langsamer|kleiner|jünger|leichter|später)";
        String[] parts=s.split("[.;] ");
        if(parts.length<2||parts.length>40)return null;
        Matcher q=match("ist "+name+" "+kind+" als "+name,parts[parts.length-1]);
        if(!q.matches())return null;
        Map<String,Set<String>> graph=new HashMap<>();
        for(int i=0;i<parts.length-1;i++){
            Matcher edge=match(name+" ist "+kind+" als "+name,parts[i]);
            if(!edge.matches()||!edge.group(2).equals(q.group(2)))return null;
            graph.computeIfAbsent(edge.group(1),key->new HashSet<>()).add(edge.group(3));
        }
        for(String x:graph.keySet())if(reaches(graph,x,x))return new Workpad("Die Angaben widersprechen sich.","Vergleich · Zyklus");
        String a=q.group(1),b=q.group(3);
        return new Workpad(reaches(graph,a,b)?"Ja":a.equals(b)||reaches(graph,b,a)?"Nein":"Nicht bestimmbar","Vergleich · Reihenfolge");
    }
}
