package pl.janekfed.beacondetector;
public final class PresenceTest {
    private static int assertions;
    static void eq(Object expected,Object actual,String why){
        assertions++;
        if(!java.util.Objects.equals(expected,actual))throw new AssertionError(why+" expected="+expected+" actual="+actual);
    }
    static Presence model(){
        Presence p=new Presence();p.reset(0);p.started(0,false);p.selected(1000,15000);
        eq(Presence.State.PRESENT,p.evaluate(2000,1000,60000,15000,Presence.Wifi.HOME),"initial presence");
        return p;
    }
    static Presence.State tick(Presence p,long now,Presence.Wifi wifi){
        p.wifi(wifi,now);return p.evaluate(now,1000,60000,15000,wifi);
    }
    public static void main(String[] args){
        // Reproduces repeated silence + delayed recovery in v1.3 overnight logs.
        Presence p=model();
        eq(true,p.shouldVerify(31000,60000),"restart before expiry");
        p.started(31000,true);
        eq(null,tick(p,61000,Presence.Wifi.HOME),"no false departure on 60s timeout");
        p.selected(69000,15000);
        eq(null,tick(p,70000,Presence.Wifi.HOME),"no duplicate arrival");
        for(int i=1;i<=30;i++){
            long t=70000+i*120000L;
            eq(true,p.shouldVerify(t,60000),"retry");
            p.started(t,true);p.other(t+29000);
            eq(null,tick(p,t+30000,Presence.Wifi.HOME),"wifi veto even with other beacon");
            p.selected(t+35000,15000);
            eq(null,tick(p,t+36000,Presence.Wifi.HOME),"restore without event");
        }
        p=model();p.wifi(Presence.Wifi.AWAY,31000);p.started(31000,true);
        eq(null,tick(p,60000,Presence.Wifi.AWAY),"exit cannot be premature");
        eq(null,tick(p,61000,Presence.Wifi.AWAY),"WiFi loss and silence cannot announce departure");
        p.other(61000);
        eq(Presence.State.ABSENT,tick(p,61001,Presence.Wifi.AWAY),"true exit with WiFi and radio corroboration");
        eq(null,tick(p,62000,Presence.Wifi.AWAY),"no duplicate exit");
        p.selected(63000,15000);
        eq(Presence.State.PRESENT,tick(p,64000,Presence.Wifi.UNKNOWN),"return despite WiFi disabled");
        p=model();p.started(31000,true);
        eq(null,tick(p,61000,Presence.Wifi.UNCONFIGURED),"silence is not proof");
        p.other(62000);
        eq(Presence.State.ABSENT,tick(p,62001,Presence.Wifi.UNCONFIGURED),"other beacon corroborates");
        p=model();p.started(31000,true);
        eq(null,tick(p,61000,Presence.Wifi.UNKNOWN),"missing configured WiFi status not proof");
        p.other(62000);
        eq(null,tick(p,62001,Presence.Wifi.UNKNOWN),"unknown WiFi remains conservative");
        p=model();p.started(31000,true);p.unavailable();
        eq(null,tick(p,500000,Presence.Wifi.AWAY),"known scan error");
        p.started(500000,false);
        eq(null,tick(p,500001,Presence.Wifi.AWAY),"fresh verification required after error");
        p.started(500001,true);
        eq(null,tick(p,530000,Presence.Wifi.AWAY),"30 seconds verification required");
        p.other(530001);
        eq(Presence.State.ABSENT,tick(p,530001,Presence.Wifi.AWAY),"recovered true exit");
        p=model();p.reset(100000);p.started(100000,false);p.selected(99999,15000);
        eq(Presence.NONE,p.selectedAt,"stale identity sample rejected");
        p=model();p.started(31000,true);p.wifi(Presence.Wifi.AWAY,31000);p.other(61000);
        eq(null,p.evaluate(61000,1000,60000,15000,Presence.Wifi.AWAY,false),"Doze veto even with radio and WiFi corroboration");
        eq(Presence.State.PRESENT,p.confirmed,"Doze preserves confirmed presence");
        p.started(62000,true);
        eq(null,tick(p,92000,Presence.Wifi.AWAY),"wake restart needs fresh radio evidence");
        p.other(92000);
        eq(Presence.State.ABSENT,tick(p,92001,Presence.Wifi.AWAY),"wake verification completed");
        eq(ScanPolicy.Mode.FAST,ScanPolicy.mode(false,true,false,false,false,true,false),"away screen on even without activity");
        eq(ScanPolicy.Mode.BALANCED,ScanPolicy.mode(false,false,false,false,false,true,false),"away screen off");
        eq(ScanPolicy.Mode.LOW,ScanPolicy.mode(true,false,false,true,false,true,true),"Doze power");
        eq(ScanPolicy.Mode.FAST,ScanPolicy.mode(false,true,false,false,false,false,true),"screen wake boost");
        eq(ScanPolicy.Mode.BALANCED,ScanPolicy.mode(false,false,false,false,false,false,true),"Doze exit boost");
        eq(ScanPolicy.Mode.LOW,ScanPolicy.mode(false,false,false,true,false,false,false),"home normal");
        eq(600000L,ScanPolicy.retry(true,true,false),"home Doze restart less frequent");
        eq(45000L,ScanPolicy.retry(false,false,true),"away retry");
        ScanGate g=new ScanGate();eq(true,g.allow(0),"first");g.record(0);
        eq(false,g.allow(7999),"minimum restart spacing");eq(true,g.allow(8000),"8 s");g.record(8000);
        g.record(16000);g.record(24000);eq(false,g.allow(29999),"four in window");eq(true,g.allow(32000),"future slot");
        System.out.println("PASS: "+assertions+" assertions");
    }
}
