package org.gastronomica;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.Test;

import static org.gastronomica.Component.*;
import static org.junit.jupiter.api.Assertions.*;

class MixtureTest {
    static final Ingredients CATALOGUE = Ingredients.builtIn();

    @Test
    void emptyContainerDoesNotCarryOverChemistryOnRefill() {
        var m = new Mixture().add(CATALOGUE.get("water"), 2, 15).drain(2)
                .add(CATALOGUE.get("vinegar"), 0.001, 15);
        assertEquals(CATALOGUE.get("vinegar").ph(), m.observe().ph());
        assertBalanced(m.observe());
        var burnt = new Mixture().add(CATALOGUE.get("oil"), 0.1, 300).rest(100);
        assertTrue(burnt.observe().sensory().degradation() > .9);
        burnt.skim(.1).add(CATALOGUE.get("water"), .1, 10);
        assertEquals(0, burnt.observe().sensory().degradation());
        assertEquals(100, burnt.observe().seconds());
        assertBalanced(burnt.observe());
    }

    @Test
    void vanishingConductanceCannotBrownAnAlreadyDriedSurface() {
        var m = new Mixture().add(CATALOGUE.get("sugar"), .1, 100).add(CATALOGUE.get("water"), .01, 100)
                .advance(50, new Environment(120, 30, 0, 1))
                .advance(100, new Environment(20, 10, 0, 1));
        var cold = m.observe();
        assertTrue(cold.traits().surfaceDrying() > 0);
        var after = m.advance(100, new Environment(350, 1e-15, 0, 1)).observe();
        assertEquals(cold.temperatureC(), after.surfaceC(), 1e-9);
        assertEquals(cold.kg(CARAMEL), after.kg(CARAMEL));
    }

    @Test
    void disjointConstituentsAndDerivedMeasurements() {
        Mixture m = new Mixture().add(CATALOGUE.get("water"), 0.5, 21)
                .add(CATALOGUE.get("salt"), 0.002, 21)
                .add(CATALOGUE.get("flour"), 0.2, 21);
        var obs = m.observe();
        assertEquals(0.702, obs.massKg(), 1e-14);
        assertEquals(0.002, obs.kg(SALT), 1e-14);
        assertEquals(0.5 + 0.2 * CATALOGUE.get("flour").fraction(WATER), obs.kg(WATER), 1e-14);
        assertEquals(0.702, obs.compositionKg().values().stream().mapToDouble(Double::doubleValue).sum(), 1e-14);
        assertEquals(obs.kg(WATER) / obs.massKg(), m.evaluate(Observation::moisture));
        assertEquals(21, obs.temperatureC(), 1e-12);
        assertThrows(UnsupportedOperationException.class, () -> obs.compositionKg().put(SALT, 0.0));
        m.add(CATALOGUE.get("water"), 0.1, 21);
        assertEquals(0.702, obs.massKg(), 1e-14);
        assertTrue(m.observe().sensory().saltiness() < obs.sensory().saltiness());
    }

    @Test
    void splitAndRecombineProcessedMaterialConservesStateAndHistory() {
        var original = ScenarioTest.proof(1, 0.325, true, true)
                .advance(1200, ScenarioTest.OVEN);
        var before = original.observe();
        var small = original.split(0.125);
        assertEquals(before.massKg() * 0.125, small.observe().massKg(), 1e-13);
        var combined = original.combinedWith(small).observe();
        assertEquals(before.temperatureC(), combined.temperatureC(), 1e-11);
        assertEquals(before.texture().aeration(), combined.texture().aeration(), 1e-12);
        assertEquals(before.texture().gelatinized(), combined.texture().gelatinized(), 1e-12);
        assertEquals(before.texture().gluten(), combined.texture().gluten(), 1e-12);
        assertEquals(before.ledger().evaporatedKg(), combined.ledger().evaporatedKg(), 1e-12);
        assertEquals(before.ledger().heatJ(), combined.ledger().heatJ(), 1e-7);
        assertEquals(before.seconds(), combined.seconds());
        for (Component c : values()) assertEquals(before.kg(c), combined.kg(c), 1e-11, c.name());
        assertBalanced(combined);
        small.rest(10);
        assertEquals(before.seconds(), original.observe().seconds());
    }

    @Test
    void freshStarchDilutesGelatinizationButWaterDoesNot() {
        var m = new Mixture().add(CATALOGUE.get("cornstarch"), 0.05, 98)
                .add(CATALOGUE.get("water"), 0.5, 98)
                .advance(1500, Environment.insulated(), Action.STIR, 0.5);
        double gel = m.observe().texture().gelatinized();
        assertTrue(gel > 0.8);
        m.add(CATALOGUE.get("water"), 0.5, 25);
        assertEquals(gel, m.observe().texture().gelatinized());
        m.add(CATALOGUE.get("cornstarch"), 0.05, 25);
        assertEquals(gel / 2, m.observe().texture().gelatinized(), 1e-14);
    }

    @Test
    void selectiveRemovalIsLimitedByAvailablePhaseAndBalances() {
        var m = new Mixture().add(CATALOGUE.get("oil"), 0.1, 25)
                .add(CATALOGUE.get("water"), 0.2, 25)
                .advance(120, Environment.insulated(), Action.STIR, 1);
        assertThrows(IllegalArgumentException.class, () -> m.skim(0.08));
        m.rest(1800).skim(0.08).drain(0.15);
        assertEquals(0.02, m.observe().kg(FAT), 1e-14);
        assertEquals(0.05, m.observe().kg(WATER), 1e-14);
        assertEquals(0.15, m.observe().ledger().drainedKg());
        assertEquals(0.08, m.observe().ledger().skimmedKg());
        assertBalanced(m.observe());
        var ice = new Mixture().add(CATALOGUE.get("water"), 1, -5);
        assertThrows(IllegalArgumentException.class, () -> ice.drain(0.1));
    }

    @Test
    void invalidInputsAreRejectedBeforeCommit() {
        var m = new Mixture();
        assertThrows(IllegalStateException.class, () -> m.rest(1));
        assertEquals(0, m.observe().moisture());
        var raw = CATALOGUE.get("water");
        m.add(raw, 1, 20);
        byte[] old = m.save();
        for (double bad : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> m.add(raw, bad, 20));
            assertThrows(IllegalArgumentException.class, () -> m.drain(bad));
            assertThrows(IllegalArgumentException.class, () -> m.rest(bad));
            assertThrows(IllegalArgumentException.class, () -> m.split(bad));
            assertThrows(IllegalArgumentException.class, () -> new Environment(22, 1, 0, bad));
        }
        assertThrows(IllegalArgumentException.class, () -> m.add(raw, 1, 110));
        assertThrows(IllegalArgumentException.class, () -> m.split(1));
        assertThrows(IllegalArgumentException.class, () -> m.rest(1e99));
        assertThrows(IllegalArgumentException.class, () -> m.advance(1, Environment.insulated(), Action.REST, 0.2));
        assertThrows(IllegalArgumentException.class, () -> new Parameters(0, 1, 1, 0.1));
        assertThrows(IllegalArgumentException.class, () -> m.combinedWith(new Mixture(new Parameters(2,1,1,0.1))));
        assertArrayEquals(old, m.rest(0).save());
    }

    @Test
    void independentConcurrentRunsGiveIdenticalReadings() throws Exception {
        Callable<Observation> task = () -> ScenarioTest.proof(1, .325, true, true)
                .advance(1800, ScenarioTest.OVEN).observe();
        var reference = task.call();
        try (var executor = Executors.newFixedThreadPool(4)) {
            for (var run : executor.invokeAll(java.util.Collections.nCopies(16, task))) {
                assertEquals(reference, run.get());
            }
        }
    }

    @Test
    void randomizedProcessingAndPortioningIsFiniteAndConservative() {
        var random = new Random(743589);
        var catalogue = List.copyOf(CATALOGUE.all().values());
        for (int trial = 0; trial < 50; trial++) {
            var m = new Mixture().add(CATALOGUE.get("flour"), 0.1, 20);
            for (int i = 0; i < 20; i++) {
                var ingredient = catalogue.get(random.nextInt(catalogue.size()));
                m.add(ingredient, random.nextDouble(0.00001, 0.2), random.nextDouble(-35, 100));
                var action = Action.values()[random.nextInt(Action.values().length)];
                var env = new Environment(random.nextDouble(-45, 320), random.nextDouble(0.01, 40),
                        random.nextDouble(0, 0.001), random.nextDouble());
                m.advance(random.nextDouble(1, 150), env, action, action == Action.REST ? 0 : random.nextDouble());
                if (i % 2 == 0) {
                    var part = m.split(random.nextDouble(0.01, 0.99));
                    m = m.combinedWith(Mixture.restore(part.save()));
                }
                var x = m.observe();
                assertBalanced(x);
                assertTrue(Double.isFinite(x.temperatureC()) && x.temperatureC() >= -60 && x.temperatureC() <= 350);
                assertTrue(x.volumeM3() > 0 && Double.isFinite(x.volumeM3()));
                for (double index : new double[]{x.texture().aeration(), x.texture().strength(),
                        x.texture().consistency(), x.texture().firmness(), x.waterActivity(),
                        x.sensory().browning(), x.sensory().degradation(), x.moisture()}) {
                    assertTrue(index >= 0 && index <= 1, () -> "Invalid index in " + x);
                }
            }
        }
    }

    static void assertBalanced(Observation x) {
        for (Map.Entry<Component, Double> e : x.compositionKg().entrySet()) {
            assertTrue(e.getValue() >= 0 && Double.isFinite(e.getValue()), e.getKey().name());
        }
        assertEquals(0, x.ledger().residualKg(x.massKg()), 1e-11);
        assertEquals(x.ledger().generatedCo2Kg(), x.kg(CO2) + x.ledger().ventedKg(), 1e-11);
    }
}
