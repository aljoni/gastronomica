package org.gastronomica.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

class FilmStudiesTest {
    private record Result(int status, String output, String error) {}

    private static Result run(String... args) {
        var output = new ByteArrayOutputStream();
        var errors = new ByteArrayOutputStream();
        int code = Main.run(args, InputStream.nullInputStream(), new PrintStream(output, true, UTF_8),
                new PrintStream(errors, true, UTF_8));
        return new Result(code, output.toString(UTF_8), errors.toString(UTF_8));
    }

    @Test void studiesAreDiscoverableWithoutRunningOrOpeningAFile() {
        assertTrue(run("--help").output().contains("--study list"));
        Result list = run("--study", "list");
        assertEquals(0, list.status());
        assertEquals(list, run("--study", "--help"));
        for (String title : List.of("The Art of Scrambling", "Fire and Ice", "Breaking Apart", "food safety"))
            assertTrue(list.output().contains(title), title);
    }

    @Test void rejectInvalidRequestsBeforeCreatingAnOutput(@TempDir Path dir) {
        String out = dir.resolve("ignored").toString();
        assertEquals(2, run("--study", "none", out).status());
        assertEquals(2, run("--study", "egg", "--summary").status());
        assertEquals(2, run("--study", "mince", out, "--summary", "--more").status());
        assertEquals(2, run("--study", "mince", out, "--replay").status());
        assertEquals(1, run("--study", "fire", out, "--replay", dir.toString()).status());
        assertFalse(Files.exists(Path.of(out)));
    }

    @Test void rejectExistingOutputIncludingAnEmptyFolder(@TempDir Path dir) throws IOException {
        assertEquals(1, run("--study", "egg", dir.toString()).status());
        var protectedFile = Files.writeString(dir.resolve("control.csv"), "keep");
        assertEquals(1, run("--study", "fire", dir.toString()).status());
        assertEquals("keep", Files.readString(protectedFile));
        assertFalse(Files.exists(dir.resolve("SHA256SUMS")));
    }

    @Test void replayActuallyReadsTheBladeAndRejectsAWrongClock(@TempDir Path dir) throws IOException {
        for (String treatment : List.of("still", "pulse", "often")) {
            Path base = dir.resolve("mince-" + treatment);
            for (String suffix : List.of(".csv", "-groups.csv")) Files.createFile(Path.of(base + suffix));
            Files.writeString(Path.of(base + "-tool.csv"), "t,xM,zM,ux,uz,yM,widthM,lengthM\n1,0,0,1,0,.14,.064,.038\n");
        }
        Path out = dir.resolve("replay");
        Result replay = run("--study", "mince", out.toString(), "--summary", "--replay", dir.toString());
        assertEquals(1, replay.status());
        assertTrue(replay.error().contains("time base"));
        assertFalse(Files.exists(out.resolve("SHA256SUMS")));
    }

    @Test void matchedEggRunsIncludeRecordedMotionAndCompleteDigests(@TempDir Path dir) throws Exception {
        Path out = dir.resolve("whole egg");
        Result result = run("--study", "egg", out.toString(), "--summary");
        assertEquals(0, result.status(), result.error());
        List<String> manifest = Files.readAllLines(out.resolve("SHA256SUMS"));
        assertEquals(9, manifest.size());
        for (String entry : manifest) {
            String[] pair = entry.split("  ");
            Path file = out.resolve(pair[1]);
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file));
            assertEquals(pair[0], HexFormat.of().formatHex(digest));
        }
        List<String> still = Files.readAllLines(out.resolve("egg-still.csv"));
        List<String> often = Files.readAllLines(out.resolve("egg-often.csv"));
        assertEquals(2402, still.size());
        assertEquals(still.size(), often.size());
        List<String> header = List.of(still.getFirst().split(","));
        int turns = header.indexOf("turns");
        assertEquals("0", still.getLast().split(",")[turns]);
        assertTrue(Double.parseDouble(often.getLast().split(",")[turns]) > 0);
        assertEquals("120", often.get(1201).split(",")[0]);
        assertFalse(Files.exists(out.resolve("egg-often.f32")));
        try (var trajectory = Files.lines(out.resolve("egg-often-tool.csv"))) {
            assertEquals(240 * 50 + 2, trajectory.count());
        }
    }

    @Test void wokTrialsAreDiscoverableAndProtectPriorOutput(@TempDir Path dir) throws IOException {
        assertTrue(run("--help").output().contains("--wok list"));
        Result list = run("--wok", "list");
        assertEquals(0, list.status());
        assertEquals(list, run("--wok", "--help"));
        for (String item : List.of("Breath of the Wok", "toss", "still", "centre", "food safety"))
            assertTrue(list.output().contains(item), item);
        String out = dir.resolve("unused").toString();
        assertEquals(2, run("--wok", "invalid", out).status());
        assertEquals(2, run("--wok", "toss", out, "--summary").status());
        assertEquals(1, run("--wok", "still", out, dir.toString()).status());
        assertFalse(Files.exists(Path.of(out)));
        Path keep = Files.writeString(dir.resolve("still.csv"), "retain");
        assertEquals(1, run("--wok", "still", dir.toString()).status());
        assertEquals("retain", Files.readString(keep));
        assertFalse(Files.exists(dir.resolve("SHA256SUMS")));
    }

    @Test void wokReplayRequiresRecordedActionsAtTheCorrectTick(@TempDir Path dir) throws IOException {
        for (String suffix : List.of(".csv", ".f32", "-parcels.csv"))
            Files.createFile(dir.resolve("centre" + suffix));
        Files.writeString(dir.resolve("centre-actions.csv"),
                "tick,absorbedW,action,coatG,insert\n" + "1,1650,rest,0,0\n".repeat(3601));
        Path out = dir.resolve("check");
        Result result = run("--wok", "centre", out.toString(), dir.toString());
        assertEquals(1, result.status());
        assertTrue(result.error().contains("Action at 0"), result.error());
        assertFalse(Files.exists(out.resolve("SHA256SUMS")));
    }

    @Test void emptySteelRunMatchesTheFourFilmReferencesAndReplays(@TempDir Path dir) throws IOException {
        String out = dir.resolve("first run").toString();
        Result record = run("--wok", "centre", out);
        assertEquals(0, record.status(), record.error());
        String expected = """
                09fcdfdf26e1d04df55cf51d483e528acd9dad626c2cb33ac8a7ab6ffa943c25  centre-actions.csv
                77e04e33fa670de1c526c6a8c4edcd2a412206cf4518c9d507a335a1b1ccd647  centre-parcels.csv
                68ffdfb9c3b8bf22733e7beea52e6853f1bc585d4de6a6c3614a05fd0af2e018  centre.csv
                1367edf1d817a74ae7efae743ca4af3afefc0ddcb6cad6dafd677092c21ca85f  centre.f32
                """;
        assertEquals(expected, Files.readString(Path.of(out, "SHA256SUMS")));
        Path again = dir.resolve("second run");
        Result replay = run("--wok", "centre", again.toString(), out);
        assertEquals(0, replay.status(), replay.error());
        assertEquals(expected, Files.readString(again.resolve("SHA256SUMS")));
        assertTrue(replay.output().contains("Replay matched"));
    }
}
