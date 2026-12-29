package org.gastronomica.research;

import static org.gastronomica.Clearance.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.function.IntConsumer;
import java.security.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Complete observation-boundary restart states. Presentation is a separate document. */
public final class GapRun {
    private GapRun(){}
    public record Stage(int end,Drive drive){}
    public record Plan(Rig rig,double lift,int sub,List<Stage> list) {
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
            prime(rig,lift);
        }
        int last(){return list.getLast().end;}
        Drive at(int k){
            for(Stage t:list)if(k<t.end)return t.drive;
            return list.getLast().drive;
        }
        String text(){
            StringBuilder s=new StringBuilder("SLIT1 "+rig.n()+" "+rig.stop()+" "+rig.taper()+" "+rig.mu()+" "+rig.slope()+" "+lift+" "+sub+"\n");
            for(Stage t:list){
                Drive d=t.drive;
                s.append(t.end+" "+d.left()+" "+d.right()+" "+d.angle()+" "+d.belt()+" "+d.load()+" "+d.bath()+" "+(d.speed()==null?"FREE":d.speed())+"\n");
            }
            return s.toString();
        }
    }
    public static Plan parse(String s){
        List<String[]> lines=s.lines().map(String::strip).filter(k->!k.isBlank()&&!k.startsWith("#")).map(k->k.split("\\s+")).toList();
        if(lines.isEmpty()||lines.stream().anyMatch(x->x.length!=8)||!lines.getFirst()[0].equals("SLIT1"))
            throw new IllegalArgumentException("Need SLIT1 and eight entries per row");
        String[] h=lines.getFirst();
        Rig r=new Rig(Integer.parseInt(h[1]),num(h[2]),num(h[3]),num(h[4]),num(h[5]));
        List<Stage> schedule=new ArrayList<>();
        for(String[] a:lines.subList(1,lines.size()))
            schedule.add(new Stage(Integer.parseInt(a[0]),new Drive(num(a[1]),num(a[2]),num(a[3]),num(a[4]),num(a[5]),num(a[6]),a[7].equals("FREE")?null:num(a[7]))));
        return new Plan(r,num(h[6]),Integer.parseInt(h[7]),schedule);
    }
    static double num(String x){return Double.parseDouble(x);}
    public static final String PULSE="""
        SLIT1 64 0.00008 0 0.02 0.016 0 10
        40 180 0 0 0 0 48 FREE
        240 600 0 0 0 0 48 FREE
        480 0 0 0 0 0 15 FREE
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
            states.add(prime(p.rig,p.lift));
        }else{
            Plan a=parent.plan;
            if(!a.rig.equals(p.rig)||a.lift!=p.lift||a.sub!=p.sub||fork>parent.end())throw new IllegalArgumentException("Initial apparatus changed. Start a new calculation.");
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
                Budget b=s.sums();
                for(double v:new double[]{s.time(),s.lift(),s.top(),b.incoming(),b.expelled(),b.advected(),b.heating(),b.ports(),b.gravity(),b.shear(),b.normal(),b.loss(),b.seedNet(),b.westNet(),b.eastNet()})out.writeDouble(v);
                for(Slice a:s.cells()){out.writeDouble(a.seed());out.writeDouble(a.west());out.writeDouble(a.east());out.writeDouble(a.energy());}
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
            if(end<0||end>p.last()||in.available()!=(end+1L)*(120+32L*p.rig.n()))throw new IOException("Wrong record extent");
            List<State> all=new ArrayList<>();
            for(int k=0;k<=end;k++){
                double time=in.readDouble(),z=in.readDouble(),t=in.readDouble();
                Budget b=new Budget(in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble());
                Slice[] a=new Slice[p.rig.n()];
                for(int i=0;i<a.length;i++)a[i]=new Slice(in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble());
                State s=new State(time,z,t,a,b);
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
            w.write(cells?"tick,time_s,index,x_m,h_m,pressure_Pa,qL_m2s,qR_m2s,temp_C,bath_Wm2,initial_kg,left_kg,right_kg,origin_status\n":
                "tick,time_s,lift_m,top_C,mass_kg,pressure_N,rail_N,actuator_N,v_ms,in_kg,out_kg,thermal_J,heat_J,adv_J,spring_J,port_J,gravity_J,belt_J,normal_J,loss_J,initial_kg,left_kg,right_kg\n");
            for(int k=0;k<=j.end();k++){
                State s=j.s(k); Field f=j.field(k); Budget b=s.sums();
                if(!cells){
                    w.write(k+","+s.time()+","+s.lift()+","+s.top()+","+s.kg()+","+f.force()+","+f.reaction()+","+f.actuator()+","+f.speed()+","+b.incoming()+","+b.expelled()+","+s.thermal()+","+b.heating()+","+b.advected()+","+s.spring()+","+b.ports()+","+b.gravity()+","+b.shear()+","+b.normal()+","+b.loss()+","+s.total(0)+","+s.total(1)+","+s.total(2)+"\n");
                }else for(int i=0;i<r.n();i++){
                    Slice c=s.at(i);
                    double h=r.h(i,s.lift()),heat=2*K*(j.plan.at(k).bath()-c.temp())/h;
                    w.write(k+","+s.time()+","+i+","+(i+.5)*r.dx()+","+h+","+f.pressure()[i]+","+f.flux()[i]+","+f.flux()[i+1]+","+c.temp()+","+heat+","+c.seed()+","+c.west()+","+c.east()+",DONOR_GRID_SENSITIVE\n");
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
        Path file=out.resolve("history.gap");
        save(file,j);
        open(file);
        export(out.resolve("balance.csv"),j,false);
        export(out.resolve("slices.csv"),j,true);
        System.out.println("PASS "+HexFormat.of().formatHex(hash(encode(j)))+" solver_s "+seconds+" bytes "+Files.size(file));
    }
}
