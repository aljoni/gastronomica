package org.gastronomica;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;

import static org.gastronomica.Component.*;
import static org.gastronomica.Checks.unit;

/** Internal owned state. All material and ledger amounts are extensive unless noted. */
final class Batch implements Cloneable {
    private static final Component[] POOLS = Component.values();
    private double[] pools = new double[POOLS.length];
    double[] memory = new double[0];

    double seconds, temperatureC = 20, surfaceC = 20, iceKg;
    double glutenKg, coagulableKg, yeastKg, emulsifierKg, susceptibleKg;
    double buffer, ph = 7, particleSizeM = 1e-6, specificVolume = 0.001, umamiKg;
    double fatMeltC, denaturationC = 80;
    double uniformity = 1, hydration, gluten, gelatinized, denatured, coagulated, dispersed;
    double skin, degradation;
    double inputKg, evaporatedKg, ventedKg, drainedKg, skimmedKg, generatedCo2Kg, heatJ, vaporEnthalpyJ;

    Batch copy() {
        try {
            var result = (Batch) super.clone();
            result.pools = pools.clone();
            result.memory = memory.clone();
            return result;
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }

    double kg(Component c) { return pools[c.ordinal()]; }

    void setKg(Component c, double kg) { pools[c.ordinal()] = kg; }

    double massKg() {
        double mass = 0;
        for (double kg : pools) mass += kg;
        return mass;
    }

    double dryCapacity() {
        double dry = 0;
        for (Component c : POOLS) if (c != WATER) dry += c.cp() * kg(c);
        return dry;
    }

    double heatCapacity() {
        return dryCapacity() + liquidWaterKg() * Thermal.WATER_CP + iceKg * Thermal.ICE_CP;
    }

    /** Only the clock and boundary ledger survive emptying a system. */
    Batch emptied() {
        Batch empty = new Batch();
        empty.memory = new double[memory.length];
        empty.seconds = seconds;
        empty.temperatureC = empty.surfaceC = temperatureC;
        empty.inputKg = inputKg;
        empty.evaporatedKg = evaporatedKg;
        empty.ventedKg = ventedKg;
        empty.drainedKg = drainedKg;
        empty.skimmedKg = skimmedKg;
        empty.generatedCo2Kg = generatedCo2Kg;
        empty.heatJ = heatJ;
        empty.vaporEnthalpyJ = vaporEnthalpyJ;
        return empty;
    }

    double enthalpy() {
        return Thermal.enthalpyJ(kg(WATER), dryCapacity(), temperatureC, iceKg);
    }

    double liquidWaterKg() { return Math.max(0, kg(WATER) - iceKg); }
    double liquidFatKg() { return kg(FAT) * unit(0.5 + (temperatureC - fatMeltC) / 12); }
    double ph() { return ph; }

    // Ideal mole fraction with a crude correction for water bound by the matrix.
    double activity() {
        double water = liquidWaterKg();
        if (water <= 0) return 0;
        double osmoles = 1.8 * kg(SALT) / 0.05844 + kg(GLUCOSE) / 0.18016
                + (kg(SUCROSE) + kg(LACTOSE)) / 0.3423 + kg(ETHANOL) / 0.04607;
        double bound = 0.10 * (kg(PROTEIN) + kg(FIBRE)) + (0.04 + 0.04 * gelatinized) * kg(STARCH);
        return water / (water + osmoles * 0.018015 + bound);
    }

    void accept(Thermal.Result result) {
        temperatureC = result.temperatureC();
        iceKg = result.iceKg();
        setKg(WATER, Math.max(0, kg(WATER) - result.evaporatedKg()));
        Structure.limitDispersion(this);
        evaporatedKg += result.evaporatedKg();
        heatJ += result.heatJ();
        vaporEnthalpyJ += result.vaporEnthalpyJ();
    }

    void scale(double f) {
        for (int i = 0; i < pools.length; i++) pools[i] *= f;
        iceKg *= f;
        glutenKg *= f;
        coagulableKg *= f;
        yeastKg *= f;
        emulsifierKg *= f;
        susceptibleKg *= f;
        buffer *= f;
        umamiKg *= f;
        inputKg *= f;
        evaporatedKg *= f;
        ventedKg *= f;
        drainedKg *= f;
        skimmedKg *= f;
        generatedCo2Kg *= f;
        heatJ *= f;
        vaporEnthalpyJ *= f;
    }

    static Batch from(Ingredient i, double kg, double celsius, int extensions) {
        Batch b = new Batch();
        b.memory = new double[extensions];
        for (Component c : POOLS) b.setKg(c, kg * i.fraction(c));
        b.inputKg = kg;
        b.temperatureC = b.surfaceC = celsius;
        if (celsius < 0) b.iceKg = b.kg(WATER);
        b.glutenKg = b.kg(PROTEIN) * i.glutenFraction();
        b.coagulableKg = b.kg(PROTEIN) * i.coagulableFraction();
        b.emulsifierKg = kg * i.emulsifierFraction();
        b.yeastKg = kg * i.yeastFraction();
        b.susceptibleKg = Math.min(b.kg(STARCH) * 0.035, b.glutenKg * 0.30);
        b.buffer = kg * i.bufferCapacity();
        b.ph = i.ph();
        b.particleSizeM = i.particleSizeM();
        b.specificVolume = 1.0 / i.densityKgM3();
        b.umamiKg = kg * i.umami();
        b.fatMeltC = i.fatMeltC();
        b.denaturationC = i.denaturationC();
        return b;
    }

    private static double blend(double a, double b, double w, double v) {
        if (v == 0 || a == b) return a;
        if (w == 0) return b;
        return a + (b - a) * (v / (w + v));
    }

    private double hydratableKg() { return glutenKg + kg(STARCH) + kg(FIBRE); }

    void combine(Batch b, boolean addition) {
        double energy = enthalpy() + b.enthalpy();
        double m = massKg(), n = b.massKg();
        seconds = Math.max(seconds, b.seconds);
        for (int i = 0; i < memory.length; i++) memory[i] = blend(memory[i], b.memory[i], m, n);
        ph = buffer + b.buffer == 0 ? blend(ph, b.ph, m, n) : blend(ph, b.ph, buffer, b.buffer);
        particleSizeM = blend(particleSizeM, b.particleSizeM, m, n);
        specificVolume = blend(specificVolume, b.specificVolume, m, n);
        fatMeltC = blend(fatMeltC, b.fatMeltC, kg(FAT), b.kg(FAT));
        denaturationC = blend(denaturationC, b.denaturationC, coagulableKg, b.coagulableKg);
        uniformity = blend(uniformity, b.uniformity, m, n);
        if (addition && m > 0 && n > 0) {
            // Total variation of normalized compositions vanishes for like-on-like addition.
            double difference = 0;
            for (Component c : POOLS) difference += Math.abs(kg(c) / m - b.kg(c) / n);
            uniformity *= 1 - 1.5 * (m / (m + n)) * (n / (m + n)) * difference;
        }
        hydration = blend(hydration, b.hydration, hydratableKg(), b.hydratableKg());
        gluten = blend(gluten, b.gluten, glutenKg, b.glutenKg);
        gelatinized = blend(gelatinized, b.gelatinized, kg(STARCH), b.kg(STARCH));
        denatured = blend(denatured, b.denatured, kg(PROTEIN), b.kg(PROTEIN));
        coagulated = blend(coagulated, b.coagulated, kg(PROTEIN), b.kg(PROTEIN));
        dispersed = blend(dispersed, b.dispersed, kg(FAT), b.kg(FAT));
        skin = blend(skin, b.skin, m, n);
        surfaceC = blend(surfaceC, b.surfaceC, m, n);
        degradation = blend(degradation, b.degradation, m - kg(WATER), n - b.kg(WATER));
        for (Component c : POOLS) setKg(c, kg(c) + b.kg(c));
        glutenKg += b.glutenKg;
        coagulableKg += b.coagulableKg;
        yeastKg += b.yeastKg;
        emulsifierKg += b.emulsifierKg;
        susceptibleKg += b.susceptibleKg;
        buffer += b.buffer;
        umamiKg += b.umamiKg;
        inputKg += b.inputKg;
        evaporatedKg += b.evaporatedKg;
        ventedKg += b.ventedKg;
        drainedKg += b.drainedKg;
        skimmedKg += b.skimmedKg;
        generatedCo2Kg += b.generatedCo2Kg;
        heatJ += b.heatJ;
        vaporEnthalpyJ += b.vaporEnthalpyJ;
        if (m + n > 0) accept(Thermal.equilibrium(kg(WATER), dryCapacity(), energy));
        if (addition || skin == 0) surfaceC = temperatureC;
    }

    Observation.Ledger ledger() {
        return new Observation.Ledger(inputKg, evaporatedKg, ventedKg, drainedKg,
                skimmedKg, generatedCo2Kg, heatJ, vaporEnthalpyJ);
    }

    Observation observe(List<ProcessModel> models) {
        var amounts = new EnumMap<Component, Double>(Component.class);
        for (Component c : POOLS) amounts.put(c, kg(c));
        var extras = new LinkedHashMap<String, Double>();
        for (int i = 0; i < memory.length; i++) extras.put(models.get(i).key(), memory[i]);
        double m = massKg();
        double co2 = kg(CO2);
        double bubbles = co2 > 0 ? Math.max(0, co2 - GasRetention.saturationKg(liquidWaterKg(), temperatureC)) : 0;
        double gasVolume = bubbles * GasRetention.specificGasVolume(temperatureC);
        double volume = (m - co2) * specificVolume + gasVolume;
        var texture = new Observation.Texture(uniformity, hydration, gluten, gelatinized,
                denatured, coagulated, dispersed, m > 0 ? Structure.consistency(this) : 0,
                m > 0 ? Structure.firmness(this) : 0, m > 0 ? Structure.strength(this) : 0,
                volume > 0 ? gasVolume / volume : 0);
        double sugars = kg(SUCROSE) + 0.75 * kg(GLUCOSE) + 0.18 * kg(LACTOSE);
        double brown = 250 * kg(MAILLARD) + 35 * kg(CARAMEL);
        var sensory = new Observation.Sensory(m > 0 ? unit(sugars / (0.20 * m)) : 0,
                m > 0 ? unit(kg(SALT) / (0.03 * m)) : 0, m > 0 ? unit((6.5 - ph) / 4) : 0,
                m > 0 ? unit(umamiKg / m) : 0, m > 0 ? -Math.expm1(-brown / m) : 0, degradation);
        return new Observation(seconds, m, amounts, temperatureC, surfaceC, iceKg, liquidFatKg(),
                volume, heatCapacity(),
                particleSizeM, ph, activity(), yeastKg, texture, sensory,
                new Observation.Traits(glutenKg, coagulableKg, emulsifierKg, susceptibleKg, buffer, skin),
                ledger(), extras);
    }
}
