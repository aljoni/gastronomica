package org.gastronomica;

import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.gastronomica.Component.*;
import static org.gastronomica.MixtureTest.*;
import static org.junit.jupiter.api.Assertions.*;

class ChemistryTest {
    private static Mixture solution(double c, double sugar, double salt) {
        var m = new Mixture().add(CATALOGUE.get("water"), .25, c).add(CATALOGUE.get("yeast"), .004, c);
        if (sugar > 0) m.add(CATALOGUE.get("glucose"), sugar, c);
        if (salt > 0) m.add(CATALOGUE.get("salt"), salt, c);
        return m.advance(60, Environment.insulated(), Action.STIR, 1);
    }

    @Test
    void highSaltSuppressesProductionMoreThanLowSalt() {
        double reference = yieldAfterProof(0);
        double atOneAndHalfPercent = yieldAfterProof(.0075) / reference;
        double atThreePercent = yieldAfterProof(.015) / reference;
        assertTrue(1 > atOneAndHalfPercent && atOneAndHalfPercent > atThreePercent);
        assertTrue(atThreePercent > 0);
        assertTrue(1 - atOneAndHalfPercent < atOneAndHalfPercent - atThreePercent);
    }

    private static double yieldAfterProof(double salt) {
        var m = new Mixture().add(CATALOGUE.get("flour"), .5, 28)
                .add(CATALOGUE.get("water"), .325, 28).add(CATALOGUE.get("yeast"), .005, 28);
        if (salt > 0) m.add(CATALOGUE.get("salt"), salt, 28);
        m.advance(480, Environment.insulated(), Action.KNEAD, .9);
        double initial = m.observe().ledger().generatedCo2Kg();
        return m.rest(10800).observe().ledger().generatedCo2Kg() - initial;
    }

    @Test
    void identicalMaterialAdditionPreservesUniformityAndSaltingLowersActivity() {
        var m = new Mixture().add(CATALOGUE.get("water"), .2, 20).add(CATALOGUE.get("water"), .1, 20);
        assertEquals(1, m.observe().texture().uniformity());
        assertEquals(1, m.observe().waterActivity());
        m.add(CATALOGUE.get("salt"), .009, 20);
        assertTrue(m.observe().texture().uniformity() < 1);
        assertTrue(m.observe().waterActivity() < 1);
    }

    @Test
    void idealGlucoseFermentationPartitionsReactantMassStoichiometrically() {
        var x = solution(30, .02, 0).rest(3600).observe();
        double consumed = .02 - x.kg(GLUCOSE);
        assertTrue(consumed > .001 && consumed < .02);
        // Independent rounded theoretical yield, no biomass, no other carbon sinks.
        assertEquals(.511, x.kg(ETHANOL) / consumed, .001);
        assertEquals(.489, x.ledger().generatedCo2Kg() / consumed, .001);
        assertEquals(consumed, x.kg(ETHANOL) + x.ledger().generatedCo2Kg(), 1e-13);
        assertBalanced(x);
    }

    @Test
    void activityDependsOnSubstrateTemperatureAndSalt() {
        var cold = solution(5, .02, 0).rest(2400).observe();
        var warm = solution(30, .02, 0).rest(2400).observe();
        var salty = solution(30, .02, .02).rest(2400).observe();
        var starved = solution(30, 0, 0).rest(2400).observe();
        var heated = solution(80, .02, 0).advance(2400, new Environment(30, 12, 0, 0)).observe();
        assertTrue(cold.kg(ETHANOL) < warm.kg(ETHANOL));
        assertTrue(salty.waterActivity() < warm.waterActivity());
        assertTrue(salty.kg(ETHANOL) < warm.kg(ETHANOL));
        assertEquals(0, starved.kg(ETHANOL));
        assertTrue(heated.kg(ETHANOL) < .01 * warm.kg(ETHANOL));
    }

    @Test
    void lactoseIsReducingButNotFermentableHere() {
        var m = new Mixture().add(CATALOGUE.get("milk"), .2, 30).add(CATALOGUE.get("yeast"), .005, 30);
        m.rest(1800);
        assertTrue(m.observe().kg(LACTOSE) > 0);
        assertEquals(0, m.observe().ledger().generatedCo2Kg());
        m.advance(900, new Environment(165, 12, .0001, 0));
        assertTrue(m.observe().kg(MAILLARD) > 0);
        assertBalanced(m.observe());
    }

    @Test
    void sugarHydrolysisWithdrawsWaterAndLimitsConversion() {
        var x = solution(32, 0, 0).add(CATALOGUE.get("sugar"), .002, 32).rest(7200).observe();
        assertEquals(0, x.kg(SUCROSE), 1e-9);
        assertEquals(0, x.kg(GLUCOSE), 1e-9);
        assertEquals(.002 * 20 / 19, x.kg(ETHANOL) + x.ledger().generatedCo2Kg(), 1e-9);
        assertBalanced(x);
    }

    private static Observation brown(double ph, double protein, double sugar, double temperature) {
        var mix = new Ingredient("test", Map.of(PROTEIN, protein, GLUCOSE, sugar,
                WATER, .10, OTHER, .90 - protein - sugar), 0, 0, 0, ph, .1,
                1e-4, 1200, 0, 0, 0, 80);
        return new Mixture().add(mix, .3, 90)
                .advance(300, new Environment(temperature, 8, .0002, 0)).observe();
    }

    @Test
    void maillardRequiresBothReactantsAndDependsOnAcidityAndExposure() {
        var neutral = brown(7, .20, .05, 150);
        assertTrue(neutral.kg(MAILLARD) > 0);
        assertTrue(neutral.kg(MAILLARD) > brown(4, .20, .05, 150).kg(MAILLARD));
        assertTrue(neutral.kg(MAILLARD) > brown(7, .20, .05, 120).kg(MAILLARD));
        assertEquals(0, brown(7, .20, 0, 150).kg(MAILLARD));
        assertEquals(0, brown(7, 0, .05, 150).kg(MAILLARD));
        assertBalanced(neutral);
    }

    @Test
    void drySucroseCanBrownWithoutProteinAndSaltCannotChar() {
        var sugar = new Mixture().add(CATALOGUE.get("sugar"), .15, 20)
                .advance(300, new Environment(180, 4, 0, 0)).observe();
        assertEquals(0, sugar.kg(MAILLARD));
        assertTrue(sugar.kg(CARAMEL) > .001);
        assertEquals(.15, sugar.kg(CARAMEL) + sugar.kg(SUCROSE), 1e-12);
        var salt = new Mixture().add(CATALOGUE.get("salt"), .1, 20)
                .advance(900, new Environment(280, 10, 0, 0)).observe();
        assertEquals(0, salt.sensory().degradation());
        assertEquals(0, salt.sensory().browning());
    }
}
