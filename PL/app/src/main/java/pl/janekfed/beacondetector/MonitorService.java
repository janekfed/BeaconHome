package pl.janekfed.beacondetector;

import android.app.*;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.net.Uri;
import android.os.*;
import java.util.*;
import java.nio.ByteBuffer;

/** A single scan owner; all radio changes and presence decisions run on the main looper. */
public final class MonitorService extends Service {
    static final String SCAN_ACTION="pl.janekfed.beacondetector.RADIO_RESULT";
    static MonitorService active;
    static boolean activityVisible;
    record Device(String key, int rssi, long seen) {}
    record View(String status, String detail, int rssi, long seen, String mode, boolean scanning,
                Presence.Wifi wifi, List<Device> devices) {}
    static View view=new View("STOP","Monitorowanie zatrzymane",0,0,"–",false,Presence.Wifi.UNCONFIGURED,List.of());
    private final Handler h=new Handler(Looper.getMainLooper());
    private final Presence presence=new Presence();
    private final ScanGate gate=new ScanGate();
    private final Map<String,Device> discovered=new HashMap<>();
    private BluetoothLeScanner scanner;
    private PendingIntent pending;
    private ScanCallback callback;
    private long epoch, started, requestedModeAt, lastRadio, lastRetry, nextAttempt, backoff=15_000;
    private long discoverUntil, lastSummary;
    private String selected, token, error="";
    private boolean scanning, verifyNext, previouslyIdle, idleKnown, previouslyInteractive, screenKnown;
    private boolean wakeRefresh;
    private long boostUntil;
    private ScanPolicy.Mode activeMode=ScanPolicy.Mode.LOW, desiredMode=ScanPolicy.Mode.LOW;
    private String wifiDetail="";
    private long enter=1000, exit=60000, lastWall;
    private int rssi, raw, selectedCount, otherCount, stale;
    private long maxDelay;
    private PowerManager power;
    private PowerManager.WakeLock lock;
    private Presence.Wifi wifi=Presence.Wifi.UNCONFIGURED;
    static long now(){return SystemClock.elapsedRealtime();}
    private void log(String s){Journal.write(this,s);}
    private boolean requested(){return Config.prefs(this).getBoolean("monitor_enabled",Config.key(this)!=null);}
    private boolean wantsRadio(long t){return (requested() && selected!=null) || t<discoverUntil;}
    @Override public void onCreate(){
        super.onCreate(); active=this; power=getSystemService(PowerManager.class);
        NotificationManager nm=getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("monitor_v14","BeaconHome • monitorowanie",NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel("events_v14","BeaconHome • zdarzenia",NotificationManager.IMPORTANCE_DEFAULT));
        startForeground(14,notification(),ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
        try{
            lock=power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"BeaconHome:monitor");
            lock.setReferenceCounted(false); lock.acquire();
        }catch(Exception e){log("WakeLock: "+e);}
        presence.reset(now()); cleanupOld(); log("START 1.6; własny silnik; optymalizacja baterii="+!power.isIgnoringBatteryOptimizations(getPackageName())+"; lokalizacja w tle="+(checkSelfPermission(android.Manifest.permission.ACCESS_BACKGROUND_LOCATION)==android.content.pm.PackageManager.PERMISSION_GRANTED));
        h.post(tick);
    }
    private Notification notification(){
        PendingIntent open=PendingIntent.getActivity(this,14,new Intent(this,HomeActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,"monitor_v14").setContentTitle("BeaconHome")
          .setContentText("Monitorowanie BLE w tle").setSmallIcon(R.drawable.beacon_status).setContentIntent(open).setOngoing(true).build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        long t=now();
        String key=Config.key(this);
        if(!Objects.equals(key,selected)){
            selected=key; presence.reset(t); lastWall=0; rssi=0;
            if(scanning) presence.started(started,false);
            log("WYBÓR "+(key==null?"brak":key));
        }
        enter=Math.max(1000,Math.min(300000,Config.prefs(this).getLong("enter_tolerance_ms",1000)));
        exit=Math.max(10000,Math.min(3600000,Config.prefs(this).getLong("exit_tolerance_ms",60000)));
        if(intent!=null && "DISCOVER".equals(intent.getAction())){
            discoverUntil=t+45_000; discovered.clear();
            log("ODKRYWANIE 45 s");
        }
        if(!wantsRadio(t)){ stopSelf(); return START_NOT_STICKY; }
        log("USTAWIENIA wejście="+enter/1000+"s wyjście="+exit/1000+"s");
        return START_STICKY;
    }
    private BluetoothLeScanner radio(){
        if(!Config.permitted(this)||!Config.location(this))return null;
        var adapter=getSystemService(BluetoothManager.class).getAdapter();
        return adapter!=null && adapter.isEnabled()?adapter.getBluetoothLeScanner():null;
    }
    private Intent radioIntent(String id){
        return new Intent(this,ScanDelivery.class).setAction(SCAN_ACTION).setData(Uri.parse("beaconhome://scan/"+id));
    }
    private void cleanupOld(){
        try{
            BluetoothLeScanner s=radio(); if(s==null)return;
            var p=Config.prefs(this);
            String current=p.getString("radio_token_v14",null);
            if(current!=null){
                PendingIntent old=PendingIntent.getBroadcast(this,21,radioIntent(current),PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_MUTABLE);
                if(old!=null){s.stopScan(old);old.cancel();}
                p.edit().remove("radio_token_v14").apply();
            }
            String legacy=p.getString("pending_scan_token",null);
            if(legacy!=null){
                Intent i=new Intent().setClassName(getPackageName(),"com.example.blebeacondetector.BeaconScanReceiver")
                    .setAction("pl.janekfed.beacondetector.SCAN_RESULT").setData(Uri.parse("beacon-scan://result/"+legacy));
                PendingIntent old=PendingIntent.getBroadcast(this,0,i,PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_MUTABLE);
                if(old!=null){s.stopScan(old);old.cancel();}
                p.edit().remove("pending_scan_token").apply();
            }
        }catch(Exception e){log("Czyszczenie rejestracji: "+e.getClass().getSimpleName());}
    }
    private void startRadio(long t,boolean verify){
        if(!gate.allow(t))return;
        gate.record(t);
        try{
            scanner=radio();
            if(scanner==null){failure("Bluetooth / lokalizacja / uprawnienia",t);return;}
            // Broad but nonempty iBeacon filter: other iBeacons give independent proof of radio delivery.
            cleanupOld();
            ScanFilter filter=new ScanFilter.Builder().setManufacturerData(0x004c,new byte[]{2,21}).build();
            activeMode=desiredMode;
            ScanSettings settings=new ScanSettings.Builder()
                .setScanMode(switch(activeMode){case FAST->ScanSettings.SCAN_MODE_LOW_LATENCY;case BALANCED->ScanSettings.SCAN_MODE_BALANCED;default->ScanSettings.SCAN_MODE_LOW_POWER;})
                .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES).setReportDelay(0).build();
            long generation=++epoch;
            started=t; error=""; scanning=true;
            if(activeMode==ScanPolicy.Mode.FAST){
                callback=new ScanCallback(){
                    @Override public void onScanResult(int type,ScanResult result){h.post(()->{if(generation==epoch && scanning) accept(result);});}
                    @Override public void onBatchScanResults(List<ScanResult> results){h.post(()->{if(generation==epoch && scanning)results.forEach(MonitorService.this::accept);});}
                    @Override public void onScanFailed(int code){h.post(()->{if(generation==epoch)failure("ScanCallback kod "+code,now());});}
                };
                scanner.startScan(List.of(filter),settings,callback);
            }else{
                token=UUID.randomUUID().toString();
                pending=PendingIntent.getBroadcast(this,21,radioIntent(token),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_MUTABLE);
                Config.prefs(this).edit().putString("radio_token_v14",token).apply();
                int result=scanner.startScan(List.of(filter),settings,pending);
                if(result!=0){failure("PendingIntent start kod "+result,t);return;}
            }
            presence.started(t,verify);
            verifyNext=false; nextAttempt=0; lastRadio=t;
            log("SKAN "+mode()+"; weryfikacja="+verify+"; filtr=iBeacon; Doze="+power.isDeviceIdleMode());
        }catch(Exception e){failure("Start: "+e.getClass().getSimpleName(),t);}
    }
    private String mode(){return switch(activeMode){case FAST->"aktywny / ScanCallback";case BALANCED->"tło / PendingIntent BALANCED";default->"tło / PendingIntent LOW_POWER";};}
    private void stopRadio(){
        epoch++; scanning=false;
        try{
            if(scanner!=null && pending!=null)scanner.stopScan(pending);
            if(scanner!=null && callback!=null)scanner.stopScan(callback);
        }catch(Exception e){log("stopScan: "+e.getClass().getSimpleName());}
        if(pending!=null)pending.cancel();
        if(token!=null)Config.prefs(this).edit().remove("radio_token_v14").apply();
        token=null; scanner=null; pending=null; callback=null;
    }
    private void failure(String why,long t){
        stopRadio(); presence.unavailable(); error=why;
        nextAttempt=t+backoff; backoff=Math.min(120000,backoff*2);
        log("BŁĄD "+why+"; bez BEACON_LOST; ponowienie za "+(nextAttempt-t)/1000+"s");
    }
    private boolean restart(long t,boolean verify,String reason){
        if(!gate.allow(t))return false;
        log("RESTART "+reason); stopRadio(); verifyNext=verify;
        startRadio(t,verify); return true;
    }
    void deliver(Intent i){
        if(!scanning||token==null||i.getData()==null||!token.equals(i.getData().getLastPathSegment()))return;
        int code=i.getIntExtra(BluetoothLeScanner.EXTRA_ERROR_CODE,0);
        if(code!=0){failure("PendingIntent kod "+code,now());return;}
        ArrayList<ScanResult> results=i.getParcelableArrayListExtra(BluetoothLeScanner.EXTRA_LIST_SCAN_RESULT,ScanResult.class);
        if(results!=null){results.sort(Comparator.comparingLong(ScanResult::getTimestampNanos));results.forEach(this::accept);}
    }
    private void accept(ScanResult result){
        raw++; long t=now(), at=result.getTimestampNanos()/1_000_000;
        maxDelay=Math.max(maxDelay,t-at);
        if(at<started||at>t||t-at>Math.min(exit,30_000)){stale++;return;}
        ScanRecord rec=result.getScanRecord();
        byte[] b=rec==null?null:rec.getManufacturerSpecificData(0x004c);
        if(b==null||b.length<23||b[0]!=2||b[1]!=21)return;
        ByteBuffer bb=ByteBuffer.wrap(b,2,20);
        UUID id=new UUID(bb.getLong(),bb.getLong());
        String key=id+"|"+Short.toUnsignedInt(bb.getShort())+"|"+Short.toUnsignedInt(bb.getShort());
        long wall=System.currentTimeMillis()-(t-at);
        lastRadio=Math.max(lastRadio,at); backoff=15000;
        if(t<discoverUntil)discovered.put(key,new Device(key,result.getRssi(),wall));
        if(key.equals(selected)){
            selectedCount++;
            presence.selected(at,signalGap());
            if(presence.selectedAt==at){rssi=result.getRssi();lastWall=wall;}
        }else{otherCount++;presence.other(at);}
    }
    private long signalGap(){return activeMode==ScanPolicy.Mode.FAST?15_000:30_000;}
    private final Runnable tick=new Runnable(){@Override public void run(){
        long t=now();
        if(!wantsRadio(t)){stopSelf();return;}
        boolean idle=power.isDeviceIdleMode();
        boolean interactive=power.isInteractive();
        if(screenKnown && interactive && !previouslyInteractive){boostUntil=t+45_000;wakeRefresh=true;}
        if(idleKnown && previouslyIdle && !idle){boostUntil=t+45_000;wakeRefresh=true;}
        if(!screenKnown||previouslyInteractive!=interactive){screenKnown=true;previouslyInteractive=interactive;log("EKRAN "+(interactive?"włączony":"wygaszony"));}
        if(!idleKnown||previouslyIdle!=idle){idleKnown=true;previouslyIdle=idle;log("DOZE="+idle+" ekran="+interactive);}
        Config.WifiReading reading=Config.wifiReading(MonitorService.this);
        Presence.Wifi w=reading.state();
        if(w!=wifi||!reading.detail().equals(wifiDetail)){wifi=w;wifiDetail=reading.detail();log("WIFI "+w+"; "+wifiDetail);}
        presence.wifi(w,t);
        boolean away=presence.confirmed==Presence.State.ABSENT || (presence.confirmed==Presence.State.UNKNOWN && wifi!=Presence.Wifi.HOME);
        ScanPolicy.Mode wanted=ScanPolicy.mode(idle,interactive,activityVisible,Config.prefs(MonitorService.this).getBoolean("low_latency_scan_enabled",true),t<discoverUntil,away,t<boostUntil);
        if(wanted!=desiredMode){desiredMode=wanted;requestedModeAt=t;}
        if(idle)wakeRefresh=false;
        if(scanning){
            try{if(radio()==null)failure("Utracono dostęp do skanera",t);}
            catch(Exception e){failure("Radio: "+e.getClass().getSimpleName(),t);}
        }
        if(!scanning && t>=nextAttempt){startRadio(t,verifyNext);if(scanning)wakeRefresh=false;}
        if(scanning && wakeRefresh && !idle){
            // A wake refresh also switches mode, if needed. ScanGate limits repeated starts.
            if(restart(t,presence.rescueRequested,"wybudzenie telefonu")){wakeRefresh=false;lastRetry=t;}
        }else if(scanning && activeMode!=desiredMode && (t-requestedModeAt>=8_000 || idle)){
            if(restart(t,presence.rescueRequested,"zmiana trybu"))lastRetry=t;
        }
        if(scanning && selected!=null && requested()){
            if(!idle && presence.shouldVerify(t,exit)){
                if(restart(t,true,"brak wybranego beacona")){lastRetry=t;}
            }else if(t-lastRadio>=40_000 && t-lastRetry>=ScanPolicy.retry(idle,wifi==Presence.Wifi.HOME,away) && t-started>=ScanPolicy.retry(idle,wifi==Presence.Wifi.HOME,away)){
                if(restart(t,presence.confirmed!=Presence.State.ABSENT,"cisza radia"))lastRetry=t;
            }
            Presence.State next=presence.evaluate(t,enter,exit,signalGap(),wifi,!idle&&!wakeRefresh);
            if(next!=null)transition(next);
        }
        if(t-lastSummary>=30_000){
            lastSummary=t;
            log("DIAG skan="+scanning+" tryb="+mode()+" ekran="+power.isInteractive()+" Doze="+idle+
                " raw="+raw+" wybrany="+selectedCount+" inne="+otherCount+" odrzucone="+stale+
                " opóźnienieMax="+maxDelay+"ms wiek="+(presence.selectedAt<0?"–":(t-presence.selectedAt)/1000)+"s"+
                " stan="+presence.confirmed+" weryfikacja="+presence.rescueRequested+" wifi="+wifi+" błąd="+error);
            raw=selectedCount=otherCount=stale=0;maxDelay=0;
        }
        String status=error.isEmpty()?presence.status(t,signalGap()):"ERROR";
        String detail=switch(status){
            case "PRESENT"->"Potwierdzony sygnał nadajnika";
            case "ABSENT"->"Utrata potwierdzona dodatkową obserwacją";
            case "VERIFY"->wifi==Presence.Wifi.HOME?"Domowe Wi-Fi aktywne – nie wysyłam utraty": idle?"Tryb uśpienia – brak pewnego potwierdzenia wyjścia":"Sprawdzam brak sygnału – wymagane działające radio BLE";
            case "ERROR"->error;
            default->"Oczekiwanie na świeży sygnał";
        };
        List<Device> list=new ArrayList<>(discovered.values());
        list.sort(Comparator.comparingInt(Device::rssi).reversed());
        view=new View(status,detail,rssi,lastWall,scanning?mode():"–",scanning,wifi,List.copyOf(list));
        h.postDelayed(this,1000);
    }};
    private void transition(Presence.State next){
        String action=next==Presence.State.PRESENT?"BEACON_VISIBLE":"BEACON_LOST";
        log("STAN "+action+" wifi="+wifi+" RSSI="+rssi+" powód="+presence.decision);
        Intent event=new Intent(action);
        event.putExtra("source","BLEBeaconDetector").putExtra("timestamp",System.currentTimeMillis());
        sendBroadcast(event);
        if(Config.prefs(this).getBoolean("notifications_enabled",false)){
            getSystemService(NotificationManager.class).notify(15,new Notification.Builder(this,"events_v14")
                .setContentTitle(next==Presence.State.PRESENT?"Beacon w zasięgu":"Beacon poza zasięgiem")
                .setSmallIcon(R.drawable.beacon_status).setAutoCancel(true).build());
        }
    }
    @Override public void onDestroy(){
        h.removeCallbacksAndMessages(null);stopRadio();
        if(lock!=null&&lock.isHeld())lock.release();
        if(active==this){active=null;view=new View("STOP","Monitorowanie zatrzymane",0,0,"–",false,Presence.Wifi.UNCONFIGURED,List.of());}
        log("STOP");super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent){return null;}
}
