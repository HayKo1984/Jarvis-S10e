package de.jarvis.lernmodus;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

// Retention adapted from MemKernel cpp/src/mk_store.cpp (MIT, see assets/MemKernel-LICENSE.txt).
// Only durable web rows are evictable. Corrections never compete for the web cache.
final class Knowledge extends SQLiteOpenHelper {
    static final long DAY=86400000L;
    static final int LIMIT=128*1024;
    Knowledge(Context ctx){super(ctx,"knowledge.db",null,1);}
    public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE notes(q TEXT PRIMARY KEY,answer TEXT DEFAULT '',links TEXT DEFAULT '',saved INTEGER DEFAULT 0,uses INTEGER DEFAULT 0,seen INTEGER DEFAULT 0,correction TEXT DEFAULT '',edited INTEGER DEFAULT 0)");
    }
    public void onUpgrade(SQLiteDatabase d,int old,int next){throw new IllegalStateException();}
    static String key(String q){
        return Rules.clean(q.trim()).replaceFirst("^(recherchiere|suche nach|suche im internet nach|websuche|suche im web nach) +","").replace("fliesst","fließt");
    }
    static boolean dynamic(String q){
        return q.matches(".*\\b(aktuell[a-z]*|heute|jetzt|wetter|kurs|preis|gestern|morgen|neueste[nr]?|uhrzeit|nachrichten|live|derzeit|momentan)\\b.*");
    }
    static class Note {
        String q,text,links,edit;
        long saved,seen,edited;
        int uses;
        Note(Cursor c){
            q=c.getString(0);text=c.getString(1);links=c.getString(2);saved=c.getLong(3);
            uses=c.getInt(4);seen=c.getLong(5);edit=c.getString(6);edited=c.getLong(7);
        }
        boolean expired(long now){return now<saved||now-saved>=7*DAY||dynamic(q);}
        int bytes(){return (q+text+links).getBytes(StandardCharsets.UTF_8).length+48;}
        double retention(long now){
            long age=Math.max(0,now-Math.max(saved,seen))/DAY;
            double recency=.80+.20*Math.exp(-age/30.);
            double utility=.55*Math.log1p(uses)/Math.log(2);
            return .72*1.25*recency*(.5+.5*utility)/Math.max(1.,bytes()/100.);
        }
    }
    Note get(String query){
        try(Cursor c=getReadableDatabase().rawQuery("SELECT * FROM notes WHERE q=?",new String[]{key(query)})){
            return c.moveToFirst()?new Note(c):null;
        }
    }
    void touch(Note n){getWritableDatabase().execSQL("UPDATE notes SET uses=uses+1,seen=? WHERE q=?",new Object[]{System.currentTimeMillis(),n.q});}
    List<Note> list(){
        List<Note> rows=new ArrayList<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT * FROM notes ORDER BY max(saved,edited) DESC",null)){
            while(c.moveToNext())rows.add(new Note(c));
        }
        return rows;
    }
    void save(String query,String text,String links){
        String q=key(query);
        if(q.isEmpty()||dynamic(q)||Research.sensitive(q)||links.isEmpty()||links.length()>16000||text.length()>5000)return;
        long now=System.currentTimeMillis();
        SQLiteDatabase d=getWritableDatabase();d.beginTransaction();
        try{
            d.execSQL("INSERT OR IGNORE INTO notes(q) VALUES(?)",new Object[]{q});
            d.execSQL("UPDATE notes SET answer=?,links=?,saved=? WHERE q=?",new Object[]{text,links,now,q});
            List<Note> rows=list();int total=0;
            for(Note n:rows)if(!n.text.isEmpty())total+=n.bytes();
            if(total>LIMIT){
                rows.sort(Comparator.comparingDouble(n->n.retention(now)));
                for(Note n:rows){
                    if(total<=LIMIT||n.q.equals(q)||n.text.isEmpty())continue;
                    if(n.edit.isEmpty())forget(n.q);
                    else d.execSQL("UPDATE notes SET answer='',links='',saved=0 WHERE q=?",new Object[]{n.q});
                    total-=n.bytes();
                }
            }
            d.setTransactionSuccessful();
        }finally{d.endTransaction();}
    }
    void correct(String q,String text){
        getWritableDatabase().execSQL("UPDATE notes SET correction=?,edited=? WHERE q=?",new Object[]{text,System.currentTimeMillis(),q});
    }
    void forget(String q){getWritableDatabase().delete("notes","q=?",new String[]{q});}
}
