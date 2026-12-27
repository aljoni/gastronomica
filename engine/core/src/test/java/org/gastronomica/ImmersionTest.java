package org.gastronomica;

import org.gastronomica.Immersion.*;
import org.junit.jupiter.api.Test;

import static java.lang.StrictMath.*;
import static org.junit.jupiter.api.Assertions.*;

class ImmersionTest {
    private static final Solid COLD = new Solid(100, .020, .1, .125, 1400, 1600, .05, 10);
    private static final Liquid HOT = new Liquid(.04, 0, .001, .002, .002, 3, 90);
    private static final double D = 1.36e-10;

    private static Liquid water(double kg, double t) {
        return new Liquid(kg, 0, 0, 0, 0, 0, t);
    }

    private static Law coat(double ratio) {
        return new Law(10, 59e-6, ratio, 16, D, 25000, 1.14, .4, .3, 250, false);
    }

    private static void check(Reading r) {
        assertEquals(0, r.energyErrorJ(), 1e-7);
        assertEquals(0, r.massErrorKg(), 1e-12);
        assertEquals(0, r.maxSpeciesErrorKg(), 1e-12);
        double radius = 0;
        for (var s : r.shells()) {
            assertTrue(s.outerM() > radius && s.voidFraction() >= 0 && s.voidFraction() < 1);
            assertTrue(s.waterKg() >= 0 && s.nativeKg() >= 0 && s.acidKg() >= 0 && s.saltKg() >= 0);
            assertTrue(s.tempC() >= 0 && s.tempC() <= 100);
            radius = s.outerM();
        }
    }

    // Exact integrated heat-equation series for a sphere with prescribed surface loading.
    // Pure water at both ends of the run keeps the activity boundary fixed.
    private static double sphereError(int cells, int dt) {
        var solid = new Solid(100, .020, .1, 0, 1400, 1600, .05, 16);
        var law = new Law(cells, 0, 1, 16, D, 0, 1.14, 0, .3, 0, true);
        var p = new Immersion(solid, law, water(.04, 16));
        double volume = (.020 / 1400 + .002 / 997) / .95;
        double radius = cbrt(3 * volume / (4 * PI * 100));
        assertEquals(radius, p.read().shells().getLast().outerM(), 1e-15);
        double u = PI * PI * D * 3600 / (radius * radius);
        double exact = 1;
        for (int i = 1; i <= 50; ++i) exact -= 6 * exp(-u * i * i) / (PI * PI * i * i);
        for (int t = 0; t < 3600; t += dt) p.advance(dt, 16, 0);
        var r = p.read();
        check(r);
        assertTrue(r.shells().getLast().outerM() > radius);
        double previous = .1;
        for (var s : r.shells()) {
            double x = s.waterKg() / s.dryReferenceKg();
            assertTrue(x >= previous && x <= 1.14);
            previous = x;
        }
        return abs(exact - (.04 - r.bath().waterKg()) / (.020 * (1.14 - .1)));
    }

    @Test void fixedSphereConvergesInSpaceAndTime() {
        double fine = sphereError(64, 1);
        assertTrue(fine < 2e-4);
        assertTrue(fine < sphereError(32, 1) / 3);
        assertTrue(fine < sphereError(64, 60));
    }

    @Test void subdividedCoatWithUnitMobilityReducesToUniformMaterial() {
        var uniform = new Immersion(COLD, new Law(12, 0, 1, 16, D, 25000, 1.14, .4, .3, 250, false), HOT);
        double radius = uniform.read().shells().getLast().outerM();
        var split = new Immersion(COLD, new Law(10, radius / 6, 1, 16, D, 25000, 1.14, .4, .3, 250, false), HOT, 2);
        for (int i = 0; i < 10; ++i) {
            uniform.advance(15, 0, 0);
            split.advance(15, 0, 0);
        }
        var a = uniform.read();
        var b = split.read();
        check(b);
        assertEquals(12, b.shells().size());
        for (int i = 0; i < 12; ++i) {
            var x = a.shells().get(i);
            var y = b.shells().get(i);
            assertEquals(i >= 10, y.coat());
            assertEquals(x.outerM(), y.outerM(), 1e-14);
            assertEquals(x.waterKg(), y.waterKg(), 1e-14);
            assertEquals(x.acidKg(), y.acidKg(), 1e-14);
            assertEquals(x.tempC(), y.tempC(), 1e-9);
        }
    }

    @Test void waterAloneCarriesDonorEnthalpyAcrossAnInsulatingInterface() {
        var law = new Law(8, 0, 1, 16, D, 0, 1.14, 0, .3, 0, false);
        var p = new Immersion(COLD, law, water(.04, 90));
        double before = p.read().shells().stream().mapToDouble(Shell::sensibleJ).sum();
        p.advance(30, 0, 0);
        var r = p.read();
        double removed = .04 - r.bath().waterKg();
        assertTrue(removed > 0);
        assertEquals(90, r.bath().tempC(), 1e-10);
        assertEquals(before + removed * 4180 * 90, r.shells().stream().mapToDouble(Shell::sensibleJ).sum(), 1e-8);
        check(r);
    }

    @Test void impermeableCoatStopsMassButStillPermitsThermalEquilibrium() {
        var p = new Immersion(COLD, coat(0), HOT);
        var start = p.read();
        for (int i = 0; i < 40; ++i) p.advance(15, 0, 0);
        var r = p.read();
        check(r);
        double c = .0175 * 1600 + .0025 * Component.SUCROSE.cp() + .002 * 4180;
        double t = (c * 10 + HOT.joules()) / (c + HOT.capacity());
        assertEquals(t, r.bath().tempC(), 1e-8);
        assertEquals(.04, r.bath().waterKg(), 1e-14);
        for (int i = 0; i < r.shells().size(); ++i) {
            var s = r.shells().get(i);
            assertEquals(i == 10, s.coat());
            assertEquals(t, s.tempC(), 1e-8);
            assertEquals(start.shells().get(i).waterKg(), s.waterKg(), 1e-14);
            assertEquals(0, s.saltKg() + s.acidKg());
        }
    }

    @Test void mobileSolutesCloseIndividuallyWhileWaterSwellsTheParticle() {
        var p = new Immersion(COLD, coat(.05), HOT);
        var slower = new Immersion(COLD, coat(.001), HOT);
        double initialRadius = p.read().shells().getLast().outerM();
        for (int i = 0; i < 40; ++i) {
            p.advance(15, 0, 0);
            slower.advance(15, 0, 0);
            check(p.read());
        }
        var r = p.read();
        var b = r.bath();
        assertTrue(r.shells().getLast().outerM() > initialRadius);
        assertTrue(b.waterKg() < slower.read().bath().waterKg());
        assertTrue(b.nativeKg() > 0 && b.acidKg() < .002 && b.saltKg() < .001);
        assertEquals(.002, b.fixedKg());
        assertEquals(.042, b.waterKg() + r.shells().stream().mapToDouble(Shell::waterKg).sum(), 1e-13);
        assertEquals(.0025, b.nativeKg() + r.shells().stream().mapToDouble(Shell::nativeKg).sum(), 1e-13);
        assertEquals(.002, b.acidKg() + r.shells().stream().mapToDouble(Shell::acidKg).sum(), 1e-13);
        assertEquals(.001, b.saltKg() + r.shells().stream().mapToDouble(Shell::saltKg).sum(), 1e-13);
    }

    @Test void exhaustionRejectsTheEntireTickAndAllowsRetry() {
        var p = new Immersion(COLD, coat(1), water(.0001, 90));
        var before = p.read();
        assertThrows(IllegalStateException.class, () -> p.advance(300, 95, 2));
        assertEquals(before, p.read());
        p.advance(.001, 95, 2);
        assertEquals(.001, p.read().seconds());
        check(p.read());
    }

    private static Reading schedule() {
        var p = new Immersion(COLD, coat(.05), water(.04, 22));
        p.advance(240, 22, 10);
        var before = p.read();
        p.add(HOT);
        var added = p.read();
        assertEquals(before.seconds(), added.seconds());
        assertEquals(before.shells(), added.shells());
        assertEquals(before.storedJ() + HOT.joules(), added.storedJ(), 1e-8);
        assertEquals(before.storedKg() + HOT.kg(), added.storedKg(), 1e-13);
        p.advance(60, 95, 10);
        var hot = p.read();
        assertTrue(hot.bath().tempC() > added.bath().tempC());
        assertEquals(600 * (95 - hot.bath().tempC()), hot.externalJ() - added.externalJ(), 1e-8);
        p.advance(60, 22, 10);
        var r = p.read();
        assertEquals(360, r.seconds());
        assertTrue(r.bath().tempC() < hot.bath().tempC());
        check(r);
        return r;
    }

    @Test void reheatingAndCoolingReplayExactly() {
        assertEquals(schedule(), schedule());
    }

    @Test void boilingEndpointStaysReadableThroughIsothermalExchange() {
        var hot = new Solid(100, .020, .1, .125, 1400, 1600, .05, 100);
        var p = new Immersion(hot, coat(.05), new Liquid(.04, .001, .001, .002, .002, 3, 100));
        for (int i = 0; i < 10; ++i) {
            p.advance(30, 100, 0);
            var r = p.read();
            assertEquals(100, r.bath().tempC(), 1e-9);
            check(r);
        }
    }

    @Test void pureBrineProjectionPreservesMassAndEnthalpy() {
        var c = Ingredients.builtIn();
        var b = new Mixture().add(c.get("water"), .052, 22).add(c.get("salt"), .001, 22).observe();
        var l = Liquid.from(b, 0);
        assertEquals(.053, l.kg(), 1e-15);
        assertEquals(b.unfrozenEnthalpyJ(), l.joules(), 1e-10);
        assertThrows(IllegalArgumentException.class, () -> Liquid.from(b, .001));
    }

    @Test void independentIsothermalBenchmarkHalvesOnlyTheRelaxablePartAfterLag() {
        var fit = new Relaxation(log(2) / 60, .2, 30);
        assertEquals(1, fit.remaining(30));
        assertEquals(.6, fit.remaining(90), 1e-14);
        assertEquals(.4, fit.remaining(150), 1e-14);
        assertThrows(IllegalArgumentException.class, () -> fit.remaining(-1));
    }

    @Test void invalidParametersAndActionsCannotCorruptAnExistingRun() {
        assertThrows(IllegalArgumentException.class, () -> coat(-.1));
        assertThrows(IllegalArgumentException.class, () -> new Immersion(COLD, coat(1), HOT, 0));
        assertThrows(IllegalArgumentException.class, () -> water(0, 22));
        assertThrows(IllegalArgumentException.class, () -> new Immersion(COLD,
                new Law(10, .005, 1, 16, D, 0, 1, 1, .3, 250, true), HOT));
        var p = new Immersion(COLD, coat(.05), HOT);
        var r = p.read();
        assertThrows(IllegalArgumentException.class, () -> p.advance(Double.NaN, 22, 10));
        assertThrows(IllegalArgumentException.class, () -> p.advance(1, 101, 10));
        assertThrows(IllegalArgumentException.class, () -> p.add(water(100, 22)));
        assertEquals(r, p.read());
    }
}
