package de.jarvis.lernmodus;
import java.util.*;
import java.util.regex.*;
import java.math.BigDecimal;

/** Small, bounded numerical tools. No script evaluation or external calls. */
final class NumericSkills {
    static final String N="(-?\\d{1,9}(?:[.,]\\d{1,7})?)";
    static double num(String s){return Double.parseDouble(s.replace(',','.'));}
    static boolean same(double a,double b){return Double.isFinite(a)&&Double.isFinite(b)&&Math.abs(a-b)<1e-7;}
    static String fmt(double x){return BigDecimal.valueOf(x).stripTrailingZeros().toPlainString().replace('.',',');}
    static boolean prime(int a){
        if(a<2)return false;
        for(int i=2;i<=a/i;i++)if(a%i==0)return false;
        return true;
    }
    static int nextPrime(int a){do{a++;}while(!prime(a));return a;}
    static Double sequence(double[] x){
        int n=x.length;
        if(n<4||n>60)return null;
        double last=x[n-1],prev=x[n-2];
        boolean primes=n>=5;
        for(int i=0;i<n;i++)if(x[i]!=Math.floor(x[i])||x[i]<2||x[i]>1000000||!prime((int)x[i])||i>0&&nextPrime((int)x[i-1])!=x[i])primes=false;
        if(primes)return (double)nextPrime((int)last);
        for(int k=0;k<=4;k++){
            if(k>0&&n<5)break;
            double[] z=new double[n-1];
            for(int i=1;i<n;i++)z[i-1]=x[i]-k*x[i-1];
            boolean constant=true,linear=true;
            for(int i=1;i<z.length;i++){
                constant&=same(z[i],z[0]);
                linear&=same(z[i]-z[i-1],z[1]-z[0]);
            }
            if(constant)return k*last+z[n-2];
            if(linear&&n>=5)return k*last+2*z[n-2]-z[n-3];
        }
        if(x[0]!=0&&prev!=0){
            double ratio=x[1]/x[0];boolean geo=true,factorial=n>=5;
            for(int i=1;i<n;i++){
                geo&=same(x[i],x[i-1]*ratio);
                factorial&=same(x[i],x[i-1]*(ratio+i-1));
            }
            if(geo)return last*ratio;
            if(factorial)return last*(ratio+n-1);
        }
        for(int i=2;i<n;i++)if(!same(x[i],x[i-1]+x[i-2]))return null;
        return last+prev;
    }
    static final class Expr {
        String s; int i;
        Expr(String s){this.s=s.replace(" ","").replace(',','.');}
        boolean eat(char c){if(i<s.length()&&s.charAt(i)==c){i++;return true;}return false;}
        double sum(){double x=product();while(true){if(eat('+'))x+=product();else if(eat('-'))x-=product();else return x;}}
        double product(){double x=factor();while(true){if(eat('*')||eat('·')||eat('×'))x*=factor();else if(eat('/')||eat('÷'))x/=factor();else return x;}}
        double factor(){
            if(eat('-'))return -factor();
            double x;
            if(eat('(')){x=sum();if(!eat(')'))throw new IllegalArgumentException();}
            else{int a=i;while(i<s.length()&&"0123456789.".indexOf(s.charAt(i))>=0)i++;x=num(s.substring(a,i));}
            return eat('^')?Math.pow(x,factor()):x;
        }
    }
    static Double solve(String input){
        try{
            String s=input.toLowerCase(Locale.GERMAN).trim().replaceAll("\\s+"," ").replaceFirst("[?.!]+$","").trim();
            if(s.matches("^(?:erkläre|prüfe|warum|schreibe|erfinde|übersetze|formuliere|stelle|erstelle|öffne|suche|recherchiere|nvidia|cloud|gemini|wenn|angenommen) .*"))return null;
            Matcher m=Pattern.compile("(?:(?:wie viel|wieviel) (?:ist|sind) |berechne[: ]+|was ist )?"+N+"\\s*(?:%|prozent) von "+N).matcher(s);
            if(m.matches())return num(m.group(1))*num(m.group(2))/100;
            m=Pattern.compile(".*\\b(median|durchschnitt|mittelwert|summe) (?:der zahlen |von )?(-?\\d+(?:(?:,\\s*| und )-?\\d+)+)").matcher(s);
            if(m.matches()){
                double[] x=Arrays.stream(m.group(2).split(",\\s*| und ")).mapToDouble(Double::parseDouble).sorted().toArray();
                int n=x.length;
                if(m.group(1).equals("median"))return (x[n/2]+x[(n-1)/2])/2;
                return Arrays.stream(x).sum()/(m.group(1).equals("summe")?1:n);
            }
            m=Pattern.compile(".*\\b(?:reihe|zahlenfolge|folge)\\b[^0-9]*?(-?\\d+(?:,\\s*-?\\d+){3,})\\s*,?").matcher(s);
            if(m.matches())return sequence(Arrays.stream(m.group(1).split(",\\s*")).mapToDouble(Double::parseDouble).toArray());
            m=Pattern.compile(".*\\bwinkel\\b.*\\b(\\d{1,2}):(\\d\\d) uhr").matcher(s);
            if(m.matches()&&!s.contains("größer")&&num(m.group(2))<60){
                double d=Math.abs(30*(num(m.group(1))%12)-5.5*num(m.group(2)));
                return Math.min(d,360-d);
            }
            m=Pattern.compile("(?:wie viele? |wieviele? )?(minuten|sekunden|stunden) sind "+N+" (minuten|sekunden|stunden)").matcher(s);
            if(m.matches()){
                List<String> units=Arrays.asList("sekunden","minuten","stunden");
                return num(m.group(2))*Math.pow(60,units.indexOf(m.group(3))-units.indexOf(m.group(1)));
            }
            m=Pattern.compile(".*\\brest\\b[^0-9]*(\\d{1,9})\\^(\\d{1,5}) bei division durch (\\d{1,8})").matcher(s);
            if(m.matches()){
                long z=1,a=Long.parseLong(m.group(1)),b=Long.parseLong(m.group(3));
                for(int i=Integer.parseInt(m.group(2));i>0;i--)z=z*(a%b)%b;
                return (double)(z%b);
            }
            m=Pattern.compile("(?:.*[: ]+)?"+N+"\\s*x\\s*([+-])\\s*"+N+"\\s*=\\s*"+N).matcher(s);
            if(m.matches())return (num(m.group(4))-(m.group(2).equals("+")?1:-1)*num(m.group(3)))/num(m.group(1));
            s=s.replaceFirst("^(?:berechne|rechne|was ist|wie viel ist|wieviel ist)[: ]+","");
            if(s.length()<=100&&s.matches("[0-9 +*/.,×·÷()^\\-]+")&&!s.matches(".*\\d +\\d.*")&&s.matches(".*[+*/×·÷^\\-].*")){
                Expr e=new Expr(s);double x=e.sum();if(e.i==e.s.length()&&Double.isFinite(x))return x;
            }
        }catch(RuntimeException ignored){}
        return null;
    }
}
