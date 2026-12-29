package de.jarvis.lernmodus;

import android.location.Location;
import android.text.Html;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.regex.*;
import java.net.URLEncoder;
import org.json.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

final class Outing {
    static final String FORM="Antworte nur mit den Werkzeugnamen in Reihenfolge, getrennt durch Leerzeichen.";
    static String checked(String choice,boolean pool){
        if(!choice.matches("Wetter Karte|Karte Wetter|Wetter Bad Karte|Wetter Karte Bad|Karte Wetter Bad"))return "";
        return pool?choice:choice.replace(" Bad","");
    }
    String route(boolean pool,boolean free)throws Exception{
        if(!a.localEnabled()||!LocalModels.enabled(a)||Teaching.active.get())return "";
        progress("Lokale Werkzeugwahl");
        Brain router=new Brain(a,true);
        java.util.concurrent.CompletableFuture<String> out=new java.util.concurrent.CompletableFuture<>();
        try{
            router.ask("Plane die Recherche für einen Familienausflug mit Regenalternative. Wetter prüft die Vorhersage, Karte sucht Ausflugsziele. Beide sind nötig. Bad prüft Zeiten und Preise eines Hallenbads nach der Wetterabfrage. "+
                (pool?"Das Bad liegt in Reichweite, berücksichtige es für Regentage.":free?"Nur kostenlose Ziele. Kein Bad.":"Kein Bad in Reichweite.")+" "+FORM,
                (msg,done,ok)->{if(done)out.complete(ok?msg.trim():"");});
            return checked(out.get(18,java.util.concurrent.TimeUnit.SECONDS),pool);
        }catch(java.util.concurrent.TimeoutException e){return "";}
        finally{router.close();}
    }
    static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd.MM.uuuu",Locale.GERMANY);
    static final String MAP="https://www.openstreetmap.org/";
    static final class Place {
        String name,link,fee="",hours="",type;
        boolean inside;
        double km;
        Place(String n,String t,boolean indoor,double dist,String url){
            name=n;type=t;inside=indoor;km=dist;link=url;
        }
        String info(){
            return name+" · "+String.format(Locale.GERMANY,"%.1f km Luftlinie",km)+"\n"+(fee.isEmpty()?"Eintritt unbekannt":fee)+" · "+(hours.isEmpty()?"Öffnung ungeprüft":hours);
        }
    }
    static boolean match(String s){
        return s.matches("^(?:(?:bitte |kannst du |jarvis )*(?:plane|plan|organisiere|erstelle|finde) )?(?:(?:mir|uns|einen|den|einen günstigen|für|morgen|heute|übermorgen|bitte) )*(familienausflug|ausflug mit kind(?:ern)?)(?: .*|$)");
    }
    static int day(String s){
        if(s.matches(".*\\b(montag|dienstag|mittwoch|donnerstag|freitag|samstag|sonntag|wochenende|woche|gestern|nächsten|nächste|heute morgen)\\b.*")||s.matches(".*\\d.*"))return -1;
        return s.contains("übermorgen")?2:s.contains("heute")?0:1;
    }
    static String city(String s){
        s=Weather.normalize(s);
        if(s.contains("in meiner nähe")||s.contains("meinem standort")||s.endsWith(" hier"))return "@";
        String tail=s.replaceFirst("^.*?(familienausflug|ausflug mit kind(?:ern)?)","")
            .replaceAll("\\b(für morgen|für heute|für übermorgen|heute|morgen|übermorgen|bitte|kostenlos|kostenfrei|günstig)\\b"," ").trim().replaceAll("\\s+"," ");
        if(tail.isEmpty()||tail.matches("(in |bei |rund um )?berlin"))return "";
        String name=tail.replaceFirst("^(?:in|bei|rund um) ","");
        return !name.equals(tail)&&name.matches("[\\p{L}-]+(?: [\\p{L}-]+){0,2}")&&name.length()<=42&&!Research.sensitive(name)?name:null;
    }
    static void menu(Main a){
        if(Kids.active(a))return;
        android.widget.EditText field=new android.widget.EditText(a);field.setSingleLine(true);field.setHint("Berlin");
        String[] days={"Heute","Morgen","Übermorgen"};int[] d={1};
        new android.app.AlertDialog.Builder(a).setTitle("Familienausflug · Ort und Tag").setView(field)
            .setSingleChoiceItems(days,1,(v,n)->d[0]=n)
            .setNegativeButton("Zurück",null).setNeutralButton("In der Nähe",(v,n)->start(a,"@",d[0],false,false))
            .setPositiveButton("Planen",(v,n)->{
                String name=field.getText().toString().trim();
                handle(a,"familienausflug "+(name.isEmpty()?"":"in "+Reasoning.key(name)+" ")+Reasoning.key(days[d[0]]),false);
            }).show();
    }
    static void handle(Main a,String s,boolean speak){
        int d=day(s);String place=city(s);
        if(place==null||d<0||Routing.secret(s)){a.show("Nenne bitte nur Ort und Tag, zum Beispiel „Familienausflug morgen in Berlin“. Möglich sind heute, morgen und übermorgen.");return;}
        start(a,place,d,speak,s.contains("kostenlos")||s.contains("kostenfrei"));
    }
    static void start(Main a,String place,int d,boolean speak,boolean free){
        if(a.thinking||a.busy||Kids.active(a))return;
        a.dashboard.select(0);
        if(!a.online.isChecked()||!Weather.allowed(a)){a.show("Für Wetter und Ausflugsziele muss die Websuche eingeschaltet sein.");return;}
        if(place.equals("@")){
            if(!a.nearby.isChecked()){a.show("Für „In der Nähe“ aktiviere den ungefähren Standort oder gib einen Ort ein.");return;}
            new android.app.AlertDialog.Builder(a).setTitle("In der Nähe planen?").setMessage("Für diesen Plan gehen gerundete Koordinaten an Open-Meteo und die OpenStreetMap-Abfrage bei Overpass.")
             .setPositiveButton("Planen",(v,n)->launch(a,place,d,speak,free)).setNegativeButton("Abbrechen",null).show();
        }else launch(a,place,d,speak,free);
    }
    static void launch(Main a,String place,int d,boolean speak,boolean free){
        if(a.thinking||a.busy||!Weather.allowed(a))return;
        Outing job=new Outing(a,++a.turn);
        a.thinking=true;a.show("Ausflug · Ort bestimmen …");
        a.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        a.activeSearch=a.web.submit(()->{
            String answer;
            try{answer=job.plan(place,d,free);}catch(Exception e){answer="Für diesen Ort konnte ich keinen Plan erstellen. Prüfe Ort und Internetverbindung.";}
            String result=answer;
            a.runOnUiThread(()->{
                if(a.turn!=job.ticket||a.isDestroyed())return;
                a.thinking=false;a.getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                if(!Weather.allowed(a))return;
                a.show(result);
                if(job.links.length()>0){a.sources.setText(Html.fromHtml(job.links.toString(),0));a.sources.setVisibility(0);}
                if(speak)a.readAnswer(false);
            });
        });
    }
    final Main a;final int ticket;
    final StringBuilder links=new StringBuilder();
    double lat=52.52,lon=13.405;
    final List<Place> places=new ArrayList<>();
    Outing(Main a,int ticket){this.a=a;this.ticket=ticket;}
    void check()throws InterruptedException{
        if(Thread.currentThread().isInterrupted()||ticket!=a.turn||!Weather.allowed(a))throw new InterruptedException();
    }
    void progress(String text)throws InterruptedException{
        check();a.runOnUiThread(()->{if(ticket==a.turn&&!a.isDestroyed())a.show("Ausflug · "+text+" …");});
    }
    void link(String url,String label){if(links.length()>0)links.append("<br>");links.append(a.link(url,label));}
    static double distance(double y,double x,double lat,double lon){
        double r=Math.PI/180;
        double h=Math.pow(Math.sin((lat-y)*r/2),2)+Math.cos(y*r)*Math.cos(lat*r)*Math.pow(Math.sin((lon-x)*r/2),2);
        return 12742*Math.asin(Math.sqrt(Math.min(1,h)));
    }
    static String opening(String html,LocalDate day){
        String weekday=day.getDayOfWeek().getDisplayName(TextStyle.FULL,Locale.GERMANY);
        String normal="",special="";boolean dated=false,include=false,matched=false;
        for(Element row:Jsoup.parse(html).select("tr")){
            String line=row.text();
            Matcher date=Pattern.compile("(\\d{2}\\.\\d{2}\\.\\d{4})\\s*[-–]\\s*(\\d{2}\\.\\d{2}\\.\\d{4})").matcher(line);
            if(date.find()){
                dated=true;include=!day.isBefore(LocalDate.parse(date.group(1),DATE))&&!day.isAfter(LocalDate.parse(date.group(2),DATE));
                matched|=include;continue;
            }
            if(!line.startsWith(weekday+" "))continue;
            Matcher time=Pattern.compile("(\\d\\d:\\d\\d)\\s*[-–]\\s*(\\d\\d:\\d\\d)").matcher(line);
            if(!time.find()||time.group(2).compareTo("09:00")<0)continue;
            String value=time.group(1)+"–"+time.group(2);
            if(!dated)normal=value;else if(include)special=value;
        }
        return matched?special:normal;
    }
    static String prices(String html){
        String adult="",child="";
        for(Element table:Jsoup.parse(html).select("table")){
            if(!table.text().contains("3 Std Tarif"))continue;
            for(Element row:table.select("tr")){
                Elements cols=row.select("td,th");if(cols.size()!=3)continue;
                String label=cols.get(0).text(),value=cols.get(2).text();
                if(!value.matches("\\d+,\\d\\d EUR"))continue;
                if(label.equals("Badegäste"))adult=value;
                if(label.startsWith("Kinder bis einschließlich 14"))child=value;
            }
        }
        return adult.isEmpty()||child.isEmpty()?"":"3 Std. je Erwachsener "+adult+", Kind 4–14 "+child;
    }
    void find()throws Exception{
        String pos=lat+","+lon;
        String q="[out:json][timeout:10];(nwr(around:12000,"+pos+")[\"tourism\"~\"^(museum|zoo|aquarium|theme_park)$\"][\"name\"];nwr(around:6000,"+pos+")[\"leisure\"~\"^(playground|park|miniature_golf|trampoline_park)$\"][\"name\"];);out center 80;";
        JSONObject raw=Weather.fetch(a,"https://overpass-api.de/api/interpreter?data="+URLEncoder.encode(q,"UTF-8"));
        JSONArray rows=raw.getJSONArray("elements");
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i),tags=row.getJSONObject("tags"),c=row.has("center")?row.getJSONObject("center"):row;
            String name=tags.optString("name","").trim(),type=tags.optString("leisure",tags.optString("tourism",""));
            if(name.isEmpty()||name.length()>72||name.contains("\n")||tags.optString("access").matches("private|no|customers")||tags.has("seasonal")||name.toLowerCase(Locale.GERMAN).contains("freilicht"))continue;
            String hours=tags.optString("opening_hours","");
            if(!hours.isEmpty()&&!hours.equals("24/7"))continue;
            double km=distance(lat,lon,c.getDouble("lat"),c.getDouble("lon"));
            if(km>12)continue;
            Place p=new Place(name,type,type.matches("museum|aquarium|trampoline_park"),km,MAP+row.getString("type")+"/"+row.getLong("id"));
            if(hours.equals("24/7"))p.hours="laut Karte rund um die Uhr";
            if(tags.optString("fee").equals("no"))p.fee="laut Karte kostenlos";
            else if(tags.optString("fee").equals("yes"))p.fee="kostenpflichtig";
            places.add(p);
        }
    }
    static boolean wet(int code,int chance){return code>=51||chance>=45;}
    static int rank(Place p,boolean wet){
        return (p.inside==wet?35:0)+(p.type.equals("playground")?12:0)+(p.type.equals("Bad")?14:0)+
            (p.fee.contains("kostenlos")?6:0)+(p.hours.isEmpty()?0:8)-(int)Math.round(p.km);
    }
    static String clock(int t){return String.format(Locale.GERMANY,"%02d:%02d",t/60,t%60);}
    static String timeline(Place p,int start){
        int visit=p.type.equals("Bad")?150:75;
        Map<String,Reasoning.Job> route=Reasoning.parse("Ankommen 10, Besuch "+visit+" nach Ankommen, Pause 20 nach Besuch",false);
        int minutes=Reasoning.duration(route);
        if(start+minutes>18*60)return "Für diesen Ablauf ist es heute schon spät. Plane lieber morgen.";
        if(p.type.equals("Bad")&&!p.hours.isEmpty()&&(clock(start).compareTo(p.hours.substring(0,5))<0||clock(start+minutes).compareTo(p.hours.substring(6))>0))return "Der geplante Zeitraum passt nicht zur Öffnung. Bitte einen anderen Termin wählen.";
        return clock(start)+" ankommen · "+clock(start+10)+" starten · "+clock(start+10+visit)+" Pause · "+clock(start+minutes)+" Rückweg";
    }
    String plan(String place,int d,boolean free)throws Exception{
        String region="Berlin";
        if(place.equals("@")){
            Location l=Weather.nearby(a);check();
            if(l==null||!a.getPreferences(0).getBoolean("nearby",false))return "Kein aktueller Standort. Gib bitte den Ort ein.";
            lat=Math.round(l.getLatitude()*100)/100d;lon=Math.round(l.getLongitude()*100)/100d;region="In deiner Nähe";
        }else if(!place.isEmpty()){
            JSONObject loc=Weather.fetch(a,"https://geocoding-api.open-meteo.com/v1/search?language=de&count=1&name="+URLEncoder.encode(place,"UTF-8"));
            if(!loc.has("results"))return "Ort nicht gefunden. Bitte nenne die nächste Stadt.";
            JSONObject item=loc.getJSONArray("results").getJSONObject(0);
            lat=Math.round(item.getDouble("latitude")*100)/100d;lon=Math.round(item.getDouble("longitude")*100)/100d;
            region=item.getString("name")+", "+item.optString("admin1",item.optString("country",""));
        }
        boolean eligible=false;
        String steps=route(eligible,free);
        String mode=steps.isEmpty()?"Lokale Regeln":"Lokale KI mit Prüfung";
        if(steps.isEmpty())steps=eligible?"Wetter Karte Bad":"Wetter Karte";
        ArrayList<String> actions=new ArrayList<>(Arrays.asList(steps.split(" ")));
        List<String> trace=new ArrayList<>();
        boolean maps=true;
        LocalDate date=LocalDate.now().plusDays(d);
        boolean rain=false,known=false;String weather="Wetter nicht abrufbar.";
        for(int ix=0;ix<actions.size();ix++){
        String step=actions.get(ix);
        check();
        if(step.equals("Wetter")){
        progress("Wetter abrufen");
        try{
            String url="https://api.open-meteo.com/v1/forecast?latitude="+lat+"&longitude="+lon+"&daily=weather_code,temperature_2m_max,precipitation_probability_max&timezone=auto&forecast_days=3";
            JSONObject daily=Weather.fetch(a,url).getJSONObject("daily");
            int code=daily.getJSONArray("weather_code").getInt(d),chance=daily.getJSONArray("precipitation_probability_max").optInt(d,-1);
            int high=(int)Math.round(daily.getJSONArray("temperature_2m_max").getDouble(d));
            date=LocalDate.parse(daily.getJSONArray("time").getString(d));
            weather=Weather.condition(code)+", bis "+Weather.degrees(high)+(chance<0?".":". Niederschlagsrisiko bis "+chance+" %.");
            rain=wet(code,chance);known=true;link(url,"Wetter · Open-Meteo");
        }catch(Exception ignored){}
        trace.add(known?"Wetter":"Wetter ausgefallen");
        }else if(step.equals("Karte")){
        progress("Ausflugsziele suchen");
        try{find();}catch(Exception ex){maps=false;}
        trace.add(maps?"Karte":"Karte ausgefallen");
        }
        if(ix==actions.size()-1&&eligible&&!actions.contains("Bad")&&(rain||!known||places.stream().noneMatch(p->p.inside&&!p.hours.isEmpty()))){
            actions.add("Bad");mode+=" · Bad ergänzt";
        }
        }
        progress("Vergleichen und Ablauf prüfen");
        if(free)places.removeIf(p->!p.fee.contains("kostenlos"));
        String title=region+" · "+date.format(DATE)+"\n"+weather+"\n";
        if(places.isEmpty())return title+(free?"Kein ausdrücklich kostenloses Ziel gefunden.":"Keine passenden Ziele abrufbar.")+(maps?"":" Kartendienst nicht erreichbar.");
        final boolean preferIndoor=rain||!known;
        places.sort(Comparator.comparingInt((Place p)->-rank(p,preferIndoor)).thenComparingDouble(p->p.km));
        Place first=places.get(0),other=null;
        for(Place p:places)if(p.inside!=first.inside){other=p;break;}
        int start=d==0?Math.max(630,((LocalTime.now().toSecondOfDay()/60+59)/30)*30):630;
        String result=title+"\n"+(first.inside?"Drinnen":"Draußen")+" · "+first.info()+"\n"+timeline(first,start);
        link(first.link,first.name);
        if(other!=null){
            result+="\n\n"+(other.inside?"Bei Regen":"Bei trockenem Wetter")+" · "+other.info()+"\n"+timeline(other,start);
            link(other.link,other.name);
        }else result+=first.inside?"\n\nKein passendes Außenziel gefunden.":"\n\nBei Regen zu Hause eine Schatzsuche mit drei Verstecken vorbereiten.";
        if(maps)link(MAP+"copyright","Kartendaten © OpenStreetMap-Mitwirkende");
        links.append("<br><br>").append(mode).append("<br>").append(String.join(" → ",trace)).append(" → Vergleich → Zeitplan");
        return result+"\n\nAnfahrt separat planen. Öffnung vor dem Start prüfen."+(maps?"":" Kartensuche ausgefallen.");
    }
}
