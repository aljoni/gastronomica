package org.gastronomica;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * An oil-only, perfectly stirred receiver snapshot and a local withdrawal
 * ledger. Entry energy is historical. Only mixed energy accompanies a draw.
 * Forking a new ledger replays the experiment and does not create a second
 * usable cup in the same material balance.
 */
public final class OilReceipt {
    public static final String VERSION = "mixed-oil-receipt/1";

    /** Source indices refer to one frozen grid. Both energy datums are 0 C liquid. */
    public record Share(int source, String origin, double kg, double entryJ, double mixedJ) {}

    /** Immutable parcel. Each contribution has the same final specific enthalpy. */
    public static final class Portion {
        private final List<Share> sources;
        private final double massKg, entryJ, mixedJ;

        private Portion(List<Share> terms) {
            sources = List.copyOf(terms);
            double mass=0, before=0, after=0;
            for (var s : sources) {
                mass += s.kg;
                before += s.entryJ;
                after += s.mixedJ;
            }
            if (!Double.isFinite(mass + before + after)) throw new ArithmeticException("Oil total");
            massKg = mass;
            entryJ = before;
            mixedJ = after;
        }

        public List<Share> sources() { return sources; }
        public double massKg() { return massKg; }
        public double entryJ() { return entryJ; }
        public double mixedJ() { return mixedJ; }
        public double temperatureC() {
            if (!(massKg > 0)) throw new IllegalStateException("Empty oil");
            return mixedJ / (Component.FAT.cp() * massKg);
        }
    }

    private Portion remaining;

    private OilReceipt(Portion contents) { remaining = contents; }

    /**
     * Snapshot one paused run from a single writer. Water stays in its own
     * vessel. The source-wise sum and independently accumulated cup mass
     * must agree to one part in 10^10 before the oil can be transferred.
     */
    public static OilReceipt capture(DrainageGrid.Run run) {
        Objects.requireNonNull(run);
        int cells = run.cells();
        var account = run.account();
        double sum=0;
        for (int i=0;i<cells;i++) sum += run.cell(i).delivered().oilKg();
        if (!(sum>0)) throw new IllegalStateException("Empty receiver");
        if (!(Math.abs(sum-account.oilOutKg()) <= 1e-10*sum))
            throw new IllegalStateException("Origin mass mismatch");
        double energyPerKg = account.oilJ()/sum;
        var sources = new ArrayList<Share>(cells);
        for (int i=0;i<cells;i++) {
            var d = run.cell(i).delivered();
            double m=d.oilKg();
            if (!(m>=0 && d.oilJ()>=0 && energyPerKg>=0)) throw new ArithmeticException("Invalid receipt");
            sources.add(new Share(i,d.origin(),m,d.oilJ(),m*energyPerKg));
        }
        return new OilReceipt(new Portion(sources));
    }

    public Portion remaining() { return remaining; }

    /** Withdraw a fraction of the current balance once. Rejection is transactional. */
    public Portion withdraw(double fraction) {
        if (!(fraction>0 && fraction<=1)) throw new IllegalArgumentException("Withdrawal fraction");
        if (!(remaining.massKg>0)) throw new IllegalStateException("Empty receiver");
        var drawn = new ArrayList<Share>();
        var left = new ArrayList<Share>();
        for (var s : remaining.sources) {
            var d = new Share(s.source,s.origin,s.kg*fraction,s.entryJ*fraction,s.mixedJ*fraction);
            drawn.add(d);
            var r = new Share(s.source,s.origin,s.kg-d.kg,s.entryJ-d.entryJ,s.mixedJ-d.mixedJ);
            if (s.kg>0 && !(d.kg>0 && r.kg<s.kg && (fraction==1 || r.kg>0)))
                throw new ArithmeticException("Unresolved mass split");
            left.add(r);
        }
        var result = new Portion(drawn);
        remaining = new Portion(left);
        return result;
    }
}
