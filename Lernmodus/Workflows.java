package de.jarvis.lernmodus;
import java.util.*;
import android.content.*;
import android.app.*;
import android.widget.*;
import android.os.*;
import android.net.*;

final class Workflows {
    static final List<String> TASKS=Arrays.asList("Uhrzeit","Datum","Akku","Speicherplatz","Verbindung","Temperatur");
    static final String[] CODES={"@TIME","@DATE","@POWER","@SPACE","NET","TEMP"};
    static String value(Context a,int i){
        if(i<4)return Tools.read(a,CODES[i]);
        if(i==4){
            ConnectivityManager cm=a.getSystemService(ConnectivityManager.class);
            NetworkCapabilities n=cm.getNetworkCapabilities(cm.getActiveNetwork());
            if(n==null)return "Kein aktives Netzwerk.";
            String kind=n.hasTransport(NetworkCapabilities.TRANSPORT_VPN)?"VPN":n.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?"WLAN":"Netzwerk";
            return kind+(n.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)?" mit Internetzugriff.":" ohne bestätigten Internetzugriff.");
        }
        Intent battery=a.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if(battery==null||!battery.hasExtra(BatteryManager.EXTRA_TEMPERATURE))return "Temperatur nicht verfügbar.";
        return String.format(Locale.GERMANY,"Akkutemperatur %.1f Grad Celsius.",battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,0)/10.0);
    }
    static int plan(String s){
        int bits=0;
        if(s.matches(".*(uhrzeit|wie spät|wie ?viel uhr).*"))bits|=1;
        if(s.matches(".*(datum|wochentag|welcher tag).*"))bits|=2;
        if(s.matches(".*(akku|batterie|ladestand).*"))bits|=4;
        if(s.contains("speicher"))bits|=8;
        if(s.matches(".*(wlan|verbindung|netzwerkstatus).*"))bits|=16;
        if(s.contains("temperatur"))bits|=32;
        return bits;
    }
    static boolean run(Main a,String s){
        SharedPreferences p=a.getSharedPreferences("workflows",0);
        int bits=p.getInt("task:"+s,0);
        if(bits==0&&s.equals("mein kurzcheck"))bits=Learning.state(a).getInt("shortcut",0);
        if(bits==0){
            if(s.equals("gerätestatus")||s.equals("handystatus")||s.equals("systemcheck"))bits=63;
            else{
                bits=plan(s);
                if(Integer.bitCount(bits)<2||s.startsWith("öffne ")||s.matches(".*(wetter|prognose|preise|erkläre|vergleiche|warum).*"))return false;
            }
        }
        if(bits<1||bits>63)return false;
        StringBuilder text=new StringBuilder();int success=0;
        for(int i=0;i<6;i++)if((bits&(1<<i))!=0){
            String answer="";
            for(int j=0;j<2;j++){
                try{answer=value(a,i);}catch(RuntimeException e){answer="";}
                if(!answer.isEmpty()&&!answer.contains("nicht verfügbar")){success++;break;}
            }
            if(text.length()>0)text.append("\n");
            text.append(answer.isEmpty()?TASKS.get(i)+" nicht verfügbar.":answer);
        }
        int count=Integer.bitCount(bits);
        if(success==count){
            String index="ok:"+bits;
            int n=p.getInt(index,0)+1;
            p.edit().putInt(index,n).putInt("last",bits).putString("report","Letzter Ablauf · "+count+" von "+count+" Schritten erfolgreich. "+n+" erfolgreiche Läufe.").apply();
        }else p.edit().putString("report","Nur "+success+" von "+count+" Schritten erfolgreich. Keine neue Vorlage gespeichert.").apply();
        a.show(text.toString());return true;
    }
    static void manage(Main a){
        SharedPreferences p=a.getSharedPreferences("workflows",0);
        List<String> choices=new ArrayList<>(Arrays.asList("Neuer Ablauf","Letzten Erfolg als Vorlage verwenden"));
        for(String k:p.getAll().keySet())if(k.startsWith("task:"))choices.add(k.substring(5));
        new AlertDialog.Builder(a).setTitle("Eigene Abläufe").setItems(choices.toArray(new String[0]),(d,i)->{
            if(i>=2){
                String name=choices.get(i);
                new AlertDialog.Builder(a).setTitle(name).setItems(new String[]{"Ausführen","Bearbeiten","Vergessen"},(x,n)->{
                    if(n==0){a.dashboard.select(0);run(a,name);}
                    if(n==1)edit(a,name,p.getInt("task:"+name,0));
                    if(n==2)p.edit().remove("task:"+name).apply();
                }).show();
            }else edit(a,"",i==1?p.getInt("last",0):0);
        }).show();
    }
    static void edit(Main a,String name,int mask){
        boolean[] checked=new boolean[6];
        for(int i=0;i<6;i++)checked[i]=(mask&(1<<i))!=0;
        new AlertDialog.Builder(a).setTitle("Schritte wählen").setMultiChoiceItems(TASKS.toArray(new String[0]),checked,(d,i,on)->checked[i]=on)
            .setPositiveButton("Weiter",(d,i)->{
                int m=0;for(int n=0;n<6;n++)if(checked[n])m|=1<<n;
                if(m==0)return;
                int bits=m;
                EditText title=new EditText(a);title.setHint("Zum Beispiel Morgencheck");title.setText(name);
                new AlertDialog.Builder(a).setTitle("Sprachbefehl").setView(title).setPositiveButton("Speichern",(dlg,w)->{
                    String key=Rules.clean(title.getText().toString());
                    if(!key.matches("[a-zäöüß ]{2,32}")||key.matches("^(pc|lokal|cloud|nvidia|öffne|vergiss|recherchiere|websuche|suche|korrektur)\\b.*")){
                        Toast.makeText(a,"Bitte einen anderen Namen wählen.",Toast.LENGTH_LONG).show();return;
                    }
                    SharedPreferences.Editor e=a.getSharedPreferences("workflows",0).edit();
                    if(!name.isEmpty())e.remove("task:"+name);
                    e.putInt("task:"+key,bits).apply();Toast.makeText(a,"Gespeichert: "+key,Toast.LENGTH_SHORT).show();
                }).show();
            }).setNegativeButton("Abbrechen",null).show();
    }
}

