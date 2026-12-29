package org.gastronomica;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.gastronomica.LipidHeating.Knot;
import org.gastronomica.MeltSpectrum.Cooling;

class MeltSpectrumTest {
    private static final List<Knot> K = List.of(new Knot(10, .75, 0), new Knot(20, .5, 5000),
            new Knot(35, .125, 20000));
    private final MeltSpectrum s = new MeltSpectrum(K, 2000, Cooling.FROZEN_INVENTORIES);

    @Test void depletionAndReheating() {
        var a = s.start(1, 10).supply(25000);
        assertEquals(20, a.temperatureC());
        assertEquals(.5, a.crystallineKg());
        var out = a.draw(1, 1, 1);
        assertEquals(.5, out.kg());
        assertEquals(15000, out.enthalpyJ());
        var b = out.residual();
        assertEquals(0, b.liquidKg());
        assertEquals(10000, b.enthalpyJ());
        var c = b.supply(-8000).supply(8000);
        assertEquals(0, c.liquidKg());
        assertEquals(20, c.temperatureC());
        var d = c.supply(20000);
        assertEquals(30, d.temperatureC());
        assertEquals(.25, d.liquidKg());
        assertEquals(30000, d.enthalpyJ());
        assertEquals(.25, d.crystallineKg());
        assertEquals(.5, a.liquidKg());
    }

    @Test void sameRemovalDifferentCarriedHeat() {
        var a = s.start(.25, 10).supply(6250);
        var x = a.draw(1, 0, 0);
        var y = a.draw(0, 1, 0);
        assertEquals(x.kg(), y.kg());
        assertEquals(1250, y.enthalpyJ() - x.enthalpyJ());
        assertEquals(a.enthalpyJ(), x.enthalpyJ() + x.residual().enthalpyJ());
        assertEquals(a.enthalpyJ(), y.enthalpyJ() + y.residual().enthalpyJ());
    }

    @Test void repeatedDrawAndRestart() {
        var a = s.start(1, 20);
        double f = -Math.expm1(-5.0 / 1024);
        double sum = 0;
        for (int i = 0; i < 1024; i++) {
            var d = a.draw(f, f, f);
            a = d.residual();
            sum += d.enthalpyJ();
        }
        assertEquals(.5 * Math.exp(-5), a.liquidKg(), 1e-14);
        assertEquals(25000, a.enthalpyJ()+sum, 1e-9);
        double[] q = {a.removedKg(0), a.removedKg(1), 0};
        var b = s.restore(1, 20, 20, q);
        q[0] = 0;
        assertEquals(a.supply(12000).enthalpyJ(), b.supply(12000).enthalpyJ());
        assertEquals(.5, b.crystallineKg());
    }

    @Test void ledgerAcrossKnotAndHold() {
        var a = s.start(1, 10).supply(55000);
        assertSame(a, a.supply(0));
        assertEquals(30, a.temperatureC());
        assertEquals(55000, a.enthalpyJ());
        assertEquals(10, a.supply(-40000).temperatureC());
        assertEquals(.75, a.supply(-40000).liquidKg());
    }

    @Test void refusals() {
        var a = new MeltSpectrum(K, 2000, Cooling.REJECT).start(1, 25);
        assertThrows(IllegalArgumentException.class, () -> a.supply(-1));
        assertThrows(IllegalArgumentException.class, () -> a.supply(9e4));
        assertThrows(IllegalArgumentException.class, () -> a.supply(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> a.draw(-.1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> a.draw(0, 1));
        assertThrows(IllegalArgumentException.class, () -> s.start(1, 4));
        assertThrows(IllegalArgumentException.class, () -> s.start(1, 20).supply(-20001));
        assertThrows(IllegalArgumentException.class, () -> s.restore(1, 12, 18, new double[]{0,.201,0}));
        assertThrows(IllegalArgumentException.class, () -> s.restore(1, 21, 18, new double[3]));
        assertThrows(IllegalArgumentException.class, () -> new MeltSpectrum(List.of(K.getFirst(),
                new Knot(20,.75,10)), 2000, Cooling.REJECT));
        assertThrows(IllegalArgumentException.class, () -> new MeltSpectrum(List.of(K.getFirst(),
                new Knot(20,0,10)), 2000, Cooling.REJECT).start(1, 20).draw(1,1));
    }
}
