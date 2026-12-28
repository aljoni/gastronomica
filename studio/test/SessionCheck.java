package org.gastronomica.studio;

import org.gastronomica.Action;
import org.gastronomica.Environment;
import org.gastronomica.Ingredients;
import org.gastronomica.Mixture;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

import static java.nio.charset.StandardCharsets.UTF_8;

/** Headless regression checks. Give a scratch directory for the generated session and record. */
public final class SessionCheck {
    private static final int WORKTOP = 0, BOARD = 1, BOWL = 2, PAN = 3, OVEN = 4;

    private static void check(boolean value, String detail) {
        if (!value) throw new AssertionError(detail);
    }

    private static void balanced(Session s) {
        check(Math.abs(s.account().massErrorKg()) < 1e-9, "mass ledger");
        check(Math.abs(s.account().energyErrorJ()) < 1e-4, "energy ledger");
    }

    private static void same(Session a, Session b) {
        check(a.seconds() == b.seconds(), "clock");
        check(a.log().equals(b.log()), "actions");
        check(a.account().equals(b.account()), "accounts");
        for (int i = 0; i < Session.SLOTS.size(); i++) {
            check(java.util.Objects.equals(a.at(i), b.at(i)), "material " + i);
            check(a.name(i).equals(b.name(i)), "label " + i);
            check(a.stirring(i) == b.stirring(i), "stir " + i);
            check(a.target(i) == b.target(i), "temperature setting " + i);
        }
        balanced(a);
    }

    private static void rejected(Runnable attempt) {
        try {
            attempt.run();
            throw new AssertionError("Invalid operation was accepted");
        } catch (IllegalArgumentException expected) {
            // Expected validation or Core domain rejection.
        }
    }

    private static void badFile(Path file, byte[] bytes, boolean record) throws IOException {
        Files.write(file, bytes);
        try {
            if (record) Session.replay(file);
            else Session.load(file);
            throw new AssertionError("Invalid file was accepted");
        } catch (IOException expected) {
            // Expected parse or verification failure.
        }
    }

    private static Session concurrent(boolean singleStep) {
        var s = new Session();
        check(s.seconds() == 0 && s.log().isEmpty(), "blank launch");
        for (int i = 0; i < 5; i++)
            check(s.at(i) == null && !s.stirring(i) && s.target(i) == 20, "initial zone");
        s.verify();
        s.heat(PAN, 160);
        s.heat(OVEN, 180);
        s.add(PAN, "egg_white", 100, 20);
        s.stir(PAN, true);
        s.add(BOWL, "flour", 50, 20);
        s.add(BOWL, "water", 75, 20);
        s.split(BOWL, BOARD, 0.4);
        s.stir(BOWL, true);
        s.add(OVEN, "potato", 125, 20);
        s.add(WORKTOP, "tomato", 80, 12);
        check(Math.abs(s.at(BOARD).massKg() - 0.05) < 1e-12, "portion mass");
        check(s.at(BOARD).texture().equals(s.at(BOWL).texture()), "representative split");
        if (singleStep) for (int i = 0; i < 60; i++) s.advance(1);
        else s.advance(60);

        var egg = new Mixture().add(Ingredients.builtIn().get("egg_white"), 0.1, 20)
                .advance(60, new Environment(160, 5, 0.00012, 0.05), Action.STIR, 0.75);
        check(s.at(PAN).equals(egg.observe()), "independent direct Core evolution");
        check(s.at(PAN).temperatureC() > 75 && s.at(OVEN).temperatureC() > 35, "concurrent heating");
        check(s.at(BOWL).texture().hydration() > s.at(BOARD).texture().hydration(), "stir response");
        for (int i = 0; i < 5; i++) check(s.at(i).seconds() == 60, "concurrent clocks");
        s.stir(PAN, false);
        s.move(BOARD, BOWL);
        s.move(WORKTOP, BOARD);
        s.add(WORKTOP, "sugar", 8.25, 17.5);
        s.advance(7);
        check(s.at(WORKTOP).seconds() == 7 && s.at(PAN).seconds() == 67, "later import");
        check(s.name(BOWL).equals("flour + water"), "combined label");
        s.verify();
        balanced(s);
        return s;
    }

    private static void rollback(Path dir) throws IOException {
        var s = new Session();
        s.add(BOWL, "water", 100, 20);
        s.add(BOARD, "oil", 8, 20);
        s.heat(PAN, 160);
        s.add(PAN, "milk", 100, 20);
        s.add(OVEN, "egg", 100, 20);
        var before = dir.resolve("before.gstudio");
        var after = dir.resolve("after.gstudio");
        s.save(before);
        rejected(() -> s.split(BOWL, WORKTOP, 1));
        rejected(() -> s.split(BOWL, PAN, 0.5));
        rejected(() -> s.add(PAN, "yeast", 1, 20));
        rejected(() -> s.add(BOWL, "salt", Double.NaN, 20));
        rejected(() -> s.add(BOWL, "oil", 20, 20)); // Import succeeds, Blend rejects
        rejected(() -> s.move(BOARD, BOWL));
        rejected(() -> s.move(BOARD, BOARD));
        rejected(() -> s.heat(BOARD, 100));
        rejected(() -> s.heat(OVEN, 351));
        rejected(() -> s.stir(-1, true));
        rejected(() -> s.remove(WORKTOP));
        rejected(() -> s.advance(-5));
        rejected(() -> s.advance(120)); // milk crosses the unsupported lipid transition
        s.save(after);
        check(Files.mismatch(before, after) == -1, "rejections changed session bytes");
        same(s, Session.load(before));
        s.remove(PAN);
        s.advance(20);
        check(s.at(PAN) == null && s.account().exportedKg() > 0.1 - 1e-12, "export and recovery");
        s.verify();
        balanced(s);
    }

    // Recompute the outer checksum to exercise preflight and state verification independently.
    private static byte[] checksummed(String tsv) throws NoSuchAlgorithmException {
        String prefix = tsv.substring(0, tsv.lastIndexOf("# record_sha256\t"));
        var hash = MessageDigest.getInstance("SHA-256").digest(prefix.getBytes(UTF_8));
        return (prefix + "# record_sha256\t" + HexFormat.of().formatHex(hash) + "\n").getBytes(UTF_8);
    }

    private static void limits(Path file, String tsv) throws IOException, NoSuchAlgorithmException {
        var s = new Session();
        s.advance(Session.MAX_SECONDS - 1);
        rejected(() -> s.advance(2));
        s.advance(1);
        for (int i = 0; i < Session.MAX_ACTIONS; i++) s.stir(PAN, i % 2 == 0);
        rejected(() -> s.heat(PAN, 200));
        rejected(() -> s.advance(Integer.MAX_VALUE));
        check(s.target(PAN) == 20 && s.seconds() == Session.MAX_SECONDS, "limit rollback");
        s.save(file);
        same(s, Session.load(file));
        badFile(file, checksummed(tsv.replace("advance\t60", "advance\t1000000000")), true);
        badFile(file, checksummed(tsv.replace("advance\t60", "advance\t86400")
                .replace("\n60\t", "\n86400\t")), true);
        badFile(file, checksummed(tsv.replace("0\theat\tPan", "0\tstir\tPan\ttrue\n".repeat(512) + "0\theat\tPan")), true);
        badFile(file, new byte[256 * 1024 + 1], true);
        badFile(file, new byte[]{'G','S','A','1',127,-1,-1,-1}, false);
    }

    public static void main(String[] args) throws IOException, NoSuchAlgorithmException {
        if (args.length != 1) throw new IllegalArgumentException("Provide one sample output directory");
        Path dir = Files.createDirectories(Path.of(args[0]));
        Path scratch = Files.createTempDirectory(dir, "checks-");
        Path saved = dir.resolve("parallel.gstudio");
        Path record = dir.resolve("parallel.tsv");
        Path copy = scratch.resolve("copy.gstudio");
        var original = concurrent(false);
        var stepped = concurrent(true);
        same(original, stepped);
        original.save(saved);
        original.export(record);
        stepped.save(copy);
        check(Files.mismatch(saved, copy) == -1, "clock grouping affected saved bytes");
        var loaded = Session.load(saved);
        var replay = Session.replay(record);
        same(original, loaded);
        same(original, replay);
        replay.save(copy);
        check(Files.mismatch(saved, copy) == -1, "replayed checkpoint");
        loaded.heat(OVEN, 125);
        loaded.advance(30);
        loaded.save(dir.resolve("branch.gstudio"));
        check(loaded.seconds() == 97 && loaded.target(OVEN) == 125, "continued branch");
        same(original, Session.load(saved));
        same(loaded, Session.load(dir.resolve("branch.gstudio")));
        replay.heat(OVEN, 125);
        replay.advance(30);
        same(loaded, replay);

        Path invalid = scratch.resolve("damaged");
        var data = Files.readAllBytes(saved);
        badFile(invalid, java.util.Arrays.copyOf(data, data.length - 1), false);
        data[data.length - 1] ^= 1;
        badFile(invalid, data, false);
        var tsv = Files.readString(record, UTF_8);
        check(tsv.contains("egg_white"), "missing ingredient history");
        badFile(invalid, tsv.replace("egg_white", "water").getBytes(UTF_8), true);
        badFile(invalid, tsv.replace("0.10.0", "0.10.1").getBytes(UTF_8), true);
        badFile(invalid, checksummed(tsv.replace("egg_white", "water")), true);
        limits(invalid, tsv);
        rollback(scratch);
        for (String name : List.of("damaged", "copy.gstudio", "before.gstudio", "after.gstudio"))
            Files.delete(scratch.resolve(name));
        Files.delete(scratch);
        System.out.println("SessionCheck PASS — five concurrent stations, Core parity, stirring, rollback,"
                + " conservation, grouping, restore, replay, branching, limits and corruption rejection");
    }
}
