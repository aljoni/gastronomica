import java.util.ArrayList;
import java.util.List;
import org.gastronomica.*;

/** Research inputs only. The published Lab projects the specimens and Core advances them. */
final class EggFixture {
    static final Boundary RACK = Boundary.air(22, 8, .9, .006, 1200);
    record Station(PanPool pan, List<PorousFood> bacon) {
        Station { bacon = List.copyOf(bacon); }
    }

    static List<PorousFood> egg(int cells) {
        return new Experiment.Sample("egg", 1845, 15, 12, cells, true).project()
                .stream().map(Experiment.Column::copy).toList();
    }

    private static StripAssembly.Environment baconExposure(boolean turned) {
        return StripTrial.control(new Experiment.Exposure(170, 22, 310, true, turned));
    }

    /** Each call constructs a separate branch from the same room-temperature plate. */
    static Station station(String condition, int cells, double dt) {
        if (!(dt >= .001 && dt <= 1) || cells < 8 || cells > 96)
            throw new IllegalArgumentException("Expected 8–96 cells and 0.001–1 s coupling");
        double kg = switch (condition) {
            case "dry", "bacon" -> 0;
            case "thin" -> .001;
            case "ratio" -> .0048568;
            case "deep" -> .008;
            default -> throw new IllegalArgumentException("Unknown plate history");
        };
        var pan = PanPool.empty(22).finite(700, 900, 2.5).setpoint(170);
        pan = idle(pan, 180, dt);
        var prior = new ArrayList<PorousFood>();
        if (condition.equals("bacon")) {
            var sample = new Experiment.Sample("bacon", 19383, 4, 8, cells, true);
            var exposure = new Experiment.Exposure(170, 22, 310, true, false);
            var strip = StripTrial.start(sample, exposure, "dry", StripTrial.COUNT)
                    .strip().body().attach(pan);
            for (int interval = 0; interval < 4; interval++) {
                if (interval > 0) strip = strip.change(baconExposure(interval % 2 == 1));
                strip = strip.advance(120, dt, 22);
            }
            var lifted = strip.detach(RACK);
            pan = lifted.pan();
            for (int i = 0; i < strip.size(); i++)
                for (int j = 0; j < strip.lanes(i); j++) prior.add(lifted.specimen().copyColumn(i, j));
        } else {
            for (int i = 0; i < 4; i++) pan = idle(pan, 120, dt);
        }
        check(pan, prior, 660, 0);
        if (kg > 0) {
            var oil = CookingMedium.Charge.from(Ingredients.builtIn().get("oil"), kg, 22,
                    -20, -1, 0, .040, .0001, 250);
            pan = pan.add(CookingMedium.start(oil));
        }
        pan = pan.setpoint(184);
        int n = (int)Math.ceil(60 / dt);
        for (int tick = 0; tick < n; tick++) {
            pan = pan.advance(60.0/n, 22, false, false, List.of());
            for (var body : prior) body.advance(60.0/n, RACK, RACK, true, true);
        }
        check(pan, prior, 720, kg);
        if (Math.abs(pan.panC() - 184) > 1e-9) throw new IllegalStateException("Plate mismatch");
        return new Station(pan, prior);
    }

    private static PanPool idle(PanPool pan, int seconds, double dt) {
        int n = (int)Math.ceil(seconds / dt);
        for (int i = 0; i < n; i++) pan = pan.advance((double)seconds/n, 22, false, false, List.of());
        return pan;
    }

    private static void check(PanPool pan, List<PorousFood> prior, int seconds, double kg) {
        var profiles = prior.stream().map(PorousFood::observe).toList();
        var b = PanBalance.of(pan, 22, profiles);
        double input = kg + (prior.isEmpty() ? 0 : .036018);
        if (!(Math.abs(pan.seconds() - seconds) < 1e-7
                && profiles.stream().allMatch(p -> Math.abs(p.seconds() - (seconds-180)) < 1e-7)
                && Math.abs(b.inputKg() - input) < 1e-12
                && Math.abs(b.residualKg()) < 1e-11 && Math.abs(b.residualJ()) < 1e-5))
            throw new IllegalStateException("Plate clocks or inventory");
    }
}
