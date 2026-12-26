package org.gastronomica;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

import static org.gastronomica.Component.WATER;
import static org.junit.jupiter.api.Assertions.*;

/** Mathematical checks of the moving control volumes. No fitted food outcomes. */
class DeformationTest {
    private static final Ingredients STOCK = Ingredients.builtIn();
    private static final Boundary CLOSED = Boundary.insulated();
    private static final Boundary DRY = Boundary.air(70, 35, 0, .02, 0);
    private static final MoistureMaterial MATERIAL = MoistureMaterial.defaults();
    private static final MoistureMaterial NO_GAS = new MoistureMaterial(
            .1, .1, .07, .11, 8, .02, 0, 0, 50000, .77, .31, 60, .17);
    private static final Transport PASSIVE = new Transport(1e-8, 0, 0, false);
    private static final Deformation FREE = Deformation.isotropic(.5);

    private static Mixture load(String id, double kg, double c) {
        return new Mixture().add(STOCK.get(id), kg, c);
    }

    private static PorousFood slab(int n) {
        return PorousFood.uniform(load("potato", .07, 55), Geometry.slab(.01, .01, n), PASSIVE, MATERIAL);
    }

    private static void verify(MoistureProfile start, PorousFood state) {
        var g = state.referenceGeometry();
        var p = state.observe();
        var law = state.deformation();
        double volume = g.volumeM3() + law.collapse() * (p.waterKg() - start.waterKg()) / 1000;
        double area = g.scale() * Math.pow(volume / g.volumeM3(), law.areaExponent());
        assertEquals(volume, p.geometry().volumeM3(), 1e-16);
        assertEquals(area, p.geometry().areaM2(g.cells()), 1e-14);
        assertEquals(volume / area, p.geometry().lengthM(), 1e-14);
        assertEquals(0, p.balance().residualJ(), 1e-5);
        assertEquals(0, p.balance().residualKg(), 1e-11);
        for (int i = 0; i < g.cells(); i++) {
            var cell = p.cells().get(i);
            double w = cell.food().kg(WATER);
            double dw = w - start.cells().get(i).food().kg(WATER);
            assertEquals(g.volumeM3(i) + law.collapse() * dw / 1000, cell.volumeM3(), 1e-17);
            assertTrue(p.geometry().faceM(i) < cell.centerM() && cell.centerM() < p.geometry().faceM(i + 1));
            assertTrue(cell.associatedKg() >= 0 && cell.mobileKg() >= 0);
            assertEquals(w, cell.associatedKg() + cell.mobileKg(), 1e-16);
            assertTrue(cell.activity() >= 0 && cell.activity() <= 1);
            assertTrue(cell.porosity() >= 0 && cell.porosity() <= 1);
            assertTrue(cell.conductivityWPerMK() > 0);
            assertEquals(cell.food().massKg(), cell.densityKgM3() * area * p.geometry().widthM(i), 1e-15);
        }
    }

    @Test
    void closedRedistributionMovesInternalFaceWithNoDrySkeletonOrEnergyLoss() {
        var state = PorousFood.layers(List.of(load("potato", .035, 55), load("flour", .04, 25)),
                Geometry.slab(.01, .01, 2), PASSIVE, List.of(MATERIAL, MATERIAL)).deform(FREE);
        var before = state.observe();
        var after = state.advance(60, CLOSED, CLOSED).observe();
        assertTrue(after.balance().internalLiquidKg() > 0);
        assertTrue(after.geometry().faceM(1) < before.geometry().faceM(1));
        assertEquals(before.geometry().lengthM(), after.geometry().lengthM(), 1e-14);
        assertEquals(before.balance().storedJ(), after.balance().storedJ(), 1e-6);
        assertEquals(before.waterKg(), after.waterKg(), 1e-13);
        for (int i = 0; i < 2; i++) for (var c : Component.values()) {
            if (c != WATER) assertEquals(before.cells().get(i).food().kg(c), after.cells().get(i).food().kg(c));
        }
        verify(before, state);
    }

    @Test
    void exactSteadySeriesResistanceIncludingBothContactsAndArbitraryProbeDepths() {
        // R = 1/100 + .01/.5 + 1/100. T(x) = 60 - 3000 x. No water exchange.
        var hot = Boundary.contact(75, 100);
        var cool = Boundary.contact(15, 100);
        for (int n : new int[]{2, 7, 40}) {
            var g = Geometry.slab(.01, .01, n);
            var layers = new ArrayList<Mixture>();
            for (int i = 0; i < n; i++) layers.add(load("potato", .07 / n, 60 - 3000 * g.centerM(i)));
            var state = PorousFood.layers(layers, g, new Transport(0, 0, .5, false),
                    Collections.nCopies(n, NO_GAS)).deform(FREE);
            var p = state.advance(20, hot, cool).observe();
            assertEquals(300, p.balance().lowHeatJ(), 1e-8);
            assertEquals(-300, p.balance().highHeatJ(), 1e-8);
            assertEquals(1500, ThermalProbe.surface(p, false, hot).inwardWPerM2(), 1e-7);
            assertEquals(-1500, ThermalProbe.surface(p, true, cool).inwardWPerM2(), 1e-7);
            for (double x : new double[]{0, .0001, .003, .0079, p.geometry().lengthM()})
                assertEquals(60 - 3000 * x, ThermalProbe.atM(p, x, hot, cool), 1e-9);
        }
    }

    @Test
    void unequalWidthsAndLocalConductivitiesSetTheNextHeatFlux() {
        var state = PorousFood.uniform(load("potato", .07, 55), Geometry.slab(.01, .01, 2),
                new Transport(0, 0, 0, false), NO_GAS).deform(FREE);
        var p = state.advance(60, DRY, CLOSED).observe();
        var g = p.geometry();
        assertTrue(g.widthM(0) < g.widthM(1));
        var a = p.cells().getFirst();
        var b = p.cells().getLast();
        double ca = a.food().heatCapacityJPerK(), cb = b.food().heatCapacityJPerK();
        double ta = a.food().temperatureC(), tb = b.food().temperatureC();
        double r = (g.widthM(0) / a.conductivityWPerMK() + g.widthM(1) / b.conductivityWPerMK()) / (2 * g.scale());
        // Two backward-Euler nodes. Only the internal heat flux is unknown, dt = 1 s.
        double joules = (tb - ta) / (r + 1 / ca + 1 / cb);
        assertTrue(Math.abs(joules) > .01);
        var next = state.advance(1, CLOSED, CLOSED).observe();
        assertEquals(ta + joules / ca, next.cells().getFirst().food().temperatureC(), 1e-9);
        assertEquals(tb - joules / cb, next.cells().getLast().food().temperatureC(), 1e-9);
        var flux = new Boundary(0, 0, 0, 0, 0, 0, 2000);
        var step = state.advance(1, CLOSED, flux).observe();
        assertEquals(2000 * g.scale(), step.balance().highHeatJ() - next.balance().highHeatJ(), 1e-9);
    }

    @Test
    void sameFirstWaterLossDifferentPoreVolumeAndSubsequentExchange() {
        var fixed = slab(8);
        var free = fixed.copy().deform(FREE);
        var a = fixed.advance(1, DRY, CLOSED).observe().cells().getFirst();
        var b = free.advance(1, DRY, CLOSED).observe().cells().getFirst();
        assertEquals(a.food().kg(WATER), b.food().kg(WATER), 1e-15);
        assertTrue(b.porosity() < a.porosity());
        assertTrue(b.vaporDiffusivityM2PerS() < a.vaporDiffusivityM2PerS());
        assertTrue(b.conductivityWPerMK() > a.conductivityWPerMK());
        assertTrue(b.densityKgM3() > a.densityKgM3());
        assertNotEquals(fixed.advance(60, DRY, CLOSED).observe().waterKg(),
                free.advance(60, DRY, CLOSED).observe().waterKg(), 1e-9);
    }

    @Test
    void condensationEnlargesPinnedSlabAndSymmetricHeatingKeepsSymmetry() {
        var food = slab(12).deform(Deformation.pinned(.75));
        var initial = food.observe();
        var humid = Boundary.air(75, 15, 0, .005, 30000);
        var p = food.advance(10, humid, humid).observe();
        assertTrue(p.waterKg() > initial.waterKg());
        assertTrue(p.geometry().lengthM() > initial.geometry().lengthM());
        assertEquals(initial.geometry().scale(), p.geometry().scale());
        for (int i = 0; i < 6; i++) {
            assertEquals(p.geometry().widthM(i), p.geometry().widthM(11 - i), 1e-14);
            assertEquals(p.cells().get(i).food().temperatureC(), p.cells().get(11 - i).food().temperatureC(), 1e-9);
        }
        verify(initial, food);
    }

    private static MoistureProfile drying(double step) {
        var food = new Mixture(new Parameters(step, 1, 1, .06)).add(STOCK.get("potato"), .064, 20);
        return PorousFood.uniform(food, Geometry.slab(.008, .01, 12), PASSIVE, MATERIAL).deform(FREE)
                .advance(120, Boundary.contact(80, 100), Boundary.air(50, 15, 0, .004, 0)).observe();
    }

    @Test
    void refiningTimeReducesErrorInTemperatureAndDisplacement() {
        var reference = drying(.015625);
        System.out.println("step_s,mean_error_K,thickness_error_m");
        double thermal = Double.POSITIVE_INFINITY, length = Double.POSITIVE_INFINITY;
        for (double step : new double[]{1, .25, .0625}) {
            var p = drying(step);
            double dt = Math.abs(p.meanC() - reference.meanC());
            double dl = Math.abs(p.geometry().lengthM() - reference.geometry().lengthM());
            System.out.println(step + "," + dt + "," + dl);
            assertTrue(dt < thermal && dl < length);
            thermal = dt;
            length = dl;
        }
    }

    @Test
    void checkpointsRetainReferenceAndOldFramesFlagMissingHistory() {
        var old = slab(8).advance(15, DRY, CLOSED);
        var loaded = PorousFood.restore(old.legacyFixedFrame());
        assertFalse(loaded.completeDecompositionHistory());
        assertFalse(PorousFood.restore(loaded.save()).completeDecompositionHistory());
        assertEquals(Deformation.fixed(), loaded.deformation());
        assertArrayEquals(old.advance(12, CLOSED, DRY).legacyFixedFrame(),
                loaded.advance(12, CLOSED, DRY).legacyFixedFrame());
        var moving = slab(12).deform(FREE).advance(90, DRY, CLOSED);
        assertThrows(IllegalStateException.class, moving::legacyFixedFrame);
        var copy = PorousFood.restore(moving.save());
        assertEquals(moving.referenceGeometry(), copy.referenceGeometry());
        assertEquals(moving.deformation(), copy.deformation());
        assertEquals(moving.observe(), copy.observe());
        assertArrayEquals(moving.advance(80, CLOSED, DRY).save(), copy.advance(80, CLOSED, DRY).save());
    }

    @Test
    void invalidReferenceVolumesAndProbeDepthsRejectedWithoutMutation() {
        assertThrows(IllegalArgumentException.class, () -> new Deformation(-.01, 0));
        assertThrows(IllegalArgumentException.class, () -> new Deformation(.5, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> FREE.volumeRatio(.0001, -.2));
        assertThrows(IllegalArgumentException.class, () -> new Geometry(Geometry.Kind.SLAB, .01, .01, 3,
                List.of(0., .007, .005, .01)));
        var dense = PorousFood.uniform(load("potato", .17, 20), Geometry.slab(.01, .01, 2), PASSIVE, MATERIAL);
        byte[] previous = dense.save();
        assertThrows(IllegalArgumentException.class, () -> dense.deform(Deformation.isotropic(1)));
        assertArrayEquals(previous, dense.save());
        var sphere = PorousFood.uniform(load("potato", .07, 20), Geometry.sphere(.03, 4), PASSIVE, MATERIAL);
        assertThrows(IllegalArgumentException.class, () -> sphere.deform(FREE));
        var heated = slab(6).deform(FREE).advance(10, DRY, CLOSED);
        assertThrows(IllegalStateException.class, () -> heated.deform(Deformation.fixed()));
        assertThrows(IllegalArgumentException.class, () -> ThermalProbe.atM(heated.observe(), .01, DRY, CLOSED));
        assertThrows(UnsupportedOperationException.class, () -> heated.geometry().facePositionsM().set(1, .001));
    }

    @Test
    void seededOpenSystemTurnsDrainageAndReplay() {
        var rng = new Random(510409);
        var air = Boundary.air(25, 10, .9, .008, 1200);
        for (int run = 0; run < 20; run++) {
            var g = Geometry.slab(.008 + .012 * rng.nextDouble(), .01, 6 + rng.nextInt(25));
            var food = PorousFood.uniform(load(run % 2 == 0 ? "chicken" : "beef", 990 * g.volumeM3(), 8),
                    g, Transport.defaults(), MoistureMaterial.muscle())
                    .deform(new Deformation(.1 + .7 * rng.nextDouble(), rng.nextDouble()));
            var before = food.observe();
            var pan = Boundary.contact(95 + 145 * rng.nextDouble(), 120 + 300 * rng.nextDouble());
            food.advance(45, pan, air, true, true);
            verify(before, food);
            var branch = PorousFood.restore(food.save());
            food.advance(36, air, pan, true, true).advance(15, air, air);
            branch.advance(12, air, pan, true, true).advance(24, air, pan, true, true).advance(15, air, air);
            assertArrayEquals(food.save(), branch.save());
            verify(before, food);
        }
    }
}
