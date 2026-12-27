package org.gastronomica;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.gastronomica.WokExperiment.Frame;

/** One solver, owned by one lane. All clocks and actions are in Core's 60 Hz units. */
final class WokRun {
    static final int HZ = 60, CYCLE = 3 * HZ;
    record Setup(boolean curved, boolean ring, int initialC) {}
    record Display(Frame frame, int tick, String motion, int remaining, boolean oilAdded) {
        double stat(String key) { return frame.stats().get(key); }
        boolean loaded() { return stat("loaded") == 1; }
    }
    enum Command { OIL, LOAD, STIR, TOSS, STEP }
    record Event(Command command, int value, int ticks) {
        Event(Command command, int value) { this(command, value, 0); }
    }

    private final Setup setup;
    private final WokExperiment model;
    private final List<Event> log = new ArrayList<>();
    private int tick, remaining;
    private String motion = "rest";
    private boolean oilAdded;
    private Frame current;

    WokRun(Setup setup) {
        this.setup = setup;
        model = new WokExperiment(setup.curved(), setup.ring(), setup.initialC());
        current = model.snapshot();
    }

    Display display() { return new Display(current, tick, motion, remaining, oilAdded); }

    Display apply(Event e) {
        switch (e.command()) {
            case OIL -> {
                model.addOil(e.value());
                oilAdded = true;
            }
            case LOAD -> model.insert();
            case STIR, TOSS -> {
                if (!display().loaded() || remaining > 0) {
                    throw new IllegalStateException("A stir or toss needs a free tool and an inserted sample.");
                }
                motion = e.command() == Command.STIR ? "stir" : "toss";
                remaining = CYCLE;
            }
            case STEP -> {
                for (int i = 0; i < e.ticks(); i++) {
                    if (Thread.currentThread().isInterrupted()) throw new IllegalStateException("Session closed");
                    model.advance(e.value(), motion);
                    tick++;
                    if (remaining > 0 && --remaining == 0) motion = "rest";
                }
            }
        }
        current = model.snapshot();
        if (current.stats().get("peakC") > 300) throw new IllegalStateException("Steel exceeded 300 °C.");
        // Coalesce adjacent identical power intervals. No wall clock enters replay.
        if (!log.isEmpty() && e.command() == Command.STEP && log.getLast().command() == Command.STEP
                && log.getLast().value() == e.value()) {
            Event prior = log.removeLast();
            e = new Event(Command.STEP, e.value(), prior.ticks() + e.ticks());
        }
        log.add(e);
        return display();
    }

    /** Recompute from the same setup on a fresh solver. Preserve the running model. */
    void verify() {
        WokRun copy = new WokRun(setup);
        for (Event e : log) copy.apply(e);
        if (copy.tick != tick || !motion.equals(copy.motion) || remaining != copy.remaining ||
                oilAdded != copy.oilAdded || !copy.current.stats().equals(current.stats()) ||
                !Arrays.equals(copy.current.parcels(), current.parcels()) ||
                !Arrays.equals(copy.current.steel(), current.steel())) {
            throw new IllegalStateException("Replay diverged.");
        }
    }
}
