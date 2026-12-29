package org.gastronomica.research;

import org.gastronomica.*;
import java.util.*;
import java.nio.file.*;
import java.io.*;
import java.security.*;
import java.util.concurrent.CancellationException;
import java.util.function.IntConsumer;
import java.util.zip.*;

/** Scientific chronology. No presentation parameters or graphical dependencies. */
public final class MemoryRun {
    public enum Trial { MEMORY, VALVE, COOL, SEALED, PRESS, CYCLES }
    public record Plan(Trial trial,int n,int steps,double seconds,int fork,double a,double b){
        public Plan {
            if(n<2||steps<2||fork<0||fork>=steps||!(seconds>0&&seconds/steps>=1e-5&&seconds/steps<=60))
                throw new IllegalArgumentException("Check grid, duration (10 µs to 60 s per interval) and decision");
            if(trial==Trial.CYCLES&&fork==0)throw new IllegalArgumentException("Require a positive half-cycle");
            double lo=trial==Trial.PRESS?0:10,hi=trial==Trial.PRESS?80:55;
            if(!(a>=lo&&b>=lo&&a<=hi&&b<=hi))throw new IllegalArgumentException("Use "+lo+" to "+hi);
            if(64e6+pairBytes(n,steps)>.68*Runtime.getRuntime().maxMemory())
                throw new IllegalArgumentException("Reduce grids or records, or allocate more memory");
        }
        private static double pairBytes(int n,int steps){return (1.+steps)*2*(9500+180.*n*n*n);}
        void guiBudget(){
            if(3*pairBytes(n,steps)+128e6>.84*Runtime.getRuntime().maxMemory())
                throw new IllegalArgumentException("Allow space for three histories. Reduce intervals or n, or use a larger heap.");
        }
        boolean branchable(){return trial==Trial.COOL||trial==Trial.SEALED||trial==Trial.PRESS;}
        int shared(){return branchable()||trial==Trial.CYCLES?fork:-1;}
        boolean memory(int side){return trial!=Trial.MEMORY||side==1;}
        boolean drain(int side){return trial==Trial.COOL||trial==Trial.VALVE&&side==1;}
        boolean tray(){return drain(1);}
        boolean body(){return true;}
        String units(){return trial==Trial.PRESS?"Pa":"°C";}
        String input(){return trial==Trial.PRESS?"Load":"Base";}
        String text(){return "MEM-1 "+trial+" "+n+" "+steps+" "+seconds+" "+fork+" "+a+" "+b;}
        double when(int i){return i*seconds/steps;}
        static Plan parse(String line){
            var k=line.strip().split("\\s+");
            if(k.length!=8||!k[0].equals("MEM-1"))throw new IllegalArgumentException("Expected MEM-1");
            return new Plan(Trial.valueOf(k[1]),Integer.parseInt(k[2]),Integer.parseInt(k[3]),
                Double.parseDouble(k[4]),Integer.parseInt(k[5]),Double.parseDouble(k[6]),Double.parseDouble(k[7]));
        }
    }
    static Plan example(Trial t){
        return switch(t){
            case PRESS->new Plan(t,3,120,120,60,40,0);
            case CYCLES->new Plan(t,3,240,480,60,55,15);
            default->new Plan(t,3,180,360,90,55,15);
        };
    }
    static MessageDigest hash(){
        try{return MessageDigest.getInstance("SHA-256");}catch(Exception e){throw new AssertionError(e);}
    }
    static String hex(byte[] h){return HexFormat.of().formatHex(h);}
    static byte[] fingerprint(Plan p){return hash().digest(p.text().getBytes(java.nio.charset.StandardCharsets.UTF_8));}
    static final class State {
        final boolean showTray;
        final MemoryRig rig;
        final MemoryBody s;
        final GravityFilm f;
        State(Plan p,byte[] source,int side){
            showTray=p.tray();
            rig=source==null?new MemoryRig(p.n,p.memory(side),true,1,16):MemoryRig.restore(source);
            s=rig.body();f=rig.film();
            if(!s.conforms(p.n,p.memory(side))||f.nx()!=16||!p.drain(side)&&f.mass()!=0)
                throw new IllegalArgumentException("Incompatible apparatus");
        }
        byte[] record(){return rig.checkpoint();}
        double time(){return rig.time();}
        void advance(Plan p,int index,boolean changed){
            boolean alternate=switch(p.trial){
                case MEMORY,VALVE->index>p.fork;
                case CYCLES->changed&&((index-1)/p.fork)%2!=0;
                default->changed&&index>p.fork;
            };
            double u=alternate?p.b:p.a;
            rig.advance(p.when(index)-p.when(index-1),p.trial==Trial.PRESS?15:u,
                    p.trial==Trial.PRESS?u:0,p.drain(changed?1:0)?MemoryRig.ACCESS:0,.25);
        }
    }
    record Pair(byte[] a,byte[] b,byte[] proof){}
    final Plan p;
    private final ArrayList<Pair> frames=new ArrayList<>();
    MemoryRun(Plan spec){p=spec;}
    int last(){return frames.size()-1;}
    byte[] proof(){return last()<0?fingerprint(p):frames.getLast().proof;}
    byte[] at(int i,int side){Pair pair=frames.get(i);return side==0?pair.a:pair.b;}
    State state(int i,int side){return new State(p,at(i,side),side);}
    void append(byte[] first,byte[] second){
        MessageDigest h=hash();h.update(proof());h.update(hash().digest(first));h.update(hash().digest(second));
        frames.add(new Pair(first,second,h.digest()));
    }
    static Plan read(Path path)throws IOException {
        if(Files.size(path)>512)throw new IOException("Expected small MEM-1 project");
        return Plan.parse(Files.readString(path));
    }
    // Restart B from the exact parent A at decision. Preserve prior history in the caller.
    static MemoryRun branch(MemoryRun parent,Plan q){
        Plan old=parent.p;
        if(!old.branchable()||old.n!=q.n || old.trial!=q.trial || old.seconds!=q.seconds || old.steps!=q.steps ||
                old.a!=q.a || parent.last()<q.fork)throw new IllegalArgumentException("Keep arm A and grid unchanged to branch");
        var child=new MemoryRun(q);
        for(int i=0;i<=q.fork;i++)child.append(parent.at(i,0),parent.at(i,0));
        return child;
    }
    void calculate(int until,IntConsumer update,Path journal)throws IOException {
        if(until<last()||until>p.steps)throw new IllegalArgumentException("Record range");
        State one=new State(p,last()<0?null:at(last(),0),0),two=last()>p.shared()?state(last(),1):null;
        for(int i=last()+1;i<=until;i++){
            if(Thread.currentThread().isInterrupted())throw new CancellationException();
            if(i>0)one.advance(p,i,false);
            if(i>p.shared()){
                if(two==null)two=new State(p,i==0?null:at(i-1,0),1);
                if(i>0)two.advance(p,i,true);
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
        if(i>p.shared()){out.writeInt(f.b.length);out.write(f.b);}
        out.write(f.proof);
    }
    static DataInputStream input(Path path)throws IOException{
        return new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(path))));
    }
    private static byte[] block(DataInputStream in,int length)throws IOException{
        if(in.readInt()!=length)throw new IOException("Unexpected solver state length");
        byte[] b=new byte[length];in.readFully(b);return b;
    }
    private double expectedClock;
    private void accept(DataInputStream in,int len)throws IOException{
        int i=last()+1;
        byte[] a=block(in,len),b=i<=p.shared()?a:block(in,len);
        if(i>0){
            double dt=p.when(i)-p.when(i-1);
            int parts=(int)Math.ceil(dt/.25);
            for(int k=0;k<parts;k++)expectedClock+=dt/parts;
        }
        append(a,b);
        if(!Arrays.equals(proof(),in.readNBytes(32)))throw new IOException("History fingerprint at "+i);
        for(int arm=0;arm<2;arm++){
            var state=state(i,arm);
            if(i==0&&!Arrays.equals(at(i,arm),new State(p,null,arm).record()))throw new IOException("Initial conditions");
            if(state.time()!=expectedClock||state.f.time()!=expectedClock||!Arrays.equals(state.record(),at(i,arm)))
                throw new IOException("Noncanonical state or clock at "+i);
        }
    }
    static MemoryRun resume(Plan plan,Path journal)throws IOException{
        Files.createDirectories(journal);
        var run=new MemoryRun(plan);
        int len=new State(plan,null,0).record().length;
        for(int i=0;i<=plan.steps;i++){
            var path=entry(journal,i);
            if(Files.notExists(path)){
                for(int j=i+1;j<=plan.steps;j++)if(Files.exists(entry(journal,j)))throw new IOException("Journal gap");
                break;
            }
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
            out.writeUTF("MEMORY-1");out.writeUTF(p.text());
            for(int i=0;i<=last();i++)writePair(out,i);
        }
        Files.move(tmp,path);
    }
    static MemoryRun load(Path path)throws IOException{return load(path,false);}
    static MemoryRun load(Path path,boolean interactive)throws IOException{
        try(var d=input(path)){
            if(!d.readUTF().equals("MEMORY-1"))throw new IOException("Unknown history");
            var run=new MemoryRun(Plan.parse(d.readUTF()));
            if(interactive)run.p.guiBudget();
            int len=new State(run.p,null,0).record().length;
            for(int i=0;i<=run.p.steps;i++)run.accept(d,len);
            if(d.read()!=-1)throw new IOException("Extra bytes");
            return run;
        }
    }
    static void table(MemoryRun run,Path file)throws IOException{
        var temp=Files.createTempFile(file.toAbsolutePath().getParent(),"table-",".part");
        try(var w=Files.newBufferedWriter(temp)){
            w.write(Histories.HEADER+",checkpoint_sha256\n");
            for(int i=0;i<=run.last();i++)for(int side=0;side<=1;side++)
                w.write(Histories.line(side==0?"A":"B",run.state(i,side).rig)+","+
                    hex(hash().digest(run.at(i,side)))+"\n");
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
            Path movie=dest.resolve("record.gmem");
            if(Files.notExists(movie))run.save(movie);
            byte[] seal=run.proof();run=null;
            var repeat=load(movie);
            if(!Arrays.equals(seal,repeat.proof()))throw new IOException("Different saved result");
            table(repeat,dest.resolve("observations.csv"));
            System.out.println("Reopened "+Files.size(movie)+" bytes");
        }
    }
}
