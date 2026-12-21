package pl.janekfed.beacondetector;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.provider.MediaStore;
import java.io.*;
import java.nio.charset.StandardCharsets;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.util.*;

public final class HomeActivity extends Activity {
    private static final int BG=0xff101719, PANEL=0xff1a282b, INK=0xffe6f4f2, MUTED=0xff9cb6b8,
        ACCENT=0xff71e2d0, AMBER=0xffffc875, RED=0xffff9a99;
    private LinearLayout root, results, discoveryPanel;
    private TextView status, detail, name, signal, mode, wifi, saved, selectedInfo, discoverLabel;
    private EditText enter,exit,home,nameDraft;
    private Switch fast,events;
    private Button start,stop,save;
    private final Handler h=new Handler(Looper.getMainLooper());
    private boolean ready, showDiscovery, active;
    private String lastList="";
    private long discoveryEnd;
    private final Runnable ticker=new Runnable(){@Override public void run(){if(active){refresh();h.postDelayed(this,1000);}}};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        build();
        if(Config.key(this)!=null && Config.prefs(this).getBoolean("monitor_enabled",true) && Config.permitted(this)) launch(null);
    }
    private int dp(float d){return (int)(d*getResources().getDisplayMetrics().density+.5f);}
    private GradientDrawable shape(int color,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;
    }
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void pad(View v,int n){v.setPadding(dp(n),dp(n),dp(n),dp(n));}
    private void gap(LinearLayout parent,int n){View v=new View(this);parent.addView(v,new LinearLayout.LayoutParams(1,dp(n)));}
    private TextView text(String value,int sp,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);t.setIncludeFontPadding(true);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private void line(LinearLayout l,String s,int sp,int c,boolean b){l.addView(text(s,sp,c,b));}
    private Button button(String label, boolean primary,Runnable action){
        Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextSize(15);
        b.setTextColor(primary?BG:ACCENT);b.setBackground(shape(primary?ACCENT:0xff263a3e,12));
        b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setPadding(dp(12),dp(10),dp(12),dp(10));
        b.setOnClickListener(v->action.run());return b;
    }
    private void full(LinearLayout parent,Button b){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(8);parent.addView(b,lp);
    }
    private void pair(LinearLayout parent,Button a,Button b){
        LinearLayout r=row();LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMarginEnd(dp(8));
        r.addView(a,p);r.addView(b,new LinearLayout.LayoutParams(0,-2,1));parent.addView(r);
    }
    private LinearLayout panel(LinearLayout p){
        LinearLayout l=column();pad(l,16);l.setBackground(shape(PANEL,18));p.addView(l,new LinearLayout.LayoutParams(-1,-2));return l;
    }
    private EditText field(LinearLayout l,String label,String val,boolean number){
        TextView t=text(label,13,MUTED,true);l.addView(t);
        EditText e=new EditText(this);e.setSingleLine(true);e.setTextColor(INK);e.setHintTextColor(MUTED);
        e.setTextSize(17);e.setSelectAllOnFocus(number);
        e.setInputType(number?android.text.InputType.TYPE_CLASS_NUMBER:android.text.InputType.TYPE_CLASS_TEXT);
        e.setBackground(shape(0xff102024,10));e.setPadding(dp(12),dp(10),dp(12),dp(10));e.setText(val);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(4);lp.bottomMargin=dp(12);l.addView(e,lp);
        e.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int count,int after){}
            public void onTextChanged(CharSequence s,int st,int before,int count){dirty();}
            public void afterTextChanged(Editable s){}
        });return e;
    }
    private Switch toggle(LinearLayout l,String label,boolean checked){
        Switch sw=new Switch(this);sw.setText(label);sw.setTextColor(INK);sw.setTextSize(15);sw.setChecked(checked);
        sw.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{ACCENT,MUTED}));
        sw.setMinHeight(dp(48));sw.setOnCheckedChangeListener((b,c)->dirty());l.addView(sw,new LinearLayout.LayoutParams(-1,-2));return sw;
    }
    private void dirty(){if(ready){saved.setText("Unsaved changes");saved.setTextColor(AMBER);save.setEnabled(true);}}
    private void build(){
        var p=Config.prefs(this);
        root=column();root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            var b=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            var k=insets.getInsets(WindowInsets.Type.ime());
            v.setPadding(b.left+dp(16),b.top+dp(10),b.right+dp(16),Math.max(b.bottom,k.bottom)+dp(10));return insets;
        });
        setContentView(root);
        LinearLayout heading=row();
        ImageView mark=new ImageView(this);mark.setImageResource(R.drawable.beacon_icon);
        heading.addView(mark,new LinearLayout.LayoutParams(dp(42),dp(42)));
        LinearLayout titles=column();titles.setPadding(dp(10),0,0,0);
        line(titles,"BeaconHome",24,INK,true);line(titles,"Presence monitor • 1.6",12,MUTED,false);
        heading.addView(titles,new LinearLayout.LayoutParams(0,-2,1));root.addView(heading);gap(root,12);
        // Presence is the first card and stays above the settings on reopening.
        LinearLayout top=panel(root);
        name=text("Selected beacon",14,MUTED,true);top.addView(name);
        status=text("WAITING",26,ACCENT,true);top.addView(status);
        detail=text("",14,INK,false);top.addView(detail);
        gap(top,6);signal=text("RSSI —  •  last signal —",13,MUTED,false);top.addView(signal);
        mode=text("Scanning —",12,MUTED,false);top.addView(mode);
        wifi=text("Wi-Fi —",12,MUTED,false);top.addView(wifi);
        gap(root,10);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=column();scroll.addView(body);
        start=button("Start",true,()->{if(!permissions()){askPermissions();return;}
            if(Config.key(this)==null){discover();return;}
            Config.prefs(this).edit().putBoolean("monitor_enabled",true).apply();launch(null);refresh();});
        stop=button("Stop",false,()->{Config.prefs(this).edit().putBoolean("monitor_enabled",false).apply();
            stopService(new Intent(this,MonitorService.class));showDiscovery=false;discoveryPanel.setVisibility(View.GONE);refresh();});
        pair(body,start,stop);gap(body,12);
        LinearLayout device=panel(body);
        line(device,"Beacon",17,INK,true);
        selectedInfo=text("",12,MUTED,false);device.addView(selectedInfo);
        full(device,button("Find / change beacon",false,this::discover));
        discoveryPanel=column();device.addView(discoveryPanel);discoveryPanel.setVisibility(View.GONE);
        discoverLabel=text("",13,MUTED,false);discoveryPanel.addView(discoverLabel);
        results=column();discoveryPanel.addView(results);
        full(discoveryPanel,button("Hide results",false,()->{showDiscovery=false;discoveryPanel.setVisibility(View.GONE);}));
        gap(body,12);
        LinearLayout settings=panel(body);
        line(settings,"Detection settings",17,INK,true);gap(settings,12);
        nameDraft=field(settings,"Beacon name",p.getString("beacon_label","Home beacon"),false);
        enter=field(settings,"Presence confirmation (s)",Long.toString(Math.max(1,p.getLong("enter_tolerance_ms",1000)/1000)),true);
        exit=field(settings,"Loss confirmation (s)",Long.toString(Math.max(10,p.getLong("exit_tolerance_ms",60000)/1000)),true);
        line(settings,"Loss also requires a fresh scan and independent confirmation.",13,MUTED,false);
        fast=toggle(settings,"Fast scanning while app is open",p.getBoolean("low_latency_scan_enabled",true));
        events=toggle(settings,"Presence change notifications",p.getBoolean("notifications_enabled",false));
        gap(settings,10);
        line(settings,"Wi-Fi safeguard",17,INK,true);
        line(settings,"While connected to any home network, missing BLE signals will not turn off automation. Loss also requires a fresh packet from another iBeacon; no loss event is sent during Doze.",13,MUTED,false);
        gap(settings,8);
        home=field(settings,"Home Wi-Fi networks (comma-separated SSIDs)",p.getString("home_ssid",""),false);
        home.setHint("e.g. Home, Home_2G");
        full(settings,button("Add current Wi-Fi network",false,()->{
            String ssid=Config.ssid(this);if(ssid!=null){var names=Config.homeNetworks(home.getText().toString());names.add(ssid);home.setText(String.join(", ",names));}else toast("Cannot read the network name. Enter it manually or check location settings.");
        }));
        saved=text("Settings saved",13,ACCENT,true);gap(settings,8);settings.addView(saved);
        save=button("Save settings",true,this::save);full(settings,save);
        gap(body,12);
        LinearLayout tools=panel(body);line(tools,"Diagnostics and permissions",17,INK,true);
        full(tools,button("Diagnostic log",false,this::journal));
        full(tools,button("App permissions",false,()->{
            if(!permissions())askPermissions();else openSettings();
        }));
        full(tools,button("Battery optimization",false,()->{
            try{startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,Uri.parse("package:"+getPackageName())));}
            catch(Exception e){openSettings();}
        }));
        full(tools,button("Xiaomi autostart",false,()->{
            try{startActivity(new Intent().setClassName("com.miui.securitycenter","com.miui.permcenter.autostart.AutoStartManagementActivity"));}
            catch(Exception e){openSettings();}
        }));
        line(tools,"HyperOS: enable autostart, set battery usage to No restrictions, and allow location at all times. Event notifications are optional.",13,MUTED,false);
        gap(body,8);ready=true;refresh();
    }
    private void save(){
        try{
            long a=Long.parseLong(enter.getText().toString()),b=Long.parseLong(exit.getText().toString());
            if(a<1||a>300||b<10||b>3600){toast("Presence: 1–300 s; loss: 10–3600 s.");return;}
            String label=nameDraft.getText().toString().trim();if(label.isEmpty())label="Home beacon";
            boolean ok=Config.prefs(this).edit().putLong("enter_tolerance_ms",a*1000).putLong("exit_tolerance_ms",b*1000)
                .putString("beacon_label",label).putString("home_ssid",home.getText().toString().trim())
                .putBoolean("low_latency_scan_enabled",fast.isChecked()).putBoolean("notifications_enabled",events.isChecked()).commit();
            if(!ok){saved.setText("Save failed – try again");saved.setTextColor(RED);return;}
            saved.setText("Saved ✓");saved.setTextColor(ACCENT);
            if(MonitorService.active!=null)launch(null);
            ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);root.clearFocus();
            toast("Settings saved");refresh();
        }catch(NumberFormatException e){toast("Enter a valid number of seconds.");}
    }
    private boolean permissions(){return Config.permitted(this)&&Config.location(this);}
    private void askPermissions(){
        requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.POST_NOTIFICATIONS},101);
    }
    @Override public void onRequestPermissionsResult(int code,String[] perms,int[] results){
        super.onRequestPermissionsResult(code,perms,results);
        if(code==101 && permissions()){
            if(checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION)!=PackageManager.PERMISSION_GRANTED)
                new AlertDialog.Builder(this).setTitle("Background monitoring")
                    .setMessage("In location permissions, select “Allow all the time” to detect the beacon even when the screen is off.")
                    .setPositiveButton("Settings",(d,w)->openSettings()).setNegativeButton("Later",null).show();
            else toast("Permissions granted. Start monitoring.");
        }else if(code==101)toast("Check Bluetooth and precise location in Settings.");
    }
    private void launch(String action){
        if(!Config.permitted(this))return;
        try{Intent i=new Intent(this,MonitorService.class);if(action!=null)i.setAction(action);startForegroundService(i);}
        catch(Exception e){toast("Cannot start service: "+e.getClass().getSimpleName());}
    }
    private void openSettings(){startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
    private void discover(){
        if(!permissions()){askPermissions();return;}
        showDiscovery=true;lastList="";results.removeAllViews();discoveryPanel.setVisibility(View.VISIBLE);
        discoveryEnd=SystemClock.elapsedRealtime()+45000;launch("DISCOVER");
    }
    private void select(String key){
        String[] parts=key.split("\\|");if(parts.length!=3)return;
        boolean ok=Config.prefs(this).edit().putString("selected_uuid",parts[0]).putInt("selected_major",Integer.parseInt(parts[1]))
            .putInt("selected_minor",Integer.parseInt(parts[2])).putBoolean("monitor_enabled",true).commit();
        if(ok){showDiscovery=false;discoveryPanel.setVisibility(View.GONE);launch(null);toast("Beacon selection saved");refresh();}
        else toast("Could not save beacon selection.");
    }
    private void refresh(){
        var v=MonitorService.view;String key=Config.key(this);boolean running=MonitorService.active!=null;
        name.setText(key==null?"No beacon selected":Config.prefs(this).getString("beacon_label","Home beacon"));
        String s=!running?"STOP":key==null?"WAITING":v.status();
        status.setText(switch(s){case "PRESENT"->"IN RANGE";case "ABSENT"->"OUT OF RANGE";case "VERIFY"->"VERIFYING";case "ERROR"->"SCAN ERROR";case "STOP"->"STOPPED";default->"WAITING";});
        status.setTextColor(s.equals("PRESENT")?ACCENT:s.equals("ABSENT")||s.equals("ERROR")?RED:AMBER);
        detail.setText(!running?"Monitoring stopped":key==null?"Select a beacon from the list":v.detail());
        signal.setText(v.seen()==0?"RSSI —  •  last signal —":"RSSI "+v.rssi()+" dBm  •  "+new java.text.SimpleDateFormat("HH:mm:ss",Locale.ROOT).format(new Date(v.seen())));
        mode.setText("Scanning: "+v.mode());
        Presence.Wifi w=running?v.wifi():Config.wifi(this);
        wifi.setText("Wi-Fi: "+switch(w){case HOME->"home network connected";case AWAY->"not on home network";case UNKNOWN->"status unknown";default->"not configured";});
        selectedInfo.setText(key==null?"No selection":key.replace("|","  /  "));
        start.setEnabled(!running||key==null);stop.setEnabled(running);
        if(showDiscovery){
            long seconds=Math.max(0,(discoveryEnd-SystemClock.elapsedRealtime())/1000);
            discoverLabel.setText(seconds>0?"Scanning: "+seconds+" s":"Scan complete. You can search again.");
            StringBuilder sb=new StringBuilder();for(var d:v.devices())sb.append(d.key()).append(';');
            if(!sb.toString().equals(lastList)){
                lastList=sb.toString();results.removeAllViews();
                for(var d:v.devices()){
                    if(d.key().equals(key))continue;
                    TextView id=text(d.key().replace("|"," / ")+"  •  "+d.rssi()+" dBm",12,MUTED,false);results.addView(id);
                    full(results,button("Select this beacon",false,()->select(d.key())));
                }
            }
        }
    }
    private static final int EXPORT_JOURNAL=102;
    private static String journalFilename(){
        return "BeaconHome_"+new java.text.SimpleDateFormat("yyyy-MM-dd_HH-mm-ss-SSS",Locale.ROOT).format(new Date())+".txt";
    }
    private void refreshJournal(TextView t){
        t.setText(Journal.recent(this,false,26000));
    }
    private void journal(){
        LinearLayout body=column();pad(body,12);
        TextView feedback=text("History: up to 7 days / 10 MB. TXT export includes all retained history.",13,MUTED,false);
        body.addView(feedback);
        ScrollView sc=new ScrollView(this);
        TextView t=text("",12,INK,false);pad(t,8);t.setTypeface(Typeface.MONOSPACE);t.setTextIsSelectable(true);
        sc.setBackground(shape(0xff102024,10));sc.addView(t);
        int previewHeight=Math.min(dp(240),getResources().getDisplayMetrics().heightPixels/4);
        body.addView(sc,new LinearLayout.LayoutParams(-1,previewHeight));refreshJournal(t);
        full(body,button("Save TXT to Downloads",true,()->exportJournal(feedback,false)));
        full(body,button("Save events as TXT",false,()->exportJournal(feedback,true)));
        full(body,button("Copy recent entries",false,()->{
            try{
                android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                if(cm==null)throw new IllegalStateException("Clipboard unavailable");
                cm.setPrimaryClip(ClipData.newPlainText("BeaconHome – log",Journal.recent(this,false,180000)));
                feedback.setTextColor(ACCENT);feedback.setText("Recent entries copied ✓");toast("Log copied");
            }catch(Exception e){feedback.setTextColor(RED);feedback.setText("Could not copy. Save a TXT file instead.");}
        }));
        full(body,button("Save to another location",false,this::chooseJournalFile));
        gap(body,8);
        pair(body,button("Refresh",false,()->{refreshJournal(t);feedback.setTextColor(MUTED);feedback.setText("Preview refreshed.");}),
            button("Clear",false,()->new AlertDialog.Builder(this).setTitle("Clear log?")
                .setMessage("Existing entries will be removed from the app. Exported TXT files and settings will remain unchanged.")
                .setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,w)->{
                    boolean ok=Journal.clear(this);refreshJournal(t);feedback.setTextColor(ok?ACCENT:RED);
                    feedback.setText(ok?"Log cleared ✓":"Could not clear the log.");
                }).show()));
        ScrollView outer=new ScrollView(this);outer.addView(body);
        new AlertDialog.Builder(this).setTitle("Diagnostic log").setView(outer)
            .setNegativeButton("Close",null).show();
    }
    private void writeJournal(Uri uri,boolean eventsOnly) throws IOException {
        try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
            if(out==null)throw new IOException("Cannot open file");
            Journal.export(this,out,eventsOnly);
        }
    }
    private void exportJournal(TextView feedback,boolean eventsOnly){
        Uri uri=null;
        String filename=eventsOnly?journalFilename().replace("BeaconHome_","BeaconHome_events_"):journalFilename();
        try{
            ContentValues values=new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME,filename);
            values.put(MediaStore.Downloads.MIME_TYPE,"text/plain");
            values.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/BeaconHome");
            values.put(MediaStore.Downloads.IS_PENDING,1);
            uri=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
            if(uri==null)throw new IOException("File was not created");
            writeJournal(uri,eventsOnly);
            ContentValues published=new ContentValues();published.put(MediaStore.Downloads.IS_PENDING,0);
            if(getContentResolver().update(uri,published,null,null)<1)throw new IOException("File was not published");
            feedback.setTextColor(ACCENT);feedback.setText("Saved ✓\nDownloads/BeaconHome/"+filename);
            toast("TXT log saved to Downloads/BeaconHome");
        }catch(Exception e){
            if(uri!=null)try{getContentResolver().delete(uri,null,null);}catch(Exception ignored){}
            feedback.setTextColor(RED);feedback.setText("Could not save to Downloads ("+e.getClass().getSimpleName()+"). Use “Save to another location” or “Copy recent entries”.");
        }
    }
    private void chooseJournalFile(){
        try{
            Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("text/plain").putExtra(Intent.EXTRA_TITLE,journalFilename());
            startActivityForResult(i,EXPORT_JOURNAL);
        }catch(Exception e){toast("Cannot open the file picker. Save to Downloads or use the clipboard.");}
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode==EXPORT_JOURNAL && resultCode==RESULT_OK && data!=null && data.getData()!=null){
            try{writeJournal(data.getData(),false);toast("TXT log saved");}
            catch(Exception e){toast("Could not save TXT log");}
        }
    }
    private void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    @Override protected void onResume(){super.onResume();active=true;MonitorService.activityVisible=true;h.removeCallbacks(ticker);h.post(ticker);}
    @Override protected void onPause(){active=false;MonitorService.activityVisible=false;h.removeCallbacks(ticker);super.onPause();}
}
