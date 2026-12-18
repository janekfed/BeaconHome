package pl.janekfed.beacondetector;
import android.content.Context;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
final class Journal {
    private static File file(Context c) { return new File(c.getFilesDir(),"beaconhome-v14.log"); }
    static synchronized void write(Context c,String text) {
        try {
            File f=file(c);
            if(f.length()>350_000) {
                String s=read(c); int start=Math.max(0,s.length()-160_000);
                int newline=s.indexOf('\n',start);
                try(FileWriter out=new FileWriter(f,false)){out.write(s.substring(newline<0?start:newline+1));}
            }
            try(FileWriter out=new FileWriter(f,true)) {
                out.write(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.ROOT).format(new Date())+" | "+text+"\n");
            }
        } catch(IOException ignored) {}
    }
    static synchronized String read(Context c) {
        try { return new String(java.nio.file.Files.readAllBytes(file(c).toPath()),java.nio.charset.StandardCharsets.UTF_8); }
        catch(IOException e) { return "Brak zapisów."; }
    }
}
