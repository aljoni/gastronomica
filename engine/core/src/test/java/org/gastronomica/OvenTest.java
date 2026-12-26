package org.gastronomica;

import java.nio.ByteBuffer;
import java.util.zip.CRC32;
import org.junit.jupiter.api.Test;

import static org.gastronomica.Component.*;
import static org.junit.jupiter.api.Assertions.*;

/** Numerical and qualitative verification of the enclosure and evolving porous slab. */
class OvenTest {
    private static final Oven HOT = Oven.at(210);
    private static final MoistureMaterial MATERIAL = MoistureMaterial.defaults();

    private static PorousFood sample(int cells) {
        return WheatDough.slab(WheatDough.proofed(.300, .65, 26, 3600), .045, cells);
    }

    private static void balance(MoistureProfile p) {
        var b = p.balance();
        assertEquals(0, b.residualJ(), 1e-5);
        assertEquals(0, b.residualKg(), 1e-11);
        assertEquals(b.initialKg() + b.condensedKg(),
                p.massKg() + b.evaporatedKg() + b.ventedCo2Kg(), 1e-11);
        assertEquals(b.initialJ() + b.lowHeatJ() + b.highHeatJ() + b.conversionJ(),
                b.storedJ() + b.vaporJ() + b.gasJ(), 1e-5);
    }

    @Test void independentClocksMultipleLoadsAndRemoval() {
        var stove = Oven.at(22).advance(90).withTemperature(210).advance(15);
        var a = sample(12);
        var b = a.copy();
        var direct = b.copy().advance(120, HOT.tray(), HOT.exposed());
        var before = a.save();
        assertThrows(IllegalArgumentException.class, () -> stove.advance(60, a, a));
        assertArrayEquals(before, a.save());
        var next = stove.advance(120, a, b);
        assertEquals(225, next.seconds());
        assertEquals(105, stove.seconds());
        assertArrayEquals(direct.save(), a.save());
        assertArrayEquals(a.save(), b.save());
        double prior = a.traffic(false).heatJ();
        next = next.advance(60, a);
        assertEquals(285, next.seconds());
        assertEquals(180, a.observe().seconds());
        assertTrue(a.traffic(false).heatJ() > prior);
        assertEquals(120, b.observe().seconds());
        assertEquals(345, next.advance(60).seconds());
        Oven.cool(22, 60, b);
        assertEquals(180, b.observe().seconds());
        assertTrue(b.traffic(false).heatJ() < prior);
        balance(a.observe());
        balance(b.observe());
    }

    @Test void independentWallAirAndTrayFilms() {
        var wall = new Oven(0, 26, 210, 26, 0, .9, 0, 0, 0);
        var a = sample(16);
        var p = a.observe();
        var surface = ThermalProbe.surface(p, true, wall.exposed());
        double stefan = .9 * 5.670374419e-8 * (Math.pow(483.15, 4) - Math.pow(299.15, 4));
        double r = .5 * .045 / (16 * p.cells().getLast().conductivityWPerMK());
        double expected = stefan / (1 + r * stefan / (210 - 26));
        assertEquals(expected, surface.inwardWPerM2(), 1e-9);
        var b = a.copy();
        wall.advance(1, a);
        new Oven(0, 210, 26, 26, 12, 0, 0, 0, 0).advance(1, b);
        for (var body : new PorousFood[]{a, b}) {
            assertTrue(body.traffic(true).heatJ() > 0);
            assertEquals(0, body.traffic(false).heatJ());
            assertEquals(0, body.observe().balance().evaporatedKg());
            balance(body.observe());
        }
    }

    @Test void humidFilmCanReverseVapourFlux() {
        var dry = sample(12);
        var wet = dry.copy();
        new Oven(0, 100, 100, 100, 12, .9, .012, 0, 35).advance(5, dry);
        new Oven(0, 100, 100, 100, 12, .9, .012, 20000, 35).advance(5, wet);
        assertTrue(wet.observe().balance().condensedKg() > 0);
        assertTrue(dry.observe().balance().evaporatedKg() > 0);
        assertTrue(wet.observe().meanC() > dry.observe().meanC());
        balance(dry.observe());
        balance(wet.observe());
    }

    @Test void passiveClosedHeatingMatchesIdealGasAndExsolutionVolume() {
        var mix = WheatDough.proofed(.300, .65, 26, 3600);
        var body = PorousFood.uniform(mix, Geometry.slab(.02, mix.observe().volumeM3() / .02, 12),
                new Transport(0, 0, 0, false), MATERIAL).aerate();
        var initial = body.observe();
        var plate = Boundary.contact(46, 80);
        body.advance(180, plate, plate);
        var heated = body.observe();
        assertEquals(initial.massKg(), heated.massKg(), 1e-14);
        assertTrue(heated.geometry().volumeM3() > initial.geometry().volumeM3());
        assertEquals(0, body.setFraction(0));
        assertEquals(0, heated.balance().ventedCo2Kg());
        assertEquals(gasVolume(heated) - gasVolume(initial),
                heated.geometry().volumeM3() - initial.geometry().volumeM3(), 1e-15);
        balance(heated);
    }

    private static double gasVolume(MoistureProfile p) {
        return p.cells().stream().mapToDouble(cell -> cell.food().bubbleCo2Kg() / .04401
                * 8.314462618 * (273.15 + cell.food().temperatureC()) / 101325).sum();
    }

    @Test void aerationRequiresNoFoodIdentity() {
        var catalogue = Ingredients.builtIn();
        var flour = catalogue.get("flour");
        var other = new Ingredient("polymer", flour.fractions(), flour.glutenFraction(),
                flour.yeastFraction(), flour.emulsifierFraction(), flour.ph(), flour.bufferCapacity(),
                flour.particleSizeM(), flour.densityKgM3(), flour.umami(), flour.fatMeltC(),
                flour.coagulableFraction(), flour.denaturationC());
        double f = .300 / (1.03 + .65);
        var m = new Mixture().add(other, f, 26).add(catalogue.get("water"), .65 * f, 26)
                .add(catalogue.get("salt"), .02 * f, 26).add(catalogue.get("yeast"), .01 * f, 26)
                .advance(480, Environment.insulated(), Action.KNEAD, 1).rest(3600);
        var generic = PorousFood.uniform(m, Geometry.slab(.045, m.observe().volumeM3() / .045, 16),
                Transport.defaults(), MATERIAL).aerate();
        var reference = sample(16);
        HOT.advance(600, generic, reference);
        assertTrue(generic.geometry().lengthM() > generic.referenceGeometry().lengthM());
        assertArrayEquals(reference.save(), generic.save());
    }

    @Test void projectionRetainsPreparedInventoryAndProofChangesGasContent() {
        var a = WheatDough.proofed(.300, .65, 26, 0).observe();
        var mix = WheatDough.proofed(.300, .65, 26, 3600);
        var b = mix.observe();
        assertTrue(a.bubbleCo2Kg() < b.bubbleCo2Kg());
        assertTrue(a.volumeM3() < b.volumeM3());
        assertTrue(b.massKg() < .300);
        var p = WheatDough.slab(mix, .045, 24).observe();
        assertEquals(b.volumeM3(), p.geometry().volumeM3(), 1e-17);
        for (Component c : Component.values())
            assertEquals(b.kg(c), p.cells().stream().mapToDouble(cell -> cell.food().kg(c)).sum(), 1e-15);
    }

    @Test void networkLocksExpandedSlabDuringCoolingWithoutFreezingThermalState() {
        var a = sample(24);
        double initial = a.geometry().volumeM3();
        HOT.advance(2100, a);
        var warm = a.observe();
        var top = warm.cells().getLast();
        var center = warm.cells().get(12);
        assertTrue(top.food().temperatureC() > center.food().temperatureC());
        assertTrue(top.food().moisture() < center.food().moisture());
        assertTrue(top.structure().crust() > center.structure().crust());
        assertTrue(top.food().kg(MAILLARD) > center.food().kg(MAILLARD));
        assertTrue(warm.balance().internalVaporKg() > 0);
        assertTrue(warm.geometry().volumeM3() > initial);
        double set = a.setFraction(12);
        assertTrue(set > .9);
        Oven.cool(22, 1200, a);
        var cool = a.observe();
        assertTrue(cool.meanC() < warm.meanC());
        assertTrue(gasVolume(cool) < gasVolume(warm));
        assertTrue(a.setFraction(12) >= set);
        assertTrue(Math.abs(cool.geometry().volumeM3() - warm.geometry().volumeM3())
                < Math.abs(gasVolume(cool) - gasVolume(warm)));
        balance(warm);
        balance(cool);
    }

    @Test void adaptiveLayerHistoryReplaysAndRefusesDowngrade() {
        var a = sample(24);
        var b = PorousFood.restore(a.save());
        assertTrue(b.aerated());
        assertEquals(a.observe(), b.observe());
        HOT.advance(900, a, b);
        var c = PorousFood.restore(b.save());
        assertEquals(4, ByteBuffer.wrap(a.save()).getInt(4));
        assertThrows(IllegalStateException.class, c::legacyFixedFrame);
        assertThrows(IllegalStateException.class, () -> c.deform(Deformation.fixed()));
        assertEquals(b.observe(), c.observe());
        HOT.advance(180, a);
        HOT.advance(180, c);
        Oven.cool(18, 120, a);
        Oven.cool(18, 120, c);
        assertArrayEquals(a.save(), c.save());
        var bytes = c.save();
        ByteBuffer.wrap(bytes).putDouble(bytes.length - 12, Double.NaN);
        var crc = new CRC32();
        crc.update(bytes, 0, bytes.length - 4);
        ByteBuffer.wrap(bytes).putInt(bytes.length - 4, (int) crc.getValue());
        assertThrows(IllegalArgumentException.class, () -> PorousFood.restore(bytes));
    }

    @Test void movingGridSensitivityAtMatchedPhysicalFractions() {
        var coarse = sample(24);
        var fine = sample(48);
        var half = coarse.copy();
        HOT.advance(2100, coarse, fine);
        for (int i = 0; i < 4200; i++) HOT.advance(.5, half);
        var p = coarse.observe();
        var q = fine.observe();
        var r = half.observe();
        assertEquals(p.massKg(), q.massKg(), .002);
        assertEquals(p.geometry().lengthM(), q.geometry().lengthM(), .001);
        assertEquals(middle(p), middle(q), 2);
        assertEquals(p.massKg(), r.massKg(), .0002);
        assertEquals(p.geometry().lengthM(), r.geometry().lengthM(), .0001);
        assertEquals(middle(p), middle(r), .2);
        balance(p);
        balance(q);
        balance(r);
    }

    private static double middle(MoistureProfile p) {
        return ThermalProbe.atM(p, p.geometry().lengthM() / 2, HOT.tray(), HOT.exposed());
    }

    @Test void longHotExposureHasPositiveGeometryAndBalancedInventory() {
        var a = sample(16);
        Oven.at(260).advance(10800, a);
        var p = a.observe();
        balance(p);
        for (var c : p.cells()) {
            assertTrue(c.volumeM3() > 0);
            assertTrue(c.food().moisture() >= 0 && c.food().moisture() <= 1);
            assertTrue(c.food().temperatureC() <= 260.001);
        }
    }

    @Test void invalidSettingsAndIncompatibleProjectionsFailEarly() {
        assertThrows(IllegalArgumentException.class, () -> Oven.at(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> HOT.advance(-1));
        assertThrows(IllegalArgumentException.class, () -> Oven.cooling(90));
        assertThrows(IllegalArgumentException.class, () -> WheatDough.proofed(.300, 65, 25, 0));
        var m = WheatDough.proofed(.300, .65, 25, 3600);
        var dense = PorousFood.uniform(m, Geometry.slab(.02, .01, 12), Transport.defaults(), MATERIAL);
        assertThrows(IllegalArgumentException.class, dense::aerate);
        assertThrows(IllegalStateException.class, () -> dense.setFraction(0));
        var sphere = PorousFood.uniform(m, Geometry.sphere(.05, 12), Transport.defaults(), MATERIAL);
        assertThrows(IllegalArgumentException.class, sphere::aerate);
        assertThrows(IllegalArgumentException.class, () -> HOT.advance(30, sphere));
        assertThrows(IllegalStateException.class, () -> dense.deform(Deformation.isotropic(.1)).aerate());
    }
}
