package org.gastronomica;

import java.util.List;
import java.util.Map;
import org.gastronomica.oil.OilTransfer.Meniscus;
import org.gastronomica.oil.OilTransfer.Oil;
import org.gastronomica.oil.OilTransfer.Texture;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OilPanTest {
    private static final Ingredient PROBE = new Ingredient("probe",
            Map.of(Component.WATER, .8, Component.STARCH, .2), 0, 0, 0, 7, 0, .001, 1000, 0, 0, 0, 80);
    private static final Boundary AIR = Boundary.air(22, 10, .9, .008, 1200);
    private static final double DT = .125;

    private static PorousFood slab(double area) {
        return PorousFood.uniform(new Mixture().add(PROBE, 4 * area, 22),
                Geometry.slab(.004, area, 16), Transport.defaults(), MoistureMaterial.defaults());
    }

    private static PanPool plate(double kg) {
        var dry = PanPool.empty(180).finite(700, 900, 2.5);
        if (kg == 0) return dry;
        return dry.add(CookingMedium.start(CookingMedium.Charge.from(
                Ingredients.builtIn().get("oil"), kg, 22, -20, -1, 0, .040, .0001, 250)));
    }

    private static OilPan.Model model(boolean contact, double permeability, double pitDepth) {
        return new OilPan.Model(new Oil(917, .02), new Meniscus(5e-6, .03, 0),
                new Texture(new Meniscus(1e-4, .03, 0), 2e-4, pitDepth),
                permeability, .001, .0001, 310, .17, 250, 0, contact);
    }

    private static OilPan run(double kg, OilPan.Model m) {
        return new OilPan(plate(kg), List.of(slab(.01)), m, 22, AIR, AIR);
    }

    private static void check(OilPan p, double initialOil) {
        var b = p.read();
        var r = p.region(0);
        assertTrue(b.panKg() >= 0 && r.surfaceKg() >= 0 && r.absorbedKg() >= 0);
        assertTrue(r.absorbedKg() <= 917 * r.availableM3() + 1e-15);
        assertEquals(r.absorbedKg(), r.grossInKg() - r.expelledKg(), 1e-14);
        assertEquals(initialOil, b.panKg() + r.surfaceKg() + r.absorbedKg(), 1e-14);
        assertEquals(.040 + initialOil, r.totalKg() + b.panKg() + b.outKg(), 1e-12);
        assertEquals(0, b.lipidResidualKg(), 1e-14);
        assertEquals(0, b.residualKg(), 1e-12);
        assertEquals(0, b.residualJ(), 1e-6);
        assertEquals(0, r.host().balance().residualJ(), 1e-6);
    }

    @Test void dryContactMatchesBareSlabThenBothFacesCoolWithoutOil() {
        var p = run(0, model(true, 1e-16, 5e-5));
        var ref = slab(.01);
        for (boolean lift : new boolean[]{false, true}) {
            ref.advance(DT, lift ? AIR : Boundary.contact(180, 310), AIR);
            p.advance(DT, lift);
            assertEquals(ref.observe(), p.region(0).host());
            check(p, 0);
        }
    }

    @Test void fullyWetFirstTickHasOnlyPlateToOilHeatTransfer() {
        // Both oil and food start at room temperature. No exposed-face losses.
        var p = new OilPan(plate(.004), List.of(slab(.01)), model(true, 1e-16, 0),
                22, Boundary.insulated(), AIR);
        p.advance(DT, false);
        double q = DT * 250 * .040 * (180 - 22);
        assertEquals(22 + q / (.004 * 2010), p.read().oilC(), 1e-10);
        assertEquals(22, p.region(0).host().meanC(), 1e-10);
        assertEquals(900 * DT, p.read().electricityJ());
        assertEquals((700 * 180 + 900 * DT - q + DT * 2.5 * 22) / (700 + DT * 2.5),
                p.read().plateC(), 1e-10);
        check(p, .004);
    }

    @Test void impermeablePartialFilmLiftsOnlyTheWettedPitVolumeOnce() {
        var p = run(.001, model(true, 0, 5e-5));
        double wet = .001 / (917 * .040 * .0001);
        double expected = wet * .01 * (Math.PI / 4) * 5e-5 * 917;
        for (int i = 0; i < 160; ++i) p.advance(DT, false);
        assertTrue(p.region(0).availableM3() > 0);
        assertEquals(0, p.read().surfaceKg());
        for (int i = 0; i < 40; ++i) {
            p.advance(DT, true);
            assertEquals(expected, p.read().surfaceKg(), 1e-15);
            assertEquals(0, p.read().absorbedKg());
            check(p, .001);
        }
    }

    @Test void contactAndPostLiftIngressDrawFromDifferentFiniteDonors() {
        for (boolean contact : new boolean[]{false, true}) {
            var p = run(.004, model(contact, 1e-16, 5e-5));
            for (int i = 0; i < 480; ++i) {
                p.advance(DT, false);
                assertEquals(0, p.read().surfaceKg());
                check(p, .004);
            }
            var before = p.read();
            assertEquals(contact, before.absorbedKg() > 0);
            assertTrue(before.outKg() > 0);
            p.advance(DT, true);
            var lifted = p.read();
            assertTrue(lifted.surfaceKg() > 0);
            for (int i = 0; i < 80; ++i) {
                p.advance(DT, true);
                assertEquals(lifted.panKg(), p.read().panKg());
                assertEquals(before.electricityJ(), p.read().electricityJ());
                check(p, .004);
            }
            assertTrue(p.read().absorbedKg() > lifted.absorbedKg());
            assertTrue(p.read().surfaceKg() < lifted.surfaceKg());
            assertTrue(p.region(0).host().cells().stream().allMatch(c -> c.food().kg(Component.FAT) == 0));
        }
    }

    @Test void deepPitsCannotCollectMoreThanEachFootprintsShareOfTheDonor() {
        var p = new OilPan(plate(.001), List.of(slab(.006), slab(.034)),
                model(false, 0, .001), 22, AIR, AIR);
        p.advance(DT, true);
        assertEquals(0, p.read().panKg(), 1e-15);
        assertEquals(.00015, p.region(0).surfaceKg(), 1e-15);
        assertEquals(.00085, p.region(1).surfaceKg(), 1e-15);
        assertEquals(0, p.read().residualJ(), 1e-6);
        assertEquals(0, p.read().residualKg(), 1e-12);
    }

    @Test void unstableLiftRollsBackFoodFilmAndClockAndAllowsContactRetry() {
        var p = run(.004, model(true, 1e-16, 5e-5));
        p.advance(DT, false);
        var before = p.read();
        var food = p.region(0);
        assertThrows(IllegalArgumentException.class, () -> p.advance(1, true));
        assertEquals(before, p.read());
        assertEquals(food, p.region(0));
        p.advance(DT, false);
        p.advance(DT, true);
        assertThrows(IllegalStateException.class, () -> p.advance(DT, false));
        assertEquals(3 * DT, p.read().seconds());
        check(p, .004);
    }

    @Test void rejectsDuplicateSlabsOverbookingAndNonLiquidCharges() {
        var m = model(true, 1e-16, 5e-5);
        var a = slab(.01);
        assertThrows(IllegalArgumentException.class, () -> new OilPan(plate(.001), List.of(a, a), m, 22, AIR, AIR));
        assertThrows(IllegalArgumentException.class, () ->
                new OilPan(plate(.001), List.of(a, slab(.031)), m, 22, AIR, AIR));
        assertThrows(IllegalArgumentException.class, () ->
                new OilPan(plate(0).add(CookingMedium.butter(.004, 22)), List.of(a), m, 22, AIR, AIR));
    }
}
