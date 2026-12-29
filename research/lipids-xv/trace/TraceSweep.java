package org.gastronomica.research;

import java.util.Arrays;
import static java.lang.Math.*;

/** Two passive label masses under prescribed conservative carrier transfers on a line. */
final class TraceSweep {
    enum Rule { DONOR, LINEAR, TWO_STATE }
    final Rule rule;
    final double[] a, b;
    private final double a0, b0;
    private final double[] nextA, nextB, ra, rb;
    double worstClosure, worstMismatch;

    static void check(boolean valid) {
        if (!valid) throw new AssertionError("Passive transport check failed");
    }

    TraceSweep(Rule rule, double[] primary, double[] second) {
        this.rule = rule;
        int n = primary.length;
        check(n == second.length && n > 2);
        a = primary.clone(); b = second.clone();
        a0 = Arrays.stream(a).sum(); b0 = Arrays.stream(b).sum();
        nextA = new double[n]; nextB = new double[n];
        ra = new double[n]; rb = new double[n];
    }

    // Integrated label / donor mass over a sweep of the end next to c.
    static double end(Rule rule, double a, double b, double c, double f) {
        if (rule == Rule.DONOR || !((a < b && b < c) || (c < b && b < a))) return f*b;
        if (rule == Rule.LINEAR) {
            double slope = copySign(min(.5*abs(c-a), 2*min(abs(b-a),abs(c-b))), c-a);
            return f * (b + .5 * (1-f) * slope);
        }
        // A sharp reconstruction. End states a, c occupy just enough mass to average b.
        return a < c ? f*a + min(f*(c-a), b-a)
                     : f*c + max(0, b-c - (1-f)*(a-c));
    }

    private double parcel(double[] r, double mass, int i, int other, int dest, double f, double left) {
        if (left == 0 || f == 0) return 0;
        double x = r[other] < 0 ? r[i] : r[other], y = r[dest] < 0 ? r[i] : r[dest];
        double raw = mass * end(rule, x, r[i], y, f);
        // In exact arithmetic the nonoverlapping end intervals cannot overdraw either label.
        check(raw >= 0 && raw <= left + 128*ulp(mass));
        return min(raw, left);
    }

    /** Signed fraction of adjacent donor crossing i to i+1. Last entry zero on a closed line. */
    void move(double[] signed, boolean periodic) {
        int n = a.length;
        check(periodic || signed[n-1] == 0);
        for (int i = 0; i < n; i++) {
            double kg = a[i] + b[i];
            ra[i] = kg == 0 ? -1 : a[i]/kg;
            rb[i] = kg == 0 ? -1 : b[i]/kg;
            nextA[i] = 0; nextB[i] = 0;
        }
        for (int i = 0; i < n; i++) {
            double p = a[i], q = b[i], kg = p + q;
            if (kg == 0) continue;
            int l = i == 0 ? n-1 : i-1, h = i == n-1 ? 0 : i+1;
            double f = max(0, -signed[l]), g = max(0, signed[i]);
            check(f+g <= 1);
            int left = !periodic && i == 0 ? i : l;
            int right = !periodic && i == n-1 ? i : h;
            if (f > 0) {
                double u = parcel(ra, kg, i, right, left, f, p);
                double v = parcel(rb, kg, i, right, left, f, q);
                p -= u; q -= v;
                nextA[l] += u; nextB[l] += v;
            }
            if (g > 0) {
                double u = parcel(ra, kg, i, left, right, g, p);
                double v = parcel(rb, kg, i, left, right, g, q);
                p -= u; q -= v;
                nextA[h] += u; nextB[h] += v;
            }
            nextA[i] += p; nextB[i] += q;
        }
        System.arraycopy(nextA,0,a,0,n);
        System.arraycopy(nextB,0,b,0,n);
    }

    void audit(double[] carrier) {
        double sa = 0, sb = 0, mismatch = 0;
        for (int i = 0; i < a.length; i++) {
            check(a[i] >= 0 && b[i] >= 0 && carrier[i] >= 0);
            sa += a[i]; sb += b[i];
            mismatch += abs(a[i] + b[i] - carrier[i]);
        }
        worstClosure = max(worstClosure, max(abs(sa-a0)/a0,abs(sb-b0)/b0));
        worstMismatch = max(worstMismatch, mismatch / (a0+b0));
        check(worstClosure < 1e-10 && worstMismatch < 1e-10);
    }
}
