package org.gastronomica.studio;

import org.gastronomica.CellularSlab;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/** JDK-only integration tests. Supply an output directory and optionally an alpha save and its TSV. */
public final class SpatialCheck {
    private static void check(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }

    private static void same(Session a, Session b) {
        check(a.seconds() == b.seconds(), "kitchen clock");
        check(a.log().equals(b.log()), "action history");
        check(a.account().equals(b.account()), "kitchen ledger");
        check(Objects.equals(a.slab(), b.slab()), "thermal layers");
        check(a.tinTarget() == b.tinTarget(), "tin exposure");
        check(a.tinElapsedSeconds() == b.tinElapsedSeconds(), "tin clock");
        for (int i = 0; i < Session.SLOTS.size(); i++) {
            check(Objects.equals(a.at(i), b.at(i)), "material " + i);
            check(a.name(i).equals(b.name(i)), "station label " + i);
            check(a.stirring(i) == b.stirring(i), "mechanical setting " + i);
            check(a.target(i) == b.target(i), "boundary " + i);
        }
    }

    private static void reject(Runnable attempt) {
        try {
            attempt.run();
            throw new AssertionError("Operation should fail");
        } catch (IllegalArgumentException expected) {
            // Validation or Core domain rejection.
        }
    }

    private static void balanced(Session s) {
        var a = s.account();
        check(Math.abs(a.massErrorKg()) < 1e-9 && Math.abs(a.energyErrorJ()) < 1e-4, "kitchen residual");
        var b = s.slab().balance();
        check(Math.abs(b.massErrorKg()) < 1e-9 && Math.abs(b.energyErrorJ()) < 1e-4, "column residual");
    }

    private static void inspect(CellularSlab.Reading r) {
        check(r.layers().size() == 12, "depth resolution");
        double depth = 0;
        for (var l : r.layers()) {
            check(l.lowM() == depth && l.highM() > depth && Double.isFinite(l.c()), "physical layer bounds");
            depth = l.highM();
        }
        System.out.printf(java.util.Locale.ROOT, "%.0f s, depth %.3f mm, base %.3f °C, top %.3f °C, tin %.3f °C%n",
                r.seconds(), depth * 1000, r.layers().getFirst().c(), r.layers().getLast().c(), r.tinC());
    }

    private static void failures(Path dir) throws IOException {
        var s = new Session();
        reject(() -> s.tinHeat(25));
        reject(() -> s.addTin(0, 40, 0, 20));
        reject(() -> s.addTin(5, 5, 5, 20));
        reject(() -> s.addTin(30, 30, 30, 20));
        reject(() -> s.addTin(-1, 30, 20, 20));
        reject(() -> s.addTin(0.5, 20, 20, 20));
        reject(() -> s.addTin(Double.NaN, 20, 20, 20));
        reject(() -> s.addTin(15, 15, 15, 31));
        check(s.slab() == null && s.log().isEmpty() && s.account().inputKg() == 0, "failed admission");
        s.addTin(10, 15, 15, 20);
        s.tinHeat(180);
        s.advance(15);
        s.heat(3, 160);
        s.add(3, "milk", 100, 20);
        Path before = Files.createTempFile(dir, "spatial-before-", ".gstudio");
        Path after = Files.createTempFile(dir, "spatial-after-", ".gstudio");
        try {
            s.save(before);
            reject(() -> s.addTin(10, 10, 10, 20));
            reject(() -> s.tinHeat(19));
            reject(() -> s.tinHeat(201));
            reject(() -> s.split(3, 5, 0.5));
            reject(() -> s.advance(120)); // unsupported milk transition several ticks after admission
            s.save(after);
            check(Files.mismatch(before, after) == -1, "rolled back state changed");
            same(s, Session.load(before));
            s.remove(3);
            s.advance(10);
            s.verify();
        } finally {
            Files.deleteIfExists(before);
            Files.deleteIfExists(after);
        }
    }

    private static void migration(Path dir, Path oldSave, Path oldRecord) throws IOException {
        var s = Session.load(oldSave);
        var t = Session.replay(oldRecord);
        check(s.importedAlpha() && t.importedAlpha(), "missing alpha marker");
        same(s, t);
        Path copy = Files.createTempFile(dir, "alpha-copy-", ".gstudio");
        try {
            for (Path source : new Path[]{oldSave, oldRecord}) {
                Files.copy(source, copy, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                try {
                    if (source == oldSave) s.save(copy);
                    else t.export(copy);
                    throw new AssertionError("Old file overwritten");
                } catch (IOException expected) {
                    check(Files.mismatch(copy, source) == -1, "alpha file changed");
                }
            }
        } finally {
            Files.deleteIfExists(copy);
        }
        double time = s.seconds();
        s.addTin(15, 20, 0, 20);
        s.tinHeat(170);
        s.advance(5);
        check(s.seconds() == time + 5 && s.slab().seconds() == 5, "alpha continuation");
        s.verify();
        Path migrated = dir.resolve("migrated.gstudio");
        s.save(migrated);
        var restored = Session.load(migrated);
        check(!restored.importedAlpha(), "migrated session version");
        same(s, restored);
        System.out.println("SpatialCheck alpha import and overwrite protection PASS");
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 1 && args.length != 3)
            throw new IllegalArgumentException("Provide a sample directory and optionally an alpha session and record");
        Path dir = Files.createDirectories(Path.of(args[0]));
        Path save = dir.resolve("tin.gstudio");
        Path record = dir.resolve("tin.tsv");
        var s = new Session();
        s.add(2, "water", 100, 20);
        s.advance(7);
        var initial = s.account();
        s.addTin(10, 15, 15, 20);
        var cold = s.slab();
        check(cold.seconds() == 0 && s.tinTarget() == 20, "cold tin");
        check(Math.abs(s.account().inputKg() - initial.inputKg() - cold.balance().storedKg()) < 1e-12,
                "duplicate admission");
        check(Math.abs(s.account().inputJ() - initial.inputJ() - cold.balance().storageJ()) < 1e-8,
                "admitted energy");
        inspect(cold);
        s.tinHeat(180);
        s.advance(600);
        var hot = s.slab();
        inspect(hot);
        check(s.at(2).seconds() == 607 && hot.seconds() == 600 && s.seconds() == 607, "shared clock");
        check(Math.abs(hot.layers().getFirst().c() - hot.layers().getLast().c()) > 1, "thermal gradient");
        check(hot.layers().getLast().highM() != cold.layers().getLast().highM(), "changing geometry");
        balanced(s);
        s.save(save);
        s.export(record);
        var copy = Session.load(save);
        var replay = Session.replay(record);
        same(s, copy);
        same(s, replay);
        s.tinHeat(20);
        copy.tinHeat(20);
        replay.tinHeat(20);
        s.advance(300);
        for (int i = 0; i < 30; i++) copy.advance(10);
        replay.advance(300);
        same(s, copy);
        same(s, replay);
        inspect(s.slab());
        check(s.slab().tinC() < hot.tinC(), "cooling");
        reject(() -> s.advance(1));
        same(s, copy);
        balanced(s);
        s.verify();
        failures(dir);
        if (args.length == 3) migration(dir, Path.of(args[1]), Path.of(args[2]));
        System.out.println("SpatialCheck PASS — shared clock, inventory, layer geometry, cooling, restart, replay and rollback");
    }
}
