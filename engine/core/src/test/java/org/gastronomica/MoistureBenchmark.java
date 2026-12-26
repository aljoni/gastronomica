package org.gastronomica;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.IntFunction;
import java.util.function.Supplier;

/** Paired, single-worker end-to-end timings. See docs/moisture-performance.md. */
public final class MoistureBenchmark {
    private static final int WARMUPS = 3;
    private static final int ROUNDS = 7;
    private static final int SECONDS = 1200;

    private MoistureBenchmark() {}

    private record Experiment(Ingredient ingredient, double initialC, double thicknessM,
                              Boundary air, MoistureMaterial material, boolean drains) {
        SpatialFood start(Geometry geometry, double step) {
            double mass = geometry.volumeM3() * ingredient.densityKgM3();
            var food = new Mixture(new Parameters(step, 1, 1, .06)).add(ingredient, mass, initialC);
            return SpatialFood.uniform(food, geometry, Transport.defaults());
        }

        void run(int cells, double step) {
            var geometry = Geometry.slab(thicknessM, .010, cells);
            int batches = Math.max(1, (int) (28_800 * step / (SECONDS * cells)));
            var spatial = new Trial<>(batches, () -> start(geometry, step).advance(SECONDS, air, air).observe());
            var porous = new Trial<>(batches, () -> {
                var food = PorousFood.from(start(geometry, step), material);
                food.advance(SECONDS, air, air, drains, drains);
                return food.observe();
            });
            // Alternate order to reduce bias from JVM warmup and host frequency changes.
            for (int i = -WARMUPS; i < ROUNDS; i++) {
                if (i % 2 == 0) spatial.round(i);
                porous.round(i);
                if (i % 2 != 0) spatial.round(i);
            }
            var old = spatial.expected;
            var next = porous.expected;
            String prefix = ingredient.id() + "\t" + cells + "\t" + step + "\t" + batches + "\t";
            spatial.print(prefix + "spatial03", cells, i -> old.cells().get(i).food(),
                    old.meanTemperatureC(), old.massKg(), old.waterKg(),
                    old.balance().lowHeatJ() + old.balance().highHeatJ(),
                    old.balance().residualKg(), old.balance().residualJ());
            porous.print(prefix + "porous04", cells, i -> next.cells().get(i).food(),
                    next.meanC(), next.massKg(), next.waterKg(),
                    next.balance().lowHeatJ() + next.balance().highHeatJ(),
                    next.balance().residualKg(), next.balance().residualJ());
        }
    }

    private static final class Trial<T> {
        private final Supplier<T> prepare;
        private final T expected;
        private final Object[] results;
        private final double[] samples = new double[ROUNDS];

        Trial(int count, Supplier<T> prepare) {
            this.prepare = prepare;
            expected = prepare.get();
            results = new Object[count];
        }

        void round(int index) {
            long start = System.nanoTime();
            for (int i = 0; i < results.length; i++) results[i] = prepare.get();
            long nanos = System.nanoTime() - start;
            for (Object result : results) {
                if (!expected.equals(result)) throw new AssertionError("Final profiles differ across repeats");
            }
            if (index >= 0) samples[index] = nanos * 1e-6 / results.length;
        }

        void print(String label, int n, IntFunction<Observation> cell, double meanC,
                   double massKg, double waterKg, double heatJ, double residualKg, double residualJ) {
            Arrays.sort(samples);
            double core = probe(cell, n, .5);
            double near = probe(cell, n, 1.0 / 16);
            System.out.printf(Locale.ROOT,
                    "%s\t%.3f\t%.3f\t%.3f\t%.3f\t%.3f\t%.3f\t%.3f\t%.4f\t%.4f\t%.2f\t%.3g\t%.3g%n",
                    label, samples[ROUNDS / 2], samples[0], samples[ROUNDS - 1], core, near,
                    cell.apply(0).temperatureC(), meanC, massKg * 1000, waterKg * 1000, heatJ, residualKg, residualJ);
        }
    }

    // Linear interpolation between cell centres at a fixed fraction of the slab thickness.
    private static double probe(IntFunction<Observation> cell, int n, double fraction) {
        double index = n * fraction - .5;
        int i = (int) index;
        double low = cell.apply(i).temperatureC();
        return low + (index - i) * (cell.apply(i + 1).temperatureC() - low);
    }

    public static void main(String[] args) {
        System.out.printf(Locale.ROOT, "# %s %s %s, %d processors, %s %s, max heap %d MiB%n",
                System.getProperty("os.name"), System.getProperty("os.version"), System.getProperty("os.arch"),
                Runtime.getRuntime().availableProcessors(), System.getProperty("java.vendor"), Runtime.version(),
                Runtime.getRuntime().maxMemory() >> 20);
        System.out.printf(Locale.ROOT, "# One worker, %d warmup and %d timed rounds, %d s per preparation%n",
                WARMUPS, ROUNDS, SECONDS);
        System.out.println("ingredient\tcells\tstepS\tbatches\tmodel\tmedianMs\tminMs\tmaxMs"
                + "\tcoreC\tnearC\tfirstCellC\tmeanC\tmassG\twaterG\tboundaryHeatJ\tresidualKg\tresidualJ");
        var catalogue = Ingredients.builtIn();
        var dry = new Experiment(catalogue.get("potato"), 20, .008,
                Boundary.air(60, 18, 0, .012, 1200), MoistureMaterial.defaults(), false);
        var cook = new Experiment(catalogue.get("chicken"), 10, .020,
                Boundary.air(95, 55, 0, .002, 1000), MoistureMaterial.muscle(), true);
        for (var experiment : new Experiment[]{dry, cook}) {
            for (double step : new double[]{.5, 2}) {
                for (int cells : new int[]{12, 24, 48}) experiment.run(cells, step);
            }
        }
    }
}
