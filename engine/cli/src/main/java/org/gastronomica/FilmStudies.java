package org.gastronomica;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * CLI adapter for the original recording fixtures. It shares Core's Java package
 * for access to the experimental, package-private panel and bed implementations.
 */
public final class FilmStudies {
    private static final String USAGE =
            "gastronomica --study fire|egg|mince OUTPUT [--summary] [--replay PREVIOUS]";
    private static final String CATALOGUE = """
            fire    Fire and Ice             780 s   control and split, including 300 s off the plate
            mince   Breaking Apart           318 s   still, intermittent and frequent sweeps
            egg     The Art of Scrambling    240 s   primary comparison at 120 s, then extended
            """ + USAGE + """

            OUTPUT must be a new directory. Default runs include full binary fields.
            --summary records the same CSV observations without the binary fields.
            --replay repeats in a new directory and compares each file with PREVIOUS.
            Experimental simulations only. Do not use for food safety decisions.
            """;
    private static final List<String> SCHEDULES = List.of("still", "pulse", "often");

    private FilmStudies() {}

    /** Record one complete set of matched treatments, optionally verifying an earlier run. */
    public static void run(String[] args, PrintStream out) throws IOException {
        if (args.length < 1 || !args[0].equals("--study")) throw new IllegalArgumentException(USAGE);
        if (args.length == 1 || args.length == 2 && (args[1].equals("list") || args[1].equals("--help"))) {
            out.print(CATALOGUE);
            return;
        }
        if (args.length < 3 || !List.of("fire", "egg", "mince").contains(args[1]))
            throw new IllegalArgumentException(USAGE);
        String name = args[1];
        Path output = directory(args[2]);
        boolean full = args.length < 4 || !args[3].equals("--summary");
        int next = full ? 3 : 4;
        Path previous = null;
        if (args.length != next) {
            if (args.length != next + 2 || !args[next].equals("--replay"))
                throw new IllegalArgumentException(USAGE);
            previous = directory(args[next + 1]);
        }
        List<String> files = outputs(name, full);
        if (previous != null) {
            for (String file : files) {
                Path source = previous.resolve(file);
                if (!Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS))
                    throw new IOException("Missing replay file " + file);
                if (file.endsWith("-tool.csv") && Files.size(source) > 4L * 1024 * 1024)
                    throw new IOException("Unexpected trajectory size for " + file);
            }
        }
        Path parent = output.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        try {
            Files.createDirectory(output);
        } catch (FileAlreadyExistsException exists) {
            throw new IOException("Choose a new study directory. Already exists: " + output, exists);
        }
        try {
            if (name.equals("fire")) {
                Files.writeString(output.resolve("fields.txt"), Trial.FIELD + "\n");
                for (String treatment : List.of("control", "split")) {
                    out.println("Recording " + treatment);
                    new Trial(32, 40, .25, treatment.equals("control") ? 4 : -18, true, .5)
                            .record(output, treatment, full);
                }
            } else {
                for (String schedule : SCHEDULES) {
                    String stem = name + "-" + schedule;
                    out.println("Recording " + stem);
                    int period = switch (schedule) {
                        case "still" -> 0;
                        case "pulse" -> 24;
                        case "often" -> 4;
                        default -> throw new AssertionError(schedule);
                    };
                    new Study(name.equals("egg"), period, 7, 6, 1, .20, 1, full)
                            .run(output, stem, previous == null ? null : previous.resolve(stem + "-tool.csv"));
                }
            }
        } catch (ArithmeticException | IllegalStateException error) {
            throw new IOException("Numerical check failed: " + error.getMessage(), error);
        }
        // Publish the completion marker only after every requested comparison passed.
        var manifest = new StringBuilder();
        for (String file : files) {
            Path generated = output.resolve(file);
            if (previous != null && Files.mismatch(generated, previous.resolve(file)) != -1)
                throw new IOException("Replay differs from " + file);
            manifest.append(digest(generated)).append("  ").append(file).append('\n');
        }
        Files.writeString(output.resolve("SHA256SUMS"), manifest, StandardOpenOption.CREATE_NEW);
        if (previous != null) out.println("Replay matched " + files.size() + " files byte for byte.");
        out.println("Recorded " + name + " in " + output + ". Experimental model, no food safety assessment.");
    }

    private static Path directory(String token) {
        if (token.isBlank() || token.startsWith("--")) throw new IllegalArgumentException(USAGE);
        return Path.of(token);
    }

    private static List<String> outputs(String name, boolean full) {
        var files = new ArrayList<String>();
        if (name.equals("fire")) {
            files.add("fields.txt");
            for (String stem : List.of("control", "split")) {
                files.add(stem + ".csv");
                if (full) files.add(stem + ".f32");
            }
        } else {
            for (String schedule : SCHEDULES) {
                String stem = name + "-" + schedule;
                files.add(stem + ".csv");
                files.add(stem + "-tool.csv");
                files.add(stem + "-groups.csv");
                if (full) {
                    files.add(stem + "-depth.f32");
                    files.add(stem + ".f32");
                }
            }
        }
        return files.stream().sorted().toList();
    }

    private static String digest(Path file) throws IOException {
        try (var input = Files.newInputStream(file)) {
            var hash = MessageDigest.getInstance("SHA-256");
            var buffer = new byte[65536];
            for (int count; (count = input.read(buffer)) >= 0;) hash.update(buffer, 0, count);
            return HexFormat.of().formatHex(hash.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }
}
