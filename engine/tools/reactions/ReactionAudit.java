package org.gastronomica;

import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import static java.lang.StrictMath.*;

/**
 * Retrospective diagnostic only. Drive the actual Core reaction step with a
 * prescribed uniform temperature. See docs/reaction-audit.md for assay limits.
 */
public final class ReactionAudit {
    private static final Ingredient YOLK = Ingredients.builtIn().get("yolk");

    // Vega & Mercadé-Prieto (2011), pp.153–154. Times in seconds.
    private record Program(double target, double early, double late) {
        Program(int t) {
            this(t, t <= 62 ? 2 : t <= 66 ? 2.3 : 2.9, t <= 62 ? 2 : t <= 66 ? .32 : .69);
        }

        double time(double t) {
            return 60 * ((min(t, 60) - 25) / early + max(0, t - 60) / late);
        }

        double temperature(double seconds) {
            return min(target, seconds <= time(60) ? 25 + seconds * early / 60
                    : 60 + (seconds - time(60)) * late / 60);
        }
    }

    private static double onset(Program p, boolean ramp, double dt) {
        Batch b = Batch.from(YOLK, 1, ramp ? 25 : p.target, 0);
        double origin = ramp ? p.time(p.target - 1) : 0;
        for (int i = 0; i * dt < 3600 + origin; i++) {
            if (ramp) b.temperatureC = p.temperature((i + .5) * dt);
            Structure.step(b, Action.REST, 0, dt);
            // Yolk has no gluten or starch. No drying or damage in this test.
            double links = b.kg(Component.PROTEIN) * b.coagulated / (.075 * b.massKg());
            if (MaterialState.connected(links) > 0) return (i + 1) * dt - origin;
        }
        throw new IllegalStateException("No onset within window");
    }

    // Least-squares slope of ln(time) against 1/K, multiplied by R.
    private static double apparent(double[] t) {
        double[] x = new double[t.length];
        for (int i = 0; i < x.length; i++) x[i] = 1 / (333.15 + i);
        double mean = Arrays.stream(x).average().orElseThrow();
        double xy = 0, xx = 0;
        for (int i = 0; i < x.length; i++) {
            xy += (x[i] - mean) * log(t[i]);
            xx += (x[i] - mean) * (x[i] - mean);
        }
        return .008314462618 * xy / xx;
    }

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.ROOT);
        Path out = Files.createDirectories(Path.of(args[0]));
        Path frozen = Path.of("docs/data/structure");
        var study = Files.readAllLines(frozen.resolve("yolk.tsv"));
        double[][] seconds = new double[3][11];
        double maxChange = 0;
        try (var w = new PrintWriter(out.resolve("ramp.tsv").toFile())) {
            w.println("target_C\tiso_gel_s\tiso_half_aggregate_s\tiso_half_firmness_s"
                    + "\tclock_origin_s\tramp_gel_from_origin_s");
            for (int i = 0; i <= 10; i++) {
                int t = 60 + i;
                var p = new Program(t);
                var b = study.get(i + 1).split("\t");
                if (Integer.parseInt(b[0]) != t
                        || onset(p, false, 1) != Double.parseDouble(b[1])) throw new AssertionError(t);
                for (int j = 0; j < 3; j++) seconds[j][i] = Double.parseDouble(b[j+1]);
                double ramp = onset(p, true, .0625);
                maxChange = max(maxChange, abs(onset(p, true, .25) - ramp));
                w.printf("%d\t%s\t%s\t%s\t%.3f\t%.3f%n", t, b[1], b[2], b[3],
                        p.time(t - 1), ramp);
            }
        }
        System.out.printf("Ramp maximum absolute refinement change %.4f s%n", maxChange);
        try (var w = new PrintWriter(out.resolve("sensitivity.tsv").toFile())) {
            w.println("endpoint\tapparent_kJ_mol\ttime_60_over_70");
            String[] names = {"iso_gel", "iso_half_aggregate", "iso_half_firmness"};
            for (int j = 0; j < seconds.length; j++) {
                var s = seconds[j];
                w.printf("%s\t%.2f\t%.2f%n", names[j], apparent(s), s[0] / s[10]);
            }
        }
        try (var w = new PrintWriter(out.resolve("exposure.tsv").toFile())) {
            w.println("cell_C\tseconds\tactivity\tdry_protein_index\tdose_mass_change_kg\tdose_enthalpy_change_J");
            for (int t : new int[]{180, 184, 220, 240, 260}) {
                var b = new Batch();
                b.setKg(Component.PROTEIN, 1);
                b.temperatureC = t;
                for (double aw : new double[]{0, .5}) {
                    double m = b.massKg(), h = b.enthalpy();
                    double d = MaterialState.advance(0, b, 9000, aw);
                    if (m != b.massKg() || h != b.enthalpy()) throw new AssertionError("Diagnostic modified state");
                    w.printf("%d\t9000\t%.1f\t%.7f\t%.0f\t%.0f%n", t, aw, d, b.massKg()-m, b.enthalpy()-h);
                }
            }
        }
    }
}
