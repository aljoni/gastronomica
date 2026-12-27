package org.gastronomica;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import static org.gastronomica.Checks.range;
import static org.gastronomica.Component.*;

/**
 * Mutable, independent food system. One writer at a time, with external synchronization
 * for any shared access. Observations are immutable. Duration is explicit in seconds.
 * All material operations except split, remove and combinedWith return this for chaining.
 * A failed operation leaves the old state intact.
 */
public final class Mixture {
    private final Parameters parameters;
    private final List<ProcessModel> models;
    private Batch state;

    /** An empty system with the default model parameters and no extensions. */
    public Mixture() { this(Parameters.defaults()); }

    /** An empty system. Models run in the supplied order. */
    public Mixture(Parameters parameters, ProcessModel... models) {
        this.parameters = Objects.requireNonNull(parameters, "parameters");
        this.models = List.of(models);
        if (models.length > 64) throw new IllegalArgumentException("At most 64 extensions are supported");
        var keys = new HashSet<String>();
        for (ProcessModel model : models) {
            String key = model.key();
            if (key == null || !key.matches("[A-Za-z0-9_.-]{1,80}") || !keys.add(key)) {
                throw new IllegalArgumentException("Invalid or duplicate model key: " + key);
            }
        }
        state = new Batch();
        state.memory = new double[models.length];
    }

    private Mixture(Mixture template, Batch state) {
        this.parameters = template.parameters;
        this.models = template.models;
        this.state = state;
    }

    /** Creates an independent branch at the current time. Stateless models are shared. */
    public Mixture copy() { return new Mixture(this, state.copy()); }

    public Parameters parameters() { return parameters; }
    public Observation observe() { return state.observe(models); }

    /** Evaluators are read-only projections, e.g. {@code m.evaluate(Observation::moisture)}. */
    public <T> T evaluate(Function<Observation, T> evaluator) { return evaluator.apply(observe()); }

    /** Add a raw material at its own temperature. Sub-zero water starts entirely frozen. */
    public Mixture add(Ingredient ingredient, double kg, double temperatureC) {
        Objects.requireNonNull(ingredient, "ingredient");
        range("kg", kg, 1e-9, 1e6);
        range("temperatureC", temperatureC, -60, ingredient.fraction(WATER) > 0 ? 100 : 350);
        Batch next = state.copy();
        next.combine(Batch.from(ingredient, kg, temperatureC, models.size()), true);
        return commit(next);
    }

    /**
     * Move the entire state and ledger into a transferable lot. The empty
     * source keeps its clock and settings, with a fresh zero ledger.
     */
    public MaterialLot remove() {
        requireMaterial();
        var lot=new MaterialLot(new Mixture(this,state));
        var empty=new Batch();
        empty.seconds=state.seconds;
        empty.memory=new double[models.size()];
        state=empty;
        return lot;
    }

    /**
     * Remove a representative mass fraction and return it as an independent system.
     * Ledger amounts split proportionally. Time and intensive properties are preserved.
     */
    public Mixture split(double fraction) {
        requireMaterial();
        range("fraction", fraction, 1e-9, 1 - 1e-9);
        var portion = state.copy();
        portion.scale(fraction);
        var rest = state.copy();
        rest.scale(1 - fraction);
        Checkpoint.validate(portion);
        commit(rest);
        return new Mixture(this, portion);
    }

    /**
     * Return an ideally blended new system. Neither input is changed. Its clock is
     * the later clock, without implicitly ageing either source. Settings must agree.
     */
    public Mixture combinedWith(Mixture other) {
        Objects.requireNonNull(other, "other");
        if (!parameters.equals(other.parameters) || models.size() != other.models.size()) {
            throw new IllegalArgumentException("Incompatible parameters or model count");
        }
        for (int i = 0; i < models.size(); i++) {
            if (!models.get(i).key().equals(other.models.get(i).key())) {
                throw new IllegalArgumentException("Incompatible model at index " + i);
            }
        }
        var combined = state.copy();
        combined.combine(other.state, false);
        Checkpoint.validate(combined);
        return new Mixture(this, combined);
    }

    /** Selectively extract liquid water at the bulk temperature, with no solute entrainment. */
    public Mixture drain(double kg) {
        requireMaterial();
        range("liquid water kg", kg, 0, state.liquidWaterKg());
        Batch next = state.copy();
        next.setKg(WATER, Math.max(next.iceKg, next.kg(WATER) - kg));
        next.drainedKg += kg;
        Structure.limitDispersion(next);
        return commit(next);
    }

    /** Remove only free, liquid, undispersed lipid. Dispersed mass stays behind. */
    public Mixture skim(double kg) {
        requireMaterial();
        range("available free fat kg", kg, 0, state.liquidFatKg() * (1 - state.dispersed));
        Batch next = state.copy();
        double fat = next.kg(FAT);
        double left = fat - kg;
        next.dispersed = left == 0 ? 0 : Math.min(1, next.dispersed * fat / left);
        next.emulsifierKg = Math.min(next.emulsifierKg, left + next.kg(PROTEIN));
        next.setKg(FAT, left);
        next.skimmedKg += kg;
        return commit(next);
    }

    /** Rest with no imposed heat or moisture flux. */
    public Mixture rest(double seconds) { return advance(seconds, Environment.insulated()); }

    /** Heat, cool or rest without mechanical work. */
    public Mixture advance(double seconds, Environment environment) {
        return advance(seconds, environment, Action.REST, 0);
    }

    /**
     * Apply constant boundary conditions and mechanical work for this interval.
     * Intensity is a relative fraction from zero to one, zero for REST.
     * At most ten million internal substeps are accepted per call.
     */
    public Mixture advance(double seconds, Environment environment, Action action, double intensity) {
        Objects.requireNonNull(environment, "environment");
        Objects.requireNonNull(action, "action");
        range("intensity", intensity, 0, action == Action.REST ? 0 : 1);
        range("seconds", seconds, 0, 10_000_000 * parameters.maxStepSeconds());
        if (seconds == 0) return this;
        requireMaterial();
        Batch b = state.copy();
        double start = b.seconds;
        int steps = Math.max(1, (int) Math.ceil(seconds / parameters.maxStepSeconds()));
        double dt = seconds / steps;
        var step = new ProcessModel.Step(environment, action, intensity, dt);
        for (int i = 0; i < steps; i++) {
            b.seconds = start + (i + 1) * dt;
            var thermal = Thermal.step(b.kg(WATER), b.dryCapacity(), b.temperatureC, b.iceKg,
                    b.activity(), environment, dt);
            b.accept(thermal);
            if (b.massKg() == 0) {
                b.surfaceC = b.temperatureC;
                break;
            }
            if (intensity > 0) {
                b.uniformity += (1 - b.uniformity) * -StrictMath.expm1(-intensity * dt / 25);
                if (action == Action.GRIND) {
                    double minimum = Math.min(1e-5, b.particleSizeM);
                    b.particleSizeM = minimum + (b.particleSizeM - minimum)
                            * StrictMath.exp(-intensity * dt / 25);
                }
            }
            Structure.step(b, action, intensity, dt);
            double priorCo2 = b.kg(CO2);
            if (b.yeastKg > 0 || b.susceptibleKg > 0) Chemistry.ferment(b, dt, parameters.fermentationScale());
            Chemistry.surface(b, environment, thermal.evaporatedKg(), intensity, dt, parameters);
            GasRetention.vent(b, b.kg(CO2) - priorCo2, intensity, dt);
            if (!models.isEmpty()) {
                for (int j = 0; j < models.size(); j++) {
                    if (b.massKg() == 0) break;
                    applyExtension(b, j, step);
                }
                if (b.massKg() == 0) break;
            }
        }
        b.seconds = start + seconds;
        return commit(b);
    }

    private void applyExtension(Batch b, int index, ProcessModel.Step step) {
        var model = models.get(index);
        var change = Objects.requireNonNull(model.apply(b.observe(models), step, b.memory[index]),
                "Model returned a null change");
        double balance = 0;
        double exchanged = 0;
        double originalStarch = b.kg(STARCH);
        // Fixed order also for deltas supplied via unordered maps.
        for (Component c : Component.values()) {
            double delta = change.deltaKg().getOrDefault(c, 0.0);
            if (delta == 0) continue;
            switch (c) {
                case WATER, STARCH, GLUCOSE, SUCROSE, LACTOSE, OTHER, CARAMEL, MAILLARD -> { }
                default -> throw new IllegalArgumentException("Unsupported change to " + c + " by " + model.key());
            }
            double available = c == WATER ? b.liquidWaterKg() : b.kg(c);
            range(model.key() + " delta for " + c, delta, -available, 1e6);
            b.setKg(c, b.kg(c) + delta);
            balance += delta;
            exchanged += Math.abs(delta);
        }
        if (Math.abs(balance) > 1e-13 * exchanged) {
            throw new IllegalArgumentException("Mass imbalance from model " + model.key() + ": " + balance + " kg");
        }
        double starch = b.kg(STARCH);
        if (starch < originalStarch) b.susceptibleKg *= starch / originalStarch;
        if (starch > originalStarch) b.gelatinized *= originalStarch / starch;
        if (starch == 0) b.gelatinized = 0;
        if (!change.deltaKg().isEmpty() || change.heatJ() != 0) {
            double energy = b.enthalpy() + change.heatJ();
            var result = Thermal.equilibrium(b.kg(WATER), b.dryCapacity(), energy);
            if (b.dryCapacity() == 0 && energy > result.vaporEnthalpyJ() + 1e-8
                    && result.evaporatedKg() == b.kg(WATER)) {
                throw new IllegalArgumentException("Excess heat supplied after all material evaporated");
            }
            b.accept(result);
            b.heatJ += change.heatJ();
            b.surfaceC = b.temperatureC;
        }
        b.memory[index] = change.memory();
        Checkpoint.validate(b);
    }

    private void requireMaterial() {
        if (state.massKg() == 0) throw new IllegalStateException("No material in mixture");
    }

    private Mixture commit(Batch next) {
        Checkpoint.validate(next);
        state = next.massKg() == 0 ? next.emptied() : next;
        return this;
    }

    /** Versioned, checksummed binary checkpoint containing parameters, state and ordered model keys. */
    public byte[] save() { return Checkpoint.save(parameters, models, state); }

    /** Restore without a catalogue. Supply the exact same extension keys and order. */
    public static Mixture restore(byte[] bytes, ProcessModel... models) {
        var saved = Checkpoint.read(bytes, List.of(models));
        return new Mixture(saved.parameters(), models).commit(saved.batch());
    }
}
