package org.gastronomica;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import java.util.zip.CRC32;

import static org.gastronomica.Component.*;
import static org.junit.jupiter.api.Assertions.*;

/** API, state and qualitative integration regressions. No experimental accuracy claims. */
class PorousFoodTest {
    private static final Ingredients STOCK = Ingredients.builtIn();
    private static final Geometry SLAB = Geometry.slab(.020, .01, 16);
    private static final Boundary CLOSED = Boundary.insulated();
    private static final Boundary ROOM = Boundary.air(25, 10, .9, .008, 1200);
    private static final Boundary PAN = Boundary.contact(210, 250);
    private static final Transport ACTIVE = Transport.defaults();
    private static final Transport PASSIVE = new Transport(1e-9, 25000, 0, false);
    private static final MoistureMaterial DEFAULT = MoistureMaterial.defaults();

    private static Mixture load(String id, double kg, double c) {
        return new Mixture().add(STOCK.get(id), kg, c);
    }

    private static PorousFood sample() {
        var mixture = load("chicken", .208, 8).add(STOCK.get("glucose"), .001, 8);
        return PorousFood.uniform(mixture, SLAB, ACTIVE, MoistureMaterial.muscle());
    }

    @Test
    void partialMaterialFilesOverrideOnlyNamedParameters(@TempDir Path dir) throws IOException {
        var path = dir.resolve("matrix.properties");
        Files.writeString(path, "\n# Custom permeability in m²\npermeabilityM2 = 4.2e-17 # test\n");
        assertEquals(DEFAULT.withPermeability(4.2e-17), MoistureMaterial.read(path));
        Files.writeString(path, """
                proteinSites=.11
                fibreSites=.12
                starchSites=.13
                gelSites=.15
                affinity=7
                matrixSolubility=.03
                gasConnectivity=.5
                permeabilityM2=8e-18
                modulusPa=41000
                wetCapacity=.74
                capacityDrop=.27
                midpointC=61
                slopePerK=.2
                """);
        var expected = new MoistureMaterial(.11, .12, .13, .15, 7, .03, .5, 8e-18, 41000, .74, .27, 61, .2);
        assertEquals(expected, MoistureMaterial.read(path));
        var frame = PorousFood.uniform(load("potato", .216, 20), SLAB, ACTIVE, expected).save();
        Files.writeString(path, "gasConnectivity=0");
        for (var c : PorousFood.restore(frame).observe().cells()) assertEquals(expected, c.material());
    }

    @Test
    void malformedOrUnphysicalMaterialFilesFail(@TempDir Path dir) throws IOException {
        var path = dir.resolve("invalid.properties");
        assertThrows(IOException.class, () -> MoistureMaterial.read(path));
        for (String input : List.of("foo=0", "midpointC 50", "modulusPa=20=30", "gelSites=",
                "affinity=8\n affinity = 8", "affinity=unknown", "proteinSites=-1", "gasConnectivity=1.1",
                "permeabilityM2=NaN", "matrixSolubility=0", "modulusPa=Infinity", "slopePerK=-.1",
                "wetCapacity=.6\ncapacityDrop=.61")) {
            Files.writeString(path, input);
            assertThrows(IllegalArgumentException.class, () -> MoistureMaterial.read(path), input);
        }
        assertThrows(IllegalArgumentException.class, () -> DEFAULT.withPermeability(-1e-18));
    }

    @Test
    void projectionCopiesHistoryAndRequiresFreshSpatialStateAndValidLoads() {
        var m = load("potato", .216, 20).rest(15);
        var initial = SpatialFood.uniform(m, SLAB, ACTIVE);
        var f = PorousFood.from(initial, DEFAULT);
        var snapshot = f.observe();
        assertEquals(0, snapshot.seconds());
        assertEquals(15, snapshot.cells().getFirst().food().seconds());
        assertEquals(m.parameters(), f.parameters());
        assertEquals(SLAB, f.geometry());
        assertEquals(ACTIVE, f.transport());
        initial.advance(1, ROOM, ROOM);
        m.drain(.01);
        assertEquals(snapshot, f.observe());
        assertThrows(IllegalArgumentException.class, () -> PorousFood.from(initial, DEFAULT));
        for (var invalid : List.of(load("water", .2, 20), load("chicken", .2, -8), load("sugar", .2, 300))) {
            assertThrows(IllegalArgumentException.class, () -> PorousFood.uniform(invalid, SLAB, ACTIVE, DEFAULT));
        }
        assertThrows(IllegalArgumentException.class, () -> PorousFood.layers(
                List.of(m, m), Geometry.slab(.02, .02, 2), ACTIVE, List.of(DEFAULT)));
    }

    @Test
    void invalidDurationsAndRadialCentreExchangeDoNotMutateState() {
        var food = PorousFood.uniform(load("potato", .035, 20), Geometry.sphere(.02, 8), PASSIVE, DEFAULT);
        byte[] start = food.save();
        assertSame(food, food.advance(0, CLOSED, ROOM));
        for (double t : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY, 1e10}) {
            assertThrows(IllegalArgumentException.class, () -> food.advance(t, CLOSED, ROOM));
        }
        assertThrows(IllegalArgumentException.class, () -> food.advance(1, ROOM, ROOM));
        assertThrows(IllegalArgumentException.class, () -> food.advance(1, CLOSED, ROOM, true, false));
        assertArrayEquals(start, food.save());
    }

    @Test
    void laterFailureRollsBackPreviouslySolvedSubstepsAndPeakHistory() {
        var f = sample().advance(30, ROOM, ROOM);
        byte[] before = f.save();
        var expected = f.copy().advance(1, PAN, CLOSED);
        assertTrue(expected.observe().meanC() > f.observe().meanC());
        // Initial substeps succeed. Continuing to heat a wet, unvented sample exceeds the pressure domain.
        assertThrows(IllegalArgumentException.class, () -> f.advance(600, PAN, CLOSED));
        assertArrayEquals(before, f.save());
        assertArrayEquals(expected.save(), f.advance(1, PAN, CLOSED).save());
    }

    @Test
    void independentCopiesAndConcurrentRestoresFollowTheSameHistoryExactly() throws Exception {
        var f = sample().advance(160, PAN, ROOM, true, false).advance(40, ROOM, ROOM);
        byte[] checkpoint = f.save();
        var snapshot = f.observe();
        var surface = snapshot.cells().getFirst();
        assertTrue(surface.peakC() > surface.food().temperatureC());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.cells().clear());
        var restored = PorousFood.restore(checkpoint);
        assertEquals(snapshot, restored.observe());
        assertArrayEquals(checkpoint, restored.save());
        var turned = f.copy().advance(120, ROOM, PAN, false, true);
        assertArrayEquals(checkpoint, f.save());
        assertNotEquals(snapshot, turned.observe());
        assertEquals(snapshot, f.observe());
        byte[] expected = turned.save();
        try (var pool = Executors.newFixedThreadPool(3)) {
            var jobs = IntStream.range(0, 6).mapToObj(i -> pool.submit(() ->
                    PorousFood.restore(checkpoint).advance(120, ROOM, PAN, false, true).save())).toList();
            for (var job : jobs) assertArrayEquals(expected, job.get());
        }
        assertArrayEquals(expected, f.advance(120, ROOM, PAN, false, true).save());
        assertEquals(snapshot, restored.observe());
    }

    private static byte[] reframe(byte[] bytes) {
        var crc = new CRC32();
        crc.update(bytes, 0, bytes.length - 4);
        ByteBuffer.wrap(bytes).putInt(bytes.length - 4, (int) crc.getValue());
        return bytes;
    }

    @Test
    void decoderRejectsDamagedUnknownOrInconsistentFrames() {
        byte[] valid = sample().save();
        assertEquals("GMST", new String(valid, 0, 4, java.nio.charset.StandardCharsets.US_ASCII));
        assertThrows(IllegalArgumentException.class, () -> PorousFood.restore(null));
        assertThrows(IllegalArgumentException.class, () -> PorousFood.restore(new byte[3]));
        var corrupt = valid.clone();
        corrupt[corrupt.length / 2] ^= 1;
        assertThrows(IllegalArgumentException.class, () -> PorousFood.restore(corrupt));
        var future = valid.clone();
        ByteBuffer.wrap(future).putInt(4, Integer.MAX_VALUE);
        assertThrows(IllegalArgumentException.class, () -> PorousFood.restore(reframe(future)));
        for (int length : List.of(valid.length - 5, valid.length + 1)) {
            var badLength = reframe(Arrays.copyOf(valid, length));
            assertThrows(IllegalArgumentException.class, () -> PorousFood.restore(badLength));
        }
        var other = SpatialFood.uniform(load("mushroom", .2, 20), SLAB, ACTIVE).save();
        assertThrows(IllegalArgumentException.class, () -> PorousFood.restore(other));
        assertThrows(IllegalArgumentException.class, () -> SpatialFood.restore(valid));
    }

    @Test
    void lowActivityWaterAboveOneHundredDegreesSurvivesCheckpointAndCooling() {
        var syrup = load("sugar", .030, 40).add(STOCK.get("water"), .001, 40);
        var f = PorousFood.uniform(syrup, Geometry.slab(.004, .01, 4), PASSIVE, DEFAULT);
        var hot = Boundary.contact(125, 100);
        var p = f.advance(400, hot, hot).observe();
        for (var c : p.cells()) {
            assertTrue(c.food().temperatureC() > 100 && c.food().kg(WATER) > 0);
            assertTrue(c.pressurePa() > 0 && c.pressurePa() < 101325);
        }
        assertEquals(.001, p.waterKg(), 1e-12);
        var copy = PorousFood.restore(f.save());
        assertEquals(p, copy.observe());
        var cold = Boundary.contact(20, 200);
        assertArrayEquals(f.advance(200, cold, cold).save(), copy.advance(200, cold, cold).save());
        assertTrue(copy.observe().meanC() < 100);
    }

    @Test
    void rapidDryingAndAnInitiallyDryMatrixKeepFiniteNonnegativeWaterPools() {
        var oven = Boundary.air(250, 100, .99, .04, 150);
        for (String id : List.of("carrot", "flour", "sugar")) {
            var mixture = new Mixture(new Parameters(10, 1, 1, .06)).add(STOCK.get(id), .03, 15);
            var f = PorousFood.uniform(mixture, Geometry.slab(.003, .01, 16), ACTIVE, DEFAULT);
            var p = f.advance(900, oven, oven).observe();
            assertTrue(p.meanC() > 170 && p.meanC() <= oven.airC() + 1e-6);
            assertTrue(p.cells().getFirst().food().sensory().degradation() > 0);
            for (var c : p.cells()) {
                assertTrue(c.activity() >= 0 && c.activity() <= 1);
                assertTrue(c.mobileKg() >= 0 && c.associatedKg() >= 0);
                assertTrue(c.excessKg() >= 0 && c.excessKg() <= c.mobileKg());
                assertEquals(c.food().kg(WATER), c.mobileKg() + c.associatedKg(), 1e-14);
                assertTrue(c.porosity() >= 0 && c.porosity() <= 1);
            }
            assertEquals(p, PorousFood.restore(f.save()).observe());
        }
    }

    @Test
    void gelatinizationChangesLocalSiteLoadingOnlyWhenTransformationsAreEnabled() {
        var m = load("potato", .216, 20);
        var heat = Boundary.contact(95, 800);
        var on = PorousFood.uniform(m, SLAB, ACTIVE, DEFAULT).advance(180, heat, CLOSED).observe();
        var off = PorousFood.uniform(m, SLAB, PASSIVE, DEFAULT).advance(180, heat, CLOSED).observe();
        var edge = on.cells().getFirst();
        var other = on.cells().getLast();
        assertTrue(edge.food().texture().gelatinized() > other.food().texture().gelatinized());
        assertTrue(edge.associatedKg() > off.cells().getFirst().associatedKg());
        assertEquals(0, off.cells().getFirst().food().texture().gelatinized());
        assertEquals(0, off.cells().getFirst().food().texture().denatured());
    }

    @Test
    void searingChangesSurfaceCompositionWhileInteriorRemainsCoolerAndWetter() {
        var p = sample().advance(300, PAN, ROOM).observe();
        var edge = p.cells().getFirst().food();
        var core = p.cells().get(SLAB.cells() / 2).food();
        assertTrue(edge.temperatureC() > core.temperatureC());
        assertTrue(edge.moisture() < core.moisture());
        assertTrue(edge.texture().denatured() > core.texture().denatured());
        assertTrue(edge.texture().coagulated() > core.texture().coagulated());
        assertTrue(edge.kg(MAILLARD) > core.kg(MAILLARD));
        assertTrue(edge.kg(GLUCOSE) < core.kg(GLUCOSE));
        assertEquals(edge.temperatureC(), edge.surfaceC());
    }

    @Test
    void projectionRetainsMixingHistoryAndFermentationContinuesInLocalCells() {
        var m = load("flour", .15, 25).add(STOCK.get("water"), .09, 25)
                .add(STOCK.get("yeast"), .0045, 25).add(STOCK.get("glucose"), .004, 25)
                .advance(90, Environment.insulated(), Action.KNEAD, .8);
        var f = PorousFood.uniform(m, SLAB, ACTIVE, DEFAULT);
        var initial = f.observe().cells().getFirst().food();
        assertEquals(m.observe().texture().gluten(), initial.texture().gluten());
        var p = f.advance(1200, CLOSED, CLOSED).observe();
        var local = p.cells().getFirst().food();
        assertTrue(local.ledger().generatedCo2Kg() > initial.ledger().generatedCo2Kg());
        assertTrue(local.kg(ETHANOL) > initial.kg(ETHANOL));
        assertTrue(p.balance().ventedCo2Kg() > 0);
        assertEquals(p, PorousFood.restore(f.save()).observe());
    }
}
