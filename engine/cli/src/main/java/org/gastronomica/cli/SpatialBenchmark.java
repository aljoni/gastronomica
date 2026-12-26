package org.gastronomica.cli;

import org.gastronomica.Boundary;
import org.gastronomica.Component;
import org.gastronomica.Environment;
import org.gastronomica.Geometry;
import org.gastronomica.Ingredient;
import org.gastronomica.Ingredients;
import org.gastronomica.Mixture;
import org.gastronomica.Observation;
import org.gastronomica.Parameters;
import org.gastronomica.SpatialFood;
import org.gastronomica.SpatialProfile;
import org.gastronomica.Transport;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.Supplier;

/** Single-thread workload comparison with a common physical probe location on every grid. */
public final class SpatialBenchmark {
    private static final Ingredient POTATO = Ingredients.builtIn().get("potato");
    private static final double THICKNESS_M = .030;
    private static final double FACE_M2 = .010;
    private static final double SECONDS = 1200;
    private static final Boundary AIR = Boundary.air(85, 15, 0, .012, 1000);
    private static final int WARMUPS = 3;
    private static final int ROUNDS = 5;

    private SpatialBenchmark() {}

    private static Environment lumpedAir() {
        double t = AIR.airC();
        // Use the same Buck saturation relation as the bulk thermal solver.
        double saturation = 611.21 * StrictMath.exp((18.678 - t / 234.5) * t / (257.14 + t));
        double area = 2 * FACE_M2;
        double rate = AIR.transferMPerS() * area * 101325 / (461.5 * (t + 273.15));
        return new Environment(t, area * AIR.convectionWPerM2K(), rate, AIR.vaporPa() / saturation);
    }

    private static Mixture potato(double step) {
        return new Mixture(new Parameters(step, 1, 1, .06)).add(POTATO, .324, 20);
    }

    private static SpatialProfile slab(Geometry geometry, double step) {
        return SpatialFood.uniform(potato(step), geometry, Transport.defaults()).advance(SECONDS, AIR, AIR).observe();
    }

    private record Probes(double centerC, double nearC, double meanC, double waterG) {
        static Probes from(SpatialProfile profile) {
            // Sample at 15 mm and 1.875 mm. The outermost cell center would move with resolution.
            return new Probes(interpolate(profile, THICKNESS_M / 2), interpolate(profile, THICKNESS_M / 16),
                    profile.meanTemperatureC(), profile.waterKg() * 1000);
        }

        static Probes from(Observation bulk) {
            double t = bulk.temperatureC();
            return new Probes(t, t, t, bulk.kg(Component.WATER) * 1000);
        }

        private static double interpolate(SpatialProfile profile, double locationM) {
            double index = locationM / profile.geometry().spacingM() - .5;
            int i = (int) StrictMath.floor(index);
            var cells = profile.cells();
            double a = cells.get(i).food().temperatureC();
            double b = cells.get(i + 1).food().temperatureC();
            return a + (index - i) * (b - a);
        }
    }

    private record Timing<T>(T expected, int perRound, double medianMs, double minMs, double maxMs) {}

    private static <T> Timing<T> time(Supplier<T> prepare, int perRound) {
        T expected = prepare.get();
        Object[] observed = new Object[perRound];
        double[] samples = new double[ROUNDS];
        for (int round = -WARMUPS; round < ROUNDS; round++) {
            long start = System.nanoTime();
            for (int i = 0; i < perRound; i++) observed[i] = prepare.get();
            long nanos = System.nanoTime() - start;
            for (Object actual : observed) {
                if (!expected.equals(actual)) throw new AssertionError("Non-deterministic final observation");
            }
            if (round >= 0) samples[round] = nanos * 1e-6 / perRound;
        }
        Arrays.sort(samples);
        return new Timing<>(expected, perRound, samples[ROUNDS / 2], samples[0], samples[ROUNDS - 1]);
    }

    private static void report(String model, int cells, double step, Timing<?> time, Probes p, Probes ref) {
        System.out.printf(Locale.ROOT,
                "%s\t%d\t%.2f\t%d\t%.4f\t%.4f\t%.4f\t%.2f\t%.5f\t%.5f\t%.5f\t%.5f\t%+.5f\t%+.5f\t%+.5f\t%+.5f%n",
                model, cells, step, time.perRound, time.medianMs, time.minMs, time.maxMs, 1000 / time.medianMs,
                p.centerC, p.nearC, p.meanC, p.waterG, p.centerC - ref.centerC, p.nearC - ref.nearC,
                p.meanC - ref.meanC, p.waterG - ref.waterG);
    }

    /** Tab-separated output, with run context in comment lines. */
    public static void main(String[] args) {
        System.out.printf(Locale.ROOT, "# %s %s %s, %d processors, %s %s, max heap %d MiB%n",
                System.getProperty("os.name"), System.getProperty("os.version"), System.getProperty("os.arch"),
                Runtime.getRuntime().availableProcessors(), System.getProperty("java.vendor"), Runtime.version(),
                Runtime.getRuntime().maxMemory() >> 20);
        var bulkAir = lumpedAir();
        System.out.printf(Locale.ROOT, "# One worker, %d warmups, %d timed rounds, bulk forcing %s%n",
                WARMUPS, ROUNDS, bulkAir);
        System.out.println("model\tcells\tstepS\tperRound\tmedianMs\tminMs\tmaxMs\tbatchesPerS"
                + "\tcenterC\tnearC\tmeanC\twaterG\tdCenterK\tdNearK\tdMeanK\tdWaterG");
        var fine = Geometry.slab(THICKNESS_M, FACE_M2, 96);
        var reference = time(() -> slab(fine, .25), 1);
        var ref = Probes.from(reference.expected);
        report("reference", fine.cells(), .25, reference, ref, ref);
        for (double step : new double[]{.5, 2}) {
            var bulk = time(() -> potato(step).advance(SECONDS, bulkAir).observe(), 16);
            report("bulk", 1, step, bulk, Probes.from(bulk.expected), ref);
            for (int n : new int[]{8, 24, 48}) {
                var geometry = Geometry.slab(THICKNESS_M, FACE_M2, n);
                int perRound = Math.max(1, (int) (24_000 * step / (SECONDS * n)));
                var spatial = time(() -> slab(geometry, step), perRound);
                report("slab", n, step, spatial, Probes.from(spatial.expected), ref);
            }
        }
    }
}
