package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.Component.CO2;

/**
 * Equilibrium partition plus a finite, progressively opening network.
 * There is one conserved CO2 pool. Only the undissolved part inflates cells.
 * Source data, assumptions and sensitivity analysis are in docs/retention.md.
 */
final class GasRetention {
    private GasRetention() {}

    // Dimensionless bubble volume / nominal gas-free volume. These are scales,
    // not measured constants for a particular flour, yeast or proof duration.
    static final double OPENING = 0.70 / (1 - 0.70);
    static final double EXPANSION = 4.6;
    private static final double OPEN_RATE = 0.02;     // per second in an unsupported medium
    private static final double WORK_RATE = 0.012;   // per second at full intensity

    static double specificGasVolume(double temperatureC) {
        return (8.314462618 / (0.04401 * 101325)) * (temperatureC + 273.15);
    }

    /** Ben Aissa et al., Eq. 23. Approximate dough liquor by liquid water. */
    static double saturationKg(double liquidWaterKg, double temperatureC) {
        if (liquidWaterKg <= 0 || temperatureC >= 100) return 0;
        double k = exp(2052.3 / (273.15 + clamp(temperatureC, 0, 50)) - 18.541);
        double partialKPa = max(0, 101.325 - Thermal.saturationPa(temperatureC) * 0.001);
        return liquidWaterKg * k * partialKPa;
    }

    /** Only incremental gas must pass through the increasingly connected cells.
     * Integrate dB/dQ = 1 - ((B-onset)/(limit-onset))^2 above onset. */
    static double capture(double existing, double offered, double onset, double limit) {
        if (offered <= 0 || existing >= limit) return 0;
        double free = min(offered, max(0, onset - existing));
        if (free == offered) return offered;
        double width = limit - onset;
        if (width <= 0) return free;
        double x = clamp((existing + free - onset) / width, 0, 1);
        double u = tanh((offered - free) / width);
        return min(offered, free + width * u * (1 - x * x) / (1 + x * u));
    }

    // Each constitutive update is a function of intensive properties and extensive
    // amounts. A proportionally split system has identical dynamics per unit mass.
    static double remaining(double total, double produced, double saturation, double matrixGasKg,
                            double strength, double work, double seconds) {
        double dissolved = min(total, saturation);
        double bubbles = total - dissolved;
        double offer = min(bubbles, produced);
        double existing = bubbles - offer;

        // A connected escape route requires openings on both sides of a cell.
        // Retain the old cubic defect index, but couple exposure to connectivity.
        double defect = 1 - strength;
        double open = defect * defect * defect;
        double supported = matrixGasKg * (1 - open);
        double limit = EXPANSION * supported;
        double trapped = capture(existing, offer, OPENING * supported, limit);
        // Heating, dehydration or mechanical damage can lower the carrying capacity.
        // Release previously held excess on a finite time scale instead of clipping.
        double excess = max(0, existing - limit);
        double relaxed = excess * -expm1(-OPEN_RATE * seconds);
        double rate = OPEN_RATE * open * open + WORK_RATE * work;
        return clamp((dissolved + existing - relaxed + trapped) * exp(-rate * seconds), 0, total);
    }

    static void vent(Batch b, double produced, double work, double seconds) {
        double total = b.kg(CO2);
        if (total == 0) return;
        double v0 = (b.massKg() - total) * b.specificVolume;
        double retained = remaining(total, produced, saturationKg(b.liquidWaterKg(), b.temperatureC),
                v0 / specificGasVolume(b.temperatureC), Structure.strength(b), work, seconds);
        b.ventedKg += total - retained;
        b.setKg(CO2, retained);
    }
}
