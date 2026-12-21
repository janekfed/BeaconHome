package pl.janekfed.beacondetector;
import android.content.*;
public final class ScanDelivery extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        if(!MonitorService.SCAN_ACTION.equals(i.getAction()))return;
        if(MonitorService.active!=null)MonitorService.active.deliver(i);
        else if(Config.prefs(c).getBoolean("monitor_enabled",Config.key(c)!=null)){
            Journal.write(c,"Scan delivery without an active service; attempting to resume");
            try{c.startForegroundService(new Intent(c,MonitorService.class));}
            catch(Exception e){Journal.write(c,"Android refused to resume: "+e.getClass().getSimpleName());}
        }
    }
}
