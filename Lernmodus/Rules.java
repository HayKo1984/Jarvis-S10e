package de.jarvis.lernmodus;
import android.content.Context;
import android.database.sqlite.*;
import android.database.Cursor;
import java.util.*;

final class Rules extends SQLiteOpenHelper {
    Rules(Context c){super(c,"lernen.db",null,1);}
    public void onCreate(SQLiteDatabase d){
        d.execSQL("CREATE TABLE rules(id INTEGER PRIMARY KEY, alias TEXT, target TEXT, active INTEGER DEFAULT 0, created INTEGER, source TEXT)");
    }
    public void onUpgrade(SQLiteDatabase d,int old,int next){}
    static final Map<String,String> actions = new LinkedHashMap<>();
    static {
        actions.put("uhr","Uhr"); actions.put("wecker","Wecker");
        actions.put("einstellungen","Einstellungen"); actions.put("rechner","Rechner");
    }
    static String clean(String s){
        return s.toLowerCase(Locale.GERMAN).replaceAll("[.!?]+$","").trim().replaceAll("\\s+"," ");
    }
    static String noun(String s){return clean(s).replaceFirst("^(den|die|das|der) ","");}
    static String resolve(String input,Map<String,String> rules){
        String s=clean(input);
        if(s.equals("wie spät ist es") || s.equals("wie viel uhr ist es"))return "Uhrzeit";
        if(!s.startsWith("öffne "))return "";
        String key=noun(s.substring(6));
        return rules.getOrDefault(key,actions.getOrDefault(key,""));
    }
    Map<String,String> current(){
        Map<String,String> m=new LinkedHashMap<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT alias,target FROM rules WHERE active=1 ORDER BY id",null)){
            while(c.moveToNext())m.put(c.getString(0),c.getString(1));
        }
        return m;
    }
    boolean stage(String alias,String target){
        if(!alias.matches("[a-zäöüß ]{1,32}") || !actions.containsKey(target))return false;
        getWritableDatabase().execSQL("INSERT INTO rules(alias,target,created,source) VALUES(?,?,?,'user')",
            new Object[]{alias,actions.get(target),System.currentTimeMillis()});
        return true;
    }
    void forget(String key){getWritableDatabase().delete("rules","alias=?",new String[]{key});}
    void undo(){getWritableDatabase().execSQL("DELETE FROM rules WHERE id=(SELECT MAX(id) FROM rules)");}
    String status(){
        StringBuilder s=new StringBuilder();
        current().forEach((a,b)->s.append(a+" → "+b+"\n"));
        try(Cursor c=getReadableDatabase().rawQuery("SELECT alias,target FROM rules WHERE active=0 ORDER BY id",null)){
            while(c.moveToNext())s.append("Offen · "+c.getString(0)+" → "+c.getString(1)+"\n");
        }
        return s.length()==0?"Noch keine Regeln":s.toString().trim();
    }
    int review(){
        SQLiteDatabase d=getWritableDatabase(); int n=0;
        d.beginTransaction();
        try(Cursor c=d.rawQuery("SELECT id,alias,target FROM rules WHERE active=0 AND source='user' ORDER BY id",null)){
            Map<String,String> before=current();
            while(c.moveToNext()){
                String alias=c.getString(1),target=c.getString(2);
                Map<String,String> after=new LinkedHashMap<>(before); after.put(alias,target);
                if(!actions.containsValue(target) || !resolve("Öffne "+alias,after).equals(target)
                    || !resolve("Wie spät ist es?",after).equals("Uhrzeit")
                    || !resolve("Lösche alle Daten",after).isEmpty())throw new IllegalStateException();
                Set<String> keys=new HashSet<>(actions.keySet());keys.addAll(before.keySet());keys.remove(alias);
                for(String k:keys)if(!resolve("Öffne "+k,before).equals(resolve("Öffne "+k,after)))throw new IllegalStateException();
                d.execSQL("UPDATE rules SET active=1 WHERE id=?",new Object[]{c.getLong(0)});
                before=after;n++;
            }
            d.setTransactionSuccessful();
        }finally{d.endTransaction();}
        return n;
    }
}
