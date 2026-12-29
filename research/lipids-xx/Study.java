package org.gastronomica.research;

import org.gastronomica.DenseColumn;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import static java.lang.Math.*;

public final class Study {
    private Study(){}
    static final double A=.0004;
    static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    record Run(String name,int n,int hz,double active,double rho,double start,double contact,
               double tap,double mass,int off,int repeat,double low,double high){
        static Run parse(String line){
            var x=line.split(",");
            var v=Arrays.stream(x,3,13).mapToDouble(Double::parseDouble).toArray();
            if(x.length!=13 || !x[0].matches("[a-zA-Z0-9]+") || v[6]!=rint(v[6]) || v[7]!=rint(v[7]))
                throw new IllegalArgumentException("Bad input");
            return new Run(x[0],Integer.parseInt(x[1]),Integer.parseInt(x[2]),v[0],v[1],v[2],v[3],
                v[4],v[5]*.001,(int)v[6],(int)v[7],v[8],v[9]);
        }
        Run {
            if(n<=0||hz<=0||720L*hz>Integer.MAX_VALUE||off<0||repeat<off||repeat>720)
                throw new IllegalArgumentException("Check grid or intervention times");
        }
        Run grid(String label,int layers,int steps){
            return new Run(label,layers,steps,active,rho,start,contact,tap,mass,off,repeat,low,high);
        }
        DenseColumn create(){
            return new DenseColumn(new DenseColumn.Material(active,900,900,rho,1000,75000,20,30,2),n,mass,A,start);
        }
        DenseColumn.Drive drive(int second){
            return new DenseColumn.Drive(second<off || second>=repeat?high:low,contact,tap);
        }
    }
    static final class Data implements AutoCloseable {
        final Path dest;
        final PrintWriter snapshots,series,profiles,ledger,slab;
        Data(Path dest) throws IOException {
            this.dest=dest;
            snapshots=file("endpoints");
            series=file("history");
            profiles=file("cells");
            ledger=file("ledger");
            slab=file("slab");
            String keys="case,n,hz,s,mean_C,base_C,top_C,height_mm,active_solid_g,liquid_g,collected_g,bath_J,collected_J,stored_J,err_J,phase_mm,loss_mm,liquid_per_original_active";
            snapshots.println(keys);
            series.println(keys);
            profiles.println("case,s,i,T_C,w,f,H_J,dx_m,Qbath_J,Qout_J");
            ledger.println("case,n,hz,observations,max_mass_kg,max_heat_J,max_volume_m3");
            slab.println("n,hz,s,mean_C");
        }
        PrintWriter file(String name)throws IOException{return new PrintWriter(Files.newBufferedWriter(dest.resolve(name+".csv")));}
        public void close(){
            for(var w:List.of(snapshots,series,profiles,ledger,slab)){
                w.close();
                require(!w.checkError(),"Write failure");
            }
        }
    }
    static void run(Run r,Data d,boolean timeSeries)throws IOException {
        var s=r.create();
        double maxH=0,maxM=0,maxV=0,previous=0;
        for(int j=0;j<=720;j++){
            if(j>0){
                var control=r.drive(j-1);
                for(int step=0;step<r.hz;step++)s.step(1./r.hz,control);
            }
            var b=s.balance();
            double total=r.mass*r.active;
            double deltaPhase=(b.liquidKg()+b.receiverKg())*(1/r.rho-1./900);
            double deltaOut=b.receiverKg()/r.rho;
            double v=r.mass/900+deltaPhase-deltaOut;
            maxV=max(maxV,abs(b.volumeM3()-v));
            maxM=max(maxM,abs(b.solidKg()+b.liquidKg()+b.receiverKg()-total));
            maxH=max(maxH,abs(b.errorJ()));
            require(b.receiverKg()>=previous && b.liquidKg()>=0 && b.solidKg()>=0,"Mass bounds");
            previous=b.receiverKg();
            boolean record=j==0 || j==30 || j==64 || j==180 || j==360 || j==540 || j==720;
            if(!record && !timeSeries)continue;
            String line=r.name+","+r.n+","+r.hz+","+j+","+b.meanC()+","+s.cell(0).temperatureC()+","+
                s.cell(r.n-1).temperatureC()+","+b.volumeM3()*1000/A+","+1000*b.solidKg()+","+
                1000*b.liquidKg()+","+1000*b.receiverKg()+","+b.bathJ()+","+b.receiverJ()+","+
                b.insideJ()+","+b.errorJ()+","+deltaPhase*1000/A+","+deltaOut*1000/A+","+
                (total>0?b.liquidKg()/total:0);
            if(timeSeries)d.series.println(line);
            if(record){
                d.snapshots.println(line);
                for(int i=0;i<r.n;i++){
                    var c=s.cell(i);
                    d.profiles.println(r.name+","+j+","+i+","+c.temperatureC()+","+c.w()+","+c.f()+","+
                        c.enthalpyJ()+","+c.thicknessM()+","+b.bathJ()+","+b.receiverJ());
                }
            }
        }
        d.ledger.println(r.name+","+r.n+","+r.hz+",721,"+maxM+","+maxH+","+maxV);
        require(maxM<=1e-12 && maxV<=3e-17 && maxH<=1e-8,r.name+" balance");
    }
    static void resume(Path dir,String mode)throws IOException{
        // Fresh JVM. Replay from t=127.25, deliberately between recording frames.
        var plan=new Run("control",8,16,.2,810,15,100,.004,.0072,180,540,12,49);
        int fork=2036;
        Path f=dir.resolve("common.state");
        var s=mode.startsWith("resume")?DenseColumn.restore(Files.readAllBytes(f)):plan.create();
        for(long j=s.steps();j<720*16;j++){
            if(j==fork && mode.equals("parent"))Files.write(f,s.checkpoint(),StandardOpenOption.CREATE_NEW);
            s.step(1./16,j>=fork && mode.endsWith("Cut")?new DenseColumn.Drive(12,100,0):plan.drive((int)j/16));
        }
        Files.write(dir.resolve(mode+".state"),s.checkpoint(),StandardOpenOption.CREATE_NEW);
        System.out.println(mode+" "+s.balance());
    }
    public static void main(String[] args)throws Exception {
        var dir=Path.of(args[0]);
        if(args.length>1){resume(dir,args[1]);return;}
        var cases=Files.readAllLines(Path.of("Cases.csv"));
        try(var d=new Data(dir)){
            for(var row:cases.subList(1,cases.size()))run(Run.parse(row),d,true);
            var base=new Run("reference",8,16,.2,810,15,100,.004,.0072,180,540,12,49);
            for(int hz:new int[]{2,4,8,16,32,64,128})run(base.grid("time"+hz,8,hz),d,false);
            for(int n:new int[]{4,8,16,32,64,128}) {
                run(base.grid("space"+n,n,512),d,false);
                var c=new Run("sensible",n,2048,0,900,15,Double.POSITIVE_INFINITY,0,.0072,720,720,12,49);
                var s=c.create();
                for(int step=0;step<30*2048;step++)s.step(1./2048,c.drive(0));
                d.slab.println(n+",2048,30,"+s.balance().meanC());
            }
        }
    }
}
