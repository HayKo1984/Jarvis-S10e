package de.jarvis.lernmodus;
import java.util.*;
import java.net.*;
import org.jsoup.Jsoup;
public class PageTest {
    static void check(boolean value,String name){
        if(!value)throw new AssertionError(name);
        System.out.println("OK "+name);
    }
    public static void main(String[] args)throws Exception{
        List<String> facts=Arrays.asList("Die Kapazität beträgt 3100 mAh.","Der Akku hat 3400 mAh.");
        check(Pages.difference(facts).contains("3400"),"abweichende Kapazitaeten");
        check(Pages.difference(Arrays.asList("6 GB","6 GB")).isEmpty(),"gleiche Werte");
        check(!Pages.usable("Es sind 100 mAh.",facts),"Teilzahl");
        check(!Pages.usable("Es sind 3100 Euro.",facts),"falsche Einheit");
        check(Pages.usable("Der Akku hat 3100 mAh.",facts),"Beleg vorhanden");
        check(!Pages.usable("Eine Antwort ohne Text.",Collections.emptyList()),"keine Seite");
        check(!Pages.external(InetAddress.getByName("127.0.0.1"))&&!Pages.external(InetAddress.getByName("192.168.1.1")),"lokale Adressen");
        String html="<nav>Handbuch Werbung</nav><main><p>Das Handbuch beschreibt die Verwendung des Telefons im Detail.</p><script>Handbuch</script></main>";
        check(Pages.extract(Jsoup.parse(html),"Handbuch").equals("Das Handbuch beschreibt die Verwendung des Telefons im Detail."),"Artikeltext");
    }
}
