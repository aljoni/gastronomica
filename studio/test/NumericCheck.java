package org.gastronomica.studio;

import org.gastronomica.CellularSlab.Reading;
import org.gastronomica.Kitchen;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;

import static java.lang.Math.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Headless JDK check of the grid choice, its effects and read-only migration of actual older files. */
public final class NumericCheck {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static void reject(Runnable operation) {
        try { operation.run(); }
        catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Unsupported operation succeeded");
    }

    @FunctionalInterface
    private interface FileOperation { void run() throws IOException; }

    private static void refuse(FileOperation operation) {
        try { operation.run(); }
        catch (IOException expected) { return; }
        throw new AssertionError("File operation should fail");
    }

    private static double height(Reading r) { return 1000 * r.layers().getLast().highM(); }

    private static void inspect(Reading r, int n, int seconds) {
        check(r.seconds() == seconds && r.layers().size() == n, "Tin time or mesh");
        check(abs(r.balance().massErrorKg()) < 1e-10 && abs(r.balance().energyErrorJ()) < 1e-5, "Tin balance");
        double z = 0;
        for (var l : r.layers()) {
            check(l.lowM() == z && l.highM() > z && Double.isFinite(l.highM()), "Cell extent");
            check(Double.isFinite(l.c()) && l.pressurePa() > 0 && Double.isFinite(l.pressurePa()), "Cell state");
            check(l.waterKg() >= 0 && l.support() >= 0 && l.support() <= 1, "Water or support");
            z = l.highM();
        }
    }

    // Integrate the two piecewise-constant profiles over their common physical depth.
    private record Difference(double temperatureK, double pressurePa, double support) {}
    private static Difference compare(Reading a, Reading b) {
        double depth = 0, heat = 0, pressure = 0, set = 0;
        for (var x : a.layers()) for (var y : b.layers()) {
            double dz = max(0, min(x.highM(), y.highM()) - max(x.lowM(), y.lowM()));
            depth += dz;
            heat += dz * abs(x.c() - y.c());
            pressure += dz * abs(x.pressurePa() - y.pressurePa());
            set += dz * abs(x.support() - y.support());
        }
        check(abs(depth * 1000 - min(height(a), height(b))) < 1e-10, "Unmatched overlap");
        return new Difference(heat / depth, pressure / depth, set / depth);
    }

    private static Session experiment(int layers, int hz) {
        var s = new Session();
        s.add(2, "water", 100, 20);
        s.advance(7);
        if (layers == 12) s.addTin(10, 15, 15, 20);
        else s.addTin(10, 15, 15, 20, layers, hz);
        check(s.tinLayers() == layers && s.tinHz() == hz, "Admitted pair");
        inspect(s.slab(), layers, 0);
        s.tinHeat(180);
        return s;
    }

    private static void comparison() {
        var standard = experiment(12, 4);
        var fine = experiment(24, 8);
        // Direct Core control, inaccessible via Session. Change only dt, then only the grid.
        var k = new Kitchen(1);
        var input = SpatialTin.admission(10, 15, 15, 20);
        k.apply(new Kitchen.Deform(input.id(), input.checkpoint(), 8, input.climate()));
        k.apply(new Kitchen.Expose("Tin", SpatialTin.climate(180)));
        for (int age : new int[]{600, 900}) {
            if (age == 900) {
                standard.tinHeat(20);
                fine.tinHeat(20);
                k.apply(new Kitchen.Expose("Tin", SpatialTin.climate(20)));
            }
            for (var s : new Session[]{standard, fine}) {
                s.advance(age - s.tinElapsedSeconds());
                check(s.seconds() == age + 7 && s.at(2).seconds() == age + 7, "Whole kitchen cadence");
                check(abs(s.account().massErrorKg()) < 1e-9 && abs(s.account().energyErrorJ()) < 1e-4,
                        "Kitchen balance");
                inspect(s.slab(), s.tinLayers(), age);
            }
            check(standard.at(2).equals(fine.at(2)), "Bulk state changed with tin resolution");
            k.advanceTo(age);
            Reading a = standard.slab(), b = k.body("Tin"), c = fine.slab();
            inspect(b, 12, age);
            for (var r : new Reading[]{a, b, c})
                System.out.printf(Locale.ROOT, "%d s %d/%d height %.6f mm, base %.6f C, top %.6f C, metal %.6f C%n",
                        age, r.layers().size(), r == a ? 4 : 8, height(r), r.layers().getFirst().c(),
                        r.layers().getLast().c(), r.tinC());
            System.out.println("Time only " + compare(a,b));
            System.out.println("Grid only " + compare(b,c));
            var difference = compare(a,c);
            System.out.println("Combined  " + difference);
            check(difference.temperatureK > 1e-3 && difference.pressurePa > 1e-3, "Missing spatial effect");
        }
        reject(() -> fine.advance(1));
        check(fine.tinElapsedSeconds() == 900 && fine.seconds() == 907, "Time limit");
    }

    private static void record(Path dir) throws Exception {
        var s = new Session();
        for (int[] pair : new int[][]{{12,8},{24,4},{24,0},{0,8},{48,16}})
            reject(() -> s.addTin(10, 15, 15, 20, pair[0], pair[1]));
        reject(() -> s.addTin(10, 15, 15, 31, 24, 8));
        check(s.slab() == null && s.tinLayers() == 12 && s.tinHz() == 4 && s.log().isEmpty(), "Failed admission");
        s.addTin(10, 15, 15, 20, 24, 8);
        s.tinHeat(180);
        s.advance(15);
        s.heat(3, 160);
        s.add(3, "milk", 100, 20);
        Path save = dir.resolve("fine.gstudio"), tsv = dir.resolve("fine.tsv"), copy = dir.resolve("copy.gstudio");
        s.save(save);
        s.export(tsv);
        reject(() -> s.addTin(10, 15, 15, 20));
        reject(() -> s.advance(120)); // Bulk lipid transition after the tin has begun evolving.
        s.save(copy);
        check(Files.mismatch(save, copy) == -1, "Failed operation changed the kitchen");
        var resumed = Session.load(save);
        var replay = Session.replay(tsv);
        for (var x : new Session[]{s, resumed, replay}) {
            check(!x.importedEarlier() && x.tinLayers() == 24 && x.tinHz() == 8, "Resolution after load");
            x.save(copy);
            check(Files.mismatch(save, copy) == -1, "Replay differs");
            x.remove(3);
            if (x == resumed) for (int i = 0; i < 10; i++) x.advance(1);
            else x.advance(10);
            x.verify();
            x.save(copy);
            if (x == s) Files.copy(copy, dir.resolve("continued.gstudio"));
            else check(Files.mismatch(copy, dir.resolve("continued.gstudio")) == -1, "Continuation differs");
        }
        String text = Files.readString(tsv);
        check(text.startsWith("# Gastronomica Studio\t0.1.7-preview\tGSR2\n") &&
                text.contains("# Clock_Hz\t1\n") && text.contains("# Tin\tCellularSlab\t24 layers\t8 Hz\t"), "Header");
        // Recompute the checksum to exercise the preset guard and the independent replay check.
        String body = text.substring(0, text.lastIndexOf("# record_sha256"));
        for (String preset : new String[]{"24 layers\t4 Hz", "12 layers\t4 Hz"}) {
            String changed = body.replace("24 layers\t8 Hz", preset);
            byte[] sha = MessageDigest.getInstance("SHA-256").digest(changed.getBytes(UTF_8));
            Path wrong = Files.writeString(dir.resolve("invalid.tsv"),
                    changed + "# record_sha256\t" + HexFormat.of().formatHex(sha) + "\n");
            refuse(() -> Session.replay(wrong));
        }
    }

    private static byte[] frame(Path path) throws IOException {
        try (var in = new DataInputStream(Files.newInputStream(path))) {
            in.readInt();
            in.skipNBytes(in.readInt());
            return in.readNBytes(in.readInt());
        }
    }

    private static void migrate(Path dir, int minor, Path save, Path tsv) throws IOException {
        String version = "0.1." + minor + (minor == 0 ? "-alpha" : "-preview");
        check(Files.readString(tsv).startsWith("# Gastronomica Studio\t" + version + "\t"), "Wrong fixture");
        var loaded = Session.load(save);
        var replay = Session.replay(tsv);
        Path migrated = dir.resolve(version + ".gstudio");
        for (var source : new Path[]{save, tsv}) {
            Path copy = Files.copy(source, Files.createTempDirectory(dir, "old-").resolve("renamed.data"));
            refuse(() -> loaded.save(copy));
            refuse(() -> replay.export(copy));
            check(Files.mismatch(copy, source) == -1, "Source changed");
        }
        for (var s : new Session[]{loaded, replay}) {
            check(s.importedEarlier() && s.importedAlpha() == (minor == 0), "Missing legacy flag");
            check(s.tinLayers() == 12 && s.tinHz() == 4, "Legacy resolution");
            s.verify();
            s.save(migrated);
            check(Arrays.equals(frame(save), frame(migrated)), "Core checkpoint changed during migration");
            check(!Session.load(migrated).importedEarlier(), "Save As retained old header");
        }
        System.out.println("PASS " + version + " save, TSV, identical Core bytes and overwrite protection");
    }

    // Additional local step rates in this test only. The public presets remain fixed.
    private static void stress(int flour, int water, int egg) {
        Reading previous = null;
        for (int[] pair : new int[][]{{12,4},{12,8},{24,8},{24,16}}) {
            int n = pair[0], hz = pair[1];
            var input = SpatialTin.admission(flour, water, egg, 30, n, n == 12 ? 4 : 8);
            var k = new Kitchen(1);
            k.apply(new Kitchen.Deform(input.id(), input.checkpoint(), hz, SpatialTin.climate(200)));
            k.advanceTo(840);
            Reading r = k.body("Tin");
            inspect(r, n, 840);
            System.out.printf(Locale.ROOT, "%d/%d/%d g, %d/%d, %.6f mm, %.6f g stored, %.6f K vs previous%n",
                    flour, water, egg, n, hz, height(r), 1000 * r.balance().storedKg(),
                    previous == null ? 0 : compare(previous, r).temperatureK);
            previous = r;
        }
    }

    private static void range() {
        int[][] inputs = {{10,15,15},{0,0,40},{0,10,50},{10,20,0},{10,50,0},{10,0,50},
                {30,20,0},{30,0,0},{15,0,15},{15,15,0},{0,15,15},{0,30,30},{30,30,0},{30,0,30}};
        int count = 0;
        double maxHeight = 0, maxTemperature = 0;
        for (int[] g : inputs) for (int start : new int[]{10,30}) for (int target : new int[]{20,200}) {
            Reading reference = null;
            for (int n : new int[]{12,24}) {
                var k = new Kitchen(1);
                k.apply(SpatialTin.admission(g[0], g[1], g[2], start, n, n == 12 ? 4 : 8));
                k.apply(new Kitchen.Expose("Tin", SpatialTin.climate(target)));
                k.advanceTo(840);
                var hot = k.body("Tin");
                inspect(hot, n, 840);
                k = Kitchen.restore(k.save());
                check(k.body("Tin").equals(hot), "Restart after heating");
                k.apply(new Kitchen.Expose("Tin", SpatialTin.climate(20)));
                k.advanceTo(900);
                inspect(k.body("Tin"), n, 900);
                check(Kitchen.restore(k.save()).body("Tin").equals(k.body("Tin")), "Restart after cooling");
                if (reference == null) reference = hot;
                else {
                    double dh = abs(height(hot) - height(reference));
                    double dt = compare(hot, reference).temperatureK;
                    maxHeight = max(maxHeight, dh);
                    maxTemperature = max(maxTemperature, dt);
                    System.out.printf(Locale.ROOT, "%s g %d to %d C |dh| %.6f mm |dT| %.6f K%n",
                            Arrays.toString(g), start, target, dh, dt);
                }
            }
            count++;
        }
        stress(0,15,15);
        stress(10,20,0);
        System.out.println("PASS " + count + " pairs, maxima at 840 s " + maxHeight + " mm, " + maxTemperature + " K");
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("--range")) { range(); return; }
        if (args.length != 1 && args.length != 7 && args.length != 9)
            throw new IllegalArgumentException("Provide a fresh output directory and optionally three or four save/TSV pairs");
        Path dir = Files.createDirectory(Path.of(args[0]));
        comparison();
        record(dir);
        for (int i = 0; i < (args.length - 1) / 2; i++)
            migrate(dir, i, Path.of(args[1 + 2*i]), Path.of(args[2 + 2*i]));
        System.out.println("PASS paired presets, shared clock, fields, replay, rejected edits, rollback and continuation");
    }
}
