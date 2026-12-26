package org.gastronomica;

import java.util.Random;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MediumTest {
    private static void balanced(CookingMedium m) {
        assertEquals(m.massKg(), m.waterKg() + m.fatKg() + m.solidsKg(), 1e-12);
        assertEquals(m.fatKg(), m.liquidFatKg() + m.solidFatKg(), 1e-14);
        assertEquals(m.charge().lactoseKg(), m.lactoseKg() + m.maillardKg(), 1e-14);
        assertEquals(m.volumeM3(), m.blockVolumeM3() + m.filmVolumeM3(), 1e-15);
        assertEquals(0, m.residualKg(), 1e-12);
        assertEquals(0, m.residualJ(), 1e-6);
        assertTrue(m.filmLiquidFatKg() <= m.liquidFatKg());
        assertTrue(m.filmFatKg() <= m.fatKg());
        assertTrue(m.temperatureC() <= (m.waterKg() > 0 ? 100 : 280));
    }

    @Test
    void latentFusionIsReversibleButTheBlockDoesNotReassemble() {
        var raw = CookingMedium.butter(.015, 4);
        assertTrue(raw.liquidFatKg() > 0 && raw.solidFatKg() > 0);
        assertEquals(0, raw.filmFatKg());
        var warm = CookingMedium.butter(.015, 40);
        // Compare against ordinary sensible heating plus fusion of the initial crystals.
        double sensible = 36 * .015 * Ingredients.builtIn().get("butter").specificHeatJPerKgK();
        double required = sensible + raw.solidFatKg() * raw.charge().fusionJPerKg();
        assertEquals(required, warm.enthalpyJ() - raw.enthalpyJ(), 1e-10);
        var spread = raw.exchange(-required, 0, 0);
        assertEquals(40, spread.temperatureC(), 1e-11);
        assertEquals(0, spread.blockVolumeM3());
        assertTrue(spread.coverage(.01) > 0);
        var cold = spread.exchange(required, 0, 0);
        balanced(cold);
        assertEquals(4, cold.temperatureC(), 1e-12);
        assertEquals(raw.liquidFatKg(), cold.liquidFatKg(), 1e-14);
        assertEquals(spread.filmVolumeM3(), cold.filmVolumeM3());
        assertTrue(cold.coverage(.01) < spread.coverage(.01));
    }

    private static double oilError(double step) {
        var oil = Ingredients.builtIn().get("oil");
        var charge = CookingMedium.Charge.from(oil, .012, 20, -25, -5, 0, .04, .001, 150);
        var m = CookingMedium.start(charge);
        double rate = m.filmAreaM2() * charge.panH() / m.capacityJPerK();
        // Cover the film to isolate pan heating.
        for (int i = 0; i < Math.round(10 / step); i++) m = m.advance(step, 180, 20, .04);
        balanced(m);
        assertEquals(0, m.vaporKgPerS());
        assertEquals(0, m.degradation());
        assertEquals(0, m.browning());
        assertEquals(0, m.airJ());
        return Math.abs(m.temperatureC() - (180 - 160 * Math.exp(-10 * rate)));
    }

    @Test
    void passiveOilApproachesNewtonsHeatingSolutionAtFirstOrder() {
        double coarse = oilError(.25);
        double medium = oilError(.125);
        double fine = oilError(.0625);
        assertEquals(2, coarse / medium, .025);
        assertEquals(2, medium / fine, .025);
    }

    @Test
    void closedFootprintBoilingAndFlashAccountForSensibleAndLatentHeat() {
        var boiling = CookingMedium.butter(.01, 100);
        var m = boiling.advance(1, 175, 20, .04);
        assertEquals(100, m.temperatureC());
        assertTrue(m.evaporatedKg() > 0 && m.foam() > 0);
        assertEquals(2_256_400 * m.evaporatedKg(), m.panJ(), 1e-8);
        assertEquals(2_674_400 * m.evaporatedKg(), m.vaporJ(), 1e-8);
        var dry = m.advance(60, 240, 20, .04);
        assertEquals(0, dry.waterKg());
        assertEquals(0, dry.foam());
        var dripped = dry.exchange(10, .0001, .0001 * 4180 * 60);
        assertEquals(0, dripped.waterKg());
        assertEquals(.0001 * 2_674_400, dripped.vaporJ() - dry.vaporJ(), 1e-9);
        assertTrue(dripped.temperatureC() < dry.temperatureC());
        var quenched = dry.exchange(0, .01, 0);
        assertTrue(quenched.waterKg() > 0);
        assertTrue(quenched.temperatureC() < 100);
        for (var item : new CookingMedium[]{m, dry, dripped, quenched}) balanced(item);
    }

    @Test
    void surfaceEvaporationAloneDoesNotImplyBoilingOrFoam() {
        var m = CookingMedium.butter(.01, 60).advance(.25, 60, 20, 0);
        assertTrue(m.waterKg() > 0 && m.vaporKgPerS() > 0 && m.temperatureC() < 60);
        assertEquals(0, m.foam());
        assertEquals(0, m.boilingKgPerS());
        balanced(m);
    }

    @Test
    void repeatedFryingProgressesFromWaterLossToDrySolidsChanges() {
        for (double kg : new double[]{.002, .015, .04}) {
            var raw = CookingMedium.butter(kg, 4);
            var first = raw.advance(1, 260, 22, 0);
            assertTrue(first.blockVolumeM3() < raw.blockVolumeM3());
            assertTrue(first.filmAreaM2() > 0);
            var hot = first.advance(179, 260, 22, 0);
            var last = hot.advance(3420, 260, 22, 0);
            assertEquals(3600, last.seconds());
            assertEquals(0, last.waterKg());
            assertEquals(0, last.vaporKgPerS());
            assertEquals(0, last.foam());
            assertEquals(raw.fatKg(), last.fatKg());
            assertEquals(raw.solidsKg(), last.solidsKg());
            assertTrue(hot.browning() > 0 && hot.browning() <= last.browning());
            assertTrue(hot.degradation() > 0 && hot.degradation() < last.degradation());
            assertTrue(last.airJ() < 0 && last.panJ() > 0);
            balanced(last);
        }
    }

    @Test
    void signedExchangeReplaySurvivesWetDryCyclesAndPreservesHistory() {
        var rng = new Random(1845);
        var m = CookingMedium.butter(.015, 4);
        for (int i = 0; i < 400; i++) {
            double pan = rng.nextDouble(5, 260);
            double water = rng.nextDouble() < .2 ? rng.nextDouble(0, .00005) : 0;
            double incoming = water * 4180 * rng.nextDouble(0, 100);
            var hot = m.advance(.5, pan, 23, .01);
            double q = rng.nextDouble(-.05, .05) * Math.min(hot.availableJ(), hot.maxEnthalpyJ() - hot.enthalpyJ());
            var next = hot.exchange(q, water, incoming);
            var copy = CookingMedium.restore(m.save());
            assertEquals(m, copy);
            assertEquals(next, copy.advance(.5, pan, 23, .01).exchange(q, water, incoming));
            balanced(next);
            assertTrue(next.released() >= m.released());
            m = next;
        }
    }

    @Test
    void malformedFramesAndImpossibleExchangesAreRejectedWithoutEnergyClipping() {
        var m = CookingMedium.butter(.01, 4);
        var corrupted = m.save();
        corrupted[35] ^= 1;
        assertThrows(IllegalArgumentException.class, () -> CookingMedium.restore(corrupted));
        assertThrows(IllegalArgumentException.class, () -> CookingMedium.restore(new byte[1]));
        assertThrows(IllegalArgumentException.class, () -> CookingMedium.butter(0, 1));
        assertThrows(IllegalArgumentException.class, () -> m.coverage(-.1));
        assertThrows(IllegalArgumentException.class, () -> m.advance(1, 260, 22, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> m.exchange(m.enthalpyJ() + 1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> m.exchange(0, 0, 1));
        assertEquals(0, m.exchange(m.availableJ(), 0, 0).temperatureC());
        assertEquals(280, m.exchange(m.enthalpyJ() - m.maxEnthalpyJ(), 0, 0).temperatureC(), 1e-10);
        balanced(m);
    }
}
