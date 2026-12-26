package org.gastronomica;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;

import static org.gastronomica.Component.*;
import static org.junit.jupiter.api.Assertions.*;

/** Coupled engineering regressions, separate from the analytical and experimental scores. */
class SpatialScenariosTest {
    private static final Ingredients STOCK = Ingredients.builtIn();
    private static final Boundary PAN = Boundary.contact(215, 250);
    private static final Boundary ROOM = Boundary.air(25, 10, .9, .008, 1200);

    private static SpatialProfile cook(double dt, int cells, double thickness) {
        var m = new Mixture(new Parameters(dt, 1, 1, .06)).add(STOCK.get("beef"), .0437 * thickness / .019, 20);
        var grid = Geometry.slab(thickness, .081 * .026, cells);
        return SpatialFood.uniform(m, grid, Transport.defaults()).advance(280, PAN, ROOM)
                .advance(140, ROOM, PAN).observe();
    }

    private static double center(SpatialProfile p) {
        int mid = p.cells().size() / 2;
        return .5 * (p.cells().get(mid - 1).food().temperatureC() + p.cells().get(mid).food().temperatureC());
    }

    @Test
    void turningWithActiveTransformationsIsStableUnderTimeRefinement() {
        var ref = cook(.25, 38, .019);
        for (double step : List.of(.25, .5, 1., 2.)) {
            var p = cook(step, 38, .019);
            System.out.printf(Locale.ROOT, "Turn 38 cells, %.2f s, centre %.5f C, water %.6f g%n",
                    step, center(p), p.waterKg() * 1000);
            assertEquals(center(ref), center(p), .25);
            assertEquals(ref.massKg(), p.massKg(), 5e-5);
            assertEquals(0, p.balance().residualJ(), 1e-5);
        }
    }

    @Test
    void thickerCutHasCoolerCenterAtSameContactAndLoadingPerVolume() {
        var thick = cook(1, 76, .038);
        var thin = cook(1, 38, .019);
        assertTrue(center(thin) > center(thick));
        assertTrue(thick.cells().get(38).food().texture().denatured()
                < thin.cells().get(19).food().texture().denatured());
        assertTrue(thin.balance().boilingKg() > 0 && thick.balance().boilingKg() > 0);
    }

    @Test
    void insulatedHeterogeneousCellsRetainSolidsAndExchangeOnlyMobileWaterAndHeat() {
        var starchy = new Mixture().add(STOCK.get("flour"), .01, 25);
        var moist = new Mixture().add(STOCK.get("egg"), .01, 65);
        var p = SpatialFood.layers(List.of(starchy, moist), Geometry.slab(.002, .01, 2),
                new Transport(1e-9, 25000, 0, false)).advance(1200, Boundary.insulated(),
                Boundary.insulated()).observe();
        var a = p.cells().getFirst();
        var b = p.cells().getLast();
        assertTrue(a.food().kg(WATER) > starchy.observe().kg(WATER));
        assertTrue(b.food().kg(WATER) < moist.observe().kg(WATER));
        assertEquals(moist.observe().kg(FAT), b.food().kg(FAT));
        assertEquals(starchy.observe().kg(PROTEIN), a.food().kg(PROTEIN));
        assertNotEquals(a.conductivityWPerMK(), b.conductivityWPerMK());
        assertEquals(p.balance().initialJ(), p.balance().storedJ(), 1e-6);
        assertEquals(0, p.balance().residualKg(), 1e-11);
        assertEquals(0, p.balance().lowHeatJ());
        assertEquals(0, p.balance().highHeatJ());
    }
}
