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
record Experiment(Sample sample, Exposure exposure, List<Column> columns, double evaporationGPS, double dripGPS,
                  CookingMedium medium, StripTrial strip, PanPool station) {
    Experiment(Sample sample, Exposure exposure, List<Column> columns, double vapor, double drip,
               CookingMedium medium, StripTrial strip) {
        this(sample,exposure,columns,vapor,drip,medium,strip,null);
    }
    Experiment(Sample sample, Exposure exposure, List<Column> columns, double vapor, double drip,
               CookingMedium medium) {
        this(sample,exposure,columns,vapor,drip,medium,null);
    }
    Experiment(Sample sample, Exposure exposure, List<Column> columns, double evaporationGPS, double dripGPS) {
        this(sample, exposure, columns, evaporationGPS, dripGPS, null);
    }
    private static final Ingredients INGREDIENTS = Ingredients.builtIn();

    // Illustrative partition of whole raw bacon into two tissues, see docs/Science.md.
    static final Ingredient LEAN = new Ingredient("lean",
            Map.of(WATER, .620, PROTEIN, .180, FAT, .147, SALT, .027, GLUCOSE, .009, MINERALS, .017),
            0, 0, 0, 5.8, .05, .02, 1050, .7, 35, .9, 60);
    static final Ingredient FAT_TISSUE = new Ingredient("adipose",
            Map.of(WATER, .103, PROTEIN, .029, FAT, .843, SALT, .013, GLUCOSE, .003, MINERALS, .009),
            0, 0, 0, 5.8, .01, .01, 940, .3, 35, .8, 60);

    Experiment {
        columns = List.copyOf(columns);
        if (station != null) {
            if (sample.rim || station.targetC() != exposure.panC || station.medium() != medium
                    || station.seconds() != Math.rint(station.seconds())
                    || station.capacityJPerK() != 700 || station.powerW() != 900 || station.lossWPerK() != 2.5
                    || (strip != null && strip.body().pool().orElseThrow() != station)
                    || (!columns.isEmpty() && (station.seconds() < columns.getFirst().profile.seconds()
                            || sample.food.equals("egg") != (strip == null)))
                    || (columns.isEmpty() && (strip != null || evaporationGPS != 0 || dripGPS != 0)))
                throw new IllegalArgumentException("Inconsistent pan session");
        } else if (columns.isEmpty()) {
            throw new IllegalArgumentException("Missing specimen");
        } else if (medium != null && (!sample.food.equals("steak") || medium.seconds() > columns.getFirst().profile.seconds()+1e-7))
            throw new IllegalArgumentException("Inconsistent cooking medium");
        check("evaporation rate", evaporationGPS, 0, 1e6);
        check("drip rate", dripGPS, 0, 1e6);
        for (var c : columns) if (c.profile.seconds() != columns.getFirst().profile.seconds())
            throw new IllegalArgumentException("Column clocks disagree");
    }

    static void check(String key, double value, double min, double max) {
        if (!(value >= min && value <= max))
            throw new IllegalArgumentException(key + " must be in [" + min + ", " + max + "]");
    }

    record Sample(String food, long seed, double thicknessMm, double initialC, int cells, boolean moving, boolean rim) {
        Sample(String food, long seed, double thicknessMm, double initialC, int cells, boolean moving) {
            this(food, seed, thicknessMm, initialC, cells, moving, false);
        }
        Sample(String food, long seed, double thicknessMm, double initialC, int cells) {
            this(food, seed, thicknessMm, initialC, cells, false);
        }
        Deformation motion() { return moving ? Deformation.isotropic(.5) : Deformation.fixed(); }
        Sample {
            if (rim && (!moving || !food.equals("steak"))) throw new IllegalArgumentException("Rim trial requires a moving steak");
            check("seed", seed, 0, 0xffff_ffffL);
            check("initial °C", initialC, 1, 60);
            check("cells", cells, 8, 96);
            switch (food) {
                case "egg" -> check("dome mm", thicknessMm, 9, 21);
                case "bacon" -> check("bacon mm", thicknessMm, 2, 7);
                case "steak" -> check("steak mm", thicknessMm, 12, 50);
                default -> throw new IllegalArgumentException("Unknown sample. Use egg, bacon or steak");
            }
        }

        Column slab(String name, Ingredient input, double mm, double area, MoistureMaterial law) {
            var grid = Geometry.slab(mm / 1000, area, cells);
            var load = new Mixture().add(input, input.densityKgM3() * grid.volumeM3(), initialC);
            return new Column(name, PorousFood.uniform(load, grid, Transport.defaults(), law).deform(motion()));
        }

        private Column yolk() {
            var grid = Geometry.slab(thicknessMm / 1000, .0012, cells);
            var layers = new ArrayList<Mixture>(cells);
            var white = INGREDIENTS.get("egg_white");
            var yolk = INGREDIENTS.get("yolk");
            // A 2 mm albumen support. Split the interface cell by occupied volume.
            for (int i = 0; i < cells; i++) {
                double f = Math.clamp(2.0 * cells / thicknessMm - i, 0, 1);
                double volume = grid.volumeM3(i);
                Mixture layer = new Mixture();
                if (f > 0) layer.add(white, volume * f * white.densityKgM3(), initialC);
                if (f < 1) layer.add(yolk, volume * (1 - f) * yolk.densityKgM3(), initialC);
                layers.add(layer);
            }
            return new Column("Yolk", PorousFood.layers(layers, grid, Transport.defaults(),
                    Collections.nCopies(cells, MoistureMaterial.defaults())).deform(motion()));
        }

        Column steak(String name, double fraction) {
            // Direct match to the 28 mm public CLI example, with constant density for other thicknesses.
            double scale = thicknessMm / 28 * fraction;
            var load = new Mixture().add(INGREDIENTS.get("beef"), .2962064 * scale, initialC)
                    .add(INGREDIENTS.get("glucose"), .0005936 * scale, initialC);
            var grid = Geometry.slab(thicknessMm / 1000, .010 * fraction, cells);
            return new Column(name, PorousFood.uniform(load, grid, Transport.defaults(), MoistureMaterial.muscle()).deform(motion()));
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
                case "steak" -> {
                    double disk = StrictMath.pow(1 - .005 / StrictMath.sqrt(.010 / StrictMath.PI), 2);
                    yield rim ? List.of(steak("Core", disk), steak("Rim", 1-disk)) : List.of(steak("Beef", 1));
                }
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
        final double vaporRate;
        final double dripRate;

        Column(String name, PorousFood state) {
            this(name, state, null, 0, 0);
        }
        Column(String name, PorousFood state, MoistureProfile.Balance previous, double vapor, double liquid) {
            this.name = name;
            this.state = state;
            this.profile = state.observe();
            vaporRate = previous == null ? vapor : 1000 * (profile.balance().evaporatedKg() - previous.evaporatedKg());
            dripRate = previous == null ? liquid : 1000 * (profile.balance().dripKg() - previous.dripKg());
            check("column vapour rate", vaporRate, 0, 1e6);
            check("column drip rate", dripRate, 0, 1e6);
        }
        PorousFood copy() { return state.copy(); }
        byte[] save() { return state.save(); }
        byte[] legacy() { return state.legacyFixedFrame(); }
        boolean complete() { return state.completeDecompositionHistory(); }
        Geometry reference() { return state.referenceGeometry(); }
    }

    /** A finite plate starts at room temperature. The preset is a definition, not a live specimen. */
    static Experiment empty(Sample preset, Exposure e) {
        var plate = PanPool.empty(e.ambientC).finite(700,900,2.5).setpoint(e.panC);
        return new Experiment(preset,e,List.of(),0,0,null,null,plate);
    }

    boolean empty() { return columns.isEmpty(); }
    boolean independent() { return station != null; }
    PanPool pan() {
        if (independent()) return station;
        return strip == null ? null : strip.body().pool().orElse(null);
    }
    double foodSeconds() { return empty() ? 0 : columns.getFirst().profile.seconds(); }
    double seconds() { return independent() ? station.seconds() : foodSeconds(); }

    Experiment insert() { return insert(sample); }

    /** Start a material clock on the current plate without recreating any environment state. */
    Experiment insert(Sample s) {
        if (!empty()) throw new IllegalArgumentException("A specimen already exists. Return it from the board");
        if (s.rim) throw new IllegalArgumentException("The separate rim trial requires its own experiment");
        var e = new Exposure(exposure.panC,exposure.ambientC,exposure.h,true,false);
        if (s.food.equals("egg"))
            return new Experiment(s,e,s.project(),0,0,medium,null,station);
        var moving = new Sample(s.food,s.seed,s.thicknessMm,s.initialC,s.cells,true);
        return StripTrial.insert(moving,e,station);
    }

    Experiment change(Exposure next) {
        if (strip != null) return strip.change(this,next);
        return new Experiment(sample, next, columns, evaporationGPS, dripGPS, medium, null,
                independent() ? station.setpoint(next.panC) : null);
    }

    Experiment addButter(double grams, double tempC) {
        check("butter g", grams, 2, 40);
        check("butter °C", tempC, 1, 25);
        if (independent()) {
            var charge = CookingMedium.butter(grams/1000,tempC);
            if (strip != null) return strip.add(this,charge);
            return new Experiment(sample, exposure, columns, evaporationGPS, dripGPS, charge, null, station.add(charge));
        }
        if (!sample.food.equals("steak") || medium != null)
            throw new IllegalArgumentException("One cooking medium per steak trial");
        if (strip != null) return strip.add(this, CookingMedium.butter(grams/1000,tempC));
        return new Experiment(sample, exposure, columns, evaporationGPS, dripGPS,
                CookingMedium.butter(grams / 1000, tempC));
    }

    double contactArea() {
        if (!exposure.onPan) return 0;
        double area = 0;
        for (Column c : columns) area += c.profile.geometry().scale();
        return area;
    }

    private FilmContact path(CookingMedium bath) {
        var e = exposure;
        double depth = bath.filmAreaM2() > 0 ? bath.filmVolumeM3() / bath.filmAreaM2() : 0;
        double fraction = e.onPan ? bath.coverage(contactArea()) : 0;
        return new FilmContact(e.panC, bath.temperatureC(), fraction, depth, .17, e.h, e.h);
    }

    Boundary face(boolean high) {
        if (independent() && exposure.onPan && exposure.turned == high)
            return station.contact(exposure.face(high),0,contactArea());
        return medium != null && exposure.onPan && exposure.turned == high ?
                path(medium).boundary() : exposure.face(high);
    }

    private Experiment refine(double dt) {
        if (dt <= 1./1024) throw new IllegalArgumentException("Medium coupling below time resolution");
        return portion(dt / 2).portion(dt / 2);
    }

    // One service interval. All candidates are private until the complete tick succeeds.
    private Experiment portion(double dt) {
        var e = exposure;
        double area = contactArea();
        var bath = medium.advance(dt, e.panC, e.ambientC, area);
        var film = path(bath);
        if (dt * area * film.wetH() > .45 * bath.capacityJPerK()) return refine(dt);
        var low = e.onPan && !e.turned ? film.boundary() : e.face(false);
        var high = e.onPan && e.turned ? film.boundary() : e.face(true);
        var states = columns.stream().map(c -> c.state.copy()).toList();
        if (sample.rim) {
            RimCoupling.advance(states.getFirst(), states.getLast(), dt, low, high, true, true, e.turned,
                    e.ambientC + (e.onPan ? 3 : 0), e.onPan ? 10 : 8);
        } else {
            states.getFirst().advance(dt, low, high, true, true);
        }
        double exchangeJ = 0, drip = 0, sensible = 0;
        var next = new ArrayList<Column>();
        for (int i = 0; i < states.size(); i++) {
            Column old = columns.get(i);
            var state = states.get(i);
            if (e.onPan) {
                var before = old.state.traffic(e.turned);
                var after = state.traffic(e.turned);
                exchangeJ += film.fromFilmJ(before, after);
                drip += after.dripKg() - before.dripKg();
                sensible += after.dripJ() - before.dripJ();
            }
            next.add(new Column(old.name, state));
        }
        if (exchangeJ > bath.availableJ() || exchangeJ < bath.enthalpyJ() - bath.maxEnthalpyJ())
            return refine(dt);
        return new Experiment(sample, e, next, 0, 0, bath.exchange(exchangeJ, drip, sensible));
    }

    private Experiment mediumTick() {
        var updated = portion(1);
        var next = new ArrayList<Column>();
        double vapor = 0, drip = 0;
        for (int i = 0; i < columns.size(); i++) {
            var old = columns.get(i);
            var result = new Column(old.name, updated.columns.get(i).state, old.profile.balance(), 0, 0);
            next.add(result);
            vapor += result.vaporRate;
            drip += result.dripRate;
        }
        return new Experiment(sample, exposure, next, vapor, drip, updated.medium);
    }

    // Flat columns or no specimen. Each accepted second updates the empty or loaded
    // plate exactly once. The same films remain in the pan during board cooling.
    private Experiment stationTick() {
        var e = exposure;
        var patches = columns.stream().map(c -> new PanPool.Patch(c.copy(),e.face(e.turned),
                e.face(!e.turned),0,0)).toList();
        var plate = station.advance(1,e.ambientC,e.onPan,e.turned,patches);
        var next = new ArrayList<Column>(columns.size());
        double vapor = 0, drip = 0;
        for (int i=0; i<columns.size(); i++) {
            var old = columns.get(i);
            var c = new Column(old.name, patches.get(i).food(), old.profile.balance(),0,0);
            next.add(c);
            vapor += c.vaporRate;
            drip += c.dripRate;
        }
        return new Experiment(sample,e,next,vapor,drip,plate.medium(),null,plate);
    }

    Experiment step(int ticks) {
        check("ticks", ticks, 1, 60);
        if (strip != null) return strip.step(this,ticks,1);
        if (independent()) {
            Experiment result = this;
            for (int tick=0; tick<ticks; tick++) result = result.stationTick();
            return result;
        }
        if (medium != null) {
            Experiment result = this;
            for (int tick = 0; tick < ticks; tick++) result = result.mediumTick();
            return result;
        }
        var next = new ArrayList<Column>(columns.size());
        var low = exposure.face(false);
        var high = exposure.face(true);
        double evaporated = 0, drained = 0;
        if (sample.rim) {
            var a = columns.getFirst().state.copy();
            var b = columns.getLast().state.copy();
            double air = exposure.ambientC + (exposure.onPan ? 3 : 0);
            double film = exposure.onPan ? 10 : 8;
            if (ticks > 1) RimCoupling.advance(a, b, ticks-1, low, high, true, true, exposure.turned, air, film);
            var beforeA = a.observe().balance();
            var beforeB = b.observe().balance();
            RimCoupling.advance(a, b, 1, low, high, true, true, exposure.turned, air, film);
            var disk = new Column("Core", a, beforeA, 0, 0);
            var rim = new Column("Rim", b, beforeB, 0, 0);
            return new Experiment(sample, exposure, List.of(disk, rim),
                    disk.vaporRate + rim.vaporRate, disk.dripRate + rim.dripRate);
        }
        for (Column c : columns) {
            var state = c.state.copy();
            // The engine's max step is 1 s. Observe the penultimate tick to make the reported
            // rates independent of how a UI groups identical commands at different speeds.
            var previous = ticks == 1 ? c.profile.balance()
                    : state.advance(ticks - 1, low, high, true, true).observe().balance();
            var column = new Column(c.name, state.advance(1, low, high, true, true), previous, 0, 0);
            var end = column.profile.balance();
            evaporated += end.evaporatedKg() - previous.evaporatedKg();
            drained += end.dripKg() - previous.dripKg();
            next.add(column);
        }
        return new Experiment(sample, exposure, next, evaporated * 1000, drained * 1000);
    }
}
