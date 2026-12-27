import org.gastronomica.oil.OilTransfer.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

import static java.lang.StrictMath.*;

/** Fixed-geometry capillary controls against CT observations. See Crust.md and lipid-evidence.md. */
public final class Crust {
    private static final double R = .00275, H = .001, VOLUME = PI * R * R * H;
    private static final String SHA = "eab9d788137f45e23c4df0d20e62606e88316bc2b489bdf4be5f87d66769705b";

    record Datum(int fryC, int coolingS, int n, double oil, double sd, double porosity) {}
    record Case(String name, double k, double phi, double coverage, double depthMm,
                double throatUm, double angle, double supplyUm, double muMilli, double gammaMilli) {}

    // A fixed comparison set. No observation selects a case or enters the hydraulic calculation.
    static List<Case> cases() {
        double low = 2e-15, high = 12e-15, tube = .30 * 1e-5 * 1e-5 / 8;
        return List.of(
            new Case("blocked",       0,   .30, 1,  .50, 10, 60, 500,  6.57, 26.5),
            new Case("straight",      tube,.30, 1,  .50, 10,  0, 500,  6.57, 26.5),
            new Case("lowK",          low, .30, 1,  .50, 10, 60, 500,  6.57, 26.5),
            new Case("highK",         high,.30, 1,  .50, 10, 60, 500,  6.57, 26.5),
            new Case("openingsOnly",  low, .30, .2, .50, 10, 60, 500,  6.57, 26.5),
            new Case("supplyLimited", low, .30, 1,  .50, 10, 60,  50,  6.57, 26.5),
            new Case("thinner",       low, .30, 1,  .25, 10, 60, 500,  6.57, 26.5),
            new Case("thicker",       low, .30, 1, 1.00, 10, 60, 500,  6.57, 26.5),
            new Case("lessSpace",     low, .10, 1,  .50, 10, 60, 500,  6.57, 26.5),
            new Case("moreSpace",     low, .60, 1,  .50, 10, 60, 500,  6.57, 26.5),
            new Case("narrow",        low, .30, 1,  .50,  5, 60, 500,  6.57, 26.5),
            new Case("wide",          low, .30, 1,  .50, 50, 60, 500,  6.57, 26.5),
            new Case("wetting",       low, .30, 1,  .50, 10,  0, 500,  6.57, 26.5),
            new Case("weakWetting",   low, .30, 1,  .50, 10, 85, 500,  6.57, 26.5),
            new Case("nonwetting",    low, .30, 1,  .50, 10,105, 500,  6.57, 26.5),
            new Case("coolerOil",     low, .30, 1,  .50, 10, 60, 500, 11.99, 28.6),
            new Case("hotterOil",     low, .30, 1,  .50, 10, 60, 500,  4.99, 25.6),
            new Case("otherTension",  low, .30, 1,  .50, 10, 60, 500,  6.57, 25.3)
        );
    }

    static List<Datum> read(Path source) throws Exception {
        String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(source)));
        if (!sha.equals(SHA)) throw new IllegalArgumentException("Expected the credited observations.csv, LF endings");
        var data = new ArrayList<Datum>();
        for (String line : Files.readAllLines(source).subList(1, 19)) {
            String[] s = line.split(",");
            data.add(new Datum(Integer.parseInt(s[0]), Integer.parseInt(s[1]), Integer.parseInt(s[2]),
                Double.parseDouble(s[3]), Double.parseDouble(s[4]), Double.parseDouble(s[7])));
        }
        return data;
    }

    static void compare(Case c, List<Datum> group) {
        // Equivalent planar area times thickness equals the wet angular portion of the annulus.
        double depth = c.depthMm * .001;
        double area = c.coverage * PI * (2*R - depth) * H;
        var oil = new Oil(854, c.muMilli * .001);
        var throat = new Meniscus(c.throatUm * 1e-6, c.gammaMilli * .001, c.angle);
        double initial = c.supplyUm * 1e-6 * area * oil.densityKgM3();
        var p = new Patch(oil, area, List.of(new Layer(depth, c.phi, c.k)), throat,
            Defender.vented(), initial, 0, 0);
        var state = p.start();
        double first = Double.NaN, last = 0, sse = 0, bias = 0;
        for (Datum obs : group) {
            state = state.advance(obs.coolingS - state.seconds(), 0);
            // Closed form for a single homogeneous, horizontal patch with finite supply.
            double virgin = sqrt(2 * c.k * max(0, throat.suctionPa()) * obs.coolingS /
                    (c.phi * oil.viscosityPaS()));
            double expected = min(virgin, min(depth, c.supplyUm * 1e-6 / c.phi));
            double pct = 100 * state.absorbedKg() / (oil.densityKgM3() * VOLUME);
            if (!(abs(state.residualKg()) < 1e-15 && abs(state.frontM() - expected) < 1e-14
                    && abs(pct - 100 * c.phi * area * expected / VOLUME) < 1e-10))
                throw new IllegalStateException("Balance or analytical limit failed in " + c.name);
            if (Double.isNaN(first)) first = pct;
            last = pct;
            double delta = pct - obs.oil;
            bias += delta;
            sse += delta * delta;
            System.out.printf(Locale.ROOT,"%s,%d,%d,%d,%.6f,%.6f,%.6f,%.9f,%.9f,%.9f,%.9f,%.9f,%.9f,%.9f\n",
                c.name, obs.fryC, obs.coolingS, obs.n, obs.oil, obs.sd, obs.porosity, pct, delta,
                obs.oil - group.getFirst().oil, pct - first, state.frontM()*1e3,
                state.panKg()*1e6, state.absorbedKg()*1e6);
        }
        System.err.printf(Locale.ROOT,"%s,%d,%.9f,%.9f,%.9f,%.9f,%.9f\n", c.name, group.getFirst().fryC,
            bias / group.size(), sqrt(sse / group.size()), first, last, last-first);
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Supply kitchen/observations.csv");
        var observations = read(Path.of(args[0]));
        System.out.print("case,fryC,coolingS,n,oilPct,oilSdPct,porosityPct,predictedPct,errorPp,"
            + "observedChangePp,predictedChangePp,frontMm,remainingDonorMg,absorbedMg\n");
        System.err.print("case,fryC,biasPp,rmsePp,predicted8Pct,predicted63Pct,predictedChangePp\n");
        for (Case c : cases()) for (int i=0; i<observations.size(); i+=6)
            compare(c, observations.subList(i, i+6));
    }
}
