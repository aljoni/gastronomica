package org.gastronomica;

import java.util.Map;

/**
 * A deterministic, stateless extension applied after built-in models in registration order.
 * Supply one stable, versioned key per implementation and parameter set. All persistent
 * memory belongs in Change.memory, a mass-weighted intensive scalar initially zero.
 * Models must never mutate the owning mixture or depend on outside state.
 */
public interface ProcessModel {
    /** Unique ASCII identifier matching [A-Za-z0-9_.-]{1,80}. */
    String key();

    /** Called once per internal substep. Sample is the state at the end of the built-in step. */
    Change apply(Observation sample, Step step, double memory);

    /** The forcing and duration of this internal substep. */
    record Step(Environment environment, Action action, double intensity, double seconds) {}

    /**
     * Mass-balanced signed changes to WATER (liquid only), STARCH, GLUCOSE, SUCROSE,
     * LACTOSE, OTHER, CARAMEL or MAILLARD. Changes occur at bulk temperature.
     * Optional net heat (J) is applied immediately after conversion.
     */
    record Change(Map<Component, Double> deltaKg, double heatJ, double memory) {
        public Change {
            deltaKg = Map.copyOf(deltaKg);
            Checks.range("model heatJ", heatJ, -1e12, 1e12);
            Checks.range("model memory", memory, -1e12, 1e12);
        }
    }
}
