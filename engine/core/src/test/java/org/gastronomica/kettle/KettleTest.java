package org.gastronomica.kettle;

import org.gastronomica.*;
import org.gastronomica.kettle.Kettle.Flow;
import org.gastronomica.kettle.Kettle.Softening;
import org.gastronomica.kettle.Kettle.Vessel;
import org.junit.jupiter.api.Test;

import java.util.Map;
import static org.gastronomica.Component.*;
import static org.junit.jupiter.api.Assertions.*;

class KettleTest {
    private static final Ingredients STOCK = Ingredients.builtIn();
    private static final Parameters P = new Parameters(1, 0, 1, 0.06);
    private static final Vessel INSULATED = new Vessel(500, 0, 0, 10, 0, 22, 0);

    @Test void bareWallStoresHeatBeforeAndAcrossLoading() {
        var kettle = new Kettle(INSULATED, 20, P);
        for (int n = 0; n < 60; n++) kettle.step(1, 500, Action.REST, 0, Flow.NONE);
        assertEquals(80, kettle.vesselC(), 1e-11);
        assertEquals(30_000, kettle.heatJ(), 1e-11);
        kettle.add(STOCK.get("water"), 0.1, 20);
        assertEquals(80, kettle.vesselC(), 1e-11);
        assertEquals(20, kettle.food().temperatureC(), 1e-11);
        assertEquals(0, kettle.residualJ(), 1e-9);
    }

    @Test void isolatedPairDecaysMonotonicallyTowardAnalyticalEquilibrium() {
        // C1*dT1/dt = -C2*dT2/dt = G*(T2-T1).
        double previousError = Double.POSITIVE_INFINITY;
        for (double dt : new double[]{1, 0.5, 0.25}) {
            var kettle = new Kettle(INSULATED, 80, P);
            kettle.add(STOCK.get("water"), 0.10, 20);
            double limit = (500 * 80 + 418 * 20) / 918.0;
            double exact = limit + (20 - limit) * StrictMath.exp(-10 * 30 * (1.0 / 500 + 1.0 / 418));
            for (int step = 0; step < 30 / dt; step++) {
                double food = kettle.food().temperatureC();
                double wall = kettle.vesselC();
                kettle.step(dt, 0, Action.REST, 0, Flow.NONE);
                assertTrue(kettle.food().temperatureC() > food && kettle.food().temperatureC() <= limit);
                assertTrue(kettle.vesselC() < wall && kettle.vesselC() >= limit);
                assertEquals(0, kettle.residualJ(), 1e-8);
                assertEquals(0, kettle.roomJ(), 1e-8);
            }
            double error = StrictMath.abs(kettle.food().temperatureC() - exact);
            assertTrue(error < 0.01 && error < previousError / 3);
            previousError = error;
        }
    }

    @Test void opposingBathsTransferEnergyEvenAtZeroNetFlux() {
        // At midpoint Tw=100, Ta=20, Tfood=60. Exactly 400 W crosses each port.
        var kettle = new Kettle(new Vessel(500, 0, 10, 10, 0, 20, 0), 100, P);
        kettle.add(STOCK.get("water"), 0.3, 60);
        kettle.step(1, 400, Action.STIR, 0, Flow.NONE);
        assertEquals(60, kettle.food().temperatureC(), 1e-10);
        assertEquals(100, kettle.vesselC(), 1e-10);
        assertEquals(400, kettle.roomJ(), 1e-9);
        assertEquals(0, kettle.residualJ(), 1e-8);
    }

    @Test void saturatedWaterBoilsWithCorrectEnergyAndMass() {
        var kettle = new Kettle(INSULATED, 130, P);
        kettle.add(STOCK.get("water"), 0.4, 100);
        for (int n = 0; n < 300; n++) kettle.step(1, 300, Action.REST, 0, Flow.NONE);
        var o = kettle.food();
        assertEquals(100, o.temperatureC(), 1e-10);
        assertEquals(130, kettle.vesselC(), 1e-10);
        assertEquals(90_000.0 / 2_256_400, o.ledger().evaporatedKg(), 1e-12);
        assertEquals(0, o.ledger().residualKg(o.massKg()), 1e-12);
        assertEquals(0, kettle.residualJ(), 1e-7);
    }

    @Test void identicalPhysicsSurvivesNewLabelAndExactCheckpoint() {
        var one = new Kettle(INSULATED, 98, P, Softening.FIBRE_ARRHENIUS);
        var two = new Kettle(INSULATED, 98, P, Softening.FIBRE_ARRHENIUS);
        for (Kettle k : new Kettle[]{one, two}) {
            var ingredient = new Ingredient(k == one ? "a" : "b",
                    Map.of(WATER, 0.87, PROTEIN, 0.04, FAT, 0.03, STARCH, 0.05, FIBRE, 0.01),
                    0, 0, 0.01, 6, 0.02, 0.001, 1000, 0, 20, 0.5, 75);
            k.add(ingredient, 0.15, 75);
            for (int n = 0; n < 60; n++) k.step(1, 0, Action.STIR, 0.5, Flow.SUSPENSION);
        }
        assertEquals(one.food(), two.food());
        assertEquals(one.softening(), two.softening());
        assertTrue(one.softening() > 0 && one.softening() < 1);
        assertTrue(one.food().texture().gelatinized() > 0);
        byte[] snapshot = one.copyBatch().save();
        assertArrayEquals(snapshot, two.copyBatch().save());
        var transfer = Mixture.restore(snapshot);
        transfer.drain(0.01);
        assertEquals(one.food().massKg() - 0.01, transfer.observe().massKg(), 1e-13);
        assertArrayEquals(snapshot, one.copyBatch().save());
    }

    @Test void fibreExposureIsOptInAndCannotAffectTheHeatOrMaterialState() {
        var off = new Kettle(INSULATED, 95, P);
        var on = new Kettle(INSULATED, 95, P, Softening.FIBRE_ARRHENIUS);
        assertEquals(Softening.OFF, off.softeningModel());
        assertEquals(Softening.FIBRE_ARRHENIUS, on.softeningModel());
        for (var k : new Kettle[]{off, on}) {
            k.add(STOCK.get("carrot"), 0.1, 80);
            k.step(1, 0, Action.STIR, 0.5, Flow.NONE);
            double before = k.softening();
            k.add(STOCK.get("carrot"), 0.1, 22);
            assertEquals(before / 2, k.softening(), 1e-14);
        }
        assertEquals(0, off.softening());
        assertTrue(on.softening() > 0);
        assertEquals(off.vesselC(), on.vesselC());
        assertEquals(off.residualJ(), on.residualJ());
        assertArrayEquals(off.copyBatch().save(), on.copyBatch().save());
    }

    @Test void constitutiveLimitsChangeHeatTransferWithoutCreatingHeat() {
        var a = new Kettle(INSULATED, 80, P);
        var b = new Kettle(INSULATED, 80, P);
        assertEquals(0, Flow.SUSPENSION.ratio(a.food()));
        for (Kettle k : new Kettle[]{a, b}) {
            k.add(STOCK.get("water"), 0.3, 25);
            k.add(STOCK.get("flour"), 0.05, 25);
            k.step(1, 0, Action.STIR, 0.7, k == a ? Flow.NONE : Flow.SUSPENSION);
            assertEquals(0, k.residualJ(), 1e-8);
        }
        assertTrue(Flow.SUSPENSION.ratio(b.food()) > 1);
        assertTrue(a.food().temperatureC() > b.food().temperatureC());
        assertTrue(a.vesselC() < b.vesselC());
        assertEquals(0, Kettle.softeningRatePerSecond(25));
        assertEquals(Kettle.softeningRatePerSecond(99.5), Kettle.softeningRatePerSecond(110));
    }

    @Test void invalidInputsAndOversizeStepsCannotPartiallyCommit() {
        assertThrows(IllegalArgumentException.class, () -> new Kettle(INSULATED, 20, Parameters.defaults()));
        Kettle k = new Kettle(new Vessel(10, 0, 0, 50, 0, 20, 0), 40, P);
        k.add(STOCK.get("milk"), 0.2, 10);
        var before = k.food();
        assertThrows(IllegalArgumentException.class, () -> k.add(STOCK.get("milk"), 0.2, -5));
        assertThrows(IllegalArgumentException.class, () -> k.step(1, 100, Action.STIR, 1, Flow.SUSPENSION));
        assertThrows(IllegalArgumentException.class, () -> k.step(0.01, 100, Action.STIR, Double.NaN, Flow.NONE));
        assertEquals(before, k.food());
        assertEquals(40, k.vesselC());
        assertEquals(0, k.seconds());
    }
}
