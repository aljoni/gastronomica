package org.gastronomica.studio;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Run from the source root with a fresh scratch path and the path to the
 * original Studio 0.1.7 showcase Capture folder. Inputs are read-only.
 */
public final class ReplayCheck {
    private static final int BOARD = 1, BOWL = 2, PAN = 3, OVEN = 4;
    private final Path out;
    private int matches;

    private ReplayCheck(Path scratch) throws IOException {
        out = Files.createDirectory(scratch);
    }

    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    private static void balance(Session s) {
        check(Math.abs(s.account().massErrorKg()) < 1e-9, "mass imbalance at " + s.seconds());
        check(Math.abs(s.account().energyErrorJ()) < 1e-4, "energy imbalance at " + s.seconds());
    }

    // This compares actions, Kitchen bytes, accounts and the entire spatial extension.
    private void same(Session actual, Path expected) throws IOException {
        balance(actual);
        Path copy = out.resolve("comparison.gstudio");
        actual.save(copy);
        long difference = Files.mismatch(copy, expected);
        check(difference == -1, expected + " diverged at byte " + difference);
        matches++;
    }

    private Path keep(Session s, String name) throws IOException {
        Path path = out.resolve(name + ".gstudio");
        s.save(path);
        return path;
    }

    private void showcase(Path capture) throws IOException {
        Path fork = capture.resolve("Admission/Fork.gstudio");
        for (String name : List.of("Fork", "Cream", "Control")) {
            boolean cream = name.equals("Cream");
            int end = name.equals("Fork") ? 51 : 100;
            Path folder = capture.resolve(end == 51 ? "Admission" : cream ? "Return" : "Control");
            Path original = folder.resolve(name + ".gstudio");
            var s = Session.replay(Path.of("studio/examples", name + ".tsv"));
            same(s, original);
            var film = new ReplayTimeline(s);
            check(film.duration() == end, name + " length");
            for (int tick = 0; tick <= end; tick++) {
                Session frame = film.at(tick);
                check(frame.seconds() == tick, name + " clock");
                balance(frame);
                boolean moving = tick == 50 || (end == 100 && (tick == 51 || tick == 72));
                var stroke = film.stroke(tick, .375);
                check(moving == (stroke != null), name + " blade at " + tick);
                if (moving) check(stroke.phase() == .375, "stroke phase");
                if (tick == 51) same(frame, cream ? capture.resolve("Admission/Dosed.gstudio") : fork);
                if (tick == 52) same(frame, folder.resolve("Swept.gstudio"));
                if (tick == end) same(frame, original);
            }
            // Repeat using the original binary instead of the public examples.
            var fromBinary = new ReplayTimeline(Session.load(original));
            same(fromBinary.at(end), original);
            same(fromBinary.before(51), fork);
            same(fromBinary.at(51), cream ? capture.resolve("Admission/Dosed.gstudio") : fork);
            same(fromBinary.at(0), keep(film.at(0), name + "-opening"));
            same(fromBinary.at(end), original);
            if (cream) {
                // Continue from the instant BEFORE the pour and replay only the strokes.
                // The edited branch must now match the separately captured control.
                var branch = film.before(51);
                for (int tick : new int[]{51, 72}) {
                    var stroke = film.stroke(tick, .5);
                    branch.advance(tick - (int) branch.seconds());
                    branch.stroke(stroke.x0(), stroke.z0(), stroke.x1(), stroke.z1());
                }
                branch.advance(27);
                Path branched = keep(branch, "no-pour-branch");
                same(Session.load(branched), capture.resolve("Control/Control.gstudio"));
                same(film.at(100), original);
            }
            same(s, original);
            System.out.println("PASS " + name + " TSV, binary, ticks 0–" + end + ", seeks and exact states");
        }
    }

    private void stirring() throws IOException {
        Session s = new Session();
        s.add(BOWL, "flour", 50, 20);
        s.add(BOWL, "water", 75, 20);
        s.split(BOWL, BOARD, .4);
        s.stir(BOWL, true);
        s.add(PAN, "egg_white", 100, 20);
        s.heat(PAN, 160);
        s.stir(PAN, true);
        s.add(OVEN, "potato", 125, 20);
        s.heat(OVEN, 180);
        Path initial = keep(s, "bulk-start");
        s.advance(15);
        Path middle = keep(s, "bulk-middle");
        s.advance(45);
        Path before = keep(s, "bulk-60-before");
        check(s.at(BOWL).texture().hydration() > s.at(BOARD).texture().hydration(), "stir effect");
        s.stir(PAN, false);
        s.stir(BOWL, false);
        s.heat(PAN, 100);
        s.move(BOARD, BOWL);
        Path after = keep(s, "bulk-60-after");
        s.advance(5);
        s.remove(BOWL);
        s.heat(OVEN, 20);
        var originalLog = s.log();
        var originalBalance = s.account();
        // No save or export after the final controls. Replay must see unsaved edits.
        ReplayTimeline film = new ReplayTimeline(s);
        same(film.at(60), after);
        same(film.at(15), middle);
        same(film.at(60), after);
        same(film.before(60), before);
        same(film.at(0), initial);
        var terminal = film.at(65);
        check(terminal.at(BOWL) == null && terminal.target(OVEN) == 20, "terminal actions lost");
        check(film.before(65).at(BOWL) != null, "terminal actions applied too soon");
        Session edit = film.at(15);
        edit.heat(PAN, 35);
        edit.advance(1);
        check(edit.target(PAN) == 35 && film.at(15).target(PAN) == 160, "shared targets");
        same(film.at(15), middle);
        check(originalLog.equals(s.log()) && originalBalance.equals(s.account()), "unsaved edits changed");
        Path finalState = keep(s, "bulk-end");
        same(terminal, finalState);
        same(film.at(65), finalState);
        System.out.println("PASS concurrent stirring, split, transfer, heat, export and unsaved final controls");
    }

    private void spatial() throws IOException {
        Session s = new Session();
        s.add(PAN, "egg", 80, 20);
        s.heat(PAN, 125);
        s.projectPan();
        s.advance(3);
        Path preTin = keep(s, "before-tin");
        s.addTin(10, 15, 15, 20, 24, 8);
        s.tinHeat(180);
        s.stroke(79, 6, -79, 6);
        Path preMove = keep(s, "before-move");
        s.move(PAN, BOARD);
        Path resting = keep(s, "on-board");
        s.advance(4);
        s.remove(BOARD);
        s.tinHeat(20);
        s.advance(2);
        Path end = keep(s, "after-export");
        ReplayTimeline film = new ReplayTimeline(s);
        same(film.at(10), end);
        same(film.before(3), preTin);
        Session first = film.at(3);
        check(first.tinLayers() == 24 && first.tinHz() == 8, "fine tin resolution");
        var blade = film.stroke(3, .25);
        check(blade.x0() == 79 && blade.z0() == 6 && blade.x1() == -79 && blade.z1() == 6,
                "sheet stroke endpoints");
        same(film.before(4), preMove);
        same(film.at(4), resting);
        first.stroke(-60, 0, 70, -10);
        first.tinHeat(20);
        same(film.before(4), preMove);
        same(film.at(10), end);
        same(s, end);
        System.out.println("PASS sheet stroke, fine tin, relocation and spatial export");
    }

    private void instantaneous() throws IOException {
        Session s = new Session();
        Path empty = keep(s, "empty");
        s.add(PAN, "oil", 10, 20);
        s.add(BOWL, "egg", 80, 20);
        s.layer();
        s.heat(PAN, 140);
        Path oil = keep(s, "layered");
        var film = new ReplayTimeline(s);
        check(film.duration() == 0, "zero-duration actions invented time");
        same(film.before(0), empty);
        same(film.at(0), oil);
        s.advance(1);
        s.extend();
        try {
            new ReplayTimeline(s);
            throw new AssertionError("Extended replay accepted");
        } catch (IllegalStateException expected) {
            same(film.at(0), oil);
        }
        System.out.println("PASS zero-duration oil admission, immutable source snapshot and Extended exclusion");
    }

    public static void main(String[] args) throws IOException {
        ReplayCheck check = new ReplayCheck(Path.of(args[0]));
        check.instantaneous();
        check.stirring();
        check.spatial();
        check.showcase(Path.of(args[1]));
        System.out.println("PASS " + check.matches + " byte-identical Full checkpoint comparisons");
    }
}
