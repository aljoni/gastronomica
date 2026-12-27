package org.gastronomica;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PhaseExchangeTest {
    private static final Ingredients C = Ingredients.builtIn();

    private static Mixture water(double mass, double temp) {
        return new Mixture().add(C.get("water"), mass, temp);
    }

    @Test void finiteWarmupThenLatentThenCompleteBlend() {
        var a = water(.2, 70);
        var b = water(.04, -12);
        var x = PhaseExchange.start(a.observe(), b.observe(), 1);
        var early = x.advance(5).read();
        double cw = .2 * 4180, ci = .04 * 2060;
        assertEquals(82 * Math.exp(-5 * (1/cw + 1/ci)), early.liquidC() - early.iceC(), 1e-12);
        assertEquals(.04, early.iceKg());
        assertEquals(0, early.fusionJ());
        assertEquals(early.sensibleJ(), cw * (70 - early.liquidC()), 1e-9);
        var melting = x.advance(90).read();
        assertTrue(melting.iceKg() > 0 && melting.iceKg() < .04);
        assertEquals(0, melting.iceC());
        assertEquals(.04 * 2060 * 12, melting.sensibleJ(), 1e-9);
        assertEquals((.04 - melting.iceKg()) * 333600, melting.fusionJ(), 1e-8);
        var complete = x.advance(3600).read();
        assertEquals(0, complete.iceKg());
        assertEquals(.24, complete.liquidKg(), 1e-14);
        assertEquals(a.combinedWith(b).observe().temperatureC(), complete.liquidC(), 1e-12);
        assertEquals(0, complete.errorJ(), 1e-9);
    }

    @Test void halfMeltTimeUsesChangingWaterMass() {
        double available = .20 * 4180 * 80 / 333600;
        double kg = .025;
        double time = 4180 * ((.20 + available) * Math.log(available / (available - kg)) - kg);
        var halfway = new PhaseExchange(.20, 80, .05, 0, 1, time).read();
        assertEquals(.025, halfway.iceKg(), 1e-15);
        assertEquals(.225, halfway.liquidKg(), 1e-15);
        assertEquals(.2 * 4180 * 80 - kg * 333600, halfway.liquidKg() * 4180 * halfway.liquidC(), 1e-9);
    }

    @Test void signLimitsAndResidualIceAreNotForcedToMelt() {
        var sealed = new PhaseExchange(.2, 70, .04, -12, 0, 0);
        assertEquals(70, sealed.advance(1e9).read().liquidC());
        assertEquals(-12, sealed.advance(1e9).read().iceC());
        assertEquals(.04, new PhaseExchange(.2, 0, .04, 0, 1, 500).read().iceKg());
        var a = water(.1, 8);
        var b = water(.09, -8);
        var independent = a.combinedWith(b).observe();
        var closed = PhaseExchange.start(a.observe(), b.observe(), 1).advance(1e5).read();
        assertEquals(0, closed.liquidC(), 1e-12);
        assertTrue(closed.iceKg() > 0);
        assertEquals(independent.iceKg(), closed.iceKg(), 1e-15);
        assertEquals(0, closed.errorJ(), 1e-9);
    }

    @Test void samplingAndRestoreDoNotChangeTransfer() {
        var x = new PhaseExchange(.2, 70, .04, -12, 1, 0);
        var y = x;
        for (int i = 0; i < 2048; i++) y = y.advance(.0625);
        assertEquals(x.advance(128).read(), y.read());
        var z = new PhaseExchange(y.hotKg(), y.hotC(), y.iceKg(), y.iceC(), y.conductanceWK(), y.elapsedS());
        assertEquals(x.advance(202).read(), z.advance(74).read());
        assertEquals(x.advance(202).read().iceKg(), new PhaseExchange(.2, 70, .04, -12, 2, 101).read().iceKg());
    }

    @Test void noProjectionOfBrineFatSemiFrozenDonorOrInvertedPhase() {
        var a = water(.2, 70).remove();
        var b = water(.04, -12).remove();
        var brine = water(.1, 80).add(C.get("salt"), .0005, 80);
        var wetIce = water(.09, -8).combinedWith(water(.1, 8));
        assertTrue(wetIce.observe().iceKg() > 0 && wetIce.observe().iceKg() < wetIce.observe().massKg());
        var previous = a.history();
        for (double t : new double[]{4, 50}) {
            var f = new Mixture().add(C.get("butter"), .01, t).remove();
            assertThrows(IllegalArgumentException.class, () -> PhaseExchange.start(a.observe(), f.observe(), 1));
            assertFalse(f.consumed());
        }
        assertThrows(IllegalArgumentException.class, () -> PhaseExchange.start(brine.observe(), b.observe(), 1));
        assertThrows(IllegalArgumentException.class, () -> PhaseExchange.start(a.observe(), wetIce.observe(), 1));
        assertThrows(IllegalArgumentException.class, () -> PhaseExchange.start(b.observe(), a.observe(), 1));
        assertThrows(IllegalArgumentException.class, () -> new PhaseExchange(.01, 1, .05, -20, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> PhaseExchange.start(a.observe(), b.observe(), Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> PhaseExchange.start(a.observe(), b.observe(), 1).advance(-1));
        assertFalse(a.consumed() || b.consumed());
        assertSame(previous, a.history());
    }

    @Test void closedPartitionUsesOnlyTheChangeInMoltenFraction() {
        var w = water(.2, 70).observe();
        var m = CookingMedium.butter(.015, 4);
        byte[] checkpoint = m.save();
        var bound = PhaseExchange.partitionLimit(w, m);
        assertTrue(bound.temperatureC() > 36);
        assertEquals(0, bound.solidFatKg());
        assertEquals(m.solidFatKg() * 75000, bound.fusionJ(), 1e-8);
        assertEquals((70 - bound.temperatureC()) * .2 * 4180, bound.transferredJ(), 1e-8);
        assertEquals(0, bound.errorJ(), 1e-8);
        var partial = PhaseExchange.partitionLimit(water(.01, 40).observe(), m);
        assertTrue(partial.solidFatKg() > 0 && partial.solidFatKg() < m.solidFatKg());
        assertEquals(m.fatKg(), partial.liquidFatKg() + partial.solidFatKg(), 1e-15);
        assertEquals(0, partial.errorJ(), 1e-8);
        assertArrayEquals(checkpoint, m.save());
        assertThrows(IllegalArgumentException.class,
                () -> PhaseExchange.partitionLimit(water(.01, 3).observe(), m));
    }
}
