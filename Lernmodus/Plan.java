package de.jarvis.lernmodus;
import java.math.*;
import java.util.*;
import java.util.regex.*;
import static de.jarvis.lernmodus.Workpad.*;

/** Closed arithmetic language. No calls, literals, loops, file or network operations. */
final class Plan {
    static final String[] names={"Zeitplan","Tarif","Kapazität"};
    final int type;
    final BigDecimal[] args;
    final BigDecimal expected;
    final String detail;
    Plan(int kind,BigDecimal check,String info,BigDecimal... values){
        type=kind;args=values;expected=check;detail=info;
    }
    boolean passes(String code){
        if(type==2)return "A B / CEIL".equals(code)&&args[1].signum()>0&&args[0].divide(args[1],0,RoundingMode.CEILING).compareTo(expected)==0;
        if(code==null||!code.matches("(?:[A-F+*/-]|MAX)(?: (?:[A-F+*/-]|MAX)){2,30}"))return false;
        Deque<BigDecimal> stack=new ArrayDeque<>();
        try{
            for(String token:code.split(" ")){
                int i=token.charAt(0)-'A';
                if(i>=0&&i<args.length)stack.push(args[i]);
                else{
                    BigDecimal b=stack.pop(),a=stack.pop(),v;
                    switch(token){
                        case "+":v=a.add(b);break;
                        case "-":v=a.subtract(b);break;
                        case "*":v=a.multiply(b);break;
                        case "/":v=a.divide(b);break;
                        case "MAX":v=a.max(b);break;
                        default:return false;
                    }
                    if(v.precision()>48||Math.abs(v.scale())>18)return false;
                    stack.push(v);
                }
            }
            return stack.size()==1&&stack.pop().compareTo(expected)==0;
        }catch(ArithmeticException|NoSuchElementException e){return false;}
    }
    static boolean qualify(int type,String code){
        Random r=new Random(5821);
        for(int i=0;i<64;i++){
            int a=1+r.nextInt(50),b=1+r.nextInt(50),c=i%4==0?a+b:r.nextInt(150),d=i%3==0?0:r.nextInt(30);
            int x=1+r.nextInt(15),n=1+r.nextInt(8);
            Plan p=type==2?Problem.batch(i%4==0?0:i%4==1?a*b:i%4==2?a*b-1:a*b+1,b):type==0?new Plan(0,num(Math.max(a+b,c)+d),"",num(a),num(b),num(c),num(d)):
              new Plan(1,num((d+c*x)*n),"",num(a),num(d+c*a),num(a+b),num(d+c*(a+b)),num(x),num(n));
            if(!p.passes(code))return false;
        }
        return true;
    }
    static BigDecimal num(long n){return BigDecimal.valueOf(n);}
    Workpad result(String code,String text){
        boolean checked=passes(code);
        String label=names[type]+(checked?" · Lehrerregel bestätigt":" · lokal berechnet");
        String answer=value(expected);
        if(!text.toLowerCase(Locale.GERMAN).matches("(?s).*\\b(nur|ausschließlich)\\b.*"))
            answer+=(type==0?" Minuten. ":type==1?" Euro. ":". ")+detail;
        return new Workpad(answer,label);
    }
    static Plan parse(String text){
        if(text.length()>1000||text.matches("(?s).*(?:@|://).*"))return null;
        String s=clean(text);
        Plan load=Problem.capacity(s);if(load!=null)return load;
        if(!s.contains("minuten")||s.matches(".*\\b(?:nicht|ohne|oder|statt|pause|später|früher|stunden?|sekunden?|rabatt|zusätzlich|mindestens|höchstens|prozent|außer|erst|doppelt|wenn|abzüglich|mehrwertsteuer|falls|ungefähr|schon|fast|etwa|vorher)\\b.*"))return null;
        s=NumberWords.translate(s);
        try{
            if(s.contains("grundgebühr")||s.contains("grundpreis"))return tariff(s);
            if(s.contains("gleichzeitig")||s.contains("parallel"))return time(s);
        }catch(ArithmeticException|IllegalArgumentException ex){return null;}
        return null;
    }
    static final String N="(\\d{1,5})",P="(\\d{1,7}(?:[.,]\\d{1,2})?)";
    static Plan tariff(String s){
        Matcher m=match("^(?:[\\p{L} -]{1,65} )?(?:grundgebühr|grundpreis) (?:je|pro) (auftrag|fahrt|buchung|einsatz) (?:plus|und) (?:minutenpreis|preis pro minute)[.:] "+
            N+" minuten (?:kosten )?"+P+" (?:euro|€)(?:, |; | und |\\. )"+N+" minuten (?:kosten )?"+P+" (?:euro|€)\\. (?:was kosten|wie teuer sind|berechne den preis für) "+N+
            " (?:getrennte |einzelne |separate )?(aufträge|fahrten|buchungen|einsätze) (?:zu je|je|mit je|à|von jeweils) "+N+" minuten(?: zusammen| insgesamt)?$",s);
        if(!m.matches()||!Arrays.asList("auftragaufträge","fahrtfahrten","buchungbuchungen","einsatzeinsätze").contains(m.group(1)+m.group(7)))return null;
        BigDecimal a=number(m.group(2)),b=number(m.group(3)),c=number(m.group(4)),d=number(m.group(5)),n=number(m.group(6)),x=number(m.group(8));
        if(a.signum()==0||c.signum()==0||x.signum()==0||n.signum()==0)return null;
        BigDecimal rate=d.subtract(b).divide(c.subtract(a)),base=b.subtract(rate.multiply(a));
        if(rate.signum()<0||base.signum()<0||rate.stripTrailingZeros().scale()>2||base.add(c.multiply(rate)).compareTo(d)!=0)return null;
        BigDecimal unit=base.add(rate.multiply(x));
        return new Plan(1,unit.multiply(n),"Jeweils "+value(base)+" Euro Grundpreis und "+value(rate)+" Euro pro Minute ergeben "+value(unit)+" Euro pro Vorgang, insgesamt "+value(n)+" Vorgänge.",a,b,c,d,x,n);
    }
    static Plan time(String s){
        String words="[\\p{L} -]{0,68}";
        Matcher m=match("^([\\p{L}-]+) "+words+N+" minuten"+words+"(?:danach|anschließend|dann) "+words+N+" minuten"+words+"\\. (?:gleichzeitig|parallel)(?: mit \\1| dazu)? "+words+N+" minuten"+words+
            "\\. (?:beide |gemeinsam |zum schluss |danach |anschließend )"+words+N+" minuten"+words+"\\. (?:wie viele minuten vergehen insgesamt|wie lange dauert (?:das|alles) insgesamt|gesamtdauer|gesamtzeit|wie viele minuten dauert alles)$",s);
        if(!m.matches()||!s.contains("gemeinsam")&&!s.contains("beide"))return null;
        int a=Integer.parseInt(m.group(2)),b=Integer.parseInt(m.group(3)),c=Integer.parseInt(m.group(4)),d=Integer.parseInt(m.group(5));
        Map<String,Reasoning.Job> jobs=new LinkedHashMap<>();
        for(int v:new int[]{a,b,c,d}){
            String key="S"+jobs.size();jobs.put(key,new Reasoning.Job(key,v));
        }
        jobs.get("S1").needs.add("S0");jobs.get("S3").needs.add("S1");jobs.get("S3").needs.add("S2");
        int total=Reasoning.duration(jobs);
        if(total!=Math.max(a+b,c)+d)return null;
        return new Plan(0,num(total),"Die parallelen Abläufe dauern "+(a+b)+" und "+c+" Minuten. Nach dem längeren kommen "+d+" gemeinsame Minuten dazu.",num(a),num(b),num(c),num(d));
    }
}
