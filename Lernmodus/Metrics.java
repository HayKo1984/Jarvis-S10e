package de.jarvis.lernmodus;
import android.content.*;
import android.app.*;
import android.media.*;
import android.net.*;
import android.os.*;
import android.provider.Settings;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.*;
import java.util.*;

final class Metrics {
    static final String[] NAMES={"Uhrzeit","Datum","Akkuladung","Speicherplatz","Internet","Akkutemperatur",
        "Ladequelle","Energiesparmodus","Arbeitsspeicher","Betriebszeit","Handymodell","Androidversion",
        "Sicherheitsupdate","Flugmodus","Datensparmodus","Datenverbrauch","Medienlautstärke","Klingelmodus",
        "Weckerlautstärke","Musikwiedergabe","Helligkeit","Dunkelmodus","Bildschirmdrehung","Bildschirmzeitlimit",
        "Kalenderwoche","Wochenende","Jahresende","Zeitzone","London","New York","Tokio","Nächster Wecker",
        "Standortdienste","Prozessorkerne","Bildschirmauflösung","Systemsprache"};
    static int index(String name){
        for(int i=0;i<NAMES.length;i++)if(NAMES[i].equalsIgnoreCase(name.trim()))return i;
        return -1;
    }
    static String volume(AudioManager am,int stream,String title){
        return title+" bei "+Math.round(100f*am.getStreamVolume(stream)/am.getStreamMaxVolume(stream))+" Prozent.";
    }
    static String state(String title,boolean on){return title+(on?" eingeschaltet.":" ausgeschaltet.");}
    static String read(Context c,int i){
        if(i<6)return Workflows.value(c,i);
        AudioManager am=c.getSystemService(AudioManager.class);
        ContentResolver r=c.getContentResolver();
        LocalDate d=LocalDate.now();
        switch(i){
            case 6:
                Intent b=c.registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if(b==null)return "";
                switch(b.getIntExtra(BatteryManager.EXTRA_PLUGGED,-1)){
                    case 0:return "Keine externe Stromquelle.";
                    case 1:return "Netzladegerät angeschlossen.";
                    case 2:return "Stromversorgung über USB.";
                    case 4:return "Kabellose Stromversorgung.";
                    default:return "";
                }
            case 7:return state("Energiesparmodus",c.getSystemService(PowerManager.class).isPowerSaveMode());
            case 8:
                ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
                c.getSystemService(ActivityManager.class).getMemoryInfo(info);
                return String.format(Locale.GERMANY,"Arbeitsspeicher: %.1f von %.1f GiB verfügbar.",info.availMem/1073741824d,info.totalMem/1073741824d);
            case 9:
                long minutes=SystemClock.elapsedRealtime()/60000;
                return "Seit dem Neustart sind "+minutes/60+" Stunden und "+minutes%60+" Minuten vergangen.";
            case 10:return "Gerät: "+Build.MANUFACTURER+" "+Build.MODEL+".";
            case 11:return "Android "+Build.VERSION.RELEASE+".";
            case 12:return "Stand der Android-Sicherheitsupdates: "+Build.VERSION.SECURITY_PATCH+".";
            case 13:return state("Flugmodus",Settings.Global.getInt(r,"airplane_mode_on",0)==1);
            case 14:
                int ds=c.getSystemService(ConnectivityManager.class).getRestrictBackgroundStatus();
                return ds==3?"Datensparmodus aktiv.":ds==2?"Datensparmodus aktiv, Jarvis ist ausgenommen.":"Datensparmodus aus.";
            case 15:
                long rx=TrafficStats.getTotalRxBytes(),tx=TrafficStats.getTotalTxBytes();
                if(rx<0||tx<0)return "";
                return String.format(Locale.GERMANY,"Seit dem Neustart insgesamt %.1f MiB empfangen und %.1f MiB gesendet, inklusive WLAN.",rx/1048576d,tx/1048576d);
            case 16:return volume(am,AudioManager.STREAM_MUSIC,NAMES[i]);
            case 17:return "Klingelmodus: "+new String[]{"lautlos","Vibration","Ton"}[am.getRingerMode()]+".";
            case 18:return volume(am,AudioManager.STREAM_ALARM,NAMES[i]);
            case 19:return am.isMusicActive()?"Medienwiedergabe aktiv.":"Keine aktive Medienwiedergabe erkannt.";
            case 20:
                int bright=Settings.System.getInt(r,"screen_brightness",-1);
                return bright<0?"":"Helligkeitseinstellung "+Math.round(100f*bright/255)+" Prozent"+(Settings.System.getInt(r,"screen_brightness_mode",0)==1?" mit Automatik.":".");
            case 21:return state("Dunkelmodus",(c.getResources().getConfiguration().uiMode&48)==32);
            case 22:return state("Automatische Drehung",Settings.System.getInt(r,"accelerometer_rotation",0)==1);
            case 23:
                int ms=Settings.System.getInt(r,"screen_off_timeout",-1);
                return ms<0?"":"Bildschirmzeitlimit "+ms/1000+" Sekunden.";
            case 24:return "Kalenderwoche "+d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)+".";
            case 25:
                int days=6-d.getDayOfWeek().getValue();
                return days<=0?"Heute ist Wochenende.":days==1?"Morgen ist Samstag.":"Noch "+days+" Tage bis Samstag.";
            case 26:return "Nach heute bleiben "+(d.lengthOfYear()-d.getDayOfYear())+" Tage in diesem Jahr.";
            case 27:return "Zeitzone "+ZoneId.systemDefault().getId()+".";
            case 28:case 29:case 30:
                ZonedDateTime there=ZonedDateTime.now(ZoneId.of(new String[]{"Europe/London","America/New_York","Asia/Tokyo"}[i-28]));
                return "In "+NAMES[i]+" ist es "+there.format(DateTimeFormatter.ofPattern("EEEE, HH:mm",Locale.GERMANY))+" Uhr.";
            case 31:
                AlarmManager.AlarmClockInfo alarm=c.getSystemService(AlarmManager.class).getNextAlarmClock();
                return alarm==null?"Android meldet keinen nächsten Wecker.":"Nächster Wecker am "+new java.text.SimpleDateFormat("EEEE, dd.MM. 'um' HH:mm",Locale.GERMANY).format(new Date(alarm.getTriggerTime()))+" Uhr.";
            case 32:return state("Standortdienste",c.getSystemService(android.location.LocationManager.class).isLocationEnabled());
            case 33:return Runtime.getRuntime().availableProcessors()+" logische Prozessoren für Jarvis verfügbar.";
            case 34:
                android.util.DisplayMetrics dm=new android.util.DisplayMetrics();
                c.getSystemService(android.view.WindowManager.class).getDefaultDisplay().getRealMetrics(dm);
                return "Bildschirmauflösung "+dm.widthPixels+" mal "+dm.heightPixels+" Pixel.";
            case 35:return "Systemsprache "+android.content.res.Resources.getSystem().getConfiguration().getLocales().get(0).getDisplayName(Locale.GERMANY)+".";
            default:return "";
        }
    }
}

