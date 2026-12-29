package de.jarvis.lernmodus;
public class PlanTest {
 public static void main(String[] args) {
    String t="A B + C MAX D +",p="D B - C A - / E A - * B + F *";
    if(!Plan.qualify(0,t)||!Plan.qualify(1,p))throw new AssertionError();
    for(String code:new String[]{"A B + D +","A B + C MAX","A A A","A B + ;","A B /","A B + C MAX D + F *","D B - C A - / E A - * B +","open https://","A B +\n"}){
        if(Plan.qualify(0,code)||Plan.qualify(1,code))throw new AssertionError(code);
    }
    String price="Grundpreis je Auftrag plus Minutenpreis. 4 Minuten kosten 18 Euro, 8 Minuten 30 Euro. Was kosten fünf Aufträge zu je 4 Minuten?";
    String time="Eva zeichnet 25 Minuten und malt danach 13 Minuten. Gleichzeitig mit Eva startet Jo für 37 Minuten. Zum Schluss essen beide 12 Minuten. Wie viele Minuten dauert alles?";
    for(String bad:new String[]{price.replace("8 Minuten","4 Minuten"),price.replace("18 Euro","32 Euro"),price.replace("fünf","null"),price.replace("Aufträge","Fahrten"),time.replace("danach","später"),time.replace("13 Minuten","13 Stunden"),time.replace("37 Minuten","37 Minuten Pause"),time.replace("beide","sie")})
       if(Plan.parse(bad)!=null)throw new AssertionError(bad);
    if(!Plan.parse(price).passes(p)||!Plan.parse(time).passes(t))throw new AssertionError();
    System.out.println("PlanTest OK");
 }
}
