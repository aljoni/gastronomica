package org.gastronomica;

import org.junit.jupiter.api.Test;

import static org.gastronomica.Component.*;
import static org.junit.jupiter.api.Assertions.*;

/** Thermodynamic balances reconstructed from the public API, using nonreactive materials. */
class ThermalIntegrationTest {
    private static final Ingredient WATER_INPUT = Ingredients.builtIn().get("water");
    private static final Ingredient SALT_INPUT = Ingredients.builtIn().get("salt");
    private static final double FUSION_J_PER_KG = 333_600;

    private static double enthalpy(Observation state) {
        return state.heatCapacityJPerK() * state.temperatureC() - FUSION_J_PER_KG * state.iceKg();
    }

    private static void checkBalances(double initialEnergy, Observation state) {
        var ledger = state.ledger();
        assertEquals(0, ledger.residualKg(state.massKg()), 1e-12);
        assertEquals(initialEnergy + ledger.heatJ(),
                enthalpy(state) + ledger.vaporEnthalpyJ(), 1e-6);
    }

    @Test
    void unfrozenEnthalpyUsesLiquidReferenceAndRejectsPartialThaw() {
        assertEquals(0, new Mixture().observe().unfrozenEnthalpyJ());
        var warm = new Mixture().add(WATER_INPUT, 0.25, 20);
        assertEquals(0.25 * WATER.cp() * 20, warm.observe().unfrozenEnthalpyJ(), 1e-10);
        var ice = new Mixture().add(WATER_INPUT, 0.1, -8);
        assertThrows(IllegalArgumentException.class, ice.observe()::unfrozenEnthalpyJ);
        var slush = warm.combinedWith(ice).observe();
        assertEquals(0, slush.temperatureC());
        assertTrue(slush.iceKg() > 0 && slush.iceKg() < slush.kg(WATER));
        assertThrows(IllegalArgumentException.class, slush::unfrozenEnthalpyJ);
    }

    @Test
    void contactUsesHeatCapacitiesAndConservesEnergyInEitherOrder() {
        var hot = new Mixture().add(SALT_INPUT, 0.2, 150);
        var cold = new Mixture().add(WATER_INPUT, 0.3, 10);
        var mixed = hot.combinedWith(cold).observe();
        var reverse = cold.copy().add(SALT_INPUT, 0.2, 150).observe();
        double expectedEnergy = 0.2 * SALT.cp() * 150 + 0.3 * WATER.cp() * 10;
        double expectedTemperature = expectedEnergy / (0.2 * SALT.cp() + 0.3 * WATER.cp());
        assertEquals(expectedTemperature, mixed.temperatureC(), 1e-12);
        assertEquals(mixed.temperatureC(), reverse.temperatureC(), 1e-12);
        assertEquals(mixed.temperatureC(), mixed.surfaceC(), 1e-12);
        assertEquals(0, mixed.ledger().heatJ());
        assertEquals(0, reverse.ledger().evaporatedKg());
        checkBalances(expectedEnergy, mixed);
        checkBalances(expectedEnergy, reverse);
        assertEquals(150, hot.observe().temperatureC(), 1e-12);
        assertEquals(10, cold.observe().temperatureC(), 1e-12);
    }

    @Test
    void partialThawPersistsThroughDrainAndCheckpoint() {
        var ice = new Mixture().add(WATER_INPUT, 0.1, -8);
        var warm = new Mixture().add(WATER_INPUT, 0.25, 20);
        double expectedEnergy = enthalpy(ice.observe()) + enthalpy(warm.observe());
        var mixture = ice.combinedWith(warm);
        var slush = mixture.observe();
        assertEquals(0, slush.temperatureC());
        assertEquals(0, slush.surfaceC());
        assertEquals(-expectedEnergy / FUSION_J_PER_KG, slush.iceKg(), 1e-12);
        assertTrue(slush.iceKg() > 0 && slush.iceKg() < 0.1);
        assertThrows(IllegalArgumentException.class, () -> mixture.drain(slush.kg(WATER)));
        assertEquals(slush, mixture.observe());
        mixture.drain(slush.kg(WATER) - slush.iceKg());
        assertEquals(slush.iceKg(), mixture.observe().massKg(), 1e-15);
        // The drained liquid is at the zero-enthalpy reference temperature.
        checkBalances(expectedEnergy, mixture.observe());
        var restored = Mixture.restore(mixture.save());
        var bath = new Environment(40, 4, 0, 1);
        var melted = restored.advance(200, bath).observe();
        assertEquals(0, melted.iceKg());
        assertTrue(melted.temperatureC() > 0 && melted.temperatureC() < 40);
        assertEquals(mixture.advance(200, bath).observe(), melted);
        checkBalances(expectedEnergy, melted);
    }

    @Test
    void dryOutStopsHeatFlowAndKeepsTheLedgerOnRefill() {
        var sample = new Mixture().add(WATER_INPUT, 0.01, -18);
        double initial = enthalpy(sample.observe());
        var empty = sample.advance(60, new Environment(210, 8, 0.0004, 0.05)).observe();
        assertEquals(0, empty.massKg());
        assertEquals(0, empty.heatCapacityJPerK());
        assertEquals(60, empty.seconds());
        assertEquals(0.01, empty.ledger().evaporatedKg(), 1e-14);
        checkBalances(initial, empty);
        assertThrows(IllegalStateException.class, () -> sample.rest(1));
        var refill = Mixture.restore(sample.save()).add(WATER_INPUT, 0.1, 7).observe();
        assertEquals(7, refill.temperatureC(), 1e-12);
        assertEquals(0.11, refill.ledger().inputKg(), 1e-14);
        checkBalances(initial + 0.1 * WATER.cp() * 7, refill);
    }

    @Test
    void flashEvaporationOfAddedWaterAccountsForHotSolidCooling() {
        var hot = new Mixture().add(SALT_INPUT, 0.1, 350);
        var liquid = new Mixture().add(WATER_INPUT, 0.001, 10);
        var residue = hot.combinedWith(liquid).observe();
        assertEquals(0.001, residue.ledger().evaporatedKg());
        assertEquals(0, residue.kg(WATER));
        assertEquals(0.1, residue.kg(SALT));
        assertTrue(residue.temperatureC() > 100 && residue.temperatureC() < 350);
        assertEquals(residue.temperatureC(), residue.surfaceC(), 1e-12);
        assertEquals(0, residue.ledger().heatJ());
        checkBalances(enthalpy(hot.observe()) + enthalpy(liquid.observe()), residue);
    }

    @Test
    void boilingPureWaterHasNoDrySurfaceLayer() {
        var liquid = new Mixture().add(WATER_INPUT, 0.5, 100);
        double initial = enthalpy(liquid.observe());
        var boiling = liquid.advance(200, new Environment(200, 10, 0, 0)).observe();
        assertTrue(boiling.ledger().evaporatedKg() > 0 && boiling.kg(WATER) > 0);
        assertEquals(100, boiling.temperatureC(), 1e-12);
        assertEquals(boiling.temperatureC(), boiling.surfaceC(), 1e-12);
        checkBalances(initial, boiling);
    }

    @Test
    void extensionHeatingRejectsUnaccountedEnergyAfterPureWaterExhaustion() {
        var heater = new ProcessModel() {
            @Override public String key() { return "heater-100kW"; }

            @Override public Change apply(Observation sample, Step step, double memory) {
                return new Change(java.util.Map.of(), 100_000 * step.seconds(), memory);
            }
        };
        var sample = new Mixture(Parameters.defaults(), heater).add(WATER_INPUT, 0.01, 100);
        double initial = enthalpy(sample.observe());
        var partial = sample.rest(0.1).observe();
        assertEquals(10_000, partial.ledger().heatJ(), 1e-9);
        checkBalances(initial, partial);
        assertThrows(IllegalArgumentException.class, () -> sample.rest(1));
        assertEquals(partial, sample.observe());
    }

    @Test
    void separateThermalHistoriesRecombineWithBothLedgers() {
        var batch = new Mixture().add(WATER_INPUT, 0.6, 20).add(SALT_INPUT, 0.01, 20);
        double initial = enthalpy(batch.observe());
        var frozen = batch.split(0.3).advance(900, new Environment(-30, 6, 0, 0.8));
        var hot = batch.advance(900, new Environment(155, 5, 0.00025, 0.05));
        assertTrue(frozen.observe().temperatureC() < 0);
        assertTrue(hot.observe().ledger().evaporatedKg() > 0);
        checkBalances(0.3 * initial, frozen.observe());
        checkBalances(0.7 * initial, hot.observe());
        var recombined = hot.combinedWith(frozen);
        var combined = recombined.observe();
        assertTrue(combined.temperatureC() > 0 && combined.temperatureC() < 100);
        assertEquals(0.01, combined.kg(SALT), 1e-15);
        assertEquals(0.61, combined.ledger().inputKg(), 1e-15);
        checkBalances(initial, combined);
        var dry = recombined.advance(1200, new Environment(180, 15, 0.0001, 0.01)).observe();
        assertEquals(0.01, dry.massKg(), 1e-15);
        assertTrue(dry.temperatureC() > 100);
        assertEquals(0, dry.moisture());
        assertEquals(0.6, dry.ledger().evaporatedKg(), 1e-12);
        checkBalances(initial, dry);
    }

    @Test
    void boundaryValuesAreFiniteAndImpossibleInputsDoNotChangeTheBatch() {
        var sample = new Mixture().add(WATER_INPUT, 1e-9, -60);
        var initial = sample.observe();
        assertThrows(IllegalArgumentException.class, () -> sample.add(WATER_INPUT, 0.1, 100.01));
        assertThrows(IllegalArgumentException.class, () -> sample.add(SALT_INPUT, 0.1, 351));
        assertThrows(IllegalArgumentException.class, () -> new Environment(-61, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Environment(350, -1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Environment(20, 0, Double.NaN, 0));
        assertThrows(IllegalArgumentException.class, () -> new Environment(20, 0, 1, 1.01));
        var extreme = new Environment(350, 100_000, 1, 1);
        assertEquals(initial, sample.advance(0, extreme).observe());
        var end = sample.advance(1, extreme).observe();
        assertEquals(0, end.massKg());
        assertEquals(1e-9, end.ledger().evaporatedKg(), 1e-20);
        assertTrue(Double.isFinite(end.temperatureC()));
        assertEquals(enthalpy(initial) + end.ledger().heatJ(), end.ledger().vaporEnthalpyJ(), 1e-15);
    }
}
