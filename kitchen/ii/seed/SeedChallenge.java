import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.StringJoiner;
import org.gastronomica.Immersion;
import org.gastronomica.Immersion.*;
import static java.lang.StrictMath.*;

/** Every case is an isolated isothermal Core calculation. No Ohio observations enter the solve. */
public final class SeedChallenge {
    private SeedChallenge() {}
    private record Hypothesis(String name, boolean reference, double scale, double coat, double ratio) {}
    private static final List<Hypothesis> MODELS = List.of(
        new Hypothesis("fixed", true, 1, 0, 1),
        new Hypothesis("moving", false, 1, 0, 1),
        new Hypothesis("uniform_fit", false, sqrt(.5), 0, 1),
        new Hypothesis("shell_fit", false, 4, 59e-6, pow(10,-1.75)));
    private static final double UK = .1032;
    private static final double D = 1.36e-10 * pow(cbrt(3*(.000215/(1+UK))*(.99/1450+.01/1550+UK/997)
            /.95/(4*PI))/.0030095,2);

    private static void row(PrintWriter out, Object... fields) {
        var line = new StringJoiner(",");
        for (Object f : fields) {
            if (f instanceof Double d && !Double.isFinite(d)) throw new ArithmeticException("Non-finite reading");
            line.add(f.toString());
        }
        out.print(line+"\n");
    }

    private static void run(PrintWriter out, Hypothesis h, String set, int c, int count,
                            int activation, int cells, int dt, double factor) {
        boolean calibration = c == 16;
        double initial = calibration ? UK : .136;
        double mass = calibration ? .0215 : .02;
        double dry = mass/(1+initial);
        double d = h.scale * D * factor * factor;
        var population = new Solid(count,dry,initial,.01,1450,1700,.05,c);
        var law = new Law(cells,h.coat*factor,h.ratio,16,d,activation,1.1437,.1,.4,250,h.reference);
        var bath = new Immersion(population,law,new Liquid(calibration ? 5*dry : .04,0,0,0,0,0,c),cells/6);
        double radius = bath.read().shells().getLast().outerM();
        int last = calibration ? 28800 : 10800;
        double maxJ=0,maxKg=0,maxT=0;
        for (int t=0;t<=last;t+=dt) {
            if (t>0) bath.advance(dt,c,0);
            if (t%900!=0) continue;
            var q = bath.read();
            double water = 0;
            for (Shell s : q.shells()) {
                water += s.waterKg();
                maxT = max(maxT, abs(s.tempC()-c));
            }
            var a = q.shells().getFirst();
            var b = q.shells().getLast();
            maxJ = max(maxJ,abs(q.energyErrorJ()));
            maxKg = max(maxKg,max(abs(q.massErrorKg()),q.maxSpeciesErrorKg()));
            if (!(maxJ<1e-4 && maxKg<1e-10 && maxT<1e-8)) throw new ArithmeticException("Balance or temperature");
            row(out,h.name,set,c,count,activation,cells,dt,d,h.coat*factor,h.ratio,radius,t/60,
                100*((q.storedKg()-q.bath().kg())/dry-(1+initial)),water/dry,
                a.waterKg()/a.dryReferenceKg(), b.waterKg()/b.dryReferenceKg(),pow(b.outerM()/radius,3),
                q.bath().nativeKg()/dry,maxKg,maxJ,maxT);
        }
    }

    public static void main(String[] args) throws IOException {
        try (var o = new PrintWriter(Files.newBufferedWriter(Path.of(args[0])))) {
            row(o,"model,set,C,count,E_Jmol,cells,step_s,D16_m2s,coat_m,ratio,r0_m,min,gain_g_per100dry,X,core_X,edge_X,V_V0,leached_per_dry,max_error_kg,max_error_J,max_error_K");
            for (var h : MODELS) {
                run(o,h,"target",16,100,25000,48,5,1);
                run(o,h,"similar",16,800,25000,48,5,.5);
                for (int c : new int[]{24,55}) {
                    for (int n : new int[]{50,87,93,100,200}) for (int e : new int[]{18410,25000,50180})
                        run(o,h,"grid",c,n,e,48,5,1);
                    run(o,h,"space",c,93,25000,96,5,1);
                    run(o,h,"time",c,93,25000,48,1,1);
                    run(o,h,"similar",c,744,25000,48,5,.5);
                }
            }
            if (o.checkError()) throw new IOException("Incomplete harvest");
        }
    }
}
