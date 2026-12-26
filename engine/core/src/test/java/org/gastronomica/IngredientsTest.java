package org.gastronomica;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.gastronomica.Component.*;
import static org.junit.jupiter.api.Assertions.*;

class IngredientsTest {
    private static final Ingredients BUILT_IN = Ingredients.builtIn();
    private static final String BRINE = "brine\t.97\t0\t0\t0\t0\t0\t0\t0\t.03\t0\t0"
            + "\t0\t0\t0\t7\t.0001\t1e-6\t1020\t0\t0\t0\t80";

    @Test
    void catalogueHasExclusiveMassPoolsAndNoReactionProducts() {
        for (Ingredient i : BUILT_IN.all().values()) {
            double total = 0;
            for (Component c : Component.values()) {
                double fraction = i.fraction(c);
                assertTrue(fraction >= 0 && fraction <= 1, i.id());
                if (!c.isInput()) assertEquals(0, fraction, i.id());
                total += fraction;
            }
            assertEquals(1, total, 1e-14, i.id());
        }
        assertEquals(1, BUILT_IN.get("salt").fraction(SALT));
        assertEquals(0, BUILT_IN.get("salt").fraction(MINERALS));
        assertEquals(0, BUILT_IN.get("milk").fraction(GLUCOSE));
        assertTrue(BUILT_IN.get("milk").fraction(LACTOSE) > 0);
        Ingredient flour = BUILT_IN.get("flour");
        double gluten = flour.fraction(PROTEIN) * flour.glutenFraction();
        assertTrue(gluten > .08 && gluten < .12);
        assertThrows(IllegalArgumentException.class, () -> BUILT_IN.get("missing"));
    }

    @Test
    void specificHeatIsMassWeightedInSIUnits() {
        var water = BUILT_IN.get("water");
        assertEquals(4180, water.specificHeatJPerKgK());
        var blend = plain(Map.of(WATER, .75, FAT, .25));
        assertEquals(.75 * 4180 + .25 * 2010, blend.specificHeatJPerKgK(), 1e-10);
    }

    @Test
    void filesCanExtendAnImmutableCatalogueWithoutAffectingOtherUsers(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("extra.tsv");
        Files.writeString(file, "# example\r\n\r\n" + Ingredients.header() + "\r\n" + BRINE);
        var extra = Ingredients.load(file);
        var joined = BUILT_IN.plus(extra);
        assertFalse(BUILT_IN.all().containsKey("brine"));
        assertEquals(0.03, joined.get("brine").fraction(SALT));
        assertEquals(0.97, joined.get("brine").fraction(WATER));
        assertThrows(UnsupportedOperationException.class, () -> joined.all().clear());
        assertThrows(IllegalArgumentException.class, () -> joined.plus(extra));
        assertThrows(IllegalArgumentException.class, () -> read(BRINE + "\n" + BRINE));
    }

    @Test
    void definitionsDefensivelyCopyAndCanonicalizeTheirInputs() {
        var source = new EnumMap<Component, Double>(Component.class);
        source.put(WATER, .97);
        source.put(SALT, .03);
        var definition = plain(source);
        source.clear();
        assertEquals(.97, definition.fraction(WATER));
        assertEquals(0, definition.fraction(STARCH));
        assertThrows(UnsupportedOperationException.class, () -> definition.fractions().put(WATER, 0.0));
        assertEquals(1, plain(Map.of(WATER, 1 - 1e-14)).fraction(WATER));
    }

    @Test
    void rejectOverlapsUnderfillsAndProcessedInputs() {
        assertThrows(IllegalArgumentException.class, () -> plain(Map.of(WATER, .9, PROTEIN, .11)));
        assertThrows(IllegalArgumentException.class, () -> plain(Map.of(WATER, .99)));
        assertThrows(IllegalArgumentException.class, () -> plain(Map.of(WATER, .5, FAT, .6, OTHER, -.1)));
        assertThrows(IllegalArgumentException.class, () -> plain(Map.of(WATER, Double.NaN)));
        for (Component product : List.of(CARAMEL, MAILLARD, ETHANOL, CO2)) {
            assertThrows(IllegalArgumentException.class, () -> plain(Map.of(product, 1.0)));
        }
    }

    @Test
    void rejectsMissingDataAmbiguousHeadersAndExtraColumns() {
        for (String malformed : List.of("", "# comment", Ingredients.header(),
                Ingredients.header().replace("GLUCOSE", "SUGAR") + "\n" + BRINE,
                Ingredients.header() + "\n" + BRINE + "\t", Ingredients.header() + "\nabc")) {
            assertThrows(IllegalArgumentException.class, () -> Ingredients.load(new StringReader(malformed)));
        }
    }

    @Test
    void rejectsInvalidNumbersPhysicalBoundsAndMissingParentMassWithLocation() {
        Map.ofEntries(
                Map.entry("id", "bad id"), Map.entry("particleSizeM", "0"),
                Map.entry("ph", "15"), Map.entry("densityKgM3", "-1000"),
                Map.entry("umami", "NaN"), Map.entry("fatMeltC", "Infinity"),
                Map.entry("bufferCapacity", "1e999"), Map.entry("denaturationC", "1e-999"),
                Map.entry("SALT", ""), Map.entry("MINERALS", ".05"),
                Map.entry("glutenFraction", ".1"), Map.entry("yeastFraction", ".01"),
                Map.entry("emulsifierFraction", ".02"), Map.entry("coagulableFraction", ".3")
        ).forEach((column, value) -> {
            var fields = BRINE.split("\t");
            fields[Arrays.asList(Ingredients.header().split("\t")).indexOf(column)] = value;
            var error = assertThrows(IllegalArgumentException.class,
                    () -> read(String.join("\t", fields)), column);
            assertTrue(error.getMessage().contains("line 2"), error::getMessage);
        });
    }

    private static Ingredients read(String rows) throws IOException {
        return Ingredients.load(new StringReader(Ingredients.header() + "\n" + rows));
    }

    private static Ingredient plain(Map<Component, Double> fractions) {
        return new Ingredient("plain", fractions, 0, 0, 0, 7, 0, 1e-6, 1000, 0, 0, 0, 80);
    }
}
