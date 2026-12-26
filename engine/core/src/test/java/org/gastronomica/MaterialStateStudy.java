package org.gastronomica;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.gastronomica.Component.PROTEIN;

/** Frozen isothermal hypotheses and dry-limit sensitivity. Writes TSV, reads no outcomes. */
public final class MaterialStateStudy {
    private MaterialStateStudy() {}

    public static void main(String[] args) throws IOException {
        if (args.length != 1) throw new IllegalArgumentException("Expected a results directory");
        var directory = Files.createDirectories(Path.of(args[0]));
        dry(directory);
        yolk(directory);
    }

    private static void dry(Path directory) throws IOException {
        Batch protein = new Batch();
        protein.setKg(PROTEIN, 1);
        try (var writer = Files.newBufferedWriter(directory.resolve("dry.tsv"))) {
            writer.write("temperature_C\tseconds\texposure\tpeak_minus_10K\tpeak_plus_10K\tactivation_70_kJ\n");
            for (int c : new int[]{100, 140, 160, 180, 200, 220, 240, 250, 260, 280}) {
                protein.temperatureC = c;
                for (int t : new int[]{60, 600, 1800, 3600}) {
                    writer.write(String.format(Locale.ROOT, "%d\t%d\t%.9g\t%.9g\t%.9g\t%.9g%n",
                            c, t, MaterialState.advance(0, protein, t, 0),
                            sensitivity(c, t, 310, 45.30 * 4184), sensitivity(c, t, 330, 45.30 * 4184),
                            sensitivity(c, t, 320, 70_000)));
                }
            }
        }
    }

    private static double sensitivity(double c, double seconds, double peakC, double activation) {
        double peak = peakC + 273.15;
        double r = 8.314462618;
        double frequency = activation / (3 * r * peak * peak) * StrictMath.exp(activation / (r * peak));
        return -StrictMath.expm1(-seconds * frequency * StrictMath.exp(-activation / (r * (c + 273.15))));
    }

    private static void yolk(Path directory) throws IOException {
        var yolk = Ingredients.builtIn().get("yolk");
        var grid = Geometry.slab(.01, .002, 2);
        var closed = Boundary.insulated();
        try (var writer = Files.newBufferedWriter(directory.resolve("yolk.tsv"))) {
            writer.write("temperature_C\tgel_onset_s\thalf_aggregate_s\thalf_firmness_s\tgel_at_300_s"
                    + "\tgel_at_1800_s\tgel_at_3600_s\tmobility_at_3600_s\tbackbone_at_3600_s\n");
            for (int t = 60; t <= 90; t++) {
                var mixture = new Mixture().add(yolk, grid.volumeM3() * yolk.densityKgM3(), t);
                var sample = PorousFood.uniform(mixture, grid, Transport.defaults(), MoistureMaterial.defaults());
                int onset = 0, aggregate = 0, firm = 0;
                double early = 0, middle = 0;
                for (int i = 1; i <= 3600; i++) {
                    var cell = sample.advance(1, closed, closed).observe().cells().getFirst();
                    double g = cell.structure().gel();
                    if (onset == 0 && g > 0) onset = i;
                    if (aggregate == 0 && cell.food().texture().coagulated() >= .5) aggregate = i;
                    if (firm == 0 && cell.food().texture().firmness() >= .5) firm = i;
                    if (i == 300) early = g;
                    if (i == 1800) middle = g;
                }
                var state = sample.observe().cells().getFirst().structure();
                writer.write(String.format(Locale.ROOT, "%d\t%s\t%s\t%s\t%.7f\t%.7f\t%.7f\t%.7f\t%.7f%n",
                        t, event(onset), event(aggregate), event(firm), early, middle, state.gel(),
                        state.mobility(), state.stiffness()));
            }
        }
    }

    private static String event(int seconds) {
        return seconds == 0 ? ">3600" : Integer.toString(seconds);
    }
}
