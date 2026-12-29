package de.jarvis.lernmodus;
import java.util.*;
import java.util.regex.*;
import static de.jarvis.lernmodus.Strategy.*;

/** Bind quantities to roles before executing a learned plan. No benchmark identifiers. */
final class Composition {
    final Strategy goal;
    final long[] f;
    Composition(Strategy goal,long... facts){this.goal=goal;f=facts;}
    static boolean has(String text,String pattern){return Pattern.compile("\\b(?:"+pattern+")\\b").matcher(text).find();}
    static final Pattern quantities=Pattern.compile("(?<![\\p{L}\\d])\\d{1,7}(?![\\p{L}\\d])");
    static final Pattern clocks=Pattern.compile("\\b([01]?\\d|2[0-3]):([0-5]\\d)\\b");
    static final String bins="fahrten?|touren|wagen|fahrzeuge|autos|busse|kleinbusse|kisten|kartons|pakete|körbe|säcke|beutel|tische|reihen|gruppen|zimmer|seiten|bögen|schachteln|boxen|regale|container|plätze|schalen|paletten|flüge|durchgänge|flaschen|bleche|boote|ladungen|transporte|runden|läufe|behälter|gläser";
    static final class Fact {
        final long n;
        final String left,right;
        Fact(String text,Matcher m){
            n=Long.parseLong(m.group());
            // Only nearby words in this clause qualify a number.
            String before=text.substring(0,m.start()).replaceFirst("^.*[.;,!?\\d]","").trim();
            String after=text.substring(m.end()).split("[.;,!?\\d]",2)[0].trim();
            left=before.substring(Math.max(0,before.length()-65));right=after.substring(0,Math.min(65,after.length()));
        }
        boolean rate(){
            return has(left,"je|pro|jeweils|zu je|jeden|jede|jedes|fasst|fassen|passen|bietet|maximal|höchstens|takt|für je|à")
                ||right.matches("^(?:freie )?(plätze|sitzplätze|sitze)(?: .*|$)")||right.matches("^(?:[a-zäöüß]+ )?(?:pro|je) [a-zäöüß]+.*");
        }
        boolean taken(){
            return has(right,"erledigt|weg|abgeholt|verkauft|versandt|verschickt|verteilt|verbraucht|defekt|verdorben|beschädigt|ausgeliefert|geliefert|entfernt|verladen|verpackt|kaputt|aussortiert|verloren|gespendet|transportiert");
        }
        boolean existing(){
            return right.matches("^(?:"+bins+")\\b.*")&&(has(right,"schon|bereits|stehen|vorhanden|fertig|bereit|warten|aufgebaut|belegt|bestuhlt|gefüllt|mit|für")||has(left,"schon|bereits|stehen|vorhanden"));
        }
    }
    static final String MEASURE="(kg|g|ml|l|liter|kilogramm|gramm|milliliter)";
    static final String PACK="(?:beutel|tüten|pakete|säcke|portionen|flaschen|gläser|kanister|dosen|packungen|boxen|fässer|kisten)";
    static long scale(String unit){return unit.matches("kg|kilogramm|l|liter")?1000:1;}
    static boolean mass(String unit){return unit.endsWith("g")||unit.endsWith("gramm");}
    static Composition packaging(String s){
        Matcher m=Pattern.compile("^(?:wir haben |ich habe |es gibt )?(\\d{1,4}) "+PACK+" (?:mit |zu )?(?:je|jeweils|à) (\\d{1,4}) ?"+MEASURE+"(?: \\p{L}+)?[.;] wie viele (\\d{1,4})[ -]?"+MEASURE+"[ -]"+PACK+" (?:lassen sich (?:damit |daraus )?(?:vollständig |ganz )?füllen|kann ich (?:damit |daraus )?(?:vollständig |ganz )?füllen|brauche ich(?: dafür)?|sind (?:mindestens )?nötig)$").matcher(s);
        if(!m.matches()||mass(m.group(3))!=mass(m.group(5)))return null;
        long total=Long.parseLong(m.group(1))*Long.parseLong(m.group(2))*scale(m.group(3));
        long capacity=Long.parseLong(m.group(4))*scale(m.group(5));
        if(total>10000000||capacity==0)return null;
        return s.endsWith("füllen")?new Composition(FULL,total,0,capacity):new Composition(NEED,total,0,0,capacity,capacity);
    }
    static String merge(String s){
        // Only combine clearly compatible quantities when separation is not required.
        if(has(s,"getrennt|sortenrein|einzeln|separat|je farbe|je sorte|pro sorte|pro farbe"))return s;
        Matcher m=Pattern.compile("^(?:ich habe |wir haben |es gibt )?(\\d{1,6}) (?:\\p{L}+ )?(\\p{L}+) und (\\d{1,6}) (?:\\p{L}+ )?\\2[.;] ").matcher(s);
        if(!m.find()&&has(s,"gemischt|mischen|gemeinsam|zusammen")){
            m=Pattern.compile("^(?:ich habe |wir haben |es gibt )?(\\d{1,6}) (\\p{L}+e) und (\\d{1,6}) \\p{L}+e \\p{L}+[.;] ").matcher(s);
            if(!m.find())return s;
        }else if(!m.lookingAt())return s;
        long sum=Long.parseLong(m.group(1))+Long.parseLong(m.group(3));
        return sum+" stück. "+s.substring(m.end());
    }
    static Composition parse(String text){
        if(text.length()>640||text.contains("@")||text.contains("://"))return null;
        String s=Workpad.clean(text);
        if(s.matches("^(?:cloud|nvidia|gemini|suche|recherchiere|übersetze|schreibe|erkläre|öffne|lokal|wiederhole|z\\.ai|zai|schnell|lfm|qwen)\\b.*"))return null;
        if(has(s,"kg|gramm|kilogramm|liter|milliliter|ml|g|l")||s.matches(".*\\d(?:kg|g|ml|l)\\b.*"))return packaging(NumberWords.translate(s));
        if(!has(s,"wie viele|wie vielen|wieviele|wie lange|wann|wie viel")||s.matches(".*(?:\\d[.,]\\d|[-+%€=/]|\\d{8}).*")||
            has(s,"nicht|kein|keine|ohne|oder|statt|ungefähr|etwa|weniger|pause|verzögerung|gestern abend|morgen früh|doppelt|stunden?|sekunden?|euro|kosten|preis|kilometer|maximal insgesamt|halb|später|früher|überschneidung|außer|restlos|kapazitätsverlust"))return null;
        if(s.contains(":")&&s.contains("minuten"))return waitTime(s);
        if(s.contains("minuten"))return parallel(s);
        Matcher question=Pattern.compile("\\b(?:wie viele|wieviele)\\b").matcher(s);
        if(!question.find())return null;
        String q=s.substring(question.end()).trim();
        if(question.find()||q.contains("?"))return null;
        s=merge(NumberWords.translate(s)).replaceAll("(\\d{1,7}) (\\p{L}+ )?von (\\d{1,7}) (?:bereits |schon )?(weg|versandt|verkauft|verladen|erledigt|verteilt|verbraucht|defekt|beschädigt|verpackt)\\b","$3 insgesamt. $1 $2$4");
        List<Fact> inputs=new ArrayList<>();
        Matcher m=quantities.matcher(s);
        while(m.find())inputs.add(new Fact(s,m));
        if(inputs.size()<2||inputs.size()>5)return null;
        boolean remaining=has(q,"übrig|rest|außerhalb|unverpackt|übrigbleiben");
        boolean full=has(q,"vollständige|vollständigen|ganze|komplette|volle|vollständig|voll");
        boolean all=has(q,"insgesamt|inklusive|einschließlich|zusammen|gesamt");
        if(!remaining&&!full&&!has(q,bins))return null;
        if(!has(s,"je|jeweils|pro|à|jeden|jede|jeder|jedes|fasst|fassen|passen|bietet|sitzplätze|plätze|sitze|nimmt|nehmen|weitere|weitere[nr]?|gruppen von|von je"))return null;
        Fact total=null,done=null,count=null,base=null,size=null;
        for(int i=0;i<inputs.size();i++){
            Fact v=inputs.get(i);
            boolean initial=has(v.left,"erste|ersten|erster|erstes")&&v.rate();
            if(initial&&!v.taken()&&i+1<inputs.size()){
                if(base!=null||count!=null)return null;
                base=v;
            }else if(v.existing()&&!v.rate()){
                if(count!=null||base!=null)return null;
                count=v;
            }else if(v.taken()&&!v.rate()&&!v.right.matches(".*\\b(?:zu|sollen|müssen|werden)\\b.*")&&!has(v.left,"wir verschicken|wir versenden|wir verteilen")){
                if(done!=null)return null;
                done=v;
            }else if(v.rate()||v.left.endsWith("zu")||v.left.endsWith("andere")){
                if(count!=null&&base==null&&i+1<inputs.size()&&has(v.left,"mit|für|jeweils|je")){
                    base=v;
                }else if(size==null)size=v;else return null;
            }else if(total==null)total=v;else return null;
        }
        if(total==null||size==null||size.n==0||has(q,"sitzplätze|plätze|sitze")&&!remaining)return null;
        long a=total.n,b=done==null?0:done.n,c=count==null?(base==null?0:1):count.n,d=base==null?size.n:base.n;
        if(b>a||d==0)return null;
        if(remaining||full)return c==0?new Composition(remaining?REST:FULL,a,b,size.n):null;
        if(c>0&&!all&&!has(q,"weitere|weitere[nr]?|zusätzliche|zusätzlich|noch|fehlen"))return null;
        return new Composition(all?TOTAL:NEED,a,b,c,d,size.n);
    }
    static Composition waitTime(String s){
        if(has(s,"zu spät|verpasst|verspätung|fällt aus|nachts|mitternacht|umsteigen|umstieg|fahrzeit"))return null;
        if(!has(s,"warte|warten|wartezeit|bis zur|bis zum|bis die|bis der")||!has(s,"alle|takt|taktung"))return null;
        Matcher m=clocks.matcher(s);
        List<Integer> times=new ArrayList<>();int arrival=-1;
        while(m.find()){
            String context=s.substring(0,m.start()).replaceFirst("^.*[.;,]","");
            if(has(context,"ich|wir|ankunft|erreiche|erreichen|stehe|stehen")){if(arrival!=-1)return null;arrival=times.size();}
            times.add(60*Integer.parseInt(m.group(1))+Integer.parseInt(m.group(2)));
        }
        if(times.size()!=2||arrival<0||!has(s,"erste|ersten|erstmals|zuerst|ab|beginn|beginnt|startet|fährt"))return null;
        String rest=clocks.matcher(NumberWords.translate(s)).replaceAll(" ");
        Matcher tick=Pattern.compile("alle (\\d{1,3}) minuten").matcher(rest);
        if(!tick.find()||quantities.matcher(tick.replaceFirst(" ")).find())return null;
        tick.reset();tick.find();
        int period=Integer.parseInt(tick.group(1));
        if(period==0)return null;
        int a=times.get(arrival),b=times.get(1-arrival);
        if(a>b&&a+(period-(a-b)%period)%period>=1440)return null;
        return new Composition(WAIT,a,b,period);
    }
    static boolean refers(String prefix,String clause){
        for(String word:clause.split("[^a-zäöüß]+")){
            if(word.length()<=3||word.matches("erste[nr]?|zweite[nr]?|beiden|nach|läuft|starten|beginnen|gleichzeitig|minuten|braucht|benötigt|weitere|dauert|parallel|dann|folgt|anschließend|dafür|direkt|weitere[nr]?"))continue;
            String root=word.replaceFirst("(?:en|er|es|s)$","");
            if(root.length()>=3&&has(prefix,root+"(?:en|er|es|s)?"))return true;
        }
        return false;
    }
    static Composition parallel(String s){
        if(has(s,"tage|tage[n]?|geräte|stücke|uhr|mal|wiederholt|dazwischen|unterschied|gespart|ersparnis"))return null;
        if(!has(s,"gleichzeitig|parallel|zeitgleich")||!has(s,"alles|insgesamt|alle|gesamtdauer|gesamtzeit|zusammen"))return null;
        String t=NumberWords.translate(s.replaceFirst("^(?:zwei|2) (?=\\p{L}+ (?:beginnen|starten|laufen))",""));
        Matcher m=quantities.matcher(t);
        long[] values=new long[5];int n=0;String[] branch=new String[2];
        while(m.find()){
            if(n>=4)return null;
            String before=t.substring(0,m.start()).replaceFirst("^.*\\d","").trim();
            int pos=n;
            if(n<2)branch[n]=before.replaceFirst("^.*(?:gleichzeitig|parallel|zeitgleich)[.;,] ","");
            if(n==2){
                if(!has(before,"nach|anschließend|danach|darauf|sobald|im anschluss"))return null;
                if(has(before,"beiden|gemeinsam|danach|anschließend"))pos=4;
                else if(has(before,"zweiten|zweiter|nach b|nach maschine b"))pos=3;
                else if(!has(before,"ersten|erster|nach a|nach maschine a")){
                    boolean a=refers(branch[0],before),b=refers(branch[1],before);
                    if(a==b)return null;
                    pos=a?2:3;
                }
            }
            if(n==3){
                if(values[4]!=0||!has(before,"gemeinsam|beiden|zum schluss"))return null;
                pos=4;
            }
            values[pos]=Long.parseLong(m.group());n++;
        }
        if(n<2||!t.matches(".*\\d+ minuten.*"))return null;
        return new Composition(JOIN,values);
    }
    Workpad run(String expr,String text){
        long v;
        try{v=goal.eval(expr,f);}catch(RuntimeException bad){return null;}
        if(!goal.valid(v,f))return null;
        String method=goal.label+" · Gegenprobe bestanden";
        if(text.toLowerCase(Locale.GERMAN).matches("(?s).*\\b(nur|ausschließlich)\\b.*"))return new Workpad(""+v,method);
        long a=f[0],b=f[1],c=f[2];
        String reason;
        if(has(text.toLowerCase(Locale.GERMAN),"kg|gramm|kilogramm|liter|milliliter|ml|g|l")||text.toLowerCase(Locale.GERMAN).matches(".*\\d(?:kg|g|ml|l)\\b.*"))
            return new Workpad(goal==FULL?"Vollständig füllen lassen sich "+v+" Behälter.":"Du brauchst "+v+" Behälter.",method);
        switch(goal){
            case WAIT:reason="Wartezeit: "+v+" Minuten. Die nächste Abfahrt ist um "+String.format(Locale.GERMAN,"%02d:%02d",(a+v)/60,(a+v)%60)+" Uhr.";break;
            case JOIN:reason=v+" Minuten. Die parallelen Zweige dauern "+(a+c)+" und "+(b+f[3])+" Minuten."+(f[4]>0?" Dazu kommen "+f[4]+" Minuten gemeinsam.":"");break;
            case REST:case FULL:reason="Aus "+(a-b)+" Stück entstehen "+((a-b)/c)+" volle Gruppen zu je "+c+". Übrig bleiben "+((a-b)%c)+".";break;
            default:
                long need=Math.max(0,a-b-c*f[3]),more=v-(goal==TOTAL?c:0);
                reason=(goal==TOTAL?"Insgesamt ":"Zusätzlich ")+v+". Für "+need+" verbleibende Stück werden "+more+" Einheiten mit je "+f[4]+" Plätzen benötigt.";
        }
        return new Workpad(reason,method);
    }
}

