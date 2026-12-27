package org.gastronomica;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Detached immutable reading. Masses include retained gas. Ice is a subset of total water.
 * Temperature is in °C. Volume includes a gas-space estimate. All readings are model outputs.
 * The structure and sensory records contain relative indices, not measurements of quality.
 */
public record Observation(double seconds, double massKg, Map<Component, Double> compositionKg,
                          double temperatureC, double surfaceC, double iceKg, double liquidFatKg,
                          double volumeM3, double heatCapacityJPerK, double particleSizeM,
                          double ph, double waterActivity, double activeYeastKg,
                          Texture texture, Sensory sensory, Traits traits, Ledger ledger,
                          Map<String, Double> modelMemory) {
    public Observation {
        var amounts = new EnumMap<Component, Double>(Component.class);
        amounts.putAll(compositionKg);
        compositionKg = Collections.unmodifiableMap(amounts);
        modelMemory = Collections.unmodifiableMap(new LinkedHashMap<>(modelMemory));
    }

    public double kg(Component component) { return compositionKg.get(component); }

    /**
     * Bulk enthalpy in joules relative to the unfrozen constituents at 0 °C.
     * @throws IllegalArgumentException if ice is present and latent heat must be included
     */
    public double unfrozenEnthalpyJ() {
        if (iceKg != 0) throw new IllegalArgumentException("Expected unfrozen transfer");
        return heatCapacityJPerK * temperatureC;
    }

    /** Equilibrium estimate, a subset of CO2. No new material is added. */
    public double dissolvedCo2Kg() {
        return Math.min(kg(Component.CO2), GasRetention.saturationKg(kg(Component.WATER) - iceKg, temperatureC));
    }

    /** CO2 which contributes to estimated volume and aeration. */
    public double bubbleCo2Kg() { return kg(Component.CO2) - dissolvedCo2Kg(); }

    /** Wet basis. Empty batches return zero. */
    public double moisture() { return massKg == 0 ? 0 : kg(Component.WATER) / massKg; }

    /** Fractions or dimensionless indices on [0,1]. */
    public record Texture(double uniformity, double hydration, double gluten, double gelatinized,
                          double denatured, double coagulated, double dispersed,
                          double consistency, double firmness, double strength, double aeration) {}

    /** Diagnostic subset masses, buffering weight and fractional surface drying proxy. */
    public record Traits(double glutenFormingKg, double coagulableKg, double emulsifierKg,
                         double susceptibleStarchKg, double bufferMolPerPh, double surfaceDrying) {}

    /** Relative indices on [0,1], for comparing treatments of similar materials. */
    public record Sensory(double sweetness, double saltiness, double sourness, double umami,
                          double browning, double degradation) {}

    /**
     * Cumulative totals allocated to this portion. Generated CO₂ is a production diagnostic,
     * already included in retained or vented gas. Heat is net boundary and extension heat.
     */
    public record Ledger(double inputKg, double evaporatedKg, double ventedKg, double drainedKg,
                         double skimmedKg, double generatedCo2Kg, double heatJ, double vaporEnthalpyJ) {
        /** Accounted input less outputs and remaining matter, in kg. */
        public double residualKg(double remainingKg) {
            return inputKg - evaporatedKg - ventedKg - drainedKg - skimmedKg - remainingKg;
        }
    }
}
