package de.jarvis.lernmodus;

import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.content.pm.*;
import android.os.*;
import android.os.storage.StorageManager;
import android.provider.Settings;
import java.util.*;

final class Agent {
    static String size(long n){return String.format(Locale.GERMANY,"%.2f GiB",n/1073741824.0);}
    static boolean access(Main a){
        return a.getSystemService(AppOpsManager.class).unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),a.getPackageName())==AppOpsManager.MODE_ALLOWED;
    }
    static void storage(Main a,boolean speak){
        if(a.thinking||a.busy)return;
        if(!access(a)){
            a.show("Frei: "+size(a.getFilesDir().getUsableSpace())+". Für die Rangliste bitte den Nutzungsdatenzugriff für Jarvis erlauben.");
            new AlertDialog.Builder(a).setTitle("App-Größen vergleichen").setMessage("Android benötigt dafür Nutzungsdatenzugriff. Jarvis berechnet die Liste lokal.")
            .setPositiveButton("Einstellungen",(d,w)->{
                a.pendingStorage=true;
                try{a.startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS,android.net.Uri.parse("package:"+a.getPackageName())));}
                catch(Exception e){a.startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));}
            }).setNegativeButton("Später",null).show();return;
        }
        int id=++a.turn;a.thinking=true;a.show("1 / 3   Freien Speicher prüfen …");
        a.activeSearch=a.web.submit(()->{
            try{
                long free=a.getFilesDir().getUsableSpace();
                PackageManager pm=a.getPackageManager();
                StorageStatsManager mgr=a.getSystemService(StorageStatsManager.class);
                Map<String,Long> sizes=new HashMap<>();
                List<ApplicationInfo> list=pm.getInstalledApplications(0);
                int count=0;
                for(ApplicationInfo info:list){
                    if(Thread.currentThread().isInterrupted())return;
                    if(++count%40==0){
                        String progress="2 / 3   Apps prüfen · "+count+" von "+list.size();
                        a.runOnUiThread(()->{if(id==a.turn)a.result.setText(progress);});
                    }
                    try{
                        StorageStats z=mgr.queryStatsForPackage(StorageManager.UUID_DEFAULT,info.packageName,android.os.Process.myUserHandle());
                        long total=z.getDataBytes()+z.getAppBytes();
                        String name=info.loadLabel(pm).toString().replaceAll("\\p{Cntrl}"," ");
                        if(sizes.containsKey(name))name+=" ("+info.packageName+")";
                        if(total>0)sizes.put(name,total);
                    }catch(Exception ignored){}
                }
                ArrayList<String> order=new ArrayList<>(sizes.keySet());
                order.sort((x,y)->Long.compare(sizes.get(y),sizes.get(x)));
                StringBuilder out=new StringBuilder("3 / 3   Speicherbericht\n"+size(free)+" frei · "+order.size()+" Apps mit Messwerten\n");
                if(order.isEmpty())out.append("Keine Einzelwerte verfügbar. Zugriff prüfen.");
                for(int i=0;i<Math.min(order.size(),5);i++){
                    String name=order.get(i);out.append("\n"+(i+1)+". "+name+" · "+size(sizes.get(name)));
                }
                a.runOnUiThread(()->{
                    if(id!=a.turn||a.isDestroyed())return;
                    a.thinking=false;a.show(out.toString());
                    if(speak&&a.hasWindowFocus())a.readAnswer(false);
                });
            }catch(Exception e){a.runOnUiThread(()->{if(id==a.turn){a.thinking=false;a.show("Speicherstatistik nicht verfügbar.");}});}
        });
    }
    static void control(Main a,String action,String target){
        Control c=Control.live;
        if(c==null){a.show("Aktiviere Jarvis in den Android-Bedienungshilfen. Bildschirmtexte werden nur auf Abruf gelesen.");
            a.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));return;}
        new AlertDialog.Builder(a).setTitle("Vorherige App bedienen").setMessage("Jarvis wechselt zur vorherigen App. Aktion: "+action+" "+target+
            ". Keine Freigaben, Käufe oder vertraulichen Inhalte verwenden.")
            .setPositiveButton("Ausführen",(d,w)->c.operate(a,action,target)).setNegativeButton("Abbrechen",null).show();
    }
    static boolean plan(Main a,String text,boolean speak){
        String s=Rules.clean(text);
        if(s.equals("öffne wlan")||s.equals("öffne bluetooth")||s.equals("öffne helligkeit")){
            a.preview=null;a.show("Vorschau → "+s.substring(6));
            a.preview=new Intent(s.endsWith("wlan")?Settings.Panel.ACTION_INTERNET_CONNECTIVITY:s.endsWith("bluetooth")?Settings.ACTION_BLUETOOTH_SETTINGS:Settings.ACTION_DISPLAY_SETTINGS);
            return true;
        }
        if(s.equals("speicherbericht")||s.contains("speicher")&&(s.contains("apps")||s.contains("anwendungen"))&&!s.startsWith("websuche ")){
            storage(a,speak);return true;}
        if(s.equals("bildschirm lesen")){control(a,"lesen","");return true;}
        if(s.equals("scrolle runter")||s.equals("scrolle hoch")){control(a,s.substring(8),"");return true;}
        if(s.startsWith("tippe auf ")){control(a,"tippen",s.substring(10));return true;}
        if(s.equals("root prüfen")){
            a.show("Prüfe su …");
            a.web.execute(()->{
                String msg="Root nicht verfügbar oder verweigert.";
                try{
                    java.lang.Process p=new ProcessBuilder("su","-c","id").start();
                    if(p.waitFor(12,java.util.concurrent.TimeUnit.SECONDS)){
                        String line=new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream())).readLine();
                        if(line!=null&&line.contains("uid=0("))msg="Root für Jarvis bestätigt.";
                    }else p.destroyForcibly();
                }catch(Exception ignored){}
                String t=msg;a.runOnUiThread(()->a.show(t));
            });return true;
        }
        if(s.startsWith("öffne ")&&Rules.resolve(s,a.rules.current()).isEmpty()){
            String goal=Rules.noun(s.substring(6));
            Intent find=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            for(ResolveInfo info:a.getPackageManager().queryIntentActivities(find,0)){
                if(goal.equals(Rules.clean(info.loadLabel(a.getPackageManager()).toString()))){
                    Intent launch=a.getPackageManager().getLaunchIntentForPackage(info.activityInfo.packageName);
                    if(launch!=null){a.show("Vorschau → "+goal);a.preview=launch;return true;}
                }
            }
            a.show("Keine passende App gefunden.");return true;
        }
        return false;
    }
}

final class OrderMemory {
    static final String ROUTE="Antworte nur mit dem Werkzeugnamen: Zeitfolge, Stapel oder Keines.";
    static final String NAME="([\\p{L}][\\p{L}-]{0,29})";
    static java.util.regex.Matcher find(String regex,String s){
        return java.util.regex.Pattern.compile(regex,java.util.regex.Pattern.CASE_INSENSITIVE|java.util.regex.Pattern.UNICODE_CASE).matcher(s);
    }
    static String low(String s){return s.toLowerCase(Locale.GERMAN);}
    List<String> list=new ArrayList<>();
    String tool="",value="",error="";
    long until;
    void clear(){list.clear();tool=value=error="";until=0;}
    void fail(String msg){clear();error=msg;}
    int index(String name){
        for(int i=0;i<list.size();i++)if(name.equalsIgnoreCase(list.get(i)))return i;
        return -1;
    }
    String order(){return String.join(" → ",list);}
    String query(String s){
        java.util.regex.Matcher ref=find("(?:wer|welcher auftrag|wessen auftrag) (?:kommt |ist )?(?:direkt )?(nach|vor) "+NAME+"(?: dran)?[?!.]*$",s);
        if(ref.find()){
            int pos=index(ref.group(2));
            if(pos<0)return "Den Namen finde ich nicht in der Liste.";
            int next=pos+(ref.group(1).equalsIgnoreCase("nach")?1:-1);
            return next<0||next>=list.size()?"An dieser Stelle gibt es keinen weiteren Eintrag.":list.get(next);
        }
        if(s.contains("wer")&&s.contains("zuerst"))return list.get(0);
        if(s.contains("wer")&&s.contains("zuletzt"))return list.get(list.size()-1);
        return order();
    }
    void parse(String input,String proposed){
        clear();
        String s=low(input);
        boolean timed=find("\\d{1,2}:\\d\\d",s).find()&&find("warteschlange|zeitfolge|anmeldung|sortiere|reihenfolge|(?:kommt|ist) (?:direkt )?(?:nach|vor)|wer kommt (?:zuerst|zuletzt)",s).find();
        boolean undo=find("rückgängig|letzte[nr]? (?:eintrag )?(?:entfernt|gestrichen)|^stapel\\b",s).find();
        if(timed&&undo){fail("Bitte gib mir nur eine Reihenfolge auf einmal.");return;}
        if(proposed!=null&&!(timed?"Zeitfolge":undo?"Stapel":"Keines").equalsIgnoreCase(proposed)){
            fail("Werkzeug passt nicht zu den Eingaben.");return;
        }
        if(timed){
            TreeMap<Integer,String> times=new TreeMap<>();
            Set<String> names=new HashSet<>();
            java.util.regex.Matcher m=find("\\b"+NAME+"\\s+(?:(?:sendet|kommt|startet|beginnt)\\s+)?(?:um\\s+)?(\\d{1,2}):(\\d\\d)\\b",input);
            while(m.find()){
                int h=Integer.parseInt(m.group(2)),min=Integer.parseInt(m.group(3));
                String who=m.group(1);
                if(h>23||min>59||!names.add(low(who))||times.put(60*h+min,who)!=null||low(who).matches("um|ab|von|bis|gegen|und|oder")){
                    fail("Ich brauche eindeutige Namen und unterschiedliche gültige Uhrzeiten.");return;
                }
            }
            if(times.size()<2||times.size()>20||input.chars().filter(x->x==':').count()!=times.size()+(s.matches("^[^:0-9]+:.*")?1:0)){
                fail("Bitte nenne pro Eintrag einen Namen und eine Uhrzeit, etwa Mira um 09:01, Jonas um 09:05.");return;
            }
            list.addAll(times.values());tool="Zeitfolge";value=query(s);return;
        }
        if(!undo)return;
        java.util.regex.Matcher count=find("\\b(einmal|zweimal|dreimal|viermal|\\d{1,2}\\s*mal)\\b",s);
        int n=0;
        if(count.find()){
            String num=count.group(1).replace("mal","").trim();
            n=num.equals("ein")?1:num.equals("zwei")?2:num.equals("drei")?3:num.equals("vier")?4:Integer.parseInt(num);
            if(count.find()){fail("Bitte nenne nur eine Anzahl.");return;}
        }
        java.util.regex.Matcher trio=find("(?:erst wird|speichert zuerst|zuerst) "+NAME+"(?: eingetragen)?, (?:dann|danach) "+NAME+", (?:zuletzt|zum schluss) "+NAME+"[.?!]",input);
        if(trio.find())Collections.addAll(list,trio.group(1),trio.group(2),trio.group(3));
        else if(s.matches("^stapel\\b.*")){
            String items=input.replaceFirst("(?iu)^stapel[: ]+","").split("[.;!?]|(?iu)\\s+(?=(?:ein|zwei|drei|vier|\\d+\\s*)mal\\b)",2)[0];
            for(String item:items.split("(?iu)\\s*(?:,|\\bund\\b)\\s*")){
                if(!item.trim().matches(NAME)||list.size()>=20){fail("Beispiel: Stapel Mira, Jonas, Nora. Zweimal rückgängig.");return;}
                list.add(item.trim());
            }
        }else return;
        if(list.isEmpty()||n>=list.size()||n==0&&s.contains("rückgängig")){fail("Bitte prüfe, wie viele Einträge zurückgenommen werden sollen.");return;}
        tool="Stapel";
        while(n-->0)list.remove(list.size()-1);
        value=order();
    }
    String answer(String raw,long now){
        String text=raw.trim().replaceAll("\\s+"," ");
        String s=Rules.clean(text);
        if(now>=until)clear();
        if(s.equals("arbeitsgedächtnis leeren")){clear();return "Liste geleert.";}
        if(s.equals("zeige die liste")||s.equals("zeige die reihenfolge")||s.equals("arbeitsgedächtnis"))
            return list.isEmpty()?"Keine aktive Liste. Beispiel: Zeitfolge Mira um 10:15, Ben um 09:30.":order();
        if(!list.isEmpty()){
            if(s.matches("wer (kommt|ist) (direkt )?(nach|vor) "+NAME+"( dran)?|wer kommt (zuerst|zuletzt)"))return query(s);
            if(tool.equals("Stapel")&&s.matches("(noch )?(einmal|zweimal|dreimal) rückgängig")){
                int n=s.contains("zweimal")?2:s.contains("dreimal")?3:1;
                if(n>list.size())return "So viele Einträge sind nicht mehr vorhanden.";
                while(n-->0)list.remove(list.size()-1);
                return list.isEmpty()?"Der Stapel ist leer.":order();
            }
        }
        if(text.length()>800)return null;
        OrderMemory parsed=new OrderMemory();parsed.parse(text,null);
        if(!parsed.error.isEmpty())return parsed.error;
        if(parsed.tool.isEmpty())return null;
        list=parsed.list;tool=parsed.tool;value=parsed.value;until=now+300000;
        return value;
    }
    static String run(Teaching t,int round,boolean extra)throws Exception{
        List<String[]> tasks=new ArrayList<>();
        tasks.add(FreeTask.queue(round));tasks.add(FreeTask.stack(round));
        if(extra){
            tasks.add(FreeTask.follow(round,false));tasks.add(FreeTask.follow(round,true));
            tasks.add(new String[]{"Zeitfolge: Tia um 17:20, Leo um 07:10, Kim um 19:45, Max um 11:15. Wer kommt direkt nach Max?","Tia"});
            tasks.add(new String[]{"Stapel: Otto, Mia, Tim, Rosa. Dreimal rückgängig.","Otto"});
            tasks.add(new String[]{"Wie heißt die Hauptstadt von Italien?",""});
        }
        int chosen=0,passed=0,solvable=0;
        StringBuilder log=new StringBuilder();
        for(String[] q:tasks){
            t.progress.accept("Werkzeugwahl · "+(tasks.indexOf(q)+1)+"/"+tasks.size());
            String choice=Coaching.clean(t.local("Werkzeug auswählen. Beispiele:\nAda um 8:00, Tom um 9:15. Wer folgt auf Ada? → Zeitfolge\nLetzten Eintrag rückgängig machen → Stapel\nWie hoch ist der Eiffelturm? → Keines\nNeue Frage: "+q[0]+"\n"+ROUTE));
            OrderMemory m=new OrderMemory();m.parse(q[0],choice);
            if(!m.error.isEmpty())m.parse(q[0],null);
            String answer=m.tool.isEmpty()?null:m.value;
            String actual=m.tool.isEmpty()?"Keines":m.tool;
            boolean ok=actual.equalsIgnoreCase(choice);
            if(ok)chosen++;
            if(!q[1].isEmpty()){
                solvable++;
                if(answer!=null&&FreeTask.matches(answer,q[1]))passed++;
            }
            String line=(ok?"Modellwahl · ":"Korrektur von "+choice+" auf ")+actual+(answer==null?"":" · "+answer+" (erwartet "+q[1]+")");
            t.entry(Teaching.SYSTEM,line);log.append("\n").append(line);
        }
        return "Werkzeugwahl des Modells · "+chosen+"/"+tasks.size()+"\nErgebnisse mit lokaler Prüfung · "+passed+"/"+solvable+log;
    }
    static String test(Teaching t)throws Exception{
        t.title=Teaching.time("dd.MM.yyyy · HH:mm")+" · "+t.student.name()+" · Werkzeugtest";
        String report=run(t,0,true);t.check();
        Academy.prefs(t.app).edit().putString("orderReport",report).apply();
        t.entry(Teaching.SYSTEM,report);return report;
    }
    static void menu(Main a){
        if(Kids.active(a))return;
        new AlertDialog.Builder(a).setTitle("Arbeitsgedächtnis").setMessage("Zeitfolge und Stapel · lokal für fünf Minuten. Die Liste wird beim Verlassen der App geleert.\n\n"+Academy.prefs(a).getString("orderReport","Noch kein Werkzeugtest."))
            .setPositiveButton("Testen",(d,n)->Teaching.start(a,300)).setNegativeButton("Zurück",(d,n)->Academy.menu(a)).show();
    }
}
