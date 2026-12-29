import java.util.ArrayList;
import java.util.List;
import java.nio.file.Files;
import java.nio.file.Path;
import org.gastronomica.MeltSpectrum;
import org.gastronomica.LipidHeating.Knot;

/** Test closed floating-point endpoints, including their immediate neighbours. */
public final class Difference {
    private static void refuse(MeltSpectrum.State s, double q) {
        try { s.supply(q); } catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("accepted outside endpoint");
    }
    public static void main(String[] args) throws Exception {
        for (String name : List.of("AMF", "AMF41")) {
            var knots=new ArrayList<Knot>();
            double top=0;
            for (String line : Files.readAllLines(Path.of("material.csv"))) {
                var f=line.split(",");
                if (!f[0].equals(name)) continue;
                if (knots.isEmpty()) top=Double.parseDouble(f[4])/100;
                knots.add(new Knot(Double.parseDouble(f[1]), Double.parseDouble(f[2])/100,
                    1000*Double.parseDouble(f[6])*(top-Double.parseDouble(f[4])/100)));
            }
            var law=new MeltSpectrum(knots,2000,MeltSpectrum.Cooling.FROZEN_INVENTORIES);
            int n=0;
            for (int j=0; j<=250; j++) {
                var first=law.start(.02,10+j*.1);
                var second=first.draw(.5,.25,.125,.75).residual();
                var third=second.supply(-.4*second.sensibleJ());
                for (var s : List.of(first,second,third)) {
                    double[] losses=new double[4];
                    for (int i=0;i<4;i++) losses[i]=s.removedKg(i);
                    double upper=law.restore(.02,35,35,losses).enthalpyJ()-s.enthalpyJ();
                    double lower=law.restore(.02,10,s.peakC(),losses).enthalpyJ()-s.enthalpyJ();
                    if (s.supply(upper).temperatureC()!=35 || s.supply(lower).temperatureC()!=10)
                        throw new AssertionError("missed endpoint");
                    refuse(s,Math.nextUp(upper));
                    refuse(s,Math.nextDown(lower));
                    s.supply(Math.nextDown(upper));
                    s.supply(Math.nextUp(lower));
                    n++;
                }
            }
            System.out.println(name+" passed "+n+" states, six endpoint probes per state");
        }
    }
}
