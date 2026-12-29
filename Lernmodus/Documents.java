package de.jarvis.lernmodus;
import android.app.*;
import android.content.*;
import android.widget.*;
import android.net.Uri;
import android.graphics.*;
import java.io.*;

final class Documents {
    static void selected(Main a, int code,Uri uri){
        if(code==83||code==84){LocalPanel.selected(a,uri,code==84);return;}
        if(code==70){
            String name="Datei";
            try(android.database.Cursor c=a.getContentResolver().query(uri,null,null,null,null)){
                if(c!=null&&c.moveToFirst())name=c.getString(c.getColumnIndexOrThrow("_display_name"));
            }catch(Exception ignored){}
            final String label=name;
            new AlertDialog.Builder(a).setTitle(label).setItems(new String[]{"Öffnen","Kopie speichern unter …"},(d,i)->{
                try{
                    if(i==0)a.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,a.getContentResolver().getType(uri)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                    else{
                        a.original=uri;
                        String type=a.getContentResolver().getType(uri);
                        a.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(type==null?"application/octet-stream":type)
                            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"Kopie "+label),72);
                    }
                }catch(Exception e){a.show("Kein passendes Programm gefunden.");}
            }).show();return;
        }
        if(code==72&&a.original!=null&&!uri.equals(a.original)){
            Uri src=a.original;a.original=null;
            a.web.execute(()->{
                try(InputStream in=a.getContentResolver().openInputStream(src);OutputStream out=a.getContentResolver().openOutputStream(uri,"wt")){
                    byte[] data=new byte[32768];int n;long size=0;
                    while((n=in.read(data))>0){out.write(data,0,n);size+=n;}
                    out.flush();String msg="Kopie geschrieben · "+size+" Bytes";a.runOnUiThread(()->a.show(msg));
                }catch(Exception e){a.runOnUiThread(()->a.show("Kopie möglicherweise unvollständig."));}
            });return;
        }
        if(code!=71)return;
        a.web.execute(()->{
            try{
                Bitmap bitmap=ImageDecoder.decodeBitmap(ImageDecoder.createSource(a.getContentResolver(),uri),(decoder,info,source)->{
                    int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                    double factor=Math.min(1,1024.0/Math.max(w,h));
                    decoder.setTargetSize(Math.max(1,(int)(w*factor)),Math.max(1,(int)(h*factor)));
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                });
                ByteArrayOutputStream data=new ByteArrayOutputStream();bitmap.compress(Bitmap.CompressFormat.JPEG,82,data);
                String encoded="data:image/jpeg;base64,"+android.util.Base64.encodeToString(data.toByteArray(),2);
                a.runOnUiThread(()->{
                    if(a.isDestroyed()||!a.cloud.enabled())return;
                    LinearLayout box=new LinearLayout(a);box.setOrientation(LinearLayout.VERTICAL);
                    ImageView preview=new ImageView(a);preview.setImageBitmap(bitmap);box.addView(preview,-1,a.dp(160));
                    EditText question=new EditText(a);question.setText("Was ist auf diesem Bild zu sehen?");box.addView(question);
                    new AlertDialog.Builder(a).setTitle("Bild und Frage an NVIDIA senden?").setView(box)
                        .setPositiveButton("Senden",(d,i)->{
                            if(!a.cloud.enabled())return;
                            a.cloudTask(question.getText().toString(),false,null,a.cloud.model(),false,encoded);
                        }).setNegativeButton("Abbrechen",null).show();
                });
            }catch(Exception e){a.runOnUiThread(()->a.show("Bild konnte nicht geöffnet werden."));}
        });
    }
}
