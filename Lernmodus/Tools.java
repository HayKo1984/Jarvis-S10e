package de.jarvis.lernmodus;
import android.content.Context;
import android.os.BatteryManager;
import java.text.SimpleDateFormat;
import java.util.*;

final class Tools {
    static String read(Context ctx,String code){
        switch(code){
            case "@POWER":return answer(ctx,"akku");
            case "@DATE":return answer(ctx,"datum");
            case "@TIME":return answer(ctx,"uhrzeit");
            case "@SPACE":
                long free=ctx.getFilesDir().getUsableSpace();
                return free>0?String.format(Locale.GERMANY,"Auf dem Gerät sind noch %.1f GiB frei.",free/1073741824.0):"Speicherplatz nicht verfügbar.";
            default:return "Dieses Werkzeug ist nicht verfügbar.";
        }
    }
    static String answer(Context ctx,String s){
        List<String> answers=new ArrayList<>();
        Date now=new Date();
        if(s.contains("wie spät")||s.contains("wie viel uhr")||s.contains("wieviel uhr")||s.contains("uhrzeit"))
            answers.add("Es ist "+new SimpleDateFormat("HH:mm",Locale.GERMANY).format(now)+" Uhr.");
        if(s.contains("datum")||s.contains("welcher tag")||s.contains("wochentag"))
            answers.add("Heute ist "+new SimpleDateFormat("EEEE, 'der' d. MMMM yyyy",Locale.GERMANY).format(now)+".");
        if(s.contains("akku")||s.contains("batterie")){
            BatteryManager b=ctx.getSystemService(BatteryManager.class);
            int level=b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
            answers.add(level<0||level>100?"Der Akkustand ist nicht verfügbar.":"Der Akku hat "+level+" Prozent."+
            (b.isCharging()?" Das Handy wird geladen oder ist voll.":level<20?" Bitte schließe das Ladegerät an.":""));
        }
        return String.join(" ",answers);
    }
}
