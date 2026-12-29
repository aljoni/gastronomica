package org.gastronomica;

import java.util.List;
import java.util.Objects;

/**
 * Research operator for a single isolated lipid lot. Each heating interval
 * converts its own initial mass once. Only converted mass may be withdrawn.
 * Constant sensible heat capacity, one reference temperature. No kinetics,
 * recrystallisation, pressure work, or rule for deciding accessibility.
 */
public final class MeltSpectrum {
    public static final String VERSION = "melt-spectrum/1";
    public enum Cooling { REJECT, FROZEN_INVENTORIES }

    private final double[] t, share, latent;
    private final double tail, cp;
    private final Cooling cooling;

    /** Initial liquid is channel zero. Later channels are ordinal melt intervals. */
    public MeltSpectrum(List<LipidHeating.Knot> knots, double cpJPerKgK, Cooling policy) {
        knots = List.copyOf(knots);
        if (knots.size() < 2 || knots.getFirst().transitionJPerKgFat() != 0)
            throw new IllegalArgumentException("Expected at least two knots starting at zero excess heat");
        cp = positive(cpJPerKgK);
        cooling = Objects.requireNonNull(policy);
        tail = knots.getLast().solidFraction();
        int n = knots.size();
        t = new double[n];
        share = new double[n];
        latent = new double[n];
        t[0] = knots.getFirst().temperatureC();
        share[0] = 1 - knots.getFirst().solidFraction();
        for (int i = 1; i < n; i++) {
            var a = knots.get(i - 1);
            var b = knots.get(i);
            t[i] = b.temperatureC();
            positive(t[i] - t[i-1]);
            share[i] = positive(a.solidFraction() - b.solidFraction());
            latent[i] = positive((b.transitionJPerKgFat() - a.transitionJPerKgFat()) / share[i]);
        }
    }

    private static double positive(double x) {
        if (!(x > 0 && Double.isFinite(x))) throw new IllegalArgumentException("Expected positive finite value");
        return x;
    }

    public int channels() { return t.length; }
    public double latentJPerKg(int i) { return latent[i]; }
    public double originalShare(int i) { return share[i]; }

    private double extent(int i, double peak) {
        if (i == 0 || peak >= t[i]) return 1;
        if (peak <= t[i-1]) return 0;
        return (peak - t[i-1]) / (t[i] - t[i-1]);
    }

    /** Starts on the intact path. Initial enthalpy need not be zero. */
    public State start(double originalKg, double temperatureC) {
        return restore(originalKg, temperatureC, temperatureC, new double[t.length]);
    }

    /** Use only with identical parameters. Records cumulative removal per channel in kg. */
    public State restore(double originalKg, double temperatureC, double peakC, double[] removedKg) {
        Checks.range("peak", peakC, t[0], t[t.length-1]);
        Checks.range("temperature", temperatureC, t[0], peakC);
        if (removedKg.length != t.length || (temperatureC != peakC && cooling == Cooling.REJECT))
            throw new IllegalArgumentException("Incompatible history");
        return new State(positive(originalKg), temperatureC, peakC, removedKg.clone());
    }

    /** An immutable state bound to its spectrum. */
    public final class State {
        private final double original, c, peak, mass;
        private final double[] removed;

        private State(double original, double c, double peak, double[] removed) {
            this.original = original;
            this.c = c;
            this.peak = peak;
            this.removed = removed;
            double m = original * tail;
            for (int i = 0; i < t.length; i++) {
                Checks.range("removed kg", removed[i], 0, generated(i));
                m += original * share[i] - removed[i];
            }
            mass = positive(m);
            positive(cp * mass);
            Checks.range("enthalpy", enthalpyJ(), 0, Double.MAX_VALUE);
        }

        private State(State s, double nextC) {
            original = s.original;
            mass = s.mass;
            removed = s.removed;
            c = nextC;
            peak = Math.max(c, s.peak);
        }

        private double generated(int i) { return original * share[i] * extent(i, peak); }
        public double temperatureC() { return c; }
        public double peakC() { return peak; }
        public double originalKg() { return original; }
        public double kg() { return mass; }
        public double removedKg(int i) { return removed[i]; }
        public double liquidKg(int i) { return generated(i) - removed[i]; }
        public double liquidKg() {
            double m = 0;
            for (int i = 0; i < t.length; i++) m += liquidKg(i);
            return m;
        }
        public double crystallineKg() {
            double m = original * tail;
            for (int i = 1; i < t.length; i++) m += original * share[i] - generated(i);
            return m;
        }
        public double sensibleJ() { return mass * cp * (c - t[0]); }
        public double transitionJ() {
            double q = 0;
            for (int i = 1; i < t.length; i++) q += liquidKg(i) * latent[i];
            return q;
        }
        public double enthalpyJ() { return sensibleJ() + transitionJ(); }

        /** Signed heat into current contents. Inverts the piecewise affine balance. */
        public State supply(double joules) {
            if (joules == 0) return this;
            if (!Double.isFinite(joules) || (joules < 0 && cooling == Cooling.REJECT))
                throw new IllegalArgumentException("Unsupported heat intervention");
            double capacity = cp * mass;
            double requested = joules;
            double x = c;
            if (joules < 0) {
                // Subtract the two complete ledgers to define the public endpoint.
                var cold = advanced(t[0]);
                double low = cold.enthalpyJ() - enthalpyJ();
                if (requested < low) throw new IllegalArgumentException("Below evidence interval");
                if (requested == low) return cold;
                return advanced(requested < low * 0.5 ? t[0] + (requested - low) / capacity
                        : c + requested / capacity);
            }
            // The last segment is anchored at both ends. Compare the *original*
            // request so that subtracting multiple segment costs cannot move the domain.
            double high = Double.NaN;
            if (requested >= 0.5 * capacity * (t[t.length-1] - c)) {
                var hot = advanced(t[t.length-1]);
                high = hot.enthalpyJ() - enthalpyJ();
                if (requested > high) throw new IllegalArgumentException("Above evidence interval");
                if (requested == high) return hot;
            }
            if (x < peak) {
                double sensible = capacity * (peak - c);
                if (joules <= sensible || peak == t[t.length-1]) {
                    if (peak == t[t.length-1] && Double.isFinite(high))
                        return advanced(peak - (high - requested) / capacity);
                    return advanced(joules == sensible ? peak : c + joules / capacity);
                }
                joules -= sensible;
                x = peak;
            }
            for (int i = 1; i < t.length; i++) {
                if (x >= t[i]) continue;
                double slope = positive(capacity + original * share[i] * latent[i] / (t[i] - t[i-1]));
                double cost = slope * (t[i] - x);
                if (i == t.length - 1 && joules > 0.5 * cost && Double.isFinite(high))
                    return advanced(t[i] - (high - requested) / slope);
                if (joules <= cost) return advanced(joules == cost ? t[i] : x + joules / slope);
                joules -= cost;
                x = t[i];
            }
            throw new IllegalArgumentException("Above evidence interval");
        }

        private State advanced(double next) {
            Checks.range("temperature", next, t[0], t[t.length-1]);
            State after = new State(this, next);
            if (!Double.isFinite(after.enthalpyJ())) throw new ArithmeticException("Enthalpy overflow");
            return after;
        }

        /** Prescribed fraction per liquid channel. Refuses depletion of the entire cell. */
        public Draw draw(double... fractions) {
            if (fractions.length != t.length) throw new IllegalArgumentException("Expected one fraction per channel");
            double[] totals = removed.clone();
            double kg = 0, excess = 0;
            for (int i = 0; i < t.length; i++) {
                double f = fractions[i];
                Checks.range("liquid withdrawal", f, 0, 1);
                totals[i] = f == 1 ? generated(i) : removed[i] + f * liquidKg(i);
                double dm = totals[i] - removed[i];
                if (dm == 0 && f > 0 && liquidKg(i) > 0)
                    throw new ArithmeticException("Unrepresentable draw");
                kg += dm;
                excess += dm * latent[i];
            }
            return new Draw(new State(original, c, peak, totals), kg, kg * cp * (c - t[0]), excess);
        }
    }

    /** Energy leaves at the donor temperature. Channel masses follow by differencing removedKg. */
    public record Draw(State residual, double kg, double sensibleJ, double transitionJ) {
        public double enthalpyJ() { return sensibleJ + transitionJ; }
    }
}
