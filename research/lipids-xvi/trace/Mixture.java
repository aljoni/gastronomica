package org.gastronomica.research;

import static java.lang.Math.*;
import java.util.Arrays;

/** Passive labels on a line. No constitutive/flow feedback. All arrays are masses. */
final class Mixture {
    enum Law { DONOR, LINEAR, JUMP, SWITCH, NARROW }
    private final Law law;
    private final int count, n;
    private final double[] initial, trial, sum;
    private final double[][] fraction;
    private double[][] next;
    double[][] mass;
    double worstDrift, worstMismatch, worstTransfer;
    long rounded, divergent;

    static void require(boolean ok) {
        if (!ok) throw new IllegalArgumentException("Invalid passive transport experiment");
    }

    Mixture(Law rule, double[][] start) {
        law = rule;
        count = start.length;
        n = start[0].length;
        require(n >= 5 && count >= 2);
        initial = new double[count];
        trial = new double[count];
        sum = new double[count];
        mass = new double[count][n];
        fraction = new double[count][n];
        next = new double[count][n];
        for (int k = 0; k < count; k++) {
            require(start[k].length == n);
            for (double value : start[k]) require(value >= 0 && Double.isFinite(value));
            mass[k] = start[k].clone();
            initial[k] = Arrays.stream(start[k]).sum();
            require(initial[k] > 0 && Double.isFinite(initial[k]));
        }
    }

    private static double neighbour(double[] field, int j, boolean periodic, double fallback) {
        if (!periodic && (j < 0 || j >= field.length)) return fallback;
        double value = field[Math.floorMod(j, field.length)];
        return value < 0 ? fallback : value;
    }

    // Independent scalar proposals. Select a jump only for two sufficiently flat shoulders.
    private double propose(int k, int i, int d, double f, boolean periodic) {
        double[] r = fraction[k];
        double b = r[i];
        if (law == Law.DONOR) return f*b;
        double a = neighbour(r,i-d,periodic,b);
        double c = neighbour(r,i+d,periodic,b);
        if (law == Law.LINEAR) return TraceSweep.end(TraceSweep.Rule.LINEAR,a,b,c,f);
        double outer = abs(a-neighbour(r,i-2*d,periodic,a)) + abs(c-neighbour(r,i+2*d,periodic,c));
        boolean jump = law == Law.JUMP || outer <= abs(c-a) * (law == Law.NARROW ? .0625 : .25);
        return TraceSweep.end(jump ? TraceSweep.Rule.TWO_STATE : TraceSweep.Rule.LINEAR,a,b,c,f);
    }

    private void send(int i, int dest, double f, double total, boolean periodic) {
        double wanted = f*total;
        double proposed = 0;
        for (int k = 0; k < count; k++) {
            double q = total*propose(k,i,Integer.signum(dest-i),f,periodic);
            if (q > mass[k][i]) {
                require(q-mass[k][i] <= 128*ulp(total));
                q = mass[k][i];
                rounded++;
            }
            require(q >= 0);
            trial[k] = q;
            proposed += q;
        }
        double sent = 0;
        for (int k = 0; k < count; k++) {
            double q = trial[k];
            double available = mass[k][i];
            if (proposed > wanted) q *= wanted/proposed;
            if (proposed < wanted) {
                double u = (wanted-proposed)/(total-proposed);
                require(u >= 0 && u <= 1);
                q += (available-q)*u;
            }
            require(q >= 0 && q <= available);
            next[k][Math.floorMod(dest,n)] += q;
            next[k][i] += available-q;
            sent += q;
        }
        worstTransfer = max(worstTransfer,abs(sent-wanted)/total);
        require(worstTransfer < 1e-12);
    }

    /** signed[i] is the signed fraction of the upwind mass crossing face i+1/2. */
    void advance(double[] signed, boolean periodic) {
        require(signed.length == n && (periodic || signed[n-1] == 0));
        for (int i = 0; i < n; i++) {
            double total = 0;
            for (double[] field : mass) total += field[i];
            for (int k = 0; k < count; k++) {
                fraction[k][i] = total == 0 ? -1 : mass[k][i]/total;
                next[k][i] = 0;
            }
        }
        for (int i = 0; i < n; i++) {
            int l = i == 0 ? n-1 : i-1;
            double f = max(0,-signed[l]), g = max(0,signed[i]);
            require(f+g <= 1);
            double total = 0;
            for (double[] field : mass) total += field[i];
            if (total == 0) continue;
            if (f > 0 && g == 0) send(i,i-1,f,total,periodic);
            else if (g > 0 && f == 0) send(i,i+1,g,total,periodic);
            else {
                // No ordering assumed between two competing exits. Retain the donor mixture.
                if (f > 0) divergent++;
                for (int k = 0; k < count; k++) {
                    double m = mass[k][i];
                    next[k][l] += m*f;
                    next[k][(i+1)%n] += m*g;
                    next[k][i] += m*(1-(f+g));
                }
            }
        }
        double[][] old = mass;
        mass = next;
        next = old;
    }

    void audit(double[] carrier) {
        double total = 0, mismatch = 0;
        Arrays.fill(sum,0);
        for (int i = 0; i < n; i++) {
            double local = 0;
            for (int k = 0; k < count; k++) {
                double m = mass[k][i];
                require(m >= 0 && Double.isFinite(m));
                sum[k] += m;
                local += m;
            }
            require(carrier[i] >= 0);
            mismatch += abs(local-carrier[i]);
            total += carrier[i];
        }
        worstMismatch = max(worstMismatch,mismatch/total);
        for (int k = 0; k < count; k++)
            worstDrift = max(worstDrift,abs(sum[k]-initial[k])/initial[k]);
        require(worstDrift < 1e-10 && worstMismatch < 1e-10);
    }
}
