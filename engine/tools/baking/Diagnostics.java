import java.util.Locale;
import org.gastronomica.*;

/** Retrospective controls. Only original model predictions leave this program. */
public final class Diagnostics {
    public static void main(String[] args) {
        System.out.println("mass_g,depth_mm,oven_C,mode,at_s,centre_C,thickness_mm,loss_percent,first_90_s");
        for (int grams : new int[]{700,744}) {
            var m = WheatDough.proofed(grams / 1000., 1715. / 2700., 30, 2400);
            for (int mm : new int[]{90,45}) {
                var grid = Geometry.slab(mm / 1000., m.observe().volumeM3() * 1000 / mm, 40);
                for (int temp : new int[]{200,220,240}) {
                    for (String mode : new String[]{"spring","fixed","fixed_half_transfer"}) {
                        var oven = Oven.at(temp);
                        if (mode.endsWith("transfer"))
                            oven = new Oven(0, temp, temp, temp, 12, .9, .006, 1200, 35);
                        var body = PorousFood.uniform(m,grid,Transport.defaults(),MoistureMaterial.defaults());
                        if (mode.equals("spring")) body.aerate();
                        int time = 0;
                        for (int t = 1; t <= 5400; t++) {
                            oven = oven.advance(1, body);
                            var p = body.observe();
                            double h = p.geometry().lengthM();
                            double centre = ThermalProbe.atM(p,h / 2,oven.tray(),oven.exposed());
                            if (centre >= 90 && time == 0) time = t;
                            if (t == 1800 || t == 5400)
                                System.out.printf(Locale.ROOT,"%d,%d,%d,%s,%d,%.6f,%.6f,%.6f,%s%n",
                                    grams,mm,temp,mode,t,centre,h*1000,100*(1-p.massKg()/p.balance().initialKg()),
                                    time == 0 ? "unreached" : Integer.toString(time));
                        }
                    }
                }
            }
        }
    }
}
