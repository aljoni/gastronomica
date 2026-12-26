package org.gastronomica;

import java.util.List;
import org.junit.jupiter.api.Test;

import static org.gastronomica.Component.*;
import static org.junit.jupiter.api.Assertions.*;

/** Numerical identities and qualitative relationships only. No validation of frying outcomes. */
class MaterialStateTest {
    private static final Ingredients CATALOG = Ingredients.builtIn();

    private static MaterialState network(Batch b) {
        return MaterialState.from(b.observe(List.of()), b.kg(WATER), .98, 0, .075, .015);
    }

    @Test
    void percolationSolvesNonzeroBranchAndStaysContinuous() {
        assertEquals(0, MaterialState.connected(.99));
        assertEquals(0, MaterialState.connected(1));
        // Closed-form positive root: for mean degree 2 ln(2), g=1/2.
        assertEquals(.5, MaterialState.connected(2 * Math.log(2)), 2e-15);
        double last = 0;
        for (double z : new double[]{1 + 1e-9, 1.0001, 1.01, 1.1, 2, 5, 12, 100, 1e6}) {
            double g = MaterialState.connected(z);
            assertTrue(g > last || g == 1);
            assertTrue(g <= 1);
            assertEquals(-Math.expm1(-z * g), g, 1e-14);
            last = g;
        }
        assertEquals(2e-7, MaterialState.connected(1.0000001), 4e-14);
    }

    @Test
    void denaturationAloneDoesNotGiveGelAndDilutionBreaksConnectivity() {
        var b = new Batch();
        b.setKg(PROTEIN, .15);
        b.setKg(WATER, .85);
        b.denatured = 1;
        var unfolded = network(b);
        assertEquals(0, unfolded.gel());
        b.coagulated = 1;
        var set = network(b);
        assertTrue(set.gel() > set.stiffness() && set.stiffness() > 0);
        assertTrue(set.mobility() < unfolded.mobility());
        b.setKg(WATER, 2);
        var diluted = network(b);
        assertEquals(0, diluted.gel());
        assertTrue(diluted.mobility() > set.mobility());
        // Developed gluten and fully aggregated protein overlap completely.
        b.hydration = b.gluten = 1;
        b.glutenKg = .15;
        assertEquals(diluted, network(b));
    }

    @Test
    void starchCanFormNetworkWithoutProteinAndOilDoesNotMakeAqueousGel() {
        var b = new Batch();
        b.setKg(STARCH, .04);
        b.setKg(WATER, .96);
        assertEquals(0, network(b).gel());
        b.gelatinized = 1;
        assertTrue(network(b).gel() > 0);
        var oil = new Batch();
        oil.setKg(FAT, .05);
        oil.temperatureC = 220;
        assertEquals(0, network(oil).gel());
        assertEquals(0, network(oil).mobility());
        assertEquals(0, MaterialState.advance(0, oil, 3600, 0));
    }

    @Test
    void yolkSetsIsothermallyInAClosedCellWithoutLosingWaterOrFat() {
        var grid = Geometry.slab(.015, .0012, 12);
        var yolk = CATALOG.get("yolk");
        var mix = new Mixture().add(yolk, grid.volumeM3() * yolk.densityKgM3(), 75);
        var sample = PorousFood.uniform(mix, grid, Transport.defaults(), MoistureMaterial.defaults());
        var cold = sample.observe().cells().getFirst();
        var isolated = Boundary.insulated();
        var hot = sample.advance(300, isolated, isolated).observe().cells().getFirst();
        assertEquals(cold.food().kg(WATER), hot.food().kg(WATER), 1e-14);
        assertEquals(cold.food().kg(FAT), hot.food().kg(FAT), 1e-14);
        assertEquals(cold.food().temperatureC(), hot.food().temperatureC(), 1e-8);
        assertTrue(hot.structure().gel() > cold.structure().gel());
        assertTrue(hot.structure().mobility() < cold.structure().mobility());
        assertTrue(hot.structure().stiffness() > cold.structure().stiffness());
        assertTrue(hot.structure().decomposition() < 1e-8);
    }

    @Test
    void inductionRatePeakMatchesTheCalibrationRamp() {
        // Isolated rate-law unit test only. The oven/food solver never exceeds 280 °C.
        var b = new Batch();
        b.setKg(PROTEIN, 1);
        double peakC = 0, fastest = 0, previous = 0;
        for (int i = 0; i <= 3600; i++) {
            b.temperatureC = 50 + .1 * i;
            double next = MaterialState.advance(previous, b, .3, 0);
            if (next - previous > fastest) {
                fastest = next - previous;
                peakC = b.temperatureC;
            }
            previous = next;
        }
        assertEquals(320, peakC, .2);
    }

    @Test
    void integratedExposureIsBoundedIrreversibleAndIndependentOfBatchScale() {
        var b = new Batch();
        b.setKg(PROTEIN, .012);
        b.temperatureC = 250;
        double dry = MaterialState.advance(0, b, 3600, 0);
        double moist = MaterialState.advance(0, b, 3600, .5);
        assertTrue(dry > moist && moist > 0 && dry < 1);
        assertEquals(1 - dry, (1 - moist) * (1 - moist), 1e-14);
        assertEquals(dry, MaterialState.advance(dry, b, 3600, 1));
        b.scale(.001);
        double split = 0;
        for (int i = 0; i < 3600; i++) split = MaterialState.advance(split, b, 1, 0);
        assertEquals(dry, split, 1e-13);
        b.temperatureC = 280;
        assertEquals(1, MaterialState.advance(dry, b, 1e9, 0));
    }

    @Test
    void hotDryLayerCarriesDistinctCheckpointedDamageAndBrownPools() {
        var grid = Geometry.slab(.002, .0045, 12);
        var raw = new Mixture().add(CATALOG.get("egg_white"), .00936, 12);
        var material = MoistureMaterial.defaults();
        var pan = Boundary.contact(260, 250);
        var air = Boundary.air(25, 10, .9, .008, 1200);
        var hot = PorousFood.uniform(raw, grid, Transport.defaults(), material).advance(900, pan, air);
        var profile = hot.observe();
        var bottom = profile.cells().getFirst();
        var state = bottom.structure();
        assertEquals(bottom.food().kg(MAILLARD), state.maillardKg());
        assertEquals(bottom.food().kg(CARAMEL), state.caramelKg());
        assertTrue(state.maillardKg() > 0);
        assertTrue(state.decomposition() > 0);
        assertTrue(state.crust() > 0 && state.mobility() < .01);
        assertEquals(0, profile.balance().residualKg(), 1e-11);
        assertEquals(0, profile.balance().residualJ(), 1e-6);
        var restored = PorousFood.restore(hot.save());
        assertEquals(state, restored.observe().cells().getFirst().structure());
        var warm = hot.advance(60, air, air).observe();
        assertEquals(warm, restored.advance(60, air, air).observe());
        assertTrue(warm.cells().getFirst().structure().decomposition() >= state.decomposition());
        var passive = new Transport(1e-9, 25000, 0, false);
        var inert = PorousFood.uniform(raw, grid, passive, material).advance(900, pan, air);
        assertEquals(0, inert.observe().cells().getFirst().structure().decomposition());
    }

    @Test
    void invalidEvidenceAndImpossibleWeightsAreRejected() {
        var fluid = new Mixture().add(CATALOG.get("water"), 1, 20).observe();
        assertThrows(IllegalArgumentException.class, () -> MaterialState.from(fluid, 2, 1, 0, .075, .015));
        assertThrows(IllegalArgumentException.class, () -> MaterialState.from(fluid, 1, 1, Double.NaN, .075, .015));
        assertThrows(IllegalArgumentException.class, () -> MaterialState.from(fluid, 1, 1, 0, 0, .015));
        assertThrows(IllegalArgumentException.class, () -> new MaterialState(0, 0, 0, 0, 0, -1, 0));
    }
}
