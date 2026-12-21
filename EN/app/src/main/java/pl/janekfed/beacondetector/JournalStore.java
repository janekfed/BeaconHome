package pl.janekfed.beacondetector;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.*;
import java.util.*;
final class JournalStore {
    static final long LIMIT=10_000_000, EVENT_LIMIT=1_000_000;
    private final File root;
    JournalStore(File root){this.root=root;}
    private String prefix(boolean events){return events?"beacon-events-":"beacon-diag-";}
    private File[] files(boolean events){
        File[] f=root.listFiles((d,n)->n.matches(prefix(events)+"[0-9]{4}-[0-9]{2}-[0-9]{2}\\.log")||(!events&&n.equals("beaconhome-v14.log")));
        if(f==null)return new File[0];
        Arrays.sort(f,Comparator.comparing(x->x.getName().equals("beaconhome-v14.log")?"":x.getName()));
        return f;
    }
    void append(String timestamp,String message)throws IOException{
        LocalDate day=LocalDate.parse(timestamp.substring(0,10));
        String line=timestamp+" | "+message+"\n";
        appendTo(false,day,line);
        if(!message.startsWith("DIAG "))appendTo(true,day,line);
    }
    private void appendTo(boolean events,LocalDate day,String line)throws IOException{
        File f=new File(root,prefix(events)+day+".log");
        try(Writer out=new OutputStreamWriter(new FileOutputStream(f,true),StandardCharsets.UTF_8)){out.write(line);}
        prune(events,day,events?EVENT_LIMIT:LIMIT);
    }
    void prune(boolean events,LocalDate day,long limit)throws IOException{
        LocalDate oldest=day.minusDays(6);
        for(File f:files(events)){
            LocalDate dated=f.getName().equals("beaconhome-v14.log")?
                Instant.ofEpochMilli(f.lastModified()).atZone(ZoneId.systemDefault()).toLocalDate():
                LocalDate.parse(f.getName().substring(prefix(events).length(),prefix(events).length()+10));
            if(dated.isBefore(oldest))Files.deleteIfExists(f.toPath());
        }
        File[] f=files(events);long total=0;for(File x:f)total+=x.length();
        for(int i=0;i<f.length && total>limit;i++){
            File x=f[i];long length=x.length();
            if(i<f.length-1){Files.deleteIfExists(x.toPath());total-=length;}
            else if(length>limit){
                byte[] bytes;
                try(RandomAccessFile r=new RandomAccessFile(x,"r")){
                    r.seek(length-limit);int b;while((b=r.read())!=-1&&b!='\n'){}
                    bytes=new byte[(int)(length-r.getFilePointer())];r.readFully(bytes);
                }
                Files.write(x.toPath(),bytes);
            }
        }
    }
    void export(OutputStream out,boolean events)throws IOException{
        for(File f:files(events))Files.copy(f.toPath(),out);
    }
    String recent(boolean events,int max)throws IOException{
        File[] f=files(events);ByteArrayOutputStream out=new ByteArrayOutputStream();
        long remaining=max;int i=f.length-1;
        for(;i>=0 && remaining>0;i--)remaining-=f[i].length();
        for(int j=i+1;j<f.length;j++){
            File x=f[j];
            if(j==i+1&&remaining<0){
                try(RandomAccessFile r=new RandomAccessFile(x,"r")){
                    r.seek(-remaining);int b;while((b=r.read())!=-1&&b!='\n'){}
                    byte[] data=new byte[(int)(r.length()-r.getFilePointer())];r.readFully(data);out.write(data);
                }
            }else Files.copy(x.toPath(),out);
        }
        String text=out.toString(StandardCharsets.UTF_8);
        return (i>=0||remaining<0?"[Recent entries – full log available in TXT export]\n":"")+text;
    }
    boolean clear(){boolean ok=true;for(boolean e:new boolean[]{false,true})for(File f:files(e))try{Files.deleteIfExists(f.toPath());}catch(IOException ex){ok=false;}return ok;}
}
