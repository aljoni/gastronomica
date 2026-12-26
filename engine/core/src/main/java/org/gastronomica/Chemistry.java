package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.unit;
import static org.gastronomica.Component.*;

/** Reduced reaction schemes. Rate and transport assumptions are specified in docs/chemistry.md. */
final class Chemistry {
    private Chemistry() {}

    // Hexose -> two ethanol + two CO2. By difference keeps the two products conservative.
    private static final double CO2_YIELD = 2 * 44.01 / 180.16;

    static void ferment(Batch b, double dt, double scale) {
        double t = b.temperatureC;
        double water = b.liquidWaterKg();
        if (t > 45) b.yeastKg *= exp(-dt * min(10, 0.003 * exp((t - 45) / 4)));
        if (t > 60) b.susceptibleKg *= exp(-dt * min(10, 0.01 * exp((t - 60) / 5)));
        if (t <= 0 || t >= 60 || water <= 0 || scale == 0) return;

        // Only a finite accessible part of starch can be hydrolysed. Native granule
        // and disaccharide masses gain the mass of a water molecule upon hydrolysis.
        double contact = 0.25 + 0.75 * b.uniformity;
        double warmth = exp(0.06931 * (min(t, 40) - 30));
        if (b.susceptibleKg > 0) {
            double starch = min(9 * water, b.susceptibleKg *
                    -expm1(-dt * scale * warmth * b.hydration * contact / 7200));
            b.susceptibleKg -= starch;
            hydrolyse(b, STARCH, starch, starch / 9);
        }
        if (b.yeastKg <= 0 || t >= 52 || b.liquidWaterKg() <= 0) return;
        double thermal = warmth * unit((52 - t) / 12) * unit(t / 10);
        double salinity = b.kg(SALT) / water;
        double acidity = exp(-0.16 * square(b.ph() - 5.4));
        double mobility = unit((b.activity() - 0.76) / 0.16);
        double inhibition = mobility * acidity / (1 + square(salinity / 0.070)
                + square(b.kg(ETHANOL) / (0.09 * water)));
        double capacity = scale * thermal * inhibition * contact * b.yeastKg * 1.7 / 3600;
        if (capacity <= 0) return;
        double sucrose = b.kg(SUCROSE);
        if (sucrose > 0) {
            double loss = sucrose * -expm1(-dt * capacity * 3 / (sucrose + 0.002 * water));
            loss = min(loss, b.liquidWaterKg() * 19);
            hydrolyse(b, SUCROSE, loss, loss / 19);
        }
        double glucose = b.kg(GLUCOSE);
        if (glucose <= 0) return;
        double consumed = glucose * -expm1(-dt * capacity / (glucose + 0.003 * water));
        double gas = consumed * CO2_YIELD;
        b.setKg(GLUCOSE, glucose - consumed);
        b.setKg(ETHANOL, b.kg(ETHANOL) + (consumed - gas));
        b.generatedCo2Kg += gas;
        b.setKg(CO2, b.kg(CO2) + gas);
    }

    private static void hydrolyse(Batch b, Component pool, double amount, double water) {
        b.setKg(pool, max(0, b.kg(pool) - amount));
        b.setKg(WATER, max(b.iceKg, b.kg(WATER) - water));
        b.setKg(GLUCOSE, b.kg(GLUCOSE) + (amount + water));
        Structure.limitDispersion(b);
    }

    static void surface(Batch b, Environment env, double evaporated, double work, double dt,
                        Parameters parameters) {
        double mass = b.massKg();
        if (mass <= 0) return;
        double wet = unit(b.kg(WATER) / mass);
        double solids = unit((1 - wet) / 0.25);
        double dryRate = solids * evaporated / (parameters.dryingScale() * (mass + evaporated));
        double rewet = dt * (work * 0.12 + 0.0004 * wet + 0.05 * unit((wet - 0.6) / 0.3));
        if (dryRate + rewet > 0) {
            b.skin += (dryRate / (dryRate + rewet) - b.skin) * -expm1(-dryRate - rewet);
        }
        // Surface estimate for kinetics only. The energy balance has a single thermal node.
        double coupling = b.skin > 0 ? unit(1800 * env.conductanceWPerK() / b.heatCapacity()) : 0;
        double exposure = coupling * 0.78 * solids * b.skin * (1 - work);
        b.surfaceC = b.temperatureC + exposure * max(0, env.ambientC() - b.temperatureC);
        if (b.surfaceC <= 100 || parameters.browningScale() == 0) return;
        double aw = b.activity() * (1 - 0.85 * b.skin);
        double time = dt * parameters.browningScale();
        double dry = unit((1 - aw) / 0.4);
        double protein = b.kg(PROTEIN);
        if (protein > 0 && b.kg(GLUCOSE) + b.kg(LACTOSE) > 0) {
            // Protein is a proxy for amino sites. Only sugar-equivalent mass is reclassified.
            double amino = protein / (protein + 0.04 * mass);
            double mobility = 0.12 + 0.88 * exp(-square((aw - 0.60) / 0.32));
            double phFactor = exp(clamp(0.45 * (b.ph() - 6), -3, 2));
            double dose = time * activated(b.surfaceC, 150, 90_000) * 0.00065
                    * unit((b.surfaceC - 100) / 20) * amino * phFactor * dry * mobility;
            convert(b, GLUCOSE, MAILLARD, dose);
            convert(b, LACTOSE, MAILLARD, 0.55 * dose);
        }
        if (b.surfaceC > 135) {
            double dose = time * activated(b.surfaceC, 170, 115_000) * 0.00065
                    * unit((b.surfaceC - 135) / 30) * dry;
            convert(b, SUCROSE, CARAMEL, dose);
            convert(b, GLUCOSE, CARAMEL, dose);
        }
        double organic = mass - b.kg(WATER) - b.kg(SALT) - b.kg(MINERALS) - b.kg(CO2);
        if (b.surfaceC > 170 && organic > mass * 1e-10) {
            double damage = time * dry * activated(b.surfaceC, 210, 125_000)
                    * unit((b.surfaceC - 170) / 40) * 0.002;
            b.degradation += (1 - b.degradation) * -expm1(-damage);
        }
    }

    private static void convert(Batch b, Component from, Component to, double dose) {
        double loss = b.kg(from) * -expm1(-dose);
        b.setKg(from, b.kg(from) - loss);
        b.setKg(to, b.kg(to) + loss);
    }

    private static double activated(double c, double referenceC, double joulesPerMol) {
        return exp(joulesPerMol / 8.314462618 * (1 / (referenceC + 273.15) - 1 / (c + 273.15)));
    }

    private static double square(double x) { return x * x; }
}
