package org.gastronomica;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class MaterialProfilesTest {
    @TempDir Path dir;

    private MaterialProfiles parse(String tsv) throws IOException {
        return MaterialProfiles.load(Files.writeString(dir.resolve("materials.tsv"), tsv), Ingredients.builtIn());
    }

    private static final String HEADER = "id\ttemplate\tsource\tuncertainty\tPROTEIN\tFAT\tWATER\n";

    @Test
    void inheritanceReportsEveryFallbackAndClosesOnlyTheResidual() throws IOException {
        var profiles = parse(HEADER + "test\tchicken\ttrial\tprotein missing\t\t0.045\t0.7\n");
        var source = profiles.evidence().get("test");
        var entry = profiles.ingredients().get("test");
        assertTrue(source.inherited().containsAll(List.of("PROTEIN", "densityKgM3", "ph")));
        assertFalse(source.inherited().contains("WATER"));
        assertTrue(source.otherByDifference());
        assertEquals(.7, entry.fraction(Component.WATER));
        assertEquals(.045, entry.fraction(Component.FAT));
        var template = Ingredients.builtIn().get("chicken");
        double solids = template.fraction(Component.PROTEIN) + template.fraction(Component.MINERALS);
        assertEquals(1 - .7 - .045 - solids, entry.fraction(Component.OTHER), 1e-12);
        assertEquals(entry, Ingredients.load(new StringReader(profiles.toTsv())).get("test"));
        assertThrows(UnsupportedOperationException.class, () -> source.inherited().clear());
    }

    @Test
    void suppliedResidualAndExplicitZeroAreRespected() throws IOException {
        var profiles = parse("id\ttemplate\tsource\tuncertainty\tOTHER\tFAT\tWATER\n"
                + "custom\tchicken\ttrial\tassumed\t0.006\t0\t.8\n");
        assertEquals(0, profiles.ingredients().get("custom").fraction(Component.FAT));
        assertFalse(profiles.evidence().get("custom").otherByDifference());
    }

    @Test
    void noSilentRenormalizationOrUnknownNames() {
        String row = "test\tchicken\tx\tnote\t0.2\t0.03\t0.7\n";
        for (String s : List.of(HEADER + row + row, HEADER + row.replace("0.7", "0.9"),
                HEADER + row.replace("0.7", "-1"), HEADER + row.replace("note", ""),
                HEADER + row.replace("chicken", "absent"), HEADER.replace("FAT", "TYPO") + row,
                HEADER.replace("FAT", "WATER") + row, HEADER + row.replace("0.2", "NaN"))) {
            var ex = assertThrows(IllegalArgumentException.class, () -> parse(s));
            assertTrue(ex.getMessage().contains("line"));
        }
    }
}
