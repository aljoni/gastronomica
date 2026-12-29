package org.gastronomica;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * One isothermal research cell containing independent, identified transition
 * bands. Heat is positive inwards. The datum is solid at the lower bound.
 * No prediction of miscibility, changing thresholds or molecular structure.
 */
public final class PhaseCell {
    public static final String VERSION = "independent-bands/1";
    public enum Path { REVERSIBLE, ONE_WAY, KINETIC }
    /** A null transition temperature locks both inventories against conversion. */
    public record Band(String id, double cpJkgK, double latentJkg, Double transitionC,
                       double solidKg, double liquidKg) {
        public Band {
            check(id != null && !id.isBlank());
            positive(cpJkgK);
            nonnegative(latentJkg);
            if (transitionC != null) {
                finite(transitionC);
                positive(latentJkg);
            }
            nonnegative(solidKg);
            nonnegative(liquidKg);
            finite(solidKg + liquidKg);
        }
        Band with(double s, double l) {
            return new Band(id, cpJkgK, latentJkg, transitionC, s, l);
        }
    }
    /** Manufactured kinetic coefficients in 1/(K s), undercooling in K. */
    public record Rates(double melt, double freeze, double lag) {
        public Rates { nonnegative(melt); nonnegative(freeze); nonnegative(lag); }
    }
    public record Exchange(PhaseCell next, double heatJ, double residualJ) {}
    public record Draw(PhaseCell next, PhaseCell packet) {}

    private final double low, high, t, mass, liquid, capacity, latent, energy;
    private final List<Band> bands;

    public PhaseCell(double minC, double maxC, double initialC, List<Band> input) {
        low = finite(minC);
        high = finite(maxC);
        positive(high - low);
        t = checked(initialC);
        bands = List.copyOf(input);
        var seen = new HashSet<String>();
        double m = 0, x = 0, c = 0, h = 0;
        for (var b : bands) {
            check(seen.add(b.id));
            if (b.transitionC != null) checked(b.transitionC);
            double amount = b.solidKg + b.liquidKg;
            m += amount;
            x += b.liquidKg;
            c += amount * b.cpJkgK;
            h += b.liquidKg * b.latentJkg;
        }
        mass = positive(m);
        capacity = positive(c);
        liquid = finite(x);
        latent = finite(h);
        energy = finite(h + (t - low) * c);
    }

    public double temperatureC() { return t; }
    public double massKg() { return mass; }
    public double liquidKg() { return liquid; }
    public double excessJ() { return latent; }
    public double energyJ() { return energy; }
    public List<Band> bands() { return bands; }

    /** Remove a specified liquid mass from each band, leaving the solids untouched. */
    public Draw remove(double[] kg) {
        check(kg.length == bands.size());
        var kept = new ArrayList<Band>();
        var moved = new ArrayList<Band>();
        int i = 0;
        for (Band b : bands) {
            double amount = nonnegative(kg[i++]);
            check(amount <= b.liquidKg);
            double remainder = b.liquidKg - amount;
            if (amount > 0 && remainder == b.liquidKg)
                throw new ArithmeticException("Requested liquid debit below inventory resolution");
            kept.add(b.with(b.solidKg, remainder));
            moved.add(b.with(0, amount));
        }
        return new Draw(new PhaseCell(low, high, t, kept), new PhaseCell(low, high, t, moved));
    }

    /** Exact imposed-temperature hold after an ideal temperature step. Ties retain phase. */
    public Exchange hold(double targetC, double seconds, Path path, Rates rates) {
        checked(targetC);
        positive(seconds);
        check(path != null && rates != null);
        var out = new ArrayList<Band>();
        for (Band b : bands) {
            if (b.transitionC == null) { out.add(b); continue; }
            double d = targetC - b.transitionC;
            double moved;
            if (path == Path.KINETIC) moved = change(b, d, seconds, rates, true);
            else moved = d > 0 ? b.solidKg : d < 0 && path == Path.REVERSIBLE ? -b.liquidKg : 0;
            out.add(b.with(b.solidKg - moved, b.liquidKg + moved));
        }
        var next = new PhaseCell(low, high, targetC, out);
        return new Exchange(next, next.energy - energy, 0);
    }

    private static double change(Band b, double d, double dt, Rates rates, boolean exact) {
        if (d <= 0 && d >= -rates.lag) return 0;
        double z = nonnegative(dt * (d > 0 ? rates.melt * d : rates.freeze * (-d - rates.lag)));
        return (d > 0 ? b.solidKg : -b.liquidKg) * (exact ? -StrictMath.expm1(-z) : z / (1 + z));
    }

    private double balance(double target, double dt, Rates rates, double bath, double gdt,
                           double pulse, ArrayList<Band> out) {
        double dh = 0;
        for (var b : bands) {
            double dm = b.transitionC == null ? 0 : change(b, target - b.transitionC, dt, rates, false);
            dh += dm * b.latentJkg;
            if (out != null) out.add(b.with(b.solidKg - dm, b.liquidKg + dm));
        }
        return finite((target - t) * capacity + dh - gdt * (bath - target) - pulse);
    }

    /** Fully implicit kinetic step. A zero conductance isolates the cell from the bath. */
    public Exchange step(double bathC, double wattsPerK, double joules, double seconds, Rates rates) {
        checked(bathC);
        finite(joules);
        positive(seconds);
        double gdt = finite(nonnegative(wattsPerK) * seconds);
        check(rates != null);
        double a = low, b = high;
        double atLow = balance(a, seconds, rates, bathC, gdt, joules, null);
        double atHigh = balance(b, seconds, rates, bathC, gdt, joules, null);
        if (atLow > 0 || atHigh < 0)
            throw new IllegalArgumentException("No energy root inside qualified interval");
        if (atLow == 0) b = a;
        else if (atHigh == 0) a = b;
        else if (balance(t, seconds, rates, bathC, gdt, joules, null) == 0) a = b = t;
        for (int i = 0; i < 80 && a < b; i++) {
            double mid = a + (b - a) / 2;
            if (mid == a || mid == b) break;
            double r = balance(mid, seconds, rates, bathC, gdt, joules, null);
            if (r == 0) { a = b = mid; break; }
            if (r < 0) a = mid;
            else b = mid;
        }
        double end = a + (b - a) / 2;
        var out = new ArrayList<Band>();
        balance(end, seconds, rates, bathC, gdt, joules, out);
        var next = new PhaseCell(low, high, end, out);
        double q = finite(gdt * (bathC - end) + joules);
        double error = finite(next.energy - energy - q);
        if (Math.abs(error) > 1e-11 * Math.max(1, Math.max(energy, next.energy)))
            throw new ArithmeticException("Energy inversion failed");
        return new Exchange(next, q, error);
    }

    private double checked(double value) { check(value >= low && value <= high); return value; }
    private static double nonnegative(double x) { check(x >= 0); return finite(x); }
    private static double positive(double x) { check(x > 0); return finite(x); }
    private static double finite(double x) { check(Double.isFinite(x)); return x; }
    private static void check(boolean test) {
        if (!test) throw new IllegalArgumentException("Invalid phase experiment");
    }
}
