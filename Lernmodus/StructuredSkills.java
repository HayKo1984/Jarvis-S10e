package de.jarvis.lernmodus;
import java.util.*;
import java.util.regex.*;

/** Closed-form tools for unambiguous tasks. All other cases go to the language model. */
final class StructuredSkills {
    static final String V="(-?\\d{1,6}(?:[.,]\\d{1,4})?)";
    static double n(Matcher m,int i){return NumericSkills.num(m.group(i));}
    static String f(double x){return Double.isFinite(x)?NumericSkills.fmt(x):null;}
    static Matcher find(String s,String pattern){return Pattern.compile(pattern).matcher(s);}
    static String solve(String raw){
        try{
            String s=Rules.clean(raw);
            if(s.length()>1600||s.matches("^(?:erkläre|prüfe|warum|schreibe|erfinde|übersetze|formuliere|stelle|erstelle|öffne|suche|recherchiere|nvidia|cloud|gemini|wenn|angenommen) .*"))return null;
            Matcher m=find(s,"(?:für|preis von) "+V+" (?:€|euro).*?(?:mit |gebe )?(?:einem |einer )?"+V+"(?:-| )(?:€|euro)");
            if(m.find()&&s.contains("rückgeld")&&n(m,2)>=n(m,1))return f(n(m,2)-n(m,1))+" €";
            m=find(s,"(?:um |ab |start |^)([01]?\\d|2[0-3]):([0-5]\\d)(?: uhr)?[^\\d]{0,40}(\\d{1,4}) minuten");
            if(m.find()&&s.matches(".*\\b(ende|endet|ankunft|fertig|später|ankommen)\\b.*")&&!s.matches(".*\\b(pause|früher|vorher|stunden)\\b.*")){
                int t=(int)(60*n(m,1)+n(m,2)+n(m,3))%1440;
                return String.format(Locale.ROOT,"%02d:%02d",t/60,t%60);
            }
            m=find(s,"(?:koordinaten|punkt)\\s*\\("+V+",\\s+"+V+"\\)");
            if(m.find()){
                double x=n(m,1),y=n(m,2);
                Matcher rotation=find(s,"(?:um )?(90|180|270|360)\\s*°");
                if(rotation.find()&&s.contains("ursprung")){
                    int turns=(int)n(rotation,1)/90;
                    if(s.contains("im uhrzeigersinn"))turns=4-turns;
                    else if(turns%2!=0&&!s.contains("gegen den uhrzeigersinn"))return null;
                    for(int i=0;i<turns;i++){double a=x;x=-y;y=a;}
                    return "("+f(x)+", "+f(y)+")";
                }
                Matcher moves=find(s,V+" (?:einheiten? )?nach (links|rechts|oben|unten)");
                int count=0;
                while(moves.find()){
                    count++;
                    switch(moves.group(2)){
                        case "links":x-=n(moves,1);break;
                        case "rechts":x+=n(moves,1);break;
                        case "oben":y+=n(moves,1);break;
                        case "unten":y-=n(moves,1);
                    }
                }
                if(count>0&&!s.contains("gedreht"))return "("+f(x)+", "+f(y)+")";
            }
            String[] compass={"Norden","Nordosten","Osten","Südosten","Süden","Südwesten","Westen","Nordwesten"};
            m=find(s,"(?:nach |richtung )(nordosten|südosten|südwesten|nordwesten|norden|osten|süden|westen)\\b.*?(\\d{1,3})\\s*°");
            if(m.find()&&n(m,2)%45==0&&s.indexOf('°')==s.lastIndexOf('°')){
                int sign=s.contains("gegen den uhrzeigersinn")||s.contains("nach links")?-1:s.contains("im uhrzeigersinn")||s.contains("nach rechts")?1:0;
                if(sign!=0)for(int i=0;i<8;i++)if(compass[i].equalsIgnoreCase(m.group(1)))return compass[Math.floorMod(i+sign*(int)n(m,2)/45,8)];
            }
            if(s.contains("luftlinie")||s.contains("endpunkt")){
                double x=0,y=0;int count=0;String unit=null;
                m=find(s,V+"\\s*(km|m|cm)? nach (norden|osten|süden|westen)");
                while(m.find()){
                    if(count++>0&&!Objects.equals(unit,m.group(2)))return null;
                    unit=m.group(2);
                    switch(m.group(3)){
                        case "norden":y+=n(m,1);break;
                        case "süden":y-=n(m,1);break;
                        case "westen":x-=n(m,1);break;
                        case "osten":x+=n(m,1);
                    }
                }
                if(count>0&&s.contains("luftlinie"))return f(Math.hypot(x,y))+(unit==null?"":" "+unit);
                if(count>0&&s.contains("(0,0)"))return "("+f(x)+", "+f(y)+")";
            }
            if(s.contains("rechteck")&&!s.contains("quadratmeter")){
                m=find(s,V+" (km|cm|mm|m) (?:lang|breit) und "+V+" \\2 (?:lang|breit)");
                if(m.find()&&(s.contains("umfang")||s.contains("flächeninhalt"))){
                    boolean area=s.contains("flächeninhalt");
                    return f(area?n(m,1)*n(m,3):2*(n(m,1)+n(m,3)))+" "+m.group(2)+(area?"²":"");
                }
            }
            m=find(s,V+" stunden? (?:lang )?(?:mit )?(?:konstant )?"+V+" km/h");
            if(m.find()&&s.contains("strecke")&&!s.contains("pause"))return f(n(m,1)*n(m,2))+" km";
            m=find(s,V+" liter (?:auf|pro) "+V+" km[^\\d]+?"+V+" km");
            if(m.find()&&n(m,2)>0&&s.contains("verbrauch"))return f(n(m,1)*n(m,3)/n(m,2))+" Liter";
            m=find(s,"(?:kostet|preis von) "+V+" (?:€|euro)[^\\d]{0,30}um "+V+"\\s*% (reduziert|gesenkt|erhöht)");
            if(m.find()&&s.matches(".*\\b(neue[rn]? preis|endpreis|nun|jetzt)\\b.*"))return f(n(m,1)*(1+(m.group(3).equals("erhöht")?1:-1)*n(m,2)/100))+" €";
            m=find(s,"(?:summe (?:ist |von )?)"+V+" und (?:die )?differenz (?:ist |von )?"+V);
            if(m.find()&&s.matches(".*\\b(größere|kleinere) zahl.*"))return f((n(m,1)+(s.contains("größere")?1:-1)*Math.abs(n(m,2)))/2);
            m=find(s,"für "+V+" personen[^\\d]{1,35}"+V+" (kg|g|ml|l)\\b[^\\d]{1,100}für "+V+" personen");
            if(m.find()&&n(m,1)>0)return f(n(m,2)*n(m,4)/n(m,1))+" "+m.group(3);
            m=find(s,"(?:^| )(?:fasst|passen) (?:maximal )?(\\d+) (\\p{L}+).*?für (\\d+) \\2\\b");
            if(m.find()&&s.contains("mindestens")&&n(m,1)>0)return f(Math.ceil(n(m,3)/n(m,1)));
            m=find(s,"(?:starte|beginne) (?:mit|bei) "+V+"[., ]+(.+)");
            if(m.matches()){
                double value=n(m,1);
                String steps=m.group(2).split("[.?] ")[0];
                int count=0;
                for(String op:steps.split(",\\s*| und ")){
                    Matcher calc=find(op,"(addiere|subtrahiere|multipliziere|dividiere) (?:das ergebnis )?(?:dann )?(?:mit |durch )?"+V);
                    if(!calc.matches())return null;
                    switch(calc.group(1)){
                        case "addiere":value+=n(calc,2);break;
                        case "subtrahiere":value-=n(calc,2);break;
                        case "multipliziere":value*=n(calc,2);break;
                        default:value/=n(calc,2);
                    }
                    count++;
                }
                if(count>0)return f(value);
            }
            if(s.contains("reihenfolge")&&s.contains("um")&&s.contains("zahlen")){
                m=find(s,"(?:kehre|drehe) die reihenfolge (?:dieser|der) zahlen um[: ]+([0-9 ,–—]+)");
                if(m.matches()){
                    String sep=s.contains("–")?" – ":s.contains("—")?" — ":", ";
                    List<String> data=Arrays.asList(m.group(1).split("\\s*[,–—]\\s*"));
                    Collections.reverse(data);return String.join(sep,data);
                }
            }
            m=find(s,"wie oft kommt der buchstabe [„\"']?(\\p{L})[“\"']?.*?[„\"]([^„“\"]+)[“\"](?: vor)?$");
            if(m.matches()&&!s.contains("beachten")){
                int wanted=m.group(1).charAt(0);
                return f(m.group(2).chars().filter(ch->ch==wanted).count());
            }
            if(s.contains("position im alphabet")&&s.contains("a=1")){
                Matcher word=find(raw,"[„\"]([A-Za-z]+)[“\"]");
                if(word.find()){
                    StringJoiner j=new StringJoiner("-");
                    for(char ch:word.group(1).toUpperCase(Locale.ROOT).toCharArray())j.add(Integer.toString(ch-'A'+1));
                    return j.toString();
                }
            }
            if(s.contains("transponier")){
                Matcher row=find(s,"\\[([0-9, \\-]+)\\]");List<String[]> rows=new ArrayList<>();
                while(row.find())rows.add(row.group(1).split(",\\s*"));
                m=find(s,"zeile (\\d+),? spalte (\\d+)");
                if(m.find())return rows.get((int)n(m,2)-1)[(int)n(m,1)-1].trim();
            }
            if(s.contains("breitensuche")&&s.contains("alphabetisch")){
                m=find(raw,"\\b([A-Z])-([A-Z])\\b");Map<String,TreeSet<String>> adj=new HashMap<>();
                while(m.find()){
                    adj.computeIfAbsent(m.group(1),k->new TreeSet<>()).add(m.group(2));
                    if(!s.contains("gerichteter graph"))adj.computeIfAbsent(m.group(2),k->new TreeSet<>()).add(m.group(1));
                }
                m=find(raw,"startet (?:bei|mit) ([A-Z])\\b");
                if(m.find()&&!adj.isEmpty()){
                    Set<String> seen=new LinkedHashSet<>();Queue<String> q=new ArrayDeque<>();
                    q.add(m.group(1));while(!q.isEmpty()){String v=q.remove();if(seen.add(v))q.addAll(adj.getOrDefault(v,new TreeSet<>()));}
                    return String.join(", ",seen);
                }
            }
        }catch(RuntimeException ignored){}
        return null;
    }
}
