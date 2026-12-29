package de.jarvis.lernmodus;
import java.util.*;
import android.content.*;

final class Studio {
 static final String[] OP={"trimmen","klein","gross","sortieren","einmal","umkehren","ohne leerzeilen","nummerieren"};
 static String execute(String script,String data){
  if(data.length()>3000||script.length()>3||!script.matches("[0-7]{1,3}"))throw new IllegalArgumentException();
  List<String> rows=new ArrayList<>(Arrays.asList(data.split("\\s*;\\s*|\\n",-1)));
  for(char op:script.toCharArray()){
   switch(op){
    case '0':rows.replaceAll(String::trim);break;
    case '1':rows.replaceAll(v->v.toLowerCase(Locale.GERMAN));break;
    case '2':rows.replaceAll(v->v.toUpperCase(Locale.GERMAN));break;
    case '3':rows.sort(String.CASE_INSENSITIVE_ORDER);break;
    case '4':rows=new ArrayList<>(new LinkedHashSet<>(rows));break;
    case '5':Collections.reverse(rows);break;
    case '6':rows.removeIf(v->v.trim().isEmpty());break;
    case '7':for(int i=0;i<rows.size();i++)rows.set(i,(i+1)+". "+rows.get(i));break;
   }
  }
  return String.join("; ",rows);
 }
 static String synth(String[] examples){
  List<String> todo=new ArrayList<>();todo.add("");
  for(int i=0;i<todo.size();i++){
   String prefix=todo.get(i);
   for(int k=0;k<8;k++){
    String candidate=prefix+k;boolean ok=true;
    for(String pair:examples){
     String[] s=pair.split("=>",-1);
     if(s.length!=2||!execute(candidate,s[0].trim()).equals(s[1].trim().replaceAll("\\s*;\\s*","; "))){ok=false;break;}
    }
    if(ok)return candidate;
    if(candidate.length()<3)todo.add(candidate);
   }
  }
  return null;
 }
 static String describe(String code){
  StringJoiner j=new StringJoiner(" → ");for(char c:code.toCharArray())j.add(OP[c-'0']);return j.toString();
 }
 static String tool(SharedPreferences p,String raw){
  String[] s=raw.trim().split("\\s+",3);
  String pattern="Beispiel · Baue Liste ABC Birne; Apfel; Birne => Apfel; Birne | Rot; Blau; Rot => Blau; Rot";
  if(s[0].equalsIgnoreCase("baue"))s=raw.trim().replaceFirst("(?iu)^baue\\s+liste","lernen").split("\\s+",3);
  if(s.length<2||!Rules.clean(s[1]).matches("[a-zäöüß]{1,20}"))return pattern;
  String key="list."+Rules.clean(s[1]);
  if(s.length<3||s[2].length()>1200)return pattern;
  if(s[0].equals("lernen")){
   String[] demos=s[2].split("\\|",-1);
   if(demos.length<2||demos.length>5||demos[0].trim().equals(demos[1].trim()))return pattern;
   String code=synth(demos);
   if(code==null)return "Kein passendes Listenwerkzeug gefunden.";
   if(p.contains(key))return "Name bereits belegt. Wähle einen neuen Namen.";
   p.edit().putString(key,code).apply();
   return "Gelernt · "+describe(code)+"\nAufruf · Liste "+s[1]+" C; B; C; A";
  }
  String script=p.getString(key,"");
  return script.isEmpty()?"Kein Listenwerkzeug unter diesem Namen.":execute(script,s[2]);
 }
 static String simulate(String s){
  String[] rows=s.substring("simuliere ".length()).split(";");
  String fmt="Beispiel · Simuliere 60 Minuten; Zug 45 12 20; Auto 50 20 5\nJe Alternative Minuten, Euro und mögliche Zusatzminuten.";
  if(rows.length<3||rows.length>13||!rows[0].trim().matches("\\d{1,5} min(uten)?"))return fmt;
  int deadline=Integer.parseInt(rows[0].split(" ")[0]),score=Integer.MAX_VALUE;String best="";
  StringBuilder report=new StringBuilder();
  for(int i=1;i<rows.length;i++){
   String r=rows[i].trim();if(!r.matches("[\\p{L}-]+ \\d{1,5} \\d{1,5} \\d{1,5}"))return fmt;
   String[] f=r.split(" ");int t=Integer.parseInt(f[1]),cost=Integer.parseInt(f[2]),late=t+Integer.parseInt(f[3]);
   if(late<=deadline&&cost<score){score=cost;best=f[0];}
   report.append("\n").append(f[0]).append(" · ").append(cost).append(" € · ").append(t).append(" bis ").append(late).append(" min · ").append(late<=deadline?"passt auch bei Verzögerung":t<=deadline?"kann zu spät sein":"zu spät");
  }
  return (best.isEmpty()?"Keine robuste Option.":"Günstigste robuste Option · "+best)+report;
 }
 static final String[][] GRAPH={
  {"wlan","funknetz","frequenzband","modulation"},{"gps","satellitennavigation","trilateration","atomuhr"},
  {"spracherkennung","phonetik","phonem","akustik"},{"sprachsynthese","prosodie","intonation"},
  {"maschinelles lernen","neuronales netz","überanpassung","kreuzvalidierung"},
  {"bluetooth","funktechnik","elektromagnetische welle"},{"mikrofon","schallwandler","piezoelektrizität"},
  {"akku","lithium-ionen-akkumulator","elektrolyt","ion"},{"künstliche intelligenz","wissensrepräsentation","semantisches netz"}};
 static String research(Context c,Knowledge db,long now){
  if(!Growth.p(c).getBoolean("explore",true))return "";
  Set<String> seen=new HashSet<>();
  for(Knowledge.Note n:db.list())if(n.edit.isEmpty()&&!Learning.flagged(c,n)&&!n.expired(now))seen.add(Growth.concept(n.q));
  SharedPreferences p=Learning.state(c);
  for(String[] path:GRAPH)for(int j=1;j<path.length;j++){
   String q=path[j];
   if(seen.contains(path[j-1])&&!seen.contains(q)&&Learning.safe(q)&&!p.getBoolean("skip:"+q,false)&&p.getLong("retry:"+q,0)<=now&&Learning.lookup(db,q)==null)return q;
  }
  return "";
 }
 static String correct(SharedPreferences p,String raw){
  String[] pair=raw.substring(raw.indexOf(' ')+1).split("=>",-1);
  if(pair.length!=2||pair[0].trim().length()<4||pair[0].length()>130||pair[1].trim().isEmpty()||pair[1].length()>500||Knowledge.dynamic(Rules.clean(pair[0])))return "Beispiel · Lernkorrektur Wie heißt mein Projekt => Jarvis";
  String q=Rules.clean(pair[0]).replaceFirst("^(bitte |sag mir bitte |sag mir )","");if(q.length()<3)return "Bitte präzisiere die Korrektur.";String id="fix."+q;
  int count=0;for(String k:p.getAll().keySet())if(k.startsWith("fix."))count++;
  if(count>=60&&!p.contains(id))return "Bitte zuerst einen Lerneintrag entfernen.";
  p.edit().putString(id,pair[1].trim()).putLong("review."+q,0).apply();
  return "Korrektur lokal gespeichert. Zum Entfernen · Vergiss Lernkorrektur "+q;
 }
 static String lookup(SharedPreferences p,String q){
  return p.getString("fix."+q.replaceFirst("^(bitte |sag mir bitte |sag mir )",""),p.getString("fix."+q,""));
 }
 static String review(SharedPreferences p,long now){
  for(String k:p.getAll().keySet())if(k.startsWith("fix.")){
   String q=k.substring(4);
   if(p.getLong("review."+q,0)>now)continue;
   boolean match=lookup(p,"bitte "+q).equals(p.getString(k,""))&&lookup(p,"sag mir "+q).equals(p.getString(k,""));
   p.edit().putLong("review."+q,now+Knowledge.DAY).apply();
   return match?"Lokale Korrektur · beide Abrufformen erkannt":"Lokale Korrektur · abweichende Abrufform";
  }
  return "";
 }
 static boolean command(Main a,String s,String raw){
  SharedPreferences p=Growth.p(a);
  if(s.equals("lernwerkstatt"))a.show("Lernkorrektur Frage => Antwort\nVergiss Lernkorrektur Frage\n\n"+simulate("simuliere 0")+"\n\nBaue Liste ABC Birne; Apfel; Birne => Apfel; Birne | Rot; Blau; Rot => Blau; Rot\nListe ABC C; B; C; A\nVergiss Listenwerkzeug ABC");
  else if(s.startsWith("lernkorrektur "))a.show(correct(p,raw.trim()));
  else if(s.startsWith("vergiss lernkorrektur ")){
   String q=s.substring("vergiss lernkorrektur ".length());p.edit().remove("fix."+q).remove("review."+q).apply();a.show("Lokale Korrektur entfernt.");
  }else if(!lookup(p,s).isEmpty())a.show(lookup(p,s));
  else if(s.startsWith("simuliere ")&&s.contains(";"))a.show(simulate(s));
  else if(s.startsWith("baue liste ")||s.startsWith("liste ")&&s.contains(";")&&p.contains("list."+s.split(" ")[1]))a.show(tool(p,raw));
  else if(s.startsWith("vergiss listenwerkzeug ")){p.edit().remove("list."+s.substring("vergiss listenwerkzeug ".length())).apply();a.show("Werkzeug entfernt.");}
  else return false;
  return true;
 }
}
