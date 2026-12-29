package de.jarvis.lernmodus;
import java.util.*;

/** Small pure expression language for classroom proposals. No scripts or external access. */
enum Strategy {
    NEED("Zusätzliche Einheiten","A Stück insgesamt, B Stück erledigt, C vorhandene Behälter mit je D Plätzen. Wie viele zusätzliche Behälter der Größe E werden noch benötigt?",5),
    TOTAL("Gesamtzahl","Wie NEED, aber vorhandene C Behälter mitzählen, auch wenn nicht voll.",5),
    REST("Restmenge","A Stück, B davon entfernt. Wie viele Stück bleiben nach Bildung voller Gruppen der Größe C übrig?",3),
    FULL("Volle Gruppen","A Stück, B davon entfernt. Zahl vollständiger Gruppen der Größe C.",3),
    WAIT("Wartezeit","A Ankunft und B erste Abfahrt in Tagesminuten, C Takt in Minuten. Wartezeit bis zur ersten Abfahrt ab Ankunft, auch vor B, sofortiger Einstieg erlaubt.",3),
    JOIN("Parallele Abläufe","A und B starten gleichzeitig. Nach A folgt C, nach B folgt D. Sobald beide Zweige fertig sind, folgt E. Gesucht Gesamtdauer.",5);
    final String label,description; final int vars;
    Strategy(String label,String description,int vars){this.label=label;this.description=description;this.vars=vars;}
    static String assignment(){
        String s="Liefere je Aufgabe nur eine Zeile NAME|Postfixformel. Trenne Symbole mit Leerzeichen. Keine Erklärungen. Variablen A bis E, nichtnegative ganze Zahlen. Nur folgende binäre Operatoren: + - * MAX MOD (Rest), DIV (abrunden), UP (aufgerundet teilen). Einzige erlaubte Konstante 0. Beispiel X Y - 0 MAX bedeutet die nichtnegative Differenz. Keine negativen Eingaben für DIV MOD UP, alle Kapazitäten und Takte positiv. Bereits erledigte und vorhandene Mengen nicht doppelt zählen. Fehlbedarf mindestens null. Bei WAIT auch den Fall A kleiner B beachten.\n";
        for(Strategy k:values())s+=k.name()+"|"+k.description+"\n";
        return s;
    }
    long eval(String program,long... values){
        if(program==null||program.length()>100||values.length!=vars)throw new IllegalArgumentException();
        long[] stack=new long[32];int n=0;
        String[] parts=program.split(" ");
        if(parts.length>31)throw new IllegalArgumentException();
        for(String t:parts){
            if(t.equals("0")){stack[n++]=0;continue;}
            if(t.length()==1&&t.charAt(0)>='A'&&t.charAt(0)<'A'+vars){stack[n++]=values[t.charAt(0)-'A'];continue;}
            if(n<2)throw new IllegalArgumentException();
            long y=stack[--n],x=stack[--n];
            switch(t){
                case "+": stack[n++]=Math.addExact(x,y);break;
                case "-": stack[n++]=Math.subtractExact(x,y);break;
                case "*": stack[n++]=Math.multiplyExact(x,y);break;
                case "MAX":stack[n++]=Math.max(x,y);break;
                case "MOD":case "DIV":case "UP":
                    if(x<0||y<=0)throw new ArithmeticException();
                    stack[n++]=t.equals("MOD")?x%y:x/y+(t.equals("UP")&&x%y!=0?1:0);break;
                default:throw new IllegalArgumentException();
            }
        }
        if(n!=1||stack[0]<0)throw new IllegalArgumentException();
        return stack[0];
    }
    // Check properties of the proposed result, independently of the expression.
    boolean valid(long v,long... f){
        if(v<0||v>100000000||f.length!=vars)return false;
        for(long x:f)if(x<0||x>10000000)return false;
        long a=f[0],b=f[1],c=f[2];
        switch(this){
            case TOTAL:case NEED:
                if(a<b||f[3]==0||f[4]==0)return false;
                long missing=a-b-c*f[3],more=v-(this==TOTAL?c:0);
                return more>=0&&more*f[4]>=missing&&(more==0||(more-1)*f[4]<missing);
            case FULL:return c>0&&a>=b&&v*c<=a-b&&(v+1)*c>a-b;
            case REST:return a>=b&&v<c&&v<=a-b&&(a-b-v)%c==0;
            case WAIT:return c>0&&a+v>=b&&(a+v-b)%c==0&&(a+v==b||v<c);
            case JOIN:
                long first=a+c+f[4],second=b+f[3]+f[4];
                return v>=first&&v>=second&&(v==first||v==second);
            default:return false;
        }
    }
    long[] sample(Random r,int i){
        int a=r.nextInt(300),b=r.nextInt(a+1),c=1+r.nextInt(20),d=1+r.nextInt(19),e=1+r.nextInt(17);
        if(this==WAIT)return new long[]{i%4==0?b:i%4==1?0:a,b,c};
        if(this==JOIN)return new long[]{a,r.nextInt(300),i%2==0?0:c,i%3==0?0:d,r.nextInt(35)};
        if(this==REST||this==FULL)return new long[]{i%3==0?b+3*c:a,b,c};
        int count=i%4==0?0:c;
        return new long[]{i%4==1?b+count*d+e*3:a,b,count,d,e};
    }
    String issue(String expr){
        Random r=new Random(4297041);
        for(int i=0;i<128;i++){
            long[] f=sample(r,i);
            try{
                long v=eval(expr,f);
                if(!valid(v,f))return "Gegenbeispiel "+Arrays.toString(f)+" ergibt unzulässig "+v;
            }catch(RuntimeException ex){return "Ungültige Operation bei "+Arrays.toString(f);}
        }
        return null;
    }
    // Explore one extra operation on a learned subroutine with compatible inputs.
    String extend(String prior){
        if(prior==null||prior.isEmpty())return null;
        for(char symbol='A';symbol<'A'+vars;symbol++){
            for(String op:new String[]{"+","-","*","MAX","DIV","MOD","UP"}){
                for(String expr:new String[]{prior+" "+symbol+" "+op,symbol+" "+prior+" "+op}){
                    if(issue(expr)==null&&verifyFresh(expr))return expr;
                }
            }
        }
        return null;
    }
    boolean verifyFresh(String expr){
        Random r=new Random(709131+ordinal());
        for(int i=0;i<512;i++){
            int a=r.nextInt(50000),b=r.nextInt(a+1);
            long[] f=sample(r,i);
            if(this==NEED||this==TOTAL){
                f=new long[]{a,i%2==0?0:b,r.nextInt(60),r.nextInt(90)+1,r.nextInt(300)+1};
            }else if(this==FULL||this==REST)f=new long[]{a,b,r.nextInt(1000)+1};
            try{if(!valid(eval(expr,f),f))return false;}catch(RuntimeException ex){return false;}
        }
        return true;
    }
    String key(){return "strategy.1."+name();}
}
