package de.jarvis.lernmodus;
import android.content.Context;
import android.net.*;
import java.net.*;
import java.io.*;
import java.util.*;
import org.json.*;

final class Research {
    static final String UNKNOWN="Das weiß ich nicht sicher. Ich habe keinen passenden Beleg gefunden.";
    static class Hit {
        String answer,title,url,secondary,spoken,engine,searchLink;
        final Map<WebSearch.Item,String> pages=new LinkedHashMap<>();
        final List<WebSearch.Item> items=new ArrayList<>();
        Hit(String text){answer=text;}
    }
    static boolean explicit(String s){
        return s.matches("^(recherchiere|suche nach|suche im internet nach|websuche|suche im web nach) .+");
    }
    static boolean fact(String s){
        if(explicit(s))return true;
        return s.matches("^(wer|was|wo|woher|wann|warum|wieso|weshalb|welche[rnsm]?|wie|wieviel|in welchem|an welchem|ist|sind|stimmt|kennst du|erkläre|erkläre mir|nenne|recherchiere|suche nach|suche im internet nach|was weißt du über)\\b.*")
            && !s.matches(".*\\b(du selbst|dein|deine|dir|geht es dir|kannst du|bist du|speicherplatz|ladestand|handy|smartphone|gerät|geräte|speicher|berechne|plus|minus|mal|geteilt)\\b.*");
    }
    static boolean sensitive(String q){
        return q.length()>180||q.matches(".*([@/:=]|[0-9]{5,}|[a-z0-9]{28,}).*")
            ||q.matches(".*\\b(ich|mein[a-z]*|unsere?[a-z]*|mich|passwort|passwörter|pin|adresse|telefonnummer|konto|bank|iban|api|token|schlüssel|geheim[a-z]*|privat[a-z]*|patient[a-z]*|diagnose|krankheit|zugangsdaten|kontakt[a-z]*|email|mail)\\b.*");
    }
    static String terms(String s){
        String cleaned=s.replace("fliesst","fließt").replace("wie heißt","").replace("wie heisst","");
        Set<String> words=new LinkedHashSet<>();
        for(String w:cleaned.split("[^a-zäöüß0-9]+")){
            if(w.length()<2||w.matches("wer|was|wo|warum|wann|wie|woher|wieso|weshalb|welche[rnsm]?|welchem|in|am|an|im|ist|liegt|liegen|sind|von|über|auf|der|die|dem|den|des|das|ein|eine[rnms]?|durch|fließt|heißt|heisst|wird|aus|zu|mit|für|nach|suche|internet|recherchiere|erkläre|mir|bitte|nenne|und|es|hat|du|weißt|stimmt|dass|gibt|eigentlich|man|kennst|hoch|groß|alt|wurde|war"))continue;
            words.add(w);if(words.size()==7)break;
        }
        return String.join(" ",words);
    }
    static Hit find(Context ctx,String query){
        String s=Rules.clean(query);
        if(sensitive(s))return new Hit("Das weiß ich nicht sicher. Bitte nenne nur öffentliche Suchbegriffe.");
        if(s.matches(".*\\b(diese|dieser|diesen|dieses|dort|davon|dazu|darin|jene|jener)\\b.*"))return new Hit("Bitte nenne das Thema oder den Ort noch einmal, damit ich gezielt suchen kann.");
        String queryText=s.replaceFirst("^(recherchiere|suche nach|suche im internet nach|websuche|suche im web nach) +","");
        String key=terms(queryText);
        boolean current=key.isEmpty()||s.matches(".*\\b(aktuell[a-z]*|heute|jetzt|wetter|kurs|preis|gestern|morgen|neueste[nr]?)\\b.*");
        ConnectivityManager cm=ctx.getSystemService(ConnectivityManager.class);
        Network net=cm.getActiveNetwork();
        NetworkCapabilities cap=cm.getNetworkCapabilities(net);
        if(!Workshop.allowed(ctx,cap))
            return new Hit("Das weiß ich nicht sicher. Für die Suche fehlt WLAN.");
        Hit hit=current||s.startsWith("websuche ")?new Hit(UNKNOWN):encyclopedia(net,key,s);
        if(!Thread.currentThread().isInterrupted()&&(hit.url==null||explicit(s)))
            WebSearch.extend(net,queryText,hit);
        if(!Thread.currentThread().isInterrupted())Faculty.rerank(ctx,queryText,hit);
        if(!Thread.currentThread().isInterrupted())Pages.read(net,queryText,hit);
        return hit;
    }
    static Hit encyclopedia(Network net,String key,String s){
        Hit preferred=Groki.lookup(net,key,null);
        HttpURLConnection conn=null;
        try{
            URL url=new URL("https://de.wikipedia.org/w/api.php?action=query&generator=search&gsrlimit=4&prop=extracts&explaintext=1&exintro=1&exlimit=4&format=json&formatversion=2&gsrsearch="+URLEncoder.encode(key,"UTF-8"));
            conn=(HttpURLConnection)net.openConnection(url);
            conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(6000);conn.setReadTimeout(8500);
            conn.setRequestProperty("User-Agent","JarvisS10e/0.1 (personal Android assistant; MediaWiki API)");
            if(conn.getResponseCode()!=200)throw new IOException();
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            try(InputStream in=conn.getInputStream()){
                byte[] buf=new byte[4096];int n;
                while((n=in.read(buf))>0){if(data.size()+n>400000)throw new IOException();data.write(buf,0,n);}
            }
            JSONObject root=new JSONObject(data.toString("UTF-8"));
            if(root.has("error"))throw new IOException();
            if(!root.has("query"))return preferred!=null?preferred:new Hit(UNKNOWN);
            JSONArray pages=root.getJSONObject("query").getJSONArray("pages");
            Hit best=new Hit(UNKNOWN);int max=0;
            for(int i=0;i<pages.length();i++){
                JSONObject p=pages.getJSONObject(i);
                String title=p.getString("title"),low=Rules.clean(title);
                String extract=p.optString("extract","");
                if(extract.contains("steht für:")||extract.contains("bezeichnet:"))continue;
                int pos=0;
                for(String sentence:extract.split("(?<!\\b\\d\\.)(?<!\\b\\d\\d\\.)(?<!\\b[\\p{L}]\\.)(?<=[.!?])\\s+(?=[A-ZÄÖÜ])")){
                    pos++;
                    if(sentence.matches("(?s).*\\b\\d{1,2}\\.$")||sentence.matches("(?s).*\\b\\p{L}\\.$"))continue;
                    if(sentence.length()<25||sentence.length()>330)continue;
                    String line=Rules.clean(sentence);
                    int score=0;boolean valid=true;
                    for(String term:key.split(" ")){
                        if(line.contains(term))score+=5;
                        else if(!low.contains(term)){valid=false;break;}
                        if(low.equals(term))score+=10;
                    }
                    if(!valid||score==0|| (s.startsWith("wann")&&!line.matches(".*[0-9].*")))continue;
                    if(sentence.split(" ").length>40)continue;
                    if(low.equals(key)||low.endsWith(" "+key)||low.startsWith(key+" ("))score+=9;
                    score=score*10-p.optInt("index",4)*3-pos;
                    if(score>max){
                        max=score;best=new Hit("Wikipedia zu „"+title+"“: „"+sentence.trim()+"“");
                        best.title=title;best.url="https://de.wikipedia.org/?curid="+p.getLong("pageid");
                    }
                }
            }
            if(preferred!=null){
                if(best.url!=null){
                    preferred.spoken=best.answer;
                    preferred.answer=preferred.answer+"\n\n"+best.answer;
                    preferred.secondary=best.url;
                }
                return preferred;
            }
            return best;
        }catch(Exception e){if(preferred!=null)return preferred;return new Hit("Das weiß ich nicht sicher. Die Recherche ist gerade nicht möglich.");}
        finally{if(conn!=null)conn.disconnect();}
    }
}
