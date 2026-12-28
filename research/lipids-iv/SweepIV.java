import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.DrainageGrid;
import org.gastronomica.research.Joint;
import org.gastronomica.oil.OilTransfer.Oil;

/** Finite list of independent, fully specified interventions. */
public final class SweepIV {
    static HotBed.Setup plan(String id){
        var tokens=id.split("-");
        String map=tokens[0];
        var x=HotBed.Setup.standard(map);
        int f=1,dt=4;
        double k=x.k(),mu=x.mu(),lateral=1,gate=x.gate(),well=x.wellKg(),out=x.discharge();
        double heat=60,air=90,z=1,join=x.join();
        boolean temp=false;
        for(int i=1;i<tokens.length;i++)switch(tokens[i]){
            case "dt1" -> dt=1;
            case "dt2" -> dt=2;
            case "fine" -> {f=2;dt=2;}
            case "finer" -> {f=3;dt=1;}
            case "slow" -> air=60;
            case "visc" -> temp=true;
            case "quarter" -> lateral=.25;
            case "cross" -> lateral=4;
            case "columns" -> lateral=0;
            case "uncoupled" -> join=0;
            case "sealed" -> out=0;
            case "tight" -> out*=.125;
            case "open" -> out*=4;
            case "small" -> well*=.25;
            case "large" -> well*=4;
            case "thin" -> z=.5;
            case "lowh" -> heat=15;
            case "highh" -> heat=240;
            case "burger" -> k=1.6e-16;
            case "doubleK" -> k*=2;
            case "halfMu" -> mu/=2;
            default -> throw new IllegalArgumentException(id);
        }
        if(!Joint.CASES.contains(map) && !map.equals("blocked"))throw new IllegalArgumentException(map);
        return new HotBed.Setup(id,f,dt,x.layout(),k,mu,lateral,gate,well,out,heat,air,z,temp,join);
    }
    static final String[] QUEUE=("marbled blocked cap base seam marbled-dt2 marbled-dt1 marbled-fine marbled-fine-dt1 marbled-finer "+
        "blocked-dt2 blocked-dt1 blocked-fine blocked-fine-dt1 blocked-uncoupled blocked-columns blocked-columns-uncoupled "+
        "marbled-quarter marbled-cross marbled-columns marbled-slow marbled-visc marbled-visc-slow "+
        "marbled-lowh marbled-highh marbled-visc-lowh marbled-visc-highh marbled-small marbled-large "+
        "marbled-sealed marbled-tight marbled-open marbled-thin marbled-burger marbled-doubleK marbled-halfMu "+
        "base-fine cap-fine base-tight cap-tight base-sealed cap-sealed").split(" ");
    static void line(BufferedWriter w,Object... values)throws IOException{
        for(int i=0;i<values.length;i++){
            if(i>0)w.write(",");
            w.write(values[i].toString());
        }
        w.write("\n");
    }
    // Same heating geometry and outlet plane, III hypothesis without cup-to-plate reheating.
    static void earlier(BufferedWriter w,String id)throws Exception{
        var p=Joint.plan(id);var old=p.build(1,4);
        var g=old.grid();var zones=new DrainageGrid.Zone[g.size()];
        for(int i=0;i<zones.length;i++){
            var z=old.zone(i);zones[i]=new DrainageGrid.Zone(z.origin(),z.curve(),z.conductivity(),2e-12);
        }
        var run=new DrainageGrid(g,zones,55,4,14,new DrainageGrid.Vessel(90,1200,3,60,0),
                        new Oil(900,.02),.25).begin();
        for(int t=0;t<HotBed.END;t+=60){
            run.advance(p.drive(t),15);
            var a=run.account();
            if(!(Math.abs(a.oilResidualKg())<1e-11 && Math.abs(a.energyResidualJ())<1e-5))throw new AssertionError();
            line(w,id,t+60,a.meanC(),a.plateC(),a.centerC(),a.trappedKg(),a.mobileKg(),a.oilOutKg(),a.energyResidualJ());
        }
    }
    public static void main(String[] args)throws Exception{
        var dir=Path.of(args[0]);
        try(var old=Files.newBufferedWriter(dir.resolve("independent-paths.csv"),StandardOpenOption.CREATE_NEW);
            var w=Files.newBufferedWriter(dir.resolve("sweep.csv"),StandardOpenOption.CREATE_NEW)){
            old.write("id,time_s,mean_C,plate_C,center_C,trapped_kg,mobile_kg,oil_kg,thermal_J\n");
            for(String id:new String[]{"marbled","base","cap","seam"})earlier(old,id);
            w.write("id,time_s,cells,dt_s,plate_C,mean_C,center_C,trapped_kg,mobile_kg,water_kg,Wstore_kg,Estore_kg,W_kg,E_kg,Wrich_kg,Erich_kg,W_Pa,E_Pa,back_kg,cross_kg,up_kg,up_center_kg,down_center_kg,diss_J,charge_kg,energy_error_J,work_error_J,oil_error_kg,tag_error_kg,pressure_factor,fill_peak,probeWest_mg,probeEast_mg,probeMoving_mg,probeRetained_mg\n");
            for(String id:QUEUE){
                var b=new HotBed(plan(id));
                // A passive tracer follows exactly the same original physical source region on all grids.
                int f=b.cfg.r();
                int[] source=new int[f*f*f];
                for(int i=0;i<source.length;i++)
                    source[i]=(5*f+i%f)+b.nx*((3*f+i/f%f)+b.ny*(2*f+i/(f*f)));
                double initial=0;
                for(int i:source)initial+=b.r[i];
                double[] tracer=new double[b.n+2],scratch=tracer.clone();
                double west=0,east=0;
                double cross=0,up=0,limit=0,upMid=0,downMid=0;
                while(b.t<HotBed.END){
                    b.step();
                    for(int i:source)tracer[i]+=b.inc[i];
                    west+=tracer[b.n]*b.circuit.fraction(b.ne-2);
                    east+=tracer[b.n+1]*b.circuit.fraction(b.ne-1);
                    b.circuit.advect(tracer,scratch);
                    var tmp=scratch;scratch=tracer;tracer=tmp;
                    cross+=b.circuit.sent(b.ne-3);
                    limit=Math.max(limit,b.circuit.pressureCourant());
                    for(int j=0;j<b.interior;j++)if(b.axis[j]==2){
                        double dm=b.circuit.sent(j);
                        if(dm>0)up+=dm;
                        if(b.edge[j].a()/(b.nx*b.ny)==b.nz/2-1){
                            if(dm>0)upMid+=dm;
                            else downMid-=dm;
                        }
                    }
                    if(b.t%600==0){
                        var q=b.check();
                        double moving=0,retained=0;
                        for(int i:source)retained+=b.r[i];
                        for(double x:tracer){if(!(x>=0))throw new AssertionError("Label");moving+=x;}
                        if(!(Math.abs(initial-west-east-moving-retained)<1e-13))throw new AssertionError("Source balance");
                        line(w,id,b.t,b.n,b.dt,b.pan,q.mean(),q.center(),q.trapped(),q.moving(),q.waterMass(),
                                b.m[b.n],b.m[b.n+1],b.released[0],b.released[1],b.rich[0],b.rich[1],
                                b.node[b.n].gauge(b.m[b.n]),b.node[b.n+1].gauge(b.m[b.n+1]),b.returned,cross,up,upMid,downMid,b.friction,
                                b.charged,q.residual(),q.workError(),q.oilError(),q.tagError(),limit,b.peakFill,west*1e6,east*1e6,moving*1e6,retained*1e6);
                    }
                }
                System.out.println(id+" "+(b.released[0]+b.released[1])*1000+" g, upward edge sum "+up*1000+
                        " g, return "+b.returned*1000+" g, factor "+limit);
            }
        }
    }
}
