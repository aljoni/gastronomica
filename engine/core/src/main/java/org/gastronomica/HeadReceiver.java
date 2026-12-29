package org.gastronomica;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import static java.lang.StrictMath.*;

/**
 * One horizontal column with fixed area and fixed donor elevations. Every donor
 * feeds this column alone. Positive deliveries reduce donor mass and increase
 * the column inventory. No heat exchange, lateral flow, or moving geometry.
 * All parameters are prescribed. The numerical limits below are not a fit.
 */
public record HeadReceiver(double densityKgM3, double gravityMps2, double mobilityPerPaS) {
    /** Density 100 to 2000 kg/m³, gravity 1 to 20 m/s², mobility 0 to 1e-4 /(Pa s). */
    public HeadReceiver {
        if (!(densityKgM3 >= 100 && densityKgM3 <= 2000 && gravityMps2 >= 1 && gravityMps2 <= 20
                && mobilityPerPaS >= 0 && mobilityPerPaS <= 1e-4))
            throw new IllegalArgumentException("Receiver properties");
    }

    /** Mobile mass in kg and elevation in m above the column bed. */
    public record Donor(double massKg, double heightM) {
        public Donor {
            if (!((massKg == 0 || massKg >= 1e-30 && massKg <= .001)
                    && (heightM == 0 || heightM >= 1e-12 && heightM <= .02)))
                throw new IllegalArgumentException("Donor inventory or height");
        }
    }

    /** Group crossing relative to the start of this call. */
    public record Stop(double elapsedS, double heightM, int donors) {}

    /** Deliveries in caller order, final depth, external mechanical loss and ordered crossings. */
    public record Transfer(List<Double> deliveredKg, double heightM, double dissipatedJ, List<Stop> stops) {
        public Transfer {
            deliveredKg = List.copyOf(deliveredKg);
            stops = List.copyOf(stops);
        }
    }

    // Only the private step calculation mutates these copies.
    private static final class Source {
        final int index;
        final double z, kg;
        double sent;
        Source(int index, Donor d) {
            this.index = index;
            z = d.heightM;
            kg = d.massKg;
        }
        double left() { return kg - sent; }
    }

    /**
     * Advance one isolated exchange. Area 1e-13 to 1e-4 m², initial depth 0 to
     * 0.02 m, duration 1e-12 to 0.25 s, at most 64 donors. Each nonempty
     * donor has mass 1e-30 to 1e-3 kg and each positive elevation is 1e-12
     * to 0.02 m. A positive net debit must change its source in binary64.
     * The caller owns continuation and applies each delivery once.
     * @throws IllegalArgumentException for unsupported inputs
     * @throws ArithmeticException for unresolved time, mass or height
     */
    public Transfer step(double areaM2, double startM, double seconds, List<Donor> donors) {
        if (!(areaM2 >= 1e-13 && areaM2 <= 1e-4 && startM >= 0 && startM <= .02
                && seconds >= 1e-12 && seconds <= .25 && donors.size() <= 64))
            throw new IllegalArgumentException("Area, initial depth, time or donor count");
        var input = List.copyOf(donors);
        var active = new ArrayList<Source>();
        for (int i = 0; i < input.size(); i++) {
            Donor d = input.get(i);
            if (d.massKg > 0 && d.heightM > startM && mobilityPerPaS > 0) active.add(new Source(i, d));
        }
        active.sort(Comparator.comparingDouble((Source s) -> s.z).thenComparingDouble(s -> s.kg));
        var stops = new ArrayList<Stop>();
        double b = densityKgM3 * areaM2, gain = mobilityPerPaS * densityKgM3 * gravityMps2;
        double h = startM, elapsed = 0, loss = 0;
        int first = 0;
        while (first < active.size() && elapsed < seconds) {
            var group = active.subList(first, active.size());
            double low = group.getFirst().z, remaining = seconds - elapsed;
            double sum = 0;
            for (Source s : group) sum += s.left() / b;
            var segment = new Segment(group, b, h, sum);
            Level end = segment.level(gain * remaining);
            boolean crossing = low < group.getLast().z && end.crossing >= 0;
            double dt = remaining;
            if (crossing) {
                double lo = 0, hi = remaining;
                for (int i = 0; i < 128 && nextUp(lo) < hi; i++) {
                    double mid = .5 * (lo + hi);
                    if (segment.level(gain * mid).crossing < 0) lo = mid;
                    else hi = mid;
                }
                if (nextUp(lo) != hi || !(elapsed + hi > elapsed))
                    throw new ArithmeticException("Unresolved shutoff time");
                dt = hi;
                end = segment.level(gain * dt);
            }
            double rise = crossing ? low - h : min(low - h, end.numerator / end.denominator);
            double next = crossing ? low : min(low, h + rise);
            if (!(next > h && rise > 0)) throw new ArithmeticException("Unresolved receiver height");
            loss += gravityMps2 * segment.discharge(gain * dt, end, rise);
            h = next;
            if (!crossing) break;
            elapsed = min(seconds, elapsed + dt);
            int count = 0;
            while (first < active.size() && active.get(first).z == low) {
                first++;
                count++;
            }
            stops.add(new Stop(elapsed, h, count));
        }
        double[] sent = new double[input.size()];
        for (Source s : active) {
            if (!(s.sent > 0 && s.left() >= 0 && s.left() < s.kg))
                throw new ArithmeticException("Unresolved donor debit");
            sent[s.index] = s.sent;
        }
        return new Transfer(Arrays.stream(sent).boxed().toList(), h, loss, stops);
    }

    private record Level(double numerator, double denominator, double crossing) {}

    private record Segment(List<Source> active, double b, double h, double sum) {
        // u = k rho g t, x = u sum(m_i/b), y_i = u (z_i - h).
        // Multiply the analytic denominator and all exponentials by exp(-x).
        // The rise is numerator / denominator. Test the sign of rise - low
        // in the numerator directly, before subtracting nearly equal heights.
        Level level(double u) {
            double x = u * sum, low = active.getFirst().z;
            double d = exp(-x), n = 0, cross = -(low - h) * d;
            for (Source s : active) {
                double y = u * (s.z - h);
                double weight = u * (s.left() / b) * exp(-min(x, y)) * phi(abs(x - y));
                d += weight;
                n += weight * (s.z - h);
                cross += weight * (s.z - low);
            }
            return new Level(n, d, cross);
        }

        // Return donor potential less column gain, before multiplying by g.
        double discharge(double u, Level end, double rise) {
            double low = active.getFirst().z, x = u * sum, y0 = u * (low - h);
            double p0 = exp(-y0);
            // Compute D - exp(-y0) without subtracting two numbers near 1.
            // Use the bounded difference series at small x. Otherwise use
            // the total rise and the mass-weighted differences of exponentials.
            double base;
            if (x < .5) {
                base = -expm1(-y0);
                for (Source s : active) {
                    double y = u * (s.z - h);
                    base -= u * (s.left() / b) * y * difference(x, y);
                }
            } else {
                base = end.numerator;
                for (Source s : active)
                    base += (s.left() / b) * p0 * expm1(-u * (s.z - low));
                base /= sum;
            }
            double kg = 0, work = 0;
            for (Source s : active) {
                double fraction = (base - p0 * expm1(-u * (s.z - low))) / end.denominator;
                double q = s.left() * fraction;
                if (!(q > 0 && q <= s.left())) throw new ArithmeticException("Unresolved active parcel");
                s.sent += q;
                kg += q;
                work += q * ((s.z - h) - .5 * rise);
            }
            if (!(work >= 0 && abs(kg - b * rise) <= 2e-12 * kg))
                throw new ArithmeticException("Receiver work or storage residual");
            return work;
        }
    }

    private static double phi(double x) { return x == 0 ? 1 : -expm1(-x) / x; }

    // [phi(y) - phi(x)] / (x - y), including x == y. For 0 <= x,y <= 0.5
    // the first omitted term is bounded by 19 * 0.5^18 / 20!.
    private static double difference(double x, double y) {
        double value = .5, coefficient = .5, power = 1, polynomial = 1;
        for (int j = 1; j <= 17; j++) {
            coefficient /= -(j + 2);
            power *= y;
            polynomial = x * polynomial + power;
            value += coefficient * polynomial;
        }
        return value;
    }
}
