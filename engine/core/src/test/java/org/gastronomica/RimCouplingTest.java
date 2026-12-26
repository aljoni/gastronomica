package org.gastronomica;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

import static java.lang.StrictMath.*;
import static org.junit.jupiter.api.Assertions.*;

class RimCouplingTest {
    private static final double R = .01;
    private static final double A = PI * R * R;
    private static final double HEIGHT = .02;
    private static final Boundary CLOSED = Boundary.insulated();
    private static final Ingredients STOCK = Ingredients.builtIn();

    private static PorousFood passive(Geometry grid, double k, double c, double step) {
        var m = new Mixture(new Parameters(step, 0, 0, .06))
                .add(STOCK.get("sugar"), 1500 * grid.volumeM3(), c);
        return PorousFood.uniform(m, grid, new Transport(0, 0, k, false), MoistureMaterial.defaults());
    }

    private static void join(PorousFood a, PorousFood b, double t) {
        RimCoupling.advance(a, b, t, CLOSED, CLOSED, false, false, false, 20, 0);
    }

    private static double capacity(PorousFood food) {
        return Arrays.stream(food.cells).mapToDouble(Batch::heatCapacity).sum();
    }

    // For outer radius 2R the area means are 2R/3 and 14R/9.
    private static double conductance(double kA, double kB, double height) {
        return 2 * PI * R * height / (R / (3 * kA) + 5 * R / (9 * kB));
    }

    private static double exchangeError(double step) {
        var a = passive(Geometry.slab(HEIGHT, A, 4), .4, 80, 1);
        var b = passive(Geometry.slab(HEIGHT, 3 * A, 7), .8, 20, step);
        double ca = capacity(a), cb = capacity(b);
        double rate = conductance(.4, .8, HEIGHT) * (1 / ca + 1 / cb);
        join(a, b, 60);
        var disk = a.observe();
        var ring = b.observe();
        assertEquals(0, disk.balance().linkJ() + ring.balance().linkJ(), 1e-9);
        assertEquals(0, disk.balance().edgeJ());
        assertEquals(0, ring.balance().edgeJ());
        assertEquals(ca * 80 + cb * 20, ca * disk.meanC() + cb * ring.meanC(), 1e-8);
        double exactGap = 60 * exp(-60 * rate);
        return abs(disk.meanC() - ring.meanC() - exactGap);
    }

    @Test
    void unequalAxialMeshesConvergeToTwoCapacitySolutionAtFirstOrder() {
        double coarse = exchangeError(1);
        double medium = exchangeError(.5);
        double fine = exchangeError(.25);
        assertEquals(2, coarse / medium, .02);
        assertEquals(2, medium / fine, .02);
        assertTrue(fine < .05);
    }

    @Test
    void edgeFilmAndOuterHalfCellActInSeriesWithoutMovingWater() {
        var a = passive(Geometry.slab(HEIGHT, A, 4), .4, 80, 1);
        var b = passive(Geometry.slab(HEIGHT, 3 * A, 7), .8, 80, 1);
        double dt = .25, air = 20, h = 25;
        double watts = 4 * PI * R * HEIGHT * (air - 80) / (1 / h + 4 * R / (9 * .8));
        RimCoupling.advance(a, b, dt, CLOSED, CLOSED, false, false, false, air, h);
        var ring = b.observe();
        assertEquals(0, ring.balance().linkJ());
        assertEquals(0, a.observe().balance().edgeJ());
        assertEquals(watts * dt, ring.balance().edgeJ(), 1e-12);
        assertEquals(80 + watts * dt / capacity(b), ring.meanC(), 1e-10);
        assertEquals(0, ring.balance().evaporatedKg());
        assertEquals(0, ring.balance().condensedKg());
        assertEquals(0, ring.balance().residualJ(), 1e-9);
    }

    @Test
    void partialOverlapFollowsTheSupportingPlaneWhenTurned() {
        var g = Geometry.slab(HEIGHT, A, 4);
        var layers = List.of(20, 40, 60, 80).stream()
                .map(c -> new Mixture().add(STOCK.get("sugar"), g.volumeM3(0) * 1500, c)).toList();
        var a = PorousFood.layers(layers, g, new Transport(0, 0, .4, false),
                java.util.Collections.nCopies(4, MoistureMaterial.defaults()));
        var b = passive(Geometry.slab(HEIGHT * .5, 3 * A, 5), .8, 40, 1);
        var upper = a.copy();
        var lower = b.copy();
        join(a, b, 1);
        RimCoupling.advance(upper, lower, 1, CLOSED, CLOSED, false, false, true, 20, 0);
        double gOverlap = conductance(.4, .8, HEIGHT * .5);
        assertEquals(gOverlap * (40 - 30), a.observe().balance().linkJ(), 1e-12);
        assertEquals(gOverlap * (40 - 70), upper.observe().balance().linkJ(), 1e-12);
    }

    @Test
    void stabilityCapPreventsOvershootForSmallRadiiAndStrongConduction() {
        var a = passive(Geometry.slab(.002, A / 100, 3), 20, 80, 1);
        var b = passive(Geometry.slab(.002, 3 * A / 100, 5), 20, 20, 1);
        join(a, b, 1);
        assertEquals(35, a.observe().meanC(), 1e-7);
        assertEquals(35, b.observe().meanC(), 1e-7);
        assertEquals(80, a.observe().cells().getFirst().peakC());
        assertTrue(b.observe().cells().getFirst().peakC() < 35.01);
    }

    @Test
    void randomizedUnequalOverlapsIntegrateTheCommonWallExactlyOnce() {
        var random = new java.util.Random(1845);
        for (int i = 0; i < 48; i++) {
            double ha = .005 + .03 * random.nextDouble();
            double hb = .005 + .03 * random.nextDouble();
            double ka = .1 + random.nextDouble(), kb = .1 + random.nextDouble();
            double ta = 10 + 70 * random.nextDouble(), tb = 10 + 70 * random.nextDouble();
            var a = passive(Geometry.slab(ha, A, 2 + random.nextInt(32)), ka, ta, 1);
            var b = passive(Geometry.slab(hb, 3 * A, 2 + random.nextInt(32)), kb, tb, 1);
            double dt = .37;
            RimCoupling.advance(a, b, dt, CLOSED, CLOSED, false, false, i % 2 == 0, 20, 0);
            double joules = dt * conductance(ka, kb, min(ha, hb)) * (tb - ta);
            assertEquals(joules, a.observe().balance().linkJ(), 1e-12);
            assertEquals(-joules, b.observe().balance().linkJ(), 1e-12);
            assertEquals(dt, a.observe().seconds());
            assertEquals(dt, b.observe().seconds());
        }
    }

    @Test
    void movingHeightsRetainSeparateBalancesAndReplayAfterTurning() {
        var a = PorousFood.uniform(new Mixture().add(STOCK.get("beef"), .0065, 10).rest(13),
                Geometry.slab(.02, A, 12), Transport.defaults(), MoistureMaterial.muscle())
                .deform(Deformation.isotropic(.6));
        var b = PorousFood.uniform(new Mixture(new Parameters(.3, 1, 1, .06))
                        .add(STOCK.get("beef"), .016, 10),
                Geometry.slab(.016, 3 * A, 16), Transport.defaults(), MoistureMaterial.muscle())
                .deform(Deformation.pinned(.6));
        var pan = Boundary.contact(210, 250);
        var air = Boundary.air(25, 10, .9, .008, 1200);
        RimCoupling.advance(a, b, 120, pan, air, true, false, false, 25, 10);
        assertTrue(a.grid.scale() < A);
        assertTrue(b.grid.lengthM() < .016);
        var a2 = PorousFood.restore(a.save());
        var b2 = PorousFood.restore(b.save());
        RimCoupling.advance(a, b, 12, air, pan, false, true, true, 25, 10);
        for (int i = 0; i < 12; i++)
            RimCoupling.advance(a2, b2, 1, air, pan, false, true, true, 25, 10);
        assertArrayEquals(a.save(), a2.save());
        assertArrayEquals(b.save(), b2.save());
        assertEquals(132, a.observe().seconds());
        assertEquals(145, a.observe().cells().getFirst().food().seconds());
        assertEquals(132, b.observe().cells().getFirst().food().seconds());
        var left = a.observe().balance();
        var right = b.observe().balance();
        assertEquals(0, left.linkJ() + right.linkJ(), 1e-8);
        assertNotEquals(0, right.edgeJ());
        for (var ledger : List.of(left, right)) {
            assertEquals(0, ledger.residualJ(), 1e-5);
            assertEquals(0, ledger.residualKg(), 1e-12);
            assertTrue(ledger.evaporatedKg() > 0);
        }
    }

    @Test
    void failureOnSecondSlabCannotPublishTheFirstSlab() {
        var a = passive(Geometry.slab(.002, A, 4), .4, 30, 1);
        var b = passive(Geometry.slab(.002, 3 * A, 4), .8, 30, 1);
        var radial = passive(Geometry.sphere(.01, 4), .4, 30, 1);
        join(a, b, 0);
        var before = a.save();
        var other = b.save();
        assertThrows(IllegalArgumentException.class, () -> join(a, b, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> join(a, a, 1));
        assertThrows(IllegalArgumentException.class, () -> join(radial, b, 1));
        assertThrows(IllegalArgumentException.class, () -> RimCoupling.advance(a, b, 1,
                CLOSED, CLOSED, false, false, false, 20, -1));
        // Outer convective heating pushes the annulus beyond the model domain.
        assertThrows(IllegalArgumentException.class, () -> RimCoupling.advance(a, b, 1200,
                CLOSED, CLOSED, false, false, false, 350, 1e6));
        assertArrayEquals(before, a.save());
        assertArrayEquals(other, b.save());
        b.advance(1, CLOSED, CLOSED);
        assertThrows(IllegalArgumentException.class, () -> join(a, b, 1));
        assertArrayEquals(before, a.save());
    }
}
