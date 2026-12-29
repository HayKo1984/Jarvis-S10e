package de.jarvis.lernmodus;
import android.app.*;
import android.view.WindowManager;
import android.widget.Toast;
import java.io.*;
import java.nio.file.Files;
import java.security.*;
import java.security.spec.MGF1ParameterSpec;
import javax.crypto.Cipher;
import javax.crypto.spec.*;
import java.util.concurrent.atomic.AtomicBoolean;

final class Pairing {
    static void start(Main a){
        if(a.thinking||a.busy||Kids.active(a))return;
        AtomicBoolean open=new AtomicBoolean(true);
        AlertDialog dlg=new AlertDialog.Builder(a).setTitle("USB · Gemini und Z.ai")
          .setMessage("Für zwei Minuten bereit. Die Schlüssel werden verschlüsselt übernommen. Nur an deinem eigenen PC verwenden.")
          .setNegativeButton("Abbrechen",null).create();
        dlg.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON|WindowManager.LayoutParams.FLAG_SECURE);
        dlg.setOnDismissListener(d->open.set(false));dlg.show();
        new Thread(()->{
            File pub=new File(a.getExternalFilesDir(null),"pairing.der"),box=new File(a.getExternalFilesDir(null),"pairing.bin");
            String outcome="Zeit abgelaufen.";
            try{
                box.delete();pub.delete();
                KeyPairGenerator gen=KeyPairGenerator.getInstance("RSA");gen.initialize(3072);KeyPair pair=gen.generateKeyPair();
                Files.write(pub.toPath(),pair.getPublic().getEncoded());
                long end=android.os.SystemClock.elapsedRealtime()+120000;
                while(open.get()&&a.foreground&&!Kids.active(a)&&android.os.SystemClock.elapsedRealtime()<end){
                    if(box.length()!=384){Thread.sleep(300);continue;}
                    Cipher cipher=Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding");
                    cipher.init(Cipher.DECRYPT_MODE,pair.getPrivate(),new OAEPParameterSpec("SHA-256","MGF1",MGF1ParameterSpec.SHA256,PSource.PSpecified.DEFAULT));
                    String[] keys=new String(cipher.doFinal(Files.readAllBytes(box.toPath())),"UTF-8").split("\n");
                    if(keys.length!=2||!Providers.valid(1,keys[0])||!Providers.valid(2,keys[1]))throw new IOException();
                    if(!open.get()||!a.foreground||Kids.active(a))return;
                    for(int i=1;i<=2;i++){
                        Nvidia store=a.providers.stores[i];store.save(keys[i-1],Providers.MODELS[i],false);
                        if(!store.unlock().equals(keys[i-1]))throw new IOException();
                        store.enabled(true);
                    }
                    outcome="Gemini und Z.ai gespeichert.";break;
                }
            }catch(Exception e){outcome="Übernahme fehlgeschlagen.";}
            finally{box.delete();pub.delete();}
            String msg=outcome;
            a.runOnUiThread(()->{
                if(a.isDestroyed()||!dlg.isShowing())return;
                dlg.dismiss();Toast.makeText(a,msg,Toast.LENGTH_LONG).show();a.recreate();
            });
        },"JarvisImport").start();
    }
}
