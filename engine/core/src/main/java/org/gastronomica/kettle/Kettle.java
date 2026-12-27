package org.gastronomica.kettle;

import org.gastronomica.*;
import java.util.Objects;

import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;

/**
 * Open, finite-capacity vessel surrounding one well-mixed batch. A kettle owns
 * its Mixture. An observation is immutable and a transfer returns a deep copy.
 * One caller at a time. See lasagne/Sauces.md for reduction and validity limits.
 */
public final class Kettle {
    /** Optional fibre-weighted thermal exposure. It has no effect on the material state. */
    public enum Softening { OFF, FIBRE_ARRHENIUS }

    /** Boundary data in SI units, with temperatures in degrees Celsius. */
    public record Vessel(double capacityJPerK, double wallLossWPerK, double topLossWPerK,
                         double contactWPerK, double evaporationKgPerS,
                         double roomC, double humidity) {
        public Vessel {
            check(capacityJPerK, 1, 1e6);
            check(wallLossWPerK, 0, 1e4);
            check(topLossWPerK, 0, 1e4);
            check(contactWPerK, 0, 1e4);
            check(evaporationKgPerS, 0, 1);
            check(roomC, 0, 100);
            check(humidity, 0, 1);
        }
    }

    /**
     * Dimensionless estimates at a fixed shear condition. Zero means outside
     * the domain. NONE suppresses the rheology correction to stirred contact.
     */
    public enum Flow {
        NONE, SUSPENSION, CONCENTRATE;

        public double ratio(Observation food) {
            if (this == NONE || food.moisture() < 0.5) return 0;
            if (this == CONCENTRATE) {
                // Reference matrix at 20% solids, 60 °C.
                double x = clamp(1 - food.moisture(), 0.15, 0.30);
                return pow(x / 0.20, 2.5) * factor(food.temperatureC(), 30, 2.3);
            }
            double starch = food.kg(STARCH);
            double absorbedKg = min(food.kg(WATER), 4.5 * food.texture().gelatinized() * starch);
            double oilM3 = food.liquidFatKg() * food.texture().dispersed() / 910;
            double phi = (starch / 1450 + absorbedKg / 1000 + oilM3) / food.volumeM3();
            if (!(phi < 0.637)) return 0;
            return pow(1 - phi / 0.637, -2.5 * 0.637) * factor(food.temperatureC(), 20, 4.52);
        }

        private static double factor(double c, double lower, double kcalMol) {
            return exp(kcalMol * 4184 / 8.314462618 * (1 / (clamp(c, lower, 60) + 273.15) - 1 / 333.15));
        }
    }

    private final Vessel vessel;
    private final double initialC;
    private final Softening softeningModel;
    private Mixture batch;
    private double vesselC, seconds, heatJ, inputJ, roomJ, softening;

    public Kettle(Vessel vessel, double initialC, Parameters parameters) {
        this(vessel, initialC, parameters, Softening.OFF);
    }

    /** Select an exposure diagnostic explicitly when its empirical assumptions apply. */
    public Kettle(Vessel vessel, double initialC, Parameters parameters, Softening softeningModel) {
        this.vessel = Objects.requireNonNull(vessel);
        this.softeningModel = Objects.requireNonNull(softeningModel);
        check(initialC, 0, 300);
        this.initialC = vesselC = initialC;
        // Prevent unbooked capacity changes or vented gas from the bulk reaction path.
        if (parameters.fermentationScale() != 0) {
            throw new IllegalArgumentException("Kettle requires fermentationScale = 0");
        }
        batch = new Mixture(parameters);
    }

    public Vessel vessel() { return vessel; }
    public double seconds() { return seconds; }
    public double vesselC() { return vesselC; }
    public double heatJ() { return heatJ; }
    public double roomJ() { return roomJ; }
    public double inputJ() { return inputJ; }
    public Softening softeningModel() { return softeningModel; }
    /** Dimensionless exposure, zero when the diagnostic is off. */
    public double softening() { return softening; }
    public Observation food() { return batch.observe(); }
    public Mixture copyBatch() { return batch.copy(); }

    /** Emitted vapour includes liquid sensible energy. Positive roomJ means loss. */
    public double residualJ() {
        var food = food();
        return vessel.capacityJPerK * (vesselC - initialC)
                + food.unfrozenEnthalpyJ()
                + roomJ + food.ledger().vaporEnthalpyJ() - inputJ - heatJ;
    }

    /** Add unfrozen material. The plant softening indicator is fibre weighted. */
    public void add(Ingredient ingredient, double kg, double celsius) {
        check(celsius, 0, 100);
        if (ingredient.yeastFraction() != 0) throw new IllegalArgumentException("Yeast is unsupported");
        double fibre = softeningModel == Softening.OFF ? 0 : food().kg(FIBRE);
        batch.add(ingredient, kg, celsius);
        inputJ += kg * ingredient.specificHeatJPerKgK() * celsius;
        if (fibre > 0) softening *= fibre / (fibre + kg * ingredient.fraction(FIBRE));
    }

    /** A limited Arrhenius proxy for the softening pathway alone. */
    public static double softeningRatePerSecond(double celsius) {
        check(celsius, 0, 300);
        if (celsius < 70) return 0;
        return (4.5e11 / 60) * exp(-88_000 / 8.314462618 / (min(celsius, 99.5) + 273.15));
    }

    /**
     * Advance by one caller-specified step. The finite wall exchanges exactly
     * the energy debited by Core's thermal solver, after accounting for the
     * parallel top boundary. An unsuccessful step leaves the kettle unchanged.
     */
    public void step(double dt, double watts, Action action, double work, Flow law) {
        Objects.requireNonNull(action);
        Objects.requireNonNull(law);
        check(dt, 1e-6, batch.parameters().maxStepSeconds());
        check(watts, 0, 1e5);
        check(work, 0, action == Action.REST ? 0 : 1);
        var start = food();
        boolean loaded = start.massKg() > 0;
        double ratio = law.ratio(start);
        double wall = loaded ? vessel.contactWPerK * (1 + cbrt(work * work / (ratio > 0 ? ratio : 1))) : 0;
        double top = loaded ? vessel.topLossWPerK : 0;
        double g = wall + top;
        if (dt * (wall + vessel.wallLossWPerK) > 0.2 * vessel.capacityJPerK) {
            throw new IllegalArgumentException("Reduce time step for wall/contact conductance");
        }
        double mid = vesselC;
        // Re-evaluate from the same initial state at every midpoint iteration.
        for (int iteration = 0; iteration < 16; iteration++) {
            Mixture candidate = batch.copy();
            double air = vessel.roomC;
            double bath = g == 0 ? air : (wall * mid + top * air) / g;
            check(bath, 0, 300);
            double humidity = min(1, vessel.humidity * ps(air) / ps(min(100, bath)));
            if (loaded) candidate.advance(dt, new Environment(bath, g,
                    vessel.evaporationKgPerS, humidity), action, work);
            var end = candidate.observe();
            double net = end.ledger().heatJ() - start.ledger().heatJ();
            double transmitted = g == 0 ? 0 : wall / g * (net + top * (mid - air) * dt);
            double wallLoss = dt * vessel.wallLossWPerK * (mid - air);
            double next = vesselC + (watts * dt - wallLoss - transmitted) / vessel.capacityJPerK;
            if (abs(mid - (next + vesselC) / 2) < 1e-10) {
                check(next, 0, 300);
                // Sucrose caramelisation changes specific heat in the underlying bulk model.
                if (end.kg(SUCROSE) != start.kg(SUCROSE)) {
                    throw new IllegalStateException("Caramelisation outside thermal accounting domain");
                }
                if (softeningModel == Softening.FIBRE_ARRHENIUS && start.kg(FIBRE) > 0 && start.kg(WATER) > 0) {
                    double k = softeningRatePerSecond((start.temperatureC() + end.temperatureC()) / 2);
                    softening += (1 - softening) * -expm1(-k * dt);
                }
                batch = candidate;
                heatJ += watts * dt;
                roomJ += wallLoss + transmitted - net;
                vesselC = next;
                seconds += dt;
                return;
            }
            mid = (next + vesselC) / 2;
        }
        throw new IllegalStateException("Wall iteration did not converge");
    }

    // Same Buck pressure convention as Core. Only the ratio is needed.
    private static double ps(double c) {
        return exp((18.678 - c / 234.5) * c / (257.14 + c));
    }

    private static void check(double value, double min, double max) {
        if (!(value >= min && value <= max)) {
            throw new IllegalArgumentException(value + " outside [" + min + ", " + max + "]");
        }
    }
}
