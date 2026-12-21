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
    private void dirty(){if(ready){saved.setText("Niezapisane zmiany");saved.setTextColor(AMBER);save.setEnabled(true);}}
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
        line(titles,"BeaconHome",24,INK,true);line(titles,"Monitor obecności • 1.6",12,MUTED,false);
        heading.addView(titles,new LinearLayout.LayoutParams(0,-2,1));root.addView(heading);gap(root,12);
        // Presence is the first card and stays above the settings on reopening.
        LinearLayout top=panel(root);
        name=text("Wybrany nadajnik",14,MUTED,true);top.addView(name);
        status=text("OCZEKIWANIE",26,ACCENT,true);top.addView(status);
        detail=text("",14,INK,false);top.addView(detail);
        gap(top,6);signal=text("RSSI —  •  ostatni sygnał —",13,MUTED,false);top.addView(signal);
        mode=text("Skanowanie —",12,MUTED,false);top.addView(mode);
        wifi=text("Wi-Fi —",12,MUTED,false);top.addView(wifi);
        gap(root,10);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=column();scroll.addView(body);
        start=button("Uruchom",true,()->{if(!permissions()){askPermissions();return;}
            if(Config.key(this)==null){discover();return;}
            Config.prefs(this).edit().putBoolean("monitor_enabled",true).apply();launch(null);refresh();});
        stop=button("Zatrzymaj",false,()->{Config.prefs(this).edit().putBoolean("monitor_enabled",false).apply();
            stopService(new Intent(this,MonitorService.class));showDiscovery=false;discoveryPanel.setVisibility(View.GONE);refresh();});
        pair(body,start,stop);gap(body,12);
        LinearLayout device=panel(body);
        line(device,"Nadajnik",17,INK,true);
        selectedInfo=text("",12,MUTED,false);device.addView(selectedInfo);
        full(device,button("Wyszukaj / zmień beacon",false,this::discover));
        discoveryPanel=column();device.addView(discoveryPanel);discoveryPanel.setVisibility(View.GONE);
        discoverLabel=text("",13,MUTED,false);discoveryPanel.addView(discoverLabel);
        results=column();discoveryPanel.addView(results);
        full(discoveryPanel,button("Ukryj wyniki",false,()->{showDiscovery=false;discoveryPanel.setVisibility(View.GONE);}));
        gap(body,12);
        LinearLayout settings=panel(body);
        line(settings,"Ustawienia detekcji",17,INK,true);gap(settings,12);
        nameDraft=field(settings,"Nazwa nadajnika",p.getString("beacon_label","Beacon domowy"),false);
        enter=field(settings,"Potwierdzenie obecności (s)",Long.toString(Math.max(1,p.getLong("enter_tolerance_ms",1000)/1000)),true);
        exit=field(settings,"Potwierdzenie utraty (s)",Long.toString(Math.max(10,p.getLong("exit_tolerance_ms",60000)/1000)),true);
        line(settings,"Utrata wymaga również ponownego skanowania i niezależnego potwierdzenia.",13,MUTED,false);
        fast=toggle(settings,"Szybkie skanowanie przy otwartej aplikacji",p.getBoolean("low_latency_scan_enabled",true));
        events=toggle(settings,"Powiadomienia o zmianie obecności",p.getBoolean("notifications_enabled",false));
        gap(settings,10);
        line(settings,"Zabezpieczenie Wi-Fi",17,INK,true);
        line(settings,"Gdy telefon jest połączony z którąkolwiek domową siecią, brak BLE nie wyłączy automatyki. Utrata wymaga też świeżego pakietu innego iBeacona; podczas Doze nie wysyłamy utraty.",13,MUTED,false);
        gap(settings,8);
        home=field(settings,"Domowe sieci Wi-Fi (SSID, oddziel przecinkiem)",p.getString("home_ssid",""),false);
        home.setHint("np. Dom, Dom_2G");
        full(settings,button("Dodaj aktualną sieć Wi-Fi",false,()->{
            String ssid=Config.ssid(this);if(ssid!=null){var names=Config.homeNetworks(home.getText().toString());names.add(ssid);home.setText(String.join(", ",names));}else toast("Nie można odczytać nazwy. Wpisz ją ręcznie lub sprawdź lokalizację.");
        }));
        saved=text("Ustawienia zapisane",13,ACCENT,true);gap(settings,8);settings.addView(saved);
        save=button("Zapisz ustawienia",true,this::save);full(settings,save);
        gap(body,12);
        LinearLayout tools=panel(body);line(tools,"Diagnostyka i uprawnienia",17,INK,true);
        full(tools,button("Dziennik diagnostyczny",false,this::journal));
        full(tools,button("Uprawnienia aplikacji",false,()->{
            if(!permissions())askPermissions();else openSettings();
        }));
        full(tools,button("Oszczędzanie energii",false,()->{
            try{startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,Uri.parse("package:"+getPackageName())));}
            catch(Exception e){openSettings();}
        }));
        full(tools,button("Autostart Xiaomi",false,()->{
            try{startActivity(new Intent().setClassName("com.miui.securitycenter","com.miui.permcenter.autostart.AutoStartManagementActivity"));}
            catch(Exception e){openSettings();}
        }));
        line(tools,"HyperOS: włącz autostart, ustaw baterię bez ograniczeń i przyznaj stałą lokalizację. Powiadomienia o zdarzeniach są opcjonalne.",13,MUTED,false);
        gap(body,8);ready=true;refresh();
    }
    private void save(){
        try{
            long a=Long.parseLong(enter.getText().toString()),b=Long.parseLong(exit.getText().toString());
            if(a<1||a>300||b<10||b>3600){toast("Obecność: 1–300 s; utrata: 10–3600 s.");return;}
            String label=nameDraft.getText().toString().trim();if(label.isEmpty())label="Beacon domowy";
            boolean ok=Config.prefs(this).edit().putLong("enter_tolerance_ms",a*1000).putLong("exit_tolerance_ms",b*1000)
                .putString("beacon_label",label).putString("home_ssid",home.getText().toString().trim())
                .putBoolean("low_latency_scan_enabled",fast.isChecked()).putBoolean("notifications_enabled",events.isChecked()).commit();
            if(!ok){saved.setText("Błąd zapisu – spróbuj ponownie");saved.setTextColor(RED);return;}
            saved.setText("Zapisano ✓");saved.setTextColor(ACCENT);
            if(MonitorService.active!=null)launch(null);
            ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);root.clearFocus();
            toast("Ustawienia zapisane");refresh();
        }catch(NumberFormatException e){toast("Wpisz poprawną liczbę sekund.");}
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
                new AlertDialog.Builder(this).setTitle("Monitorowanie w tle")
                    .setMessage("W uprawnieniach lokalizacji wybierz „Zawsze zezwalaj”, aby wykrywać beacon także przy zgaszonym ekranie.")
                    .setPositiveButton("Ustawienia",(d,w)->openSettings()).setNegativeButton("Później",null).show();
            else toast("Uprawnienia przyznane. Uruchom monitorowanie.");
        }else if(code==101)toast("Sprawdź Bluetooth i dokładną lokalizację w ustawieniach.");
    }
    private void launch(String action){
        if(!Config.permitted(this))return;
        try{Intent i=new Intent(this,MonitorService.class);if(action!=null)i.setAction(action);startForegroundService(i);}
        catch(Exception e){toast("Nie można uruchomić usługi: "+e.getClass().getSimpleName());}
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
        if(ok){showDiscovery=false;discoveryPanel.setVisibility(View.GONE);launch(null);toast("Zapisano wybór nadajnika");refresh();}
        else toast("Nie udało się zapisać wyboru.");
    }
    private void refresh(){
        var v=MonitorService.view;String key=Config.key(this);boolean running=MonitorService.active!=null;
        name.setText(key==null?"Nie wybrano nadajnika":Config.prefs(this).getString("beacon_label","Beacon domowy"));
        String s=!running?"STOP":key==null?"WAITING":v.status();
        status.setText(switch(s){case "PRESENT"->"W ZASIĘGU";case "ABSENT"->"POZA ZASIĘGIEM";case "VERIFY"->"WERYFIKACJA";case "ERROR"->"BŁĄD SKANOWANIA";case "STOP"->"ZATRZYMANO";default->"OCZEKIWANIE";});
        status.setTextColor(s.equals("PRESENT")?ACCENT:s.equals("ABSENT")||s.equals("ERROR")?RED:AMBER);
        detail.setText(!running?"Monitorowanie zatrzymane":key==null?"Wybierz beacon z listy":v.detail());
        signal.setText(v.seen()==0?"RSSI —  •  ostatni sygnał —":"RSSI "+v.rssi()+" dBm  •  "+new java.text.SimpleDateFormat("HH:mm:ss",Locale.ROOT).format(new Date(v.seen())));
        mode.setText("Skanowanie: "+v.mode());
        Presence.Wifi w=running?v.wifi():Config.wifi(this);
        wifi.setText("Wi-Fi: "+switch(w){case HOME->"domowa sieć połączona";case AWAY->"poza domową siecią";case UNKNOWN->"stan nieznany";default->"nie skonfigurowano";});
        selectedInfo.setText(key==null?"Brak wyboru":key.replace("|","  /  "));
        start.setEnabled(!running||key==null);stop.setEnabled(running);
        if(showDiscovery){
            long seconds=Math.max(0,(discoveryEnd-SystemClock.elapsedRealtime())/1000);
            discoverLabel.setText(seconds>0?"Skanowanie: "+seconds+" s":"Skanowanie zakończone. Możesz wyszukać ponownie.");
            StringBuilder sb=new StringBuilder();for(var d:v.devices())sb.append(d.key()).append(';');
            if(!sb.toString().equals(lastList)){
                lastList=sb.toString();results.removeAllViews();
                for(var d:v.devices()){
                    if(d.key().equals(key))continue;
                    TextView id=text(d.key().replace("|"," / ")+"  •  "+d.rssi()+" dBm",12,MUTED,false);results.addView(id);
                    full(results,button("Wybierz ten beacon",false,()->select(d.key())));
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
        TextView feedback=text("Historia: do 7 dni / 10 MB. Zapis TXT obejmuje całą zachowaną historię.",13,MUTED,false);
        body.addView(feedback);
        ScrollView sc=new ScrollView(this);
        TextView t=text("",12,INK,false);pad(t,8);t.setTypeface(Typeface.MONOSPACE);t.setTextIsSelectable(true);
        sc.setBackground(shape(0xff102024,10));sc.addView(t);
        int previewHeight=Math.min(dp(240),getResources().getDisplayMetrics().heightPixels/4);
        body.addView(sc,new LinearLayout.LayoutParams(-1,previewHeight));refreshJournal(t);
        full(body,button("Zapisz TXT w Pobranych",true,()->exportJournal(feedback,false)));
        full(body,button("Zapisz zdarzenia TXT",false,()->exportJournal(feedback,true)));
        full(body,button("Kopiuj ostatnie wpisy",false,()->{
            try{
                android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                if(cm==null)throw new IllegalStateException("Brak schowka");
                cm.setPrimaryClip(ClipData.newPlainText("BeaconHome – dziennik",Journal.recent(this,false,180000)));
                feedback.setTextColor(ACCENT);feedback.setText("Skopiowano ostatnie wpisy ✓");toast("Dziennik skopiowany");
            }catch(Exception e){feedback.setTextColor(RED);feedback.setText("Nie udało się skopiować. Zapisz plik TXT.");}
        }));
        full(body,button("Zapisz w innym miejscu",false,this::chooseJournalFile));
        gap(body,8);
        pair(body,button("Odśwież",false,()->{refreshJournal(t);feedback.setTextColor(MUTED);feedback.setText("Podgląd odświeżony.");}),
            button("Wyczyść",false,()->new AlertDialog.Builder(this).setTitle("Wyczyścić dziennik?")
                .setMessage("Dotychczasowe wpisy zostaną usunięte z aplikacji. Zapisane pliki TXT i ustawienia pozostaną bez zmian.")
                .setNegativeButton("Anuluj",null).setPositiveButton("Wyczyść",(d,w)->{
                    boolean ok=Journal.clear(this);refreshJournal(t);feedback.setTextColor(ok?ACCENT:RED);
                    feedback.setText(ok?"Dziennik wyczyszczony ✓":"Nie udało się wyczyścić dziennika.");
                }).show()));
        ScrollView outer=new ScrollView(this);outer.addView(body);
        new AlertDialog.Builder(this).setTitle("Dziennik diagnostyczny").setView(outer)
            .setNegativeButton("Zamknij",null).show();
    }
    private void writeJournal(Uri uri,boolean eventsOnly) throws IOException {
        try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
            if(out==null)throw new IOException("Nie można otworzyć pliku");
            Journal.export(this,out,eventsOnly);
        }
    }
    private void exportJournal(TextView feedback,boolean eventsOnly){
        Uri uri=null;
        String filename=eventsOnly?journalFilename().replace("BeaconHome_","BeaconHome_zdarzenia_"):journalFilename();
        try{
            ContentValues values=new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME,filename);
            values.put(MediaStore.Downloads.MIME_TYPE,"text/plain");
            values.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/BeaconHome");
            values.put(MediaStore.Downloads.IS_PENDING,1);
            uri=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
            if(uri==null)throw new IOException("Nie utworzono pliku");
            writeJournal(uri,eventsOnly);
            ContentValues published=new ContentValues();published.put(MediaStore.Downloads.IS_PENDING,0);
            if(getContentResolver().update(uri,published,null,null)<1)throw new IOException("Nie opublikowano pliku");
            feedback.setTextColor(ACCENT);feedback.setText("Zapisano ✓\nPobrane/BeaconHome/"+filename);
            toast("Zapisano dziennik TXT w Pobranych/BeaconHome");
        }catch(Exception e){
            if(uri!=null)try{getContentResolver().delete(uri,null,null);}catch(Exception ignored){}
            feedback.setTextColor(RED);feedback.setText("Nie udało się zapisać w Pobranych ("+e.getClass().getSimpleName()+"). Użyj „Zapisz w innym miejscu” lub „Kopiuj ostatnie wpisy”.");
        }
    }
    private void chooseJournalFile(){
        try{
            Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("text/plain").putExtra(Intent.EXTRA_TITLE,journalFilename());
            startActivityForResult(i,EXPORT_JOURNAL);
        }catch(Exception e){toast("Nie można otworzyć wyboru pliku. Użyj zapisu w Pobranych lub schowka.");}
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode==EXPORT_JOURNAL && resultCode==RESULT_OK && data!=null && data.getData()!=null){
            try{writeJournal(data.getData(),false);toast("Zapisano dziennik TXT");}
            catch(Exception e){toast("Nie udało się zapisać dziennika TXT");}
        }
    }
    private void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
    @Override protected void onResume(){super.onResume();active=true;MonitorService.activityVisible=true;h.removeCallbacks(ticker);h.post(ticker);}
    @Override protected void onPause(){active=false;MonitorService.activityVisible=false;h.removeCallbacks(ticker);super.onPause();}
}
