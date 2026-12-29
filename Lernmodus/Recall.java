package de.jarvis.lernmodus;
import java.io.*;
import java.util.*;
import android.content.*;
import android.net.LocalSocket;
import org.json.*;

final class Recall {
 static JSONObject request(Context c,Object owner,int model,JSONObject input)throws Exception{
  synchronized(LocalModels.LOCK){
   if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
   LocalModels.start(c,owner,model,false);
   byte[] data=input.toString().getBytes("UTF-8");
   for(int retries=0;retries<180;retries++){
    if(LocalModels.owner!=owner||Thread.currentThread().isInterrupted()||!LocalModels.enabled(c))throw new InterruptedIOException();
    try(LocalSocket s=LocalModels.connect(owner)){
     String head="POST /v1/"+(model==7?"rerank":"embeddings")+" HTTP/1.1\r\nHost: localhost\r\nAuthorization: Bearer "+LocalModels.key+"\r\nContent-Type: application/json\r\nConnection: close\r\nContent-Length: "+data.length+"\r\n\r\n";
     OutputStream stream=s.getOutputStream();stream.write(head.getBytes("UTF-8"));stream.write(data);stream.flush();
     BufferedReader in=new BufferedReader(new InputStreamReader(s.getInputStream(),"UTF-8"));
     String status=in.readLine();
     if(status!=null&&status.contains(" 503 ")){Thread.sleep(250);continue;}
     if(status==null||!status.contains(" 200 "))throw new IOException("Vektordienst "+status);
     String line;while((line=in.readLine())!=null&&!line.isEmpty()){}
     StringBuilder body=new StringBuilder();while((line=in.readLine())!=null&&body.length()<1000000)body.append(line);
     int start=body.indexOf("{"),end=body.lastIndexOf("}");
     if(start<0||end<=start)throw new IOException("Kein Ergebnis");
     return new JSONObject(body.substring(start,end+1));
    }
   }
   throw new IOException("Startzeit");
  }
 }
 static float[] vector(Context c,Object token,int model,String text,boolean query)throws Exception{
  String prefix=model==5?(query?"task: search result | query: ":"title: none | text: "):(query?"Instruct: Finde den passenden deutschen Eintrag.\nQuery: ":"");
  JSONArray arr=request(c,token,model,new JSONObject().put("input",prefix+text).put("encoding_format","float")).getJSONArray("data").getJSONObject(0).getJSONArray("embedding");
  float[] v=new float[arr.length()];double n=0;
  for(int i=0;i<v.length;i++){v[i]=(float)arr.getDouble(i);n+=v[i]*v[i];}
  if(!Double.isFinite(n)||n<1e-10)throw new IOException("Leerer Vektor");
  for(int i=0;i<v.length;i++)v[i]/=Math.sqrt(n);
  return v;
 }
 static double dot(float[] a,float[] b){
  if(a.length!=b.length)throw new IllegalArgumentException();
  double n=0;for(int i=0;i<a.length;i++)n+=a[i]*b[i];return n;
 }
 static int rank(Context c,Object token,String q,List<String> docs)throws Exception{
  JSONObject r=request(c,token,7,new JSONObject().put("query",q).put("documents",new JSONArray(docs)).put("top_n",1));
  return r.getJSONArray("results").getJSONObject(0).getInt("index");
 }
 static final String[][] PROBES={
  {"Wie komme ich drahtlos ins Netz?","WLAN verbindet Geräte per Funk.","Die Katze schläft.","Äpfel und Birnen","0"},
  {"Welcher Speicher verliert beim Abschalten seine Daten?","Eine Zeitung auf Papier","Flüchtiger Arbeitsspeicher","Reifenwechsel","1"},
  {"Wie wird aus gesprochener Sprache Text?","Gemüseanbau","Lautsprecher und Musik","Automatische Transkription von Gesprächen","2"},
  {"Wie finde ich den Weg mit Satelliten?","Navigation per GPS","Salzgehalt des Meeres","Lesen und Schreiben","0"},
  {"Wie lange reicht der Strom im Handy?","Bäume im Park","Akkulaufzeit des Smartphones","Geschichte der Telefone","1"},
  {"Wodurch bleiben Speisen kühl?","Elektromotoren","Konservierung durch Hitze","Kühlschrank und Kältekreislauf","2"}};
 static int benchmark(Context c,Object token,int model)throws Exception{
  int score=0;
  for(String[] t:PROBES){
   int best=-1;
   if(model==7)best=rank(c,token,t[0],Arrays.asList(t[1],t[2],t[3]));
   else{
    float[] query=vector(c,token,model,t[0],true);double max=-2;
    for(int j=0;j<3;j++){double x=dot(query,vector(c,token,model,t[j+1],false));if(x>max){best=j;max=x;}}
   }
   if(best==Integer.parseInt(t[4]))score++;
  }
  return score;
 }
 static int preferred(Context c){
  SharedPreferences p=Growth.p(c);int best=-1;
  for(int i=5;i<=6;i++)if(LocalModels.present(c,i)&&Faculty.room(c,i)&&p.getInt("vector"+i,0)>=4&&(best<0||p.getInt("vector"+i,0)>p.getInt("vector"+best,0)||p.getInt("vector"+i,0)==p.getInt("vector"+best,0)&&p.getLong("speed"+i,0)<p.getLong("speed"+best,0)))best=i;
  return best;
 }
 static void search(Main a,String q){
  int model=preferred(a);
  if(model<0||!Growth.p(a).getBoolean("semantic",true)){LabAdapter.search(a,q);return;}
  List<String> keys=new ArrayList<>(),docs=new ArrayList<>();
  for(Knowledge.Note n:a.knowledge.list()){
   if(Learning.flagged(a,n)||Routing.secret(n.q)||n.q.length()>120)continue;
   String text=Growth.content(n);if(text.isEmpty())continue;
   keys.add(n.q);docs.add(n.q+" · "+text.substring(0,Math.min(180,text.length())));
   if(keys.size()>=48)break;
  }
  if(keys.isEmpty()){a.show("Keine passenden lokalen Notizen.");return;}
  int t=++a.turn;a.thinking=true;a.show("Durchsuche "+keys.size()+" lokale Einträge …");
  a.activeSearch=a.web.submit(()->{
   try{
    float[] v=vector(a,a.brain,model,q.substring(0,Math.min(300,q.length())),true);
    List<Integer> ids=new ArrayList<>();double[] scores=new double[docs.size()];
    for(int i=0;i<docs.size();i++){
     if(t!=a.turn)return;
     scores[i]=dot(v,vector(a,a.brain,model,docs.get(i),false));ids.add(i);
    }
    ids.sort((i,j)->Double.compare(scores[j],scores[i]));int best=ids.get(0);
    boolean ranked=false;
    if(ids.size()>1&&Faculty.available(a,7)&&Faculty.room(a,7)&&Growth.p(a).getInt("vector7",0)>=4&&q.length()<300){
     List<String> top=new ArrayList<>();for(int i=0;i<Math.min(3,ids.size());i++)top.add(docs.get(ids.get(i)));
     try{int i=rank(a,a.brain,q,top);if(i>=0&&i<top.size()){best=ids.get(i);ranked=true;}}catch(Exception ignored){}
    }
    String key=keys.get(best),info=LocalModels.NAME[model]+(ranked?" + Reranker":"");
    a.runOnUiThread(()->{
     if(t!=a.turn||a.isDestroyed())return;a.thinking=false;if(Kids.active(a))return;
     Knowledge.Note n=a.knowledge.get(key);if(n==null){a.show("Eintrag nicht mehr verfügbar.");return;}
     a.recall(n);a.dashboard.question.setText("Möglicher Treffer · "+key+" · "+info);
    });
   }catch(Exception e){a.runOnUiThread(()->{if(t==a.turn&&!a.isDestroyed()){a.thinking=false;if(!Kids.active(a))LabAdapter.search(a,q);}});}
  });
 }
}
