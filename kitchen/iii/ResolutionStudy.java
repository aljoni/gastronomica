import java.io.*;
import java.nio.file.*;
import org.gastronomica.*;
import org.gastronomica.CellularSlab.*;
import static java.lang.StrictMath.*;

/** Full-factorial door and high-temperature challenge. Sample all accepted
 * steps for extrema and reversals. Preserve comparable whole-second diagnostics. */
public final class ResolutionStudy {
    static void run(PrintWriter w,String name,int n,int hz) {
        var c=ExpansionStudy.settings(name);
        var oven=ExpansionStudy.oven(c.oven());
        var slab=new CellularSlab(ExpansionStudy.prepare(c),ExpansionStudy.CUP,oven.holder("cup").tinC(),
                n,c.porosity(),c.law(),Transport.defaults(),MoistureMaterial.defaults());
        oven.place("cup",false);
        double jump=0,pr=0,phi=0,maxResidual=0,maxMass=0,delta=0,prev=0,tv=0,turn=0;
        for(int i=0;i<=1500*hz;i++) {
            var state=slab.read();
            var layers=state.layers();
            var b=state.balance();
            var low=layers.getFirst();
            double h=layers.getLast().highM(),dv=h-prev;
            if(i>0) {
                jump=max(jump,abs(dv)*hz); tv+=abs(dv);
                if(dv*delta<0) turn=max(turn,min(abs(dv),abs(delta))*hz);
            }
            prev=h;delta=dv;
            double gas=0;
            for(var l:layers) {
                gas+=l.gasM3();
                pr=max(pr,l.pressurePa()-101325);
                phi=max(phi,l.gasM3()/((l.highM()-l.lowM())*ExpansionStudy.CUP.areaM2()));
            }
            maxResidual=max(maxResidual,abs(b.energyErrorJ()));maxMass=max(maxMass,abs(b.massErrorKg()));
            if(i%hz==0) ExpansionStudy.row(w,name,n,hz,i/hz,h,ExpansionStudy.mid(layers,h),b.storedKg(),
                    gas,low.gasM3(),low.highM(),low.c(),low.support(),pr,phi,jump,tv,turn,
                    maxResidual,maxMass,b.dissipationJ(),b.endpointDefectJ());
            if(i==1500*hz) break;
            oven.door(c.pulse() && i>=480*hz && i<500*hz);
            slab.step(1./hz,ExpansionStudy.ambient(oven.read(),i>=1200*hz));
            if(i<1200*hz) oven.advance(8/hz);
        }
    }
    public static void main(String[] args) throws IOException {
        try(var w=new PrintWriter(Files.newBufferedWriter(Path.of(args[0]),StandardOpenOption.CREATE_NEW))) {
            w.print("arm,cells,hz,s,depth_m,centre_C,mass_kg,gas_m3,base_gas_m3,base_high_m,base_C,base_support,peak_gauge_Pa,peak_void,peak_speed_ms,total_variation_m,peak_reversal_ms,max_error_J,max_error_kg,dissipation_J,endpoint_defect_J\n");
            for(String name:new String[]{"closed","opened","popover_240"}) {
                for(int n:new int[]{8,16,32,64}) for(int hz:new int[]{2,4,8}) {
                    System.out.println(name+" "+n+" cells "+hz+" Hz");
                    run(w,name,n,hz);
                }
            }
            if(w.checkError()) throw new IOException("Resolution write");
        }
    }
}
