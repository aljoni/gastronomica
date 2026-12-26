package org.gastronomica;

import org.junit.jupiter.api.Test;

import static org.gastronomica.Component.*;
import static org.gastronomica.MixtureTest.*;
import static org.junit.jupiter.api.Assertions.*;

/** Qualitative paired interventions. These thresholds check model behavior, not kitchen accuracy. */
class ScenarioTest {
    static final Environment OVEN = new Environment(210, 1.8, .00012, .02);

    static Mixture proof(double step, double water, boolean yeast, boolean knead) {
        var m = new Mixture(new Parameters(step, 1, 1, 0.06));
        m.add(CATALOGUE.get("flour"), .5, 22).add(CATALOGUE.get("water"), water, 30)
                .add(CATALOGUE.get("salt"), .009, 22);
        if (yeast) m.add(CATALOGUE.get("yeast"), .005, 22);
        m.advance(60, Environment.insulated(), Action.STIR, .9);
        m.advance(480, Environment.insulated(), knead ? Action.KNEAD : Action.REST, knead ? .9 : 0);
        return m.advance(3600, new Environment(28, 2, 0, 1));
    }

    @Test
    void gasProductionAndGasRetentionAreDifferentPhenomena() {
        var kneaded = proof(1, .325, true, true).observe();
        var still = proof(1, .325, true, false).observe();
        var wet = proof(1, .8, true, true).observe();
        var withoutYeast = proof(1, .325, false, true).observe();
        assertTrue(kneaded.texture().gluten() > still.texture().gluten() + .4);
        assertTrue(still.ledger().generatedCo2Kg() > .5 * kneaded.ledger().generatedCo2Kg());
        assertTrue(kneaded.kg(CO2) > 5 * still.kg(CO2));
        assertTrue(kneaded.texture().consistency() > wet.texture().consistency());
        assertTrue(kneaded.texture().aeration() > wet.texture().aeration());
        assertEquals(0, withoutYeast.ledger().generatedCo2Kg());
        assertEquals(0, withoutYeast.texture().aeration());
        for (var x : new Observation[]{kneaded, still, wet, withoutYeast}) assertBalanced(x);
    }

    @Test
    void bakingSetsMatrixBeforeExcessiveHeatDestroysIt() {
        var m = proof(1, .325, true, true);
        var early = m.advance(600, OVEN).observe();
        var baked = m.advance(1200, OVEN).observe();
        var burnt = m.advance(900, new Environment(270, 3, .0002, 0)).observe();
        assertTrue(baked.temperatureC() <= 100 && baked.surfaceC() > 120);
        assertTrue(baked.texture().gelatinized() > early.texture().gelatinized() + .3);
        assertTrue(baked.texture().firmness() > early.texture().firmness() + .2);
        assertTrue(baked.texture().aeration() > .3);
        assertTrue(baked.sensory().browning() > early.sensory().browning() + .1);
        assertTrue(baked.sensory().degradation() < .05);
        assertTrue(burnt.sensory().degradation() > .7);
        assertTrue(burnt.texture().strength() < baked.texture().strength() / 2);
        assertTrue(burnt.texture().aeration() < baked.texture().aeration());
        assertTrue(burnt.moisture() < baked.moisture());
        assertBalanced(early);
        assertBalanced(baked);
        assertBalanced(burnt);
    }

    @Test
    void timestepRefinementBoundsCoupledErrorsInThisScenario() {
        var fine = proof(.25, .325, true, true).advance(1800, OVEN).observe();
        for (double dt : new double[]{0.5, 1, 2, 5}) {
            var test = proof(dt, .325, true, true).advance(1800, OVEN).observe();
            assertEquals(fine.temperatureC(), test.temperatureC(), 0.25);
            assertEquals(fine.massKg(), test.massKg(), .001);
            assertEquals(fine.texture().gelatinized(), test.texture().gelatinized(), .01);
            assertEquals(fine.texture().aeration(), test.texture().aeration(), .005);
            assertEquals(fine.sensory().browning(), test.sensory().browning(), .01);
            assertBalanced(test);
        }
    }

    @Test
    void alignedUserIntervalsYieldIdenticalDynamics() {
        var whole = proof(1, .325, true, true);
        var pieces = whole.copy();
        whole.advance(1800, OVEN);
        for (int i = 0; i < 60; i++) pieces.advance(30, OVEN);
        assertArrayEquals(whole.save(), pieces.save());
    }

    @Test
    void emulsifierInhibitsOilSeparation() {
        var base = new Mixture().add(CATALOGUE.get("water"), .2, 24).add(CATALOGUE.get("oil"), .16, 24);
        var egg = base.copy().add(CATALOGUE.get("yolk"), .025, 24);
        for (var m : new Mixture[]{base, egg}) {
            m.advance(120, Environment.insulated(), Action.STIR, 1);
            assertTrue(m.observe().texture().dispersed() > .8);
            m.rest(1200);
        }
        assertTrue(egg.observe().texture().dispersed() > .8);
        assertTrue(base.observe().texture().dispersed() < .1);
        assertThrows(IllegalArgumentException.class, () -> egg.skim(.10));
        assertBalanced(base.skim(.10).observe());
        egg.drain(.2);
        assertTrue(egg.observe().texture().dispersed() <= 4 * egg.observe().kg(WATER) / egg.observe().kg(FAT));
    }

    @Test
    void sauceConsistencyDependsOnStarchAndThermalHistory() {
        var milk = new Mixture().add(CATALOGUE.get("milk"), .45, 12);
        var normal = milk.copy().add(CATALOGUE.get("cornstarch"), .03, 22);
        var thin = milk.copy().add(CATALOGUE.get("cornstarch"), .003, 22);
        for (var m : new Mixture[]{normal, thin}) {
            m.advance(60, Environment.insulated(), Action.STIR, .7);
            assertEquals(0, m.observe().texture().gelatinized());
            m.advance(1200, new Environment(110, 13, .00008, .1), Action.STIR, .45);
            assertTrue(m.observe().texture().gelatinized() > .5);
            assertBalanced(m.observe());
        }
        assertTrue(normal.observe().texture().consistency() > thin.observe().texture().consistency() + .4);
    }

    @Test
    void simmerConcentratesSaltAndGrindingChangesParticleScale() {
        var m = new Mixture().add(CATALOGUE.get("carrot"), .1, 15)
                .add(CATALOGUE.get("mushroom"), .1, 12);
        var coarse = m.observe().particleSizeM();
        m.advance(15, Environment.insulated(), Action.GRIND, .6);
        assertTrue(m.observe().particleSizeM() < coarse);
        m.add(CATALOGUE.get("beef"), .25, 8).add(CATALOGUE.get("potato"), .25, 18)
                .add(CATALOGUE.get("salt"), .012, 20).add(CATALOGUE.get("water"), .55, 20);
        var before = m.observe();
        var boundary = new Environment(120, 18, .00016, .04);
        var simmer = m.advance(1200, boundary).observe();
        var reduced = m.advance(1200, boundary).observe();
        assertTrue(reduced.kg(WATER) < simmer.kg(WATER));
        assertEquals(before.kg(SALT), reduced.kg(SALT));
        assertTrue(reduced.sensory().saltiness() > before.sensory().saltiness());
        assertTrue(reduced.texture().coagulated() > .6);
        assertTrue(reduced.sensory().browning() < .01);
        assertBalanced(reduced);
    }
}
