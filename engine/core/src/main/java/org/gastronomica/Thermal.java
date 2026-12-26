package org.gastronomica;

import static java.lang.StrictMath.*;

/**
 * Uniform-temperature open system. Water includes ice. The dry heat capacity includes
 * everything except water. See docs/thermal.md for equations, conventions and limits.
 */
final class Thermal {
    static final double ICE_CP = 2060;
    static final double WATER_CP = Component.WATER.cp();
    private static final double FUSION = 333_600;
    private static final double BOILING = 100;
    private static final double VAPORIZATION = 2_256_400;
    private static final double VAPOR_CP_DIFFERENCE = 2445;
    private static final double STEAM_ENTHALPY = WATER_CP * BOILING + VAPORIZATION;

    private Thermal() {}

    /** Heat is signed into the batch. Vapor carries both sensible and latent heat out. */
    record Result(double temperatureC, double iceKg, double evaporatedKg, double heatJ,
                  double vaporEnthalpyJ) {}

    /** Enthalpy relative to liquid water and all other components at 0 °C. */
    static double enthalpyJ(double waterKg, double dryHeatCapacityJPerK, double temperatureC,
                            double iceKg) {
        double capacity = dryHeatCapacityJPerK + (waterKg - iceKg) * WATER_CP + iceKg * ICE_CP;
        return capacity * temperatureC - iceKg * FUSION;
    }

    /** Adiabatic contact including thawing, freezing, or flash evaporation on hot solids. */
    static Result equilibrium(double waterKg, double dryHeatCapacityJPerK, double enthalpyJ) {
        if (waterKg == 0) {
            double t = dryHeatCapacityJPerK == 0 ? 0 : enthalpyJ / dryHeatCapacityJPerK;
            return new Result(t, 0, 0, 0, 0);
        }
        if (enthalpyJ < -waterKg * FUSION) {
            double t = (enthalpyJ + waterKg * FUSION) / (dryHeatCapacityJPerK + waterKg * ICE_CP);
            return new Result(t, waterKg, 0, 0, 0);
        }
        if (enthalpyJ < 0) {
            return new Result(0, min(waterKg, -enthalpyJ / FUSION), 0, 0, 0);
        }
        double capacity = dryHeatCapacityJPerK + waterKg * WATER_CP;
        double excess = enthalpyJ - BOILING * capacity;
        if (excess <= 0) {
            return new Result(min(BOILING, enthalpyJ / capacity), 0, 0, 0, 0);
        }
        double evaporated = min(waterKg, excess / VAPORIZATION);
        double t = BOILING;
        if (evaporated == waterKg && dryHeatCapacityJPerK > 0) {
            t += max(0, excess - waterKg * VAPORIZATION) / dryHeatCapacityJPerK;
        }
        return new Result(t, 0, evaporated, 0, evaporated * STEAM_ENTHALPY);
    }

    static Result step(double waterKg, double dryHeatCapacityJPerK, double temperatureC,
                       double iceKg, double waterActivity, Environment environment, double dtSeconds) {
        double ambient = environment.ambientC();
        double conductance = environment.conductanceWPerK();
        if (environment.evaporationKgPerS() == 0 || waterActivity == 0 || waterKg == 0) {
            return transfer(waterKg, dryHeatCapacityJPerK, temperatureC, iceKg,
                    ambient, conductance, dtSeconds);
        }

        // Heat for half a step, evaporate for one step, heat for half a step.
        // Splitting keeps the phase crossings analytic and the evaporative sink bounded.
        double half = dtSeconds * 0.5;
        Result a = transfer(waterKg, dryHeatCapacityJPerK, temperatureC, iceKg, ambient,
                conductance, half);
        double water = waterKg - a.evaporatedKg();
        double t = a.temperatureC();
        double vapor = a.vaporEnthalpyJ();
        double lost = a.evaporatedKg();
        if (water > 0 && t > 0) {
            double airPa = environment.relativeHumidity() * saturationPa(min(ambient, BOILING));
            double capacity = dryHeatCapacityJPerK + water * WATER_CP;
            double scale = environment.evaporationKgPerS() * dtSeconds / 101_325;
            double drop = evaporativeDrop(t, capacity, water, waterActivity, airPa, scale);
            t -= drop;
            double latent = latentHeatJPerKg(t);
            double dm = min(water, capacity * drop / latent);
            // Exact dry-out matters because even a trace of water pins boiling to 100 °C.
            if (drop >= dryOutDrop(a.temperatureC(), capacity, water)) dm = water;
            vapor += dm * (latent + WATER_CP * t);
            lost += dm;
            water -= dm;
        }

        Result b = transfer(water, dryHeatCapacityJPerK, t, a.iceKg(), ambient, conductance, half);
        double totalLost = b.evaporatedKg() == water ? waterKg : min(waterKg, lost + b.evaporatedKg());
        return new Result(b.temperatureC(), b.iceKg(), totalLost, a.heatJ() + b.heatJ(),
                vapor + b.vaporEnthalpyJ());
    }

    /** Updated Buck correlation for liquid water, in Pa. */
    static double saturationPa(double c) {
        return 611.21 * exp((18.678 - c / 234.5) * c / (257.14 + c));
    }

    static double latentHeatJPerKg(double c) {
        return VAPORIZATION + VAPOR_CP_DIFFERENCE * (BOILING - c);
    }

    private static double dryOutDrop(double t, double capacity, double water) {
        return water * latentHeatJPerKg(t) / (capacity - water * VAPOR_CP_DIFFERENCE);
    }

    /**
     * Implicit endpoint flux. Solve C x = dm(T-x) L(T-x) for cooling x, with no
     * entrainment of ice or condensation. The positive flux is decreasing and convex
     * in x on [0,T], so Newton from zero approaches from below. Clip to both budgets.
     */
    private static double evaporativeDrop(double t, double capacity, double water, double activity,
                                          double airPa, double scale) {
        double limit = min(t, dryOutDrop(t, capacity, water));
        double x = 0;
        for (int i = 0; i < 16; i++) {
            double c = t - x;
            double surfacePa = activity * saturationPa(c);
            double deficit = surfacePa - airPa;
            if (deficit <= 0) break;
            double latent = latentHeatJPerKg(c);
            double denominator = 257.14 + c;
            double slope = surfacePa * (18.678 * 257.14 - c * (514.28 + c) / 234.5)
                    / (denominator * denominator);
            double residual = scale * deficit * latent - capacity * x;
            double delta = residual / (capacity + scale * (latent * slope - deficit * VAPOR_CP_DIFFERENCE));
            x += delta;
            if (x >= limit) return limit;
            if (abs(delta) < 1e-12) break;
        }
        return max(0, x);
    }

    /** Exact constant-conductance transfer inside each phase. Consume time at crossings. */
    private static Result transfer(double water, double dry, double t, double ice,
                                   double ambient, double g, double seconds) {
        if (g == 0 || seconds == 0 || t == ambient || (water == 0 && dry == 0)) {
            return new Result(t, ice, 0, 0, 0);
        }
        if (water == 0) {
            double end = approach(t, dry, ambient, g, seconds);
            return new Result(end, 0, 0, dry * (end - t), 0);
        }

        double liquidCapacity = dry + water * WATER_CP;
        double iceCapacity = dry + water * ICE_CP;
        double heat = 0;
        if ((t < 0 && ambient > 0) || (t > 0 && ambient < 0)) {
            double capacity = t < 0 ? iceCapacity : liquidCapacity;
            double untilZero = capacity / g * log1p(-t / ambient);
            if (seconds <= untilZero) return sensibleWet(t, ice, capacity, ambient, g, seconds, 0);
            seconds -= untilZero;
            heat -= capacity * t;
            t = 0;
        }
        if (t == 0 && ambient != 0) {
            double targetIce = ambient > 0 ? 0 : water;
            double needed = (ice - targetIce) * FUSION;
            double watts = g * ambient;
            double duration = needed / watts;
            if (duration >= seconds) {
                double q = watts * seconds;
                return new Result(0, clamp(ice - q / FUSION, 0, water), 0, heat + q, 0);
            }
            ice = targetIce;
            heat += needed;
            seconds -= duration;
        }
        if (ice > 0) return sensibleWet(t, ice, iceCapacity, ambient, g, seconds, heat);

        if (ambient > BOILING) {
            double untilBoil = liquidCapacity / g * log1p((BOILING - t) / (ambient - BOILING));
            if (seconds > untilBoil) {
                seconds -= untilBoil;
                heat += liquidCapacity * (BOILING - t);
                double watts = g * (ambient - BOILING);
                double q = min(watts * seconds, water * VAPORIZATION);
                heat += q;
                double evaporated = q == water * VAPORIZATION ? water : min(water, q / VAPORIZATION);
                double dryTemperature = BOILING;
                if (evaporated == water && dry > 0) {
                    double remaining = max(0, seconds - q / watts);
                    dryTemperature = approach(BOILING, dry, ambient, g, remaining);
                    heat += dry * (dryTemperature - BOILING);
                }
                return new Result(dryTemperature, 0, evaporated, heat, evaporated * STEAM_ENTHALPY);
            }
        }
        return sensibleWet(t, 0, liquidCapacity, ambient, g, seconds, heat);
    }

    private static Result sensibleWet(double t, double ice, double capacity, double ambient, double g,
                                      double seconds, double previousHeat) {
        double end = approach(t, capacity, ambient, g, seconds);
        // Rounding at the exact crossing time must not put liquid below 0 °C or ice above it.
        end = ice > 0 ? min(end, 0) : clamp(end, 0, BOILING);
        return new Result(end, ice, 0, previousHeat + capacity * (end - t), 0);
    }

    private static double approach(double t, double capacity, double ambient, double g, double seconds) {
        double end = t + (t - ambient) * expm1(-g * seconds / capacity);
        return clamp(end, min(t, ambient), max(t, ambient));
    }
}
