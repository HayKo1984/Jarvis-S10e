package de.jarvis.lernmodus;
import android.content.*;
import android.app.*;
import android.widget.*;
import java.util.*;
import java.util.function.*;

final class Skills {
    static final String[] DEFAULTS={"Morgencheck","Reisecheck","Energiecheck","Toncheck","Displaycheck","Systemdiagnose","Wochenplan","Weltzeit","Netzcheck"};
    static final String[] PLANS={"1,0,31,2","2,4,13,27","2,6,5,7","16,17,18,19","20,21,22,23","3,8,9,11","1,24,25,26","28,29,30","4,13,14,15"};
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("library",0);}
    static List<Integer> ids(String plan){
        List<Integer> out=new ArrayList<>();
        for(String s:plan.split(",",-1)){
            if(!s.matches("[0-9]{1,2}"))return Collections.emptyList();
            int i=Integer.parseInt(s);
            if(i>=Metrics.NAMES.length||out.contains(i)||out.size()>=4)return Collections.emptyList();
            out.add(i);
        }
        return out;
    }
    static String parse(String line){
        String[] parts=line.trim().split("[|]",-1);
        if(parts.length<3||parts.length>5||!parts[0].equals("CHECK"))return "";
        List<String> bits=new ArrayList<>();
        for(int i=1;i<parts.length;i++){
            int k=Metrics.index(parts[i]);
            if(k<0||bits.contains(""+k))return "";
            bits.add(""+k);
        }
        return String.join(",",bits);
    }
    static String format(String plan){
        List<String> names=new ArrayList<>();
        for(int i:ids(plan))names.add(Metrics.NAMES[i]);
        return String.join(", ",names);
    }
    static String result(String plan,IntFunction<String> reader){
        List<String> answers=new ArrayList<>();
        for(int i:ids(plan)){
            String x;
            try{x=reader.apply(i);}catch(RuntimeException e){return "";}
            if(x==null||x.trim().isEmpty()||x.contains("nicht verfügbar"))return "";
            answers.add(x);
        }
        return String.join("\n",answers);
    }
    static List<String> list(SharedPreferences p){
        List<String> names=new ArrayList<>();
        for(String k:p.getAll().keySet())if(k.startsWith("plan:"))names.add(k.substring(5));
        Collections.sort(names);return names;
    }
    static synchronized boolean add(Context c,String name,String plan,String origin){
        if(Kids.active(c)||ids(plan).size()<2)return false;
        SharedPreferences p=prefs(c);
        if(p.contains("plan:"+name)||p.getBoolean("skip:"+name,false))return false;
        List<Integer> want=ids(plan);
        for(String other:list(p)){
            List<Integer> have=ids(p.getString("plan:"+other,""));
            if(have.size()==want.size()&&have.containsAll(want))return false;
        }
        if(result(plan,i->Metrics.read(c,i)).isEmpty()||Kids.active(c))return false;
        return p.edit().putString("plan:"+name,plan).putString("source:"+name,origin+" · getestet "+Teaching.time("dd.MM.yyyy HH:mm")).commit();
    }
    static void init(Context c){
        if(Kids.active(c)||prefs(c).getBoolean("ready",false))return;
        for(int i=0;i<DEFAULTS.length;i++)add(c,DEFAULTS[i],PLANS[i],"Vorlage");
        prefs(c).edit().putBoolean("ready",true).apply();
    }
    static String prompt(Context c){
        if(!prefs(c).getBoolean("auto",true))return "";
        return "\nSchlage als letzte separate Zeile einen neuen sinnvollen Handycheck vor. Format CHECK|Wert eins|Wert zwei|Wert drei. Verwende genau drei verschiedene Namen aus dieser Liste, davon mindestens einen ab Ladequelle: "+String.join(", ",Metrics.NAMES)+".";
    }
    static String learn(Context c,String reply,String teacher){
        SharedPreferences p=prefs(c);
        if(!Teaching.enabled(c)||!p.getBoolean("auto",true)||list(p).size()>=36)return "";
        for(String line:reply.split("\n")){
            String plan=parse(line.replace("*","").replace("`",""));
            if(plan.isEmpty()||ids(plan).stream().noneMatch(i->i>=6))continue;
            String name="Check "+format(plan).replace(", "," und ");
            if(add(c,name,plan,teacher))return name;
        }
        return "";
    }
    static void run(Main a,String name,String plan){
        if(Kids.active(a))return;
        SharedPreferences p=prefs(a);
        if(p.getBoolean("off:"+name,false)){a.show("Diese Fähigkeit ist deaktiviert.");return;}
        String text=result(plan,i->Metrics.read(a,i));
        if(text.isEmpty()){a.show("Mindestens ein Wert ist gerade nicht verfügbar.");return;}
        a.show(text);a.sources.setText("Lokal · "+name);a.sources.setVisibility(android.view.View.VISIBLE);
        if(p.contains("plan:"+name))p.edit().putInt("runs:"+name,p.getInt("runs:"+name,0)+1).apply();
    }
    static boolean handle(Main a,String s){
        if(Kids.active(a)||a.getSharedPreferences("workflows",0).contains("task:"+s))return false;
        if(s.matches("(öffne |zeige |zeige mir |öffne die |zeige mir die )?(fähigkeiten|fähigkeitenbibliothek|meine fähigkeiten)")){
            menu(a);return true;
        }
        if(s.equals("was kannst du alles")||s.equals("welche fähigkeiten hast du")){
            List<String> names=list(prefs(a));names.removeIf(n->prefs(a).getBoolean("off:"+n,false));
            a.show("Ich kann "+Metrics.NAMES.length+" Einzelwerte abrufen. Aktive Checks: "+String.join(", ",names)+".");return true;
        }
        String key=s.replaceFirst("^(starte |mach |mache |führe )?(den |meinen |einen )?","").replaceFirst(" aus$","");
        SharedPreferences p=prefs(a);
        for(String name:list(p))if(Rules.clean(name).replace("check"," check").trim().equals(key.replace("check"," check").trim().replaceAll(" +"," "))){
            run(a,name,p.getString("plan:"+name,""));return true;
        }
        String one=s.replaceFirst("^(zeige mir |sag mir |prüfe |wie ist |wie hoch ist |welche |was ist |wie lautet )?(die |der |das |meine |mein )?","");
        if(s.matches("wie (spät|viel uhr) ist es in (london|new york|tokio)"))one=s.substring(s.lastIndexOf(" in ")+4);
        int i=Metrics.index(one);
        if(i<0||i<6&&!s.startsWith("prüfe "))return false;
        run(a,Metrics.NAMES[i],""+i);return true;
    }
    static void menu(Main a){
        if(Kids.active(a))return;
        init(a);SharedPreferences p=prefs(a);
        List<String> names=list(p);
        List<String> choices=new ArrayList<>(Arrays.asList("Alle "+Metrics.NAMES.length+" Einzelabfragen","Eigenen Check erstellen","KI-Vorschläge · "+(p.getBoolean("auto",true)?"an":"aus")));
        for(String n:names)choices.add(n+(p.getBoolean("off:"+n,false)?" · aus":""));
        new AlertDialog.Builder(a).setTitle("Fähigkeitenbibliothek").setItems(choices.toArray(new String[0]),(d,i)->{
            if(i==0)new AlertDialog.Builder(a).setTitle("Einzelabfragen").setItems(Metrics.NAMES,(v,k)->{a.dashboard.select(0);run(a,Metrics.NAMES[k],""+k);}).show();
            else if(i==1)create(a);
            else if(i==2){p.edit().putBoolean("auto",!p.getBoolean("auto",true)).apply();menu(a);}
            else details(a,names.get(i-3));
        }).setNegativeButton("Schließen",null).show();
    }
    static void create(Main a){
        boolean[] chosen=new boolean[Metrics.NAMES.length];
        new AlertDialog.Builder(a).setTitle("Zwei bis vier Werte auswählen").setMultiChoiceItems(Metrics.NAMES,chosen,(d,i,on)->chosen[i]=on)
        .setPositiveButton("Testen und speichern",(d,n)->{
            List<String> items=new ArrayList<>();
            for(int i=0;i<chosen.length;i++)if(chosen[i])items.add(""+i);
            String plan=String.join(",",items),name="Check "+format(plan).replace(", "," und ");
            if(items.size()>=2&&items.size()<=4)prefs(a).edit().remove("skip:"+name).apply();
            if(add(a,name,plan,"Selbst erstellt"))details(a,name);
            else Toast.makeText(a,"Bitte zwei bis vier verfügbare Werte in einer neuen Kombination wählen.",Toast.LENGTH_LONG).show();
        }).setNegativeButton("Zurück",(d,i)->menu(a)).show();
    }
    static void details(Main a,String name){
        SharedPreferences p=prefs(a);
        String plan=p.getString("plan:"+name,"");boolean off=p.getBoolean("off:"+name,false);
        new AlertDialog.Builder(a).setTitle(name).setMessage(format(plan)+"\n\n"+p.getString("source:"+name,"")+"\nErfolgreiche Aufrufe · "+p.getInt("runs:"+name,0)+"\n\nSag „Jarvis, "+name+"“.")
        .setPositiveButton(off?"Aktivieren":"Ausführen",(d,i)->{if(off){p.edit().remove("off:"+name).apply();menu(a);}else{a.dashboard.select(0);run(a,name,plan);}})
        .setNeutralButton(off?"Zurück":"Deaktivieren",(d,i)->{if(!off)p.edit().putBoolean("off:"+name,true).apply();menu(a);})
        .setNegativeButton("Löschen",(d,i)->new AlertDialog.Builder(a).setMessage(name+" löschen?").setPositiveButton("Löschen",(v,k)->{
            p.edit().remove("plan:"+name).remove("source:"+name).remove("runs:"+name).remove("off:"+name).putBoolean("skip:"+name,true).apply();menu(a);
        }).setNegativeButton("Abbrechen",null).show()).show();
    }
}
