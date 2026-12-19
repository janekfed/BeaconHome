package pl.janekfed.beacondetector;
import android.content.Context;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
final class Journal {
    private static JournalStore store(Context c){return new JournalStore(c.getFilesDir());}
    static synchronized void write(Context c,String text){
        try{store(c).append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.ROOT).format(new Date()),text);}
        catch(IOException ignored){}
    }
    static synchronized boolean clear(Context c){return store(c).clear();}
    static synchronized String recent(Context c,boolean events,int max){
        try{String s=store(c).recent(events,max);return s.isEmpty()?"Brak zapisów.":s;}
        catch(IOException e){return "Błąd odczytu dziennika: "+e.getClass().getSimpleName();}
    }
    static synchronized void export(Context c,OutputStream out,boolean events)throws IOException{store(c).export(out,events);}
}
