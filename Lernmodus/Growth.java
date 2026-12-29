package de.jarvis.lernmodus;
import android.content.*;
import android.app.AlertDialog;
import android.widget.*;
import java.util.*;

final class Growth {
 static SharedPreferences p(Context c){return c.getSharedPreferences("development",0);}
 static final String[][] SYN={
  {"wlan","wifi","wi fi","drahtloses netzwerk","funknetzwerk","wireless lan"},
  {"ki","künstliche intelligenz","artificial intelligence"},
  {"maschinelles lernen","machine learning","maschinenlernen"},
  {"gps","global positioning system"},
  {"spracherkennung","speech to text","sprache zu text"},
  {"sprachsynthese","text zu sprache","text to speech","sprachausgabe"},
  {"neuronales netz","neuronales netzwerk","neural network"},
  {"akku","akkumulator"},{"arbeitsspeicher","ram","hauptspeicher"},
  {"betriebssystem","operating system"},{"bluetooth","blauzahn"},
  {"fehlersuche","debugging","fehlerdiagnose"},{"algorithmus","algorithm"},
  {"wahrscheinlichkeit","eintrittswahrscheinlichkeit"},{"lichtgeschwindigkeit","geschwindigkeit des lichts"}
 };
 static String concept(String raw){
  String t=Learning.concept(Rules.clean(raw).replaceFirst("^(?:was genau versteht man unter|was steckt hinter|was ist eigentlich|wie definiert man|gib mir eine definition (?:von|für)|erzähl mir etwas über|erkläre mir bitte) ",""))
   .replace('-',' ').replaceAll("\\s+"," ").replaceFirst("^(ein|eine|der|das|die) ","").replaceFirst(" (bedeutet was|kurz erklärt)$","");
  for(String[] group:SYN)for(String w:group)if(t.equals(w))return group[0];
  return t;
 }
 static String content(Knowledge.Note n){return (n.edit.isEmpty()?n.text:n.edit).trim().replaceAll("\\s+"," ");}
 static Knowledge.Note related(Knowledge db,String query){
  if(Knowledge.dynamic(query)||query.length()>120)return null;
  String k=concept(query);boolean known=false;
  for(String[] group:SYN)if(group[0].equals(k))known=true;
  if(!known)return null;
  Knowledge.Note result=null;
  for(Knowledge.Note n:db.list())if(concept(n.q).equals(k)&&!content(n).isEmpty()){
   if(result!=null&&!content(result).equalsIgnoreCase(content(n)))return null;
   if(result==null||!n.edit.isEmpty())result=n;
  }
  return result;
 }
 static String dream(Knowledge db,SharedPreferences p){
  Map<String,String> seen=new HashMap<>();Set<String> conflicts=new TreeSet<>();
  int duplicate=0,pairs=0;
  Set<String> topics=new HashSet<>();
  for(Knowledge.Note n:db.list()){
   String t=concept(n.q),body=content(n);
   if(body.isEmpty()||Knowledge.dynamic(n.q))continue;
   topics.add(t);
   String old=seen.putIfAbsent(t,body);
   if(old!=null){
    if(old.equalsIgnoreCase(body))duplicate++;else conflicts.add(t);
   }
  }
  StringJoiner links=new StringJoiner(", ");
  for(String pair:new String[]{"ki/maschinelles lernen","maschinelles lernen/neuronales netz","spracherkennung/sprachsynthese","gps/satellitennavigation","wlan/bluetooth","arbeitsspeicher/betriebssystem"}){
   String[] names=pair.split("/");
   if(topics.containsAll(Arrays.asList(names))){links.add(pair);pairs++;}
  }
  String report=topics.size()+" Begriffe · "+duplicate+" Dubletten zusammengefasst · "+conflicts.size()+" abweichende Texte · "+pairs+" Verbindungen";
  p.edit().putString("dream",report+"\n"+links).apply();
  return report;
 }
 static String style(SharedPreferences p){
  switch(p.getString("style","normal")){
   case "kurz":return " Antworte möglichst in einem kurzen Satz.";
   case "einfach":return " Nutze einfache Wörter und ein kurzes Beispiel.";
   case "ausführlich":return " Erkläre das Ergebnis mit den wichtigsten Schritten.";
   default:return "";
  }
 }
 static int day(){Calendar c=Calendar.getInstance();return (int)Math.floorDiv(c.getTimeInMillis()+c.getTimeZone().getOffset(c.getTimeInMillis()),Knowledge.DAY);}
 static synchronized void count(Context c,String key,int n){
  if(Kids.active(c))return;
  SharedPreferences p=p(c);int d=day();String id=d+"."+key;
  SharedPreferences.Editor e=p.edit().putInt(id,p.getInt(id,0)+n);
  if(p.getInt("trim",0)!=d){
   for(String k:p.getAll().keySet())if(k.matches("[0-9]{1,7}\\..+")&&Integer.parseInt(k.split("\\.")[0])<d-29)e.remove(k);
   e.putInt("trim",d);
  }
  e.apply();
 }
 static int sum(SharedPreferences p,String key,int days){
  int n=0,today=day();for(int i=0;i<days;i++)n+=p.getInt((today-i)+"."+key,0);return n;
 }
 static String trend(SharedPreferences p,int days){
  int local=sum(p,"local",days),cloud=sum(p,"cloud",days);
  return days+" Tage · "+sum(p,"runs",days)+" Läufe · "+sum(p,"seconds",days)/60+" min · "+sum(p,"notes",days)+" Wissenseinträge\nModellantworten "+local+" lokal / "+cloud+" Cloud · "+sum(p,"fail",days)+" Fehlversuche";
 }
 static String brief(Context c){
  SharedPreferences p=p(c),s=Academy.prefs(c);int i=Reflection.target(s);
  return p.getString("last","Noch kein vollständiger Lernlauf.")+"\n"+(i<0?"Zurzeit keine fällige Schwäche.":"Nächste Empfehlung · "+Academy.rows[i][0]+" üben.")+"\n"+Learning.gaps(c).size()+" offene Fragen";
 }
 static String report(Context c){
  SharedPreferences p=p(c),s=Academy.prefs(c);
  int methods=0,tools=0;
  for(int i=0;i<Academy.rows.length;i++)if(s.contains("example"+i)||s.getInt("method"+i,0)>0)methods++;
  for(int i=0;i<Forge.N.length;i++)if(p.contains("tool"+i))tools++;
  StringBuilder b=new StringBuilder(brief(c)+"\n\n"+trend(p,7)+"\n\n"+trend(p,30)+"\n\n"+tools+" geprüfte Werkzeuge · "+methods+" gelernte Fachmethoden\n"+p.getString("lastTool","")+"\n\nGedächtnisabgleich\n"+p.getString("dream","ausstehend")+"\n\nLoRA · "+p.getString("adapterReport","noch ungeprüft")+"\nUSB · "+p.getString("usbInfo","bereit")+"\nVersion · "+Station.active(c).substring(0,8)+"\n„Webcheck …“ gibt nur eine Empfehlung.\n„Suche im Gedächtnis …“ vergleicht lokal die gespeicherten Titel.\n\n"+Faculty.report(c));
  b.append("\n\nFächer · letzte Kernprüfung");
  for(int i=0;i<Academy.rows.length;i++)b.append("\n").append(Academy.rows[i][0]).append(" · ").append(s.contains("score"+i)?s.getInt("score"+i,0)+"/4":"offen");
  return b+"\n\n"+s.getString("reflectReport","Transferprüfung ausstehend.")+"\n\nKI-IQ · "+p.getString("benchmark","separater PC-Test ausstehend");
 }
 static void menu(Main a){
  if(Kids.active(a))return;
  String[] keys={"team","dreamOn","forge","probes","morning","aliases","usbLab","headOn","semantic","specialists","explore","mobileFit"};
  String[] labels={"Team bei komplexen lokalen Aufgaben","Gedächtnis im Leerlauf abgleichen","Werkzeuge entwickeln","Lokale Modellproben","Tagesbericht beim ersten Öffnen ab 6 Uhr","Verwandte Begriffe erkennen","USB-Training am Windows-PC","Fachwahl auf dem S10e trainieren","Semantische Suche","Spezialisten und Wochenplan","Anschlussfragen erkunden","Webcheck auf dem S10e anpassen"};
  SharedPreferences p=p(a);
  ScrollView scroll=new ScrollView(a);LinearLayout col=new LinearLayout(a);col.setOrientation(1);scroll.addView(col);col.setPadding(a.dp(18),0,a.dp(18),a.dp(18));
  for(int i=0;i<keys.length;i++){
   String k=keys[i];Switch sw=new Switch(a);sw.setText(labels[i]);sw.setMinHeight(a.dp(48));sw.setChecked(p.getBoolean(k,true));
   sw.setOnCheckedChangeListener((v,on)->p.edit().putBoolean(k,on).apply());col.addView(sw);
  }
  TextView info=new TextView(a);info.setTextSize(16);info.setPadding(0,a.dp(16),0,0);
  info.setText(p.getString("phoneReport","Webcheck · lokaler Versuch ausstehend")+"\n\n"+Expertise.overview()+"\n\n"+Campus.report(a)+"\n\n"+report(a)+"\n\nSprachstil · "+p.getString("style","normal")+"\n„Antworte künftig kurz“, „einfach“, „ausführlich“ oder „normal“.\n„Denk gemeinsam über …“ startet das lokale Team.\n\nProjektplanung · "+Portfolio.FORMAT);col.addView(info);
  new AlertDialog.Builder(a).setTitle("Entwicklung").setView(scroll).setPositiveButton("Fertig",null)
   .setNeutralButton("Werkzeuge",(d,n)->new AlertDialog.Builder(a).setTitle("Werkstatt").setMessage(Forge.tools(p)).setPositiveButton("OK",null).show())
   .setNegativeButton("Lehrer",(d,n)->Director.menu(a)).show();
 }
 static void morning(Main a){
  if(Kids.active(a)||a.thinking||a.busy||!Learning.enabled(a)||Calendar.getInstance().get(Calendar.HOUR_OF_DAY)<6)return;
  SharedPreferences p=p(a);
  if(!p.getBoolean("morning",true)||!p.contains("last")||p.getInt("shown",-1)==day())return;
  p.edit().putInt("shown",day()).apply();
  new AlertDialog.Builder(a).setTitle("Dein Tagesbericht").setMessage(brief(a)).setPositiveButton("Fertig",null).setNeutralButton("Entwicklung",(d,n)->menu(a)).show();
 }
 static boolean command(Main a,String s,String raw,boolean speak){
  SharedPreferences p=p(a);
  String query=s.replaceFirst("^(suche im gedächtnis|durchsuche mein gedächtnis|erinnerst du dich an|was weißt du noch über|was hast du über) +","").trim();
  if(!query.equals(s)&&!query.isEmpty()&&(!s.startsWith("was hast du über ")||query.endsWith(" gelernt"))){
   if(!a.localEnabled())a.show("Lokale Modelle sind aus.");else Recall.search(a,query.replaceFirst("^nach +","").replaceFirst(" gelernt$",""));
   return true;
  }
  if(s.equals("fachstärken")){if(!Kids.active(a))a.show(Expertise.overview());return true;}
  if(s.equals("lernpläne")||s.equals("modellübersicht")){
   if(!Kids.active(a))a.show(Faculty.report(a));return true;
  }
  if(s.equals("webcheck zurücksetzen")){
   if(p.contains("phoneHash"))MobileFit.reset(a);else Station.rollback(a,Station.active(a));a.show("Webcheck · "+Station.active(a).substring(0,8));return true;
  }
  if(s.startsWith("webcheck ")){LabAdapter.suggest(a,s.substring(9));return true;}
  if(s.matches("antworte künftig (einfach|kurz|ausführlich|normal)")){
   String value=s.split(" ")[2];p.edit().putString("style",value).apply();a.show("Antwortstil lokal gespeichert · "+value);
  }else if(s.equals("tagesbericht")||s.equals("lernfortschritt"))a.show(brief(a));
  else if(s.equals("entwicklung")){menu(a);return true;}
  else if(s.startsWith("werkzeug ")||s.equals("werkzeuge"))a.show(Forge.run(p,s));
  else if(s.startsWith("denk gemeinsam ")||s.startsWith("denke gemeinsam ")){
   Team.start(a,raw.trim().replaceFirst("(?iu)^denke?\\s+gemeinsam\\s+(?:über\\s+)?",""),speak);return true;
  }else return false;
  if(speak)a.readAnswer(false);return true;
 }
}

