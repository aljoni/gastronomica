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
public final class IslandRun {
    public enum Trial { FIRST, TURN, REVERSE, COOL, REHEAT, FREEZE, CONTACT, PORT, OBSTACLE, COLD, HEAT, LOAD }
    public record Plan(Trial trial,int n,int steps,double seconds,int fork,double a,double b,int m,double rate,double viscosity){
        public Plan(Trial trial,int n,int steps,double seconds,int fork,double a,double b,int m){
            this(trial,n,steps,seconds,fork,a,b,m,1,1);
        }
        public Plan(Trial trial,int n,int steps,double seconds,int fork,double a,double b){
            this(trial,n,steps,seconds,fork,a,b,18);
        }
        public Plan {
            if(!(rate>=0&&rate<=4&&viscosity>=.5&&viscosity<=2))throw new IllegalArgumentException("Rate ×0–4, viscosity ×0.5–2");
            if(trial==null||n<2||m<12||m%6!=0||steps<2||fork<0||fork>=steps||
               !(seconds/steps>=1e-5&&seconds/steps<=60))
                throw new IllegalArgumentException("n ≥ 2, film multiple of six ≥ 12, 10 µs to 60 s per record and valid switch required");
            if(trial==Trial.REHEAT&&(fork==0||2L*fork>=steps))
                throw new IllegalArgumentException("Reheat needs a decision strictly before halfway");
            boolean turn=trial==Trial.TURN||trial==Trial.REVERSE;
            if(!(a>=10&&a<=55&&(turn?b>=-5&&b<=5:b>=10&&b<=55)))
                throw new IllegalArgumentException("Bath 10–55 °C. For a turn use −5 to 5 degrees");
            if(64e6+pairBytes(n,steps,m)>.68*Runtime.getRuntime().maxMemory())
                throw new IllegalArgumentException("Allow more memory or reduce the grids or record count");
        }
        private static double pairBytes(int n,int steps,int m){
            return (1.+steps)*2*(2200+180.*n*n*n+64.*m*m);
        }
        void guiBudget(){
            if(3*pairBytes(n,steps,m)+128e6>.84*Runtime.getRuntime().maxMemory())
                throw new IllegalArgumentException("Allow space for three histories. Reduce intervals or mesh dimensions.");
        }
        boolean branchable(){return trial==Trial.TURN||trial==Trial.REVERSE||trial==Trial.COOL;}
        int shared(){return branchable()?fork:trial==Trial.REHEAT?2*fork:-1;}
        boolean tray(){return true;}
        boolean body(){return true;}
        boolean turn(){return trial==Trial.TURN||trial==Trial.REVERSE;}
        String units(){return turn()?"°":"°C";}
        String input(){return turn()?"Turn":"Bath";}
        String text(){return "ISLE-1 "+trial+" "+n+" "+steps+" "+seconds+" "+fork+" "+a+" "+b+" "+m+" "+rate+" "+viscosity;}
        double when(int i){return i*seconds/steps;}
        static Plan parse(String line){
            var k=line.strip().split("\\s+");
            if(k.length!=11||!k[0].equals("ISLE-1"))throw new IllegalArgumentException("Expected ISLE-1");
            return new Plan(Trial.valueOf(k[1]),Integer.parseInt(k[2]),Integer.parseInt(k[3]),
                Double.parseDouble(k[4]),Integer.parseInt(k[5]),Double.parseDouble(k[6]),
                Double.parseDouble(k[7]),Integer.parseInt(k[8]),Double.parseDouble(k[9]),Double.parseDouble(k[10]));
        }
        boolean evolve(int side){return side==1||trial!=Trial.CONTACT;}
        boolean freeze(int side){return side==1||trial!=Trial.FREEZE;}
        boolean obstacle(int side){return side==1&&trial==Trial.OBSTACLE;}
        IslandRig.Gate gate(int side){
            if(side==0&&trial==Trial.FIRST)return IslandRig.Gate.CLOSED;
            if(side==0&&trial==Trial.PORT)return IslandRig.Gate.EAST;
            return IslandRig.Gate.OPEN;
        }
        double bath(int i,int side){
            if(trial==Trial.COLD && side==0)return 15;
            if(turn() || (trial==Trial.COOL&&side==0) || i<=fork)return a;
            if(trial==Trial.REHEAT&&side==1&&i>2*fork)return a;
            return b;
        }
        double degrees(int i,int side){
            if(turn()&&side==1&&i>fork)return b;
            return trial==Trial.REVERSE||trial==Trial.OBSTACLE?3:0;
        }
    }
    static Plan example(Trial t){
        return switch(t){
            case TURN,REVERSE->new Plan(t,3,200,400,100,55,t==Trial.TURN?3:-3);
            case REHEAT->new Plan(t,3,270,810,90,55,15);
            case FREEZE->new Plan(t,3,240,720,80,55,15);
            default->new Plan(t,3,180,360,100,55,15);
        };
    }
    static MessageDigest hash(){
        try{return MessageDigest.getInstance("SHA-256");}catch(Exception e){throw new AssertionError(e);}
    }
    static String hex(byte[] h){return HexFormat.of().formatHex(h);}
    static byte[] fingerprint(Plan p){return hash().digest(p.text().getBytes(java.nio.charset.StandardCharsets.UTF_8));}
    static final class State {
        final boolean showTray=true;
        final IslandRig rig;
        final IslandBody s;
        final IslandFilm f;
        State(Plan p,byte[] source,int side){
            rig=source==null?new IslandRig(p.n,p.m,p.evolve(side),p.freeze(side),p.obstacle(side),1,false):IslandRig.restore(source);
            s=rig.body();f=rig.film();
            if(s.resolution()!=p.n||s.factor()!=1||!s.hasMemory()||s.evolving()!=p.evolve(side)||
               f.nx()!=p.m||f.freeze()!=p.freeze(side)||f.obstacle()!=p.obstacle(side)||rig.compensated()||
               (p.gate(side)==IslandRig.Gate.CLOSED&&f.mass()!=0))throw new IllegalArgumentException("Incompatible pan");
        }
        byte[] record(){return rig.checkpoint();}
        double time(){return rig.time();}
        void advance(Plan p,int index,boolean changed){
            int side=changed?1:0;
            double x=9.81*StrictMath.sin(StrictMath.toRadians(p.degrees(index,side)));
            rig.advance(p.when(index)-p.when(index-1),p.bath(index,side),x,0,p.gate(side),IslandRig.ACCESS*p.rate,p.trial==Trial.LOAD&&changed?30:0,.25,
                p.viscosity,p.trial==Trial.HEAT&&changed?.8:0,p.trial==Trial.LOAD&&changed);
        }
    }
    record Pair(byte[] a,byte[] b,byte[] proof){}
    final Plan p;
    private final ArrayList<Pair> frames=new ArrayList<>();
    IslandRun(Plan spec){p=spec;}
    int last(){return frames.size()-1;}
    byte[] proof(){return last()<0?fingerprint(p):frames.getLast().proof;}
    byte[] at(int i,int side){Pair pair=frames.get(i);return side==0?pair.a:pair.b;}
    State state(int i,int side){return new State(p,at(i,side),side);}
    void append(byte[] first,byte[] second){
        MessageDigest h=hash();h.update(proof());h.update(hash().digest(first));h.update(hash().digest(second));
        frames.add(new Pair(first,second,h.digest()));
    }
    static Plan read(Path path)throws IOException {
        if(Files.size(path)>512)throw new IOException("Expected small ISLE-1 project");
        return Plan.parse(Files.readString(path));
    }
    // Restart B from the exact parent A at decision. Preserve prior history in the caller.
    static IslandRun branch(IslandRun parent,Plan q){
        Plan old=parent.p;
        if(!old.branchable()||old.m!=q.m || old.n!=q.n || old.trial!=q.trial || old.seconds!=q.seconds || old.steps!=q.steps ||
                old.rate!=q.rate||old.viscosity!=q.viscosity||old.a!=q.a || parent.last()<q.fork)throw new IllegalArgumentException("Keep arm A and grid unchanged to branch");
        var child=new IslandRun(q);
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
            if((i>0 && state.f.ax()!=9.81*StrictMath.sin(StrictMath.toRadians(p.degrees(i,arm))))||state.f.ay()!=0||state.time()!=expectedClock||state.f.time()!=expectedClock||!Arrays.equals(state.record(),at(i,arm)))
                throw new IOException("Noncanonical state or clock at "+i);
        }
    }
    static IslandRun resume(Plan plan,Path journal)throws IOException{
        Files.createDirectories(journal);
        var run=new IslandRun(plan);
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
            out.writeUTF("ISLAND-1");out.writeUTF(p.text());
            for(int i=0;i<=last();i++)writePair(out,i);
        }
        Files.move(tmp,path);
    }
    static IslandRun load(Path path)throws IOException{return load(path,false);}
    static IslandRun load(Path path,boolean interactive)throws IOException{
        try(var d=input(path)){
            if(!d.readUTF().equals("ISLAND-1"))throw new IOException("Unknown history");
            var run=new IslandRun(Plan.parse(d.readUTF()));
            if(interactive)run.p.guiBudget();
            int len=new State(run.p,null,0).record().length;
            for(int i=0;i<=run.p.steps;i++)run.accept(d,len);
            if(d.read()!=-1)throw new IOException("Extra bytes");
            return run;
        }
    }
    static void table(IslandRun run,Path file)throws IOException{
        var temp=Files.createTempFile(file.toAbsolutePath().getParent(),"table-",".part");
        try(var w=Files.newBufferedWriter(temp)){
            w.write(IslandStudies.HEADER+",checkpoint_sha256\n");
            for(int i=0;i<=run.last();i++)for(int side=0;side<=1;side++)
                w.write(IslandStudies.line(side==0?"A":"B",run.state(i,side).rig)+","+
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
            Path movie=dest.resolve("record.gisland");
            if(Files.notExists(movie))run.save(movie);
            byte[] seal=run.proof();run=null;
            var repeat=load(movie);
            if(!Arrays.equals(seal,repeat.proof()))throw new IOException("Different saved result");
            table(repeat,dest.resolve("observations.csv"));
            System.out.println("Reopened "+Files.size(movie)+" bytes");
        }
    }
}
