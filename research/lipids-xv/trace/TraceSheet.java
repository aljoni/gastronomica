package org.gastronomica.research;

import java.util.Arrays;
import static java.lang.Math.*;
import static org.gastronomica.research.TraceSweep.check;

/** Passive remap test only. Receives a fixed set of directed carrier transfers, no flow feedback. */
final class TraceSheet {
    final TraceSweep.Rule rule;
    final double[] p, q, iceP, iceQ;
    private final double[] nextP, nextQ, rp, rq, correction = new double[4];
    private final int[] neighbour;
    long limited;

    /** Neighbours W, E, S, N. Closed edges use the donor itself, with zero transfer. */
    static int[] geometry(int m, boolean periodic) {
        int[] result = new int[4*m*m];
        for (int i = 0; i < m*m; i++) {
            result[4*i]   = i%m > 0 ? i-1 : periodic ? i+m-1 : i;
            result[4*i+1] = i%m < m-1 ? i+1 : periodic ? i-m+1 : i;
            result[4*i+2] = i >= m ? i-m : periodic ? i+(m-1)*m : i;
            result[4*i+3] = i < m*(m-1) ? i+m : periodic ? i-(m-1)*m : i;
        }
        return result;
    }

    TraceSheet(TraceSweep.Rule rule, int[] neighbour, double[] a, double[] b) {
        this.rule = rule;
        this.neighbour = neighbour;
        p = a.clone(); q = b.clone();
        int n = a.length;
        iceP = new double[n]; iceQ = new double[n];
        nextP = new double[n]; nextQ = new double[n];
        rp = new double[n]; rq = new double[n];
    }

    double first(int i) { return p[i] + iceP[i]; }
    double second(int i) { return q[i] + iceQ[i]; }

    // Co-limit the four independent face reconstructions. Their 1D end strips
    // overlap at corners, so separate one-face bounds would be insufficient.
    void move(double[] out) {
        Arrays.fill(nextP,0); Arrays.fill(nextQ,0);
        for (int i = 0; i < p.length; i++) {
            double mass = p[i]+q[i];
            rp[i] = mass > 0 ? p[i]/mass : -1;
            rq[i] = mass > 0 ? q[i]/mass : -1;
        }
        for (int i = 0; i < p.length; i++) {
            double mass = p[i]+q[i];
            if (mass == 0) continue;
            boolean swap = p[i] > q[i];
            double[] r = swap ? rq : rp;
            double centre = r[i], low = centre, high = centre, sent = 0, delta = 0;
            int t = i*4;
            for (int d = 0; d < 4; d++) {
                double end = r[neighbour[t+d]], back = r[neighbour[t+(d^1)]];
                if (end < 0) end = centre;
                if (back < 0) back = centre;
                low = min(low,end); high = max(high,end);
                double f = out[t+d];
                check(f >= 0);
                sent += f;
                double excess = f == 0 ? 0 : TraceSweep.end(rule,back,centre,end,f) - f*centre;
                correction[d] = excess;
                delta += excess;
            }
            check(sent < 1);
            // Retained minority share = centre - lambda * delta / (1 - sent).
            double lambda = 1;
            if (delta != 0) {
                double reserve = delta > 0 ? centre - low : high - centre;
                lambda = min(1, (1-sent)*reserve/abs(delta));
                if (lambda < 1-1e-12) limited++;
            }
            double a = p[i], b = q[i], slack = 128*ulp(mass);
            for (int d = 0; d < 4; d++) {
                double f = out[t+d];
                if (f == 0) continue;
                double change = (swap ? -lambda : lambda) * correction[d]*mass;
                double u = f*p[i] + change, v = f*q[i] - change;
                check(u >= -slack && u <= a+slack && v >= -slack && v <= b+slack);
                u = min(a,max(u,0)); v = min(b,max(v,0));
                a -= u; b -= v;
                int j = neighbour[t+d];
                nextP[j] += u; nextQ[j] += v;
            }
            nextP[i] += a; nextQ[i] += b;
        }
        System.arraycopy(nextP,0,p,0,p.length);
        System.arraycopy(nextQ,0,q,0,q.length);
    }

    void equilibrate(int i, double liquid) {
        check(liquid >= 0 && liquid <= 1);
        double l = p[i]+q[i], s = iceP[i]+iceQ[i], total = l+s;
        if (liquid*total < l) {
            double f = 1 - liquid*total/l, a = p[i]*f, b = q[i]*f;
            p[i] -= a; q[i] -= b; iceP[i] += a; iceQ[i] += b;
        } else if ((1-liquid)*total < s) {
            double f = 1 - (1-liquid)*total/s, a = iceP[i]*f, b = iceQ[i]*f;
            p[i] += a; q[i] += b; iceP[i] -= a; iceQ[i] -= b;
        }
    }
}
