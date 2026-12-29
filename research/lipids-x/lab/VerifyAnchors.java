import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.gastronomica.MeltSpectrum;
import org.gastronomica.LipidHeating.Knot;

/** Check start-state energy and mass via the public Core independently of any front end. */
public final class VerifyAnchors {
    static void check(boolean ok) {
        if (!ok) throw new AssertionError("anchor check");
    }
    static void refuse(Runnable op) {
        try { op.run(); }
        catch (IllegalArgumentException expected){ return; }
        throw new AssertionError("unqualified state accepted");
    }
    public static void main(String[] args) throws Exception {
        final double m=.020;
        System.out.println("sample,law,T_C,solid_g,stored_J,since10_J");
        for(String name:List.of("AMF","AMF41")) {
            var a=Files.readAllLines(Path.of(args[0])).stream()
                .filter(s->s.startsWith(name+",")).map(s->s.split(","))
                .map(v->new double[]{Double.parseDouble(v[1]),Double.parseDouble(v[2])*.01,
                    Double.parseDouble(v[4])*.01,Double.parseDouble(v[6])*1000}).toList();
            check(a.size()==4);
            var u=a.getFirst();
            var v=a.getLast();
            for(String kind:List.of("split","flat")){
                double common=(u[2]-v[2])/(u[1]-v[1])*u[3];
                var knots=a.stream().map(w->new Knot(w[0],w[1],
                    kind.equals("split") ? (u[2]-w[2])*u[3] : (u[1]-w[1])*common)).toList();
                var law=new MeltSpectrum(knots,2000,MeltSpectrum.Cooling.REJECT);
                var cold=law.start(m,10);
                var warm=law.start(m,20);
                var end=law.start(m,35);
                refuse(()->law.start(m,Math.nextDown(10.)));
                refuse(()->law.start(m,Math.nextUp(35.)));
                refuse(()->warm.supply(-1));
                refuse(()->warm.supply(Math.nextUp(end.enthalpyJ()-warm.enthalpyJ())));
                for(var point:knots){
                    double t=point.temperatureC();
                    var direct=law.start(m,t);
                    var fromCold=cold.supply(direct.enthalpyJ()-cold.enthalpyJ());
                    var previous=t>=20 ? warm : cold;
                    var fromWarm=previous.supply(direct.enthalpyJ()-previous.enthalpyJ());
                    for(var test:List.of(fromCold,fromWarm,direct)){
                        check(Math.abs(test.temperatureC()-t)<1e-12);
                        check(Math.abs(test.enthalpyJ()-direct.enthalpyJ())<1e-9);
                        check(Math.abs(test.liquidKg()+test.crystallineKg()-m)<1e-15);
                        for(int i=0;i<law.channels();i++) {
                            check(Math.abs(test.liquidKg(i)-direct.liquidKg(i))<1e-15);
                            check(test.removedKg(i)==0);
                        }
                    }
                    System.out.println(name+","+kind+","+(int)t+","+(1000*direct.crystallineKg())+
                        ","+direct.enthalpyJ()+","+fromCold.enthalpyJ());
                }
            }
        }
    }
}
