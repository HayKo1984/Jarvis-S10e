package de.jarvis.lernmodus;
import android.content.*;
import java.util.*;
import org.json.*;
import java.io.*;

final class Campus {
 static final int[] CHAT={0,1,3,4,8,9,10,11,12,13};
 static final String[] GROUP={"Denken","Code","Werkzeugwahl"};
 static final String[][] QUESTIONS={
  {"Alle Flöße schwimmen. Ein Gegenstand schwimmt. Muss er ein Floß sein?|Nein|Ja","Nur wenn es regnet, wird das Spiel abgesagt. Das Spiel ist abgesagt. Was folgt?|Es regnet|Es ist trocken","Lena ist älter als Bea und Bea älter als Mia. Wer ist jünger als Lena?|Mia|Niemand"},
  {"Welchen Wert hat Python len(set([1,1,3]))?|2|3","Was liefert 11 % 4 in Python?|3|2","Welcher Index nimmt das letzte Listenelement in Python?|-1|0"},
  {"Welches Werkzeug nennt die Restladung?|Akku|Uhr","Welches Werkzeug für die momentane Temperatur in Wien?|Wetter|Kalender","Was hilft bei einer unbekannten aktuellen Nachricht?|Websuche|Taschenrechner"}};
 static int domain(String s){
  String t=Rules.clean(s);
  if(t.matches(".*\\b(python|programmieren|programmiere|code|funktion|algorithmus|java|javascript|kotlin|quellcode)\\b.*"))return 1;
  if(t.matches(".*\\b(werkzeug|werkzeuge|tool|tools|werkzeugwahl)\\b.*"))return 2;
  return 0;
 }
 static String test(Context c,int id)throws Exception{
  Object token=new Object();long start=android.os.SystemClock.elapsedRealtime();
  SharedPreferences p=Growth.p(c);SharedPreferences.Editor edit=p.edit();
  StringBuilder msg=new StringBuilder(LocalModels.NAME[id]);int total=0;
  try{
   if(id>=5&&id<=7){
    int n=Recall.benchmark(c,token,id);edit.putInt("vector"+id,n);msg.append(" · Suche ").append(n).append("/6");
   }else{
    for(int f=0;f<3;f++){
     int score=0;
     for(int j=0;j<3;j++){
      int pair=0;
      for(int flip=0;flip<2;flip++){
       if(!Study.safe(c)||!LocalModels.enabled(c)||Thread.currentThread().isInterrupted())throw new InterruptedException();
       String[] v=QUESTIONS[f][j].split("[|]");boolean a=(flip+j)%2==0;
       String prompt=v[0]+"\nA) "+v[a?1:2]+"\nB) "+v[a?2:1];
       String choice=Team.answer(c,token,id,"Wähle die richtige Antwort. Gib nur A oder B aus.",prompt,10,"root ::= [AB]");
       if(choice.equals(a?"A":"B")){pair++;total++;}
      }
      if(pair==2)score++;
     }
     edit.putInt("skill"+f+"."+id,score);
     msg.append(" · ").append(GROUP[f]).append(" ").append(score).append("/3");
    }
    msg.append(" · ").append(total).append("/18");
   }
   long elapsed=android.os.SystemClock.elapsedRealtime()-start;
   msg.append(" · ").append(elapsed/1000).append(" s");
   edit.putLong("speed"+id,elapsed).putString("check"+id,msg.toString()).commit();
   return msg.toString();
  }finally{LocalModels.release(token);}
 }
 static int choose(Context c,int domain,int skip,int fallback){
  return Faculty.pick(c,domain,skip,-1,fallback);
 }
 static String vote(Context c,Object owner,int primary,JSONArray msgs,String last,String text)throws InterruptedException{
  return vote(c,owner,primary,msgs,last,text,"");
 }
 static String vote(Context c,Object owner,int primary,JSONArray msgs,String last,String text,String initial)throws InterruptedException{
  int f=domain(text),topic=Expertise.subject(text),other=Faculty.pick(c,f,primary,-1,LocalModels.OMNI,topic);
  int judge=Faculty.pick(c,f,primary,other,4,topic);
  Set<String> ballots=new LinkedHashSet<>();
  if(!initial.isEmpty())ballots.add(initial);
  for(int role:new int[]{other,judge,initial.isEmpty()?primary:-1}){
   if(Thread.currentThread().isInterrupted())throw new InterruptedException();
   if(!Faculty.active(c)||Kids.active(c))break;
   if(!Faculty.available(c,role)||!Faculty.room(c,role))continue;
   try{
    String letter=LocalModels.chat(c,owner,role,msgs,8,true,"root ::= [A-"+last+"]");
    if(letter.matches("[A-"+last+"]")&&!ballots.add(letter))return letter;
   }catch(Exception e){if(Thread.currentThread().isInterrupted())throw new InterruptedException();}
  }
  return initial.isEmpty()&&ballots.size()==1?ballots.iterator().next():"";
 }
 static String plan(Context c){
  SharedPreferences p=Academy.prefs(c),g=Growth.p(c);int weak=Reflection.target(p);
  List<Integer> ids=new ArrayList<>();for(int i=0;i<20;i++)ids.add(i);
  ids.sort(Comparator.comparingInt(i->p.getInt("score"+i,-1)*100+p.getInt("runs"+i,0)));
  StringBuilder s=new StringBuilder("Wochenplan · ");
  if(weak>=0)s.append("Selbstprüfung ").append(Academy.rows[weak][0]);else s.append("Grundlagen prüfen");
  for(int i=0;i<3;i++){int j=ids.get(i);s.append("\n").append(i+1).append(". ").append(Academy.rows[j][0]).append(p.contains("score"+j)?" · "+p.getInt("score"+j,0)+"/4":" · Erstprüfung");}
  s.append("\nZiel · pro Fach vier Kernfälle und beide Transferfälle. Bei Fehlern zuerst ein Gegenbeispiel testen.");
  return s.toString();
 }
 static void weekly(Context c){
  SharedPreferences g=Growth.p(c);if(Growth.day()<g.getInt("planDue",0))return;
  SharedPreferences p=Academy.prefs(c);List<Integer> ids=new ArrayList<>();
  for(int i=0;i<20;i++)ids.add(i);
  ids.sort(Comparator.comparingInt(i->p.getInt("score"+i,-1)*100+p.getInt("runs"+i,0)));
  g.edit().putInt("weekGoal0",ids.get(0)).putInt("weekGoal1",ids.get(1)).putInt("weekGoal2",ids.get(2)).putString("week",plan(c)).putInt("planDue",Growth.day()+7).putInt("weekIndex",0).apply();
 }
 static int next(Context c,int regular){
  SharedPreferences g=Growth.p(c),p=Academy.prefs(c);
  if(!g.getBoolean("specialists",true)||Council.pending(p)>=0||regular==Reflection.ID||g.getInt("weekIndex",0)>=3||!p.getBoolean("reflectOn",true))return regular;
  int cursor=g.getInt("weekIndex",0);
  int i=g.getInt("weekGoal"+cursor,-1);if(i<0)return regular;
  g.edit().putInt("weekIndex",cursor+1).apply();
  if(p.getInt("score"+i,-1)==4||p.getLong("reflectDue"+i,0)>System.currentTimeMillis())return regular;
  return i;
 }
 static String report(Context c){
  SharedPreferences p=Growth.p(c);
  StringBuilder out=new StringBuilder(p.getString("week",plan(c))+"\n\n"+p.getString("headReport","Fachtraining ausstehend"));
  for(int i=0;i<LocalModels.NAME.length;i++)if(i!=2)out.append("\n\n").append(p.getString("check"+i,LocalModels.NAME[i]+" · noch nicht geprüft"));
  return out.toString();
 }
 static void menu(Main a){
  if(Kids.active(a))return;
  SharedPreferences p=Growth.p(a);
  List<Integer> ids=new ArrayList<>();List<String> items=new ArrayList<>();
  for(int id:CHAT)if(LocalModels.present(a,id)){
   ids.add(id);String name=LocalModels.NAME[id];
   items.add(name+"\n"+p.getString("check"+id,name+" · Test offen").substring(name.length()+3));
  }
  new android.app.AlertDialog.Builder(a).setTitle("Textmodelle · lokal").setItems(items.toArray(new String[0]),(d,n)->{
   int role=ids.get(n);
   if(a.thinking||a.busy||!a.localEnabled())return;
   android.widget.EditText box=new android.widget.EditText(a);box.setHint("Deine Aufgabe");box.setMaxLines(6);
   new android.app.AlertDialog.Builder(a).setTitle(LocalModels.NAME[role]).setView(box)
    .setPositiveButton("Lokal fragen",(x,k)->{
     String q=box.getText().toString().trim();if(q.isEmpty()||q.length()>1400||Routing.secret(Rules.clean(q))||Kids.active(a)){android.widget.Toast.makeText(a,"Bitte 1 bis 1400 Zeichen ohne Zugangsdaten eingeben.",0).show();return;}
     a.dashboard.select(0);a.dashboard.question.setText(q);a.local(q,false,"",role);
    }).setNegativeButton("Zurück",(x,k)->menu(a)).show();
  }).setPositiveButton("Fertig",null).setNeutralButton("Suchmodelle",(d,n)->{
    StringBuilder s=new StringBuilder("Lokale Suche · je sechs Probeaufgaben\n");
    for(int id=5;id<=7;id++)s.append("\n").append(p.getString("check"+id,LocalModels.NAME[id]+" · Test offen"));
    s.append("\n\n„Suche im Gedächtnis nach …“ durchsucht lokale Notizen. Bei gleicher Trefferzahl hat das schnellere Modell Vorrang.");
    new android.app.AlertDialog.Builder(a).setTitle("Semantisches Gedächtnis").setMessage(s).setPositiveButton("Fertig",null).show();
  }).show();
 }
 static boolean command(Main a,String s,String raw,boolean speak){
  if(Studio.command(a,s,raw)){if(speak)a.readAnswer(false);return true;}
  if(s.equals("wochenplan")){a.show(Growth.p(a).getString("week",plan(a)));return true;}
  if(s.equals("modellvergleich")){a.show(report(a));return true;}
  if(!s.matches("modell (8|9|10|11|12|13) .+"))return false;
  int id=Integer.parseInt(s.split(" ")[1]);if(!LocalModels.present(a,id)){a.show("Modelldatei fehlt.");return true;}
  a.local(raw.trim().replaceFirst("(?iu)^modell\\s+\\d+\\s+",""),speak,"",id);return true;
 }
}
