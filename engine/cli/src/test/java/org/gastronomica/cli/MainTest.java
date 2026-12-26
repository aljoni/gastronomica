package org.gastronomica.cli;

import org.gastronomica.Boundary;
import org.gastronomica.Component;
import org.gastronomica.Geometry;
import org.gastronomica.Ingredients;
import org.gastronomica.Mixture;
import org.gastronomica.MoistureProfile;
import org.gastronomica.Observation;
import org.gastronomica.SpatialProfile;
import org.gastronomica.Transport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

class MainTest {
    private record Result(int status, String out, String err) {}

    private static Result run(String input, String... options) {
        var output = new ByteArrayOutputStream();
        var errors = new ByteArrayOutputStream();
        int status = Main.run(options, new ByteArrayInputStream(input.getBytes(UTF_8)),
                new PrintStream(output, true, UTF_8), new PrintStream(errors, true, UTF_8));
        return new Result(status, output.toString(UTF_8), errors.toString(UTF_8));
    }

    @ParameterizedTest(name = "{0}.gastro")
    @ValueSource(strings = {"bread", "long-proof", "batter", "unkneaded", "unleavened", "overheated", "caramel",
            "emulsion", "separation", "sauce", "thin-sauce", "stew", "freeze-thaw"})
    void publishedExamplesPrintBalancedInspections(String name) throws IOException {
        String script = example(name);
        var result = run(script, "--json", "-");
        assertEquals(0, result.status(), result.err());
        var lines = result.out().lines().toList();
        var inspections = script.lines().map(String::strip).filter(l -> l.matches("inspect\\s+.*")).count();
        assertEquals(inspections + 1, lines.size());
        assertTrue(lines.getLast().startsWith("{\"label\":\"final\","));
        var residual = Pattern.compile("\"residualKg\":([^,]+),");
        for (String line : lines) {
            var match = residual.matcher(line);
            assertTrue(match.find());
            assertEquals(0.0, Double.parseDouble(match.group(1)), 1e-10, line);
        }
    }

    @Test
    void explicitInspectionsUsePersistentThermalBoundaryAndAlwaysIncludeFinal() {
        String script = """
                # water with no evaporation
                add water 0.2 20
                inspect start
                env 95 10 0 0
                rest 60    # advance once
                inspect warm water
                stir 60 1
                """;
        var result = run(script, "-");
        assertEquals(0, result.status(), result.err());
        // Analytical Newton cooling for 0.2 kg water. Same environment spans both intervals.
        assertTrue(result.out().contains("[\"start\"]  0.00 s   0.200000 kg   bulk 20.00"));
        assertTrue(result.out().contains("[\"warm water\"]  60.00 s   0.200000 kg   bulk 58.41"));
        assertTrue(result.out().contains("[\"final\"]  120.00 s   0.200000 kg   bulk 77.15"));
    }

    @Test
    void streamedJsonEscapesLabelsAndIncludesAllReadingGroupsInStableOrder() {
        String script = """
                add water 0.6 20
                add flour 1 20
                add yeast .01 20
                stir 30 0.8
                inspect café "a" \\ b\tc
                knead 180 1
                rest 1800
                grind 1 1
                """;
        var result = run(script, "--json", "--step", ".5", "-");
        assertEquals(0, result.status(), result.err());
        assertEquals(result, run(script, "--json", "--step", ".5", "-"));
        var lines = result.out().lines().toList();
        assertEquals(2, lines.size());
        assertTrue(lines.getFirst().startsWith("{\"label\":\"café \\\"a\\\" \\\\ b\\u0009c\","));
        var last = lines.getLast();
        assertTrue(last.startsWith("{\"label\":\"final\","));
        assertTrue(last.contains("\"seconds\":2011.0,"));
        assertTrue(last.endsWith("}"));
        for (var type : List.of(Observation.class, Observation.Ledger.class,
                Observation.Sensory.class, Observation.Texture.class)) {
            for (var field : type.getRecordComponents()) assertTrue(last.contains("\"" + field.getName() + "\":"));
        }
        for (var c : Component.values()) assertTrue(last.contains("\"" + c + "\":"));
        assertFalse(last.contains("NaN"));
        assertFalse(last.contains("Infinity"));
    }

    @Test
    void fileScenarioAcceptsExternalIngredientsAndSeparatesWaterAndFat(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("test.gastro");
        Files.writeString(file, "add brine .5 20\nadd oil .25 20\ndrain .125\nskim .125\n");
        Path extra = dir.resolve("extra.tsv");
        Files.writeString(extra, Ingredients.header() + "\n"
                + "brine\t.97\t0\t0\t0\t0\t0\t0\t0\t.03\t0\t0\t0\t0\t0\t7\t.0001\t1e-6\t1020\t0\t0\t0\t80\n");
        var result = run("", "--json", "--ingredients", extra.toString(), file.toString());
        assertEquals(0, result.status(), result.err());
        assertTrue(result.out().contains("\"massKg\":0.5,"));
        assertTrue(result.out().contains("\"SALT\":0.015,"));
        assertTrue(result.out().contains("\"drainedKg\":0.125,"));
        assertTrue(result.out().contains("\"skimmedKg\":0.125,"));
        assertEquals(2, run("", file.toString()).status());
        assertEquals(1, run("", dir.resolve("absent").toString()).status());
    }

    @Test
    void requestsWithNoMaterialUnknownCommandsAndBadUnitsFailAtSourceLine() {
        for (String invalid : List.of("rest 1", "add unknown 1 20", "add milk 1", "heat 90",
                "env 20 1 .1 55", "add oil 1 20 extra", "inspect   # missing label", "stir 5 NaN",
                "grind 1 1.5", "add salt .5kg 30", "knead 1 -2", "add water 1e-999 20")) {
            var result = run("# beginning\n\n " + invalid, "-");
            assertEquals(2, result.status(), invalid);
            assertTrue(result.err().contains("stdin: line 3:"), result.err());
            assertTrue(result.out().isEmpty());
        }
        var partial = run("add water 1 15\ninspect prior\ndrain 2\n", "--json", "-");
        assertEquals(2, partial.status());
        assertTrue(partial.out().contains("prior"));
        assertFalse(partial.out().contains("final"));
    }

    @Test
    void optionsAreCheckedBeforeReading() {
        assertEquals(0, run("", "--help").status());
        assertEquals(2, run("").status());
        assertEquals(2, run("", "--json", "--json", "-").status());
        assertEquals(2, run("", "--ingredients").status());
        assertEquals(2, run("", "--step", "0", "-").status());
        assertEquals(2, run("", "--unknown", "-").status());
        assertEquals(2, run("", "-", "-").status());
        assertEquals(2, run("# comment only", "-").status());
    }

    @Test
    void reportUsesDetachedObservations() {
        var m = new Mixture().add(Ingredients.builtIn().get("water"), 1, 10);
        var before = m.observe();
        m.drain(.4);
        assertTrue(Report.json("sample", before).contains("\"massKg\":1.0,"));
        assertTrue(Report.json("sample", m.observe()).contains("\"massKg\":0.6,"));
    }
    @Test void movingSlabExportsPhysicalCoordinatesAndStructure() throws IOException {
        var script = example("structure/albumen");
        var result = run(script, "--json", "-");
        assertEquals(0, result.status(), result.err());
        var last = result.out().lines().toList().getLast();
        for (String key : List.of("surfaceA", "surfaceB", "facePositionsM", "structure", "gel", "decomposition"))
            assertTrue(last.contains("\"" + key + "\":"));
        var width = Pattern.compile("\"lengthM\":([^,]+)").matcher(last);
        assertTrue(width.find());
        assertTrue(Double.parseDouble(width.group(1)) < .005);
        assertNotEquals(0, run("deform .5 0\n", "--json", "-").status());
        assertNotEquals(0, run(script.replace("deform .5", "deform 1.2"), "--json", "-").status());
    }

    private static String example(String name) throws IOException {
        try (var resource = MainTest.class.getResourceAsStream("/" + name + ".gastro")) {
            assertNotNull(resource, name);
            return new String(resource.readAllBytes(), UTF_8);
        }
    }

    @ParameterizedTest(name = "spatial/{0}.gastro")
    @ValueSource(strings = {"bread", "thin", "thick", "one-sided", "insulated", "sphere", "drying",
            "sear", "unturned", "slow", "prolonged", "joint"})
    void spatialExamplesPublishWholeProfilesWithBalances(String name) throws IOException {
        String script = example("spatial/" + name);
        var result = run(script, "--json", "-");
        assertEquals(0, result.status(), result.err());
        var lines = result.out().lines().toList();
        assertEquals(1 + script.lines().filter(l -> l.startsWith("inspect ")).count(), lines.size());
        assertTrue(lines.getLast().startsWith("{\"label\":\"final\","));
        for (String line : lines) {
            assertFalse(line.contains("NaN"));
            assertFalse(line.contains("Infinity"));
            var count = Pattern.compile("\"cells\":([0-9]+)").matcher(line);
            assertTrue(count.find());
            assertEquals(Integer.parseInt(count.group(1)), Pattern.compile("\"food\":").matcher(line).results().count());
            String balance = line.substring(line.lastIndexOf("\"balance\":"));
            assertEquals(0, numericField(balance, "residualKg"), 1e-10);
            assertEquals(0, numericField(balance, "residualJ"), 1e-5);
        }
        if (name.equals("drying")) {
            assertTrue(numericField(lines.getLast(), "waterKg") < numericField(lines.getFirst(), "waterKg"));
        }
    }

    private static double numericField(String json, String key) {
        var match = Pattern.compile("\"" + key + "\":([-+0-9.Ee]+)").matcher(json);
        assertTrue(match.find(), key);
        return Double.parseDouble(match.group(1));
    }

    private static final String SLAB = "add chicken .105 12\ngrid slab .01 .01 5\n";

    @Test
    void porousIsExplicitAndReportsSeparateDrainAndVaporChannels() {
        String script = SLAB + """
                # Comments do not break adjacency
                porous
                inspect initial
                face both air 60 24 0 .004 100
                drain low on
                rest 20
                inspect low
                drain both on
                drain low off
                face both insulated
                inspect high
                drain high off
                rest 10
                """;
        var result = run(script, "--json", "-");
        assertEquals(0, result.status(), result.err());
        assertEquals(result, run(script, "--json", "-"));
        var lines = result.out().lines().toList();
        assertEquals(4, lines.size());
        assertTrue(lines.getFirst().contains("\"drainLow\":false,\"drainHigh\":false"));
        assertTrue(lines.get(1).contains("\"drainLow\":true,\"drainHigh\":false"));
        assertTrue(lines.get(2).contains("\"drainLow\":false,\"drainHigh\":true"));
        var last = lines.getLast();
        assertTrue(last.contains("\"mode\":\"porous\""));
        assertTrue(last.contains("\"drainLow\":false,\"drainHigh\":false"));
        assertEquals(30, numericField(last, "seconds"));
        for (var field : MoistureProfile.class.getRecordComponents()) {
            assertTrue(last.contains("\"" + field.getName() + "\":"), field.getName());
        }
        for (var field : MoistureProfile.Cell.class.getRecordComponents()) {
            assertTrue(last.contains("\"" + field.getName() + "\":"), field.getName());
        }
        assertEquals(5, Pattern.compile("\"associatedKg\":").matcher(last).results().count());
        String balance = last.substring(last.lastIndexOf("\"balance\":"));
        assertTrue(numericField(balance, "evaporatedKg") > 0);
        assertEquals(0, numericField(balance, "residualKg"), 1e-10);
        assertEquals(0, numericField(balance, "residualJ"), 1e-5);
        assertFalse(last.contains("NaN"));
        assertFalse(last.contains("Infinity"));
        var legacy = run(SLAB + "rest 1", "--json", "-");
        assertEquals(0, legacy.status(), legacy.err());
        assertFalse(legacy.out().contains("\"mode\""));
        assertFalse(legacy.out().contains("\"associatedKg\""));
    }

    @Test
    void coldSurfaceTakesUpVaporOnlyInHumidAir() {
        String start = SLAB + "porous\nface high air 20 10 0 .004 ";
        var humid = run(start + "1800\nrest 2", "--json", "-");
        var dry = run(start + "100\nrest 2", "--json", "-");
        assertEquals(0, humid.status(), humid.err());
        assertEquals(0, dry.status(), dry.err());
        assertTrue(numericField(humid.out(), "condensedKg") > 0);
        assertEquals(0, numericField(dry.out(), "condensedKg"));
        assertTrue(numericField(humid.out(), "waterKg") > numericField(dry.out(), "waterKg"));
        assertTrue(numericField(humid.out(), "meanC") > numericField(dry.out(), "meanC"));
    }

    @Test
    void externalMaterialControlsDripAndSurvivesRestart(@TempDir Path dir) throws IOException {
        Path material = Files.writeString(dir.resolve("muscle test.properties"), """
                # Exploratory mechanical water release
                permeabilityM2=3e-17
                """);
        Path checkpoint = dir.resolve("sample.gmst");
        String command = "face both contact 75 250\ndrain both on\nrest 300";
        var fixed = run(SLAB + "porous\n" + command, "--json", "-");
        assertEquals(0, fixed.status(), fixed.err());
        assertEquals(0, numericField(fixed.out(), "dripKg"));
        var custom = run(SLAB + "porous " + material + "\nsave " + checkpoint + "\n" + command, "--json", "-");
        assertEquals(0, custom.status(), custom.err());
        assertEquals(3e-17, numericField(custom.out(), "permeabilityM2"));
        assertTrue(numericField(custom.out(), "dripKg") > 0);
        assertEquals(0, numericField(custom.out().substring(custom.out().lastIndexOf("\"balance\":")), "evaporatedKg"));
        assertTrue(numericField(custom.out(), "waterKg") < numericField(fixed.out(), "waterKg"));
        Files.writeString(material, "unknownKey=0\n");
        assertEquals(custom, run("restore " + checkpoint + "\n" + command, "--json", "-"));
        var invalid = run(SLAB + "porous " + material, "-");
        assertEquals(2, invalid.status());
        assertTrue(invalid.err().contains("line 3:"));
        assertTrue(invalid.err().contains("unknownKey"));
    }

    @Test
    void radialDrainOnlyOnOuterFaceAndTextShowsPhysicalUnits() {
        String sphere = "add potato .035 20\ngrid sphere .02 6\nporous\n";
        var ok = run(sphere + "drain high on\nrest 1\ndrain both off\n", "-");
        assertEquals(0, ok.status(), ok.err());
        for (var heading : List.of("porous SPHERE", "associated (g)", "mobile (g)", "vapour (Pa)",
                "evaporated", "condensed", "drip", "residual")) {
            assertTrue(ok.out().contains(heading), heading);
        }
        for (String command : List.of("drain both on", "drain low on", "face low contact 70 30")) {
            var invalid = run(sphere + command, "-");
            assertEquals(2, invalid.status());
            assertTrue(invalid.err().contains("line 4: Radial"), invalid.err());
        }
    }

    @Test
    void porousMustImmediatelyFollowProjectionAndNeverResetsElapsedTime() {
        for (String invalid : List.of("porous", "add potato .1 10\nporous", SLAB + "rest 1\nporous",
                SLAB + "inspect a\nporous", SLAB + "face low insulated\nporous",
                SLAB + "porous\nporous", SLAB + "drain high on",
                SLAB + "porous\ndrain 0.1", SLAB + "porous\ndrain middle on",
                SLAB + "porous\ndrain both true", SLAB + "porous\nadd water .1 20")) {
            var result = run(invalid, "-");
            assertEquals(2, result.status(), invalid);
            assertTrue(result.err().contains("line " + invalid.lines().count() + ":"), result.err());
        }
    }

    @Test
    void checkpointResumeMatchesWholeRunForAllThreeModes(@TempDir Path dir) throws IOException {
        for (String magic : List.of("GMST", "GSPT", "GAST")) {
            String start = switch (magic) {
                case "GMST" -> SLAB + "porous\n";
                case "GSPT" -> SLAB;
                default -> "add chicken .105 12\n";
            };
            String forcing = switch (magic) {
                case "GMST" -> "face both contact 78 230\ndrain high on\n";
                case "GSPT" -> "face high contact 78 230\n";
                default -> "env 78 2 0 0\n";
            };
            var checkpoint = dir.resolve("state for " + magic);
            String first = start + forcing + "rest 7\n";
            var written = run(first + "save " + checkpoint, "--step", ".25", "-");
            assertEquals(0, written.status(), written.err());
            assertEquals(magic, new String(Files.readAllBytes(checkpoint), 0, 4, UTF_8));
            var resumed = run("restore " + checkpoint + "\n" + forcing + "rest 12\n", "--json", "-");
            var whole = run(first + "rest 12\n", "--step", ".25", "--json", "-");
            assertEquals(0, resumed.status(), resumed.err());
            assertEquals(whole, resumed, magic);
            if (magic.equals("GMST")) {
                var restored = run("restore " + checkpoint, "--json", "-");
                assertTrue(restored.out().contains("\"drainLow\":false,\"drainHigh\":false"));
                assertEquals(0, numericField(restored.out(), "convectionWPerM2K"));
                assertEquals(7, numericField(restored.out(), "seconds"));
            }
        }
    }

    @Test
    void invalidCheckpointAndIoErrorsHaveLineNumbersAndSaveNeverOverwrites(@TempDir Path dir) throws IOException {
        var file = Files.writeString(dir.resolve("broken"), "GMSTbroken");
        for (String invalid : List.of("restore", "restore " + file,
                "add water .1 15\nrestore " + file, "save " + file, SLAB + "porous\nsave")) {
            var result = run(invalid, "-");
            assertEquals(2, result.status(), invalid);
            assertTrue(result.err().contains("line " + invalid.lines().count() + ":"), result.err());
        }
        for (String error : List.of("restore " + dir.resolve("absent"), SLAB + "porous " + dir.resolve("missing"),
                "add water .1 15\nsave " + file)) {
            var result = run(error, "-");
            assertEquals(1, result.status(), result.err());
            assertTrue(result.err().contains("line " + error.lines().count() + ":"), result.err());
        }
        assertEquals("GMSTbroken", Files.readString(file));
    }

    @Test
    void gridResetsClockAndBoundaryAndExportsLocalAndGlobalState() {
        String script = """
                add potato .030 20
                env 70 2 0 0
                rest 10
                inspect bulk
                transport 5e-10 10000 .5 off
                grid cylinder .01 .09 5
                inspect start
                face high full 90 20 95 0 .001 1500 100
                rest 10
                inspect heated
                face high insulated
                rest 20
                """;
        var result = run(script, "--json", "--step", ".5", "-");
        assertEquals(0, result.status(), result.err());
        assertEquals(result, run(script, "--json", "--step", ".5", "-"));
        var lines = result.out().lines().toList();
        assertEquals(4, lines.size());
        assertFalse(lines.getFirst().contains("\"geometry\""));
        assertEquals(0, numericField(lines.get(1), "seconds"));
        assertTrue(lines.get(1).contains("\"kind\":\"CYLINDER\""));
        assertTrue(lines.get(1).contains("\"transformations\":false"));
        assertTrue(lines.get(1).contains("\"thermalDiffusivityM2PerS\":"));
        assertTrue(lines.get(1).contains("\"moisture\":"));
        assertTrue(lines.get(2).contains("\"fluxWPerM2\":100.0"));
        for (var type : List.of(SpatialProfile.class, SpatialProfile.Cell.class, SpatialProfile.Balance.class,
                Geometry.class, Transport.class, Boundary.class, Observation.class)) {
            for (var field : type.getRecordComponents()) {
                assertTrue(lines.getLast().contains("\"" + field.getName() + "\":"), field.getName());
            }
        }
        assertEquals(30, numericField(lines.getLast(), "seconds"));
        assertEquals(0, numericField(lines.getLast(), "lowHeatJ"));
        double inputJ = numericField(lines.get(2), "highHeatJ");
        assertTrue(inputJ > 0);
        assertEquals(inputJ, numericField(lines.getLast(), "highHeatJ"));
    }

    @Test
    void textProfilesListCoordinatesAndPhysicalUnits() {
        var result = run("add potato .108 20\ngrid slab .01 .01 2\nface both contact 80 250\nrest 5", "-");
        assertEquals(0, result.status(), result.err());
        assertTrue(result.out().contains("SLAB   2 cells"));
        assertTrue(result.out().contains("x (mm)"));
        assertTrue(result.out().contains("2.500"));
        assertTrue(result.out().contains("7.500"));
        assertTrue(result.out().contains("residual"));
    }

    @Test
    void spatialGrammarRejectsInvalidAndAmbiguousRequestsOnTheOffendingLine() {
        for (String invalid : List.of("grid", "grid cone .02 4", "grid sphere .02 1",
                "grid slab .01 .01 2.5", "grid cylinder .01 .01", "face both insulated",
                "transport .1 10 0 on", "transport 0 0 0 true")) {
            var result = run("add potato .108 20\n" + invalid, "-");
            assertEquals(2, result.status(), invalid);
            assertTrue(result.err().contains("stdin: line 2:"), result.err());
        }
        for (String invalid : List.of("add salt .01 20", "env 20 10 0 0", "transport 0 0 0 on",
                "grid sphere .03 4", "stir 1 .3", "knead 1 .3", "grind 1 .3", "drain .001", "skim .001",
                "face low contact 80 300", "face both air 90 10 0 .001 0", "face side insulated",
                "face high air 30", "face high full 100 50 100 .8 0 0 100")) {
            var result = run("add potato .108 20\ngrid sphere .03 4\n" + invalid, "-");
            assertEquals(2, result.status(), invalid);
            assertTrue(result.err().contains("stdin: line 3:"), result.err());
            assertTrue(result.out().isEmpty());
        }
    }

    @Test
    void stripExampleRespondsToTurnAndKeepsThePhysicalInventories() throws IOException {
        String script;
        try (var resource = MainTest.class.getResourceAsStream("/laminate.strip")) {
            assertNotNull(resource);
            script = new String(resource.readAllBytes(), UTF_8);
        }
        var result = run(script, "--strip", "-");
        assertEquals(0, result.status(), result.err());
        var rows = result.out().lines().toList();
        assertEquals(4, rows.size());
        assertEquals(.015168, numericField(rows.getFirst(), "massKg"), 1e-12);
        assertEquals(1, numericField(rows.getFirst(), "supported"), 1e-10);
        var before = rows.get(1);
        var after = rows.get(2);
        assertTrue(before.contains("\"turned\":false"));
        assertTrue(after.contains("\"turned\":true"));
        assertEquals(numericField(before, "massKg"), numericField(after, "massKg"));
        assertEquals(numericField(before, "seconds"), numericField(after, "seconds"));
        assertNotEquals(numericField(before, "supported"), numericField(after, "supported"), 1e-5);
        assertTrue(rows.getLast().contains("\"onPan\":false"));
        assertEquals(70, numericField(rows.getLast(), "seconds"));
        assertTrue(numericField(rows.getLast(), "lipidKg") > 0);
        for (String row : rows) {
            assertEquals(18, Pattern.compile("\"faceA\":").matcher(row).results().count());
            var residuals = Pattern.compile("\"residual(Kg|J)\":([-+0-9.Ee]+)").matcher(row);
            int count = 0;
            while (residuals.find()) {
                assertEquals(0, Double.parseDouble(residuals.group(2)), residuals.group(1).equals("J") ? 1e-6 : 1e-10);
                count++;
            }
            assertEquals(2 * (18 + 1), count);
        }
    }

    private static final String STRIP = """
            strip .1 .004 5 9.81 .3 .67
            lane .03 12000 83000 0 .15 .08 0 .00025
            layer chicken .012 8 8 3e-17
            """;

    @Test
    void stripFinitePlateChargeAndTurnSurviveCheckpoint(@TempDir Path dir) {
        var file = dir.resolve("strip checkpoint");
        String first = STRIP + "start finite 160 310 600 0 0\nbutter .015 4\nrest 2\nturn\n";
        String more = "rest 1\nplate 110 250\nremove\nreturn\nrest 1";
        var saved = run(first + "save " + file, "--strip", "-");
        assertEquals(0, saved.status(), saved.err());
        assertTrue(numericField(saved.out(), "panC") < 160);
        var resumed = run("restore " + file + "\n" + more, "--strip", "-");
        assertEquals(0, resumed.status(), resumed.err());
        assertEquals(run(first + more, "--strip", "--json", "-"), resumed);
        assertEquals(1, run(first + "save " + file, "--strip", "-").status());
    }

    @Test
    void stripDryAndOneWayKeepSeparateModesAndRejectInvalidCommands() {
        var dry = run(STRIP + "start dry 170 310\nrest 1", "--strip", "--step", ".1", "-");
        assertEquals(0, dry.status(), dry.err());
        assertTrue(dry.out().contains("\"pool\":null"));
        assertTrue(dry.out().contains("\"feedback\":true"));
        var control = run(STRIP + "start oneway 170 310", "--strip", "-");
        assertEquals(0, control.status(), control.err());
        assertTrue(control.out().contains("\"feedback\":false"));
        for (String bad : List.of("start unknown 170 310", "start pool 180", "start dry 170 310\nbutter .01 4",
                "start dry 170 310\nturn now", "layer egg .02 8 -1 0", "strip .1 .01 1 9.81 .2 .67")) {
            var wrong = run(STRIP + bad, "--strip", "-");
            assertEquals(2, wrong.status(), bad);
            assertTrue(wrong.err().contains("line " + (STRIP + bad).lines().count() + ":"), wrong.err());
        }
    }
}
