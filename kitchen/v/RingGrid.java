import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.*;
import static java.lang.StrictMath.*;

public final class RingGrid {
    static void run(String arm,int n,int m,int hz,PrintWriter steps,PrintWriter series) {
        var c=SpatialStudy.recipe(arm);
        var oven=ExpansionStudy.oven(c.oven());
        var a=SpatialStudy.body(arm,SeparationStudy.tin(c,oven),n,m);
        oven.place("cup",false);
        String status="complete";
        double mass=0,energy=0,peak=0,local=0,gas=0,peakPressure=0,largest=0,total=0;
        double last=0,prev=0,tv=0,reversal=0,minRatio=1,delta=0,edge=0;
        double[] before=new double[n*m],cycle=new double[n*m];
        int opens=0,closes=0,resolved=0;
        int step=0;
        for(;step<=1500*hz;step++) {
            var r=a.read(); var g=a.geometry(); var areas=a.areasM2();
            var b=a.totals();
            mass=max(mass,abs(b.massErrorKg())); energy=max(energy,abs(b.energyErrorJ()));
            double v=0,gap=0,contact=0,pk=0;
            double[] h=new double[n];
            for(int i=0;i<n;i++) {
                h[i]=r.get(i).layers().getLast().highM();
                local=max(local,h[i]); v+=areas[i]*h[i];
                minRatio=min(minRatio,areas[i]/(SpatialStudy.A*(2*i+1)/(n*n)));
            }
            for(int i=0;i<n;i++) for(int j=0;j<m;j++) {
                var l=r.get(i).layers().get(j); var s=g.get(i).get(j);
                double width=s.gapHighM()-s.gapLowM();
                int index=i*m+j;
                if(width>0 && before[index]==0) opens++;
                if(width==0 && before[index]>0) {
                    closes++;
                    if(cycle[index]>=1.e-4) resolved++;
                    cycle[index]=0;
                }
                cycle[index]=max(cycle[index],width);
                delta=max(delta,abs(width-before[index]));
                before[index]=width;
                largest=max(largest,width);
                gas=max(gas,(l.gasM3()/areas[i]-width)/(l.highM()-l.lowM()-width));
                pk=max(pk,l.pressurePa()-101325);
                gap+=areas[i]*width;contact+=s.contactM2();
                double next=min(i>0?h[i-1]:Double.POSITIVE_INFINITY,i+1<n?h[i+1]:.03);
                if(s.gapHighM()>max(s.gapLowM(),next)) edge=max(edge,abs(l.pressurePa()-101325));
            }
            peakPressure=max(peakPressure,pk); total=max(total,gap);
            double d=v/SpatialStudy.A; peak=max(peak,d);
            if(step>0) {
                double u=d-last;
                tv+=abs(u);
                if(u*prev<0) reversal=max(reversal,hz*min(abs(u),abs(prev)));
                prev=u;
            }
            last=d;
            if(step%hz==0) SpatialStudy.row(series,arm,n,m,hz,step/hz,d,h[0],h[n-1],b.storedKg(),
                    gap,contact,pk,a.shapeJ(),b.energyErrorJ(),b.massErrorKg());
            if(step==1500*hz) break;
            oven.door(c.pulse() && step>=480*hz && step<500*hz);
            try {
                a.step(1./hz,ExpansionStudy.ambient(oven.read(),step>=1200*hz));
            } catch(IllegalStateException | IllegalArgumentException e) {
                if(!(e.getMessage().equals("Annulus exhausted") || e.getMessage().startsWith("area must be in ") ||
                        e.getMessage().startsWith("Void dilation outside domain") ||
                        e.getMessage().startsWith("Incompatible pore state"))) throw e;
                if(!r.equals(a.read()) || !g.equals(a.geometry()) || !b.equals(a.totals()) ||
                        !Arrays.equals(areas,a.areasM2()) || a.seconds()!=1.*step/hz)
                    throw new IllegalStateException("State changed on failure",e);
                byte[] checkpoint=a.save();
                try {
                    a.step(1./hz,ExpansionStudy.ambient(oven.read(),step>=1200*hz));
                    throw new AssertionError("Expected repeated guard");
                } catch(IllegalStateException | IllegalArgumentException other) {
                    if(!e.getMessage().equals(other.getMessage()) || !Arrays.equals(checkpoint,a.save()))
                        throw new AssertionError("Failure not deterministic",other);
                }
                status=e.getMessage().replace(',',' '); break;
            }
            if(step<1200*hz) oven.advance(8/hz);
        }
        SpatialStudy.row(steps,arm,n,m,hz,1.*step/hz,peak,local,minRatio,largest,total,peakPressure,edge,gas,
                opens,closes,resolved,delta,tv,reversal,mass,energy,status);
        steps.flush();
        System.out.println(arm+" "+n+" "+m+" "+hz+" "+1.*step/hz+" "+status);
    }
    public static void main(String[] args) throws IOException {
        var root=Path.of(args[0]);
        try(var e=SpatialStudy.writer(root,"steps","arm,rings,cells,hz,accepted_s,peak_depth_m,peak_local_m,min_area_ratio,peak_gap_m,peak_gap_m3,gauge_Pa,visible_abs_gauge_Pa,peak_dispersed,openings,closures,closed_excursions_100um,largest_step_m,variation_m,reversal_m_s,max_mass_error_kg,max_energy_error_J,status");
            var g=SpatialStudy.writer(root,"grid","arm,rings,cells,hz,s,depth_m,axis_m,rim_m,mass_kg,gap_m3,contact_m2,gauge_Pa,shape_J,residual_J,residual_kg")) {
            for(String arm:List.of("quadratic","quadratic_door")) run(arm,4,16,4,e,g);
            for(String arm:List.of("column","column_door","wet_contact","permanent","no_drag","closed"))
                for(int m:new int[]{8,16,32}) for(int hz:new int[]{2,4,8}) run(arm,1,m,hz,e,g);
            for(String arm:List.of("closed","opened"))
                for(int n:new int[]{2,4,8}) for(int m:new int[]{8,16,32})
                    for(int hz:new int[]{2,4,8}) run(arm,n,m,hz,e,g);
            for(String arm:List.of("wet_contact","permanent","no_drag","exposed","exposed_door","high_flow"))
                for(int hz:new int[]{2,4,8}) run(arm,4,16,hz,e,g);
            if(e.checkError() || g.checkError()) throw new IOException("Grid write failure");
        }
    }
}
