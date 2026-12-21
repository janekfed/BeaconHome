package pl.janekfed.beacondetector;
import android.content.*;
public final class Startup extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        if(!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())&&!Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction()))return;
        if(Config.key(c)!=null && Config.permitted(c) && Config.prefs(c).getBoolean("monitor_enabled",true)){
            try{c.startForegroundService(new Intent(c,MonitorService.class));}
            catch(Exception e){Journal.write(c,"Autostart: "+e.getClass().getSimpleName());}
        }
    }
}
