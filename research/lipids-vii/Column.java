import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import org.gastronomica.ConfinedColumn;
import org.gastronomica.ConfinedColumn.*;

/** Lipids VII isothermal column, all output SI except dimensionless strains and counts. */
public final class Column {
    static final double H=.004,A=.0001;
    static final String VERSION="VII.column.1";
    static final List<String> cases=List.of("base","restricted","sealed","drained","fixed","constant",
        "layered","scaled","calibrated","linear","stiff","flat","lessPore","narrow");
    final String name;
    final int n;
    final double dt,scale;
    final ConfinedColumn model;
    final Receiver receiver;
    final Law[] laws;
    final boolean fixed;
    Column(String name,int n,double dt){
        if(!cases.contains(name) || n<1 || n>Integer.MAX_VALUE-10 || !(360+dt>360 && dt<=1 &&
                1/dt==Math.rint(1/dt) && Math.scalb(dt,-Math.getExponent(dt))==1))
            throw new IllegalArgumentException("invalid setup");
        // Conservative admission estimate, including a large JSON row. The caller chooses the JVM budget.
        if(16L*1024*1024+1024L*n>Runtime.getRuntime().maxMemory())
            throw new IllegalArgumentException("estimated working set exceeds configured heap");
        this.n=n;
        this.name=name;
        this.dt=dt;
        boolean linear=name.equals("linear"), direct=name.equals("constant");
        boolean flat=name.equals("flat") || name.equals("lessPore");
        fixed=linear || name.equals("fixed");
        scale=name.equals("scaled") || name.equals("calibrated") ? 2 : 1;
        laws=new Law[n];
        for(int i=0;i<n;i++){
            boolean last=name.equals("layered") && 4*i>=3*n;
            laws[i]=new Law(name.equals("lessPore")?.75:.941,40000*scale*(last?1.5:1),linear?0:7,
                (direct?1.84e-12:9.78e-12)*(last?.5:1)/scale,linear||direct||flat?0:18.72);
        }
        receiver=linear||name.equals("drained") ? new Receiver(0,0,0) :
                new Receiver((name.equals("stiff")?1e-12:2e-12)/scale,30e-9,
                        name.equals("narrow")?4e12:1e12*scale);
        model=new ConfinedColumn(H,A,laws,receiver,!fixed);
    }
    double load(double t){
        if(name.equals("linear")) return 1000;
        return scale*(t<20?375*t:t<=160?7500:t<180?7500-230*(t-160):2900);
    }
    double outlet(double t,int change,int percent){
        if(receiver.compliance()==0 || name.equals("sealed")) return 0;
        double normal=1e-13/scale;
        if(t<=change) return normal;
        return (name.equals("calibrated")?1e-13:normal)*percent/100;
    }

    // No object deserialisation. Only an intact parent in the base protocol can branch.
    byte[] encode(State s) throws Exception {
        var buf=new ByteArrayOutputStream();
        try(var out=new DataOutputStream(buf)){
            out.writeUTF(VERSION+" "+name+" "+n+" "+dt);
            for(double d:new double[]{s.seconds(),s.load(),s.pressure(),s.bath(),s.work(),s.drag(),s.integrationLoss()})
                out.writeDouble(d);
            for(double e:s.compression()) out.writeDouble(e);
            out.write(MessageDigest.getInstance("SHA-256").digest(buf.toByteArray()));
        }
        return buf.toByteArray();
    }
    State read(Path f) throws Exception {
        if(!name.equals("base") || Files.size(f)!=encode(model.start()).length)
            throw new IOException("wrong parent");
        var b=Files.readAllBytes(f);
        try(var in=new DataInputStream(new ByteArrayInputStream(b))){
            in.readUTF();
            double t=in.readDouble(),p=in.readDouble(),r=in.readDouble(),m=in.readDouble();
            double w=in.readDouble(),d=in.readDouble(),z=in.readDouble();
            double[] e=new double[n];
            for(int i=0;i<n;i++) e[i]=in.readDouble();
            var s=new State(t,p,e,r,m,w,d,z);
            if(!Arrays.equals(b,encode(s)) || t%5!=0 || t>=360 || p!=load(t)
              || !(Math.abs(model.residual(s))<1e-15 && Math.abs(model.energy(s)+d+z-w)<1e-11))
                throw new IOException("checkpoint checksum, protocol or ledger");
            return s;
        }
    }
    String record(Step step, State prev, double g){
        State s=step.state();
        double[] p=new double[n],r=new double[n];
        double u=0,vol=0;
        for(int i=0;i<n;i++){
            p[i]=s.load()-laws[i].stress(s.at(i));
            r[i]=H/n*(fixed?1:1-prev.at(i))/(2*A*laws[i].hydraulic(prev.at(i)));
            u+=H/n*s.at(i);
            vol+=H*A/n*(laws[i].porosity()-s.at(i));
        }
        return "{\"t\":"+s.seconds()+",\"load\":"+s.load()+",\"u\":"+u+",\"liquid\":"+vol+
          ",\"pw\":"+s.pressure()+",\"stored\":"+receiver.compliance()*s.pressure()+",\"bath\":"+s.bath()+
          ",\"out\":"+step.drain()+",\"G\":"+g+",\"work\":"+s.work()+",\"elastic\":"+model.energy(s)+
          ",\"drag\":"+s.drag()+",\"loss\":"+s.integrationLoss()+",\"errV\":"+model.residual(s)+
          ",\"errW\":"+(s.work()-model.energy(s)-s.drag()-s.integrationLoss())+
          ",\"old\":"+Arrays.toString(prev.compression())+
          ",\"e\":"+Arrays.toString(s.compression())+",\"p\":"+Arrays.toString(p)+
          ",\"q\":"+Arrays.toString(step.rate())+",\"r\":"+Arrays.toString(r)+"}";
    }
    void simulate(Path root,State s,int change,int percent,boolean save,boolean resumed) throws Exception {
        double v=0,w=0,local=0;
        int it=0;
        try(var out=Files.newBufferedWriter(root.resolve("frames.jsonl"),StandardOpenOption.CREATE_NEW)){
            if(!resumed) {
                out.write(record(new Step(s,new double[n+1],0,0,0),s,outlet(0,change,percent))+"\n");
                if(save) checkpoint(root,s);
            }
            while(s.seconds()<360){
                State prev=s;
                double t=s.seconds()+dt,g=outlet(t,change,percent);
                Step step=model.advance(s,dt,load(t),g);
                s=step.state();
                it=Math.max(it,step.iterations());
                v=Math.max(v,Math.abs(model.residual(s)));
                w=Math.max(w,Math.abs(s.work()-model.energy(s)-s.drag()-s.integrationLoss()));
                local=Math.max(local,step.maxBalanceVolume());
                if(!(v<1e-15 && w<1e-11)) throw new ArithmeticException("ledger drift at "+t);
                if(t%5==0){
                    out.write(record(step,prev,g)+"\n");
                    if(save && t<360) checkpoint(root,s);
                }
            }
        }
        Files.writeString(root.resolve("audit.json"),"{\"model\":\""+VERSION+"\",\"case\":\""+name+
            "\",\"n\":"+n+",\"dt\":"+dt+",\"switch_s\":"+change+",\"percent\":"+percent+
            ",\"maxVolumeError\":"+v+",\"maxWorkError\":"+w+",\"maxCellError\":"+local+
            ",\"maxIterations\":"+it+"}\n",StandardOpenOption.CREATE_NEW);
    }
    void checkpoint(Path root,State s) throws Exception {
        Files.write(root.resolve((int)s.seconds()+".col"),encode(s),StandardOpenOption.CREATE_NEW);
    }
    void bench(int runs) {
        long total=0;
        for(int a=-2;a<runs;a++){
            long start=System.nanoTime();
            var s=model.start();
            while(s.seconds()<360){
                double t=s.seconds()+dt;
                s=model.advance(s,dt,load(t),outlet(t,60,100)).state();
            }
            long wall=System.nanoTime()-start;
            if(a>=0) System.out.println(n+","+dt+","+wall+","+s.bath()+","+model.residual(s));
            total+=wall;
        }
        if(total<=0) throw new AssertionError();
    }
    public static void main(String[] args) throws Exception {
        if(args[0].equals("resume")){
            var c=new Column("base",32,.25);
            var s=c.read(Path.of(args[1]));
            int percent=Integer.parseInt(args[2]);
            if(percent<0 || percent>400) throw new IllegalArgumentException("outlet 0 to 400 percent");
            c.simulate(Files.createDirectory(Path.of(args[3])),s,(int)s.seconds(),percent,false,true);
            return;
        }
        var c=new Column(args[0],Integer.parseInt(args[1]),Double.parseDouble(args[2]));
        if(args[3].equals("bench")){ c.bench(5); return; }
        int percent=c.name.equals("restricted")?10:100;
        c.simulate(Files.createDirectory(Path.of(args[3])),c.model.start(),60,percent,
            c.name.equals("base") && c.n==32 && c.dt==.25,false);
    }
}
