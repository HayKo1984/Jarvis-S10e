package de.jarvis.lernmodus;
import java.time.*;
public class OutingTest {
    static void check(boolean value,String name){if(!value)throw new AssertionError(name);}
    public static void main(String[] args){
        check(Outing.checked("Wetter Bad Karte",false).equals("Wetter Karte"),"excluded");
        check(Outing.checked("Karte Wetter Bad",true).equals("Karte Wetter Bad"),"sequence");
        check(Outing.checked("Wetter Bad",true).isEmpty()&&Outing.checked("Karte Wetter Download",true).isEmpty(),"reject");
        String s="plane einen familienausflug für morgen";
        check(Outing.match(s)&&Outing.day(s)==1&&"".equals(Outing.city(s)),"default");
        check(Outing.day("familienausflug übermorgen")==2&&Outing.day("familienausflug montag")==-1,"day");
        check("ulm".equals(Outing.city("familienausflug in ulm morgen")),"city");
        check("@".equals(Outing.city("familienausflug in meiner nähe")),"near");
        check(Outing.city("familienausflug mit meinen daten")==null,"avoid");
        String h="<table><tr><td>Montag 10:00 - 22:00</td></tr><tr><th>28.12.2026 - 03.01.2027</th></tr><tr><td>Montag 08:00 - 16:00</td></tr></table>";
        check(Outing.opening(h,LocalDate.of(2026,12,28)).equals("08:00–16:00"),"holiday");
        check(Outing.opening(h,LocalDate.of(2026,12,21)).equals("10:00–22:00"),"usual");
        Outing.Place in=new Outing.Place("Bad","Bad",true,4,""),out=new Outing.Place("Park","playground",false,1,"");
        check(Outing.rank(in,true)>Outing.rank(out,true)&&Outing.rank(in,false)<Outing.rank(out,false),"weather");
        check(Outing.wet(61,5)&&Outing.wet(0,55)&&!Outing.wet(1,5),"wet");
        check(Outing.timeline(in,630).contains("13:30")&&Outing.timeline(out,630).contains("12:15"),"schedule");
        check(Outing.timeline(in,1020).contains("spät"),"late");
        check(Math.abs(Outing.distance(52.52,13.405,52.53,13.405)-1.11)<0.2,"air");
        System.out.println("OK trip request, date, place, special hours, ranking, timing and distance");
    }
}
