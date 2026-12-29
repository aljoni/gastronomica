import java.util.*;
import java.nio.file.*;
import org.gastronomica.LipidHeating.Knot;
import org.gastronomica.MeltSpectrum;

/** Equal-mass controls on intact 20 g isolates at 20 C. */
public final class DrawStudy {
    private static void near(double x, double y, double tolerance) {
        if (!(Math.abs(x-y)<=tolerance)) throw new AssertionError(x+" vs "+y);
    }
    public static void main(String[] args) throws Exception {
        System.out.println("sample,policy,draw_kg,sensible_J,transition_J,solid_kg,retained_liquid_kg,after100J_C,after100J_solid_kg,cycleError_J,subdivisionError_kg");
        for (String name : List.of("AMF","AMF41")) {
            var knots=new ArrayList<Knot>();
            double top=0;
            for (String line:Files.readAllLines(Path.of("material.csv"))) {
                var f=line.split(",");
                if (!f[0].equals(name)) continue;
                if(knots.isEmpty())top=Double.parseDouble(f[4])/100;
                knots.add(new Knot(Double.parseDouble(f[1]),Double.parseDouble(f[2])/100,
                        1000*Double.parseDouble(f[6])*(top-Double.parseDouble(f[4])/100)));
            }
            var law=new MeltSpectrum(knots,2000,MeltSpectrum.Cooling.FROZEN_INVENTORIES);
            var initial=law.start(.02,20);
            double maxError=0;
            for (int parts : new int[]{1,2,16,1024}) {
                var s=initial;
                double f=-Math.expm1(-5./parts), debit=0;
                for (int i=0;i<parts;i++) {
                    var d=s.draw(f,f,f,f);
                    s=d.residual();
                    debit+=d.enthalpyJ();
                }
                double error=Math.abs(s.liquidKg()-initial.liquidKg()*Math.exp(-5));
                maxError=Math.max(error,maxError);
                near(error,0,1e-15);
                near(s.crystallineKg(),initial.crystallineKg(),0);
                near(s.enthalpyJ()+debit,initial.enthalpyJ(),1e-9);
            }
            for (int i=0;i<3;i++) {
                double f=.003/initial.liquidKg();
                var d=switch(i) {
                    case 0 -> initial.draw(.003/initial.liquidKg(0),0,0,0);
                    case 1 -> initial.draw(0,.003/initial.liquidKg(1),0,0);
                    default -> initial.draw(f,f,f,f);
                };
                var s=d.residual();
                near(s.kg(),.017,1e-16);
                near(initial.enthalpyJ(),d.enthalpyJ()+s.enthalpyJ(),1e-10);
                near(initial.crystallineKg(),s.crystallineKg(),0);
                var warm=s.supply(100);
                double expectedT=20+100/(.017*2000+.02*(knots.get(2).transitionJPerKgFat()
                        -knots.get(1).transitionJPerKgFat())/10);
                near(warm.temperatureC(),expectedT,1e-12);
                var r=warm;
                for (int cycle=0;cycle<10;cycle++) r=r.supply(-80).supply(80);
                near(r.liquidKg(),warm.liquidKg(),1e-16);
                double drift=r.enthalpyJ()+d.enthalpyJ()-initial.enthalpyJ()-100;
                near(drift,0,1e-10);
                System.out.println(name+","+List.of("initial","first","proportional").get(i)+","+d.kg()
                        +","+d.sensibleJ()+","+d.transitionJ()+","+s.crystallineKg()+","+s.liquidKg()
                        +","+warm.temperatureC()+","+warm.crystallineKg()+","+drift+","+maxError);
            }
        }
    }
}
