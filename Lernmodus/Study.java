package de.jarvis.lernmodus;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.*;
import java.lang.ref.WeakReference;

public class Study extends JobService {
    static final long DELAY=30*60_000L, RETRY=5*60_000L;
    static final int JOB=83;
    static volatile WeakReference<Main> screen=new WeakReference<>(null);
    static volatile Thread worker;
    static volatile long epoch;
    static boolean watching;
    static SharedPreferences state(Context c){return c.getSharedPreferences("idleStudy",0);}
    static long now(){return SystemClock.elapsedRealtime();}
    static boolean enabled(Context c){return Learning.enabled(c)&&!Kids.active(c);}
    static boolean exact(Context c){return Build.VERSION.SDK_INT<31||c.getSystemService(AlarmManager.class).canScheduleExactAlarms();}
    static PendingIntent alarm(Context c){
        return PendingIntent.getForegroundService(c,JOB,new Intent(c,Runner.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    static void watch(Context c){
        if(watching)return;
        Context app=c.getApplicationContext();
        IntentFilter filter=new IntentFilter(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        BroadcastReceiver receiver=new BroadcastReceiver(){
            public void onReceive(Context ctx,Intent event){
                if(worker!=null&&Intent.ACTION_SCREEN_OFF.equals(event.getAction()))return;
                activity(app);
            }
        };
        if(Build.VERSION.SDK_INT>=33)app.registerReceiver(receiver,filter,Context.RECEIVER_NOT_EXPORTED);
        else app.registerReceiver(receiver,filter);
        watching=true;
    }
    static void set(Context c,boolean on){
        Learning.config(c).edit().putBoolean("learn_on",on).apply();
        activity(c);
    }
    static void schedule(Main a){
        screen=new WeakReference<>(a);
        activity(a);
    }
    static void activity(Context c){
        watch(c);
        epoch++;
        Thread t=worker;
        if(t!=null)t.interrupt();
        if(!enabled(c)){
            c.getSystemService(JobScheduler.class).cancel(JOB);
            c.getSystemService(AlarmManager.class).cancel(alarm(c));
            state(c).edit().remove("due").apply();
            return;
        }
        long due=now()+DELAY;
        state(c).edit().putLong("due",due).putLong("wall",System.currentTimeMillis()+DELAY).apply();
        arm(c,due);
    }
    static void arm(Context c,long due){
        JobScheduler js=c.getSystemService(JobScheduler.class);
        if(exact(c)){
            try{
                c.getSystemService(AlarmManager.class).setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,due,alarm(c));
                js.cancel(JOB);
                return;
            }catch(SecurityException ignored){}
        }
        long delay=Math.max(0,due-now());
        js.schedule(new JobInfo.Builder(JOB,new ComponentName(c,Study.class))
            .setMinimumLatency(delay).setOverrideDeadline(delay+1000L).build());
    }
    static boolean safe(Context c){
        PowerManager power=c.getSystemService(PowerManager.class);
        BatteryManager bm=c.getSystemService(BatteryManager.class);
        return (bm.isCharging()||bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)>=30)
            &&power.getCurrentThermalStatus()<PowerManager.THERMAL_STATUS_MODERATE;
    }
    static boolean quiet(Context c){
        if(!c.getSystemService(PowerManager.class).isInteractive())return true;
        Main a=screen.get();
        return a!=null&&a.foreground&&!a.thinking&&!a.busy;
    }
    static boolean automatic(Context c){
        return Thread.currentThread()==worker&&quiet(c)&&safe(c);
    }
    static boolean ready(long due,long clock,boolean occupied,boolean safe){
        return due>0&&clock>=due&&!occupied&&safe;
    }
    static boolean launch(Context c,Runnable finish){
        watch(c);
        SharedPreferences p=state(c);
        long due=p.getLong("due",0);
        if(!enabled(c)||due<=0)return false;
        if(!available(c)||Station.busy.get()){
            arm(c,Math.max(due,now()+RETRY));
            return false;
        }
        if(!ready(due,now(),false,true)){arm(c,due);return false;}
        long ticket=epoch;
        p.edit().remove("due").putInt("series",0).apply();
        startRound(c,finish,ticket,0);
        return true;
    }
    static boolean available(Context c){
        Main a=screen.get();
        boolean focused=!c.getSystemService(PowerManager.class).isInteractive()||
            (a!=null&&a.hasWindowFocus()&&a.tts!=null&&!a.tts.playing&&!a.tts.preparing);
        return worker==null&&!Teaching.active.get()&&!Learning.running.get()&&quiet(c)&&focused&&safe(c);
    }
    static boolean continueNow(long ticket,long current,boolean enabled,boolean available,boolean completed,boolean work){
        return ticket==current&&enabled&&available&&completed&&work;
    }
    static void startRound(Context c,Runnable finish,long ticket,int count){
        SharedPreferences p=state(c);
        long started=System.currentTimeMillis();
        p.edit().putLong("started",started).putInt("series",count+1).apply();
        if(c instanceof Runner)((Runner)c).renew(count+1);
        android.util.Log.i("JarvisStudy","Start Runde "+(count+1));
        worker=new Thread(()->{
            SharedPreferences learning=Learning.state(c);
            long previous=learning.getLong("ran",0);
            boolean[] progress={false};
            String report="Unterbrochen";
            try{
                if(ticket==epoch)report=Learning.run(c,false,()->ticket!=epoch||Thread.currentThread()!=worker,msg->progress[0]=true);
            }finally{
                boolean done=learning.getLong("ran",0)!=previous;
                boolean work=progress[0]||learning.getBoolean("updated",false);
                long end=System.currentTimeMillis();
                String summary=report.split("\n")[0];
                new Handler(Looper.getMainLooper()).post(()->{
                    worker=null;
                    boolean active=ticket==epoch&&enabled(c);
                    boolean next=continueNow(ticket,epoch,active,active&&available(c),done,work);
                    p.edit().putString("last",active?summary:"Durch Nutzung unterbrochen")
                        .putLong("finished",end).putInt("completed",count+(done?1:0)).apply();
                    android.util.Log.i("JarvisStudy","Ende Runde "+(count+1)+" abgeschlossen="+done+" weiter="+next);
                    if(next){
                        startRound(c,finish,ticket,count+1);
                        return;
                    }
                    if(active){
                        long due=now()+RETRY;
                        p.edit().putLong("due",due).putLong("wall",System.currentTimeMillis()+RETRY).apply();
                        // A fallback JobService must finish before the next request replaces it.
                        finish.run();
                        arm(c,due);
                    }else finish.run();
                });
            }
        },"Jarvis-Ruhephase");
        worker.start();
    }
    public boolean onStartJob(JobParameters p){return launch(this,()->jobFinished(p,false));}
    public boolean onStopJob(JobParameters p){
        Thread t=worker;if(t!=null){epoch++;t.interrupt();}
        if(enabled(this)&&state(this).getLong("due",0)==0){state(this).edit().putLong("due",now()+RETRY).apply();return true;}
        return false;
    }
    public static class Receiver extends BroadcastReceiver {
        public void onReceive(Context c,Intent i){activity(c);}
    }
    public static class Runner extends Service {
        PowerManager.WakeLock lock;
        public IBinder onBind(Intent i){return null;}
        public int onStartCommand(Intent intent,int flags,int id){
            NotificationManager nm=getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel("study","Lernen in Ruhephasen",NotificationManager.IMPORTANCE_LOW));
            startForeground(8383,new Notification.Builder(this,"study").setSmallIcon(android.R.drawable.ic_menu_info_details)
                .setContentTitle("Jarvis lernt").setContentText("Die nächste Eingabe unterbricht das Lernen.").setOngoing(true).build());
            if(worker!=null){if(lock==null)stopSelf();return START_NOT_STICKY;}
            lock=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"jarvis:lernen");

            if(!launch(this,this::stopSelf))stopSelf();
            return START_NOT_STICKY;
        }
        void renew(int round){
            if(lock.isHeld())lock.release();
            lock.acquire(25*60_000L);
            getSystemService(NotificationManager.class).notify(8383,new Notification.Builder(this,"study")
                .setSmallIcon(android.R.drawable.ic_menu_info_details).setContentTitle("Jarvis lernt · Runde "+round)
                .setContentText("Die nächste Eingabe unterbricht das Lernen.").setOnlyAlertOnce(true).setOngoing(true).build());
        }
        public void onDestroy(){if(lock!=null&&lock.isHeld())lock.release();super.onDestroy();}
    }
}
