package org.gastronomica.layered;

import org.gastronomica.*;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.zip.CRC32;

import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;
import static org.gastronomica.layered.LayeredOven.*;
import static org.junit.jupiter.api.Assertions.*;

class LayeredOvenTest {
    private static final Ingredients STOCK = Ingredients.builtIn();
    private static final Parameters P = new Parameters(1, 0, 1, .06);
    private static final Boundary CLOSED = Boundary.insulated();
    private static final Transport HEAT = new Transport(0, 0, .5, false);
    private static final MoistureMaterial MATERIAL = MoistureMaterial.defaults();
    private static final MoistureMaterial FICK = new MoistureMaterial(0, 0, 0, 0, 0, .02, 0, 0, 50000, .77, .31, 60, .17);
    private static final double AREA = .01;

    private static Mixture mix(String id, double kg, double t) {
        return new Mixture(P).add(STOCK.get(id), kg, t);
    }

    private static PorousFood pair(Transport transport, Mixture left, Mixture right, double split) {
        Geometry slab = new Geometry(Geometry.Kind.SLAB, .010, AREA, 2, List.of(0., split, .010));
        return PorousFood.layers(List.of(left, right), slab, transport, List.of(FICK, FICK));
    }

    @Test void unequalHeatCapacitiesAndContactResistanceHaveClosedFormBackwardEulerStep() {
        var left = mix("sugar", .02, 75);
        var right = mix("sugar", .08, 15);
        var pair = pair(HEAT, left, right, .002);
        double c1 = .02 * SUCROSE.cp(), c2 = .08 * SUCROSE.cp();
        double dt = .75;
        for (double r : new double[]{0, .003, .1, 1e6}) {
            var end = pair.copy().advance(dt, CLOSED, CLOSED, new double[]{r}).observe();
            double g = AREA * dt / (.001 / .5 + r + .004 / .5);
            double q = (75 - 15) / (1 / g + 1 / c1 + 1 / c2);
            assertEquals(75 - q / c1, end.cells().getFirst().food().temperatureC(), 1e-11);
            assertEquals(15 + q / c2, end.cells().getLast().food().temperatureC(), 1e-11);
            assertEquals(0, end.balance().residualJ(), 1e-9);
        }
        var closed = pair.copy().advance(dt, CLOSED, CLOSED);
        assertEquals(closed.observe(), pair.advance(dt, CLOSED, CLOSED, new double[]{0}).observe());
    }

    @Test void moistureCrossesAnInterfaceWithTheDonorsOwnSensibleEnthalpy() {
        var left = mix("sugar", .02, 65).add(STOCK.get("water"), .024, 65);
        var right = mix("sugar", .03, 15).add(STOCK.get("water"), .006, 15);
        double d = 1e-8, dt = .5, r = .006;
        var pair = pair(new Transport(d, 0, .5, false), left, right, .004);
        var p = pair.advance(dt, CLOSED, CLOSED, new double[]{r}).observe();
        // Equal solute density and no sorption sites, no internal gas. Fickian in V.
        double v1 = AREA * .004, v2 = AREA * .006;
        double dm = (.024 / v1 - .006 / v2) / (.005 / (d * AREA * dt) + 1 / v1 + 1 / v2);
        var a = p.cells().getFirst().food();
        var b = p.cells().getLast().food();
        double q = AREA * dt * (a.temperatureC() - b.temperatureC()) / (.005 / .5 + r);
        double shipped = q + dm * WATER.cp() * a.temperatureC();
        assertEquals(dm, b.kg(WATER) - .006, 1e-14);
        assertEquals(dm, .024 - a.kg(WATER), 1e-14);
        assertEquals(0, p.balance().internalVaporKg());
        assertEquals(shipped, b.temperatureC() * b.heatCapacityJPerK()
                - 15 * right.observe().heatCapacityJPerK(), 1e-8);
        assertEquals(0, p.balance().residualKg(), 1e-13);
        assertEquals(0, p.balance().residualJ(), 1e-8);
    }

    @Test void finiteBaseSatisfiesItsIndependentBalanceAndAnalyticClosedLimit() {
        var sample = mix("sugar", .04, 65);
        var base = Dish.stainless();
        var oven = new LayeredOven(List.of(new Layer("a", sample, .004, 2)), AREA, 1, base, HEAT, 0, 0);
        var start = oven.ledger();
        double half = .001 / (2 * 15);
        double c = .001 * 7900 * 500 * AREA;
        var test = oven.copy().advance(1, CLOSED, 180, 35);
        var end = test.ledger();
        double t0 = test.observe().cells().getFirst().food().temperatureC();
        double received = AREA * (180 - end.dishC()) / (1 / 35. + half);
        double delivered = AREA * (end.dishC() - t0) / (half + .001 / .5);
        assertEquals(c, start.dishCapacityJPerK(), 1e-12);
        assertEquals(received, end.dishInputJ(), 1e-9);
        assertEquals(delivered, test.observe().balance().lowHeatJ(), 1e-9);
        assertEquals(received - delivered, c * (end.dishC() - 22), 1e-9);
        var equilibrium = oven.advance(400, CLOSED, 0, 0);
        double expected = (c * 22 + .04 * SUCROSE.cp() * 65) / (c + .04 * SUCROSE.cp());
        assertEquals(expected, equilibrium.observe().meanC(), 1e-7);
        assertEquals(expected, equilibrium.ledger().dishC(), 1e-7);
        assertEquals(0, equilibrium.ledger().residualJ(), 1e-8);
    }

    @Test void copyPreservesPreparationAndLabelsNeverSelectThePhysics() {
        var a = mix("flour", .020, 22).add(STOCK.get("egg"), .010, 22)
                .advance(240, Environment.insulated(), Action.KNEAD, .8).rest(500);
        var b = mix("milk", .030, 80).add(STOCK.get("flour"), .004, 80)
                .advance(850, Environment.insulated(), Action.STIR, .6);
        assertTrue(b.observe().texture().gelatinized() > 0);
        assertTrue(a.observe().texture().gluten() > 0);
        byte[] a0 = a.save(), b0 = b.save();
        var oven = new LayeredOven(List.of(new Layer("i", a, .0026, 2), new Layer("j", b, .0035, 3)), AREA, 1);
        var twin = new LayeredOven(List.of(new Layer("one", a, .0026, 2), new Layer("one", b, .0035, 3)), AREA, 1);
        var p = oven.observe();
        assertEquals(a.observe().massKg() + b.observe().massKg(), p.balance().initialKg(), 1e-14);
        assertEquals(a.observe().heatCapacityJPerK() * a.observe().temperatureC()
                + b.observe().heatCapacityJPerK() * b.observe().temperatureC(), p.balance().initialJ(), 1e-10);
        for (int i = 0; i < p.cells().size(); i++) {
            int l = i < 2 ? 0 : 1;
            assertEquals(l, oven.layerIndex(i));
            var from = (l == 0 ? a : b).observe();
            var cell = p.cells().get(i).food();
            assertEquals(from.temperatureC(), cell.temperatureC());
            assertEquals(from.seconds(), cell.seconds());
            assertEquals(from.texture().gluten(), cell.texture().gluten());
            assertEquals(from.texture().hydration(), cell.texture().hydration());
            assertEquals(from.texture().gelatinized(), cell.texture().gelatinized());
            for (var pool : Component.values()) assertEquals(from.kg(pool) / (l == 0 ? 2 : 3), cell.kg(pool), 1e-15);
        }
        oven.bake(60, 160).rest(30, 22);
        twin.bake(60, 160).rest(30, 22);
        assertEquals(oven.observe(), twin.observe());
        assertEquals(oven.ledger(), twin.ledger());
        assertArrayEquals(a0, a.save());
        assertArrayEquals(b0, b.save());
    }

    @Test void inversionOfAllLayersAndBoundariesPreservesMaterialHistories() {
        var a = mix("flour", .025, 30);
        var b = mix("tomato", .078, 60);
        var hot = Oven.at(165).exposed();
        var cold = Boundary.contact(45, 12);
        var direct = pair(denseTransport(), a, b, .002).advance(100, cold, hot, new double[]{.002}).observe();
        var inverted = pair(denseTransport(), b, a, .008).advance(100, hot, cold, new double[]{.002}).observe();
        for (int i = 0; i < 2; i++) {
            var f = direct.cells().get(i).food();
            var g = inverted.cells().get(1 - i).food();
            assertEquals(f.temperatureC(), g.temperatureC(), 1e-8);
            assertEquals(f.moisture(), g.moisture(), 1e-10);
            assertEquals(f.texture().gelatinized(), g.texture().gelatinized(), 1e-9);
        }
        assertEquals(direct.balance().highHeatJ(), inverted.balance().lowHeatJ(), 1e-7);
        assertTrue(direct.balance().evaporatedKg() > 0);
    }

    @Test void fifthFramePersistsInitialFacesMotionAndAllReactiveState() {
        for (double shrink : new double[]{0, 1}) {
            var food = pair(denseTransport(), mix("flour", .025, 25), mix("milk", .078, 80), .002)
                    .deform(Deformation.pinned(shrink));
            var hot = Oven.at(170).exposed();
            var cold = Oven.cooling(25);
            byte[] frame = food.advance(60, cold, hot).save();
            assertEquals(5, ByteBuffer.wrap(frame).getInt(4));
            var restored = PorousFood.restore(frame);
            assertEquals(food.referenceGeometry(), restored.referenceGeometry());
            assertEquals(food.observe(), restored.observe());
            assertArrayEquals(frame, restored.save());
            assertArrayEquals(food.advance(30, cold, cold).save(), restored.advance(30, cold, cold).save());
            assertThrows(IllegalStateException.class, food::legacyFixedFrame);
            var corrupt = frame.clone();
            // 8 byte header, modified UTF "SLAB", length, footprint and count then all N+1 faces.
            ByteBuffer.wrap(corrupt).putDouble(8 + 6 + 8 + 8 + 4 + 8, 0);
            CRC32 crc = new CRC32();
            crc.update(corrupt, 0, corrupt.length - 4);
            ByteBuffer.wrap(corrupt).putInt(corrupt.length - 4, (int)crc.getValue());
            assertThrows(IllegalArgumentException.class, () -> PorousFood.restore(corrupt));
        }
        var old = PorousFood.uniform(mix("potato", .1, 20), Geometry.slab(.01, AREA, 10), HEAT, MATERIAL);
        assertEquals(1, ByteBuffer.wrap(old.legacyFixedFrame()).getInt(4));
        assertEquals(2, ByteBuffer.wrap(old.save()).getInt(4));
        assertEquals(4, ByteBuffer.wrap(old.aerate().save()).getInt(4));
    }

    @Test void invalidGeometryBoundaryAndUnventedSteamFailWithoutChangingEitherInventory() {
        var a = mix("tomato", .018, 90);
        var b = mix("flour", .025, 40);
        var x = new Layer("A", a, .002, 2);
        assertThrows(IllegalArgumentException.class, () -> new Layer("B", b, Double.NaN, 2));
        assertThrows(IllegalArgumentException.class, () -> new LayeredOven(List.of(x), AREA, 0));
        assertThrows(IllegalArgumentException.class, () -> new LayeredOven(List.of(new Layer("a", a, .001, 2)), AREA, 1, true));
        var oven = new LayeredOven(List.of(x), AREA, 1);
        var start = oven.observe();
        var dish = oven.ledger();
        assertThrows(IllegalArgumentException.class, () -> oven.advance(500, Boundary.contact(250, 500), 210, 120));
        assertEquals(start, oven.observe());
        assertEquals(dish, oven.ledger());
        var sample = pair(HEAT, a, b, .002);
        assertThrows(IllegalArgumentException.class, () -> sample.advance(1, CLOSED, CLOSED, new double[]{-1}));
        assertThrows(IllegalArgumentException.class, () -> sample.advance(1, CLOSED, CLOSED, new double[3]));
        assertThrows(IllegalStateException.class, sample::aerate);
    }

    /** A Neumann cosine eigenmode in a uniform passive slab with explicit faces. */
    private static double error(int n, double dt) {
        var mixtures = new ArrayList<Mixture>();
        var faces = new ArrayList<Double>();
        double length = .020, factor = PI / (2 * n), average = sin(factor) / factor;
        for (int i = 0; i < n; i++) {
            mixtures.add(mix("sugar", AREA * length * 1000 / n, 50 + 20 * average * cos((i + .5) * PI / n)));
            faces.add(length * i / n);
        }
        faces.add(length);
        var slab = new Geometry(Geometry.Kind.SLAB, length, AREA, n, faces);
        var p = PorousFood.layers(mixtures, slab, HEAT, Collections.nCopies(n, FICK));
        for (int i = 0; i < round(100 / dt); i++) p.advance(dt, CLOSED, CLOSED);
        double decay = exp(-.5 * PI * PI * 100 / (1000 * SUCROSE.cp() * length * length));
        double maxError = 0;
        for (int i = 0; i < n; i++) {
            double expected = 50 + 20 * average * decay * cos((i + .5) * PI / n);
            double actual = p.observe().cells().get(i).food().temperatureC();
            maxError = max(maxError, abs(expected - actual));
        }
        return maxError;
    }

    @Test void passiveConductionRefinesInSpaceAndTime() {
        double coarse = error(8, 1);
        double fine = error(16, .25);
        assertTrue(fine < .3 * coarse);
        assertTrue(fine < .04);
        assertTrue(error(32, .125) < error(32, 1));
        assertTrue(error(32, 1) < error(8, 1));
    }

    @Test void internalVapourTransferMovesLatentHeatDownAnActivityGradientAtUniformInitialTemperature() {
        var a = mix("flour", .024, 22);
        var b = mix("tomato", .030, 22);
        var oven = new LayeredOven(List.of(new Layer("a", a, .002, 4), new Layer("b", b, .003, 4)),
                AREA, .5, Dish.stainless(), new Transport(1e-10, 0, .5, false), 0, 1);
        var p = oven.advance(1, CLOSED, 22, 0).observe();
        assertTrue(p.balance().internalVaporKg() > 0);
        assertTrue(p.cells().get(3).food().temperatureC() > 22);
        assertTrue(p.cells().get(4).food().temperatureC() < 22);
        assertEquals(0, p.balance().residualKg(), 1e-13);
        assertEquals(0, oven.ledger().residualJ(), 1e-8);
    }

    @Test void movingFacesFollowOnlyNetLocalWaterIncrementWithoutOscillationUnderLiquidDiffusion() {
        var a = mix("flour", .024, 22);
        var b = mix("tomato", .030, 22);
        var cells = List.of(a.split(.25), a.split(1./3), a.split(.5), a, b.split(.25), b.split(1./3), b.split(.5), b);
        var grid = new Geometry(Geometry.Kind.SLAB, .005, AREA, 8,
                List.of(0., .0005, .001, .0015, .002, .00275, .0035, .00425, .005));
        var oven = PorousFood.layers(cells, grid, new Transport(1e-10, 0, .5, false), Collections.nCopies(8, FICK))
                .deform(Deformation.pinned(1));
        var start = oven.observe();
        double prior = start.cells().get(3).food().kg(WATER);
        for (int k = 0; k < 60; k++) {
            var p = oven.advance(1, CLOSED, CLOSED).observe();
            double water = p.cells().get(3).food().kg(WATER);
            assertTrue(water >= prior);
            prior = water;
            assertEquals(0, p.balance().residualKg(), 1e-13);
            assertEquals(0, p.balance().residualJ(), 1e-8);
            for (int i = 0; i < 8; i++) {
                var cell = p.cells().get(i);
                var from = start.cells().get(i);
                double delta = cell.food().kg(WATER) - from.food().kg(WATER);
                assertEquals(delta / 1000, cell.volumeM3() - from.volumeM3(), 1e-18);
                assertEquals(22, cell.food().temperatureC(), 1e-9);
            }
        }
        assertTrue(prior > start.cells().get(3).food().kg(WATER));
    }
}
