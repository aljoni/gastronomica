package org.gastronomica.research;

import static org.gastronomica.Bearing.*;
import org.gastronomica.Bridge.Curve;
import static org.gastronomica.Bridge.RHO;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.function.IntConsumer;
import java.security.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Complete observation-boundary restart states. Presentation is a separate document. */
public final class LiftRun {
    private LiftRun(){}
    public record Stage(int end,Drive drive){}
    public record Plan(Rig rig,String name,int sub,List<Stage> list) {
        public Plan {
            list=List.copyOf(list);
            int k=0;
            for(Stage l:list){
                if(l.drive==null||l.end<=k)throw new IllegalArgumentException("Strictly increasing end ticks required");
                k=l.end;
            }
            if(k<1||k>1000000||sub<1||sub>100000||((double)rig.n()+8)*(k+1)*112>Runtime.getRuntime().maxMemory()*.40)
                throw new IllegalArgumentException("Check 20 Hz record size, heap and substeps");
            if(list.size()>256)throw new IllegalArgumentException("Use at most 256 stages per UTF journal");
            if(!name.matches("[A-Za-z0-9_-]{1,24}"))throw new IllegalArgumentException("Use a short label without spaces");
            for(Stage t:list)rig.curve().mu(t.drive.bath());
            prime(rig);
        }
        int last(){return list.getLast().end;}
        Drive at(int k){
            for(Stage t:list)if(k<t.end)return t.drive;
            return list.getLast().drive;
        }
        String text(){
            Curve c=rig.curve();
            StringBuilder s=new StringBuilder("LIFT1 "+name+" "+rig.n()+" "+rig.rings()+" "+rig.stop()+" "+rig.initial()+" "+rig.start()+" "+rig.pressure()+" "+rig.storage()+" "+rig.wall()+" "+rig.ports()+" "+rig.spring()+" "+rig.capacity()+" "+rig.latent()+" "+rig.resistance()+" "+rig.bypass()+" "+c.a()+" "+c.b()+" "+c.c()+" "+sub+"\n");
            for(Stage t:list)s.append(t.end+" "+t.drive.load()+" "+t.drive.counter()+" "+t.drive.bath()+" "+t.drive.gate()+" "+t.drive.mode()+" "+t.drive.speed()+"\n");
            return s.toString();
        }
    }
    public static Plan parse(String s){
        List<String[]> lines=s.lines().map(String::strip).filter(k->!k.isBlank()&&!k.startsWith("#")).map(k->k.split("\\s+")).toList();
        if(lines.size()<2||lines.getFirst().length!=20||!lines.getFirst()[0].equals("LIFT1"))
            throw new IllegalArgumentException("Expected LIFT1 header, 19 arguments and a schedule");
        String[] h=lines.getFirst();
        Rig r=new Rig(Integer.parseInt(h[2]),Integer.parseInt(h[3]),num(h[4]),num(h[5]),num(h[6]),num(h[7]),num(h[8]),num(h[9]),Ports.valueOf(h[10]),num(h[11]),num(h[12]),num(h[13]),num(h[14]),num(h[15]),new Curve(num(h[16]),num(h[17]),num(h[18])));
        List<Stage> schedule=new ArrayList<>();
        for(String[] a:lines.subList(1,lines.size())){
            if(a.length!=7)throw new IllegalArgumentException("Check stage length");
            schedule.add(new Stage(Integer.parseInt(a[0]),new Drive(num(a[1]),num(a[2]),num(a[3]),Gate.valueOf(a[4]),Mode.valueOf(a[5]),num(a[6]))));
        }
        return new Plan(r,h[1],Integer.parseInt(h[19]),schedule);
    }
    static double num(String x){return Double.parseDouble(x);}
    public static final String PULSE="""
        LIFT1 Through 24 48 8e-5 8e-5 38 100 1e-10 1.28e-7 ALL 300 1.2 3 0 0.15 0.04629 0.02718 0.01807 20
        60 0.1 0.095 60 THERMAL FREE 0
        480 0.1 0.095 60 THERMAL FREE 0
        """;
    public record Journal(Plan plan,List<State> frames){
        public Journal {frames=List.copyOf(frames);}
        int end(){return frames.size()-1;}
        State s(int k){return frames.get(k);}
        Field field(int k){return inspect(plan.rig,s(k),plan.at(k));}
    }
    public static Journal run(Plan p,Journal parent,int fork,int last,IntConsumer progress){
        if(fork<0||last<fork||last>p.last())throw new IllegalArgumentException("Invalid branch time");
        List<State> states=new ArrayList<>();
        if(parent==null){
            if(fork!=0)throw new IllegalArgumentException("No parent");
            states.add(prime(p.rig));
        }else{
            Plan a=parent.plan;
            if(!a.rig.equals(p.rig)||!a.name.equals(p.name)||a.sub!=p.sub||fork>parent.end())throw new IllegalArgumentException("Initial apparatus changed. Start a new calculation.");
            for(int i=0;i<fork;i++)if(!a.at(i).equals(p.at(i)))throw new IllegalArgumentException("Intervention changed before fork at tick "+i);
            states.addAll(parent.frames.subList(0,fork+1));
        }
        State s=states.getLast();
        for(int k=fork;k<last;k++){
            for(int j=0;j<p.sub;j++){
                if(Thread.currentThread().isInterrupted())throw new CancellationException();
                s=advance(p.rig,s,p.at(k),.05/p.sub);
            }
            states.add(s);
            progress.accept(k+1);
        }
        Journal record=new Journal(p,states);
        record.field(last);
        return record;
    }
    static byte[] hash(byte[] data){
        try{return MessageDigest.getInstance("SHA-256").digest(data);}
        catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    static byte[] encode(Journal rec)throws IOException {
        ByteArrayOutputStream body=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(body)){
            out.writeUTF(rec.plan.text());
            out.writeInt(rec.end());
            for(State s:rec.frames){
                for(double v:new double[]{s.time(),s.gap(),s.lid(),s.pressure(),s.out(),s.outJ(),s.heatJ(),s.workJ(),s.actuatorJ(),s.wallJ(),s.filmJ(),s.liftAt(),s.stopAt(),s.top(),s.peakAt(),s.fluxDefect(),s.forceDefect()})out.writeDouble(v);
                for(double v:s.t())out.writeDouble(v);
            }
        }
        return body.toByteArray();
    }
    static void save(Path path,Journal rec)throws IOException {
        byte[] data=encode(rec);
        try(OutputStream f=Files.newOutputStream(path,StandardOpenOption.CREATE_NEW)){f.write(hash(data));f.write(data);}
    }
    static Journal open(Path path)throws IOException {
        if(Files.size(path)>Runtime.getRuntime().maxMemory()/8)throw new IOException("Increase heap to read journal");
        try(InputStream f=Files.newInputStream(path)){
            byte[] key=f.readNBytes(32),payload=f.readAllBytes();
            if(!Arrays.equals(key,hash(payload)))throw new IOException("Damaged journal");
            DataInputStream in=new DataInputStream(new ByteArrayInputStream(payload));
            Plan p=parse(in.readUTF());
            int end=in.readInt();
            if(end<0||end>p.last()||in.available()!=(end+1L)*(136+8L*p.rig.n()))throw new IOException("Wrong record extent");
            List<State> all=new ArrayList<>();
            for(int k=0;k<=end;k++){
                double[] x=new double[17],cells=new double[p.rig.n()];
                for(int i=0;i<17;i++)x[i]=in.readDouble();
                for(int i=0;i<cells.length;i++)cells[i]=in.readDouble();
                State s=new State(x[0],x[1],x[2],cells,x[3],x[4],x[5],x[6],x[7],x[8],x[9],x[10],x[11],x[12],x[13],x[14],x[15],x[16]);
                validate(p.rig,s);
                all.add(s);
            }
            Journal result=new Journal(p,all);
            if(!Arrays.equals(payload,encode(run(p,null,0,end,k->{}))))throw new IOException("Replay disagreement");
            return result;
        }
    }
    static void export(Path file,Journal j,boolean cells)throws IOException{
        Rig r=j.plan.rig;
        try(BufferedWriter w=Files.newBufferedWriter(file,UTF_8,StandardOpenOption.CREATE_NEW)){
            w.write(cells?"tick,axis,i,mid_m,temp_C,mu_Pas,pressure_Pa,feed_m3s,edge_m3s\n":
                "tick,time_s,gap_m,lid_C,mean_C,chamber_Pa,source_m3,expelled_m3,flow_m3s,outlet_m3s,force_N,rail_N,actuator_N,speed_ms,peak_shear_s,base_Wm2,gate_open,pcm_liquid,source_kg,gap_kg,out_kg,out_J,base_J,load_J,actuator_J,wall_J,film_J,heat_error_J,work_error_J,volume_error_m3,flux_defect_m3s,force_defect_N,lift_s,stop_s,peak_m,peak_s,margin_N,return_m3s\n");
            for(int k=0;k<=j.end();k++){
                State s=j.s(k);Field f=j.field(k);
                if(!cells){
                    w.write(Integer.toString(k));
                    for(double x:new double[]{s.time(),s.gap(),s.lid(),s.mean(),s.pressure(),s.remaining(r),s.out(),f.flow(),f.outlet(),f.force(),f.rail(),f.actuator(),f.speed(),f.peakShear(),f.baseFlux(),f.gate(),fraction(s.lid()),s.remaining(r)*RHO,org.gastronomica.Bridge.AREA*s.gap()*RHO,s.out()*RHO,s.outJ(),s.heatJ(),s.workJ(),s.actuatorJ(),s.wallJ(),s.filmJ(),s.residual(r),s.workError(r),s.volumeError(r),s.fluxDefect(),s.forceDefect(),s.liftAt(),s.stopAt(),s.top(),s.peakAt(),f.margin(),f.back()})w.write(","+x);
                    w.write("\n");
                }else{
                    for(int i=0;i<r.n();i++)w.write(k+",z,"+i+","+(i+.5)*s.gap()/r.n()+","+s.at(i)+","+r.curve().mu(s.at(i))+",,,\n");
                    for(int i=0;i<r.rings();i++)w.write(k+",r,"+i+","+(i+.5)*org.gastronomica.Bridge.R/r.rings()+",,,"+f.p()[i]+","+f.w()[i]+","+f.edge()[i]+"\n");
                }
            }
        }
    }
    public static void main(String[] args)throws Exception{
        Plan p=parse(Files.readString(Path.of(args[0])));
        Path out=Files.createDirectory(Path.of(args[1]));
        Journal parent=args.length>=3&&!args[2].equals("-")?open(Path.of(args[2])):null;
        int fork=parent==null?0:Integer.parseInt(args[3]),end=args.length>=5?Integer.parseInt(args[4]):p.last();
        long t=System.nanoTime();
        Journal j=run(p,parent,fork,end,k->{});
        double seconds=(System.nanoTime()-t)*1e-9;
        Path file=out.resolve("history.lift");
        save(file,j);
        open(file);
        export(out.resolve("balance.csv"),j,false);
        export(out.resolve("slices.csv"),j,true);
        System.out.println("PASS "+HexFormat.of().formatHex(hash(encode(j)))+" solver_s "+seconds+" bytes "+Files.size(file));
    }
}
