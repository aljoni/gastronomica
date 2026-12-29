package org.gastronomica.research;

import static java.lang.Math.*;
import static org.gastronomica.research.Mixture.require;
import java.util.Arrays;
import java.util.Locale;

/** XV travelling wave. Common carrier and scoring adapted from XV TracerCheck. */
public final class WaveStudy {
    private static final double AX = .9, AZ = sqrt(9.81*9.81 - AX*AX), H = .0001;
    private static final double RHO = 900, MU = 1, L = AZ*H/AX, C = RHO*AX*H*H/(3*MU);

    private static double volume(double distance) {
        if (distance <= 0) return 0;
        double z = distance/L, lo = z, hi = z+1;
        for (int k = 0; k < 80; k++) {
            double w = .5*(lo+hi);
            if (w - tanh(w) < z) lo = w; else hi = w;
        }
        double w = .5*(lo+hi);
        return H*L*(log(cosh(w)) - .5*tanh(w)*tanh(w));
    }

    private static double labelled(boolean tip, double z) {
        if (tip) return volume(min(.002,z));
        double v = volume(z), k = 2*PI / (H*.004);
        return .5*v + .35*sin(k*v)/k;
    }

    private static double[][] profile(boolean tip, int n, double front) {
        double dx = .04 / n;
        double[][] m = new double[2][n];
        for (int i = 0; i < n; i++) {
            double z = front - i*dx;
            double total = RHO*dx*(volume(z)-volume(z-dx));
            m[0][i] = RHO*dx*(labelled(tip,z)-labelled(tip,z-dx));
            m[1][i] = total-m[0][i];
        }
        return m;
    }

    static Mixture[] studies(double[][] start) {
        return Arrays.stream(Mixture.Law.values()).map(law -> new Mixture(law,start)).toArray(Mixture[]::new);
    }

    private static void run(boolean tip, int n, double front, int fixed) {
        double dx = .04/n, line = RHO*dx*dx, rate = RHO/(3*MU*dx*dx);
        double[] kg = new double[n], h = new double[n], signed = new double[n], net = new double[n];
        double[][] start = profile(tip,n,front);
        var tests = studies(start);
        for (int i = 0; i < n; i++) kg[i] = start[0][i]+start[1][i];
        int steps = 0;
        double duration = .003/C, left = duration;
        while (fixed > 0 ? steps < fixed : left > 0) {
            double peak = 0;
            for (int i = 0; i < n; i++) {
                h[i] = kg[i]/line;
                peak = max(peak,h[i]);
            }
            double limit = .2 / (rate*peak*peak*(AZ*peak + 3*dx*AX));
            double dt = fixed > 0 ? duration/fixed : min(left,limit);
            require(dt > 0 && dt <= limit && left-dt < left);
            Arrays.fill(net,0);
            for (int i = 0; i < n-1; i++) {
                double diff = h[i]-h[i+1], head = AZ*diff + AX*dx;
                int j = head > 0 ? i : i+1;
                double u = h[j], v = min(h[i],h[i+1]);
                double secant = (u+v)*(u*u+v*v)*.25;
                double flux = diff > 0 ? AZ*diff*secant + AX*dx*u*u*u : head*secant;
                double f = u == 0 ? 0 : rate*dt*flux/u;
                require(abs(f) <= .201);
                signed[i] = abs(f*kg[j]) < Double.MIN_NORMAL ? 0 : f;
                net[i] -= signed[i]*kg[j];
                net[i+1] += signed[i]*kg[j];
            }
            for (int i = 0; i < n; i++) kg[i] += net[i];
            for (var t : tests) { t.advance(signed,false); t.audit(kg); }
            left -= dt;
            steps++;
        }
        double[][] exact = profile(tip,n,front+.003);
        for (var law : Mixture.Law.values()) {
            var t = tests[law.ordinal()];
            double bulk = 0, a = 0, b = 0, de = 0, da = 0, db = 0, peak = 0;
            for (int i = 0; i < n; i++) {
                if (i*dx+1e-14 < front-.005) continue;
                double m = exact[0][i]+exact[1][i], u = t.mass[0][i]+t.mass[1][i];
                bulk += m; a += exact[0][i]; b += exact[1][i];
                de += abs(kg[i]-m); da += abs(t.mass[0][i]-exact[0][i]); db += abs(t.mass[1][i]-exact[1][i]);
                if (min(m,u) >= .1*H*line) peak = max(peak,abs(exact[0][i]/m - t.mass[0][i]/u));
            }
            System.out.printf(Locale.ROOT,"%s,%d,%.3f,%d,%s,%.10g,%.10g,%.10g,%.10g,%.5g,%.5g,%.5g,%d,%d%n",
                tip ? "tip" : "cosine",n,front*1e3,steps,law,de/bulk,da/a,db/b,peak,
                t.worstDrift,t.worstMismatch,t.worstTransfer,t.rounded,t.divergent);
            if (n == 320 && front == .020 && fixed == 0) {
                double[] controls = tip ? new double[]{.2920721191,.1116604939,.02812642291}
                                        : new double[]{.1649209342,.02055147830,.08173998884};
                if (law.ordinal()<3) require(abs(da/a-controls[law.ordinal()])<1e-4);
                require(abs(de/bulk-.006740789797)<1e-9);
            }
        }
    }

    public static void main(String[] args) {
        System.out.println("signal,n,start_mm,steps,method,depth_L1,first_L1,second_L1,maxFractionError,"
            + "maxDrift,maxMismatch,maxTransferResidual,roundoffEvents,divergentCells");
        for (boolean tip : new boolean[]{true,false}) {
            for (int n : new int[]{40,80,160,320,640}) run(tip,n,.020,0);
            run(tip,320,.02013,0);
            for (int steps : new int[]{2048,4096,8192}) run(tip,320,.020,steps);
        }
        require(!System.out.checkError());
    }
}
