package org.gastronomica.research;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.function.IntConsumer;
import org.gastronomica.PoreVolume;
import static org.gastronomica.research.Column.*;

/** Versioned inputs and read-only recorded comparisons. No camera parameters. */
public final class VolumeRun {
    public static final String VERSION="GVOL-1";
    public static final String[] FIELDS={"Pore fill  %","Local  °C","Origin A  % of oil","Storage  Pa","Upward flux  mm/s","Base contact  %","Trace fill  %","Local detail  °C"};
    public static final String[] MODES={"Volume","Cut","Slice","Amber"};
    public static final double[] LO={0,30,0,0,-.30,0,0,32},HI={100,50,100,120,.30,100,8,36};
    public record Project(int n,int tilt,int heading,int turn,int bath,int start,int pressure) {
        public Project {
            new Plan(n,tilt,heading,turn,bath,start);
            if(pressure < -1||pressure>120||turn>32)throw new IllegalArgumentException("Protocol");
            if(pressure>=0&&(tilt!=0||heading!=0||turn!=16||bath!=48||start!=32))
                throw new IllegalArgumentException("Source protocol has fixed thermal and tilt settings");
        }
        public boolean feed(){return pressure>=0;}
        public long bytes(){
            return Math.addExact(64L<<20,Math.multiplyExact(2200L,Math.multiplyExact(n,Math.multiplyExact(n,n))));
        }
        public String text(){
            return VERSION+" "+PoreVolume.VERSION+"\n"+(feed()?"source "+n+" "+pressure:
                "tilt "+n+" "+tilt+" "+heading+" "+turn+" "+bath+" "+start)+"\n";
        }
        public String label(int side){
            if(feed())return side==0?"Closed supply":"Supply at "+pressure+" Pa";
            return side==0?"Hold "+tilt+"°":"Reverse at "+turn+" s";
        }
    }
    public static Project source(int n,int pressure){return new Project(n,0,0,16,48,32,pressure);}
    public static Project tilt(int n){return new Project(n,32,32,16,48,32,-1);}
    public record Input(Project spec,String proof){}
    public static Input load(Path path)throws IOException {
        if(!Files.isRegularFile(path)||Files.size(path)>4096)throw new IOException("Expected a small GVOL project");
        String[] lines=Files.readString(path).strip().split("\\R");
        if(lines.length<2||lines.length>3||!lines[0].equals(VERSION+" "+PoreVolume.VERSION))
            throw new IOException("Unknown experiment or solver version");
        String[] x=lines[1].split(" ");
        int[] u=Arrays.stream(x,1,x.length).mapToInt(Integer::parseInt).toArray();
        Project p;
        if(x[0].equals("source")&&u.length==2&&u[1]>=0)p=source(u[0],u[1]);
        else if(x[0].equals("tilt")&&u.length==6)p=new Project(u[0],u[1],u[2],u[3],u[4],u[5],-1);
        else throw new IOException("Unknown physical inputs");
        if(lines.length==3&&!lines[2].matches("[0-9a-f]{64}"))throw new IOException("Invalid verification line");
        return new Input(p,lines.length==3?lines[2]:"");
    }
    public record Frame(PoreVolume.Budget book,Press.Result donor,String row,int n,
                        double[] a,double[] b,double[] t,PoreVolume.Gravity g){
        Frame(PoreVolume v, Press.Result donor){
            this(v.audit(),donor,donor==null?line(v):Press.line(donor),v.size(),
                new double[v.size()*v.size()*v.size()], new double[v.size()*v.size()*v.size()],
                new double[v.size()*v.size()*v.size()],v.gravity());
            for(int i=0;i<t.length;i++){
                a[i]=v.originA(i);b[i]=v.originB(i);t[i]=v.temperature(i);
            }
        }
        public double kg(){return book.aKg()+book.bKg();}
        public double s(int i){return a[i]+b[i];}
        public double amountMg(int i){return s(i)*PHI*Math.pow(L/n,3)*OIL.rho()*1.e6;}
        public PoreVolume instantaneous(){
            return new PoreVolume(medium(48,1,120),n,L,g,a,b,t);
        }
        public VolumeView.Grid grid(int field){
            var sat=new double[t.length];var val=sat.clone();
            var flow=field==4?instantaneous():null;
            for(int i=0;i<t.length;i++){
                double p=sat[i]=s(i);
                val[i]=switch(field){
                    case 0,6 -> p*100;
                    case 1,7 -> t[i];
                    case 2 -> p>0?a[i]/p*100:Double.NaN;
                    case 3 -> 120*p;
                    case 4 -> flow.flux(i,2)*1000;
                    case 5 -> i<n*n?100*p:Double.NaN;
                    default -> throw new IllegalArgumentException("Field");
                };
            }
            return new VolumeView.Grid(n,sat,val,LO[field],HI[field]);
        }
    }
    public final Project project;
    public final Frame[][] frames=new Frame[2][END+1];
    public final String proof;
    public VolumeRun(Input input,IntConsumer progress)throws IOException{
        project=input.spec;
        int n=project.n;
        if(project.bytes()>Runtime.getRuntime().maxMemory())throw new IllegalArgumentException(
            "Estimate "+(project.bytes()>>20)+" MiB exceeds heap. Reduce mesh or use headless Column.");
        if(project.feed()){
            for(int side=0;side<2;side++){
                final int k=side;
                Press.compute(n,32,k==0?0:project.pressure,.22,120,(r,v)->{
                    frames[k][r.second()]=new Frame(v,r);
                    progress.accept(k*33+r.second()+1);
                });
            }
        }else{
            Plan plan=new Plan(n,project.tilt,project.heading,project.turn,project.bath,project.start);
            var held=plan.begin();PoreVolume reversed=null;
            for(int i=0;i<=END;i++){
                if(i>0)held.advance(i,1,.8);
                frames[0][i]=new Frame(held,null);
                if(i==plan.turn()){
                    reversed=held.fork();
                    reversed.tilt(angle(-plan.tilt(),plan.heading()));
                }else if(i>plan.turn())reversed.advance(i,1,.8);
                frames[1][i]=reversed==null?frames[0][i]:new Frame(reversed,null);
                progress.accept(2*(i+1));
            }
        }
        proof=hash();
        if(!input.proof.isEmpty()&&!input.proof.equals(proof))throw new IOException("Reconstruction differs from saved record");
    }
    private String hash()throws IOException{
        try{
            MessageDigest d=MessageDigest.getInstance("SHA-256");
            try(var out=new DataOutputStream(new BufferedOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(),d)))){
                out.writeUTF(project.text());
                for(var run:frames)for(var f:run){
                    out.writeUTF(f.row);out.writeUTF(f.g.toString());out.writeUTF(f.book.toString());
                    for(int i=0;i<f.a.length;i++){out.writeDouble(f.a[i]);out.writeDouble(f.b[i]);out.writeDouble(f.t[i]);}
                }
            }
            return HexFormat.of().formatHex(d.digest());
        }catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    public void save(Path p)throws IOException{
        Files.writeString(p,project.text()+proof+"\n",StandardOpenOption.CREATE_NEW);
    }
    public void export(Path path)throws IOException{
        try(var out=Files.newBufferedWriter(path,StandardOpenOption.CREATE_NEW)){
            out.write("branch,"+(project.feed()?Press.HEADER:HEADER)+"\n");
            for(int k=0;k<2;k++)for(var f:frames[k])out.write((k==0?"A,":"B,")+f.row+"\n");
        }
    }
    public void cells(Path path,int second)throws IOException{
        if(Files.getFileStore(path.toAbsolutePath().getParent()).getUsableSpace()<project.bytes())
            throw new IOException("Insufficient export space");
        try(var out=Files.newBufferedWriter(path,StandardOpenOption.CREATE_NEW)){
            out.write("branch,s,x,y,z,fillA,fillB,C,storage_Pa,qx_m_s,qy_m_s,qz_m_s\n");
            for(int k=0;k<2;k++){
                Frame f=frames[k][second];int n=f.n;var v=f.instantaneous();
                for(int i=0;i<f.a.length;i++){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Partial export");
                    out.write((k==0?"A,":"B,")+second+","+i%n+","+i/n%n+","+i/n/n+","+f.a[i]+","+f.b[i]+","+
                        f.t[i]+","+f.s(i)*120+","+v.flux(i,0)+","+v.flux(i,1)+","+v.flux(i,2)+"\n");
                }
            }
        }
    }
    public static void main(String[] args)throws IOException{
        if(args.length<1||args.length>3)throw new IllegalArgumentException("experiment.gvol [fresh-directory [cell-second]]");
        var r=new VolumeRun(load(Path.of(args[0])),i->{});
        System.out.println(r.proof);
        if(args.length>=2){
            Path dir=Files.createDirectory(Path.of(args[1]));
            r.save(dir.resolve("Check.gvol"));r.export(dir.resolve("Both.csv"));
            if(args.length==3)r.cells(dir.resolve("Cells.csv"),Integer.parseInt(args[2]));
        }
    }
}
