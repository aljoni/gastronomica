package org.gastronomica;

import java.nio.ByteBuffer;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.gastronomica.Component.FAT;

class PanPoolTest {
    private static final Ingredients STOCK = Ingredients.builtIn();
    private static final Boundary CLOSED = Boundary.insulated();
    private static final Boundary ROOM = Boundary.air(22, 10, .9, .008, 1200);
    private static final Boundary CONTACT = Boundary.contact(170, 310);

    private static PorousFood meat(int n) {
        var initial = new Mixture().add(STOCK.get("beef"), .032, 8);
        return PorousFood.uniform(initial, Geometry.slab(.006, .005, n),
                Transport.defaults(), MoistureMaterial.muscle()).deform(Deformation.isotropic(.5));
    }

    private static PanPool.Patch patch(PorousFood food) {
        return new PanPool.Patch(food, CONTACT, ROOM, 0, PanPool.DEFAULT_DRAIN_RATE);
    }

    @Test
    void closedTwoCapacitySystemApproachesExactMixingLimit() {
        var material = STOCK.get("beef");
        var cold = new Mixture().add(material, .004, 15);
        var slab = PorousFood.uniform(cold, Geometry.slab(.001, .004, 10),
                new Transport(0, 0, .5, false), new MoistureMaterial(.10,.10,.07,.11,8,.02,0,0,50000,.77,.31,60,.17));
        var mount = new PanPool.Patch(slab, Boundary.contact(75, 500), CLOSED, 0, 0);
        var plate = PanPool.empty(75).finite(50, 0, 0);
        double c = cold.observe().heatCapacityJPerK();
        double expected = (50 * 75 + c * 15) / (50 + c);
        plate = plate.advance(300, 22, true, false, List.of(mount));
        assertEquals(expected, plate.panC(), 1e-8);
        assertEquals(expected, slab.observe().meanC(), 1e-8);
        assertEquals(0, plate.suppliedJ());
        assertEquals(0, plate.plateResidualJ(), 1e-8);
        assertEquals(0, plate.massKg());
        assertEquals(0, plate.vaporKgPerS());
        assertEquals(50 * (75 - expected), plate.directJ(), 1e-6);
    }

    @Test
    void heaterDutyRespectsPowerAndSetpointDoesNotResetPlate() {
        var vessel = PanPool.empty(25).finite(100, 500, 0).setpoint(170);
        assertEquals(25, vessel.panC());
        assertEquals(170, vessel.targetC());
        vessel = vessel.advance(4, 25, true, false, List.of());
        assertEquals(45, vessel.panC(), 1e-12);
        assertEquals(2000, vessel.suppliedJ(), 1e-9);
        vessel = vessel.advance(50, 25, true, false, List.of());
        assertEquals(170, vessel.panC());
        assertEquals(14500, vessel.suppliedJ(), 1e-8);
        assertEquals(170, vessel.setpoint(0).advance(10, 25, true, false, List.of()).panC());
        assertEquals(40, PanPool.empty(25).setpoint(40).panC());
    }

    @Test
    void meltingWithoutTransformedMatrixOrConnectedOutletReleasesNothing() {
        var warm = new Mixture().add(STOCK.get("yolk"), .01, 16);
        var slab = PorousFood.uniform(warm, Geometry.slab(.004, .0025, 4),
                Transport.defaults(), MoistureMaterial.defaults());
        assertTrue(slab.observe().cells().getFirst().food().liquidFatKg() > 0);
        var closed = new PanPool.Patch(slab, CLOSED, CLOSED, 0, .1);
        var plate = PanPool.empty(16).advance(60, 16, true, false, List.of(closed));
        assertEquals(0, plate.lipidKg());
        var heated = new PanPool.Patch(slab, CONTACT, ROOM, 0, 0);
        plate = plate.setpoint(170).advance(240, 22, true, false, List.of(heated));
        assertTrue(slab.observe().cells().getFirst().food().texture().denatured() > .5);
        assertEquals(0, plate.lipidKg());
        assertEquals(0, slab.observe().balance().lipidKg());
        assertEquals(2, ByteBuffer.wrap(slab.save()).getInt(4));
    }

    @Test
    void reversibleOrientationSelectsTheShorterMigrationPath() {
        var warm = new Mixture().add(STOCK.get("yolk"), .01, 80).rest(300);
        var slab = PorousFood.uniform(warm, Geometry.slab(.004, .0025, 2),
                Transport.defaults(), MoistureMaterial.defaults());
        var turned = slab.copy();
        var initial = slab.observe().cells().getFirst().food();
        var normal = new PanPool.Patch(slab, CLOSED, CLOSED, 0, .02);
        var inverted = new PanPool.Patch(turned, CLOSED, CLOSED, 0, .02);
        var p = PanPool.empty(80).advance(1, 80, true, false, List.of(normal));
        var q = PanPool.empty(80).advance(1, 80, true, true, List.of(inverted));
        double mobile = initial.liquidFatKg() * (1 - initial.texture().dispersed());
        double expected = -mobile * Math.expm1(-.02 * 4 * initial.texture().denatured() / 3.5);
        double low = slab.observe().cells().getFirst().food().kg(FAT);
        double high = slab.observe().cells().getLast().food().kg(FAT);
        assertTrue(low < high);
        assertEquals(expected, initial.kg(FAT) - low, 1e-15);
        assertEquals(low, turned.observe().cells().getLast().food().kg(FAT), 1e-15);
        assertEquals(high, turned.observe().cells().getFirst().food().kg(FAT), 1e-15);
        assertEquals(p.lipidKg(), q.lipidKg(), 1e-15);
        assertEquals(p.lipidKg(), slab.lipidKg());
        assertEquals(p.lipidJ(), p.lipidKg() * FAT.cp() * 80, 1e-10);
        assertEquals(0, p.toFoodJ());
        assertEquals(0, p.waterKg());
    }

    @Test
    void separatedLedgersCloseWithMultipleSlabsWaterFatAddedChargeAndPower() {
        var a = meat(24);
        var b = meat(14);
        var patches = List.of(patch(a), patch(b));
        var pan = PanPool.empty(170).finite(700, 450, 2.5);
        pan = pan.advance(60, 22, true, false, patches);
        assertTrue(pan.panC() < 170);
        pan = pan.add(CookingMedium.butter(.015, 4));
        pan = pan.advance(180, 22, true, false, patches).advance(240, 22, true, true, patches);
        var added = pan.medium();
        var x = a.observe().balance();
        var y = b.observe().balance();
        assertTrue(pan.lipidKg() > 0 && pan.dripKg() > 0 && pan.evaporatedKg() > 0);
        assertTrue(added.toFoodJ() > 0);
        assertEquals(x.lipidKg() + y.lipidKg(), pan.lipidKg(), 1e-14);
        assertEquals(x.lipidJ() + y.lipidJ(), pan.lipidJ(), 1e-8);
        assertEquals(0, x.residualJ(), 1e-6);
        assertEquals(0, y.residualJ(), 1e-6);
        assertEquals(0, pan.plateResidualJ(), 1e-6);
        assertEquals(0, pan.residualJ(), 1e-6);
        double expected = x.initialKg() + y.initialKg() + added.initialKg() + x.condensedKg() + y.condensedKg()
                - x.evaporatedKg() - y.evaporatedKg() - x.dripKg() - y.dripKg() + pan.dripKg()
                - added.evaporatedKg() - pan.evaporatedKg();
        assertEquals(expected, a.observe().massKg() + b.observe().massKg() + pan.massKg() + added.massKg(), 1e-12);
        assertTrue(pan.wetFraction(0) > 0);
        assertTrue(pan.wetFraction(0, .01) >= pan.wetFraction(0));
        assertEquals(0, pan.wetFraction(.01, .01));
        assertEquals(0, pan.contact(CLOSED, 0, .01).convectionWPerM2K());
        assertEquals(pan.panC(), pan.contact(CONTACT, .01, .01).airC(), 1e-12);
        assertEquals(CONTACT.convectionWPerM2K(), pan.contact(CONTACT, .01, .01).convectionWPerM2K());
        var rest = List.of(new PanPool.Patch(a, ROOM, ROOM, 0, .1), new PanPool.Patch(b, ROOM, ROOM, 0, .1));
        var after = pan.advance(60, 22, false, true, rest);
        assertEquals(pan.directJ(), after.directJ());
        assertEquals(pan.lipidKg(), after.lipidKg());
        assertEquals(pan.dripKg(), after.dripKg());
        assertEquals(pan.toFoodJ(), after.toFoodJ());
        assertEquals(added.toFoodJ(), after.medium().toFoodJ());
    }

    @Test
    void restoredPlateAndDrainingCellsReproduceEveryByte() {
        var food = meat(20);
        var pool = PanPool.empty(184).add(CookingMedium.butter(.015, 4))
                .advance(135, 22, true, false, List.of(patch(food)));
        assertTrue(food.lipidKg() > 0);
        assertEquals(3, ByteBuffer.wrap(food.save()).getInt(4));
        var copy = PorousFood.restore(food.save());
        var restored = PanPool.restore(pool.save());
        assertArrayEquals(food.save(), copy.save());
        assertArrayEquals(pool.save(), restored.save());
        assertArrayEquals(pool.advance(42, 22, true, true, List.of(patch(food))).save(),
                restored.advance(42, 22, true, true, List.of(patch(copy))).save());
        assertArrayEquals(food.save(), copy.save());
        var broken = restored.save();
        broken[57] ^= 16;
        assertThrows(IllegalArgumentException.class, () -> PanPool.restore(broken));
        assertThrows(IllegalArgumentException.class, () -> PanPool.restore(new byte[0]));
    }

    @Test
    void badPatchSetDoesNotAdvanceAnyColumn() {
        var a = meat(12);
        var b = meat(20);
        var before = a.save();
        var pool = PanPool.empty(170);
        assertThrows(IllegalArgumentException.class, () -> pool.advance(3, 22, true, false, List.of(patch(a), patch(a))));
        var invalid = new PanPool.Patch(b, ROOM, ROOM, 0, .01);
        assertThrows(IllegalArgumentException.class, () -> pool.advance(3, 22, true, false, List.of(patch(a), invalid)));
        assertThrows(IllegalArgumentException.class, () -> pool.finite(0, 2000, 2));
        assertThrows(IllegalArgumentException.class, () -> new PanPool.Patch(a, CLOSED, CLOSED, Double.NaN, .1));
        assertArrayEquals(before, a.save());
        assertEquals(0, b.observe().seconds());
    }

    @Test
    void changingBoundaryExtremesStayFiniteAndConservative() {
        var rng = new Random(80071);
        for (int i = 0; i < 8; i++) {
            var slab = meat(12 + i * 3);
            var pool = PanPool.empty(260);
            if (i % 2 == 0) pool = pool.finite(700, 500, 2.5);
            if (i % 3 != 0) pool = pool.add(CookingMedium.butter(i % 2 == 0 ? .002 : .040, 4));
            for (int j = 0; j < 15; j++) {
                var down = Boundary.contact(170, rng.nextDouble(1200));
                var outlet = new PanPool.Patch(slab, down, ROOM, rng.nextDouble(.001), PanPool.DEFAULT_DRAIN_RATE);
                pool = pool.setpoint(j < 3 ? 260 : rng.nextDouble(260))
                        .advance(60, 22, true, j%2 == 0, List.of(outlet));
                assertTrue(pool.panC() >= 0 && pool.panC() <= 280);
                assertEquals(0, pool.residualJ(), 1e-6);
                assertEquals(0, pool.plateResidualJ(), 1e-6);
                assertEquals(0, slab.observe().balance().residualKg(), 1e-11);
            }
        }
    }
}
