package de.jarvis.lernmodus;
import android.accessibilityservice.*;
import android.view.accessibility.*;
import android.graphics.*;
import android.os.*;
import android.content.*;
import java.util.*;

public class Control extends AccessibilityService {
    static volatile Control live;
    private Runnable pending;
    public void onServiceConnected(){live=this;}
    public void onDestroy(){if(live==this)live=null;super.onDestroy();}
    public void onInterrupt(){pending=null;}
    public void onAccessibilityEvent(AccessibilityEvent e){}
    static boolean locked(Context c){return c.getSystemService(android.app.KeyguardManager.class).isDeviceLocked();}
    void operate(Main a,String action,String target){
        if(Kids.active(this))return;
        if(pending!=null){a.show("Eine Bildschirmaktion läuft bereits.");return;}
        a.moveTaskToBack(true);
        Handler h=new Handler(getMainLooper());
        Runnable job=()->{
            pending=null;
            AccessibilityNodeInfo node=getRootInActiveWindow();
            if(Kids.active(this)||node==null||locked(this)||getPackageName().contentEquals(String.valueOf(node.getPackageName()))){
                report(a,"Kein zugängliches Fenster.");return;
            }
            String pkg=String.valueOf(node.getPackageName());
            if(pkg.contains("permissioncontroller")||pkg.equals("com.android.systemui")||pkg.contains("packageinstaller")){
                report(a,"Geschütztes Systemfenster.");return;
            }
            if(action.equals("lesen")){
                LinkedHashSet<String> lines=new LinkedHashSet<>();
                traverse(node,lines,0,new int[]{180});
                report(a,pkg+"\n"+(lines.isEmpty()?"Kein lesbarer Text.":String.join("\n",lines)));return;
            }
            if(action.equals("tippen")){
                for(AccessibilityNodeInfo match:node.findAccessibilityNodeInfosByText(target)){
                    if(match.isPassword()||!match.isVisibleToUser()||!target.equalsIgnoreCase(String.valueOf(match.getText())))continue;
                    for(int i=0;i<4&&match!=null;i++,match=match.getParent()){
                        if(match.isClickable()&&match.isEnabled()&&match.performAction(AccessibilityNodeInfo.ACTION_CLICK)){
                            h.postDelayed(()->report(a,"Tippen an "+pkg+" übermittelt. Bitte Ergebnis prüfen."),700);return;
                        }
                    }
                }
                report(a,"Kein passendes Bedienelement gefunden.");return;
            }
            Rect r=new Rect();node.getBoundsInScreen(r);
            Path path=new Path();float x=r.centerX(),y=r.centerY(),d=r.height()*.22f;
            if(action.equals("hoch"))d=-d;
            path.moveTo(x,y+d);path.lineTo(x,y-d);
            boolean accepted=dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,450)).build(),
                new GestureResultCallback(){
                    public void onCompleted(GestureDescription g){report(a,"Wischgeste abgeschlossen.");}
                    public void onCancelled(GestureDescription g){report(a,"Wischgeste abgebrochen.");}
                },h);
            if(!accepted)report(a,"Wischgeste nicht verfügbar.");
        };
        pending=job;
        h.postDelayed(()->{if(pending==job)job.run();},1100);
    }
    void traverse(AccessibilityNodeInfo n,Set<String> lines,int depth,int[] budget){
        if(n==null||depth>20||budget[0]--<=0||n.isPassword()||lines.size()>=24)return;
        if(n.isVisibleToUser()&&!n.isEditable()){
            CharSequence t=n.getText()!=null?n.getText():n.getContentDescription();
            if(t!=null&&t.length()>0)lines.add(t.subSequence(0,Math.min(120,t.length())).toString());
        }
        for(int i=0;i<n.getChildCount()&&budget[0]>0;i++)traverse(n.getChild(i),lines,depth+1,budget);
    }
    void report(Main a,String text){
        if(locked(this)||a.isDestroyed())return;
        a.show(text);
        startActivity(new Intent(this,Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
    }
}
