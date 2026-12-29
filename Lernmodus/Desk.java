package de.jarvis.lernmodus;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.*;
import android.os.*;
import android.widget.*;
import android.view.*;
import java.util.*;
import java.io.*;
import org.json.*;

class Desk {
    String key="";
    void menu(Main a){
        if(a.thinking||a.busy)return;
        if(key.isEmpty()){
            EditText field=new EditText(a);field.setHint("16-stelliger Sitzungscode");field.setInputType(129);
            field.setSaveEnabled(false);field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
            AlertDialog dlg=new AlertDialog.Builder(a).setTitle("Windows per USB").setMessage("Am PC Jarvis.cmd starten und den Code hier eingeben.").setView(field)
            .setPositiveButton("Koppeln",(d,w)->{
                String k=field.getText().toString().trim();
                if(!k.matches("[a-f0-9]{16}")){a.show("Ungültiges Codeformat.");return;}
                key=k;send(a,"status");
            }).setNegativeButton("Abbrechen",null).create();
            dlg.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);dlg.show();return;
        }
        new AlertDialog.Builder(a).setTitle("Windows · USB").setItems(new String[]{"Systemstatus","Offene Programme","Fenstertitel lesen","Rechner öffnen","Editor öffnen","Code vergessen"},(d,i)->{
            if(i==5){key="";a.show("Sitzungscode entfernt.");return;}
            send(a,new String[]{"status","programme","fenster","rechner","editor"}[i]);
        }).show();
    }
    void send(Main a,String cmd){
        if(key.isEmpty()){menu(a);return;}
        int token=++a.turn;a.thinking=true;a.show("Windows · "+cmd+" …");
        a.activeSearch=a.web.submit(()->{
            String answer;
            try(LocalSocket socket=new LocalSocket()){
                socket.connect(new LocalSocketAddress("jarvis_pc",LocalSocketAddress.Namespace.ABSTRACT));
                socket.setSoTimeout(48000);
                socket.getOutputStream().write((new JSONObject().put("key",key).put("cmd",cmd)+"\n").getBytes("UTF-8"));
                byte[] buf=new byte[16000];int n=0,r;
                while(n<buf.length&&(r=socket.getInputStream().read(buf,n,buf.length-n))>0){n+=r;if(buf[n-1]==10)break;}
                answer=new JSONObject(new String(buf,0,n,"UTF-8")).getString("answer");
            }catch(Exception e){answer="USB-Verbindung fehlt. Jarvis.cmd am PC starten.";}
            String result=answer;
            a.runOnUiThread(()->{
                if(token!=a.turn)return;
                a.thinking=false;
                if(result.startsWith("Kopplung")||result.startsWith("USB-Verbindung"))key="";
                a.show(result);if(a.wake)a.readAnswer(false);
            });
        });
    }
}
