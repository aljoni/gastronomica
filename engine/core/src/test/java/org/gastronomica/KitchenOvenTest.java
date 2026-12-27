package org.gastronomica;

import org.gastronomica.KitchenOven.Design;
import org.gastronomica.KitchenOven.Tin;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KitchenOvenTest {
    private static final Tin TRAY = new Tin(120, .012, 2, 280);

    private static PorousFood slab(String material, double c) {
        var batch = new Mixture().add(Ingredients.builtIn().get(material), .040, c);
        return PorousFood.uniform(batch, Geometry.slab(.008, .005, 8),
                Transport.defaults(), MoistureMaterial.defaults());
    }

    private static KitchenOven cavity() {
        return new KitchenOven(new Design(4, 20, 900, .1, 4000, 750,
                1500, 4, 16, 6, 4, 2, .01, 1, .08));
    }

    private static void balance(KitchenOven o) {
        assertEquals(0, o.read().residualKg(), 1e-11);
        assertEquals(0, o.read().residualJ(), 1e-5);
    }

    @Test void isolatedWallAndRackRelaxWithoutOvershoot() {
        var o = new KitchenOven(new Design(4, 20, 0, .1, 400, 100,
                800, 2, 0, 10, 0, 0, 0, 0, 0));
        o.target(150);
        o.advance(1);
        o.target(0);
        assertEquals(20.5, o.read().wallC());
        assertEquals(200, o.read().electricJ());
        double decay = 1 - .25 * 10 * (1.0/400 + 1.0/100);
        for (int i = 1; i <= 100; i++) {
            o.advance(1);
            double gap = .5 * Math.pow(decay, i);
            assertEquals(20.4 + .2 * gap, o.read().wallC(), 1e-11);
            assertEquals(20.4 - .8 * gap, o.read().rackC(), 1e-11);
        }
        assertEquals(20, o.read().airC(), 1e-12);
        balance(o);
    }

    @Test void openDoorFlushesExcessVapourAndEnthalpyExponentially() {
        var o = new KitchenOven(new Design(4, 20, 900, .1, 4000, 750,
                0, 2, 0, 0, 0, 0, 0, .6, 0));
        var room = o.read();
        o.register("load", TRAY, 50, true);
        o.admit("load", "sample", slab("egg", 50));
        o.advance(8);
        var wet = o.read();
        assertTrue(wet.vaporKg() > room.vaporKg());
        o.place("load", false);
        o.door(true);
        o.advance(12);
        double remaining = Math.exp(-.6 * 3);
        assertEquals(room.vaporKg() + remaining * (wet.vaporKg() - room.vaporKg()), o.read().vaporKg(), 1e-14);
        assertEquals(room.airJ() + remaining * (wet.airJ() - room.airJ()), o.read().airJ(), 1e-8);
        balance(o);
    }

    @Test void radiationTracksEachAcceptedFoodStepWithinOneOvenTick() {
        // Isolate a hot wall from 20 °C air. Its only heat loss is radiation to the slab.
        var o = new KitchenOven(new Design(1, 20, 900, 1, 1000, 750,
                5000, 4, 0, 0, 0, 0, 0, 0, 0));
        o.target(180);
        o.advance(40);
        o.target(0);
        var r = o.read();
        assertEquals(220, r.wallC());
        o.register("tin", new Tin(120, 0, 0, 0), 20, true);
        double dt = .01, area = .1;
        var mix = new Mixture(new Parameters(dt, 1, 1, .06))
                .add(Ingredients.builtIn().get("egg"), .010, 20);
        var direct = PorousFood.uniform(mix, Geometry.slab(.0001, area, 4),
                Transport.defaults(), MoistureMaterial.defaults());
        o.admit("tin", "layer", direct);
        o.advance(1);

        var top = new Boundary(r.airC(), 12, r.wallC(), .9, .012, r.vaporPa(), 0);
        double expected = 0;
        for (int i = 0; i < 100; i++) {
            var start = direct.observe();
            var cell = start.cells().getLast();
            double k = cell.conductivityWPerMK();
            double film = ThermalProbe.radiation(top, cell.food().temperatureC());
            direct.advance(dt, Boundary.insulated(), top);
            var end = direct.observe();
            double q = end.balance().highHeatJ() - start.balance().highHeatJ();
            // Independently reconstruct the surface from the half-cell resistance.
            double surface = end.cells().getLast().food().temperatureC()
                    + q / (area * dt) * start.geometry().widthM(3) / (2 * k);
            expected += area * dt * film * (r.wallC() - surface);
        }
        assertEquals(direct.observe().balance().highHeatJ(), o.holder("tin").profile().balance().highHeatJ(), 1e-10);
        assertEquals(expected, 1000 * (r.wallC() - o.read().wallC()), 1e-9);
        balance(o);
    }

    private static KitchenOven loaded(String first, String last) {
        var o = cavity();
        o.target(180);
        o.register(first, TRAY, 40, true);
        o.register(last, TRAY, 40, true);
        o.admit("a", "one", slab("egg", 10));
        o.admit("b", "two", slab("beef", 35));
        return o;
    }

    @Test void simultaneousLoadsShareOneClockAndSurviveSubsecondDoorTransitions() {
        var a = loaded("a", "b");
        var b = loaded("b", "a");
        var single = b.copy();
        single.place("b", false);
        single.advance(29);
        a.advance(29);
        b.advance(1);
        b.holder("b");
        b.advance(28);
        assertNotEquals(single.read().airC(), a.read().airC());
        assertArrayEquals(a.save(), b.save());
        for (boolean open : new boolean[]{true, false}) {
            a.door(open);
            b.door(open);
            b = KitchenOven.restore(b.save());
            assertEquals(open, b.read().open());
            a.advance(14);
            b.advance(2);
            b = KitchenOven.restore(b.save());
            b.advance(12);
            assertArrayEquals(a.save(), b.save());
            balance(b);
        }
        assertEquals(57, a.read().tick());
        assertEquals(14.25, a.holder("a").profile().seconds());
        assertEquals(14.25, a.holder("b").profile().seconds());
        assertEquals(1500 * 14.25, a.read().electricJ());
    }

    @Test void transferPreservesPrehistoryAndTinEnergyThenCoolsOutside() {
        var o = cavity();
        o.register("hot", TRAY, 140, true);
        o.register("cold", TRAY, 10, false);
        var food = slab("egg", 65).advance(3, Boundary.insulated(), Boundary.insulated());
        o.admit("hot", "x", food);
        o.advance(4);
        assertEquals(3, food.observe().seconds());
        var before = o.holder("hot");
        var read = o.read();
        double cold = o.holder("cold").tinC();
        o.transfer("hot", "cold");
        assertEquals(read.tick(), o.read().tick());
        assertEquals(before.tinC(), o.holder("hot").tinC());
        assertEquals(cold, o.holder("cold").tinC());
        assertNull(o.holder("hot").profile());
        assertEquals("x", o.holder("cold").sample());
        assertEquals(before.profile(), o.holder("cold").profile());
        balance(o);
        o.advance(40);
        assertTrue(o.holder("cold").profile().meanC() < before.profile().meanC());
        assertTrue(o.holder("cold").tinC() > cold);
        assertEquals(14, o.holder("cold").profile().seconds());
        balance(o);
    }

    @Test void outOfRangeStepRollsBackEarlierTicksAndFood() {
        var o = new KitchenOven(new Design(4, 20, 900, .1, 100, 100,
                10000, 2, 0, 0, 0, 0, 0, 0, 0));
        o.register("tray", TRAY, 30, true);
        o.admit("tray", "x", slab("egg", 20));
        o.target(150);
        byte[] original = o.save();
        o.copy().advance(10);
        assertThrows(IllegalArgumentException.class, () -> o.advance(11));
        assertArrayEquals(original, o.save());
    }

    @Test void invalidAdmissionsAndCorruptFramesFailWithoutMutation() {
        var o = loaded("a", "b");
        o.register("c", TRAY, 20, false);
        byte[] original = o.save();
        assertThrows(IllegalArgumentException.class, () -> o.target(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> o.register("a", TRAY, 20, true));
        assertThrows(IllegalArgumentException.class, () -> o.transfer("a", "b"));
        assertThrows(IllegalArgumentException.class, () -> o.transfer("c", "a"));
        assertThrows(IllegalArgumentException.class, () -> o.admit("c", "one", slab("egg", 10)));
        assertThrows(IllegalArgumentException.class, () ->
                o.admit("c", "y", slab("egg", 10).deform(Deformation.isotropic(.5))));
        assertArrayEquals(original, o.save());
        original[9] ^= 1;
        assertThrows(IllegalArgumentException.class, () -> KitchenOven.restore(original));
    }
}
