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
    record WifiReading(Presence.Wifi state,String detail) {}
    static java.util.Set<String> homeNetworks(String input) {
        java.util.Set<String> result=new java.util.LinkedHashSet<>();
        for(String item:input.split("[,;]")) {String name=item.trim();if(!name.isEmpty())result.add(name);}
        return result;
    }
    static Presence.Wifi wifi(Context c) { return wifiReading(c).state(); }
    @SuppressWarnings("deprecation") static WifiReading wifiReading(Context c) {
        var homes=homeNetworks(prefs(c).getString("home_ssid",""));
        if(homes.isEmpty()) return new WifiReading(Presence.Wifi.UNCONFIGURED,"no SSID");
        try {
            if(!location(c)) return new WifiReading(Presence.Wifi.UNKNOWN,"location unavailable");
            WifiManager w=c.getApplicationContext().getSystemService(WifiManager.class);
            if(!w.isWifiEnabled()) return new WifiReading(Presence.Wifi.UNKNOWN,"Wi-Fi off");
            // Association to an access point, not validation of internet access.
            String ssid=ssid(c);
            if(ssid!=null) return new WifiReading(homes.contains(ssid)?Presence.Wifi.HOME:Presence.Wifi.AWAY,"SSID="+ssid);
            NetworkInfo info=c.getSystemService(ConnectivityManager.class).getNetworkInfo(ConnectivityManager.TYPE_WIFI);
            if(info==null || info.isConnected()) return new WifiReading(Presence.Wifi.UNKNOWN,"SSID unavailable");
            return new WifiReading(Presence.Wifi.AWAY,"not connected to a Wi-Fi access point");
        } catch(Exception e) { return new WifiReading(Presence.Wifi.UNKNOWN,e.getClass().getSimpleName()); }
    }
}
