package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;

/**
 * Constituent-weighted fractions and relative texture indices. The heat-sensitive
 * and gluten-forming subsets of protein may overlap. No additional mass is created.
 * See docs/structure.md for the parameter sources and ranges of interpretation.
 */
final class Structure {
    private static final double R = 8.314462618; // J/(mol K)
    private static final double REFERENCE_K = 353.15;
    private static final double OVALBUMIN_RATE = log(2) / 72; // s^-1 at 80 °C
    private static final double WHEAT_RATE = 8.02e-4; // s^-1 at 80 °C

    private Structure() {}

    static void step(Batch b, Action action, double intensity, double seconds) {
        double mass = b.massKg();
        if (mass == 0 || seconds == 0) return;
        double water = b.liquidWaterKg();
        double starch = b.kg(STARCH);
        double work = action == Action.REST ? 0 : intensity;

        if (starch + b.glutenKg + b.kg(FIBRE) > 0) {
            double before = b.hydration;
            hydrate(b, water, starch, work, seconds);
            // Midpoint exposure reduces sensitivity to simultaneous wetting and reaction.
            double hydrated = (before + b.hydration) * 0.5;
            if (b.glutenKg > 0) develop(b, action, work, seconds, hydrated, mass, water);
            if (starch > 0 && water > 0 && b.temperatureC > 50) {
                gelatinize(b, water, starch, hydrated, seconds);
            }
        }
        if (b.coagulableKg > 0 && water > 0) setProtein(b, mass, water, seconds);
        if (b.kg(FAT) > 0) disperse(b, action, work, seconds, water);
    }

    private static void hydrate(Batch b, double water, double starch, double work, double dt) {
        // Some moisture is already sorbed in dry powders and contributes little mobility.
        double mobile = max(0, water - 0.15 * (starch + b.glutenKg + b.kg(FIBRE)));
        double demand = 0.56 * starch + 1.9 * b.glutenKg + 3 * b.kg(FIBRE);
        double target = min(1, mobile / demand);
        double contact = 0.15 + 0.85 * b.uniformity;
        double size = max(0.05, 1 / (1 + square(b.particleSizeM / 0.002)));
        double warmth = 1 + 3 * unit((b.temperatureC - 20) / 60);
        double rate = contact * size * warmth * (1.0 / 900 + work / 55);
        if (b.iceKg == 0) b.hydration = approach(b.hydration, target, rate * dt);
    }

    private static void develop(Batch b, Action action, double work, double dt,
                                double hydrated, double mass, double water) {
        if (action == Action.GRIND && work > 0) {
            b.gluten *= exp(-work * dt / 30);
            return;
        }
        if (water <= 0 || b.temperatureC >= 60) return;
        double nativeShare = b.coagulableKg > 0
                ? unit(1 - b.denatured * b.kg(PROTEIN) / b.coagulableKg) : 1;
        double alignment = 1.0 / 36000 + work / (action == Action.KNEAD ? 180 : 1800);
        double rate = alignment * nativeShare * b.uniformity * square(hydrated)
                * networkDensity(b, mass) * unit((60 - b.temperatureC) / 15);
        b.gluten = approach(b.gluten, 1, rate * dt);
    }

    private static void gelatinize(Batch b, double water, double starch, double hydrated, double dt) {
        // A DSC-inspired terminal extent and an independent kinetic timescale.
        double solids = starch / (starch + water);
        double endC = 75 + 40 * unit((solids - 0.1) / 0.5);
        double terminal = min(unit((b.temperatureC - 50) / (endC - 50)), 1.5 * water / starch);
        if (terminal <= b.gelatinized) return; // irreversible, including on cooling
        double k = arrhenius(WHEAT_RATE, 76_000, min(100, b.temperatureC));
        b.gelatinized = approach(b.gelatinized, terminal, k * hydrated * dt);
    }

    private static void setProtein(Batch b, double mass, double water, double dt) {
        double protein = b.kg(PROTEIN);
        double susceptible = min(1, b.coagulableKg / protein);
        double equivalentC = 80 + b.temperatureC - b.denaturationC;
        if (equivalentC <= 30) return;
        double mobility = min(1, water / (0.5 * protein));
        double x = arrhenius(OVALBUMIN_RATE, 430_000, min(90, equivalentC)) * mobility * dt;
        double y = 0.025 * (b.coagulableKg / mass / 0.1)
                * unit((equivalentC - 50) / 30) * mobility * dt;

        // Exact series reaction native -> unfolded -> aggregate with frozen rates.
        // Evaluate the divided exponential stably when the two rates nearly coincide.
        double nativeFraction = max(0, susceptible - b.denatured);
        double gap = abs(x - y);
        double transfer = x * exp(-min(x, y)) * (gap == 0 ? 1 : -expm1(-gap) / gap);
        double unfolded = (b.denatured - b.coagulated) * exp(-y) + nativeFraction * transfer;
        b.denatured += nativeFraction * -expm1(-x);
        // After blending independently rounded fractions can differ by a few ulps.
        b.coagulated = min(b.denatured, max(b.coagulated, b.denatured - unfolded));
    }

    /** Loss of continuous phase immediately releases excess lipid for skimming. */
    static void limitDispersion(Batch b) {
        if (b.dispersed > 0) b.dispersed = min(b.dispersed, capacity(b));
    }

    private static double capacity(Batch b) {
        return b.kg(FAT) == 0 ? 0 : min(1, 4 * b.kg(WATER) / b.kg(FAT));
    }

    private static void disperse(Batch b, Action action, double work, double dt, double water) {
        double fat = b.kg(FAT);
        double molten = b.liquidFatKg() / fat;
        if (water <= 0 || molten <= 0 || (b.dispersed == 0 && work == 0)) return;

        // For spheres, required area = 3V/r. Limit r by available interfacial material.
        double radius = b.emulsifierKg > 0
                ? clamp(3 * (fat / 910) * 2e-6 / b.emulsifierKg, 3e-6, 30e-6) : 30e-6;
        double viscosity = 0.001 * (1 + 40 * square(min(1, b.gelatinized * b.kg(STARCH) / water / 0.1))
                + 20 * square(min(1, b.coagulated * b.kg(PROTEIN) / water / 0.1)));
        double riseSpeed = 2 * 90 * 9.81 * square(radius) / (9 * viscosity);
        double loss = riseSpeed / 0.05;
        double shear = work * switch (action) {
            case GRIND -> 0.08;
            case STIR -> 0.04;
            case KNEAD -> 0.01;
            case REST -> 0;
        };
        // Balance redispersion against depletion from a well-mixed layer.
        double equilibrium = capacity(b) * shear / (shear + loss);
        b.dispersed = approach(b.dispersed, equilibrium, (shear + loss) * molten * dt);
    }

    /** Cohesion available to resist gas escape, including the heat-set matrix. */
    static double strength(Batch b) {
        double mass = b.massKg();
        if (mass == 0) return 0;
        double network = b.gluten * b.hydration * networkDensity(b, mass);
        return (1 - (1 - network) * (1 - setMatrix(b, mass))) * (1 - b.degradation);
    }

    /** Resistance to flow. No absolute viscosity or shear geometry is implied. */
    static double consistency(Batch b) {
        double mass = b.massKg();
        if (mass == 0) return 0;
        double starch = b.kg(STARCH) / mass;
        double body = square(b.gelatinized * starch / 0.055)
                + square(b.hydration * starch / 0.38)
                + square(b.coagulated * b.kg(PROTEIN) / mass / 0.08)
                + b.gluten * b.hydration * networkDensity(b, mass)
                + square(b.dispersed * b.liquidFatKg() / mass / 0.5);
        return -expm1(-body * (1 - b.degradation) - square(rigidShare(b, mass) / 0.55));
    }

    static double firmness(Batch b) {
        double mass = b.massKg();
        if (mass == 0) return 0;
        double network = b.gluten * b.hydration * networkDensity(b, mass);
        double heatSet = setMatrix(b, mass);
        double elastic = (1 - (1 - 0.35 * network) * (1 - heatSet)) * (1 - b.degradation);
        return 1 - (1 - rigidShare(b, mass)) * (1 - elastic);
    }

    private static double rigidShare(Batch b, double mass) {
        double ice = b.kg(WATER) - b.liquidWaterKg();
        double solidFat = b.kg(FAT) - b.liquidFatKg();
        return unit((ice + solidFat) / mass);
    }

    private static double networkDensity(Batch b, double mass) {
        return square(min(1, b.glutenKg / mass / 0.05));
    }

    private static double setMatrix(Batch b, double mass) {
        double gel = min(1, b.gelatinized * b.kg(STARCH) / mass / 0.20);
        double aggregate = min(1, b.coagulated * b.kg(PROTEIN) / mass / 0.10);
        return 1 - (1 - 0.92 * square(gel)) * (1 - 0.95 * square(aggregate));
    }

    private static double approach(double value, double target, double exposure) {
        return value + (target - value) * -expm1(-exposure);
    }

    private static double arrhenius(double reference, double activation, double temperatureC) {
        return reference * exp(activation / R * (1 / REFERENCE_K - 1 / (temperatureC + 273.15)));
    }

    private static double unit(double x) { return clamp(x, 0, 1); }
    private static double square(double x) { return x * x; }
}
