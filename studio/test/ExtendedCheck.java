package org.gastronomica.studio;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;

import static java.nio.charset.StandardCharsets.UTF_8;

/** Use create and resume in separate JVMs. Exercises the actual Studio session boundary. */
public final class ExtendedCheck {
    private static final int PAN = 3, BOARD = 1, OVEN = 4;

    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    @FunctionalInterface interface Operation { void run() throws IOException; }
    private static void refuse(Operation op) throws IOException {
        try { op.run(); }
        catch (IOException | IllegalArgumentException | IllegalStateException expected) { return; }
        throw new AssertionError("Accepted unsupported operation");
    }

    private static Session start(boolean compact, int temp) {
        var s = new Session();
        if (compact) s.extend();
        s.add(OVEN, "water", 150, 40);
        s.heat(OVEN, 30);
        s.add(PAN, "egg", 100, 20);
        s.projectPan();
        s.heat(PAN, temp);
        return s;
    }

    private static void equal(Session a, Session b) {
        check(a.seconds() == b.seconds() && a.panAge() == b.panAge(), "Clock mismatch");
        check(a.bed().equals(b.bed()) && a.at(OVEN).equals(b.at(OVEN)), "Physical state differs");
        check(a.account().equals(b.account()), "Conservation history differs");
        check(a.log().equals(b.log()), "Intervention log differs");
    }

    private static void sample(Session s, Path file, String label) throws IOException {
        s.save(file);
        var a = s.account();
        check(Math.abs(a.massErrorKg()) < 1e-9 && Math.abs(a.energyErrorJ()) < 1e-4, "Balance");
        var r = s.bed();
        System.out.printf(Locale.ROOT, "%s\t%d\t%.12g\t%.12g\t%.12g\t%.12g\t%.12g\t%.12g\t%d%n",
                label, r.seconds(), r.massKg(), r.temperatureC(), s.at(OVEN).massKg(),
                s.at(OVEN).temperatureC(), a.massErrorKg(), a.energyErrorJ(), Files.size(file));
    }

    private static void hot(Session s) {
        s.advance(59);
        s.stroke(-83, 10, 83, -6);
        s.advance(391);
        s.heat(PAN, 220);
        s.advance(449);
    }

    private static void rest(Session s) {
        s.stroke(83, -6, -83, 10);
        s.advance(399);
        s.move(PAN, BOARD);
        s.advance(500);
    }

    private static void match(Session s, Path dir, String key) throws IOException {
        Path file = dir.resolve("check.gstudio");
        s.save(file);
        check(Files.mismatch(file, dir.resolve(key + ".gstudio")) == -1, "Continuation differs at " + key);
    }

    private static void create(Path dir) throws Exception {
        Files.createDirectory(dir);
        System.out.println("case\tspatial_s\tspatial_kg\tspatial_C\toven_kg\toven_C\tmass_error_kg\tenergy_error_J\tbytes");
        var a = start(false, 120);
        var b = start(true, 120);
        hot(a);
        hot(b);
        equal(a, b);
        Path original = dir.resolve("full.gstudio");
        sample(a, original, "full");
        refuse(() -> a.advance(1));
        equal(a, b);
        a.extend();
        refuse(() -> a.save(original));
        refuse(() -> a.export(dir.resolve("misleading.tsv")));
        refuse(() -> a.extend());
        sample(a, dir.resolve("switch.gstudio"), "switch");
        rest(a);
        rest(b);
        equal(a, b);
        sample(a, dir.resolve("board.gstudio"), "board");
        a.remove(BOARD);
        a.add(PAN, "egg", 70, 20);
        a.projectPan();
        a.advance(10);
        sample(a, dir.resolve("second.gstudio"), "second");
        var c = start(true, 53);
        c.advance(300);
        Path checkpoint = dir.resolve("warm.gstudio"), last = dir.resolve("warm-end.gstudio");
        sample(c, checkpoint, "warm");
        c.advance(6900);
        sample(c, last, "warm-end");
        check(Math.abs(Files.size(last) - Files.size(checkpoint)) <= 4, "Per-tick storage growth");
        var d = start(true, 20);
        d.addTin(10, 15, 15, 20, 24, 8);
        d.tinHeat(90);
        d.advance(2);
        d.save(dir.resolve("tin.gstudio"));
        refuse(() -> d.advance(899));
        match(d, dir, "tin");
        d.advance(4);
        d.save(dir.resolve("tin-end.gstudio"));
        var e = new Session();
        e.extend();
        e.advance(Session.MAX_SECONDS);
        refuse(() -> e.advance(1));
        e.verify();
        System.out.println("PASS Full/Extended equivalence, direct switch, concurrent activity, bounded storage, retained safeguards");
    }

    private static void resume(Path dir) throws Exception {
        var a = Session.load(dir.resolve("switch.gstudio"));
        check(a.extended() && a.spatialSecondsLeft() == Session.MAX_SECONDS - 900, "Mode or remaining time");
        refuse(() -> a.add(PAN, "water", 20, 20));
        match(a, dir, "switch");
        rest(a);
        match(a, dir, "board");
        var b = Session.load(dir.resolve("board.gstudio"));
        b.remove(BOARD);
        b.add(PAN, "egg", 70, 20);
        b.projectPan();
        b.advance(10);
        match(b, dir, "second");
        Session.load(dir.resolve("second.gstudio")).verify();
        var c = Session.load(dir.resolve("warm.gstudio"));
        for (int i = 0; i < 69; i++) c.advance(100);
        match(c, dir, "warm-end");
        var d = Session.load(dir.resolve("tin.gstudio"));
        d.advance(4);
        match(d, dir, "tin-end");
        var full = Session.load(dir.resolve("full.gstudio"));
        check(!full.extended() && full.spatialSecondsLeft() == 0, "Full mode lost");
        refuse(() -> full.save(dir.resolve("switch.gstudio")));
        var invalid = dir.resolve("invalid.bin");
        var bytes = Files.readAllBytes(dir.resolve("switch.gstudio"));
        Files.write(invalid, Arrays.copyOf(bytes, bytes.length - 1));
        refuse(() -> Session.load(invalid));
        bytes[16] ^= 1;
        Files.write(invalid, bytes);
        refuse(() -> Session.load(invalid));
        bytes[16] ^= 1;
        // Corrupt the saved conversion time, then recompute the checksum.
        var data = ByteBuffer.wrap(bytes);
        int headerLength = Short.toUnsignedInt(data.getShort(8));
        data.putLong(10 + headerLength, -1);
        var hash = MessageDigest.getInstance("SHA-256").digest(Arrays.copyOfRange(bytes, 8, bytes.length - 64));
        data.position(bytes.length - 64);
        data.put(HexFormat.of().formatHex(hash).getBytes(UTF_8));
        Files.write(invalid, bytes);
        refuse(() -> Session.load(invalid));
        data.putInt(4, Integer.MAX_VALUE);
        Files.write(invalid, bytes);
        refuse(() -> Session.load(invalid));
        System.out.println("PASS byte-identical fresh continuation, concurrent fine tin, elapsed clock and damaged-file rejection");
    }

    private static void bounds(Path dir) throws IOException {
        Files.createDirectory(dir);
        var s = new Session();
        s.extend();
        s.advance(1);
        for (int i = 0; i < Session.MAX_ACTIONS; i++) {
            s.add(BOARD, "water", 1, 20);
            s.advance(1);
        }
        Path original = dir.resolve("budget.gstudio");
        s.save(original);
        var r = Session.load(original);
        check(r.log().size() == 2 * Session.MAX_ACTIONS + 1, "Lost an action or interval");
        refuse(() -> r.stir(BOARD, true));
        match(r, dir, "budget");
        r.advance(1);
        r.verify();
        System.out.println("PASS full action budget retained at restoration, " + Files.size(original) + " bytes");

        var m = new Session();
        m.extend();
        m.add(2, "egg", 80, 20);
        m.stir(2, true);
        m.advance(30);
        m.stir(2, false);
        m.move(2, PAN);
        m.projectPan();
        m.advance(10);
        m.move(PAN, BOARD);
        m.heat(PAN, 240);
        m.add(PAN, "milk", 100, 20);
        // This candidate crosses a bulk lipid phase boundary without a fusion model.
        // Preserve the observed rejection and prove that neither station advances.
        m.save(dir.resolve("lipid.gstudio"));
        var blocked = Session.load(dir.resolve("lipid.gstudio"));
        refuse(() -> blocked.advance(10));
        match(blocked, dir, "lipid");
        m.remove(PAN);
        m.add(PAN, "water", 100, 20);
        Path saved = dir.resolve("reuse.gstudio");
        m.save(saved);
        var continued = Session.load(saved);
        m.advance(10);
        continued.advance(10);
        m.save(dir.resolve("reused.gstudio"));
        match(continued, dir, "reused");
        System.out.println("PASS bulk preparation, board rest and reuse of vacated pan");
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("Use create, resume or bounds with a test directory");
        switch (args[0]) {
            case "create" -> create(Path.of(args[1]));
            case "resume" -> resume(Path.of(args[1]));
            case "bounds" -> bounds(Path.of(args[1]));
            default -> throw new IllegalArgumentException("Use create, resume or bounds");
        }
    }
}
