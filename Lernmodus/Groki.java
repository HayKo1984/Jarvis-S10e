package de.jarvis.lernmodus;

import android.net.Network;
import java.io.*;
import java.net.*;
import java.util.*;

final class Groki {
    static final Map<String,String> words=new HashMap<>();
    static {
        for(String pair:("fluss:river hauptstadt:capital land:country stadt:city insel:island berg:mountain see:lake meer:sea planet:planet geburt:born geboren:born erfinder:invent geschichte:history einwohner:population sprache:language kontinent:continent deutschland:germany österreich:austria schweiz:switzerland frankreich:france italien:italy spanien:spain lissabon:lisbon erde:earth mond:moon sonne:sun").split(" ")){
            String[] p=pair.split(":");words.put(p[0],p[1]);
        }
    }
    static Research.Hit lookup(Network net,String terms,String title){
        HttpURLConnection conn=null;
        try{
            if(title==null){
                StringJoiner j=new StringJoiner("_");
                for(String w:terms.split(" ")){
                    if(terms.contains(" ") && " fluss hauptstadt land stadt insel berg see meer planet geburt geboren erfinder geschichte einwohner sprache kontinent ".contains(" "+w+" "))continue;
                    String t=words.getOrDefault(w,w);
                    j.add(Character.toUpperCase(t.charAt(0))+t.substring(1));
                }
                title=j.toString().replace('_',' ');
            }
            if(title.isEmpty()||title.length()>90)return null;
            String link="https://grokipedia.com/page/"+android.net.Uri.encode(title.replace(' ','_'));
            conn=(HttpURLConnection)net.openConnection(new URL(link));
            conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(4500);conn.setReadTimeout(6000);
            conn.setRequestProperty("User-Agent","JarvisS10e/0.1 (personal Android assistant)");
            if(conn.getResponseCode()!=200)return null;
            StringBuilder page=new StringBuilder();
            try(Reader in=new InputStreamReader(conn.getInputStream(),"UTF-8")){
                char[] buf=new char[8192];int n;
                while(page.length()<320000 && (n=in.read(buf))>0){
                    page.append(buf,0,n);
                    int start=page.indexOf("class=\"article-body\"");
                    if(start>=0&&page.length()-start>16000)break;
                }
            }
            int start=page.indexOf("class=\"article-body\"");
            if(start<0)return null;
            String raw=page.substring(start).split("<h2",2)[0].replaceAll("<[^>]+>"," ").replaceAll("\\[\\d+\\]"," ").replaceAll("\\s+"," ").replaceAll(" +([.,])","$1");
            String low=title.toLowerCase(Locale.ROOT);
            for(String sentence:raw.split("(?<=[.!?]) +")){
                if(sentence.length()<25||sentence.length()>450)continue;
                String line=sentence.toLowerCase(Locale.ROOT);
                boolean match=true;
                for(String w:terms.split(" ")){
                    String term=words.getOrDefault(w,w);
                    if(!low.contains(term)&&!line.contains(term)){match=false;break;}
                }
                if(!match)continue;
                String excerpt=sentence.replaceFirst("^.*?article-body\">","").trim();
                if(excerpt.split(" ").length>24)excerpt=String.join(" ",Arrays.copyOf(excerpt.split(" "),24))+" …";
                Research.Hit h=new Research.Hit("Grokipedia · "+title+"\n„"+excerpt+"“");
                h.title=title;h.url=link;return h;
            }
        }catch(Exception ignored){}finally{if(conn!=null)conn.disconnect();}
        return null;
    }
}
