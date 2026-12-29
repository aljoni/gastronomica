package org.gastronomica.research;

import org.gastronomica.FreeLiquid;
import java.nio.file.*;
import java.util.*;
import java.io.IOException;

/** Direct tests and output suitable for external review. No desktop needed. */
public final class LiquidCheck {
    private LiquidCheck(){}
    private static void require(boolean condition,String why){
        if(!condition)throw new AssertionError(why);
    }
    private static void rejected(Runnable call){
        try{call.run();}
        catch(IllegalArgumentException | IllegalStateException | ArithmeticException e){return;}
        throw new AssertionError("Expected refusal");
    }

    private static void equilibrium(int n){
        var l=new FreeLiquid(n,false);
        double[] initial=l.xyz();
        double maxError=0;
        for(int i=1;i<=50;i++){
            l.advance(.01,0);
            double[] p=l.pressure();
            for(int j=0;j<p.length;j++){
                int k=(int)(initial[3*j+2]/l.pitch());
                double exact=1000*9.81*(.03-(k+.5)*l.pitch());
                maxError=Math.max(maxError,Math.abs(exact-p[j]));
            }
        }
        var r=l.ledger();
        require(r.peakSpeed()<1e-8 && maxError<1e-5,"Unbalanced level surface");
        require(Math.abs(l.residual())<1e-7 && Math.abs(r.mechanicalChange())<1e-12,"Rest energy");
        require(r.mostMarkersPerCell()==8 && r.activeCells()==8*n*n*n,"Level marker drift");
        double exactHeat=0;
        for(int i=0;i<initial.length;i+=3)if(initial[i]>.06 && initial[i+2]<.006)
            exactHeat+=1000*l.markerVolume()*3000*40*(-Math.expm1(-2.5));
        require(Math.abs(exactHeat-l.heat())<1e-7,"Analytic marker heater");
        System.out.printf(Locale.ROOT,"Level n=%d max speed %.8g m/s max pressure error %.8g Pa heat error %.8g J%n",
                n,r.peakSpeed(),maxError,l.heat()-exactHeat);
    }

    // Held, reversed or released. Exact interval boundaries match GMAT-1.
    private static void intervals(FreeLiquid f,int start,int end,boolean branch){
        double duration=f.column()?.18:.5;
        int frames=f.column()?36:50;
        int decision=f.column()?12:25;
        for(int i=start+1;i<=end;i++)
            f.advance(i*duration/frames-(i-1)*duration/frames,branch && i>decision?-8:f.column()?0:8);
    }
    private static void validate(FreeLiquid l){
        var r=l.ledger();
        require(Math.abs(l.residual())<1e-7,"Thermal budget");
        require(r.maxDivergence()<1e-6 && Math.abs(r.projectedBudgetResidual())<1e-11,"Projection budget");
        require(r.viscousLoss()>=-1e-12 && r.projectionLoss()>=-1e-12,"Projection or graph-energy gain");
        double[] o=l.origin(),x=l.xyz();
        require(Arrays.stream(o).sum()==o.length/2.,"Origin counts");
        require(Math.abs(l.mass()-(l.column()?.054:.216))<1e-12,"Inventory");
        require(Math.abs(r.centreY()-.03)<1e-9,"Mirror drift");
        for(int i=0;i<x.length;i+=3)require(x[i]>=0 && x[i]<l.width() && x[i+1]>=0 && x[i+1]<l.depth()
            && x[i+2]>=0 && x[i+2]<l.height(),"Escaped marker");
        require(Arrays.equals(l.checkpoint(),FreeLiquid.restore(l.checkpoint()).checkpoint()),"Noncanonical state");
    }
    private static void fork(Path d,boolean column)throws IOException{
        int gate=column?12:25, end=column?36:50;
        String stem=column?"Column":"Tilt";
        var a=new FreeLiquid(4,column);
        var b=new FreeLiquid(4,column);
        intervals(a,0,gate,false);intervals(b,0,gate,true);
        require(Arrays.equals(a.checkpoint(),b.checkpoint()),"Different prefix");
        Files.write(d.resolve(stem+".prefix"),a.checkpoint(),StandardOpenOption.CREATE_NEW);
        intervals(a,gate,end,false); intervals(b,gate,end,true);
        validate(a); validate(b);
        require(a.ledger().centreX()>b.ledger().centreX(),"Expected distinct histories");
        if(column){
            double[] x=a.xyz(); double mx=0,my=0;
            for(int i=0;i<x.length;i+=3){
                mx=Math.max(mx,x[i]); my=Math.max(my,x[i+1]);
            }
            require(mx>.06 && my>.046 && a.ledger().centreZ()<.03,"No three-axis release");
        }
        Files.write(d.resolve(stem+".end"),b.checkpoint(),StandardOpenOption.CREATE_NEW);
        System.out.printf(Locale.ROOT,"%s hold/reverse x %.8g %.8g mm, heat %.8g %.8g J%n",
                stem,a.ledger().centreX()*1000,b.ledger().centreX()*1000,a.heat(),b.heat());
    }
    private static void fresh(Path d,boolean column)throws IOException{
        String stem=column?"Column":"Tilt";
        byte[] raw=Files.readAllBytes(d.resolve(stem+".prefix"));
        var b=FreeLiquid.restore(raw);
        require(b.conforms(4,column) && !b.conforms(4,!column),"Checkpoint configuration");
        intervals(b,column?12:25,column?36:50,true);
        require(Arrays.equals(b.checkpoint(),Files.readAllBytes(d.resolve(stem+".end"))),"Restart disagreement");
        raw[227]^=1;
        rejected(()->FreeLiquid.restore(raw));
        rejected(()->FreeLiquid.restore(Arrays.copyOf(raw,42)));
        System.out.println(stem+" exact continuation in fresh JVM");
    }
    public static void main(String[] args)throws IOException{
        Path d=Path.of(args[1]);
        switch(args[0]){
            case "start" -> {
                Files.createDirectory(d);
                rejected(()->new FreeLiquid(3,false));
                rejected(()->new FreeLiquid(4,true,-.01,0,1));
                var l=new FreeLiquid(4,false);
                rejected(()->l.advance(.1,46));
                rejected(()->l.advance(Double.NaN,0));
                rejected(()->l.advance(-1,0));
                byte[] initial=l.checkpoint();
                Thread.currentThread().interrupt();
                try{rejected(()->l.advance(.1,0));}
                finally{Thread.interrupted();}
                rejected(l::checkpoint);
                require(FreeLiquid.restore(initial).time()==0,"Interrupted recovery");
                equilibrium(4);
                fork(d,false); fork(d,true);
                var c=new FreeLiquid(4,true);
                c.advance(.001,0);
                require(c.ledger().steps()==1,"Need a single substep");
                Files.write(d.resolve("first.bin"),c.checkpoint(),StandardOpenOption.CREATE_NEW);
            }
            case "resume" -> {fresh(d,false);fresh(d,true);}
            case "series" -> {
                // n, column, reverse, kinematic viscosity, transfer filter, desired equal substeps
                int n=Integer.parseInt(args[2]), sub=Integer.parseInt(args[7]);
                boolean column=Boolean.parseBoolean(args[3]), reverse=Boolean.parseBoolean(args[4]);
                double viscosity=Double.parseDouble(args[5]), filter=Double.parseDouble(args[6]);
                double dx=.03/n, cap=Math.min(.20*dx/Math.sqrt(9.81*.06),.12*dx*dx/viscosity);
                double dt=column?.005:.01;
                double ratio=sub==0?1:dt/(sub-.25)/cap;
                long start=System.nanoTime();
                var l=new FreeLiquid(n,column,viscosity,filter,ratio);
                int last=column?36:50;
                double worstGain=0;
                for(int i=1;i<=last;i++){
                    intervals(l,i-1,i,reverse);
                    var r=l.ledger();
                    worstGain=Math.max(worstGain,r.mechanicalChange());
                    if(i==(column?20:25) || i==last){
                        validate(l);
                        double[] pos=l.xyz(),label=l.origin();
                        double front=0,fromLeft=0;
                        for(int p=0;p<label.length;p++){
                            front=Math.max(front,pos[3*p]);
                            if(pos[3*p]>.06 && label[p]==0)fromLeft++;
                        }
                        double wall=(System.nanoTime()-start)*1e-9;
                        System.out.printf(Locale.ROOT,
                                "%d,%s,%s,%s,%s,%d,%.3f,%d,%d,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%d,%.9g,%d,%.4f%n",
                                n,column,reverse,viscosity,filter,sub,l.time(),r.steps(),label.length,
                                1000*r.centreX(),1000*r.centreZ(),1000*front,l.heat(),l.residual(),r.kinetic(),r.potential(),r.externalWork(),
                                r.viscousLoss(),r.projectionLoss(),r.transferChange(),r.gravityDiscrepancy(),r.mechanicalChange(),worstGain,
                                r.maxDivergence(),r.peakSpeed(),r.activeCells()*8./label.length,r.mostMarkersPerCell(),
                                fromLeft*l.mass()*1000/label.length,l.checkpoint().length,wall);
                    }
                }
            }
            default -> throw new IllegalArgumentException("Expected start, resume or series");
        }
    }
}
