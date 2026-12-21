package pl.janekfed.beacondetector;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
class JournalTest {
    private static int n;
    static void yes(boolean v,String m){n++;if(!v)throw new AssertionError(m);}
    public static void main(String[] args)throws Exception{
        File d=Files.createTempDirectory("beacon-journal").toFile();
        try{
            JournalStore s=new JournalStore(d);
            for(int i=1;i<=9;i++)s.append(String.format("2026-12-%02d 08:00:00",i),"DIAG day "+i);
            s.append("2026-12-09 08:01:00","STATE BEACON_VISIBLE");
            ByteArrayOutputStream out=new ByteArrayOutputStream();s.export(out,false);
            String all=out.toString(StandardCharsets.UTF_8);
            yes(!all.contains("day 1")&&!all.contains("day 2"),"7 days");
            yes(all.contains("day 3")&&all.contains("BEACON_VISIBLE"),"retained all");
            out.reset();s.export(out,true);yes(out.toString(StandardCharsets.UTF_8).contains("BEACON_VISIBLE"),"events");
            yes(!out.toString(StandardCharsets.UTF_8).contains("DIAG"),"no periodic diagnostics in events");
            yes(s.recent(false,50).contains("BEACON_VISIBLE"),"latest retained");
            yes(s.recent(false,50).contains("full log"),"truncation label");
            s.prune(false,LocalDate.parse("2026-12-09"),100L);
            out.reset();s.export(out,false);yes(out.size()<=100,"cap");
            yes(out.toString(StandardCharsets.UTF_8).contains("BEACON_VISIBLE"),"cap preserves latest");
            yes(s.clear(),"clear");
            yes(s.recent(true,100).isEmpty()&&s.recent(false,100).isEmpty(),"both cleared");
            System.out.println("PASS: "+n+" journal assertions");
        }finally{File[] f=d.listFiles();if(f!=null)for(File x:f)x.delete();d.delete();}
    }
}
