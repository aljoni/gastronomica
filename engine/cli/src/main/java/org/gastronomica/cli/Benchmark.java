package org.gastronomica.cli;

import org.gastronomica.Action;
import org.gastronomica.Environment;
import org.gastronomica.Ingredients;
import org.gastronomica.Mixture;
import org.gastronomica.Observation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

/** Local throughput study of independent batches. No timing assertions or external dependencies. */
public final class Benchmark {
    private static final Ingredients FOOD = Ingredients.builtIn();
    private static final int BATCHES = 96;
    private static final int WARMUP = 3;
    private static final int SAMPLES = 7;

    private Benchmark() {}

    private static Observation bread() {
        return new Mixture()
                .add(FOOD.get("flour"), .5, 22).add(FOOD.get("water"), .325, 30)
                .add(FOOD.get("salt"), .009, 22).add(FOOD.get("yeast"), .005, 22)
                .advance(60, Environment.insulated(), Action.STIR, .9)
                .advance(480, Environment.insulated(), Action.KNEAD, .9)
                .advance(3600, new Environment(28, 2, 0, 1))
                .advance(1800, new Environment(210, 1.8, .00012, .02)).observe();
    }

    private static Observation stew() {
        return new Mixture()
                .add(FOOD.get("onion"), .1, 20).add(FOOD.get("carrot"), .1, 15)
                .add(FOOD.get("mushroom"), .1, 12)
                .advance(12, Environment.insulated(), Action.GRIND, .55)
                .add(FOOD.get("beef"), .25, 8).add(FOOD.get("potato"), .25, 18)
                .add(FOOD.get("tomato"), .15, 20).add(FOOD.get("water"), .55, 20)
                .add(FOOD.get("salt"), .012, 20)
                .advance(60, Environment.insulated(), Action.STIR, .7)
                .advance(3000, new Environment(120, 18, .00016, .04)).observe();
    }

    private static long run(ExecutorService executor, Supplier<Observation> scenario,
                            Observation expected) throws Exception {
        var tasks = new ArrayList<Callable<Observation>>(BATCHES);
        for (int i = 0; i < BATCHES; i++) tasks.add(scenario::get);
        long start = System.nanoTime();
        var results = executor.invokeAll(tasks);
        long elapsed = System.nanoTime() - start;
        for (var result : results) {
            if (!expected.equals(result.get())) throw new AssertionError("Concurrent result mismatch");
        }
        return elapsed;
    }

    private static void measure(String label, Supplier<Observation> scenario, int threads) throws Exception {
        var reference = scenario.get();
        double[] rates = new double[SAMPLES];
        try (var workers = Executors.newFixedThreadPool(threads)) {
            for (int i = -WARMUP; i < SAMPLES; i++) {
                long elapsed = run(workers, scenario, reference);
                if (i >= 0) rates[i] = BATCHES * 1e9 / elapsed;
            }
        }
        Arrays.sort(rates);
        double median = rates[SAMPLES / 2];
        System.out.printf(Locale.ROOT, "%s %.0f steps, %d workers, %.1f batches/s [%.1f .. %.1f], %.0f steps/s%n",
                label, reference.seconds(), threads, median, rates[0], rates[SAMPLES - 1], median * reference.seconds());
    }

    /** Run three warmup and seven measured rounds per case and report median and range. */
    public static void main(String[] args) throws Exception {
        int cpus = Runtime.getRuntime().availableProcessors();
        System.out.printf(Locale.ROOT, "%s %s %s, %d processors, %s %s, max heap %d MiB%n",
                System.getProperty("os.name"), System.getProperty("os.version"), System.getProperty("os.arch"),
                cpus, System.getProperty("java.vendor"), Runtime.version(), Runtime.getRuntime().maxMemory() >> 20);
        System.out.printf(Locale.ROOT, "%d batches/round, %d warmups, %d timed rounds, median [min .. max]%n",
                BATCHES, WARMUP, SAMPLES);
        for (int workers : new int[]{1, Math.min(8, cpus)}) {
            measure("bread", Benchmark::bread, workers);
            measure("stew", Benchmark::stew, workers);
            if (cpus == 1) break;
        }
    }
}
