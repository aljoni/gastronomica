package org.gastronomica.research;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.function.Consumer;
import static java.lang.Math.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.gastronomica.research.Hob.need;
import org.gastronomica.research.Hob.Record;
import org.gastronomica.research.HobView.*;

/** The film clock controls an observation index and an optical camera only. */
final class FilmProject {
    static final String MAGIC="DCW-FILM 1 60";
    static final int FPS=60, MAX_BYTES=1<<20;
    // Editorial budget only. Split longer productions into separate exports.
    static final int MAX_FRAMES=60*60*FPS;
    enum Overlay { Full, Title, Clean }
    enum Motion { Ease, Linear }
    record Key(int frame,int second,double yaw,double pitch,double distance,
               double x,double y,double z,double lens) {
        Key {
            need(frame>=0 && second>=0 && lens>=.5 && lens<=2,"Use positive or zero frames and seconds, and a lens factor from 0.5 to 2.");
            new Camera(yaw,pitch,distance,x,y,z,false);
        }
        static Key at(int f,int s,Camera c,double lens){
            return new Key(f,s,c.yaw(),c.pitch(),c.distance(),c.cx(),c.cy(),c.cz(),lens);
        }
        static Key read(String[] v,int j){
            try{
                return new Key(Integer.parseInt(v[j]),Integer.parseInt(v[j+1]),Double.parseDouble(v[j+2]),
                    Double.parseDouble(v[j+3]),Double.parseDouble(v[j+4]),Double.parseDouble(v[j+5]),
                    Double.parseDouble(v[j+6]),Double.parseDouble(v[j+7]),Double.parseDouble(v[j+8]));
            }catch(NumberFormatException e){
                throw new IllegalArgumentException("Frame and observation must be whole numbers. Use decimal points for camera values.");
            }
        }
        String[] fields(){
            return new String[]{""+frame,""+second,""+yaw,""+pitch,""+distance,""+x,""+y,""+z,""+lens};
        }
        Camera camera(boolean section){return new Camera(yaw,pitch,distance,x,y,z,section);}
    }
    record Pose(Camera camera,double lens,int second,double requested) {}
    record Shot(String source,Environment room,Field field,Look look,Overlay overlay,Motion motion,
                boolean section,String title,String caption,List<Key> keys) {
        Shot {
            need(room==Environment.Kitchen || room==Environment.Detail,"Each shot needs a locked environment.");
            need(!(section && room==Environment.Kitchen),"Select Detail to show a section. Locked Kitchen cannot hide the room.");
            title=checkedText(title);caption=checkedText(caption);
            keys=List.copyOf(keys);
            need(keys.size()>=2 && keys.getFirst().frame==0,"Enter at least two camera keys. The first frame must be zero.");
            int last=-1;
            for(var key:keys){
                need(key.frame>last && key.frame<Integer.MAX_VALUE,"Each camera frame must be later than the previous frame.");
                last=key.frame;
            }
        }
        static String checkedText(String value){
            need(value.length()<=180 && value.chars().noneMatch(Character::isISOControl),"Use a single line of text up to 180 characters.");
            return value.strip();
        }
        int length(){return keys.getLast().frame+1;}
        String[] ids(){return source.split("\\+",-1);}
        private static double blend(double a,double b,double t){return a+(b-a)*t;}
        Pose at(int frame){
            need(frame>=0 && frame<length(),"Frame outside shot.");
            int lo=0,hi=keys.size()-1;
            while(hi-lo>1){
                int j=(lo+hi)>>>1;
                if(keys.get(j).frame<=frame)lo=j;else hi=j;
            }
            var a=keys.get(lo);var b=keys.get(hi);
            long den=b.frame-a.frame,n=frame-a.frame;
            long moment=(den-n)*a.second+n*b.second;
            double t=(double)n/den;
            if(motion==Motion.Ease)t=t*t*(3-2*t);
            if(n==0 || n==den){
                var k=n==0?a:b;
                return new Pose(k.camera(section),k.lens,k.second,k.second);
            }
            var c=new Camera(blend(a.yaw,b.yaw,t),blend(a.pitch,b.pitch,t),blend(a.distance,b.distance,t),
                blend(a.x,b.x,t),blend(a.y,b.y,t),blend(a.z,b.z,t),section);
            return new Pose(c,blend(a.lens,b.lens,t),(int)(moment/den),moment/(double)den);
        }
        String warning(int f){
            return room==Environment.Kitchen?HobView.warning(at(f).camera):"";
        }
    }
    final Map<String,Record> sources;
    final List<Shot> shots;
    private final int[] start;
    FilmProject(Map<String,Record> input,List<Shot> sequence){
        sources=Collections.unmodifiableMap(new LinkedHashMap<>(input));
        shots=List.copyOf(sequence);
        need(!shots.isEmpty(),"Add at least one shot.");
        start=new int[shots.size()+1];
        for(String k:sources.keySet())need(validId(k),"Invalid source name.");
        Map<String,Hob.State> initial=new HashMap<>();
        for(int i=0;i<shots.size();i++){
            var s=shots.get(i);
            String[] ids=s.ids();
            need(ids.length==1 || ids.length==2 && !ids[0].equals(ids[1]),"Use one source or two distinct source names.");
            String scale=null;
            for(String id:ids){
                var r=sources.get(id);
                need(r!=null,"Shot "+(i+1)+" needs source "+id);
                Hob.State state=initial.computeIfAbsent(id,key->r.frame(0));
                need(HobView.supports(state,s.field),"Shot "+(i+1)+" needs a field available for "+id+".");
                String label=HobView.key(s.field,state);
                need(scale==null||label.equals(scale),"Paired sources need compatible fields.");
                scale=label;
                need(!s.section || state.rig==null || r.p.n()%2==0,"A body section needs an even number of cells per side.");
                for(Key k:s.keys)need(k.second<=r.last(),"Shot "+(i+1)+" exceeds source "+id+" at "+r.last()+" s.");
            }
            need(s.length()<=MAX_FRAMES-start[i],"This edit exceeds one hour. Split it into smaller film documents.");
            start[i+1]=start[i]+s.length();
        }
    }
    int frames(){return start[shots.size()];}
    int first(int shot){return start[shot];}
    int shotAt(int frame){
        need(frame>=0 && frame<frames(),"Frame outside edit.");
        int i=Arrays.binarySearch(start,frame);
        return i>=0?i:-i-2;
    }
    String obstruction(){
        for(int i=0;i<shots.size();i++){
            var s=shots.get(i);
            if(s.room==Environment.Kitchen)for(int f=0;f<s.length();f++){
                interruption();
                String warning=s.warning(f);
                if(!warning.isEmpty())return "Shot "+(i+1)+", frame "+(first(i)+f)+"  •  "+warning;
            }
        }
        return "";
    }
    static void interruption(){if(Thread.currentThread().isInterrupted())throw new CancellationException();}
    static String digest(Record r){return HexFormat.of().formatHex(r.digest());}
    static String geometry(Look look){
        var names=new ArrayList<String>();
        if(look.reconstruct())names.add("Surface");
        if(look.mesh())names.add("Mesh");
        if(look.neutral())names.add("Neutral");
        return names.isEmpty()?"Native":String.join("+",names);
    }
    static Look look(String text,double threshold){
        var names=List.of(text.split("\\+",-1));
        need(List.of("Native","Surface","Mesh","Neutral").containsAll(names) &&
            new HashSet<>(names).size()==names.size() && (!names.contains("Native")||names.size()==1),"Unknown geometry preset.");
        return new Look(names.contains("Surface"),names.contains("Mesh"),names.contains("Neutral"),threshold);
    }
    private static boolean validId(String id){
        return !id.equals("Off") && id.matches("[A-Za-z0-9_][A-Za-z0-9_-]{0,31}");
    }
    private static void validateName(String name){
        need(name.matches("[A-Za-z0-9][A-Za-z0-9._-]*\\.pan"),"Use a sibling .pan file with simple letters, digits, dash, underscore or dot.");
    }
    static long encodedBytes(Record r){
        return r.states.stream().mapToLong(b->b.length).sum()+r.p.text().getBytes(UTF_8).length+38;
    }
    long sourceBytes(){return sources.values().stream().mapToLong(FilmProject::encodedBytes).sum();}
    static void budget(long size){
        need(size<Runtime.getRuntime().maxMemory()*.35,
             "The journals together exceed the film heap budget. Shorten recordings or use a larger heap.");
    }
    static Record readJournal(Path path)throws IOException{
        need(Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS),"Choose a local regular .pan file. Missing source or symbolic link: "+path.getFileName());
        budget(Files.size(path));
        try{return Record.open(path);}
        catch(EOFException ex){throw new IOException("Incomplete scientific journal. Restore "+path.getFileName()+" from the original experiment.",ex);}
    }
    private static String header(String line,String key){
        return line.startsWith(key+" ")?line.substring(key.length()+1):"";
    }
    static FilmProject open(Path path,Consumer<String> status)throws IOException{
        need(Files.isRegularFile(path) && Files.size(path)<=MAX_BYTES,"Check the film path and 1 MiB edit-list limit.");
        List<String> lines=Files.readAllLines(path,UTF_8).stream().map(String::strip)
            .filter(l->!l.isEmpty()&&!l.startsWith("#")).toList();
        need(!lines.isEmpty()&&lines.getFirst().equals(MAGIC),"Use a DCW-FILM v1 project at 60 fps.");
        Map<String,Record> input=new LinkedHashMap<>();
        List<Shot> shots=new ArrayList<>();
        int row=1;
        long size=0;
        while(row<lines.size()){
            interruption();
            String[] a=lines.get(row++).split("\\s+");
            if(a[0].equals("Source")){
                need(a.length==4 && shots.isEmpty() && !input.containsKey(a[1]) &&
                     validId(a[1]) && a[3].matches("[0-9a-f]{64}"),"Check source identity, filename and journal digest.");
                validateName(a[2]);
                Path src=path.resolveSibling(a[2]);
                size=Math.addExact(size,Files.size(src));
                budget(size);
                status.accept("Verifying "+a[1]+"  /  "+a[2]);
                Record r=readJournal(src);
                need(digest(r).equals(a[3]),"Source "+a[1]+" has a different scientific history. Restore the matching recording.");
                input.put(a[1],r);
            }else{
                need(a.length==9 && a[0].equals("Shot") && (a[8].equals("0")||a[8].equals("1")),"Check shot fields and section flag.");
                String title="",caption="";
                if(row<lines.size()&&lines.get(row).startsWith("Title "))title=header(lines.get(row++),"Title");
                if(row<lines.size()&&lines.get(row).startsWith("Caption "))caption=header(lines.get(row++),"Caption");
                List<Key> keys=new ArrayList<>();
                while(row<lines.size() && lines.get(row).startsWith("Key ")){
                    String[] v=lines.get(row++).split("\\s+");
                    need(v.length==10,"A key needs frame, second, yaw, pitch, distance, target x y z and lens.");
                    keys.add(Key.read(v,1));
                }
                shots.add(new Shot(a[1],Environment.valueOf(a[2]),Field.valueOf(a[3]),look(a[4],Double.parseDouble(a[5])),
                    Overlay.valueOf(a[6]),Motion.valueOf(a[7]),a[8].equals("1"),title,caption,keys));
            }
        }
        return new FilmProject(input,shots);
    }
    private String edit(Map<String,String> links){
        StringBuilder text=new StringBuilder(MAGIC+"\n");
        links.forEach((k,d)->text.append("Source ").append(k).append(" Take-").append(d).append(".pan ").append(d).append('\n'));
        for(Shot s:shots){
            text.append("\nShot ").append(s.source).append(" ").append(s.room).append(" ").append(s.field)
                .append(" ").append(geometry(s.look)).append(" ").append(s.look.cutoffUm()).append(" ")
                .append(s.overlay).append(" ").append(s.motion).append(s.section?" 1\n":" 0\n");
            if(!s.title.isEmpty())text.append("Title ").append(s.title).append('\n');
            if(!s.caption.isEmpty())text.append("Caption ").append(s.caption).append('\n');
            for(Key k:s.keys)text.append("Key ").append(String.join(" ",k.fields())).append('\n');
        }
        need(text.toString().getBytes(UTF_8).length<=MAX_BYTES,"Reduce the edit list to 1 MiB.");
        return text.toString();
    }
    /** Save only referenced scientific histories. A project never overwrites an earlier draft. */
    void save(Path path)throws IOException{
        need(!Files.exists(path,LinkOption.NOFOLLOW_LINKS),"Choose a new .film name to preserve the earlier version.");
        Map<String,String> links=new LinkedHashMap<>();
        long size=0;
        for(var shot:shots)for(String id:shot.ids())if(!links.containsKey(id)){
            Record r=sources.get(id);
            links.put(id,digest(r));
            size+=encodedBytes(r);
        }
        budget(size);
        String text=edit(links);
        for(var item:links.entrySet()){
            interruption();
            Path target=path.resolveSibling("Take-"+item.getValue()+".pan");
            Path tmp=Files.createTempDirectory(path.toAbsolutePath().getParent(),".take-");
            Path file=tmp.resolve("take.pan");
            try{
                sources.get(item.getKey()).save(file);
                if(Files.exists(target,LinkOption.NOFOLLOW_LINKS))
                    need(Files.isRegularFile(target,LinkOption.NOFOLLOW_LINKS) && Files.mismatch(target,file)==-1,
                        "An existing take differs. Save to a fresh folder.");
                else Files.move(file,target);
            }finally{Files.deleteIfExists(file);Files.deleteIfExists(tmp);}
        }
        interruption();
        Path draft=Files.createTempFile(path.toAbsolutePath().getParent(),".edit-",".partial");
        try{
            Files.writeString(draft,text,UTF_8);
            Files.move(draft,path);
        }finally{Files.deleteIfExists(draft);}
    }
}
