package de.jarvis.lernmodus;
import android.content.*;
import android.location.*;
import android.os.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import okhttp3.*;
import org.json.*;

final class Weather {
    static final String PERM=android.Manifest.permission.ACCESS_COARSE_LOCATION;
    static boolean matches(String q){
        String s=Rules.clean(q).replaceFirst("^(?:hey |hallo )?(?:jarvis )?(?:bitte )?","");
        if(s.length()>135||s.matches(".*\\b(wenn|falls|warum|angenommen|bedeutet|zitat|beispiel|logik|thermometer|rezept|python|erkläre)\\b.*"))return false;
        return s.matches("(?:(?:wie (?:ist|wird|war|bleibt)|zeig mir|sag mir|gib mir) (?:heute |morgen |jetzt )?(?:das |den |die )?)?(?:wetter(?:bericht|vorhersage|prognose)?|regenwahrscheinlichkeit|temperaturen?)(?: (?:heute|morgen|übermorgen|jetzt|aktuell|gerade|draußen|hier|in .+|für .+|am .+|bei .+))*")
            ||s.matches("^(?:regnet es|schneit es|wird es regnen|wird es schneien|wie warm (?:ist|wird) es|wie kalt (?:ist|wird) es|wie viel grad (?:hat|sind) es|brauche ich (?:einen )?(?:regen)?schirm)(?: (?:draußen|heute|morgen|übermorgen|gerade|jetzt|hier|noch|in .+|am .+|bei .+))*");
    }
    static String normalize(String s){
        return s;
    }
    static String place(String q){
        q=normalize(q).replaceAll("[,.?!]"," ").trim();
        if(q.contains("bukarest"))return "bukarest";
        if(q.contains("rumänien")||q.contains("rumaenien"))return "rumänien";
        q=q.replaceAll("\\b(heute|morgen|übermorgen|jetzt|aktuell|gerade|dort|hier|bitte|früh|abend|nachmittag|vormittag|bei mir|vor ort|an meinem standort|in meiner nähe|am aktuellen standort)\\b"," ").trim().replaceAll("\\s+"," ");
        Matcher m=Pattern.compile("(?:^| )(?:in|für|aus|von|bei|wetter(?:bericht|vorhersage)?) ([\\p{L} -]+)").matcher(q);
        String p="";
        while(m.find()){
            p=m.group(1).replaceFirst("^(in|für|aus|von|bei|im) ","").replaceFirst(" (und|sein|wird|aus|ist|werden|am|für|in|wie|um|sagen|vorher|zu|mit|auf|mal|so|bitte|lautet)\\b.*","").trim();
        }
        return p.matches("(so|aus|wie|mir|uns|meinem standort|meiner nähe|dem ort|am|im|da|sein|werden|ist|wird)")?"":p;
    }
    static boolean allowed(Context c){return !Kids.active(c)&&c.getSharedPreferences("Main",0).getBoolean("web",true);}
    static Location nearby(Main a){
        if(a==null||!a.foreground||!a.getPreferences(0).getBoolean("nearby",false)||a.checkSelfPermission(PERM)!=0||Kids.active(a))return null;
        LocationManager lm=a.getSystemService(LocationManager.class);
        CancellationSignal signal=new CancellationSignal();
        try{
            String provider=lm.getAllProviders().contains("fused")&&lm.isProviderEnabled("fused")?"fused":"network";
            if(!lm.isProviderEnabled(provider))return null;
            CompletableFuture<Location> f=new CompletableFuture<>();
            lm.getCurrentLocation(provider,signal,a.getMainExecutor(),f::complete);
            Location l=f.get(6,TimeUnit.SECONDS);
            if(l!=null&&a.foreground&&SystemClock.elapsedRealtimeNanos()-l.getElapsedRealtimeNanos()<600000000000L&&l.getAccuracy()<20000)return l;
        }catch(Exception e){if(e instanceof InterruptedException)Thread.currentThread().interrupt();}
        finally{signal.cancel();}
        return null;
    }
    static JSONObject fetch(Context c,String url)throws Exception{
        if(!allowed(c)||Thread.currentThread().isInterrupted())throw new java.io.IOException();
        android.net.Network net=new Nvidia(c).network();
        OkHttpClient client=new OkHttpClient.Builder().socketFactory(net.getSocketFactory()).dns(h->Arrays.asList(net.getAllByName(h)))
          .followRedirects(false).callTimeout(12,TimeUnit.SECONDS).build();
        try(Response r=client.newCall(new Request.Builder().url(url).header("Accept","application/json").header("User-Agent","JarvisS10e/0.1 (personal Android assistant)").build()).execute()){
            if(!r.isSuccessful())throw new java.io.IOException();
            return new JSONObject(r.body().string());
        }
    }
    static String condition(int code){
        if(code==0)return "klar";if(code<=2)return "leicht bewölkt";if(code==3)return "bedeckt";
        if(code==45||code==48)return "neblig";if(code>=95)return "Gewitter";
        if(code==56||code==57||code==66||code==67)return "gefrierender Regen";
        if(code>=85||code>=71&&code<=77)return "Schnee";if(code>=80)return "Regenschauer";
        if(code>=61)return "Regen";if(code>=51)return "Nieselregen";return "wechselhaft";
    }
    static String sky(String condition){
        if(condition.equals("Regen"))return "Es regnet.";
        if(condition.equals("Schnee"))return "Es schneit.";
        return "Es "+(Character.isUpperCase(condition.charAt(0))?"gibt ":"ist ")+condition+".";
    }
    static String degrees(int n){return (n<0?"minus "+(-n):Integer.toString(n))+" Grad";}
    static String get(Context c,Main visible,String q,boolean heard){
        if(!allowed(c))return "Die Wetterabfrage ist ausgeschaltet.";
        int day=q.contains("übermorgen")?2:q.contains("morgen")&&!q.contains("heute morgen")?1:0;
        String p=place(q),name="Berlin";
        if(p.equals("rumänien"))return "Für welche Stadt in Rumänien möchtest du das Wetter wissen?";
        if(q.matches(".*\\b(gestern|wochenende|montag|dienstag|mittwoch|donnerstag|freitag|samstag|sonntag|woche)\\b.*"))
            return "Ich kann dir das Wetter für heute, morgen oder übermorgen sagen. Welchen Tag meinst du?";
        double lat=52.52,lon=13.405;
        try{
            if(p.isEmpty()){
                Location l=nearby(visible);
                if(l!=null&&visible.getPreferences(0).getBoolean("nearby",false)&&visible.foreground&&!Kids.active(c)){lat=Math.round(l.getLatitude()*100)/100d;lon=Math.round(l.getLongitude()*100)/100d;name="deiner Nähe";}
            }else if(!p.equals("berlin")){
                if(p.length()>48||p.split(" ").length>5||Research.sensitive(p)||Routing.secret(p))return "Bitte nenne nur den Ort für das Wetter.";
                JSONArray hits=fetch(c,"https://geocoding-api.open-meteo.com/v1/search?language=de&count=5&name="+java.net.URLEncoder.encode(p,"UTF-8")).optJSONArray("results");
                if(hits==null||hits.length()==0)return "Den Ort habe ich nicht gefunden. Bitte wiederhole die Wetterfrage mit dem Ortsnamen.";
                JSONObject item=hits.getJSONObject(0);name=item.getString("name");lat=item.getDouble("latitude");lon=item.getDouble("longitude");
            }
            JSONObject j=fetch(c,"https://api.open-meteo.com/v1/forecast?latitude="+lat+"&longitude="+lon+"&current=temperature_2m,weather_code&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=3");
            JSONObject now=j.getJSONObject("current"),daily=j.getJSONObject("daily");
            int hi=(int)Math.round(daily.getJSONArray("temperature_2m_max").getDouble(day)),lo=(int)Math.round(daily.getJSONArray("temperature_2m_min").getDouble(day));
            String first=day==0?"In "+name+" sind es gerade "+degrees((int)Math.round(now.getDouble("temperature_2m")))+". "+sky(condition(now.getInt("weather_code")))+" Heute":
                (day==1?"Morgen":"Übermorgen")+" in "+name+": "+condition(daily.getJSONArray("weather_code").getInt(day))+". Es";
            int rain=daily.getJSONArray("precipitation_probability_max").optInt(day,-1);
            return first+" werden "+degrees(lo)+" bis "+degrees(hi)+" erwartet."+(rain<0?"":rain==0?" Es bleibt voraussichtlich trocken.":" Die höchste Niederschlagswahrscheinlichkeit liegt bei "+rain+" Prozent.");
        }catch(Exception e){return "Ich konnte das Wetter für "+(name.equals("deiner Nähe")?"deinen Standort":name)+" gerade nicht abrufen.";}
    }
    static void ask(Main a,String s,boolean speak,boolean heard){
        if(allowed(a)&&place(s).isEmpty()&&a.foreground&&!a.getPreferences(0).getBoolean("askedLocation",false)&&a.checkSelfPermission(PERM)!=0){
            a.getPreferences(0).edit().putBoolean("askedLocation",true).apply();
            a.thinking=true;a.show("Für welchen Ort?");
            new android.app.AlertDialog.Builder(a).setTitle("Wetter in deiner Nähe?")
                .setMessage("Jarvis kann bei Wetterfragen ohne Ortsnamen den ungefähren Standort verwenden. Gerundete Koordinaten gehen an Open-Meteo. Ohne Freigabe gilt Berlin.")
                .setCancelable(false).setNegativeButton("Berlin",(d,i)->ask(a,s,speak,heard))
                .setPositiveButton("Standort nutzen",(d,i)->{
                    a.resumeWeather=()->ask(a,s,speak,heard);
                    a.requestPermissions(new String[]{PERM},11);
                }).show();
            return;
        }
        int token=++a.turn;a.thinking=true;a.show("Wetter wird abgerufen …");
        a.activeSearch=a.web.submit(()->{
            String answer=get(a,a,s,heard);
            a.runOnUiThread(()->{
                if(token!=a.turn||a.isDestroyed()||Kids.active(a))return;
                a.thinking=false;a.show(answer);
                if(answer.contains("Grad")){a.sources.setText("Wetterdaten · Open-Meteo");a.sources.setVisibility(0);}
                if(speak)a.readAnswer(false);
            });
        });
    }
}
