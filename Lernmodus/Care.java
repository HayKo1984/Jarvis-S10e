package de.jarvis.lernmodus;

import android.app.AlertDialog;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.provider.Settings;
import java.util.*;

final class Care {
 static final int PICK_APK=6812;
 static final String APK="application/vnd.android.package-archive";
 static void install(Main a,Uri uri){
  if(Kids.active(a)||uri==null||!"content".equals(uri.getScheme()))return;
  if(!a.getPackageManager().canRequestPackageInstalls()){
   open(a,new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));
   return;
  }
  open(a,new Intent(Intent.ACTION_VIEW).setDataAndType(uri,APK).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
 }
 static void packages(Main a){
  if(Kids.active(a))return;
  new AlertDialog.Builder(a).setTitle("App-Verwaltung")
   .setItems(new String[]{"Optionale Apps und Stores","APK-Datei auswählen","Optionale App entfernen"},(d,i)->{
    if(Kids.active(a))return;
    if(i==0){apps(a,OPTIONAL);return;}
    if(i==1){
     try{a.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(APK),PICK_APK);}
     catch(Exception e){a.show("Keine Dateiauswahl verfügbar.");}
     return;
    }
    ArrayList<String> ids=new ArrayList<>(),labels=new ArrayList<>();
    for(String[] r:OPTIONAL)if(state(a,r[0])>=0){ids.add(r[0]);labels.add(r[1]);}
    if(ids.isEmpty()){a.show("Keine der optionalen Apps installiert.");return;}
    new AlertDialog.Builder(a).setTitle("Entfernen einschließlich App-Daten")
     .setItems(labels.toArray(new String[0]),(x,k)->open(a,new Intent(Intent.ACTION_DELETE,Uri.parse("package:"+ids.get(k)))))
     .setNegativeButton("Abbrechen",null).show();
   }).setNegativeButton("Abbrechen",null).show();
 }
 static final long MIN=60000L;
 static final String STORE="com.android.vending";
 static final String[][] SUPPORT={
  {"com.google.android.tts","Google Spracherkennung und Sprachausgabe"},
  {"com.sec.android.app.popupcalculator","Samsung Rechner"},
  {"com.sec.android.app.clockpackage","Samsung Uhr"},
  {"com.sec.android.app.sbrowser","Samsung Internet"}
 };
 static final String[][] OPTIONAL={{"org.videolan.vlc","VLC"}};
 static boolean enabled(SharedPreferences p){return p.getBoolean("adjust",true);}
 static boolean waiting(long until,long now){return until>now&&until-now<=60*MIN;}
 static long delay(int failures){return failures<1?0:failures==1?15*MIN:failures==2?30*MIN:60*MIN;}
 static boolean paused(SharedPreferences p,int id){
  return enabled(p)&&waiting(p.getLong("pause."+id,0),System.currentTimeMillis());
 }
 static boolean switchLesson(SharedPreferences p){
  return enabled(p)&&waiting(p.getLong("switchUntil",0),System.currentTimeMillis());
 }
 static String record(SharedPreferences p,int id,int subject,String msg){
  if(!enabled(p))return "";
  SharedPreferences.Editor e=p.edit();String note="";
  if(msg.startsWith("Training unterbrochen")){
   int n=Math.min(3,p.getInt("fails."+id,0)+1);
   long ms=delay(n);
   e.putInt("fails."+id,n).putLong("pause."+id,System.currentTimeMillis()+ms);
   note=LocalModels.NAME[id]+" · Unterricht nach Fehler für "+ms/MIN+" Minuten zurückgestellt";
  }else if(!msg.startsWith("Training ")&&!msg.startsWith("Ein Training läuft")){
   e.remove("fails."+id).remove("pause."+id);
   if(subject<0){
    if(msg.endsWith("Neue Version gespeichert."))e.remove("stalls").remove("switchUntil");
    else if(msg.endsWith("Bisherige Version bleibt aktiv.")||msg.startsWith("Keine neuen Beispiele")){
     int n=p.getInt("stalls",0)+1;
     if(n>=3){
      e.remove("stalls").putLong("switchUntil",System.currentTimeMillis()+30*MIN);
      note="Drei Versuche ohne Verbesserung · 30 Minuten Vorrang für Fachunterricht";
     }else e.putInt("stalls",n);
    }
   }
  }
  if(!note.isEmpty()){
   String log=Teaching.time("dd.MM. HH:mm")+" · "+note+"\n"+p.getString("adjustLog","");
   e.putString("adjustLog",log.substring(0,Math.min(log.length(),950)));
  }
  e.apply();return note.isEmpty()?"":"\n"+note;
 }
 static void used(Context c,int id){
  SharedPreferences p=Growth.p(c);
  p.edit().putInt("usedLesson",p.getInt("usedLesson",0)+1).putString("lastUse",Teaching.time("dd.MM. HH:mm")+" · "+LocalModels.NAME[id]).apply();
 }
 static int state(Context c,String pkg){
  try{
   ApplicationInfo ai=c.getPackageManager().getApplicationInfo(pkg,0);
   return ai.enabled?1:0;
  }catch(PackageManager.NameNotFoundException e){return -1;}
 }
 static Intent page(String pkg,boolean missing){
  return missing?new Intent(Intent.ACTION_VIEW,Uri.parse("market://details?id="+pkg)).setPackage(STORE):
   new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+pkg));
 }
 static String alternative(String pkg){
  switch(pkg){
   // Catalog matches against local APK certificate metadata. No automatic download.
   case "com.sec.android.app.popupcalculator":return "https://calculator.en.aptoide.com/app?store_name=nelcas&app_id=78095367";
   case "com.sec.android.app.clockpackage":return "https://clock.en.aptoide.com/app?store_name=blacknwhitekid&app_id=76860687";
   case "com.sec.android.app.sbrowser":return "https://samsung-internet.en.aptoide.com/app?store_name=appupdater&app_id=78116912";
   default:return "";
  }
 }
 static void open(Main a,Intent intent){
  if(Kids.active(a))return;
  try{a.startActivity(intent);}
  catch(Exception ex){a.show("Android kann die App-Seite derzeit nicht öffnen.");}
 }
 static void apps(Main a,String[][] list){
  if(Kids.active(a))return;
  String[] rows=new String[list.length];
  for(int i=0;i<rows.length;i++){
   int s=state(a,list[i][0]);
   rows[i]=list[i][1]+" · "+(s<0?"fehlt":s==0?"deaktiviert":"installiert");
  }
  new AlertDialog.Builder(a).setTitle(list==SUPPORT?"Hilfs-Apps prüfen":"Optionale Apps")
   .setItems(rows,(d,i)->{
    if(Kids.active(a))return;
    String pkg=list[i][0];
    String url=alternative(pkg);
    AlertDialog.Builder b=new AlertDialog.Builder(a).setTitle(list[i][1]).setMessage(pkg+"\nDie Installation erfolgt im Store oder über Android. Prüfe Anbieter und Version vor dem Installieren.")
      .setPositiveButton("Play Store",(x,y)->open(a,page(pkg,true)));
    if(!url.isEmpty())b.setNeutralButton("Aptoide",(x,y)->open(a,new Intent(Intent.ACTION_VIEW,Uri.parse(url))));
    if(state(a,pkg)>=0)b.setNegativeButton("App-Info",(x,y)->open(a,page(pkg,false)));
    else b.setNegativeButton("Zurück",(x,y)->apps(a,list));
    b.show();
   }).setNegativeButton("Zurück",(d,i)->menu(a)).show();
 }
 static String report(Context c){
  SharedPreferences p=Growth.p(c);
  int ok=0,optional=0;
  for(String[] r:SUPPORT)if(state(c,r[0])==1)ok++;
  for(String[] r:OPTIONAL)if(state(c,r[0])>=0)optional++;
  return Agent.size(c.getFilesDir().getUsableSpace())+" frei · "+ok+"/"+SUPPORT.length+" Hilfs-Apps aktiv · "+optional+" von "+OPTIONAL.length+" optionalen Apps installiert\n\n"+
   "Lernhilfen für lokale Chats bereitgestellt: "+p.getInt("usedLesson",0)+"\n"+p.getString("lastUse","")+
   "\nLernplan automatisch anpassen · "+(enabled(p)?"ein":"aus")+"\n"+p.getString("adjustLog","Noch keine Anpassungen.");
 }
 static void menu(Main a){
  if(Kids.active(a))return;
  SharedPreferences p=Growth.p(a);
  new AlertDialog.Builder(a).setTitle("Jarvis optimieren").setMessage(report(a))
   .setPositiveButton("Hilfs-Apps",(d,i)->apps(a,SUPPORT))
   .setNegativeButton("Apps verwalten",(d,i)->packages(a))
   .setNeutralButton("Lernplan",(d,i)->new AlertDialog.Builder(a).setTitle("Automatische Anpassung")
    .setMessage("Nach drei erfolglosen Versuchen am Zusatzmodell haben andere Fächer 30 Minuten Vorrang. Fehlerhafte Schüler pausieren 15 bis 60 Minuten im Wechselunterricht. Abschalten hebt die Pausen auf. Gelernte Inhalte bleiben erhalten.")
    .setPositiveButton(enabled(p)?"Abschalten":"Einschalten",(x,y)->{
     if(Kids.active(a))return;
     SharedPreferences.Editor e=p.edit().putBoolean("adjust",!enabled(p)).remove("switchUntil").remove("stalls");
     for(int id:Faculty.ORDER)e.remove("pause."+id).remove("fails."+id);
     e.apply();menu(a);
    }).setNegativeButton("Zurück",(x,y)->menu(a)).show()).show();
 }
}


