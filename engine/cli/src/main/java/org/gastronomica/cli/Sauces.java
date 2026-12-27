package org.gastronomica.cli;

import org.gastronomica.*;
import org.gastronomica.kettle.Kettle;
import org.gastronomica.kettle.Kettle.Flow;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import java.util.List;
import java.util.Map;

import static org.gastronomica.Component.*;

/** Deterministic saucepan protocols. See lasagne/Sauces.md for assumptions and limits. */
public final class Sauces {
    private Sauces() {}

    /** Post-addition snapshot. Action, stirring and power apply to the next interval. */
    public record Sample(double seconds, String event, double powerW, double stirring, double vesselC,
                         Observation food, double softening, double viscosityRatio, double heatJ,
                         double roomJ, double inputJ, double residualJ, Action action) {
        public boolean viscosityValid() { return viscosityRatio > 0; }
    }

    /** The caller owns the prepared batch. Series samples are immutable observations. */
    public record Result(Mixture batch, List<Sample> series, double capacityJPerK) {
        public Result { series = List.copyOf(series); }
    }

    private static final Ingredients STOCK = Ingredients.builtIn();
    private static final Ingredient CELERY = new Ingredient("celery", Map.of(
            WATER, 0.9543, PROTEIN, 0.0069, FAT, 0.0017, MINERALS, 0.0075,
            FIBRE, 0.016, GLUCOSE, 0.0134, OTHER, 0.0002),
            0, 0, 0, 6, 0.015, 0.005, 1000, 0.1, -10, 0.6, 80);

    private static Ingredient sized(String key, double metres) {
        var a = STOCK.get(key);
        return new Ingredient(key, a.fractions(), a.glutenFraction(), a.yeastFraction(), a.emulsifierFraction(),
                a.ph(), a.bufferCapacity(), metres, a.densityKgM3(), a.umami(), a.fatMeltC(),
                a.coagulableFraction(), a.denaturationC());
    }

    private static Kettle vessel(double diameter, double capacity, double loss) {
        double area = StrictMath.PI * diameter * diameter / 4;
        var v = new Kettle.Vessel(capacity, loss, 14 * area, 310 * area, 0.0015 * area, 22, 0.5);
        // Preserve both historical series. Fibre exposure has no physical interpretation for flour.
        return new Kettle(v, 22, new Parameters(1, 0, 1, 0.06), Kettle.Softening.FIBRE_ARRHENIUS);
    }

    private static void check(double stirring, double dt) {
        if (!(stirring >= 0 && stirring <= 1 && (dt == 1 || dt == 0.5 || dt == 0.25))) {
            throw new IllegalArgumentException("Stirring 0–1, step 1, 0.5 or 0.25 s");
        }
    }

    private static void record(List<Sample> data, Kettle k, String event, double power,
                               Action action, double work, Flow flow, double dt) {
        var current = k.food();
        var reading = new Sample(k.seconds(), event, power, work, k.vesselC(), current,
                k.softening(), flow.ratio(current), k.heatJ(), k.roomJ(), k.inputJ(), k.residualJ(), action);
        if (!(StrictMath.abs(reading.residualJ) < 1e-5
                && StrictMath.abs(current.ledger().residualKg(current.massKg())) < 1e-11
                && current.massKg() > 0 && current.temperatureC() <= 180)) {
            throw new IllegalStateException("Batch outside protocol domain at " + k.seconds() + " s");
        }
        data.add(reading);
        for (int i = 0; i < 1 / dt; i++) k.step(dt, power, action, work, flow);
    }

    public static Result ragu() { return ragu(265, 0.70, 1); }

    /** Oil, diced vegetables, loose mince, crushed tomato and water, then a 90-minute low-power stage. */
    public static Result ragu(double simmerWatts, double stirring, double stepSeconds) {
        check(stirring, stepSeconds);
        if (!(simmerWatts >= 150 && simmerWatts <= 350)) throw new IllegalArgumentException("150–350 W required");
        var k = vessel(0.24, 700, 1.1);
        List<Sample> data = new ArrayList<>();
        for (int s = 0; s < 6390; s++) {
            if (s == 0) k.add(STOCK.get("oil"), 0.020, 22);
            if (s == 90) {
                k.add(sized("carrot", 0.005), 0.050, 20);
                k.add(sized("onion", 0.005), 0.050, 20);
                k.add(CELERY, 0.050, 20);
            }
            if (s == 390) k.add(STOCK.get("beef"), 0.300, 6);
            if (s == 690) {
                k.add(sized("tomato", 0.002), 0.400, 20);
                k.add(STOCK.get("water"), 0.150, 20);
            }
            String event = s < 90 ? "oil" : s < 390 ? "vegetables" : s < 450 ? "beef"
                    : s < 690 ? "saute" : s < 990 ? "tomato" : "simmer";
            double power = s < 90 ? 850 : s < 390 ? 470 : s < 690 ? 600 : s < 990 ? 675 : simmerWatts;
            boolean mash = s >= 390 && s < 450;
            boolean stir = s >= 90 && (s < 990 ? ((s - 90) % 30 < 10 || mash) : (s - 990) % 120 < 10);
            Action action = !stir || stirring == 0 ? Action.REST : mash ? Action.GRIND : Action.STIR;
            record(data, k, event, power, action, stir ? stirring : 0,
                    s >= 690 ? Flow.CONCENTRATE : Flow.NONE, stepSeconds);
        }
        return transfer(k, data, Flow.CONCENTRATE);
    }

    public static Result white() { return white(50, 5, 0.70, 1); }

    /** Milk is split into equal additions over [210, 360) s. Total milk is fixed at 500 g. */
    public static Result white(double flourGrams, int milkDoses, double stirring, double stepSeconds) {
        check(stirring, stepSeconds);
        if (!(flourGrams >= 30 && flourGrams <= 70 && milkDoses >= 1 && milkDoses <= 5)) {
            throw new IllegalArgumentException("30–70 g flour, 1–5 milk doses");
        }
        var k = vessel(0.18, 400, 0.8);
        List<Sample> data = new ArrayList<>();
        int doses = 0;
        for (int s = 0; s < 900; s++) {
            if (s == 0) k.add(STOCK.get("butter"), 0.050, 6);
            if (s == 90) k.add(STOCK.get("flour"), flourGrams / 1000, 20);
            if (doses < milkDoses && s == 210 + 150 * doses / milkDoses) {
                k.add(STOCK.get("milk"), 0.5 / milkDoses, 10);
                doses++;
            }
            String event = s < 90 ? "butter" : s < 210 ? "flour" : s < 360 ? "milk"
                    : s < 540 ? "heat" : "thicken";
            double power = s < 90 ? 350 : s < 210 ? 370 : s < 360 ? 400 : s < 540 ? 670 : 180;
            double work = s < 90 ? 0 : stirring;
            record(data, k, event, power, work > 0 ? Action.STIR : Action.REST, work,
                    s >= 210 ? Flow.SUSPENSION : Flow.NONE, stepSeconds);
        }
        return transfer(k, data, Flow.SUSPENSION);
    }

    /** Emit a verification matrix without touching any user files or the working batch. */
    public static void main(String[] args) {
        if (args.length != 0) throw new IllegalArgumentException("Control matrix takes no arguments");
        System.out.print("run,dtS,stirring,lowPowerW,flourG,milkDoses,endS,foodC,wallC,massG,evaporatedG,"
                + "starchGelFraction,gelG,dispersedFraction,proteinDenaturedFraction,viscosityRatio,"
                + "particleMm,maillardMg,heaterJ,roomJ,vapourJ,peakErrorKg,peakErrorJ,softeningRefPerMin\n");
        for (double dt : new double[]{1, 0.5, 0.25}) {
            trial("ragu", dt, 0.7, 265, 0, 0);
            trial("white", dt, 0.7, 0, 50, 5);
        }
        trial("ragu-no-work", 1, 0, 265, 0, 0);
        trial("ragu-low", 1, 0.7, 215, 0, 0);
        trial("ragu-high", 1, 0.7, 315, 0, 0);
        trial("white-no-work", 1, 0, 0, 50, 5);
        trial("white-lean", 1, 0.7, 0, 35, 5);
        trial("white-rich", 1, 0.7, 0, 65, 5);
        trial("white-one", 1, 0.7, 0, 50, 1);
        if (System.out.checkError()) throw new IllegalStateException("Error writing control matrix");
    }

    private static void trial(String name, double dt, double work, int watts, int flour, int milkDoses) {
        java.util.function.Supplier<Result> run = milkDoses == 0
                ? () -> ragu(watts, work, dt) : () -> white(flour, milkDoses, work, dt);
        Result first = run.get();
        Result repeat = run.get();
        if (!first.series.equals(repeat.series) || !Arrays.equals(first.batch.save(), repeat.batch.save())) {
            throw new IllegalStateException("Non-deterministic protocol " + name);
        }
        var last = first.series.getLast();
        var food = first.batch.observe();
        if (!food.equals(last.food) || !food.equals(Mixture.restore(first.batch.save()).observe())) {
            throw new IllegalStateException("Transfer history mismatch " + name);
        }
        double kgError = 0;
        double energyError = 0;
        for (int t = 0; t < first.series.size(); t++) {
            var row = first.series.get(t);
            var o = row.food;
            double h = o.unfrozenEnthalpyJ();
            double net = row.inputJ + row.heatJ - row.roomJ - o.ledger().vaporEnthalpyJ();
            double error = first.capacityJPerK * (row.vesselC - 22) + h - net;
            energyError = StrictMath.max(energyError, StrictMath.abs(error));
            kgError = StrictMath.max(kgError, StrictMath.abs(o.ledger().residualKg(o.massKg())));
            if (!(o.seconds() == t && row.seconds == t && o.temperatureC() >= 0 && o.temperatureC() <= 180
                    && row.vesselC >= 0 && row.vesselC <= 300 && energyError < 1e-5 && kgError < 1e-11
                    && Double.isFinite(row.viscosityRatio))) {
                throw new IllegalStateException("Invalid observation " + name + " at " + t);
            }
        }
        System.out.printf(Locale.ROOT,
                "%s,%.2f,%.2f,%d,%d,%d,%.0f,%.8f,%.8f,%.8f,%.8f,%.8f,%.8f,%.8f,%.8f,"
                + "%.8f,%.8f,%.8g,%.8f,%.8f,%.8f,%.8g,%.8g,%.8f\n",
                name, dt, work, watts, flour, milkDoses, last.seconds, food.temperatureC(),
                last.vesselC, food.massKg() * 1000, food.ledger().evaporatedKg() * 1000,
                food.texture().gelatinized(), food.texture().gelatinized() * food.kg(STARCH) * 1000,
                food.texture().dispersed(), food.texture().denatured(), last.viscosityRatio,
                food.particleSizeM() * 1000, food.kg(MAILLARD) * 1e6, last.heatJ, last.roomJ,
                food.ledger().vaporEnthalpyJ(), kgError, energyError, Kettle.softeningRatePerSecond(99.5) * 60);
    }

    private static Result transfer(Kettle k, List<Sample> data, Flow flow) {
        var obs = k.food();
        if (!(obs.temperatureC() <= 100 && obs.kg(WATER) > 0)) {
            throw new IllegalStateException("Not a wet transfer");
        }
        data.add(new Sample(k.seconds(), "transfer", 0, 0, k.vesselC(), obs, k.softening(),
                flow.ratio(obs), k.heatJ(), k.roomJ(), k.inputJ(), k.residualJ(), Action.REST));
        return new Result(k.copyBatch(), data, k.vessel().capacityJPerK());
    }
}
