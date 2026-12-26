import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.gastronomica.*;

import static org.gastronomica.Component.*;

/**
 * A configuration and privately owned vertical columns. Each command builds a candidate.
 * A read-only action shares the same columns. All advances use independent solver copies.
 */
record Experiment(Sample sample, Exposure exposure, List<Column> columns, double evaporationGPS, double dripGPS) {
    private static final Ingredients INGREDIENTS = Ingredients.builtIn();

    // Illustrative partition of whole raw bacon into two tissues, see docs/Science.md.
    private static final Ingredient LEAN = new Ingredient("lean",
            Map.of(WATER, .620, PROTEIN, .180, FAT, .147, SALT, .027, GLUCOSE, .009, MINERALS, .017),
            0, 0, 0, 5.8, .05, .02, 1050, .7, 35, .9, 60);
    private static final Ingredient FAT_TISSUE = new Ingredient("adipose",
            Map.of(WATER, .103, PROTEIN, .029, FAT, .843, SALT, .013, GLUCOSE, .003, MINERALS, .009),
            0, 0, 0, 5.8, .01, .01, 940, .3, 35, .8, 60);

    Experiment {
        columns = List.copyOf(columns);
        check("evaporation rate", evaporationGPS, 0, 1e6);
        check("drip rate", dripGPS, 0, 1e6);
        for (var c : columns) if (c.profile.seconds() != columns.getFirst().profile.seconds())
            throw new IllegalArgumentException("Column clocks disagree");
    }

    static void check(String key, double value, double min, double max) {
        if (!(value >= min && value <= max))
            throw new IllegalArgumentException(key + " must be in [" + min + ", " + max + "]");
    }

    record Sample(String food, long seed, double thicknessMm, double initialC, int cells) {
        Sample {
            check("seed", seed, 0, 0xffff_ffffL);
            check("initial °C", initialC, 1, 60);
            check("cells", cells, 8, 96);
            switch (food) {
                case "egg" -> thicknessMm = 15;
                case "bacon" -> check("bacon mm", thicknessMm, 2, 7);
                case "steak" -> check("steak mm", thicknessMm, 12, 50);
                default -> throw new IllegalArgumentException("Unknown sample. Use egg, bacon or steak");
            }
        }

        private Column slab(String name, Ingredient input, double mm, double area, MoistureMaterial law) {
            var grid = Geometry.slab(mm / 1000, area, cells);
            var load = new Mixture().add(input, input.densityKgM3() * grid.volumeM3(), initialC);
            return new Column(name, PorousFood.uniform(load, grid, Transport.defaults(), law));
        }

        private Column yolk() {
            var grid = Geometry.slab(.015, .0012, cells);
            var layers = new ArrayList<Mixture>(cells);
            var white = INGREDIENTS.get("egg_white");
            var yolk = INGREDIENTS.get("yolk");
            // A 2 mm albumen support. Split the interface cell by occupied volume.
            for (int i = 0; i < cells; i++) {
                double f = Math.clamp(2.0 * cells / 15 - i, 0, 1);
                double volume = grid.volumeM3(i);
                Mixture layer = new Mixture();
                if (f > 0) layer.add(white, volume * f * white.densityKgM3(), initialC);
                if (f < 1) layer.add(yolk, volume * (1 - f) * yolk.densityKgM3(), initialC);
                layers.add(layer);
            }
            return new Column("Yolk", PorousFood.layers(layers, grid, Transport.defaults(),
                    Collections.nCopies(cells, MoistureMaterial.defaults())));
        }

        private Column steak() {
            // Direct match to the 28 mm public CLI example, with constant density for other thicknesses.
            double scale = thicknessMm / 28;
            var load = new Mixture().add(INGREDIENTS.get("beef"), .2962064 * scale, initialC)
                    .add(INGREDIENTS.get("glucose"), .0005936 * scale, initialC);
            var grid = Geometry.slab(thicknessMm / 1000, .010, cells);
            return new Column("Beef", PorousFood.uniform(load, grid, Transport.defaults(), MoistureMaterial.muscle()));
        }

        List<Column> project() {
            return switch (food) {
                case "egg" -> List.of(
                        slab("Thin white", INGREDIENTS.get("egg_white"), 2, .0045, MoistureMaterial.defaults()),
                        slab("Thick white", INGREDIENTS.get("egg_white"), 5, .0040, MoistureMaterial.defaults()),
                        yolk());
                case "bacon" -> List.of(
                        slab("Lean", LEAN, thicknessMm, .009 * .55, MoistureMaterial.muscle()),
                        slab("Fat", FAT_TISSUE, thicknessMm, .009 * .45, MoistureMaterial.defaults()));
                case "steak" -> List.of(steak());
                default -> throw new IllegalStateException("Missing sample projection");
            };
        }
    }

    record Exposure(double panC, double ambientC, double h, boolean onPan, boolean turned) {
        Exposure {
            check("pan °C", panC, 5, 260);
            check("ambient °C", ambientC, 5, 50);
            check("contact coefficient", h, 0, 1200);
        }

        Boundary face(boolean high) {
            if (!onPan) return Boundary.air(ambientC, 8, .9, .006, 1200);
            if (high == turned) return Boundary.contact(panC, h);
            return Boundary.air(ambientC + 3, 10, .9, .008, 1200);
        }
    }

    static final class Column {
        final String name;
        final MoistureProfile profile;
        private final PorousFood state;

        Column(String name, PorousFood state) {
            this.name = name;
            this.state = state;
            this.profile = state.observe();
        }
        byte[] save() { return state.save(); }
    }

    double seconds() { return columns.getFirst().profile.seconds(); }

    Experiment change(Exposure next) { return new Experiment(sample, next, columns, evaporationGPS, dripGPS); }

    Experiment step(int ticks) {
        check("ticks", ticks, 1, 60);
        var next = new ArrayList<Column>(columns.size());
        var low = exposure.face(false);
        var high = exposure.face(true);
        double evaporated = 0, drained = 0;
        for (Column c : columns) {
            var state = c.state.copy();
            // The engine's max step is 1 s. Observe the penultimate tick to make the reported
            // rates independent of how a UI groups identical commands at different speeds.
            var previous = ticks == 1 ? c.profile.balance()
                    : state.advance(ticks - 1, low, high, true, true).observe().balance();
            var column = new Column(c.name, state.advance(1, low, high, true, true));
            var end = column.profile.balance();
            evaporated += end.evaporatedKg() - previous.evaporatedKg();
            drained += end.dripKg() - previous.dripKg();
            next.add(column);
        }
        return new Experiment(sample, exposure, next, evaporated * 1000, drained * 1000);
    }
}
