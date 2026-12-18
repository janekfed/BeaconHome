package pl.janekfed.beacondetector;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.wifi.WifiManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.location.LocationManager;
import android.Manifest;
import android.content.pm.PackageManager;
final class Config {
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("beacon_prefs", Context.MODE_PRIVATE); }
    static String key(Context c) {
        var p=prefs(c); String uuid=p.getString("selected_uuid",null);
        int major=p.getInt("selected_major",-1), minor=p.getInt("selected_minor",-1);
        return uuid==null || major<0 || minor<0 ? null : uuid+"|"+major+"|"+minor;
    }
    static boolean permitted(Context c) {
        return c.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)==PackageManager.PERMISSION_GRANTED
            && c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED;
    }
    static boolean location(Context c) {
        return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
            && c.getSystemService(LocationManager.class).isLocationEnabled();
    }
    @SuppressWarnings("deprecation") static String ssid(Context c) {
        try {
            if (!location(c)) return null;
            WifiManager w=c.getApplicationContext().getSystemService(WifiManager.class);
            if (!w.isWifiEnabled()) return null;
            String s=w.getConnectionInfo().getSSID();
            if(s==null || s.equals("<unknown ssid>") || s.isBlank()) return null;
            return s.length()>1 && s.startsWith("\"") && s.endsWith("\"") ? s.substring(1,s.length()-1) : s;
        } catch(Exception e) { return null; }
    }
    @SuppressWarnings("deprecation") static Presence.Wifi wifi(Context c) {
        String home=prefs(c).getString("home_ssid","");
        if(home.isEmpty()) return Presence.Wifi.UNCONFIGURED;
        try {
            if(!location(c)) return Presence.Wifi.UNKNOWN;
            WifiManager w=c.getApplicationContext().getSystemService(WifiManager.class);
            if(!w.isWifiEnabled()) return Presence.Wifi.UNKNOWN;
            NetworkInfo info=c.getSystemService(ConnectivityManager.class).getNetworkInfo(ConnectivityManager.TYPE_WIFI);
            if(info==null) return Presence.Wifi.UNKNOWN;
            if(!info.isConnected()) return Presence.Wifi.AWAY;
            String ssid=ssid(c);
            if(ssid==null) return Presence.Wifi.UNKNOWN;
            return ssid.equals(home) ? Presence.Wifi.HOME : Presence.Wifi.AWAY;
        } catch(Exception e) { return Presence.Wifi.UNKNOWN; }
    }
}
