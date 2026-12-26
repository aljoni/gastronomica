package org.gastronomica;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.gastronomica.Component.*;
import static org.junit.jupiter.api.Assertions.*;

/** Architectural invariants. A catalogue key must never select a rate or a flux. */
class MaterialIdentityTest {
    private static final Ingredients STOCK = Ingredients.builtIn();

    private static Ingredient with(Ingredient i, String key, Map<Component, Double> pools, double referenceC) {
        return new Ingredient(key, pools, i.glutenFraction(), i.yeastFraction(), i.emulsifierFraction(),
                i.ph(), i.bufferCapacity(), i.particleSizeM(), i.densityKgM3(), i.umami(),
                i.fatMeltC(), i.coagulableFraction(), referenceC);
    }

    private static Ingredient rename(Ingredient i, String key) {
        return with(i, key, i.fractions(), i.denaturationC());
    }

    private static Mixture load(Ingredient i) { return new Mixture().add(i, .004, 12); }

    private static PorousFood fry(Ingredient first, Ingredient second) {
        var m = MoistureMaterial.defaults();
        return PorousFood.layers(List.of(load(first), load(second)), Geometry.slab(.004, .002, 2),
                        Transport.defaults(), List.of(m, m)).deform(Deformation.isotropic(.5))
                .advance(240, Boundary.contact(240, 410), Boundary.air(22, 12, .9, .012, .45));
    }

    @Test void renamingBothLayersPreservesEveryCheckpointField() {
        var a = STOCK.get("egg_white");
        var b = STOCK.get("yolk");
        var reference = fry(a, b);
        var renamed = fry(rename(a, "beef"), rename(b, "unknown_layer"));
        var p = reference.observe();
        assertTrue(p.geometry().lengthM() < .004);
        assertTrue(p.cells().getFirst().food().texture().coagulated() > .1);
        assertTrue(p.cells().getFirst().food().kg(MAILLARD) > 0);
        assertArrayEquals(reference.save(), renamed.save());
        assertEquals(p.cells(), renamed.observe().cells());
    }

    @Test void sameIdDifferentReducingSubstrateChangesMaillardConversion() {
        var meat = STOCK.get("beef");
        var pools = new EnumMap<>(meat.fractions());
        // Swap 2 g/kg of unclassified solids for glucose. Preserve protein and total mass.
        pools.put(OTHER, pools.get(OTHER) - .002);
        pools.put(GLUCOSE, .002);
        var variant = with(meat, meat.id(), pools, meat.denaturationC());
        var dry = fry(meat, meat).observe().cells().getFirst().food();
        var reactive = fry(variant, variant).observe().cells().getFirst().food();
        assertTrue(dry.temperatureC() > 100);
        assertEquals(0, dry.kg(MAILLARD));
        assertTrue(reactive.kg(MAILLARD) > 0);
        assertEquals(.004 * .002, reactive.kg(MAILLARD) + reactive.kg(GLUCOSE) + reactive.kg(CARAMEL), 1e-15);
    }

    @Test void sameIdAndCompositionDifferentKineticsChangesBulkUnfolding() {
        var i = STOCK.get("egg_white");
        var shifted = with(i, i.id(), i.fractions(), i.denaturationC() + 10);
        var baseline = new Mixture().add(i, .03, 75).rest(120);
        var renamed = new Mixture().add(rename(i, "flour"), .03, 75).rest(120);
        var resistant = new Mixture().add(shifted, .03, 75).rest(120);
        assertArrayEquals(baseline.save(), renamed.save());
        assertTrue(baseline.observe().texture().denatured() > resistant.observe().texture().denatured());
    }

    @Test void mediumFactoryIsOnlyAPreset() {
        var preset = CookingMedium.butter(.015, 4);
        var c = preset.charge();
        var generic = CookingMedium.start(CookingMedium.Charge.from(rename(STOCK.get("butter"), "lipid_a"),
                .015, 4, c.onsetC(), c.clearC(), c.fusionJPerKg(), c.panAreaM2(), c.depthM(), c.panH()));
        var heated = preset.advance(60, 220, 22, .01);
        assertTrue(heated.evaporatedKg() > 0);
        assertArrayEquals(heated.save(), generic.advance(60, 220, 22, .01).save());
    }
}
