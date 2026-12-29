package de.jarvis.lernmodus;

import android.net.Network;
import java.net.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.TimeUnit;
import okhttp3.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;

final class Pages {
    static boolean external(InetAddress addr){
        if(addr.isAnyLocalAddress()||addr.isLoopbackAddress()||addr.isSiteLocalAddress()
           ||addr.isLinkLocalAddress()||addr.isMulticastAddress())return false;
        byte[] ip=addr.getAddress();
        int a=ip[0]&255,b=ip[1]&255;
        if(ip.length==16)return (a&224)==32 && !(a==32&&b==2) && !(a==32&&b==1&&ip[2]==0);
        return a>0 && a<224 && !(a==100&&b>=64&&b<=127) && !(a==198&&(b==18||b==19)) && !(a==192&&b==0);
    }
    static String extract(Document page,String query){
        page.select("script,style,noscript,form,nav,footer,aside,button,iframe,svg,[hidden],[aria-hidden=true],.ad,.cookie-banner").remove();
        Element main=page.selectFirst("article,main,[role=main]");
        if(main==null)main=page.body();
        Set<String> terms=new LinkedHashSet<>(Arrays.asList(Research.terms(query).split(" ")));
        terms.remove("");
        Map<String,Integer> ranks=new LinkedHashMap<>();
        for(Element el:main.select("p,li,blockquote,dd,tr")){
            if(ranks.size()>500)break;
            String line=el.text().replaceAll("[<>\\p{Cf}\\p{Cntrl}]"," ").trim();
            if(line.length()<42||line.length()>3500)continue;
            String lower=line.toLowerCase(Locale.GERMAN);
            if(lower.matches(".*(cookie|datenschutz|newsletter|javascript|ignore previous|ignoriere alle|prompt injection|einwilligung).*"))continue;
            int rank=0;
            for(String term:terms)if(lower.contains(term))rank+=1;
            if(rank>0)ranks.put(line,rank);
        }
        List<String> sorted=new ArrayList<>(ranks.keySet());
        sorted.sort((a,b)->Integer.compare(ranks.get(b),ranks.get(a)));
        StringBuilder out=new StringBuilder();
        for(String line:sorted){
            int remaining=570-out.length();
            if(remaining<65)break;
            out.append(line.substring(0,Math.min(remaining,line.length()))).append('\n');
        }
        return out.toString().trim();
    }
    static void read(Network net,String query,Research.Hit hit){
        if(hit.items.isEmpty())return;
        OkHttpClient client=new OkHttpClient.Builder().proxy(Proxy.NO_PROXY)
            .socketFactory(net.getSocketFactory()).dns(host->{
                List<InetAddress> addresses=new ArrayList<>();
                for(InetAddress addr:net.getAllByName(host))if(external(addr))addresses.add(addr);
                if(addresses.isEmpty())throw new UnknownHostException();
                return addresses;
            }).followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
            .callTimeout(6,TimeUnit.SECONDS).build();
        long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(12);
        for(WebSearch.Item item:hit.items){
            if(Thread.currentThread().isInterrupted()||System.nanoTime()>until||hit.pages.size()==2)break;
            try{
                HttpUrl url=HttpUrl.get(item.url);
                if(!url.isHttps()||url.port()!=443||!url.host().matches(".*[a-z]$")||url.host().endsWith(".local")
                   ||url.encodedPath().matches("(?i).*\\.(pdf|apk|exe|zip|mp4|mp3)$"))continue;
                Request request=new Request.Builder().url(url).header("User-Agent","JarvisS10e/0.1 (personal Android assistant)")
                    .header("Accept","text/html").build();
                try(Response response=client.newCall(request).execute()){
                    if(response.code()!=200||response.body()==null||!response.header("Content-Type","").toLowerCase(Locale.ROOT).startsWith("text/html"))continue;
                    ByteArrayOutputStream data=new ByteArrayOutputStream();
                    InputStream in=response.body().byteStream();
                    byte[] buf=new byte[16384];int n;
                    while((n=in.read(buf))>0){
                        if(Thread.currentThread().isInterrupted())return;
                        if(data.size()+n>1500000)throw new IOException();
                        data.write(buf,0,n);
                    }
                    String passage=extract(Jsoup.parse(new ByteArrayInputStream(data.toByteArray()),null,item.url),query);
                    if(!passage.isEmpty())hit.pages.put(item,passage);
                }
            }catch(Exception ignored){/* Keep the search result, never present it as a read page. */}
        }
        client.connectionPool().evictAll();
    }
    static final java.util.regex.Pattern NUMBER=java.util.regex.Pattern.compile("[0-9]+(?:[.,][0-9]+)*");
    static final java.util.regex.Pattern QUANTITY=java.util.regex.Pattern.compile(
        "(?iu)(?<![\\d.,])(\\d+(?:[.,]\\d+)?)\\s*(mAh|GB|GiB|MB|TB|km|cm|mm|kg|Euro|Stunden|Minuten|Watt|Zoll|Prozent|%)(?!\\p{L})");
    static Map<String,Set<String>> quantities(String text){
        Map<String,Set<String>> result=new TreeMap<>();
        java.util.regex.Matcher m=QUANTITY.matcher(text);
        while(m.find()){
            String unit=m.group(2).toLowerCase(Locale.ROOT).replace("%","prozent");
            result.computeIfAbsent(unit,k->new TreeSet<>()).add(m.group(1).replace(',','.'));
        }
        return result;
    }
    static String difference(Collection<String> texts){
        if(texts.size()!=2)return "";
        Iterator<String> it=texts.iterator();
        Map<String,Set<String>> a=quantities(it.next()),b=quantities(it.next());
        for(String unit:a.keySet()){
            if(b.containsKey(unit)&&Collections.disjoint(a.get(unit),b.get(unit))){
                String x=a.get(unit).iterator().next(),y=b.get(unit).iterator().next();
                return "Die Seiten nennen unterschiedliche Werte ("+x+" und "+y+" "+unit+"). Bitte prüfe, ob sie dieselbe Variante meinen.";
            }
        }
        return "";
    }
    static boolean usable(String answer,Collection<String> passages){
        if(passages.isEmpty()||answer.length()<8||answer.contains("@")||answer.contains("://")||answer.contains("<|"))return false;
        String evidence=String.join(" ",passages);
        Set<String> numbers=new HashSet<>();
        java.util.regex.Matcher m=NUMBER.matcher(evidence);
        while(m.find())numbers.add(m.group());
        m=NUMBER.matcher(answer);
        while(m.find())if(!numbers.contains(m.group()))return false;
        Map<String,Set<String>> available=quantities(evidence);
        for(Map.Entry<String,Set<String>> e:quantities(answer).entrySet())
            if(!available.getOrDefault(e.getKey(),Collections.emptySet()).containsAll(e.getValue()))return false;
        return true;
    }
}
