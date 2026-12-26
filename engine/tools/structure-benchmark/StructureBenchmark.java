import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.gastronomica.*;

/** Wall-clock comparison of public, one-second interactive updates. Run with run.sh. */
public final class StructureBenchmark {
    private static final Ingredients STOCK = Ingredients.builtIn();
    private static final Boundary PAN = Boundary.contact(210, 250);
    private static final Boundary AIR = Boundary.air(25, 10, .9, .008, 1200);
    private static final Boundary REST = Boundary.air(22, 8, .9, .006, 1200);
    private static final int WARM = 5, MEASURE = 9, DURATION = 960;
    private static volatile MoistureProfile published;

    private enum Mode { FIXED, MOVING, PAIR, RIM }
    private record Trial(Mode mode, int cells) {
        private PorousFood project(double fraction) {
            var m = new Mixture().add(STOCK.get("beef"), .2962064 * fraction, 8)
                    .add(STOCK.get("glucose"), .0005936 * fraction, 8);
            var state = PorousFood.uniform(m, Geometry.slab(.028, .01 * fraction, cells),
                    Transport.defaults(), MoistureMaterial.muscle());
            if (mode != Mode.FIXED) state.deform(Deformation.isotropic(.5));
            return state;
        }

        Result simulate() {
            boolean pair = mode == Mode.PAIR || mode == Mode.RIM;
            double share = pair ? StrictMath.pow(1 - .005 / StrictMath.sqrt(.01 / StrictMath.PI), 2) : 1;
            var a = project(share);
            var b = pair ? project(1 - share) : null;
            MoistureProfile first = null, last = null;
            for (int tick = 0; tick < DURATION; tick++) {
                boolean rest = tick >= 360, turned = tick >= 180;
                var low = rest ? REST : turned ? AIR : PAN;
                var high = rest ? REST : turned ? PAN : AIR;
                if (mode == Mode.RIM) {
                    RimCoupling.advance(a, b, 1, low, high, true, true, turned,
                            rest ? 22 : 25, rest ? 8 : 10);
                } else {
                    a.advance(1, low, high, true, true);
                    if (pair) b.advance(1, low, high, true, true);
                }
                published = first = a.observe();
                if (pair) published = last = b.observe();
            }
            return new Result(first, last);
        }
    }
    private record Result(MoistureProfile disk, MoistureProfile ring) {
        double massKg() { return disk.massKg() + (ring == null ? 0 : ring.massKg()); }
    }

    public static void main(String[] args) {
        boolean old = args[0].equals("0.4.0");
        var modes = old ? List.of(Mode.FIXED) : List.of(Mode.values());
        var trials = new ArrayList<Trial>();
        var references = new java.util.HashMap<Trial, Result>();
        for (var mode : modes) for (int cells : new int[]{16, 40, 96}) {
            var trial = new Trial(mode, cells);
            trials.add(trial);
            references.put(trial, trial.simulate());
        }
        Random random = new Random(52519);
        for (int round = 1 - WARM; round <= MEASURE; round++) {
            Collections.shuffle(trials, random);
            for (var trial : trials) {
                long t = System.nanoTime();
                var result = trial.simulate();
                long ns = System.nanoTime() - t;
                if (!references.get(trial).equals(result)) throw new AssertionError(trial);
                if (round > 0) {
                    System.out.println(args[0] + "," + trial.mode + "," + trial.cells + "," + round + ","
                            + DURATION + "," + ns + "," + result.massKg() + "," + result.disk.meanC());
                }
            }
        }
    }
}
