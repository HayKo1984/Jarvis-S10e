package de.jarvis.lernmodus;
import java.util.*;
import java.util.regex.*;
import static de.jarvis.lernmodus.Workpad.*;

final class Deduction {
    // Literals 0,1,2,3 stand for A, not A, B, not B. Infer all sound cross-variable steps.
    static boolean holds(int world,int literal){
        return ((world>>(literal/2))&1)!=(literal&1);
    }
    static int learn(){
        int mask=0;
        for(int i=0;i<4;i++)for(int j=0;j<4;j++){
            if(i/2==j/2)continue;
            boolean ok=true;
            for(int w=0;w<4;w++){
                if(holds(w,0)&&!holds(w,2))continue;
                if(holds(w,i)&&!holds(w,j))ok=false;
            }
            if(ok)mask|=1<<(4*i+j);
        }
        return mask;
    }
    static final int learned=learn();
    final List<String> atoms=new ArrayList<>();
    final List<int[]> rules=new ArrayList<>();
    final Set<Integer> facts=new HashSet<>();
    int literal(String s){
        s=s.replaceFirst("^dann ","").trim();
        boolean neg=s.matches(".*\\bnicht\\b.*");
        s=s.replaceFirst("\\bnicht\\b","").replaceAll(" +"," ").trim();
        if(s.matches(".*\\b(oder|und|kein|keine|nicht|wenn|manchmal|nie|vielleicht|immer|nur|kann|wahrscheinlich|möglicherweise)\\b.*"))throw new IllegalArgumentException();
        Matcher flag=match("([a-z])(?: gilt| eintritt| tritt ein)?|(?:gilt|tritt) ([a-z])(?: ein)?",s);
        Matcher verb=match("(.+?) (läuft|leuchtet|regnet|brennt|ausfällt|startet|stoppt|blinkt|öffnet|schließt|klingelt|fällt aus|ist|wird)(?: (.+))?",s);
        Matcher front=match("(läuft|leuchtet|regnet|brennt|startet|stoppt|blinkt|öffnet|schließt|klingelt|fällt|ist|wird) (.+)",s);
        if(flag.matches())s=flag.group(1)==null?flag.group(2):flag.group(1);
        else if(s.matches(".+ (ist|wird)$"))s=s.replaceFirst("^((?:(?:der|die|das) )?\\p{L}+) (.+) (ist|wird)$","$1 $3 $2");
        else if(front.matches()){
            String subject=front.group(2);
            if(front.group(1).matches("ist|wird"))s=subject.replaceFirst("^((?:(?:der|die|das) )?\\p{L}+) (.+)$","$1 "+front.group(1)+" $2");
            else if(front.group(1).equals("fällt")&&subject.endsWith(" aus"))s=subject.substring(0,subject.length()-4)+" fällt aus";
            else s=subject+" "+front.group(1);
        }else if(verb.matches())s=s.replaceFirst(" ausfällt$"," fällt aus");
        if(s.isEmpty()||!s.matches("[\\p{L} ]{1,70}"))throw new IllegalArgumentException();
        if(!atoms.contains(s))atoms.add(s);
        if(atoms.size()>10)throw new IllegalArgumentException();
        return 2*atoms.indexOf(s)+(neg?1:0);
    }
    // Independent check by enumeration. 0 inconsistent, 1 entailed, 2 not entailed.
    int witness=-1;
    int check(int goal){
        witness=-1;
        int result=0;
        worlds:for(int w=0;w<(1<<atoms.size());w++){
            for(int f:facts)if(!holds(w,f))continue worlds;
            for(int[] rule:rules)if(holds(w,rule[0])&&!holds(w,rule[1]))continue worlds;
            if(!holds(w,goal)){witness=w;return 2;}
            result=1;
        }
        return result;
    }
    Set<Integer> derive(int mask){
        Set<Integer> known=new HashSet<>(facts);
        boolean changed;
        do{
            changed=false;
            for(int[] rule:rules){
                int[] lit={rule[0],rule[0]^1,rule[1],rule[1]^1};
                for(int i=0;i<16;i++)if((mask&(1<<i))!=0&&known.contains(lit[i/4]))
                    changed|=known.add(lit[i%4]);
            }
        }while(changed);
        return known;
    }
    Workpad infer(String[] parts,boolean brief){
        if(!parts[0].startsWith("wenn "))return null;
        for(int j=0;j<parts.length-1;j++){
            String line=parts[j];
            if(line.startsWith("wenn ")){
                String[] pair=line.substring(5).split(", ");
                if(pair.length!=2)return null;
                rules.add(new int[]{literal(pair[0]),literal(pair[1])});
            }else facts.add(literal(line));
        }
        Matcher m=match("(?:ist (?:damit |es )?(?:sicher|zwingend), dass|folgt (?:daraus )?zwingend(?:, dass)?|muss|gilt zwingend) (.+)",parts[parts.length-1]);
        if(!m.matches())return null;
        String q=m.group(1).replaceFirst(" ausfallen$"," fällt aus").replaceFirst(" laufen$"," läuft").replaceFirst(" leuchten$"," leuchtet");
        int size=atoms.size(),goal=literal(q);
        if(atoms.size()!=size)return null;
        int verified=check(goal);
        if(verified==0)return new Workpad("Die Voraussetzungen widersprechen sich.","Logik · Widerspruch");
        boolean yes=verified==1;
        boolean derived=derive(learned).contains(goal);
        String msg=yes?"Ja":"Nein";
        if(!brief)msg+=yes?". Die Aussage gilt in allen Fällen, die zu den Angaben passen.":". Die Angaben können auch stimmen, wenn die Aussage falsch ist.";
        if(!brief&&!yes&&witness>=0&&atoms.size()<=4){
            StringJoiner j=new StringJoiner(", ");
            for(int i=0;i<atoms.size();i++)j.add("„"+atoms.get(i)+"“ "+(holds(witness,2*i)?"wahr":"falsch"));
            msg+=" Ein Gegenbeispiel ist "+j+".";
        }
        return new Workpad(msg,derived==yes?"Regellogik · Gegenprobe":"Regellogik · Fallprüfung");
    }
    static String title(String name){return name.substring(0,1).toUpperCase(Locale.GERMAN)+name.substring(1);}
    static Workpad race(String[] parts){
        String q=parts[parts.length-1];
        if(!q.matches("wer (?:war|ist|kommt|kam|liegt|steht)(?: von (?:den )?\\p{L}+)? (?:zuerst|erster|vorne|letzter|zuletzt|hinten)(?: da| an| im ziel)?"))return null;
        boolean last=q.matches(".*\\b(letzter|zuletzt|hinten)\\b.*");
        Map<String,String> alias=new HashMap<>();
        Map<String,Set<String>> graph=new HashMap<>();
        List<String[]> edges=new ArrayList<>();
        for(int i=0;i<parts.length-1;i++){
            Matcher label=match("(\\p{L}+) (?:trägt|hat) (?:den|die|das|eine|einen|ein) (\\p{L}+)(?: an)?",parts[i]);
            if(label.matches()){
                if(alias.put(label.group(2),label.group(1))!=null)return null;
                continue;
            }
            Matcher subject=match("die person mit (?:dem|der) (\\p{L}+) (?:kommt|kam|ist|war|liegt|steht|landet) (vor|nach|hinter) (\\p{L}+)(?: an| im ziel)?",parts[i]);
            if(subject.matches()){
                edges.add(new String[]{subject.group(1),subject.group(2),subject.group(3),"left"});
                continue;
            }
            Matcher edge=match("(\\p{L}+) (?:kommt|kam|ist|war|liegt|steht|landet) (vor|nach|hinter) (?:der person mit (?:dem|der) )?(\\p{L}+)(?: an| im ziel)?",parts[i]);
            if(!edge.matches())return null;
            edges.add(new String[]{edge.group(1),edge.group(2),edge.group(3),parts[i].contains("person mit ")?"alias":""});
        }
        for(String[] e:edges){
            String a=e[3].equals("left")?alias.get(e[0]):e[0],b=e[3].equals("alias")?alias.get(e[2]):e[2];
            if(a==null||b==null)return null;
            graph.computeIfAbsent(a,x->new HashSet<>());graph.computeIfAbsent(b,x->new HashSet<>());
            if(e[1].equals("vor")!=last)graph.get(a).add(b);else graph.get(b).add(a);
        }
        if(graph.size()<2||graph.size()>19||!graph.keySet().containsAll(alias.values()))return null;
        Set<String> possible=new HashSet<>(graph.keySet());
        for(String v:graph.keySet()){
            if(reaches(graph,v,v))return new Workpad("Die Reihenfolge widerspricht sich.","Reihenfolge · Zyklus");
            possible.removeAll(graph.get(v));
        }
        return new Workpad(possible.size()==1?title(possible.iterator().next()):"unbekannt","Reihenfolge · Eindeutigkeit geprüft");
    }
    static Workpad solve(String text){
        if(text.length()>900||text.contains("@")||text.contains("://"))return null;
        String s=clean(text).replaceFirst("[.? ]+nur (?:den )?namen(?: oder unbekannt)?$","");
        if(s.matches("^(?:cloud|nvidia|gemini|zai|z\\.ai|suche|recherchiere|übersetze|erkläre|lokal|schreibe|öffne|qwen|lfm|schnell)\\b.*"))return null;
        String[] parts=s.split("[.;] ");
        if(parts.length<2||parts.length>20)return null;
        boolean brief=text.toLowerCase(Locale.GERMAN).contains("nur ");
        try{
            if(s.startsWith("wenn "))return new Deduction().infer(parts,brief);
            if(parts.length==2&&parts[0].matches(".*\\b(korreliert|korrelieren|gleichzeitig|einher|zusammenhang|häufiger)\\b.*")&&
                parts[1].matches("(beweist|belegt|zeigt) (das|dies) allein, dass .*\\b(verursacht|verursachen|ursache|bewirkt|auslöst)\\b.*"))
                return new Workpad(brief?"Nein":"Nein. Ein gemeinsamer Einfluss könnte beides erklären. Die Beobachtung allein zeigt keine Ursache.","Zusammenhang und Ursache");
            Workpad w=race(parts);
            return w!=null?w:Choice.solve(NumberWords.translate(s),brief);
        }catch(IllegalArgumentException|ArithmeticException e){return null;}
    }
}

