package de.jarvis.lernmodus;
import android.app.*;
import android.content.*;
import android.provider.Settings;
import android.os.*;
import android.widget.*;
import android.net.Uri;
import java.io.*;
import java.util.*;

final class Workshop {
    static void action(Main a,int i){
        if(a.thinking||a.busy)return;
            switch(i){
                case 0:Agent.storage(a,false);break;
                case 1:case 2:case 3:ControlRequest(a,i);break;
                case 4:a.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));break;
                case 5:Agent.plan(a,"root prüfen",false);break;
                case 6:case 7:
                    if(i==7&&(!a.cloud.enabled()||!a.cloud.ready())){a.show("NVIDIA ist nicht verfügbar.");return;}
                    a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType(i==7?"image/*":"*/*").addCategory(Intent.CATEGORY_OPENABLE),i==7?71:70);break;
                case 8:a.startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));break;
                case 9:topic(a);break;
                case 10:a.show(a.getPreferences(0).getString("report","Noch kein Lernlauf."));break;
                case 11:Study.set(a,false);a.show("Automatische Themenrecherche pausiert.");break;
                case 12:case 13:a.getSharedPreferences("transport",0).edit().putBoolean("vpn",i==12).apply();a.show(i==12?"Aktives VPN erlaubt. Für USB am PC Internet.cmd starten und Android-VPN bestätigen.":"Nur WLAN erlaubt.");break;
                case 14:new AlertDialog.Builder(a).setTitle("Antwortstil").setItems(new String[]{"Knapp und sachlich","Freundlich und locker","Geduldig und anschaulich"},(z,w)->{
                    String mode=new String[]{"knapp und sachlich","freundlich und locker","geduldig und anschaulich"}[w];
                    a.getSharedPreferences("style",0).edit().putString("tone",mode).apply();a.show("Antwortstil: "+mode);
                }).show();break;
            }
    }
    static void ControlRequest(Main a,int i){Control c=Control.live;Agent.control(a,i==1?"lesen":i==2?"runter":"hoch","");}
    static void topic(Main a){
        EditText field=new EditText(a);field.setHint("Öffentliches Thema");
        field.setText(a.getPreferences(0).getString("topic",""));
        new AlertDialog.Builder(a).setTitle("Im Leerlauf lernen").setMessage("Nach 30 Minuten ohne Nutzung fortlaufend lernen, bis du Jarvis wieder benutzt. Freigegebene Cloud-Lehrer können mehrfach angefragt werden. Bei niedrigem Akku oder Wärme wartet Jarvis. Keine privaten Daten eingeben.")
        .setView(field).setPositiveButton("Aktivieren",(d,w)->{
            String t=Rules.clean(field.getText().toString());
            if(t.isEmpty()||Research.sensitive(t)||Knowledge.dynamic(t)||!a.online.isChecked()){a.show("Öffentliches, zeitunabhängiges Thema und aktive Recherche erforderlich.");return;}
            a.getPreferences(0).edit().putString("topic",t).apply();Study.set(a,true);a.dashboard.learning.setChecked(true);a.dashboard.learnStatus();a.show("Lernthema: "+t);
        }).setNegativeButton("Abbrechen",null).show();
    }
    static boolean allowed(Context c,android.net.NetworkCapabilities cap){
        if(cap==null)return false;
        if(cap.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN))return c.getSharedPreferences("transport",0).getBoolean("vpn",false);
        return cap.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI);
    }
    static String tone(Context c){return c.getSharedPreferences("style",0).getString("tone","knapp und sachlich");}
}
