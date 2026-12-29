package org.gastronomica;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.gastronomica.MeltSpectrum.State;
import org.gastronomica.LipidHeating.Knot;

/**
 * Explicit thermal links between isolated, fixed cubic compartments. Extracted from
 * Lipids VIII ArrayTrial. The base is a prescribed bath, other faces are insulated.
 * This is a fixed thermal apparatus, not a free surface or a mechanical flow law.
 * Heat capacities change with contents. Conductances stay fixed by assumption.
 * Thread-confine each writer. A Frame can be safely shared between histories.
 */
public final class ThermalArray {
    public static final String VERSION = "fixed-array/1";

    /** All dimensions in metres, time in seconds, energies in J, masses in kg. */
    public record Setup(int nx, int ny, int nz, double pitchM, double stepS,
                        double densityKgM3, double cpJkgK, double conductivityWmK,
                        double initialC, List<Knot> landmarks, List<Double> baseWm2K) {
        public Setup {
            landmarks = List.copyOf(landmarks);
            baseWm2K = List.copyOf(baseWm2K);
            if (nx < 2 || ny < 2 || nz < 2 || baseWm2K.size() != Math.multiplyExact(nx, ny))
                throw new IllegalArgumentException("Need a full basal map and at least two cells per axis.");
            Math.multiplyExact(nx * ny, nz);
            for (double d : new double[]{pitchM, stepS, densityKgM3, cpJkgK, conductivityWmK})
                if (!(d > 0 && Double.isFinite(d))) throw new IllegalArgumentException("Invalid thermal scale.");
            for (double h : baseWm2K) Checks.range("contact", h, 0, Double.MAX_VALUE);
            var law = new MeltSpectrum(landmarks, cpJkgK, MeltSpectrum.Cooling.FROZEN_INVENTORIES);
            law.start(densityKgM3 * pitchM * pitchM * pitchM, initialC);
        }
        public int cells() { return nx * ny * nz; }
        public double chargePerCellKg() { return densityKgM3 * pitchM * pitchM * pitchM; }
    }

    /** Balances at the sampling instant. Gross in/out sum positive/negative cell-bath exchanges separately.
     * Both magnitudes are nonnegative. Net accumulates signed heat. Draw is cumulative. */
    public record Ledger(double meanC, double minC, double maxC, double solidKg, double liquidKg,
                         double sensibleJ, double excessJ, double removedKg, double removedJ, double bathJ,
                         double bathInJ, double bathOutJ, double massErrorKg, double heatErrorJ,
                         double worstChannelErrorKg, double maxCfl) {
        public double remainingKg() { return solidKg + liquidKg; }
    }

    /** A checkpoint includes the bound phase law and the removal history in every cell. */
    public static final class Frame {
        private final Setup setup;
        private final long tick;
        private final State[] states;
        private final double[] transferred;
        private final Ledger ledger;

        private Frame(ThermalArray a, Ledger readings) {
            setup = a.setup;
            tick = a.tick;
            states = a.states.clone();
            transferred = a.transferred.clone();
            ledger = readings;
        }
        public Setup setup() { return setup; }
        public long tick() { return tick; }
        public State state(int i) { return states[i]; }
        public Ledger ledger() { return ledger; }
        public double removedKg(int channel) { return transferred[channel]; }
        public ThermalArray resume() { return new ThermalArray(this); }
    }

    private final Setup setup;
    private final double initialJ;
    private State[] states, pending;
    private final double[] heat, plate, transferred;
    private double supplied, bathIn, bathOut, capturedHeat, capturedMass, maxCfl;
    private long tick;

    public ThermalArray(Setup setup) {
        this.setup = Objects.requireNonNull(setup);
        var law = new MeltSpectrum(setup.landmarks, setup.cpJkgK, MeltSpectrum.Cooling.FROZEN_INVENTORIES);
        states = new State[setup.cells()];
        pending = new State[states.length];
        heat = new double[states.length];
        plate = new double[setup.nx * setup.ny];
        transferred = new double[law.channels()];
        var initial = law.start(setup.chargePerCellKg(), setup.initialC);
        initialJ = initial.enthalpyJ() * states.length;
        Arrays.fill(states, initial);
        double h = setup.pitchM;
        for (int i = 0; i < plate.length; i++) {
            double g = setup.baseWm2K.get(i);
            plate[i] = g == 0 ? 0 : h * h / (1 / g + h / (2 * setup.conductivityWmK));
        }
        maxCfl = verifyStep(states);
        frame();
    }

    private ThermalArray(Frame source) {
        this(source.setup);
        states = source.states.clone();
        System.arraycopy(source.transferred, 0, transferred, 0, transferred.length);
        tick = source.tick;
        supplied = source.ledger.bathJ();
        bathIn = source.ledger.bathInJ();
        bathOut = source.ledger.bathOutJ();
        capturedMass = source.ledger.removedKg();
        capturedHeat = source.ledger.removedJ();
        maxCfl = Math.max(source.ledger.maxCfl, verifyStep(states));
    }

    private double verifyStep(State[] proposed) {
        double largest = 0;
        for (int i = 0; i < proposed.length; i++) {
            int x = i % setup.nx, y = i / setup.nx % setup.ny, z = i / plate.length;
            int edges = 6 - (x == 0 || x == setup.nx-1 ? 1 : 0)
                    - (y == 0 || y == setup.ny-1 ? 1 : 0) - (z == 0 || z == setup.nz-1 ? 1 : 0);
            double links = edges * setup.conductivityWmK * setup.pitchM + (i < plate.length ? plate[i] : 0);
            double ratio = setup.stepS * links / (setup.cpJkgK * proposed[i].kg());
            if (!(ratio <= 1)) throw new IllegalArgumentException("Shorten the timestep or withdraw less liquid.");
            largest = Math.max(largest, ratio);
        }
        return largest;
    }

    private void pair(int i, int j) {
        double q = setup.stepS * setup.conductivityWmK * setup.pitchM
                * (states[j].temperatureC() - states[i].temperatureC());
        heat[i] += q;
        heat[j] -= q;
    }

    /** One heat step followed by an optional proportional withdrawal from each liquid channel.
     * A failure leaves the previous state and all external ledgers unmodified. */
    public void advance(double bathC, double withdrawFraction) {
        Checks.range("bath °C", bathC, setup.landmarks.getFirst().temperatureC(),
                setup.landmarks.getLast().temperatureC());
        Checks.range("liquid fraction", withdrawFraction, 0, 1);
        long nextTick = Math.incrementExact(tick);
        Arrays.fill(heat, 0);
        double q = 0, inward = 0, outward = 0;
        for (int i = 0; i < states.length; i++) {
            if (i % setup.nx > 0) pair(i, i-1);
            if (i / setup.nx % setup.ny > 0) pair(i, i-setup.nx);
            if (i >= plate.length) pair(i, i-plate.length);
            if (i < plate.length && plate[i] > 0) {
                double v = setup.stepS * plate[i] * (bathC - states[i].temperatureC());
                q += v;
                if (v > 0) inward += v; else outward -= v;
                heat[i] += v;
            }
        }
        double nextSupplied = supplied + q;
        if (!Double.isFinite(nextSupplied) || !Double.isFinite(bathIn + inward) || !Double.isFinite(bathOut + outward)) throw new ArithmeticException("Nonfinite supplied energy");
        for (int i = 0; i < states.length; i++) pending[i] = states[i].supply(heat[i]);
        if (withdrawFraction > 0) {
            double[] fractions = new double[transferred.length], nextTransferred = transferred.clone();
            Arrays.fill(fractions, withdrawFraction);
            double mass = capturedMass, energy = capturedHeat;
            for (int i = 0; i < states.length; i++) {
                var d = pending[i].draw(fractions);
                mass += d.kg();
                energy += d.enthalpyJ();
                for (int j = 0; j < fractions.length; j++)
                    nextTransferred[j] += d.residual().removedKg(j) - pending[i].removedKg(j);
                pending[i] = d.residual();
            }
            if (!Double.isFinite(mass + energy)) throw new ArithmeticException("Nonfinite removal");
            maxCfl = Math.max(maxCfl, verifyStep(pending));
            System.arraycopy(nextTransferred, 0, transferred, 0, transferred.length);
            capturedMass = mass;
            capturedHeat = energy;
        }
        State[] prior = states;
        states = pending;
        pending = prior;
        supplied = nextSupplied;
        bathIn += inward;
        bathOut += outward;
        tick = nextTick;
    }

    /** Balance guards are the Lipids VIII absolute tolerances for this small apparatus. */
    public Frame frame() {
        double liquid = 0, solid = 0, sensible = 0, excess = 0, temp = 0;
        double lo = Double.POSITIVE_INFINITY, hi = Double.NEGATIVE_INFINITY;
        double[] removed = new double[transferred.length];
        for (State s : states) {
            liquid += s.liquidKg();
            solid += s.crystallineKg();
            sensible += s.sensibleJ();
            excess += s.transitionJ();
            temp += s.temperatureC();
            lo = Math.min(lo, s.temperatureC());
            hi = Math.max(hi, s.temperatureC());
            for (int j = 0; j < removed.length; j++) removed[j] += s.removedKg(j);
        }
        double channel = 0;
        for (int j = 0; j < removed.length; j++)
            channel = Math.max(channel, Math.abs(removed[j] - transferred[j]));
        double me = solid + liquid + capturedMass - setup.chargePerCellKg() * states.length;
        double ee = sensible + excess + capturedHeat - initialJ - supplied;
        if (!(Math.abs(me) < 1e-12 && channel < 1e-12 && Math.abs(ee) < 1e-7 && Math.abs(bathIn - bathOut - supplied) < 1e-7
                && Double.isFinite(temp)))
            throw new ArithmeticException("Fixture mass or energy drift");
        return new Frame(this, new Ledger(temp / states.length, lo, hi, solid, liquid, sensible, excess,
                capturedMass, capturedHeat, supplied, bathIn, bathOut, me, ee, channel, maxCfl));
    }
}
