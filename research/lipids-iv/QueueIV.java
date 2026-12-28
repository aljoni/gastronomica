import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import static java.nio.file.StandardOpenOption.CREATE_NEW;

/** Stable scientific clock, no UI. Only complete checkpoints are valid input. */
public final class QueueIV {
    private QueueIV(){}
    private static final String FORMAT="hot-bed-state/1";
    static double[][] arrays(HotBed b){
        return new double[][]{b.r,b.m,b.T,b.tag,b.released,b.rich,b.exitJ,b.richJ};
    }
    static String key(HotBed b)throws Exception{
        var digest=MessageDigest.getInstance("SHA-256");
        for(Class<?> k:new Class<?>[]{HotBed.class,HotBed.Setup.class,org.gastronomica.LiquidCircuit.class,
                org.gastronomica.LiquidCircuit.Chamber.class,org.gastronomica.LiquidCircuit.Link.class,
                QueueIV.class,SweepIV.class}){
            try(var in=k.getResourceAsStream("/"+k.getName().replace('.','/')+".class")){
                digest.update(Objects.requireNonNull(in).readAllBytes());
            }
        }
        return FORMAT+" "+HotBed.VERSION+" "+b.cfg+" "+HexFormat.of().formatHex(digest.digest());
    }
    static byte[] encode(HotBed b)throws Exception{
        b.check();
        var buf=new ByteArrayOutputStream();
        try(var w=new DataOutputStream(buf)){
            w.writeUTF(key(b));w.writeInt(b.t);
            for(double x:new double[]{b.pan,b.external,b.friction,b.returned,b.charged,b.peakFill})
                w.writeDouble(x);
            for(double[] arr:arrays(b))for(double x:arr)w.writeDouble(x);
            w.write(MessageDigest.getInstance("SHA-256").digest(buf.toByteArray()));
        }
        return buf.toByteArray();
    }
    static void restore(HotBed b,Path p)throws Exception{
        if(Files.size(p)!=encode(b).length)throw new IOException("Checkpoint size");
        byte[] all=Files.readAllBytes(p);
        int end=all.length-32;
        byte[] actual=MessageDigest.getInstance("SHA-256").digest(Arrays.copyOf(all,end));
        if(!MessageDigest.isEqual(actual,Arrays.copyOfRange(all,end,all.length)))throw new IOException("Checkpoint checksum");
        try(var r=new DataInputStream(new ByteArrayInputStream(all,0,end))){
            if(!r.readUTF().equals(key(b)))throw new IOException("Checkpoint model/build/input mismatch");
            b.t=r.readInt();
            if(b.t<0 || b.t>HotBed.END || b.t%b.dt!=0)throw new IOException("Invalid clock");
            b.pan=r.readDouble();b.external=r.readDouble();b.friction=r.readDouble();
            b.returned=r.readDouble();b.charged=r.readDouble();b.peakFill=r.readDouble();
            for(double[] arr:arrays(b))for(int j=0;j<arr.length;j++)arr[j]=r.readDouble();
            if(r.read()!=-1)throw new IOException("Checkpoint length");
        }
        if(!Arrays.equals(encode(b),all))throw new IOException("Noncanonical record");
    }
    static void save(HotBed b,Path dest)throws Exception{
        var part=dest.resolveSibling(dest.getFileName()+".partial");
        var bytes=encode(b);
        Files.write(part,bytes,CREATE_NEW);
        if(!Arrays.equals(Files.readAllBytes(part),bytes))throw new IOException("Checkpoint write");
        Files.move(part,dest);
    }
    static void row(BufferedWriter w,HotBed b)throws Exception{
        var q=b.check();
        SweepIV.line(w,b.cfg.id(),b.t,q.mean(),q.center(),b.pan,q.trapped(),q.moving(),b.m[b.n],b.m[b.n+1],
            b.released[0],b.released[1],b.rich[0],b.rich[1],b.exitJ[0]+b.exitJ[1],b.friction,q.residual(),q.workError());
    }
    public static void main(String[] args)throws Exception{
        if(args.length<5)throw new IllegalArgumentException("NEW_DIR terminal|minute STOP_S RESUME_FOLDER_OR_DASH ID...");
        Path out=Path.of(args[0]);
        boolean minute=switch(args[1]){case "minute"->true;case "terminal"->false;default->throw new IllegalArgumentException("recording");};
        int stop=Integer.parseInt(args[2]);
        var jobs=new LinkedHashSet<String>();
        for(int j=4;j<args.length;j++){
            if(!List.of(SweepIV.QUEUE).contains(args[j]) || !jobs.add(args[j]))throw new IllegalArgumentException("Unknown or duplicate job");
            if(stop<0 || stop>HotBed.END || stop%SweepIV.plan(args[j]).dt()!=0)throw new IllegalArgumentException("Requested time off grid");
        }
        Files.createDirectory(out);
        for(String id:jobs){
            long start=System.nanoTime();
            var b=new HotBed(SweepIV.plan(id));
            if(!args[3].equals("-"))restore(b,Path.of(args[3],id+".bin"));
            int t0=b.t;
            if(stop<t0)throw new IllegalArgumentException("Cannot rewind without an earlier snapshot");
            Path part=out.resolve(id+".csv.partial");
            try(var w=Files.newBufferedWriter(part,CREATE_NEW)){
                w.write("id,time_s,mean_C,center_C,plate_C,retained_kg,mobile_kg,Wstore_kg,Estore_kg,W_kg,E_kg,Wrich_kg,Erich_kg,exit_J,loss_J,heat_error_J,work_error_J\n");
                if(minute && t0<stop)row(w,b);
                while(b.t<stop){
                    b.step();
                    if(minute && b.t%60==0 && b.t<stop)row(w,b);
                }
                row(w,b);
            }
            save(b,out.resolve(id+".bin"));
            Files.move(part,out.resolve(id+".csv"));
            double wall=(System.nanoTime()-start)/1e9;
            System.out.println(id+" cells="+b.n+" dt="+b.dt+" seconds="+(b.t-t0)+" wall="+wall+" speed="+((b.t-t0)/wall));
        }
    }
}
