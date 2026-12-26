package org.gastronomica;

import java.util.List;
import org.junit.jupiter.api.Test;

import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;
import static org.gastronomica.MoistureVerification.*;
import static org.junit.jupiter.api.Assertions.*;

final class MoistureVerificationTest {
    private static final Transport PASSIVE = new Transport(1e-9, 25000, 0, false);
    private static final MoistureMaterial STANDARD = MoistureMaterial.defaults();

    private static Mixture load(String name, double kg, double c) {
        return new Mixture().add(FOODS.get(name), kg, c);
    }

    private static void close(MoistureProfile p) {
        var b = p.balance();
        assertEquals(p.massKg(), b.initialKg() + b.condensedKg() - b.evaporatedKg() - b.dripKg() - b.ventedCo2Kg(), 1e-10);
        double heat = 0;
        for (var cell : p.cells()) {
            var f = cell.food();
            assertEquals(f.kg(WATER), cell.associatedKg() + cell.mobileKg(), 1e-14);
            assertTrue(cell.mobileKg() >= cell.excessKg() && cell.excessKg() >= 0 && cell.associatedKg() >= 0);
            assertTrue(cell.activity() >= 0 && cell.activity() <= 1);
            heat += f.heatCapacityJPerK() * f.temperatureC();
        }
        assertEquals(heat, b.initialJ() + b.lowHeatJ() + b.highHeatJ() + b.conversionJ()
                - b.vaporJ() - b.dripJ() - b.gasJ(), 1e-5);
        assertEquals(0, b.residualKg(), 1e-10);
        assertEquals(0, b.residualJ(), 1e-5);
    }

    @Test void insulatedCosinesConvergeForBothConservedFields() {
        for (boolean heat : new boolean[]{true, false}) {
            double error = Double.POSITIVE_INFINITY;
            for (int n : new int[]{8, 16, 32, 64}) {
                double next = cosine(heat, n, (heat ? 1. : 8.) * 64 / (n * n));
                assertTrue(next < .35 * error);
                error = next;
            }
            assertTrue(error < (heat ? .01 : .001));
        }
    }

    @Test void coupledTimeAndSpaceRefinementAreIndependent() {
        var a = coupled(24, 4);
        var b = coupled(24, 1);
        var c = coupled(24, .25);
        var d = coupled(48, .25);
        var e = coupled(96, .25);
        for (var p : List.of(a, b, c, d, e)) close(p);
        assertTrue(abs(b.waterKg() - c.waterKg()) < abs(a.waterKg() - b.waterKg()));
        assertTrue(abs(e.waterKg() - d.waterKg()) < abs(d.waterKg() - c.waterKg()));
        assertTrue(abs(e.meanC() - d.meanC()) < abs(d.meanC() - c.meanC()));
        assertEquals(c.waterKg(), a.waterKg(), 1e-5);
        assertEquals(c.meanC(), a.meanC(), .02);
        for (int i = 0; i < 12; i++) {
            var x = c.cells().get(i);
            var y = c.cells().get(23 - i);
            assertEquals(x.food().temperatureC(), y.food().temperatureC(), 1e-9);
            assertEquals(x.mobileKg(), y.mobileKg(), 1e-12);
        }
    }

    @Test void equalActivityAndMatchingAirLeaveStateAlone() {
        var food = PorousFood.uniform(load("potato", .108, 25), Geometry.slab(.01, .01, 20), PASSIVE, STANDARD);
        var before = food.observe();
        var cell = before.cells().getFirst();
        assertEquals(3169.9, cell.pressurePa() / cell.activity(), 1);
        var air = Boundary.air(25, 30, .8, .03, cell.pressurePa());
        var result = food.advance(600, air, air).observe();
        close(result);
        assertEquals(before.waterKg(), result.waterKg(), 1e-13);
        assertEquals(25, result.meanC(), 1e-10);
        assertEquals(0, result.balance().evaporatedKg() + result.balance().condensedKg(), 1e-13);
    }

    @Test void humidityReversesFluxWithCorrectLatentAndSensibleHeat() {
        var source = PorousFood.uniform(load("flour", .05, 22), Geometry.slab(.01, .01, 10), PASSIVE, STANDARD);
        double p0 = source.observe().cells().getFirst().pressurePa();
        var humid = Boundary.air(22, 0, 0, .005, p0 * 1.1);
        var dry = Boundary.air(22, 0, 0, .005, p0 * .8);
        var wetting = source.copy().advance(10, humid, CLOSED).observe();
        var drying = source.advance(10, dry, CLOSED).observe();
        close(wetting);
        close(drying);
        assertTrue(wetting.meanC() > 22 && drying.meanC() < 22);
        assertTrue(wetting.balance().condensedKg() > 0 && drying.balance().evaporatedKg() > 0);
        assertEquals(-wetting.balance().vaporJ() / wetting.balance().condensedKg(), 2.54e6, 3000);
        assertTrue(drying.balance().vaporJ() > 0);
    }

    @Test void equilibriumAgainstKnownSoluteMoleFraction() {
        var syrup = load("sugar", .03423, 60).add(FOODS.get("water"), .018015, 60);
        var p = PorousFood.uniform(syrup, Geometry.slab(.01, .005, 2), PASSIVE, simple()).observe();
        double expected = 1 / (1.1 + .02 * .03423 / .018015);
        assertEquals(expected, p.cells().getFirst().activity(), 1e-12);
        assertEquals(19946, p.cells().getFirst().pressurePa() / expected, 5);
        var salted = syrup.copy().add(FOODS.get("salt"), .002, 60);
        var s = PorousFood.uniform(salted, p.geometry(), PASSIVE, simple()).observe();
        assertTrue(s.cells().getFirst().activity() < expected);
    }

    @Test void vaporFaceMovesWaterTowardColdAndAbsorbsThenReleasesLatentHeat() {
        var g = Geometry.slab(.01, .01, 2);
        var layers = List.of(load("flour", .02, 85), load("flour", .02, 25));
        var model = new Transport(0, 0, .15, false);
        var food = PorousFood.layers(layers, g, model, List.of(STANDARD, STANDARD));
        var control = PorousFood.layers(layers, g, model, List.of(STANDARD, simple()));
        var p = food.advance(1, CLOSED, CLOSED).observe();
        var q = control.advance(1, CLOSED, CLOSED).observe();
        close(p);
        double dm = p.balance().internalVaporKg();
        assertTrue(dm > 0);
        assertEquals(0, q.balance().internalVaporKg());
        assertEquals(0, p.balance().evaporatedKg());
        var cold = p.cells().getLast().food();
        var hot = p.cells().getFirst().food();
        assertEquals(dm, cold.kg(WATER) - .0026, 1e-14);
        assertEquals(dm, .0026 - hot.kg(WATER), 1e-14);
        assertTrue(cold.temperatureC() > q.cells().getLast().food().temperatureC());
        double conduction = .15 * .01 / .005 * (hot.temperatureC() - cold.temperatureC());
        double received = cold.temperatureC() * cold.heatCapacityJPerK() - .5 * p.balance().initialJ() * 25 / 55;
        assertEquals(2.50e6 + 1735 * hot.temperatureC(), (received - conduction) / dm, 1000);
    }

    @Test void differentSitesRedistributeWaterAtEqualOriginalDryBasis() {
        var layer = load("flour", .025, 35);
        var g = Geometry.slab(.002, .025, 2);
        var f = PorousFood.layers(List.of(layer, layer), g, new Transport(1e-8, 0, .2, false), List.of(STANDARD, simple()));
        var start = f.observe();
        var end = f.advance(2000, CLOSED, CLOSED).observe();
        close(end);
        assertTrue(end.cells().getFirst().food().kg(WATER) > start.cells().getFirst().food().kg(WATER));
        assertEquals(end.cells().getFirst().activity(), end.cells().getLast().activity(), 1e-8);
        assertEquals(35, end.meanC(), 1e-9);
        assertEquals(0, end.balance().internalVaporKg());
    }

    @Test void muscleCapacityCanFallWithoutEvaporationOrExternalLoss() {
        var f = PorousFood.uniform(load("chicken", .104, 10), Geometry.slab(.01, .01, 16),
                PASSIVE, MoistureMaterial.muscle());
        var bath = Boundary.contact(80, 500);
        var sealed = f.copy().advance(600, bath, bath).observe();
        var drained = f.advance(600, bath, bath, true, true).observe();
        close(sealed);
        close(drained);
        assertEquals(0, sealed.balance().dripKg());
        assertTrue(sealed.cells().stream().anyMatch(c -> c.excessKg() > 0));
        assertTrue(drained.balance().dripKg() > 0);
        assertEquals(0, drained.balance().evaporatedKg());
        assertEquals(.104 - drained.massKg(), drained.balance().dripKg(), 1e-11);
        double dripT = drained.balance().dripJ() / (4180 * drained.balance().dripKg());
        assertTrue(dripT > 40 && dripT <= 80);
        var cold = f.advance(600, Boundary.contact(20, 500), Boundary.contact(20, 500)).observe();
        assertTrue(cold.cells().getFirst().peakC() > 75 && cold.meanC() < 25);
        close(cold);
    }

    @Test void steamIsPartOfEvaporationAndPressureLimitsAreRespected() {
        var f = PorousFood.uniform(load("potato", .065, 20), Geometry.slab(.006, .01, 24), PASSIVE, STANDARD);
        var p = f.advance(300, Boundary.contact(200, 500), Boundary.air(140, 10, .8, .01, 1800)).observe();
        close(p);
        assertTrue(p.balance().steamKg() > 0 && p.balance().evaporatedKg() >= p.balance().steamKg());
        for (var c : p.cells()) assertTrue(c.pressurePa() <= 101325.001);
    }

    @Test void radialShellsConserveWithCondensationAndSubsequentDrying() {
        for (var g : List.of(Geometry.sphere(.012, 16), Geometry.cylinder(.012, .04, 16))) {
            var f = PorousFood.uniform(load("potato", 1080 * g.volumeM3(), 10), g, PASSIVE, STANDARD);
            var wet = Boundary.air(80, 12, .9, .018, 30000);
            var dry = Boundary.air(80, 12, .9, .018, 500);
            var p = f.advance(100, CLOSED, wet).advance(600, CLOSED, dry).observe();
            close(p);
            assertTrue(p.balance().condensedKg() > 0 && p.balance().evaporatedKg() > 0);
        }
    }
}
