package org.gastronomica.lab.layers;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Reader for the CLI's unquoted, numeric CSV dialect. No engine or cinematic renderer
 * needed. Structural validation is distinct from verifying by replay.
 */
record Study(Path directory, boolean checked, Map<String, Double> config, Table ragu, Table white, Table pasta,
             Table cuts, Table transfer, Batch main, Batch reference) {

    static Study read(Path path) throws IOException {
        Path dir = path.toRealPath();
        boolean checked = verify(dir);
        var settings = new TreeMap<String, Double>();
        Path file = dir.resolve("config.txt");
        check(Files.size(file) < 8192, "Config too large");
        for (String line : Files.readAllLines(file)) {
            var pair = line.split("=", -1);
            check(pair.length == 2 && pair[0].matches("[a-zA-Z]+"), "Bad config entry");
            check(settings.put(pair[0], number(pair[1], "config.txt")) == null, "Duplicate config key");
        }
        check(settings.keySet().containsAll(Set.of("bake", "rest", "oven")), "Missing oven config");
        double end = settings.get("bake") + settings.get("rest");
        check(settings.get("bake") > 0 && settings.get("rest") >= 0 && end % 10 == 0, "Bad timeline");
        Table transfer = Table.read(dir, "transfer", "kind source sourceSHA256",
            "layer kind source sourceSeconds kg tempC waterKg fatKg mm cells");
        int size = 0;
        for (int i = 0; i < transfer.size(); i++) {
            double n = transfer.get(i, "cells");
            check(transfer.get(i, "layer") == i && n == (int)n && n > 0 && n <= 512, "Bad transfer geometry");
            size += (int)n;
        }
        check(size > 0 && size <= 4096, "Unsupported cell count");
        var cuts = Table.read(dir, "cuts", "piece", "piece lengthM widthM thicknessM kg");
        return new Study(dir, checked, Collections.unmodifiableMap(settings),
            prep(dir, "ragu"), prep(dir, "white"), prep(dir, "pasta"), cuts, transfer,
            Batch.read(dir, size, end, transfer, false), Batch.read(dir, size, end, transfer, true));
    }

    private static boolean verify(Path dir) throws IOException {
        Path sums = dir.resolve("SHA256SUMS");
        if (Files.notExists(sums)) return false; // Legacy research recordings are view-only.
        check(Files.size(sums) <= 4096, "Oversized manifest");
        var names = new TreeSet<>(List.of("white.csv", "ragu.csv", "pasta.csv", "config.txt", "cuts.csv",
            "ragu.gmst", "white.gmst", "cheese.gmst", "sheet0.gmst", "sheet1.gmst", "sheet2.gmst",
            "sheet3.gmst", "sheet4.gmst", "trim.gmst", "transfer.csv", "cells.csv", "cool.csv",
            "balance.csv", "cool-balance.csv"));
        StringBuilder observed = new StringBuilder();
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[65536];
            for (String name : names) {
                Path file = dir.resolve(name);
                check(Files.isRegularFile(file, java.nio.file.LinkOption.NOFOLLOW_LINKS)
                    && Files.size(file) <= 200_000_000, "Invalid study file " + name);
                try (var in = Files.newInputStream(file)) {
                    for (int n; (n = in.read(buffer)) != -1;) digest.update(buffer, 0, n);
                }
                observed.append(HexFormat.of().formatHex(digest.digest())).append("  ").append(name).append('\n');
            }
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
        check(observed.toString().equals(Files.readString(sums)), "SHA256SUMS mismatch");
        return true;
    }

    private static Table prep(Path dir, String id) throws IOException {
        Table t = Table.read(dir, id, "stage action",
            "t kg tempC water fat gel denatured hydration brown particleMm evapG panC viscosity work "
            + "thicknessMm lengthMm widthMm strain stress stage stirring liquidFatKg dispersed gluten "
            + "inputKg residualJ powerW proteinKg starchKg action");
        for (int i = 0; i < t.size(); i++) {
            check(t.get(i, "t") == i && t.get(i, "kg") > 0, "Invalid time or load in " + id);
        }
        return t;
    }

    private static void check(boolean condition, String message) throws IOException {
        if (!condition) throw new IOException(message);
    }

    private static double number(String value, String where) throws IOException {
        try {
            double d = Double.parseDouble(value);
            if (Double.isFinite(d)) return d;
        } catch (NumberFormatException ignored) {
            // Report source instead of echoing arbitrary field contents.
        }
        throw new IOException("Expected finite number in " + where);
    }

    /** Column-major storage. A text column is allowed only for identifiers. */
    static final class Table {
        private final Map<String, double[]> numbers = new HashMap<>();
        private final Map<String, String[]> labels = new HashMap<>();
        private final int rows;

        private Table(int n) {rows = n;}
        int size() {return rows;}
        double get(int i, String key) {return numbers.get(key)[i];}
        String text(int i, String key) {return labels.get(key)[i];}

        static Table read(Path dir, String name, String labels, String required) throws IOException {
            String filename = name + ".csv";
            Path file = dir.resolve(filename);
            check(Files.isRegularFile(file) && Files.size(file) <= 200_000_000, "Missing or large " + filename);
            int n = 0;
            try (var input = Files.newBufferedReader(file)) {
                check(input.readLine() != null, "Empty " + filename);
                while (input.readLine() != null) n++;
            }
            check(n >= 1 && n <= 600_000, "Unexpected row count in " + filename);
            Table t = new Table(n);
            Set<String> identifiers = Set.of(labels.split(" "));
            try (var input = Files.newBufferedReader(file)) {
                String[] keys = Objects.requireNonNull(input.readLine()).split(",", -1);
                Set<String> names = new HashSet<>(List.of(keys));
                check(keys.length <= 64 && names.size() == keys.length
                    && names.containsAll(List.of(required.split(" "))), "Incompatible header in " + filename);
                for (String key : keys) {
                    if (identifiers.contains(key)) t.labels.put(key, new String[n]);
                    else t.numbers.put(key, new double[n]);
                }
                for (int i = 0; i < n; i++) {
                    String line = input.readLine();
                    check(line != null && line.length() < 8192, "Missing or long row in " + filename);
                    String[] parts = line.split(",", -1);
                    check(parts.length == keys.length, "Invalid row width in " + filename);
                    for (int j = 0; j < keys.length; j++) {
                        String key = keys[j];
                        if (identifiers.contains(key)) {
                            check(parts[j].length() <= 96, "Long label in " + filename);
                            t.labels.get(key)[i] = parts[j];
                        } else t.numbers.get(key)[i] = number(parts[j], filename);
                    }
                }
                check(input.readLine() == null, "Recording changed during read");
            }
            return t;
        }
    }

    /** Frame-major storage. Cell number is the persistent material coordinate across time. */
    record Batch(Table cells, Table totals, int size) {
        int row(int frame, int cell) {return frame * size + cell;}
        int frames() {return totals.size();}
        double get(int frame, int cell, String key) {return cells.get(row(frame, cell), key);}
        double total(int frame, String key) {return totals.get(frame, key);}
        int probe(int frame, double height) {
            if (!(height >= 0 && height <= get(frame, size-1, "hiMm"))) return -1;
            for (int c = 0; c < size; c++) if (height < get(frame, c, "hiMm")) return c;
            return size-1;
        }
        double maxHeight() {
            double z = 0;
            for (int f = 0; f < frames(); f++) z = Math.max(z, get(f, size - 1, "hiMm"));
            return z;
        }

        static Batch read(Path dir, int size, double end, Table loads, boolean alternate) throws IOException {
            var totals = Table.read(dir, alternate ? "cool-balance" : "balance", "",
                "t kg meanC netEvapKg dishC residualKg residualJ");
            var cells = Table.read(dir, alternate ? "cool" : "cells", "kind",
                "t layer cell kind loMm hiMm kg tempC water fat gel hydration denatured brown melt peakC starchKg proteinKg");
            check(totals.size() == 1 + end / 10 && cells.size() == (long)totals.size()*size, "Incomplete frames");
            var result = new Batch(cells, totals, size);
            for (int f = 0; f < result.frames(); f++) {
                check(totals.get(f, "t") == f*10, "Irregular balance timeline");
                int c = 0;
                double mass = 0;
                double top = 0;
                for (int layer = 0; layer < loads.size(); layer++) {
                    for (int k = 0; k < loads.get(layer, "cells"); k++, c++) {
                        int i = result.row(f, c);
                        check(cells.get(i, "t") == f*10 && cells.get(i, "cell") == c
                            && cells.get(i, "layer") == layer
                            && cells.text(i, "kind").equals(loads.text(layer, "kind")),
                            "Inconsistent layer or cell sequence");
                        check(cells.get(i, "loMm") == top && cells.get(i, "hiMm") > top
                            && cells.get(i, "kg") > 0, "Inconsistent cell geometry");
                        top = cells.get(i, "hiMm");
                        mass += cells.get(i, "kg");
                    }
                }
                check(Math.abs(mass - totals.get(f, "kg")) < 1e-10, "Cell and total mass disagree");
            }
            return result;
        }
    }
}
