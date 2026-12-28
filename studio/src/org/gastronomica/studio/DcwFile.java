package org.gastronomica.studio;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;

/** Scores are instructions, never imported predictions. Reconstruction rechecks both digests. */
final class DcwFile {
    static final String MODEL="Studio 0.1.7 GSR2 / Core 0.10.0 20778f7fdb3a1473f0d018ef170d8ac7d6520215 / built-in materials / kitchen 1 Hz / PanSheet-v1 / FlowLayer-v1 / double_cream-v1 / tin 12x4 or 24x8 / linear-nearest-v1 / orbit-v1";
    static final String MAGIC="Gastronomica DCW 1";
    static final int LIMIT=4<<20;
    record Project(Score a, Score b){
        Project { Objects.requireNonNull(a);new ShowClock(a);if(b!=null)new ShowClock(b); }
        Project edit(Score s){return new Project(s,b);}
        // The comparison uses the same instrument on both experiments.
        Score comparison(){
            if(b==null)return null;
            if(b.probe().equals(a.probe()))return b;
            var list=new ArrayList<>(b.cues());
            list.removeIf(c->c.op().equals("probe"));
            for(var c:a.lane("probe"))list.add(c.withId(b.nextId()));
            return new Score(b.duration(),b.fine(),list);
        }
        String differences(){
            if(b==null)return "Pin B to keep the current inputs as an independent comparison.";
            var sb=new StringBuilder();
            if(a.duration()!=b.duration())sb.append("Different durations. Comparison stops with the shorter run.\n");
            if(a.fine()!=b.fine())sb.append("Different tin resolution.\n");
            for(var c:a.physical()){
                var old=b.get(c.id());
                if(c.equals(old))continue;
                sb.append("A  ").append(detail(c)).append("\nB  ").append(old==null||!old.enabled()||!old.physical()?"—":detail(old)).append("\n\n");
            }
            for(var c:b.physical())if(a.get(c.id())==null||!a.get(c.id()).enabled()||!a.get(c.id()).physical())sb.append("A  —\nB  ").append(detail(c)).append("\n\n");
            return sb.isEmpty()?"Physical instructions match.":sb.toString().strip();
        }
        private static String detail(Score.Cue c){return c.second()+" s   "+c.op()+"   "+String.join("  ",c.args())+(c.linear()?"   ramp":"");}
    }
    record Opened(Project project,String digestA,String digestB){}
    static byte[] hash(byte[] b){
        try{return MessageDigest.getInstance("SHA-256").digest(b);}
        catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    private static void writeScore(DataOutputStream out,Score s,String digest)throws IOException{
        out.writeInt(s.duration());out.writeBoolean(s.fine());out.writeInt(s.cues().size());
        for(var c:s.cues()){
            out.writeInt(c.id());out.writeInt(c.second());out.writeUTF(c.op());
            out.writeBoolean(c.enabled());out.writeBoolean(c.linear());
            for(String arg:c.args())out.writeUTF(arg);
        }
        out.writeUTF(digest);
    }
    private static Score readScore(DataInputStream in)throws IOException{
        int duration=in.readInt();boolean fine=in.readBoolean();int size=in.readInt();
        if(size<0||size>2048)throw new IOException("Cue limit");
        var list=new ArrayList<Score.Cue>();
        for(int i=0;i<size;i++){
            int id=in.readInt(),tick=in.readInt();String op=in.readUTF();
            boolean on=in.readBoolean(),linear=in.readBoolean();
            Integer n=Score.COUNTS.get(op);if(n==null)throw new IOException("Unknown instruction "+op);
            var a=new ArrayList<String>();for(int j=0;j<n;j++)a.add(in.readUTF());
            list.add(new Score.Cue(id,tick,op,a,on,linear));
        }
        return new Score(duration,fine,list);
    }
    static void save(Path file,Project project,ScoreRun a,ScoreRun b)throws IOException{
        if(!file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".dcw"))throw new IOException("Use a new .dcw filename.");
        if(Files.isSymbolicLink(file))throw new IOException("Choose a regular file.");
        if(a==null||(project.b==null)!=(b==null))throw new IOException("Complete the calculation first.");
        if(!a.matches(project.a)||(b!=null&&!b.matches(project.comparison())))
            throw new IOException("Inputs or probe changed. Wait for the matching calculation before saving.");
        var bytes=new ByteArrayOutputStream();
        try(var out=new DataOutputStream(bytes)){
            out.writeUTF(MAGIC);out.writeUTF(MODEL);writeScore(out,project.a,a.digest());
            out.writeBoolean(b!=null);if(b!=null)writeScore(out,project.b,b.digest());
        }
        if(bytes.size()+32>LIMIT)throw new IOException("Project exceeds 4 MiB");
        bytes.write(hash(bytes.toByteArray()));
        var tmp=Files.createTempFile(file.toAbsolutePath().getParent(),".dcw-",".tmp");
        try{
            Files.write(tmp,bytes.toByteArray());
            var test=open(tmp);
            if(!test.project.equals(project))throw new IOException("Write check failed");
            Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(tmp); }
    }
    static Opened open(Path path)throws IOException{
        if(!Files.isRegularFile(path))throw new IOException("Choose a trusted .dcw project.");
        try(var f=Files.newInputStream(path)){return read(f);}
    }
    static Opened read(InputStream input)throws IOException{
        byte[] all=input.readNBytes(LIMIT+1);
        if(all.length>LIMIT||all.length<32)throw new IOException("Invalid project size");
        int n=all.length-32;
        if(!Arrays.equals(hash(Arrays.copyOf(all,n)),Arrays.copyOfRange(all,n,all.length)))throw new IOException("Project checksum mismatch");
        try(var in=new DataInputStream(new ByteArrayInputStream(all,0,n))){
            if(!in.readUTF().equals(MAGIC)||!in.readUTF().equals(MODEL))throw new IOException("Unsupported project or model version.");
            var a=readScore(in);var da=in.readUTF();
            var b=in.readBoolean()?readScore(in):null;var db=b==null?null:in.readUTF();
            if(in.available()!=0)throw new IOException("Unexpected trailing record");
            return new Opened(new Project(a,b),da,db);
        }catch(RuntimeException ex){throw new IOException("Invalid project. "+ex.getMessage(),ex);}
    }
}
