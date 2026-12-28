package org.gastronomica;

import java.util.Arrays;
import org.gastronomica.ConfinedDrainage.Fixture;
import org.gastronomica.oil.OilTransfer.Oil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ConfinedDrainageTest {
    private static Fixture setup(double dt, double load, double valve) {
        return new Fixture(.002, .01, .15, 1e5, load, valve, .02,
                new Oil(900, .02), 2010, 20, 10, dt);
    }

    @Test void sealedAndBelowValve() {
        for (var c : new ConfinedDrainage[]{
                new ConfinedDrainage(setup(.01, 1000, 0), new double[]{0,1e-13}),
                new ConfinedDrainage(setup(.01, 500, 500), new double[]{1e-13}),
                new ConfinedDrainage(setup(.01, 0, 500), new double[]{1e-13})}) {
            var s = c.initial().advance(1000);
            assertEquals(0, s.collectedKg());
            assertEquals(.01, s.lengthM());
            assertEquals(0, s.loadWorkJ());
            assertEquals(0, s.viscousJ());
            assertEquals(c.fixture().imposedStressPa(), s.porePressurePa(0));
        }
    }

    @Test void singleVolumeAndFiniteValveWork() {
        var c = new ConfinedDrainage(setup(1, 1000, 200), new double[]{1e-13});
        var s = c.initial().advance(40);
        // Single open half-cell. Pressure factor 1 - 2*D*dt/L².
        double h = 800 * StrictMath.pow(.99, 40);
        double v = .002 * .01 * (800 - h) / 1e5;
        assertEquals(200 + h, s.porePressurePa(0), 1e-11);
        assertEquals(900*v, s.collectedKg(), 1e-17);
        assertEquals(200*v, s.valveJ(), 1e-16);
        assertEquals((800+h)*v/2, s.viscousJ(), 1e-16);
        assertEquals(0, s.workResidualJ(), 1e-16);
        assertEquals(0, s.sensibleResidualJ(), 1e-13);
    }

    @Test void limitingSettlementAndBranchIsolation() {
        double[] k = {1e-13,2e-13,1e-13,1e-13};
        var c = new ConfinedDrainage(setup(.1, 1000, 0), k);
        Arrays.fill(k, 0);
        var start = c.initial();
        var mid = start.advance(589);
        var end = mid.advance(39411);
        var direct = start.advance(40000);
        assertEquals(.01, end.meanStrain(), 1e-14);
        assertEquals(.0099, end.lengthM(), 1e-14);
        assertEquals(.00018, end.collectedKg(), 1e-15);
        assertEquals(0, start.collectedKg());
        assertEquals(end.viscousJ(), direct.viscousJ());
        assertEquals(end.collectedKg(), direct.collectedKg());
        assertEquals(0, end.liquidResidualKg(), 1e-15);
        assertEquals(0, end.workResidualJ(), 1e-15);
        assertTrue(mid.porePressurePa(0) < mid.porePressurePa(3));
        assertTrue(mid.viscousJ() > 0);
        assertTrue(mid.viscousJ() < end.viscousJ());
        assertThrows(IllegalArgumentException.class, () -> mid.advance(-1));
    }

    @Test void rejectInvalidCompressionAndStability() {
        assertThrows(IllegalArgumentException.class, () -> setup(.01, 2001, 0));
        assertThrows(IllegalArgumentException.class, () -> new Fixture(.002, .01, .01,
                1e5, 1000, 0, .02, new Oil(900,.02), 2010, 20, 10, .01));
        var cfg=setup(110, 1000, 0);
        assertThrows(IllegalArgumentException.class, () -> new ConfinedDrainage(cfg, new double[]{1e-13}));
        assertThrows(IllegalArgumentException.class, () -> new ConfinedDrainage(cfg, new double[]{Double.NaN}));
        assertThrows(IllegalArgumentException.class, () -> new ConfinedDrainage(cfg, new double[]{}));
    }
}
