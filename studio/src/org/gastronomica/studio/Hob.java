package org.gastronomica.research;

import org.gastronomica.*;
import java.io.*;
import java.util.*;
import java.nio.file.*;
import java.security.*;
import java.util.concurrent.CancellationException;
import java.util.function.IntConsumer;
import static java.lang.Math.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** HOB1: one-second observations, full physical checkpoints, replay integrity. */
public final class Hob {
    private Hob(){}
    static void need(boolean test,String why){if(!test)throw new IllegalArgumentException(why);}
    public enum Kind { EMPTY, COLUMN, OIL, TILE, FLOOR }
    public record Drive(int end,double watts,boolean ring,double tilt) {
        public Drive { need(end>0 && watts>=0 && watts<=400 && abs(tilt)<=5,"Use ascending positive seconds, 0–400 W and ±5°"); }
    }
    public record Plan(Kind kind,int rings,int n,int steps,double initial,double sample,
                       double ml,double a,double b,double c,double contact,double latent,double rate,List<Drive> stages) {
        public Plan {
            stages=List.copyOf(stages);
            need(kind!=null && rings>=2 && n>=2 && steps>=1 && !stages.isEmpty(),"Positive grid, substeps and stages required");
            need(initial>=10 && initial<=100 && sample>=0 && sample<=45 && ml>0 && ml<=4 &&
                 contact>=0 && contact<=1000 && latent>=0 && latent<=200 && rate>=0 && rate<=4,"Check initial values, contact, heat and supply");
            new Bridge.Curve(a/1000,b/1000,c/1000);
            int t=0;
            for(Drive d:stages){
                need(d.end>t && (kind==Kind.OIL || d.tilt==0),"Stages must increase. Tilt belongs to the free oil study");
                t=d.end;
            }
            if(kind==Kind.FLOOR)need(steps>=4,"Direct floor requires at least four steps/s");
            if(kind==Kind.TILE || kind==Kind.FLOOR)need(sample==15 && initial<=55,"Synthetic body starts at 15 °C. Use a pan temperature of 10–55 °C.");
            if(kind==Kind.COLUMN)need(initial<=45 && sample<=initial,"Select warmer metal up to 45 °C");
            if(kind==Kind.OIL)need(n>=8 && initial>=35 && initial<=65,"Oil needs 35–65 °C and at least 8 cells");
            double budget=(2048+8.*rings+switch(kind){
                case EMPTY -> 0; case COLUMN -> 8.*n;case OIL -> 8.*n*n;
                case FLOOR,TILE -> 190.*pow(n+1.,3)+160.*30*30;
            })*(1.+t);
            need(budget<Runtime.getRuntime().maxMemory()*.29,"Journal budget exceeded. Shorten, coarsen or use a larger heap");
        }
        int end(){return stages.getLast().end;}
        Drive at(int second){for(Drive d:stages)if(second<d.end)return d;return stages.getLast();}
        String head(){return "HOB1 "+kind+" "+rings+" "+n+" "+steps+" "+initial+" "+sample+" "+ml+" "+a+" "+b+" "+c+" "+contact+" "+latent+" "+rate;}
        String text(){StringBuilder s=new StringBuilder(head()+"\n"); for(Drive d:stages)s.append(d.end+" "+d.watts+" "+(d.ring?"Ring":"Centre")+" "+d.tilt+"\n");return s.toString();}
        Plan fork(int tick,double w,boolean ring,double tilt){
            need(tick>=0 && tick<end(),"Seek before the end");
            var v=new ArrayList<Drive>();
            for(Drive d:stages){
                if(d.end<=tick)v.add(d);
                else {if(tick>0 && (v.isEmpty()||v.getLast().end<tick))v.add(new Drive(tick,d.watts,d.ring,d.tilt));break;}
            }
            v.add(new Drive(end(),w,ring,tilt));
            return new Plan(kind,rings,n,steps,initial,sample,ml,a,b,c,contact,latent,rate,v);
        }
    }
    static Plan parse(String text){
        need(text.length()<65536,"Specification too large");
        String[] lines=text.strip().split("\\R");
        String[] f=lines[0].trim().split("\\s+");
        need(f.length==14 && f[0].equals("HOB1"),"Expected a HOB1 description");
        List<Drive> v=new ArrayList<>();
        for(int i=1;i<lines.length;i++){
            String[] d=lines[i].trim().split("\\s+");
            need(d.length==4 && (d[2].equals("Ring")||d[2].equals("Centre")),"Expected end seconds, watts, Ring or Centre, degrees");
            v.add(new Drive(Integer.parseInt(d[0]),Double.parseDouble(d[1]),d[2].equals("Ring"),Double.parseDouble(d[3])));
        }
        double[] x=Arrays.stream(f,5,14).mapToDouble(Double::parseDouble).toArray();
        return new Plan(Kind.valueOf(f[1]),Integer.parseInt(f[2]),Integer.parseInt(f[3]),Integer.parseInt(f[4]),x[0],x[1],x[2],x[3],x[4],x[5],x[6],x[7],x[8],v);
    }
    static final String[] TRIALS={"Release","Retain","Residual","Centre","Ring","Column","Warmer","Level","Olive","Canola","Safflower","Reverse","Matched","Direct","Closed"};
    static Plan example(String name){
        String mu=switch(name){
            case "Safflower" -> "35.27 22.32 14.87";
            case "Canola" -> "42.49 25.79 17.21";
            default -> "46.29 27.18 18.07";};
        return parse("HOB1 "+switch(name){
            case "Direct","Closed" -> "FLOOR 64 4 4 49 15 1.6 "+mu+" 200 105 "+(name.equals("Direct")?"1":"0")+"\n180 32 Centre 0\n360 0 Centre 0";
            case "Release","Retain" -> "TILE 64 4 4 49 15 1.6 "+mu+" 200 105 "+(name.equals("Release")?"1":"0")+"\n180 32 Centre 0\n360 0 Centre 0";
            case "Centre","Ring" -> "EMPTY 64 16 10 22 18 1.6 "+mu+" 200 105 1\n90 180 "+name+" 0\n180 0 Centre 0";
            case "Matched" -> "COLUMN 64 16 20 38 12 1.6 "+mu+" 200 105 1\n60 34 Ring 0\n120 9.471606772392988 Ring 0\n180 28.528393227607012 Ring 0";
            case "Column","Warmer" -> "COLUMN 64 16 20 38 "+(name.equals("Column")?"12":"18")+" 1.6 "+mu+" 200 105 1\n180 24 Ring 0";
            case "Residual" -> "COLUMN 64 16 20 38 12 1.6 "+mu+" 200 105 1\n120 0 Ring 0";
            case "Canola","Olive","Safflower","Level","Reverse" -> "OIL 64 64 10 38 18 1.6 "+mu+" 200 105 1\n30 70 Centre "+(name.equals("Level")?0:2.5)+"\n60 70 Centre "+(name.equals("Reverse")?-2.5:name.equals("Level")?0:2.5);
            default -> throw new IllegalArgumentException("Unknown trial");
        });
    }
    static void array(DataOutputStream out,double[] a)throws IOException{for(double v:a)out.writeDouble(v);}
    static double[] array(DataInputStream in,int n)throws IOException{double[] x=new double[n];for(int j=0;j<n;j++)x[j]=in.readDouble();return x;}
    static final double PATCH=.06/sqrt(PI);
    static final class State {
        final Plan p;
        PanHeat pan;
        IslandRig rig;
        PanSample column;
        PanOil oil;
        PanPatch patchMap;
        double[] local;
        double work,start,angle;
        int tick;
        State(Plan plan){
            p=plan;pan=new PanHeat(p.rings,p.initial);
            if(p.kind==Kind.FLOOR)patchMap=PanPatch.of(p.rings);
            switch(p.kind){
                case EMPTY -> {}
                case COLUMN -> column=new PanSample(p.n,p.sample,p.latent*1000,p.contact);
                case FLOOR,TILE -> rig=new IslandRig(p.n,30,true,true,false,1,false);
                case OIL -> {
                    oil=new PanOil(p.n,new double[]{p.a/1000,p.b/1000,p.c/1000},0);
                    oil.seed(p.ml*1e-6,.032,0,0);
                    local=new double[p.n*p.n];start=oil.potential(0);
                }
            }
        }
        double localT(int i){
            int n=p.n;
            return pan.at(min(.1,.2*hypot((i%n+.5)/n-.5,(i/n+.5)/n-.5)));
        }
        void advance(){
            Drive d=p.at(tick);
            if(oil!=null && angle!=d.tilt){work+=oil.potential(d.tilt)-oil.potential(angle);angle=d.tilt;}
            double dt=1./p.steps;
            for(int j=0;j<p.steps;j++){
                if(Thread.currentThread().isInterrupted())throw new CancellationException();
                double patch=0,q=0;
                if(column!=null){patch=PanSample.R;q=column.advance(dt,pan.average(patch));}
                double[] radial=null;
                if(patchMap!=null){
                    var exchange=rig.floorStep(dt,patchMap.read(pan.base()),IslandRig.ACCESS*p.rate);
                    radial=patchMap.watts(exchange,dt);
                }else if(rig!=null){
                    double prev=rig.heaterJ();patch=PATCH;
                    rig.advance(dt,pan.average(patch),0,0,IslandRig.Gate.OPEN,IslandRig.ACCESS*p.rate,0,.25);
                    q=(rig.heaterJ()-prev)/dt;
                }
                if(oil!=null){
                    for(int i=0;i<local.length;i++)local[i]=localT(i);
                    oil.advance(local,dt,angle);
                }
                if(radial!=null)pan.exchange(dt,d.watts,d.ring,22,radial);
                else pan.step(dt,d.watts,d.ring,22,patch,q);
                if(oil!=null || rig!=null || column!=null){
                    for(double t:pan.base())need(oil!=null?t>=35&&t<=65:rig!=null?t>=10&&t<=55:t>=0&&t<=45,"Base left the selected experiment's temperature window. Reduce the drive or duration.");
                }
            }
            tick++;audit();
        }
        double residual(){
            double other=0;
            if(rig!=null)other=rig.residual()+rig.heaterJ();
            if(column!=null)other=column.storedJ();
            return pan.residualJ()+pan.transferJ()-other;
        }
        double gravityError(){return oil==null?0:oil.potential(angle)+oil.loss()-start-work;}
        void audit(){
            need(abs(residual())<1e-6 && abs(pan.residualJ())<1e-6,"Heat inventory");
            if(oil!=null)need(abs(oil.volume()-p.ml*1e-6)<1e-14 && abs(gravityError())<1e-12,"Film inventory or work");
            if(rig!=null){rig.audit();need(abs(rig.time()-tick)<1e-7,"Tile clock");}
        }
        byte[] bytes(){
            try(var b=new ByteArrayOutputStream();var o=new DataOutputStream(b)){
                o.writeInt(tick);array(o,pan.base());o.writeDouble(pan.wall());o.writeDouble(pan.inputJ());o.writeDouble(pan.lossJ());o.writeDouble(pan.transferJ());array(o,pan.corrections());
                if(column!=null)array(o,column.state());
                if(oil!=null){array(o,oil.depth());o.writeDouble(oil.loss());o.writeLong(oil.steps());o.writeDouble(work);o.writeDouble(angle);}
                if(rig!=null)o.write(rig.checkpoint());
                return b.toByteArray();
            }catch(IOException ex){throw new UncheckedIOException(ex);}
        }
        static State restore(Plan p,byte[] data){
            State s=new State(p);
            try(var in=new DataInputStream(new ByteArrayInputStream(data))){
                s.tick=in.readInt();
                s.pan=PanHeat.restore(p.initial,array(in,p.rings),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),array(in,3));
                if(s.column!=null)s.column.restore(array(in,p.n));
                if(s.oil!=null){
                    s.oil.restore(array(in,p.n*p.n),in.readDouble(),in.readLong());
                    s.work=in.readDouble();s.angle=in.readDouble();
                }
                if(s.rig!=null)s.rig=IslandRig.restore(in.readAllBytes());
                need(s.tick>=0 && s.tick<=p.end() && in.read()==-1,"State extent");
                s.audit();return s;
            }catch(IOException ex){throw new UncheckedIOException(ex);}
        }
        double height(){
            if(rig==null)return column==null?0:PanSample.H;
            double[] a=rig.body().xyz();double h=0;for(int i=2;i<a.length;i+=3)h=max(h,a[i]);return h;
        }
        double mean(){
            if(column!=null)return Arrays.stream(column.temperatures()).average().orElseThrow();
            if(rig!=null)return Arrays.stream(rig.body().temperature()).average().orElseThrow();
            return pan.average(.1);
        }
        double index(){
            if(column!=null)return Arrays.stream(column.temperatures()).map(PanSample::progress).average().orElseThrow();
            if(rig!=null)return Arrays.stream(rig.body().phase()).average().orElseThrow();
            return Double.NaN;
        }
        double filmMl(){return oil!=null?oil.volume()*1e6:rig!=null?rig.film().mass()*1e6/IslandFilm.RHO:0;}
        double x(){
            if(oil==null)return Double.NaN;
            double[] h=oil.depth();double total=0,sum=0;
            for(int i=0;i<h.length;i++){total+=h[i];sum+=h[i]*((i%p.n+.5)/p.n-.5)*200;}
            return sum/total;
        }
    }
    static final class Record {
        final Plan p;
        final List<byte[]> states=new ArrayList<>();
        Record(Plan plan){p=plan;}
        int last(){return states.size()-1;}
        State frame(int i){return State.restore(p,states.get(i));}
        static Record run(Plan plan,Record from,int tick,int end,IntConsumer report){
            need(end<=plan.end() && tick>=0 && end>=tick,"Invalid branch or end time");
            Record r=new Record(plan);
            State s;
            if(from==null){need(tick==0,"An earlier journal is required");s=new State(plan);r.states.add(s.bytes());}
            else {
                need(tick<=from.last() && from.p.head().equals(plan.head()),"Initial experiment differs");
                for(int i=0;i<tick;i++){
                    Drive a=plan.at(i),b=from.p.at(i);
                    need(a.watts==b.watts && a.tilt==b.tilt && a.ring==b.ring,"Cannot change the recorded prefix");
                }
                r.states.addAll(from.states.subList(0,tick+1));s=r.frame(tick);
            }
            for(int i=tick;i<end;i++){s.advance();r.states.add(s.bytes());report.accept(i+1);}
            return r;
        }
        static Record run(Plan plan){return run(plan,null,0,plan.end(),i->{});}
        byte[] digest() {
            try{
                MessageDigest h=MessageDigest.getInstance("SHA-256");
                h.update(p.text().getBytes(UTF_8));for(byte[] b:states)h.update(b);
                return h.digest();
            }catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
        }
        void save(Path path)throws IOException{
            try(var out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(path,StandardOpenOption.CREATE_NEW)))){
                out.writeUTF(p.text());out.writeInt(last());
                for(byte[] state:states)out.write(state);
                out.write(digest());
            }
        }
        static Record open(Path path)throws IOException{
            try(var in=new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))){
                String header=in.readUTF();Plan plan=parse(header);int end=in.readInt();
                need(header.equals(plan.text()) && end>=0 && end<=plan.end(),"Invalid record header");
                Record r=new Record(plan);State s=new State(plan);
                for(int t=0;t<=end;t++){
                    if(t>0)s.advance();
                    byte[] b=s.bytes();
                    need(Arrays.equals(b,in.readNBytes(b.length)),"Replay differs at second "+t);
                    r.states.add(b);
                }
                need(Arrays.equals(r.digest(),in.readNBytes(32)) && in.read()==-1,"Truncated, modified or unsupported record");return r;
            }
        }
        void csv(Path path)throws IOException{
            try(var out=Files.newBufferedWriter(path,UTF_8,StandardOpenOption.CREATE_NEW)){
                out.write("s,axis_C,outer_C,wall_C,object_mean_or_floor_C,index,height_mm,film_mL,oil_x_mm,source_J,air_J,to_load_J,metal_J,balance_J,gravity_error_J,tilt_work_J,film_loss_J,net_tile_film_J,first_delivery_step_s\n");
                for(int i=0;i<=last();i++){
                    State s=frame(i);var m=s.pan;
                    out.write(i+","+m.at(0)+","+m.at(.1)+","+m.wall()+","+s.mean()+","+s.index()+","+s.height()*1000+","+s.filmMl()+","+s.x()+","+m.inputJ()+","+m.lossJ()+","+m.transferJ()+","+m.storedJ()+","+s.residual()+","+s.gravityError()+","+s.work+","+(s.oil==null?0:s.oil.loss())+","+(s.rig==null?0:s.rig.film().heat())+","+(s.rig==null?-1:s.rig.firstRelease())+"\n");
                }
            }
        }
    }
    static Plan read(Path path)throws IOException{
        need(Files.size(path)<65536,"Plan too large");return parse(Files.readString(path));
    }
    public static void main(String[] args)throws IOException{
        if(args.length==1 && args[0].equals("examples")){
            for(String name:TRIALS)Files.writeString(Path.of(name+".hob"),example(name).text(),StandardOpenOption.CREATE_NEW);
            return;
        }
        need(args.length==2 || args.length==4 || args.length==5,"input.hob newDir [parent.pan|- second [end]]");
        Plan p=read(Path.of(args[0]));
        Record parent=args.length>2&&!args[2].equals("-")?Record.open(Path.of(args[2])):null;
        long begin=System.nanoTime();
        var r=Record.run(p,parent,args.length>2?Integer.parseInt(args[3]):0,args.length==5?Integer.parseInt(args[4]):p.end(),i->{});
        double elapsed=(System.nanoTime()-begin)*1e-9;
        Path dest=Files.createDirectory(Path.of(args[1]));
        r.save(dest.resolve("history.pan"));r.csv(dest.resolve("summary.csv"));
        System.out.println(args[0]+" "+HexFormat.of().formatHex(r.digest())+" wall_s "+elapsed+" bytes "+Files.size(dest.resolve("history.pan")));
    }
}
