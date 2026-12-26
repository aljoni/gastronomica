package org.gastronomica;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.gastronomica.Component.CO2;
import static org.gastronomica.MixtureTest.assertBalanced;
import static org.junit.jupiter.api.Assertions.*;

class GasRetentionTest {
    @Test
    void solubilityScalesWithLiquidContentAndDecreasesOnHeating() {
        for (int t : new int[]{5, 25, 45}) {
            double saturation = GasRetention.saturationKg(1, t);
            assertTrue(saturation > 0);
            assertEquals(.25 * saturation, GasRetention.saturationKg(.25, t), 1e-12);
        }
        assertTrue(GasRetention.saturationKg(.2, 15) > GasRetention.saturationKg(.2, 35));
        assertEquals(0, GasRetention.saturationKg(0, 20));
        assertEquals(0, GasRetention.saturationKg(1, 100));
    }

    @Test
    void heatingLiberatesDissolvedGasWithoutCreatingMass() {
        var b = new Batch();
        b.setKg(Component.WATER, .5);
        b.setKg(CO2, .0002);
        b.inputKg = b.massKg();
        b.generatedCo2Kg = b.kg(CO2);
        var cold = b.observe(java.util.List.of());
        assertEquals(0, cold.bubbleCo2Kg());
        assertEquals(0, cold.texture().aeration());
        b.temperatureC = 95;
        var hot = b.observe(java.util.List.of());
        assertTrue(hot.bubbleCo2Kg() > 0);
        assertTrue(hot.volumeM3() > cold.volumeM3());
        assertEquals(cold.dissolvedCo2Kg(), hot.dissolvedCo2Kg() + hot.bubbleCo2Kg(), 1e-15);
        assertBalanced(hot);
    }

    @Test
    void openingIsGradualAndIndependentOfDosePartitionAtFixedSupport() {
        double onset = .002, limit = .004;
        double early = GasRetention.capture(.001, .0001, onset, limit);
        double middle = GasRetention.capture(.003, .0001, onset, limit);
        double late = GasRetention.capture(.00395, .0001, onset, limit);
        assertTrue(early > middle && middle > late && late > 0);
        assertEquals(0, GasRetention.capture(limit, .0001, onset, limit));
        double split = 0;
        for (int n = 0; n < 500; n++) split += GasRetention.capture(split, .00001, onset, limit);
        assertEquals(GasRetention.capture(0, .005, onset, limit), split, 1e-14);
    }

    @Test
    void excessRelaxesAndWorkAcceleratesVentingAfterProductionStops() {
        double excess = .01;
        double quiet = GasRetention.remaining(excess, 0, 0, .001, .9, 0, 1);
        double worked = GasRetention.remaining(excess, 0, 0, .001, .9, 1, 1);
        double collapsed = GasRetention.remaining(excess, 0, 0, .001, 0, 0, 600);
        assertTrue(quiet < excess && quiet > .009);
        assertTrue(worked < quiet && collapsed < 1e-9);
        assertEquals(0, GasRetention.remaining(.01, .01, 0, .001, 0, 0, 1));
    }

    @Test
    void boundedAndExtensiveAcrossExtremeGasLoads() {
        var random = new Random(209152);
        for (int n = 0; n < 5000; n++) {
            double g = random.nextDouble(.00000001, .1);
            double produced = random.nextDouble() * g, saturation = random.nextDouble() * g;
            double base = random.nextDouble(1e-6, .1);
            double h = random.nextDouble(), work = random.nextDouble(), dt = random.nextDouble(.01, 10);
            double retained = GasRetention.remaining(g, produced, saturation, base, h, work, dt);
            assertTrue(retained >= 0 && retained <= g);
            double f = random.nextDouble(.01, 1);
            assertEquals(f * retained, GasRetention.remaining(f * g, f * produced, f * saturation,
                    f * base, h, work, dt), 1e-14);
        }
    }

    @Test
    void partialProofSurvivesCheckpointAndRecombination() {
        var first = ScenarioTest.proof(1, .325, true, true);
        var saved = first.save();
        var restored = Mixture.restore(saved);
        var branch = restored.split(.3);
        var combined = restored.rest(7200).combinedWith(branch.rest(7200)).observe();
        var reference = first.rest(7200).observe();
        assertEquals(reference.dissolvedCo2Kg(), combined.dissolvedCo2Kg(), 1e-12);
        assertEquals(reference.bubbleCo2Kg(), combined.bubbleCo2Kg(), 1e-12);
        assertEquals(reference.ledger().ventedKg(), combined.ledger().ventedKg(), 1e-12);
        assertEquals(reference.kg(CO2), reference.dissolvedCo2Kg() + reference.bubbleCo2Kg(), 1e-14);
        assertArrayEquals(first.save(), Mixture.restore(saved).rest(7200).save());
        assertBalanced(combined);
    }
}
