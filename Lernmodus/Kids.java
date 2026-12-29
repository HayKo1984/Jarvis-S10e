package de.jarvis.lernmodus;
import android.app.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.regex.*;

final class Kids {
    static boolean active(Context c){return c.getSharedPreferences("family",0).getBoolean("kids",false);}
    static void gate(Main a){
        boolean leaving=active(a);
        SharedPreferences prefs=a.getSharedPreferences("family",0);
        Nvidia pin=new Nvidia(a,"parentPin");
        boolean create=!pin.ready();
        LinearLayout form=new LinearLayout(a);form.setOrientation(1);form.setPadding(a.dp(24),0,a.dp(24),0);
        EditText first=new EditText(a),second=new EditText(a);
        for(EditText v:new EditText[]{first,second}){
            v.setInputType(18);v.setSingleLine();v.setImportantForAutofill(2);
            v.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(8)});
            form.addView(v);
        }
        first.setHint("Eltern-PIN · 4 bis 8 Ziffern");second.setHint("PIN wiederholen");
        if(!create)second.setVisibility(8);
        AlertDialog dlg=new AlertDialog.Builder(a).setTitle(leaving?"Elternbereich":"Kindermodus ab 5")
            .setMessage(leaving?"Gib die Eltern-PIN ein, um Jarvis wieder vollständig zu nutzen.":
            "Nur lokale Spiele, Geschichten und Lernfragen. Kein Internet, Standort oder Gerätesteuerung. Schützt nur Jarvis, nicht andere Apps."+(create?" Lege eine PIN fest und bewahre sie gut auf.":""))
            .setView(form).setNegativeButton("Zurück",null).setPositiveButton(leaving?"Beenden":"Starten",null).create();
        dlg.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dlg.show();
        dlg.getButton(-1).setOnClickListener(v->{
            if(prefs.getLong("delay",0)>System.currentTimeMillis()){first.setError("Bitte kurz warten.");return;}
            String code=first.getText().toString();
            if(!code.matches("[0-9]{4,8}")||create&&!code.equals(second.getText().toString())){first.setError("Bitte PIN prüfen.");return;}
            try{
                if(create)pin.save(code,"pin",false);
                else if(!code.equals(pin.unlock())){
                    int count=prefs.getInt("tries",0)+1;
                    prefs.edit().putInt("tries",count).putLong("delay",count%5==0?System.currentTimeMillis()+30000:0).commit();
                    first.setText("");first.setError("PIN stimmt nicht.");return;
                }
                if(!prefs.edit().putBoolean("kids",!leaving).putInt("tries",0).commit())throw new Exception();
                a.cancel();a.brain.reset();a.input.setText("");a.show("");a.dashboard.question.setText("");
                dlg.dismiss();a.recreate();
            }catch(Exception e){first.setError("PIN konnte nicht geprüft werden.");}
        });
    }
    static void layout(Main a,Dashboard d){
        if(!active(a))return;
        d.nav.removeAllViews();
        d.add(d.nav,d.action("Geschichte",()->a.textCommand("geschichte")));
        d.add(d.nav,d.action("Rätsel",()->a.textCommand("rätsel")));
        d.add(d.nav,d.action("Eltern",()->gate(a)));
        a.input.setHint("Frag mich etwas");a.input.setImportantForAutofill(2);
        a.input.setImeOptions(a.input.getImeOptions()|android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        a.result.setTextIsSelectable(false);
        a.show("Hallo! Ich bin Jarvis. Magst du eine Geschichte, ein Tierrätsel oder ein Zählspiel?");
    }
    static final String[][] RIDDLES={
        {"Ich habe einen langen Rüssel und große Ohren. Wer bin ich?","elefant","ein Elefant"},
        {"Ich hüpfe von Blatt zu Blatt und mache quak. Wer bin ich?","frosch","ein Frosch"},
        {"Ich trage mein Haus auf dem Rücken und krieche ganz langsam. Wer bin ich?","schnecke","eine Schnecke"},
        {"Ich habe schwarze Streifen und sehe aus wie ein Pferd. Wer bin ich?","zebra","ein Zebra"},
        {"Ich summe von Blume zu Blume und mache Honig. Wer bin ich?","biene","eine Biene"}};
    static final String[] STORIES={
        "Leni, die kleine Schnecke, wollte zum Mond. Sie kroch bis zum Teich. Da lag er im Wasser, rund und hell! Leni stupste ihn an. Plitsch! Aus einem Mond wurden hundert kleine Monde. Leni lachte. Was würdest du dem Mond erzählen?",
        "Der kleine Drache Fino konnte kein Feuer spucken. Wenn er nieste, kamen Seifenblasen. Beim Waldfest fehlte der Schmuck. Fino kitzelte seine Nase mit einer Feder. Hatschi! Schon tanzten tausend bunte Kugeln über den Tischen.",
        "Ein kleiner Roboter fand im Garten ein Ei. Er setzte sich daneben und summte jeden Tag ein Lied. Eines Morgens klopfte es. Ein Küken schlüpfte und piepste genau sein Lied. Jetzt waren sie ein Orchester zu zweit.",
        "Mila Maus hörte es in der Nacht leise klopfen. Vor ihrer Tür stand ein nasser Igel. Mila holte zwei Decken. Sie bauten ein Zelt und hörten dem Regen zu. Bald schnarchten beide im Takt der Tropfen."};
    int riddle=-1,story=-1,sum=-1;
    String answer(String q){
        if(q.matches(".*(geschichte|märchen|erzähl|vorlesen).*")){
            riddle=sum=-1;story=(story+1)%STORIES.length;return STORIES[story];
        }
        if(q.matches(".*(rätsel|quiz|tier raten).*")){
            sum=-1;riddle=(riddle+1)%RIDDLES.length;return RIDDLES[riddle][0];
        }
        if(q.matches(".*(zähl|rechnen|rechenspiel|mathe).*")){
            riddle=-1;int n=1+new Random().nextInt(4);sum=n+1;
            return "Da sind "+n+(n==1?" Hase":" Hasen")+". Einer hüpft dazu. Wie viele sind es jetzt?";
        }
        if(q.contains("witz"))return "Was ist orange und wandert durch den Wald? Eine Wanderine!";
        if(q.contains("himmel")&&q.contains("blau"))return "Im Sonnenlicht stecken viele Farben. Die Luft verteilt das blaue Licht besonders gut in alle Richtungen. Darum sehen wir einen blauen Himmel.";
        if(q.contains("dino"))return "Manche Dinosaurier waren kleiner als ein Huhn. Andere waren länger als zwei Busse. Und Vögel sind heute noch lebende Dinosaurier!";
        if(q.contains("regen")&&q.contains("warum"))return "In Wolken sind winzige Wassertropfen. Wenn viele zusammenkommen, werden sie schwer und fallen als Regen herunter.";
        if(q.contains("angst")||q.contains("weh")||q.contains("hilfe"))return "Hol bitte einen Erwachsenen, dem du vertraust. Erzähl ihm, was passiert ist.";
        if(riddle>=0){String[] r=RIDDLES[riddle];riddle=-1;return (q.contains(r[1])?"Genau! Ich bin ":"Ich bin ")+r[2]+". Magst du noch ein Rätsel?";}
        if(sum>0){int n=sum;sum=-1;String word=new String[]{"null","eins","zwei","drei","vier","fünf"}[n];return (q.contains(word)||q.equals(""+n)?"Super! ":"Wir zählen zusammen. ")+"Es sind "+word+" Hasen.";}
        String chat=Conversation.reply(q,true);if(chat!=null)return chat;
        return "Das können wir gemeinsam mit einem Erwachsenen herausfinden. Ich kann dir auch etwas über Dinosaurier erzählen oder mit dir zählen.";
    }
}
