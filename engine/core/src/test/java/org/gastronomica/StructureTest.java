package org.gastronomica;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.gastronomica.Action.*;
import static org.gastronomica.Component.*;
import static org.junit.jupiter.api.Assertions.*;

class StructureTest {
    private static Batch starch(double waterKg, double starchKg, double temperatureC) {
        var b = new Batch();
        b.setKg(WATER, waterKg);
        b.setKg(STARCH, starchKg);
        b.temperatureC = temperatureC;
        return b;
    }

    private static Batch glutenSystem(double waterKg) {
        var b = starch(waterKg, 0.70, 23);
        b.setKg(PROTEIN, 0.10);
        b.setKg(FIBRE, 0.025);
        b.glutenKg = 0.085;
        b.coagulableKg = 0.09;
        return b;
    }

    private static Batch proteinSolution(double fraction, double temperatureC) {
        var b = new Batch();
        b.setKg(WATER, 1 - fraction);
        b.setKg(PROTEIN, fraction);
        b.coagulableKg = fraction;
        b.denaturationC = 80;
        b.temperatureC = temperatureC;
        return b;
    }

    private static Batch emulsion(double effectiveEmulsifierKg) {
        var b = new Batch();
        b.setKg(FAT, 0.2);
        b.setKg(WATER, 0.1);
        b.emulsifierKg = effectiveEmulsifierKg;
        return b;
    }

    private static void hold(Batch b, Action action, int seconds) {
        for (int t = 0; t < seconds; t++) Structure.step(b, action, 1, 1);
    }

    // Recover the programmed rates from observations at synthetic test temperatures.
    @ParameterizedTest
    @ValueSource(doubles = {61, 72, 86, 97})
    void milledWheatFollowsSpecifiedArrheniusLaw(double t) {
        var b = starch(0.95, 0.05, t);
        b.hydration = 1;
        double seconds = 300;
        Structure.step(b, REST, 0, seconds);
        double first = b.gelatinized;
        Structure.step(b, REST, 0, seconds);
        // For equal intervals the ratio of increments cancels the (unknown) ceiling.
        double inferredRate = -Math.log((b.gelatinized - first) / first) / seconds;
        double rate = 8.02e-4 * Math.exp((76000 / 8.314462618) * (1 / 353.15 - 1 / (273.15 + t)));
        assertEquals(rate, inferredRate, 1e-12);
    }

    @ParameterizedTest
    @ValueSource(doubles = {69, 73, 77, 81})
    void diluteProteinHalvesOverItsAnalyticalHalfTime(double t) {
        var b = proteinSolution(0.03, t);
        double dt = 72 * Math.exp((430000 / 8.314462618) * (1 / (273.15 + t) - 1 / 353.15));
        Structure.step(b, REST, 0, dt);
        assertEquals(0.5, b.denatured, 1e-12);
    }

    @Test
    void dryStarchDoesNotGelAndDiluteStarchThickensOnSustainedHeating() {
        var dry = starch(0, 0.05, 100);
        var cold = starch(0.95, 0.05, 45);
        var warm = starch(0.95, 0.05, 70);
        var hot = starch(0.95, 0.05, 99);
        var crowded = starch(0.03, 0.05, 99);
        for (Batch b : new Batch[]{dry, cold, warm, hot, crowded}) hold(b, STIR, 1000);
        assertEquals(0, dry.gelatinized);
        assertEquals(0, cold.gelatinized);
        assertTrue(warm.gelatinized > 0);
        assertTrue(hot.gelatinized > warm.gelatinized);
        assertTrue(hot.gelatinized > crowded.gelatinized);
        assertTrue(Structure.consistency(hot) > Structure.consistency(cold) + 0.3);
        double gel = hot.gelatinized;
        hot.temperatureC = 5;
        hold(hot, REST, 1800);
        assertEquals(gel, hot.gelatinized);
    }

    @Test
    void kneadingNeedsLiquidAndGlutenAndDevelopsMoreStructureThanRest() {
        var dry = glutenSystem(0.1);
        var rested = glutenSystem(0.77);
        var kneaded = glutenSystem(0.77);
        var dilute = glutenSystem(2);
        var noGluten = glutenSystem(0.77);
        noGluten.glutenKg = 0;
        hold(rested, REST, 480);
        for (Batch b : new Batch[]{dry, kneaded, dilute, noGluten}) hold(b, KNEAD, 480);
        assertEquals(0, dry.gluten);
        assertEquals(0, noGluten.gluten);
        assertTrue(kneaded.hydration > rested.hydration);
        assertTrue(Structure.strength(kneaded) > Structure.strength(rested) + 0.5);
        assertTrue(Structure.strength(kneaded) > Structure.strength(dilute));
        assertTrue(Structure.consistency(kneaded) > Structure.consistency(dilute));
        double before = kneaded.gluten;
        hold(kneaded, GRIND, 90);
        assertTrue(kneaded.gluten < before / 4);
    }

    @Test
    void fineParticlesAndBetterContactAccelerateHydration() {
        var fine = glutenSystem(0.77);
        var coarse = fine.copy();
        var patchy = fine.copy();
        patchy.uniformity = 0.1;
        coarse.particleSizeM = 0.01;
        for (Batch b : new Batch[]{fine, coarse, patchy}) hold(b, REST, 600);
        assertTrue(fine.hydration > coarse.hydration);
        assertTrue(fine.hydration > patchy.hydration);
    }

    @Test
    void proteinAggregationLagsUnfoldingAndDependsOnConcentration() {
        var concentrated = proteinSolution(0.12, 80);
        var dilute = proteinSolution(0.02, 80);
        hold(concentrated, REST, 120);
        hold(dilute, REST, 120);
        assertEquals(concentrated.denatured, dilute.denatured, 1e-12);
        assertTrue(concentrated.coagulated < concentrated.denatured);
        assertTrue(concentrated.coagulated > dilute.coagulated);
        assertTrue(Structure.firmness(concentrated) > Structure.firmness(dilute));
        double before = concentrated.coagulated;
        concentrated.temperatureC = 10;
        hold(concentrated, REST, 120);
        assertEquals(before, concentrated.coagulated);
    }

    @Test
    void heatStableProteinsStayInPoolAndKneadingCannotRebuildCookedGluten() {
        var b = glutenSystem(0.77);
        b.temperatureC = 100;
        double mass = b.massKg();
        hold(b, REST, 1800);
        assertEquals(b.coagulableKg, b.coagulated * b.kg(PROTEIN), 1e-10);
        assertEquals(mass, b.massKg());
        b.temperatureC = 25;
        hold(b, KNEAD, 600);
        assertEquals(0, b.gluten, 1e-10);
        double strength = Structure.strength(b);
        b.degradation = 0.8;
        assertTrue(Structure.strength(b) < strength);
    }

    @Test
    void simultaneousDenaturationAndCoagulationAreStepInvariantAtConstantTemperature() {
        var coarse = proteinSolution(0.083, 84);
        var fine = coarse.copy();
        Structure.step(coarse, REST, 0, 80);
        hold(fine, REST, 80);
        assertEquals(coarse.denatured, fine.denatured, 1e-12);
        assertEquals(coarse.coagulated, fine.coagulated, 1e-12);
    }

    @Test
    void coupledHydrationAndDevelopmentConvergeAsStepsShrink() {
        var coarse = glutenSystem(0.77);
        var medium = coarse.copy();
        var fine = coarse.copy();
        for (int j = 0; j < 48; j++) Structure.step(coarse, KNEAD, 1, 10);
        hold(medium, KNEAD, 480);
        for (int j = 0; j < 4800; j++) Structure.step(fine, KNEAD, 1, 0.1);
        double coarseError = Math.abs(coarse.gluten - fine.gluten);
        double mediumError = Math.abs(medium.gluten - fine.gluten);
        assertTrue(mediumError < coarseError);
        assertEquals(fine.gluten, coarse.gluten, 1e-3);
        assertEquals(fine.hydration, coarse.hydration, 1e-12);
    }

    @Test
    void identicalMaterialAtDifferentScalesHasTheSameResponseAtFixedTemperature() {
        var full = glutenSystem(0.77);
        full.setKg(FAT, 0.06);
        full.emulsifierKg = 0.0001;
        var portion = full.copy();
        portion.scale(0.02);
        for (Batch b : new Batch[]{full, portion}) {
            hold(b, KNEAD, 360);
            b.temperatureC = 79;
            hold(b, STIR, 180);
            hold(b, REST, 360);
        }
        assertEquals(full.gluten, portion.gluten, 1e-12);
        assertEquals(full.gelatinized, portion.gelatinized, 1e-12);
        assertEquals(full.coagulated, portion.coagulated, 1e-12);
        assertEquals(full.dispersed, portion.dispersed, 1e-12);
        assertEquals(Structure.strength(full), Structure.strength(portion), 1e-12);
    }

    @Test
    void shearDispersesOilAndMoreEmulsifierRetardsSeparation() {
        var bare = emulsion(0);
        var partial = emulsion(0.0001);
        var covered = emulsion(0.0006);
        hold(covered, REST, 300);
        assertEquals(0, covered.dispersed);
        for (Batch b : new Batch[]{bare, partial, covered}) {
            hold(b, STIR, 120);
            assertTrue(b.dispersed > 0.8);
            hold(b, REST, 1200);
            assertEquals(0.2, b.kg(FAT));
        }
        assertTrue(bare.dispersed < 0.1);
        assertTrue(covered.dispersed > 0.9);
        assertTrue(partial.dispersed > bare.dispersed && partial.dispersed < covered.dispersed);
        assertTrue(Structure.consistency(covered) > Structure.consistency(bare));
    }

    @Test
    void immobilizedFatAndAbsentWaterPreventDispersion() {
        var solid = emulsion(0.001);
        solid.fatMeltC = 35;
        var dry = emulsion(0.001);
        dry.setKg(WATER, 0);
        hold(dry, STIR, 300);
        hold(solid, STIR, 300);
        assertEquals(0, solid.dispersed);
        assertEquals(0, dry.dispersed);
        double cold = Structure.firmness(solid);
        solid.temperatureC = 45;
        assertTrue(Structure.firmness(solid) < cold);
        hold(solid, STIR, 300);
        assertTrue(solid.dispersed > 0);
    }

    @Test
    void removingWaterReleasesExcessFatAndAddingItBackRequiresShear() {
        var b = emulsion(0.0006);
        hold(b, STIR, 120);
        double initial = b.dispersed;
        b.setKg(WATER, 0.005);
        Structure.limitDispersion(b);
        double depleted = b.dispersed;
        assertTrue(depleted > 0 && depleted < initial / 2);
        b.setKg(WATER, 0.1);
        Structure.limitDispersion(b);
        assertEquals(depleted, b.dispersed);
        hold(b, STIR, 120);
        assertTrue(b.dispersed > depleted);
        b.setKg(WATER, 0);
        Structure.limitDispersion(b);
        assertEquals(0, b.dispersed);
    }

    @Test
    void gelatinizedContinuousPhaseSlowsCreaming() {
        var bare = emulsion(0);
        var thick = bare.copy();
        thick.setKg(STARCH, 0.01);
        thick.temperatureC = 98;
        hold(thick, REST, 2400);
        thick.temperatureC = bare.temperatureC;
        hold(thick, STIR, 120);
        hold(bare, STIR, 120);
        hold(thick, REST, 900);
        hold(bare, REST, 900);
        assertTrue(thick.dispersed > bare.dispersed + 0.5);
    }
}
