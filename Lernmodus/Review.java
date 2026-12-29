package de.jarvis.lernmodus;
import android.app.job.*;
import android.content.*;
import android.os.PowerManager;

public class Review extends JobService {
    static void schedule(Context c){
        c.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(82,new ComponentName(c,Review.class))
            .setRequiresCharging(true).setRequiresDeviceIdle(true).setRequiresBatteryNotLow(true).build());
    }
    public boolean onStartJob(JobParameters p){
        new Thread(()->{
            boolean retry=false;
            try(Rules r=new Rules(this)){
                PowerManager pm=getSystemService(PowerManager.class);
                if(pm.isInteractive() || (android.os.Build.VERSION.SDK_INT>=29 && pm.getCurrentThermalStatus()>=2))retry=true;
                else r.review();
            }catch(RuntimeException e){retry=true;}
            jobFinished(p,retry);
        }).start();
        return true;
    }
    public boolean onStopJob(JobParameters p){return true;}
}
