package org.gastronomica;

import java.nio.ByteBuffer;
import java.util.zip.CRC32;

import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.range;
import static org.gastronomica.Checks.unit;
import static org.gastronomica.Component.*;

/**
 * An immutable lumped fat-rich charge, its mobile film and cumulative exchange ledger.
 * Temperatures are °C, times s, masses kg, areas m², energies J. Positive heat and
 * liquid inflow enter the medium except for toFoodJ and vaporJ, which leave it.
 * See docs/medium.md for assumptions, usage and limits.
 */
public record CookingMedium(Charge charge, double seconds, double temperatureC, double waterKg,
                            double released, double maillardKg, double degradation,
                            double evaporatedKg, double vaporJ, double panJ, double airJ,
                            double toFoodJ, double dripKg, double dripJ,
                            double lastSeconds, double vaporKgPerS, double boilingKgPerS) {
    private static final double CW = Thermal.WATER_CP;
    private static final int MAGIC = 0x474d4544; // GMED
    private static final int SIZE = 12 + 8 * (15 + 16);

    /** Initial masses and phase law with fixed cookware settings. Heat of fusion is per kg fat.
     * Other solids are inert and contribute to dryCapacityJPerK. The melt interval is linear.
     * The film depth is nominal, before coverage reaches the available pan area. */
    public record Charge(double initialKg, double initialTemperatureC, double fatKg, double waterKg,
                         double proteinKg, double lactoseKg, double dryCapacityJPerK,
                         double densityKgM3, double ph, double onsetC, double clearC,
                         double fusionJPerKg, double panAreaM2, double depthM, double panH) {
        public Charge {
            range("charge kg", initialKg, 1e-5, 2);
            range("initial °C", initialTemperatureC, 0, 100);
            range("fat kg", fatKg, initialKg * .2, initialKg);
            range("water kg", waterKg, 0, initialKg - fatKg + 1e-15);
            range("protein kg", proteinKg, 0, initialKg);
            range("lactose kg", lactoseKg, 0, initialKg);
            range("sum of constituent masses", waterKg + fatKg + proteinKg + lactoseKg, 0, initialKg * (1 + 1e-12));
            range("dry capacity J/K", dryCapacityJPerK, 500 * (initialKg - waterKg), 5000 * (initialKg - waterKg));
            range("density kg/m³", densityKgM3, 100, 2000);
            range("dry volume m³", initialKg / densityKgM3 - waterKg / 1000, 1e-12, 1);
            range("pH", ph, 0, 14);
            range("melt onset °C", onsetC, -150, 99);
            range("clear point °C", clearC, onsetC + .01, 100);
            range("heat of fusion J/kg", fusionJPerKg, 0, 5e5);
            range("pan area m²", panAreaM2, pow(initialKg / densityKgM3, 2.0 / 3), 1);
            range("film depth m", depthM, 1e-5, .05);
            range("pan conductance W/(m² K)", panH, 0, 1e5);
        }

        /** Project an external fat-rich formulation. Only protein and lactose enter solids chemistry. */
        public static Charge from(Ingredient i, double kg, double c, double onsetC, double clearC,
                                  double fusionJPerKg, double panAreaM2, double depthM, double panH) {
            return new Charge(kg, c, kg * i.fraction(FAT), kg * i.fraction(WATER), kg * i.fraction(PROTEIN),
                    kg * i.fraction(LACTOSE), kg * (i.specificHeatJPerKgK() - CW * i.fraction(WATER)),
                    i.densityKgM3(), i.ph(), onsetC, clearC, fusionJPerKg, panAreaM2, depthM, panH);
        }

        private double liquid(double c) { return unit((c - onsetC) / (clearC - onsetC)); }
        private double release(double c) {
            double f0 = liquid(initialTemperatureC);
            return f0 == 1 ? 1 : unit((liquid(c) - f0) / (1 - f0));
        }
        private double fusion(double c) { return fatKg * fusionJPerKg * (liquid(c) - liquid(0)); }
        private double energy(double c, double w) { return c * (dryCapacityJPerK + CW * w) + fusion(c); }
        private double initialEnergy() { return energy(initialTemperatureC, waterKg); }
    }

    public CookingMedium {
        range("time s", seconds, 0, 1e12);
        range("temperature °C", temperatureC, 0, 280);
        range("water kg", waterKg, 0, 1e6);
        if (waterKg > 0 && temperatureC > 100) throw new IllegalArgumentException("Superheated liquid");
        range("released fraction", released, charge.release(temperatureC), 1);
        if (charge.proteinKg == 0 && (degradation != 0 || maillardKg != 0))
            throw new IllegalArgumentException("No protein-bearing solids");
        range("Maillard kg", maillardKg, 0, charge.lactoseKg);
        range("degradation", degradation, 0, 1);
        range("evaporated kg", evaporatedKg, 0, 1e6);
        range("drip kg", dripKg, 0, 1e6);
        range("drip energy J", dripJ, 0, dripKg * CW * 280 + 1e-8);
        range("vapor energy J", vaporJ, 2.49e6 * evaporatedKg - 1e-7, 2.68e6 * evaporatedKg + 1e-7);
        range("pan energy J", panJ, -1e18, 1e18);
        range("air energy J", airJ, -1e18, 1e18);
        range("food energy J", toFoodJ, -1e18, 1e18);
        range("last interval s", lastSeconds, 0, seconds);
        range("vapor kg/s", vaporKgPerS, 0, 1e9);
        range("boiling kg/s", boilingKgPerS, 0, vaporKgPerS);
        if (lastSeconds == 0 && vaporKgPerS != 0 || vaporKgPerS * lastSeconds > evaporatedKg + 1e-12)
            throw new IllegalArgumentException("Vapour rate exceeds recorded mass");
        if (abs(charge.waterKg + dripKg - evaporatedKg - waterKg) > 1e-11 * (1 + dripKg)
                || abs(charge.initialEnergy() + panJ + airJ + dripJ - toFoodJ - vaporJ
                - charge.energy(temperatureC, waterKg)) > 1e-6 + 1e-10 * (abs(panJ) + abs(airJ) + abs(toFoodJ) + dripJ))
            throw new IllegalArgumentException("Unbalanced cooking medium");
    }

    /** Standard catalogue composition with a milk-fat melt interval and an assumed shallow film. */
    public static CookingMedium butter(double kg, double temperatureC) {
        return start(Charge.from(Ingredients.builtIn().get("butter"), kg, temperatureC,
                -16, 36, 75_000, .040, .001, 250));
    }

    /** Create a charge without consuming any simulated time. */
    public static CookingMedium start(Charge c) {
        return new CookingMedium(c, 0, c.initialTemperatureC, c.waterKg, c.release(c.initialTemperatureC),
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    public double initialKg() { return charge.initialKg; }
    public double initialTemperatureC() { return charge.initialTemperatureC; }
    public double massKg() { return initialKg() - charge.waterKg + waterKg; }
    public double fatKg() { return charge.fatKg; }
    public double solidsKg() { return max(0, initialKg() - charge.waterKg - fatKg()); }
    public double proteinKg() { return charge.proteinKg; }
    public double lactoseKg() { return charge.lactoseKg - maillardKg; }
    public double liquidFatKg() { return fatKg() * charge.liquid(temperatureC); }
    public double solidFatKg() { return fatKg() - liquidFatKg(); }
    /** Lipid in the spread film, including any re-crystallised fraction after cooling. */
    public double filmFatKg() { return fatKg() * released; }
    public double filmLiquidFatKg() { return min(liquidFatKg(), filmFatKg()); }
    public double volumeM3() { return initialKg() / charge.densityKgM3 + (waterKg - charge.waterKg) / 1000; }
    public double blockVolumeM3() {
        return (1 - released) * (initialKg() / charge.densityKgM3 + min(0, waterKg - charge.waterKg) / 1000);
    }
    public double filmVolumeM3() { return max(0, volumeM3() - blockVolumeM3()); }
    public double blockAreaM2() { return pow(blockVolumeM3(), 2.0 / 3); }
    public double filmAreaM2() {
        return max(0, min(filmVolumeM3() / charge.depthM, charge.panAreaM2 - blockAreaM2()));
    }
    public double areaM2() { return blockAreaM2() + filmAreaM2(); }

    /** Fraction of a nominated food footprint accessible to liquid film, assuming preferential overlap. */
    public double coverage(double foodAreaM2) {
        range("food area m²", foodAreaM2, 0, 100);
        if (foodAreaM2 == 0 || filmFatKg() == 0) return 0;
        return min(1, filmAreaM2() / foodAreaM2) * (filmLiquidFatKg() / filmFatKg());
    }

    public double browning() { return charge.lactoseKg > 0 ? maillardKg / charge.lactoseKg : 0; }
    /** Relative steam displacement of the pool in one second. No resolved bubbles. */
    public double foam() {
        if (waterKg == 0 || filmVolumeM3() == 0 || boilingKgPerS == 0) return 0;
        double steam = boilingKgPerS * MoistureLaw.RV * (273.15 + temperatureC) / MoistureLaw.ATM;
        return steam / (steam + filmVolumeM3());
    }

    public double enthalpyJ() { return charge.energy(temperatureC, waterKg); }
    public double initialJ() { return charge.initialEnergy(); }
    public double minimumJ() { return 0; }
    public double availableJ() { return enthalpyJ() - minimumJ(); }
    /** Maximum energy before flash removal, including the enthalpy of all escaping steam. */
    public double maxEnthalpyJ() { return charge.energy(280, 0) + waterKg * MoistureLaw.vaporH(100); }
    public double capacityJPerK() {
        double melt = temperatureC >= charge.onsetC && temperatureC < charge.clearC
                ? fatKg() * charge.fusionJPerKg / (charge.clearC - charge.onsetC) : 0;
        return charge.dryCapacityJPerK + CW * waterKg + melt;
    }
    public double residualKg() { return initialKg() + dripKg - evaporatedKg - massKg(); }
    public double residualJ() { return initialJ() + panJ + airJ + dripJ - toFoodJ - vaporJ - enthalpyJ(); }

    /**
     * Apply pan and exposed-air exchange for the requested time. Use zero food area
     * for a free pan. Call exchange with the actual food energy and water ledger
     * increments before the next interval. Rates cover this call and any ensuing flash.
     */
    public CookingMedium advance(double dt, double panC, double ambientC, double foodAreaM2) {
        range("seconds", dt, 0, min(1e6, 1e12 - seconds));
        range("pan °C", panC, 0, 280);
        range("ambient °C", ambientC, 0, 100);
        range("food area m²", foodAreaM2, 0, 100);
        if (dt == 0) return this;
        if (seconds + dt == seconds) throw new IllegalArgumentException("Interval below clock precision");
        var state = this;
        int n = (int) ceil(dt / .25);
        double boiling = 0;
        for (int i = 1; i <= n; i++) {
            double elapsed = i == n ? dt : i * (dt / n);
            state = state.heat(dt / n, panC, ambientC, foodAreaM2, seconds + elapsed, elapsed, evaporatedKg, boiling);
            boiling = state.boilingKgPerS * elapsed;
        }
        return state;
    }

    private CookingMedium heat(double dt, double pan, double air, double foodArea, double time,
                               double elapsed, double initialLoss, double boiling) {
        double free = max(0, areaM2() - min(foodArea, filmAreaM2()));
        double gp = dt * charge.panH * areaM2();
        double ga = dt * 10 * free;
        // Backward Euler adds G dt to apparent capacity. Both ledgers use this same endpoint.
        var phase = equilibrate(enthalpyJ() + gp * pan + ga * air, waterKg, gp + ga);
        double hot = phase.temperatureC();
        boiling += phase.evaporatedKg();
        double w = waterKg - phase.evaporatedKg();
        double latent = phase.vaporEnthalpyJ();
        Batch b = new Batch();
        b.setKg(FAT, fatKg());
        b.setKg(PROTEIN, proteinKg());
        b.setKg(LACTOSE, lactoseKg());
        b.setKg(MAILLARD, maillardKg);
        b.setKg(OTHER, max(0, solidsKg() - proteinKg() - charge.lactoseKg));
        b.setKg(WATER, w);
        // Operator-split pressure-driven surface evaporation, followed by enthalpy inversion.
        if (w > 0 && free > 0 && hot > 0) {
            var airFilm = new Environment(air, 0, .005 * free, .5);
            var drying = Thermal.step(w, charge.dryCapacityJPerK, hot, 0, b.activity(), airFilm, dt);
            double stored = charge.energy(hot, w) - drying.vaporEnthalpyJ();
            w -= drying.evaporatedKg();
            latent += drying.vaporEnthalpyJ();
            phase = equilibrate(stored, w, 0);
            b.setKg(WATER, w);
        }
        b.temperatureC = phase.temperatureC();
        b.ph = charge.ph;
        b.degradation = degradation;
        if (proteinKg() > 0) Chemistry.surface(b, Environment.insulated(), 0, 0, dt, Parameters.defaults());
        double lost = evaporatedKg + (waterKg - w);
        return new CookingMedium(charge, time, b.temperatureC, w, max(released, charge.release(max(hot, b.temperatureC))),
                min(charge.lactoseKg, b.kg(MAILLARD)), b.degradation, lost, vaporJ + latent,
                panJ + gp * (pan - hot), airJ + ga * (air - hot), toFoodJ, dripKg, dripJ,
                elapsed, (lost - initialLoss) / elapsed, min(boiling, lost - initialLoss) / elapsed);
    }

    /**
     * Debit signed energy transferred to the food, then accept its drained water and
     * sensible enthalpy. Flash evaporation is conservative. Does not advance the clock.
     */
    public CookingMedium exchange(double foodJ, double incomingKg, double incomingJ) {
        range("energy to food J", foodJ, enthalpyJ() - maxEnthalpyJ(), availableJ());
        range("incoming water kg", incomingKg, 0, 1e6 - dripKg);
        range("incoming heat J", incomingJ, 0, incomingKg == 0 ? 0 : incomingKg * CW * 280 + 1e-8);
        if (foodJ == 0 && incomingKg == 0) return this;
        var phase = equilibrate(enthalpyJ() - foodJ + incomingJ, waterKg + incomingKg, 0);
        double flashed = phase.evaporatedKg();
        double t = phase.temperatureC();
        return new CookingMedium(charge, seconds, t, waterKg + incomingKg - flashed,
                max(released, charge.release(t)), maillardKg, degradation, evaporatedKg + flashed,
                vaporJ + phase.vaporEnthalpyJ(), panJ, airJ, toFoodJ + foodJ, dripKg + incomingKg,
                dripJ + incomingJ, lastSeconds, vaporKgPerS + (lastSeconds > 0 ? flashed / lastSeconds : 0),
                boilingKgPerS + (lastSeconds > 0 ? flashed / lastSeconds : 0));
    }

    private Thermal.Result equilibrate(double energy, double w, double extraCapacity) {
        double dry = charge.dryCapacityJPerK + extraCapacity;
        double c = dry + CW * w;
        double low = max(0, charge.onsetC), high = max(0, charge.clearC);
        if (energy < c * high + charge.fusion(100)) {
            double melt = fatKg() * charge.fusionJPerKg / (charge.clearC - charge.onsetC);
            double t = energy <= low * c ? energy / c : low + (energy - low * c) / (c + melt);
            return new Thermal.Result(t, 0, 0, 0, 0);
        }
        var result = Thermal.equilibrium(w, dry, energy - charge.fusion(100));
        // Exact transfer to the energy limit can round a few ulps above 280 °C.
        if (result.temperatureC() > 280 && result.temperatureC() < 280 + 1e-10)
            return new Thermal.Result(280, 0, result.evaporatedKg(), 0, result.vaporEnthalpyJ());
        return result;
    }

    /** Self-contained, versioned GMED frame. The CRC detects accidental corruption. */
    public byte[] save() {
        var b = ByteBuffer.allocate(SIZE).putInt(MAGIC).putInt(1);
        for (double value : new double[]{
                initialKg(), initialTemperatureC(), fatKg(), charge.waterKg, proteinKg(), charge.lactoseKg,
                charge.dryCapacityJPerK, charge.densityKgM3, charge.ph, charge.onsetC, charge.clearC,
                charge.fusionJPerKg, charge.panAreaM2, charge.depthM, charge.panH,
                seconds, temperatureC, waterKg, released, maillardKg, degradation, evaporatedKg,
                vaporJ, panJ, airJ, toFoodJ, dripKg, dripJ, lastSeconds, vaporKgPerS, boilingKgPerS}) b.putDouble(value);
        return b.putInt(crc(b.array())).array();
    }

    private static int crc(byte[] frame) {
        var checksum = new CRC32();
        checksum.update(frame, 0, SIZE - 4);
        return (int) checksum.getValue();
    }

    /** Restore a validated GMED frame, including the entire exchange history ledger. */
    public static CookingMedium restore(byte[] data) {
        var b = ByteBuffer.wrap(data);
        if (data.length != SIZE || b.getInt() != MAGIC || b.getInt() != 1 || crc(data) != b.getInt(SIZE - 4))
            throw new IllegalArgumentException("Invalid cooking medium checkpoint");
        var c = new Charge(b.getDouble(), b.getDouble(), b.getDouble(), b.getDouble(), b.getDouble(),
                b.getDouble(), b.getDouble(), b.getDouble(), b.getDouble(), b.getDouble(),
                b.getDouble(), b.getDouble(), b.getDouble(), b.getDouble(), b.getDouble());
        return new CookingMedium(c,
                b.getDouble(), b.getDouble(), b.getDouble(), b.getDouble(), b.getDouble(),
                b.getDouble(), b.getDouble(), b.getDouble(), b.getDouble(), b.getDouble(),
                b.getDouble(), b.getDouble(), b.getDouble(), b.getDouble(), b.getDouble(), b.getDouble());
    }
}
