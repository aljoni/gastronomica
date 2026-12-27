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
}
