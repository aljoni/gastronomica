package org.gastronomica;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Reference anchors, analytical solutions and qualitative checks labelled in docs/thermal.md. */
class ThermalTest {
    @Test
    void saturationPressureRisesAndLatentHeatFallsTowardAtmosphericBoiling() {
        double previous = 0;
        double latent = Double.POSITIVE_INFINITY;
        for (int t = 1; t <= 100; t++) {
            assertTrue(Thermal.saturationPa(t) > previous);
            assertTrue(Thermal.latentHeatJPerKg(t) < latent);
            previous = Thermal.saturationPa(t);
            latent = Thermal.latentHeatJPerKg(t);
        }
        assertEquals(101325, previous, 500);
        assertEquals(2.26e6, latent, 1e4);
        double change = Thermal.enthalpyJ(1, 0, 100, 0) - Thermal.enthalpyJ(1, 0, 20, 0);
        assertEquals(80 * 4180, change, 1e-7);
    }

    @Test
    void newtonCoolingLeavesOneOverEOfInitialDifferenceAfterOneTimeConstant() {
        var result = Thermal.step(1, 0, 80, 0, 1, new Environment(20, 4.18, 0, 0), 1000);
        assertEquals(20 + 60 / Math.E, result.temperatureC(), 1e-11);
        assertEquals(0, result.evaporatedKg());
        assertTrue(result.heatJ() < 0);
    }

    @Test
    void initialWaterFreezesAtConstantTemperatureAndThawsReversibly() {
        var cold = new Environment(-10, 10, 0, 0);
        var hot = new Environment(10, 10, 0, 0);
        var half = Thermal.step(1, 0, 0, 0, 1, cold, 1668);
        // ASHRAE fusion enthalpy is 333.6 kJ/kg, hence 166.8 kJ freezes half a kg.
        assertEquals(0.5, half.iceKg(), 1e-12);
        assertEquals(0, half.temperatureC());
        var thawed = Thermal.step(1, 0, 0, half.iceKg(), 1, hot, 1668);
        assertEquals(0, thawed.iceKg(), 1e-12);
        assertEquals(0, thawed.temperatureC(), 1e-12);
        assertEquals(-half.heatJ(), thawed.heatJ(), 1e-9);
        var frozen = Thermal.step(1, 0, 20, 0, 1, cold, 5000);
        assertEquals(1, frozen.iceKg());
        assertTrue(frozen.temperatureC() < 0 && frozen.temperatureC() >= -10);
    }

    @Test
    void roundingAtFreezingOnsetCannotLeaveLiquidBelowZero() {
        var air = new Environment(-28.571230710379005, 123.16080715907243, 0, 0);
        double start = 4.087082564154265;
        double crossing = Component.WATER.cp() / air.conductanceWPerK()
                * StrictMath.log1p(-start / air.ambientC());
        var result = Thermal.step(1, 0, start, 0, 1, air, crossing);
        assertTrue(result.temperatureC() >= 0 && result.temperatureC() < 1e-12);
        assertEquals(0, result.iceKg());
    }

    @Test
    void boilingVentsWaterAndCarriesItsEnthalpyWithoutSuperheating() {
        var result = Thermal.step(1, 0, 100, 0, 1, new Environment(200, 10, 0, 1), 100);
        assertEquals(100, result.temperatureC());
        assertEquals(100_000, result.heatJ(), 1e-8);
        assertEquals(100.0 / 2256.4, result.evaporatedKg(), 1e-12);
        // NIST steam enthalpy at 100 °C, allowing for the constant liquid heat capacity.
        assertEquals(2675.6, result.vaporEnthalpyJ() / result.evaporatedKg() / 1000, 2);
    }

    @Test
    void boilingStopsOnExhaustionAndOnlyDrySolidsCanContinueToHeat() {
        var env = new Environment(180, 20, 0.0001, 0.1);
        var empty = Thermal.step(0.01, 0, 100, 0, 1, env, 100);
        assertEquals(0.01, empty.evaporatedKg());
        assertEquals(0, empty.iceKg());
        assertEquals(0.01 * 2_256_400, empty.heatJ(), 1e-9);
        var dry = Thermal.step(0.01, 1000, 100, 0, 1, env, 100);
        assertEquals(0.01, dry.evaporatedKg());
        assertTrue(dry.temperatureC() > 100 && dry.temperatureC() < 180);
    }

    @Test
    void contactWithIceAndHotSolidsIsAdiabatic() {
        double hot = Thermal.enthalpyJ(0.5, 0, 40, 0);
        double ice = Thermal.enthalpyJ(0.5, 0, 0, 0.5);
        var mixed = Thermal.equilibrium(1, 0, hot + ice);
        assertEquals(0, mixed.temperatureC());
        assertEquals(0.25, mixed.iceKg(), 0.002);
        assertEquals(hot + ice, Thermal.enthalpyJ(1, 0, 0, mixed.iceKg()), 1e-9);
        var flashed = Thermal.equilibrium(0.01, 2000, 400_000);
        assertEquals(0.01, flashed.evaporatedKg());
        assertTrue(flashed.temperatureC() > 100 && flashed.temperatureC() < 200);
        assertEquals(400_000, flashed.vaporEnthalpyJ() + 2000 * flashed.temperatureC(), 1e-9);
    }

    @Test
    void evaporationCoolsTheFoodAndDependsOnPressureDeficit() {
        var dry = new Environment(30, 0, 0.001, 0);
        var moist = new Environment(30, 0, 0.001, 0.5);
        var open = Thermal.step(1, 0, 30, 0, 1, dry, 100);
        var humid = Thermal.step(1, 0, 30, 0, 1, moist, 100);
        var bound = Thermal.step(1, 0, 30, 0, 0.5, moist, 100);
        assertTrue(open.evaporatedKg() > humid.evaporatedKg() && humid.evaporatedKg() > 0);
        assertTrue(open.temperatureC() < humid.temperatureC() && humid.temperatureC() < 30);
        assertEquals(0, bound.evaporatedKg());
        assertEquals(30, bound.temperatureC());
        assertEquals(0, open.heatJ());
        double after = Thermal.enthalpyJ(1 - open.evaporatedKg(), 0, open.temperatureC(), 0);
        assertEquals(Thermal.enthalpyJ(1, 0, 30, 0), after + open.vaporEnthalpyJ(), 1e-8);
        // Check the implicit transport equation independently of the heat balance.
        assertEquals(0.1 * Thermal.saturationPa(open.temperatureC()) / 101325,
                open.evaporatedKg(), 1e-12);
    }

    @Test
    void freezingThroughBoilingAndDryHeatUseTimeOnlyOnce() {
        var hot = new Environment(200, 10, 0, 0);
        var whole = Thermal.step(0.1, 200, -20, 0.1, 1, hot, 400);
        double t = -20, ice = 0.1, water = 0.1, q = 0, vapor = 0;
        for (int i = 0; i < 800; i++) {
            var r = Thermal.step(water, 200, t, ice, 1, hot, 0.5);
            t = r.temperatureC();
            ice = r.iceKg();
            water -= r.evaporatedKg();
            q += r.heatJ();
            vapor += r.vaporEnthalpyJ();
        }
        assertEquals(0, water);
        assertTrue(t > 100);
        assertEquals(whole.temperatureC(), t, 1e-9);
        assertEquals(whole.heatJ(), q, 1e-7);
        assertEquals(whole.vaporEnthalpyJ(), vapor, 1e-7);
    }

    @Test
    void humidHeatingIsComparableAtQuarterAndTwoSecondIntervals() {
        var coarse = heatForTenMinutes(2);
        var fine = heatForTenMinutes(0.25);
        assertEquals(fine.temperatureC(), coarse.temperatureC(), 0.1);
        assertEquals(fine.evaporatedKg(), coarse.evaporatedKg(), 0.0002);
        assertTrue(fine.evaporatedKg() > 0.005);
    }

    private static Thermal.Result heatForTenMinutes(double dt) {
        var air = new Environment(135, 3, 0.0004, 0.05);
        double t = 20, water = 0.4, heat = 0, vapor = 0;
        for (double elapsed = 0; elapsed < 600; elapsed += dt) {
            var r = Thermal.step(water, 200, t, 0, 0.96, air, dt);
            t = r.temperatureC();
            water -= r.evaporatedKg();
            heat += r.heatJ();
            vapor += r.vaporEnthalpyJ();
        }
        return new Thermal.Result(t, 0, 0.4 - water, heat, vapor);
    }

    @Test
    void thermalLedgerClosesAcrossExtremeMassesAndHeatFluxes() {
        var random = new SplittableRandom(4341);
        for (int i = 0; i < 10_000; i++) {
            double water = Math.pow(10, random.nextDouble(-6, 1));
            double dry = i % 3 == 0 ? 0 : Math.pow(10, random.nextDouble(-3, 4));
            double t = i % 4 == 0 ? 0 : random.nextDouble(-50, 100);
            double ice = t == 0 ? water * random.nextDouble() : t < 0 ? water : 0;
            var air = new Environment(random.nextDouble(-60, 350),
                    Math.pow(10, random.nextDouble(-2, 5)),
                    Math.pow(10, random.nextDouble(-7, 0)), random.nextDouble());
            var r = Thermal.step(water, dry, t, ice, random.nextDouble(), air,
                    random.nextDouble(0.01, 10));
            double remaining = water - r.evaporatedKg();
            assertTrue(remaining >= 0 && remaining <= water);
            assertTrue(r.iceKg() >= 0 && r.iceKg() <= remaining);
            assertTrue(r.temperatureC() >= -60 && r.temperatureC() <= 350);
            assertTrue(r.temperatureC() <= 100 || remaining == 0);
            assertTrue(r.temperatureC() >= 0 || r.iceKg() == remaining);
            double before = Thermal.enthalpyJ(water, dry, t, ice);
            double after = Thermal.enthalpyJ(remaining, dry, r.temperatureC(), r.iceKg());
            assertEquals(before + r.heatJ(), after + r.vaporEnthalpyJ(), 1e-7);
        }
    }
}
