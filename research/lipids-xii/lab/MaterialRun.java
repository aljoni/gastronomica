package org.gastronomica.research;

import org.gastronomica.FreeLiquid;
import org.gastronomica.SoftBody;
import java.util.*;
import java.nio.file.*;
import java.io.*;
import java.security.*;
import java.util.concurrent.CancellationException;
import java.util.function.IntConsumer;
import java.util.zip.*;

/** Scientific chronology. No presentation parameters or graphical dependencies. */
public final class MaterialRun {
    public enum Trial { HEAT, PRESS, TILT, COLUMN }
    public record Plan(Trial trial,int n,int steps,double seconds,int fork,double a,double b){
        public Plan {
            boolean solid=trial==Trial.HEAT || trial==Trial.PRESS;
            if(n<(solid?2:4)||!solid&&n%2!=0 || steps<2 || fork<0 || fork>=steps ||
                    !(seconds>0 && seconds<=(solid?300:1)) || !(seconds/steps>=1e-6))
                throw new IllegalArgumentException("Check resolution, duration and decision record");
            double lo=switch(trial){case HEAT->10; case PRESS->0;default->-10;};
            double hi=switch(trial){case HEAT->55; case PRESS->80;default->10;};
            if(!(a>=lo && b>=lo && a<=hi && b<=hi))throw new IllegalArgumentException("Use "+lo+" to "+hi);
            // Conservative interactive planning, separate from headless Core grids.
            double estimate=64e6+pairBytes(trial,n,steps);
            if(estimate>Runtime.getRuntime().maxMemory()*.68)
                throw new IllegalArgumentException("Pair needs about "+Math.ceil(estimate/1e6)+" MB before working space. Reduce resolution or records, or increase JVM heap.");
        }
        private static double pairBytes(Trial trial,int n,int steps){
            double bytesPerUnit=switch(trial){case TILT->4100.;case COLUMN->1200.;default->180.;};
            return (1.+steps)*2*(4096+bytesPerUnit*n*n*n);
        }
        void guiBudget(){
            if(3*pairBytes(trial,n,steps)+128e6 > .84*Runtime.getRuntime().maxMemory())
                throw new IllegalArgumentException("Allow space for three histories. Reduce intervals or n, or use a larger heap.");
        }
        boolean body(){return trial==Trial.HEAT || trial==Trial.PRESS;}
        String units(){return switch(trial){case HEAT->"°C";case PRESS->"Pa";default->"°";};}
        String input(){return switch(trial){case HEAT->"Base";case PRESS->"Top load";default->"Tilt";};}
        String text(){return "GMAT-1 "+trial+" "+n+" "+steps+" "+seconds+" "+fork+" "+a+" "+b;}
        double when(int i){return i*seconds/steps;}
        static Plan parse(String line){
            var k=line.strip().split("\\s+");
            if(k.length!=8||!k[0].equals("GMAT-1"))throw new IllegalArgumentException("Expected GMAT-1");
            return new Plan(Trial.valueOf(k[1]),Integer.parseInt(k[2]),Integer.parseInt(k[3]),
                Double.parseDouble(k[4]),Integer.parseInt(k[5]),Double.parseDouble(k[6]),Double.parseDouble(k[7]));
        }
    }
    static Plan example(Trial t){
        return switch(t){
            case HEAT->new Plan(t,4,200,200,0,15,55);
            case PRESS->new Plan(t,4,120,120,60,80,0);
            case TILT->new Plan(t,4,50,.5,25,8,-8);
            case COLUMN->new Plan(t,4,60,.18,12,0,-8);
        };
    }
    static MessageDigest hash(){
        try{return MessageDigest.getInstance("SHA-256");}catch(Exception e){throw new AssertionError(e);}
    }
    static String hex(byte[] h){return HexFormat.of().formatHex(h);}
    static byte[] fingerprint(Plan p){return hash().digest(p.text().getBytes(java.nio.charset.StandardCharsets.UTF_8));}
    static final class State {
        final SoftBody s;
        final FreeLiquid f;
        State(Plan p,byte[] source){
            s=p.body()?(source==null?new SoftBody(p.n):SoftBody.restore(source)):null;
            f=p.body()?null:(source==null?new FreeLiquid(p.n,p.trial==Trial.COLUMN):FreeLiquid.restore(source));
            if(f!=null&&!f.conforms(p.n,p.trial==Trial.COLUMN))throw new IllegalArgumentException("Liquid configuration");
            if(s!=null&&!s.conforms(p.n))throw new IllegalArgumentException("Body configuration");
        }
        byte[] record(){return s!=null?s.checkpoint():f.checkpoint();}
        double time(){return s!=null?s.time():f.time();}
        void advance(Plan p,int index,boolean changed){
            double u=changed?p.b:p.a,dt=p.when(index)-p.when(index-1);
            if(s!=null)s.advance(dt,p.trial==Trial.HEAT?u:15,p.trial==Trial.PRESS?u:0);
            else f.advance(dt,u);
        }
    }
    record Pair(byte[] a,byte[] b,byte[] proof){}
    final Plan p;
    private final ArrayList<Pair> frames=new ArrayList<>();
    MaterialRun(Plan spec){p=spec;}
    int last(){return frames.size()-1;}
    byte[] proof(){return last()<0?fingerprint(p):frames.getLast().proof;}
    byte[] at(int i,int side){Pair pair=frames.get(i);return side==0?pair.a:pair.b;}
    State state(int i,int side){return new State(p,at(i,side));}
    void append(byte[] first,byte[] second){
        MessageDigest h=hash();h.update(proof());h.update(hash().digest(first));h.update(hash().digest(second));
        frames.add(new Pair(first,second,h.digest()));
    }
    static Plan read(Path path)throws IOException {
        if(Files.size(path)>512)throw new IOException("Expected small GMAT-1 project");
        return Plan.parse(Files.readString(path));
    }
    // Restart B from the exact parent A at decision. Preserve prior history in the caller.
    static MaterialRun branch(MaterialRun parent,Plan q){
        Plan old=parent.p;
        if(old.n!=q.n || old.trial!=q.trial || old.seconds!=q.seconds || old.steps!=q.steps ||
                old.a!=q.a || parent.last()<q.fork)throw new IllegalArgumentException("Keep arm A and grid unchanged to branch");
        var child=new MaterialRun(q);
        for(int i=0;i<=q.fork;i++)child.append(parent.at(i,0),parent.at(i,0));
        return child;
    }
    void calculate(int until,IntConsumer update,Path journal)throws IOException {
        if(until<last()||until>p.steps)throw new IllegalArgumentException("Record range");
        State one=new State(p,last()<0?null:at(last(),0)),two=last()>p.fork?state(last(),1):null;
        for(int i=last()+1;i<=until;i++){
            if(Thread.currentThread().isInterrupted())throw new CancellationException();
            if(i>0)one.advance(p,i,false);
            if(i>p.fork){
                if(two==null)two=state(p.fork,0);
                two.advance(p,i,true);
            }
            byte[] a=one.record(),b=two==null?a:two.record();
            append(a,b);
            if(journal!=null){
                Path tmp=Files.createTempFile(journal,"incomplete-",".part");
                try(var d=stream(tmp)){d.writeUTF(p.text());d.writeInt(i);writePair(d,i);}
                Files.move(tmp,entry(journal,i));
            }
            update.accept(i);
        }
    }
    static Path entry(Path journal,int i){return journal.resolve("step-"+i+".gstep");}
    static DataOutputStream stream(Path path)throws IOException{
        return new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(path))));
    }
    void writePair(DataOutputStream out,int i)throws IOException{
        Pair f=frames.get(i);
        out.writeInt(f.a.length);out.write(f.a);
        if(i>p.fork){out.writeInt(f.b.length);out.write(f.b);}
        out.write(f.proof);
    }
    static DataInputStream input(Path path)throws IOException{
        return new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(path))));
    }
    private static byte[] block(DataInputStream in,int length)throws IOException{
        if(in.readInt()!=length)throw new IOException("Unexpected solver state length");
        byte[] b=new byte[length];in.readFully(b);return b;
    }
    private void accept(DataInputStream in,int len)throws IOException{
        int i=last()+1;
        byte[] a=block(in,len),b=i<=p.fork?a:block(in,len);
        append(a,b);
        if(!Arrays.equals(proof(),in.readNBytes(32)))throw new IOException("History fingerprint at "+i);
        for(int arm=0;arm<2;arm++){
            var state=state(i,arm);
            if(i==0&&!Arrays.equals(at(i,arm),new State(p,null).record()))throw new IOException("Initial conditions");
            if(!(Math.abs(state.time()-p.when(i))<1e-9)||!Arrays.equals(state.record(),at(i,arm)))
                throw new IOException("Noncanonical state or clock at "+i);
        }
    }
    static MaterialRun resume(Plan plan,Path journal)throws IOException{
        Files.createDirectories(journal);
        var run=new MaterialRun(plan);
        int len=new State(plan,null).record().length;
        for(int i=0;i<=plan.steps;i++){
            var path=entry(journal,i);
            if(Files.notExists(path))break;
            try(var d=input(path)){
                if(!plan.text().equals(d.readUTF())||d.readInt()!=i)throw new IOException("Journal does not match");
                run.accept(d,len);
                if(d.read()!=-1)throw new IOException("Extra data");
            }
        }
        return run;
    }
    void save(Path path)throws IOException {
        if(last()!=p.steps)throw new IOException("Incomplete history");
        var tmp=Files.createTempFile(path.toAbsolutePath().getParent(),"recording-",".part");
        try(var out=stream(tmp)){
            out.writeUTF("GTAPE-1");out.writeUTF(p.text());
            for(int i=0;i<=last();i++)writePair(out,i);
        }
        Files.move(tmp,path);
    }
    static MaterialRun load(Path path)throws IOException{return load(path,false);}
    static MaterialRun load(Path path,boolean interactive)throws IOException{
        try(var d=input(path)){
            if(!d.readUTF().equals("GTAPE-1"))throw new IOException("Unknown history");
            var run=new MaterialRun(Plan.parse(d.readUTF()));
            if(interactive)run.p.guiBudget();
            int len=new State(run.p,null).record().length;
            for(int i=0;i<=run.p.steps;i++)run.accept(d,len);
            if(d.read()!=-1)throw new IOException("Extra bytes");
            return run;
        }
    }
    static void table(MaterialRun run,Path file)throws IOException{
        var temp=Files.createTempFile(file.toAbsolutePath().getParent(),"table-",".part");
        try(var w=Files.newBufferedWriter(temp)){
            w.write("arm,record,t_s,kg,heat_J,residual_J,height_or_marker_peak_m,contact_m2_or_marker_mean_x_m,mean_T_C,mean_cell_liquid_or_marker_origin,peak_compression_or_incoming_pressure_Pa,checkpoint_sha256\n");
            for(int i=0;i<=run.last();i++)for(int side=0;side<=1;side++){
                var z=run.state(i,side);var s=z.s;var f=z.f;
                double h=0,x=0;
                if(s==null){
                    var coords=f.xyz();
                    for(int j=0;j<coords.length;j+=3){x+=coords[j];h=Math.max(h,coords[j+2]);}
                    x/=coords.length/3;
                }
                w.write((side==0?"A":"B")+","+i+","+z.time()+","+(s!=null?s.mass():f.mass())+","+
                    (s!=null?s.heat():f.heat())+","+(s!=null?s.residual():f.residual())+","+
                    (s!=null?s.height():h)+","+(s!=null?s.contact():x)+","+
                    Arrays.stream(s!=null?s.temperature():f.temperature()).average().orElseThrow()+","+
                    Arrays.stream(s!=null?s.liquid():f.origin()).average().orElseThrow()+","+
                    Arrays.stream(s!=null?s.stress():f.pressure()).max().orElseThrow()+","+hex(hash().digest(run.at(i,side)))+"\n");
            }
        }
        if(Files.exists(file)){
            if(Files.mismatch(temp,file)!=-1)throw new IOException("Existing table differs");
            Files.delete(temp);
        }else Files.move(temp,file);
    }
    public static void main(String[] args)throws Exception{
        var plan=read(Path.of(args[0]));Path dest=Path.of(args[1]),journal=dest.resolve("journal");
        long start=System.nanoTime();
        var run=resume(plan,journal);
        System.out.println(plan.text()+" • resumed from "+run.last());
        run.calculate(args.length>2?Integer.parseInt(args[2]):plan.steps,i->{},journal);
        double wall=(System.nanoTime()-start)*1e-9;
        System.out.println(hex(run.proof())+" records through "+run.last()+" compute + journal s "+wall);
        if(run.last()==plan.steps){
            Path movie=dest.resolve("record.gtape");
            if(Files.notExists(movie))run.save(movie);
            byte[] seal=run.proof();run=null;
            var repeat=load(movie);
            if(!Arrays.equals(seal,repeat.proof()))throw new IOException("Different saved result");
            table(repeat,dest.resolve("observations.csv"));
            System.out.println("Reopened "+Files.size(movie)+" bytes");
        }
    }
}
