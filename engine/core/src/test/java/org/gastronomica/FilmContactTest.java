package org.gastronomica;

import java.util.ArrayList;
import java.util.Collections;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Analytic heat paths and cumulative face accounting. No cooking data fitted. */
class FilmContactTest {
    private static final Ingredients STOCK = Ingredients.builtIn();
    private static final double AREA = .01;
    private static final Boundary CLOSED = Boundary.insulated();
    // Wet path resistance 1/400 + 0.0005/0.2 = 1/200 m² K/W.
    // Each path covers half the face, so the combined h is 150 at 60 °C.
    private static final FilmContact BOTH = new FilmContact(120, 30, .5, .001, .2, 100, 400);

    private static PorousFood passive(int n, double flux) {
        var grid = Geometry.slab(.006, AREA, n);
        var layers = new ArrayList<Mixture>();
        // Steady linear solution with k=0.2, x positive from the contact.
        for (int i = 0; i < n; i++) {
            double t = 60 - flux * (1./150 + grid.centerM(i)/.2);
            layers.add(new Mixture().add(STOCK.get("sugar"), 1500 * grid.volumeM3(i), t));
        }
        return PorousFood.layers(layers, grid, new Transport(0, 0, .2, false),
                Collections.nCopies(n, MoistureMaterial.defaults()));
    }

    @Test
    void opposingHeatFlowsSurviveZeroTotalHeat() {
        var food = passive(4, 0);
        var before = food.traffic(false);
        food.advance(1, BOTH.boundary(), CLOSED);
        var after = food.traffic(false);
        assertEquals(60, food.observe().meanC(), 1e-10);
        assertEquals(0, after.heatJ(), 1e-10);
        // Dry half delivers 30 J and the colder medium simultaneously receives 30 J.
        assertEquals(-30, BOTH.fromFilmJ(before, after), 1e-10);
        assertEquals(0, food.traffic(true).heatJ());
    }

    @Test
    void linearSlabHasOneSharedSurfaceTemperatureAndTwoSignedContributions() {
        double flux = (60 - 20) / (1./150 + .006/.2 + 1./100);
        double surface = 60 - flux/150;
        double dt = 2.5;
        for (int count : new int[]{2, 7, 40}) {
            var food = passive(count, flux);
            var before = food.traffic(false);
            food.advance(dt, BOTH.boundary(), Boundary.contact(20, 100));
            var after = food.traffic(false);
            double wet = BOTH.fromFilmJ(before, after);
            double dry = after.heatJ() - wet;
            assertEquals(AREA * dt * flux, after.heatJ(), 1e-9);
            assertEquals(-AREA * dt * flux, food.traffic(true).heatJ(), 1e-9);
            assertEquals(.5 * AREA * dt * 100 * (120 - surface), dry, 1e-9);
            assertEquals(.5 * AREA * dt * 200 * (30 - surface), wet, 1e-9);
            assertTrue(wet < 0 && dry > 0);
        }
    }

    @Test
    void limitsRetainDryAndFullyCoveredPathsAcrossATurn() {
        var dry = new FilmContact(125, 40, 0, .002, .2, 125, 400);
        var wet = new FilmContact(125, 40, 1, .001, .2, 125, 400);
        var off = new FilmContact(125, 40, .5, .001, .2, 0, 0);
        assertEquals(Boundary.contact(125, 125), dry.boundary());
        assertEquals(Boundary.contact(40, 200), wet.boundary());
        assertEquals(0, off.boundary().convectionWPerM2K());
        var food = passive(10, 0);
        var a = food.traffic(false);
        food.advance(1, dry.boundary(), CLOSED);
        var first = food.traffic(false);
        assertTrue(first.heatJ() > 0);
        assertEquals(0, dry.fromFilmJ(a, first));
        var b = food.traffic(true);
        food.advance(1, CLOSED, wet.boundary());
        var second = food.traffic(true);
        assertTrue(second.heatJ() < 0);
        assertEquals(first.heatJ(), food.traffic(false).heatJ());
        assertEquals(second.heatJ() - b.heatJ(), wet.fromFilmJ(b, second));
        assertThrows(IllegalArgumentException.class, () -> wet.fromFilmJ(second, b));
    }

    @Test
    void adaptiveRetryIntegratesOnlyAcceptedMovingAreas() {
        // A 2 mm steak-like sheet develops a steep drying front. In this case the
        // nonlinear solver rejects the fifth 1 s interval and accepts both halves.
        var mix = new Mixture(new Parameters(1, 0, 0, .06)).add(STOCK.get("beef"), .0208, 12);
        var sample = PorousFood.uniform(mix, Geometry.slab(.002, AREA, 40),
                Transport.defaults(), MoistureMaterial.muscle()).deform(Deformation.isotropic(.5));
        var film = new FilmContact(260, 165, .2, .0005, .17, 1200, 1200);
        var room = Boundary.air(25, 10, .9, .008, 1200);
        sample.advance(4, film.boundary(), room, true, true);
        var start = sample.traffic(false);
        double firstArea = sample.geometry().scale();
        var reference = PorousFood.restore(sample.save()).advance(.5, film.boundary(), room, true, true);
        var mid = reference.traffic(false);
        double secondArea = reference.geometry().scale();
        reference.advance(.5, film.boundary(), room, true, true);
        sample.advance(1, film.boundary(), room, true, true);
        var end = sample.traffic(false);
        assertTrue(secondArea < firstArea);
        assertEquals(.5 * (firstArea + secondArea), end.areaSecondsM2() - start.areaSecondsM2(), 1e-14);
        assertEquals(film.fromFilmJ(start, mid) + film.fromFilmJ(mid, reference.traffic(false)),
                film.fromFilmJ(start, end), 1e-9);
        assertArrayEquals(reference.save(), sample.save());
    }

    @Test
    void independentlyOpenedDrainsCarryWaterAndItsSensibleHeatOnce() {
        var sample = PorousFood.uniform(new Mixture().add(STOCK.get("beef"), .106, 80),
                Geometry.slab(.01, AREA, 20), new Transport(1e-9, 25000, 0, false),
                MoistureMaterial.muscle());
        for (boolean turned : new boolean[]{false, true}) {
            var before = sample.traffic(turned);
            var other = sample.traffic(!turned);
            sample.advance(2, CLOSED, CLOSED, !turned, turned);
            var after = sample.traffic(turned);
            double mass = after.dripKg() - before.dripKg();
            assertTrue(mass > 0);
            assertEquals(mass * 4180 * 80, after.dripJ() - before.dripJ(), 1e-9);
            assertEquals(other.dripKg(), sample.traffic(!turned).dripKg());
            assertEquals(other.dripJ(), sample.traffic(!turned).dripJ());
            var b = sample.observe().balance();
            assertEquals(b.dripKg(), after.dripKg() + other.dripKg(), 1e-14);
            assertEquals(b.initialJ() - b.storedJ(), after.dripJ() + other.dripJ(), 1e-8);
            assertEquals(sample.traffic(turned), PorousFood.restore(sample.save()).traffic(turned));
        }
    }

    @Test
    void rejectedAdvancesLeaveBothFaceLedgersUntouched() {
        var sample = passive(4, 0);
        sample.advance(1, BOTH.boundary(), CLOSED);
        var before = sample.save();
        assertThrows(IllegalArgumentException.class, () -> sample.advance(1200, BOTH.boundary(),
                Boundary.contact(350, 1e6)));
        assertArrayEquals(before, sample.save());
        assertThrows(IllegalArgumentException.class, () -> new FilmContact(20, 20, 1.01, .01, .2, 10, 10));
        assertThrows(IllegalArgumentException.class, () -> new FilmContact(20, 20, .5, .01, 0, 10, 10));
        assertThrows(IllegalArgumentException.class, () -> new FilmContact(20, 20, .5, -1, .2, 10, 10));
    }
}
