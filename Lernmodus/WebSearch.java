package de.jarvis.lernmodus;

import android.net.Network;
import android.net.Uri;
import android.text.Html;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;

final class WebSearch {
    static final Pattern RESULT=Pattern.compile("(?is)<a\\b[^>]*class=[\"']result__a[\"'][^>]*href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>");
    static final Pattern SNIPPET=Pattern.compile("(?is)class=[\"']result__snippet[\"'][^>]*>(.*?)</a>");
    static final class Item {
        final String url,host,title,excerpt;
        Item(String u,String h,String t,String e){url=u;host=h;title=t;excerpt=e;}
    }
    static String clean(String html,int limit){
        String t=Html.fromHtml(html.replaceAll("<[^>]+>"," "),0).toString().replaceAll("[\\p{Cf}\\p{Cntrl}]"," ").replaceAll("\\s+"," ").trim();
        return t.length()>limit?t.substring(0,limit)+" …":t;
    }
    static String fetch(Network net,String endpoint)throws IOException{
        HttpURLConnection c=(HttpURLConnection)net.openConnection(new URL(endpoint));
        try{
            c.setRequestProperty("User-Agent","JarvisS10e/0.1 (personal Android assistant)");
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(4200);c.setReadTimeout(5200);
            if(c.getResponseCode()!=200)throw new IOException();
            try(InputStream in=c.getInputStream()){
                ByteArrayOutputStream data=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
                while((n=in.read(buf))>0){if(data.size()+n>650000)throw new IOException();data.write(buf,0,n);}
                return data.toString("UTF-8");
            }
        }finally{c.disconnect();}
    }
    static void add(List<Item> list,String raw,String title,String excerpt){
        try{
            String link=Html.fromHtml(raw,0).toString().trim();
            if(link.startsWith("//"))link="https:"+link;
            Uri u=Uri.parse(link);
            if("duckduckgo.com".equals(u.getHost())&&u.getQueryParameter("uddg")!=null)link=u.getQueryParameter("uddg");
            URI dest=new URI(link);
            String host=dest.getHost();
            if(!"https".equals(dest.getScheme())||dest.getUserInfo()!=null||host==null||!host.contains(".")||host.matches("[0-9.]+")||link.length()>2048)return;
            host=host.toLowerCase(Locale.ROOT).replaceFirst("^www\\.","");
            if(host.endsWith("duckduckgo.com")||host.endsWith("bing.com"))return;
            for(Item prev:list)if(prev.host.equals(host))return;
            String name=clean(title,95);
            if(!name.isEmpty())list.add(new Item(link,host,name,clean(excerpt,165)));
        }catch(Exception invalid){}
    }
    static String field(String item,String tag){
        Matcher m=Pattern.compile("(?is)<"+tag+">(.*?)</"+tag+">").matcher(item);
        return m.find()?m.group(1):"";
    }
    static void extend(Network net,String query,Research.Hit hit){
        List<Item> items=hit.items;
        String q=Uri.encode(query);
        hit.searchLink="https://duckduckgo.com/?q="+q;
        try{
            String html=fetch(net,"https://html.duckduckgo.com/html/?kl=de-de&q="+q);
            Matcher m=RESULT.matcher(html);
            while(items.size()<3&&m.find()){
                int stop=html.indexOf("class=\"result__a\"",m.end());
                Matcher snippet=SNIPPET.matcher(html.substring(m.end(),stop<0?html.length():stop));
                add(items,m.group(1),m.group(2),snippet.find()?snippet.group(1):"");
            }
        }catch(IOException ignored){}
        hit.engine="DuckDuckGo";
        if(items.isEmpty()&&!Thread.currentThread().isInterrupted()){
            hit.engine="Bing";
            try{
                String rss=fetch(net,"https://www.bing.com/search?format=rss&setlang=de-DE&q="+q);
                Matcher m=Pattern.compile("(?is)<item>(.*?)</item>").matcher(rss);
                while(items.size()<3&&m.find()){
                    String row=m.group(1);
                    add(items,field(row,"link"),field(row,"title"),field(row,"description"));
                }
            }catch(IOException ignored){}
        }
        preview(hit);
    }
    static void preview(Research.Hit hit){
        List<Item> items=hit.items;
        if(hit.url==null){
            if(items.isEmpty()){hit.answer="Ich konnte keine passenden Webtreffer abrufen.";return;}
            Item first=items.get(0);
            hit.answer="Ungeprüfter Hinweis · "+first.host+"\n"+(first.excerpt.isEmpty()?first.title:first.excerpt);
            hit.spoken="Das ist nicht bestätigt. Laut dem Suchtreffer von "+first.host+": "+(first.excerpt.isEmpty()?first.title:first.excerpt);
        }
    }
}
