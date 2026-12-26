import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.gastronomica.Deformation;

/** Standalone Java 21 check of the public scalar API against the frozen equations.
 *  Invoke from tools/shrinkage with the 0.6.0 Core JAR on the class path. */
public final class VerifyClosure {
    private static final List<String> MODES = List.of("fixed", "partial", "ideal");
    private static final List<Deformation> LAWS = List.of(
            Deformation.fixed(), Deformation.isotropic(.5), Deformation.isotropic(1));

    // Normalise to 100 cm^3, for which d is water loss in units of 0.1 kg.
    private static final double V0_M3 = 1e-4;
    private static final double WATER_SCALE_KG = 1000 * V0_M3;

    private static double residual(int index, double d, double target) {
        double r = LAWS.get(index).volumeRatio(V0_M3, -d * WATER_SCALE_KG);
        double error = Math.abs(r - target);
        if (!(error < 2e-9)) throw new AssertionError(MODES.get(index) + " at " + d + ": " + r + " != " + target);
        return error;
    }

    public static void main(String[] args) throws IOException {
        var grid = Files.readAllLines(Path.of("predictions.csv"));
        if (grid.size() != 1002) throw new AssertionError("Incomplete grid");
        int count = 0;
        double maxGridError = 0;
        for (int i = 1; i < grid.size(); i++) {
            String[] row = grid.get(i).split(",");
            double d = Double.parseDouble(row[0]);
            for (int j = 0; j < LAWS.size(); j++) {
                double value = Double.parseDouble(row[1 + j]);
                if (value == 0 && d == 1 && j == 2) {
                    // Mathematical endpoint has no dry skeleton. Core must reject.
                    try {
                        LAWS.get(j).volumeRatio(V0_M3, -WATER_SCALE_KG);
                        throw new AssertionError("Accepted zero volume");
                    } catch (IllegalArgumentException expected) {
                        continue;
                    }
                }
                maxGridError = Math.max(maxGridError, residual(j, d, value));
                count++;
            }
        }
        if (count != 3002) throw new AssertionError("Missing prediction");
        System.out.println("Grid predictions " + count + ", maximum difference " + maxGridError);
        System.out.println("Zero-volume endpoint rejected");
    }
}
