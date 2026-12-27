package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.range;

/**
 * Isolated finite contact between two uniform populations of pure water, one
 * liquid and one initially solid. An ideal melt stream joins the liquid at 0 °C.
 * Only elapsedS changes. Initial values and elapsed time determine the exact
 * lumped state, independently of the frequency of requests for observations.
 * See kitchen/ii/phase/README.md for the applicability of constant conductance.
 */
public record PhaseExchange(double hotKg, double hotC, double iceKg, double iceC,
                            double conductanceWK, double elapsedS) {
    private static final double CW = Thermal.WATER_CP, CI = Thermal.ICE_CP, L = Thermal.FUSION;

    public PhaseExchange {
        range("liquid kg", hotKg, 1e-8, 100);
        range("solid kg", iceKg, 1e-8, 100);
        range("liquid °C", hotC, 0, 95);
        range("ice °C", iceC, -20, 0);
        range("contact W/K", conductanceWK, 0, 1e5);
        range("elapsed s", elapsedS, 0, 1e9);
        if (hotKg * CW * hotC < -iceKg * CI * iceC)
            throw new IllegalArgumentException("May require fresh ice formation on the liquid side");
    }

    /**
     * Preflight two observations. The session owns and debits their live material.
     * The original observations must be retained separately for provenance.
     */
    public static PhaseExchange start(Observation liquid, Observation ice, double conductanceWK) {
        pureWater(liquid);
        pureWater(ice);
        if (liquid.iceKg() != 0 || ice.iceKg() != ice.massKg())
            throw new IllegalArgumentException("Requires all liquid and all solid water at admission");
        return new PhaseExchange(liquid.massKg(), liquid.temperatureC(), ice.massKg(),
                ice.temperatureC(), conductanceWK, 0);
    }

    private static void pureWater(Observation o) {
        for (Component c : Component.values())
            if (c != Component.WATER && o.kg(c) != 0)
                throw new IllegalArgumentException("No solutes, matrix or separate oil phase");
        if (o.kg(Component.WATER) != o.massKg() || !o.modelMemory().isEmpty() || o.activeYeastKg() != 0)
            throw new IllegalArgumentException("Only pure water without additional model memory");
    }

    public PhaseExchange advance(double seconds) {
        range("interval s", seconds, 0, 1e9 - elapsedS);
        if (seconds == 0) return this;
        if (elapsedS + seconds == elapsedS)
            throw new IllegalArgumentException("Interval below clock precision");
        return new PhaseExchange(hotKg, hotC, iceKg, iceC, conductanceWK, elapsedS + seconds);
    }

    /** Cumulative sensible and fusion heat into the original ice. Enthalpy
     * relative to liquid at 0 °C. The reported ice temperature is a terminal
     * marker of 0 °C when remaining solid mass is zero. */
    public record Reading(double seconds, double liquidKg, double liquidC, double iceKg, double iceC,
                          double sensibleJ, double fusionJ, double enthalpyJ, double errorJ) {}

    public Reading read() {
        double cw = hotKg * CW, ci = iceKg * CI, initialHeat = cw * hotC, sensible = -ci * iceC;
        double surplus = initialHeat - sensible;
        if (elapsedS == 0 || conductanceWK == 0 || (sensible == 0 && surplus == 0))
            return result(hotC, iceC, 0, 0);
        double reduced = cw * ci / (cw + ci);
        double transfer = conductanceWK * elapsedS;
        // The sensible-only limiting exchange exceeds sensible by ci * surplus / (cw + ci).
        double onset = surplus == 0 ? Double.POSITIVE_INFINITY
                : reduced * log1p(sensible * (cw + ci) / (ci * surplus));
        if (transfer <= onset) {
            double q = min(sensible, reduced * (hotC - iceC) * -expm1(-transfer / reduced));
            return result(max(0, (initialHeat - q) / cw), min(0, (q - sensible) / ci), q, 0);
        }
        double target = (transfer - onset) / CW;
        double available = surplus / L;
        double melted;
        if (available == 0) melted = 0;
        else if (available > iceKg && target >= duration(log1p(iceKg / (available - iceKg)), available))
            melted = iceKg;
        else {
            // y = -ln(1 - melted / available). The derivative of duration is
            // hotKg + melted, strictly positive throughout this interval.
            double low = target / (hotKg + available);
            double high = min(target / hotKg, (target + available) / (hotKg + available));
            for (int i = 0; i < 64; ++i) {
                double mid = (low + high) / 2;
                if (duration(mid, available) < target) low = mid;
                else high = mid;
            }
            melted = min(iceKg, -available * expm1(-(low + high) / 2));
        }
        double temperature = max(0, surplus - L * melted) / ((hotKg + melted) * CW);
        return result(temperature, 0, sensible, melted);
    }

    // Scaled interval G dt / CW, in kg. Keep y + exp(-y) - 1 accurate near zero.
    private double duration(double y, double available) {
        double tail = y < .001 ? y*y*(.5 + y*(-1.0/6 + y*(1.0/24 + y*(-1.0/120 + y/720))))
                              : y + expm1(-y);
        return hotKg * y + available * tail;
    }

    private Reading result(double waterC, double solidC, double warming, double melted) {
        double liquid = hotKg + melted, solid = iceKg - melted;
        double h = liquid * CW * waterC + solid * (CI * solidC - L);
        double start = hotKg * CW * hotC + iceKg * (CI * iceC - L);
        return new Reading(elapsedS, liquid, waterC, solid, solidC, warming, melted * L, h, h - start);
    }

    /** Ideal endpoint across an impermeable, massless partition. Each side
     * retains all of its original material. Positive transfer is into the
     * fat-rich side. Diagnostic only, with no implied time to reach equilibrium. */
    public record Limit(double temperatureC, double waterKg, double chargeKg, double liquidFatKg,
                        double solidFatKg, double sensibleJ, double fusionJ, double transferredJ,
                        double errorJ) {}

    /**
     * Reuse the existing CookingMedium melt law. The two inputs are never
     * combined. No phase separation, wetting or droplet process is inferred.
     */
    public static Limit partitionLimit(Observation water, CookingMedium medium) {
        pureWater(water);
        range("water kg", water.massKg(), 1e-8, 100);
        range("water °C", water.temperatureC(), 0, 95);
        range("charge °C", medium.temperatureC(), 0, water.temperatureC());
        if (water.iceKg() != 0) throw new IllegalArgumentException("Expected an all-liquid source");
        var charge = medium.charge();
        double bathCP = water.massKg() * CW;
        double chargeCP = charge.dryCapacityJPerK() + medium.waterKg() * CW;
        // Cap trials at the heat required to reach the water temperature,
        // including only the change in liquid fat over this interval.
        double low = 0;
        double finalFraction = clamp((water.temperatureC() - charge.onsetC())
                / (charge.clearC() - charge.onsetC()), 0, 1);
        double maxLatent = max(0, medium.fatKg() * finalFraction - medium.liquidFatKg()) * charge.fusionJPerKg();
        double high = min(bathCP * (water.temperatureC() - medium.temperatureC()),
                chargeCP * (water.temperatureC() - medium.temperatureC())
                        + maxLatent);
        for (int i = 0; i < 64; ++i) {
            double transfer = (low + high) / 2;
            var trial = medium.exchange(-transfer, 0, 0);
            if (trial.temperatureC() < water.temperatureC() - transfer / bathCP) low = transfer;
            else high = transfer;
        }
        double transfer = (low + high) / 2;
        var end = medium.exchange(-transfer, 0, 0);
        double equilibrium = water.temperatureC() - transfer / bathCP;
        if (end.waterKg() != medium.waterKg() || abs(end.temperatureC() - equilibrium) > 1e-8)
            throw new IllegalArgumentException("Outside closed, sub-boiling partition domain");
        double sensible = chargeCP * (equilibrium - medium.temperatureC());
        double fusion = (end.liquidFatKg() - medium.liquidFatKg()) * charge.fusionJPerKg();
        return new Limit(equilibrium, water.massKg(), end.massKg(), end.liquidFatKg(),
                end.solidFatKg(), sensible, fusion, transfer, sensible + fusion - transfer);
    }
}
