package org.gastronomica;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.zip.CRC32;

import static java.lang.Math.*;
import static org.gastronomica.Component.*;
import static org.junit.jupiter.api.Assertions.*;

class SpatialFoodTest {
    private static final Ingredients STOCK = Ingredients.builtIn();
    private static final Boundary SEALED = Boundary.insulated();
    private static final Boundary PAN = Boundary.contact(210, 250);
    private static final Boundary ROOM = Boundary.air(25, 10, .9, .008, 1200);
    private static final Transport DEFAULT = Transport.defaults();
    private static final Transport PASSIVE = new Transport(1e-9, 25000, 0, false);
    private static final Geometry CUT = Geometry.slab(.028, .01, 40);

    private static Mixture material(String id, double mass, double c) {
        return new Mixture().add(STOCK.get(id), mass, c);
    }

    private static SpatialFood steak() {
        return SpatialFood.uniform(material("beef", .2962064, 8).add(STOCK.get("glucose"), .0005936, 8),
                CUT, DEFAULT);
    }

    private static double center(SpatialProfile p) {
        int i = p.cells().size() / 2;
        return .5 * (p.cells().get(i).food().temperatureC() + p.cells().get(i - 1).food().temperatureC());
    }

    private static void balanced(SpatialProfile p) {
        var b = p.balance();
        double stored = 0, water = 0, mass = 0;
        for (var c : p.cells()) {
            var f = c.food();
            MixtureTest.assertBalanced(f);
            assertTrue(c.thermalDiffusivityM2PerS() > 0 && f.temperatureC() >= 0);
            assertTrue(f.kg(WATER) >= 0 && (f.temperatureC() <= 100 || f.kg(WATER) == 0));
            stored += f.heatCapacityJPerK() * f.temperatureC();
            mass += f.massKg();
            water += f.kg(WATER);
        }
        assertEquals(p.waterKg(), water, 1e-11);
        assertEquals(b.initialJ() + b.lowHeatJ() + b.highHeatJ() + b.conversionJ(),
                stored + b.vaporJ() + b.gasJ(), 1e-5);
        assertEquals(b.initialKg(), mass + b.lowEvaporationKg() + b.highEvaporationKg()
                + b.boilingKg() + b.ventedCo2Kg(), 1e-11);
    }

    @Test
    void geometryIntegratesExactVolumesAndHasNoAxisHeatSource() {
        for (var g : List.of(CUT, Geometry.sphere(.03, 21), Geometry.cylinder(.03, .12, 37))) {
            double sum = 0;
            for (int i = 0; i < g.cells(); i++) sum += g.volumeM3(i);
            assertEquals(g.volumeM3(), sum, 1e-16);
            if (g.kind() == Geometry.Kind.SLAB) continue;
            assertEquals(0, g.areaM2(0));
            var food = SpatialFood.uniform(material("carrot", sum * 1040, 20), g, DEFAULT);
            assertThrows(IllegalArgumentException.class, () -> food.advance(1, PAN, ROOM));
            var p = food.advance(60, SEALED, Boundary.contact(65, 500)).observe();
            assertTrue(p.cells().getFirst().food().temperatureC() < p.cells().getLast().food().temperatureC());
            balanced(p);
        }
    }

    @Test
    void waterFluxAdvectsUpstreamSensibleEnergyEvenAtNearZeroConductivity() {
        var hot = material("sugar", .005, 80).add(STOCK.get("water"), .01, 80);
        var cold = material("sugar", .005, 10);
        var food = SpatialFood.layers(List.of(hot, cold), Geometry.slab(.002, .01, 2),
                new Transport(1e-7, 0, 1e-12, false));
        var p = food.advance(1, SEALED, SEALED).observe();
        var receiver = p.cells().getLast().food();
        assertTrue(receiver.kg(WATER) > 0);
        assertEquals(80, p.cells().getFirst().food().temperatureC(), 1e-8);
        double incoming = receiver.kg(WATER) * WATER.cp();
        assertEquals((10 * .005 * SUGAR_CP + incoming * 80) / receiver.heatCapacityJPerK(),
                receiver.temperatureC(), 1e-8);
        assertEquals(.005, receiver.kg(SUCROSE));
        balanced(p);
    }

    private static final double SUGAR_CP = SUCROSE.cp();

    @Test
    void internalWaterLossCannotEraseOriginalLocalSolidsOrFlavourBudget() {
        var wet = material("mushroom", .01, 20);
        var dry = material("flour", .01, 20);
        var f = SpatialFood.layers(List.of(wet, dry), Geometry.slab(.002, .01, 2),
                new Transport(1e-8, 0, .35, false)).advance(1000, SEALED, SEALED);
        var p = SpatialFood.restore(f.save()).observe();
        assertTrue(p.cells().getFirst().food().massKg() < .0085);
        assertEquals(.02, p.massKg(), 1e-12);
        assertEquals(0, p.balance().boilingKg());
        balanced(p);
    }

    @Test
    void thermalEquilibriumAtBoilingPointDoesNotSpuriouslyVent() {
        for (int n : new int[]{3, 16, 41}) {
            var p = SpatialFood.uniform(material("potato", .324, 100), Geometry.slab(.03, .01, n),
                    new Transport(0, 0, 1, false)).advance(300, SEALED, SEALED).observe();
            assertEquals(100, p.meanTemperatureC(), 1e-10);
            assertEquals(0, p.balance().boilingKg());
            balanced(p);
        }
    }

    @Test
    void evaporationDrawsOnlyStoredHeatAndCanBeSuppressedByHumidity() {
        var base = SpatialFood.uniform(material("carrot", .104, 50), Geometry.slab(.01, .01, 16), PASSIVE);
        var vapor = Boundary.air(50, 0, 0, .012, 0);
        var saturated = Boundary.air(50, 0, 0, .012, 13000);
        var a = base.copy().advance(90, vapor, vapor).observe();
        var b = base.advance(90, saturated, saturated).observe();
        assertTrue(a.waterKg() < b.waterKg() && a.meanTemperatureC() < b.meanTemperatureC());
        assertEquals(50, b.meanTemperatureC(), 1e-9);
        assertEquals(0, a.balance().lowHeatJ());
        assertEquals(0, a.balance().highHeatJ());
        assertEquals(a.balance().vaporJ(), a.balance().initialJ() - a.balance().storedJ(), 1e-6);
        balanced(a);
        balanced(b);
    }

    @Test
    void knownAbsorbedFluxAndBoilingPlateauCloseAnalyticalBudget() {
        var source = new Boundary(100, 0, 0, 0, .01, 101325, 2000);
        var load = material("sugar", .030, 100).add(STOCK.get("water"), .005, 100);
        var f = SpatialFood.uniform(load, Geometry.slab(.004, .01, 2), new Transport(0, 0, .4, false));
        var p = f.advance(10, source, source).observe();
        assertEquals(100, p.meanTemperatureC(), 1e-10);
        assertEquals(400, p.balance().highHeatJ() + p.balance().lowHeatJ(), 1e-9);
        assertEquals(400 / 2256400., p.balance().boilingKg(), 1e-12);
        balanced(p);
        var dry = f.advance(300, source, source).observe();
        assertEquals(0, dry.waterKg());
        assertEquals(100 + (40 * 310 - .005 * 2256400) / (.03 * SUGAR_CP), dry.meanTemperatureC(), 1e-7);
        balanced(dry);
    }

    @Test
    void heatedDryMatrixRadiatesAndCoolsWithSignReversal() {
        var f = SpatialFood.uniform(material("sugar", .02, 40), Geometry.slab(.002, .01, 4), PASSIVE);
        var warm = Boundary.air(120, 0, .9, 0, 0);
        var cold = Boundary.air(5, 0, .9, 0, 0);
        var p = f.advance(1, warm, warm).observe();
        assertTrue(p.meanTemperatureC() > 40);
        assertEquals(p.balance().lowHeatJ(), p.balance().highHeatJ(), 1e-10);
        var end = f.advance(500, cold, cold).observe();
        assertTrue(end.meanTemperatureC() < 40 && end.balance().lowHeatJ() < 0);
        balanced(end);
    }

    @Test
    void swappingBoundariesReflectsTheTemperatureAndMoistureFields() {
        var a = steak().advance(300, PAN, ROOM).observe();
        var b = steak().advance(300, ROOM, PAN).observe();
        for (int i = 0; i < CUT.cells(); i++) {
            var x = a.cells().get(i).food();
            var y = b.cells().get(CUT.cells() - i - 1).food();
            assertEquals(x.temperatureC(), y.temperatureC(), 1e-7);
            assertEquals(x.kg(WATER), y.kg(WATER), 1e-11);
            assertEquals(x.kg(MAILLARD), y.kg(MAILLARD), 1e-12);
        }
        balanced(a);
        balanced(b);
    }

    @Test
    void turnPreservesFirstFaceHistoryAndCoreHeatsDuringNetCooling() {
        var steak = steak().advance(180, PAN, ROOM);
        var first = steak.observe().cells().getFirst().food();
        assertTrue(first.kg(MAILLARD) > 0);
        var unturned = steak.copy().advance(180, PAN, ROOM).observe();
        var turned = steak.advance(180, ROOM, PAN).observe();
        assertTrue(turned.cells().getLast().food().temperatureC() > unturned.cells().getLast().food().temperatureC());
        assertTrue(turned.cells().getLast().food().kg(MAILLARD) > 0);
        assertTrue(turned.cells().getFirst().food().kg(MAILLARD) >= first.kg(MAILLARD));
        assertTrue(turned.cells().getLast().food().texture().denatured() >
                turned.cells().get(20).food().texture().denatured());
        var rested = steak.advance(180, ROOM, ROOM).observe();
        assertTrue(center(rested) > center(turned));
        assertTrue(rested.balance().storedJ() < turned.balance().storedJ());
        assertEquals(turned.cells().getFirst().food().kg(FAT), rested.cells().getFirst().food().kg(FAT));
        balanced(rested);
    }

    @Test
    void spatialProjectionPreservesProofAndLocalReactionsButDoesNotRunTheBulkBoundary() {
        var m = material("flour", .5, 25).add(STOCK.get("water"), .325, 25).add(STOCK.get("yeast"), .005, 25);
        m.advance(480, Environment.insulated(), Action.KNEAD, .9).rest(2700);
        byte[] original = m.save();
        var f = SpatialFood.uniform(m, Geometry.slab(.04, .0466, 32), DEFAULT);
        assertEquals(m.observe().massKg(), f.observe().massKg(), 1e-12);
        var oven = Boundary.air(205, 18, .9, .015, 1200);
        var p = f.advance(1800, oven, oven).observe();
        var outer = p.cells().getFirst().food();
        var core = p.cells().get(16).food();
        assertTrue(outer.temperatureC() > 100 && core.temperatureC() < 100);
        assertTrue(core.moisture() > outer.moisture());
        assertTrue(outer.sensory().browning() > core.sensory().browning());
        assertTrue(outer.texture().gelatinized() != core.texture().gelatinized());
        assertTrue(p.balance().ventedCo2Kg() > 0 && p.balance().gasJ() > 0);
        assertTrue(core.ledger().generatedCo2Kg() > m.observe().ledger().generatedCo2Kg() / 32);
        assertArrayEquals(original, m.save());
        for (var c : p.cells()) assertEquals(c.food().temperatureC(), c.food().surfaceC());
        balanced(p);
    }

    @Test
    void checkpointBranchesReturnIdenticalBytesEvenAcrossTurnAndRest() throws Exception {
        var f = steak().advance(180, PAN, ROOM);
        byte[] bytes = f.save();
        var snapshot = f.observe();
        assertThrows(UnsupportedOperationException.class, () -> snapshot.cells().clear());
        byte[] expected = f.advance(180, ROOM, PAN).advance(60, ROOM, ROOM).save();
        assertEquals(snapshot, SpatialFood.restore(bytes).observe());
        try (var pool = Executors.newFixedThreadPool(4)) {
            var jobs = java.util.stream.IntStream.range(0, 8).mapToObj(i -> pool.submit(() ->
                    SpatialFood.restore(bytes).advance(180, ROOM, PAN).advance(60, ROOM, ROOM).save())).toList();
            for (var job : jobs) assertArrayEquals(expected, job.get());
        }
    }

    @Test
    void malformedFramesAndInvalidRequestsAreRejectedAtomically() {
        assertThrows(IllegalArgumentException.class, () -> Geometry.sphere(.1, 513));
        assertThrows(IllegalArgumentException.class, () -> Geometry.slab(.001, 0, 10));
        assertThrows(IllegalArgumentException.class, () -> Boundary.air(200, 40, 2, .1, 100));
        assertThrows(IllegalArgumentException.class, () -> new Transport(-1, 0, 1, true));
        assertThrows(IllegalArgumentException.class, () -> SpatialFood.uniform(material("water", .2, 20), CUT, PASSIVE));
        assertThrows(IllegalArgumentException.class, () -> SpatialFood.uniform(material("beef", .2, -5), CUT, PASSIVE));
        var f = steak();
        byte[] prior = f.save();
        assertThrows(IllegalArgumentException.class, () -> f.advance(Double.NaN, PAN, ROOM));
        assertThrows(IllegalArgumentException.class, () -> f.advance(600, PAN, PAN));
        assertArrayEquals(prior, f.save());
        assertThrows(IllegalArgumentException.class, () -> SpatialFood.restore(new byte[5]));
        prior[8] ^= 1;
        assertThrows(IllegalArgumentException.class, () -> SpatialFood.restore(prior));
        byte[] other = f.save();
        other[7] = 2;
        var crc = new CRC32();
        crc.update(other, 0, other.length - 4);
        java.nio.ByteBuffer.wrap(other).putInt(other.length - 4, (int) crc.getValue());
        assertThrows(IllegalArgumentException.class, () -> SpatialFood.restore(other));
    }

    @Test
    void stressTestPairedExtremesAndNonlinearDrying() {
        var r = new Random(3791);
        for (int i = 0; i < 60; i++) {
            var g = Geometry.slab(r.nextDouble(.002, .05), .01, r.nextInt(2, 48));
            var m = new Mixture(new Parameters(r.nextDouble(.1, 10), 1, 1, .06))
                    .add(STOCK.get(i % 2 == 0 ? "potato" : "beef"), 1050 * g.volumeM3(), r.nextDouble(1, 98));
            var a = Boundary.air(r.nextDouble(10, 280), r.nextDouble(1, 350), r.nextDouble(), .01, 500);
            var p = SpatialFood.uniform(m, g, DEFAULT).advance(500, a, ROOM).observe();
            balanced(p);
            assertTrue(p.cells().stream().allMatch(c -> c.food().temperatureC() <= max(100, a.airC()) + 1e-6));
        }
    }
}
