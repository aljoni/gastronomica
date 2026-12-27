import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Path;
import java.util.List;
import org.gastronomica.*;
import static java.lang.StrictMath.*;

/** Same admission and forcing, alternative mechanical and transport hypotheses.
 * No use of the external graph to set a coefficient. */
public final class Attribution {
    private static double depth(AnnularBody b) {
        var a=b.areasM2();
        var r=b.read();
        double v=0;
        for(int i=0;i<a.length;i++) v+=a[i]*r.get(i).layers().getLast().highM();
        return v/SpatialStudy.A;
    }
    private static void trial(PrintWriter w,String arm,String mode,int n,int m,int hz) {
        var c=SpatialStudy.recipe(arm);
        var oven=ExpansionStudy.oven(c.oven());
        var coupling=SpatialStudy.coupling(mode,n);
        var a=new AnnularBody(SeparationStudy.prepare(c),ExpansionStudy.CUP,SeparationStudy.tin(c,oven),
                m,c.porosity(),c.law(),Transport.defaults(),MoistureMaterial.defaults(),c.mechanics(),coupling);
        oven.place("cup",false);
        var start=depth(a);
        double dm=0,de=0,air=0;
        for(int step=0;step<600*hz;step++) {
            var boundary=ExpansionStudy.ambient(oven.read(),false);
            air+=boundary.air().airC();
            a.step(1./hz,boundary);
            var balance=a.totals();
            dm=max(dm,abs(balance.massErrorKg()));
            de=max(de,abs(balance.energyErrorJ()));
            oven.advance(8/hz);
        }
        double d=depth(a);
        var g=a.geometry();
        var r=a.read();
        double slit=0,contact=0,local=0;
        for(int i=0;i<n;i++) {
            local=max(local,r.get(i).layers().getLast().highM());
            for(var s:g.get(i)) {
                slit+=(s.gapHighM()-s.gapLowM())*a.areasM2()[i];
                contact+=s.contactM2();
            }
        }
        var b=a.totals();
        SpatialStudy.row(w,arm,mode,n,m,hz,air/(600*hz),start*1000,d*1000,(d-start)*1000,local*1000,
                slit*1e6,contact*1e4,b.storedKg()*1e3,b.outVaporKg()*1e3,b.heatJ(),dm,de);
    }
    public static void main(String[] args) throws IOException {
        try(var w=SpatialStudy.writer(Path.of(args[0]),"attribution",
                "arm,mode,rings,cells,hz,air_C,start_mm,at600_mm,gain_mm,tallest_mm,gap_ml,side_cm2,mass_g,out_vapor_g,heat_J,mass_error_kg,energy_error_J")) {
            for(String arm:List.of("closed","plain_150","plain_200","plain_240")) {
                for(String mode:List.of("column","closed")) trial(w,arm,mode,1,16,4);
                for(String mode:List.of("column","fixed_area","no_radial","closed","exposed"))
                    trial(w,arm,mode,4,16,4);
                for(int n:new int[]{2,8}) trial(w,arm,"closed",n,16,4);
                trial(w,arm,"closed",8,32,8);
            }
            if(w.checkError()) throw new IOException("Comparison write failure");
        }
    }
}
