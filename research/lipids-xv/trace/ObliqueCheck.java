package org.gastronomica.research;

import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import static java.lang.Math.*;
import static org.gastronomica.research.TraceSweep.check;

/** Exact cell averages on a periodic square. Translate both coordinates by 0.161, then reverse. */
public final class ObliqueCheck {
    private static final double TRAVEL = .161;

    private static double triangle(double t) {
        if (t <= -1) return 0;
        if (t >= 1) return 1;
        if (t < 0) return .5*(1+t)*(1+t);
        return 1-.5*(1-t)*(1-t);
    }

    private static double average(int i, int m, int sign, boolean band, double shift) {
        double z = ((i%m+.5) + sign*(i/m+.5))/m - (1+sign)*shift;
        z -= floor(z);
        if (band) return triangle((.324-z)*m)-triangle((.207-z)*m);
        double k = 3*PI/m;
        return .5 + .4*sin(6*PI*z)*pow(sin(k)/k,2);
    }

    private static void run(int m, int sign, boolean band, int factor) {
        int[] neighbour = TraceSheet.geometry(m,true);
        double[] a = new double[m*m], b = new double[m*m], out = new double[4*m*m];
        for (int i = 0; i < a.length; i++) {
            a[i] = average(i,m,sign,band,0); b[i] = 1-a[i];
        }
        double mass = Arrays.stream(a).sum();
        var fields = Arrays.stream(TraceSweep.Rule.values()).map(r -> new TraceSheet(r,neighbour,a,b))
                .toArray(TraceSheet[]::new);
        for (int leg = 1; leg <= 2; leg++) {
            for (int j = 0; j < out.length; j++) out[j] = (j&1)==(leg&1) ? TRAVEL/factor : 0;
            for (int k = 0; k < m*factor; k++) for (var field : fields) field.move(out);
            for (var field : fields) {
                double err = 0, max = 0, mismatch = 0, total = 0;
                for (int i = 0; i < a.length; i++) {
                    double p = field.first(i), q = field.second(i);
                    double error = abs(p - average(i,m,sign,band,leg == 1 ? TRAVEL : 0));
                    check(p >= 0 && q >= 0 && (band || (p >= .1-1e-12 && p <= .9+1e-12)));
                    err += error;
                    max = max(max,error);
                    total += p;
                    mismatch += abs(p+q-1);
                }
                check(abs(total/mass-1)<1e-10 && mismatch/a.length<1e-11);
                System.out.printf(Locale.ROOT,"%s,%s,%s,%d,%d,%.6g,%s,%.9g,%.9g,%.5g,%.5g,%d%n",
                    leg == 1 ? "turn" : "return", band ? "band" : "sine", sign > 0 ? "across" : "along",
                    m,m*factor*leg,TRAVEL/factor,field.rule,err/mass,max,total/mass-1,mismatch/a.length,field.limited);
            }
        }
    }

    // A high corner contrast sends the same scarce label through several faces.
    // A sum of independent 1D proposals can exceed inventory.
    private static void corner() {
        int m = 3;
        double[] a = new double[9], b = new double[9], out = new double[36];
        a[4] = .1; a[5] = a[7] = 1;
        for (int i = 0; i < a.length; i++) b[i] = 1-a[i];
        out[17] = out[19] = .2;
        var rule = TraceSweep.Rule.TWO_STATE;
        check(2*TraceSweep.end(rule,0,.1,1,.2) > a[4]);
        var field = new TraceSheet(rule,TraceSheet.geometry(m,false),a,b);
        field.move(out);
        check(field.limited == 1 && field.p[4] >= 0 && field.p[4] < 1e-15
                && abs(field.p[5]-1.05)<1e-15 && abs(field.p[7]-1.05)<1e-15);
        System.err.println("PASS sharp corner requires joint outgoing limiter");
    }

    public static void main(String[] args) throws IOException {
        corner();
        System.out.println("leg,signal,motion,n,steps,CFL_per_axis,rule,L1,peak,labelResidual,carrierMismatch,limited");
        for (boolean band : new boolean[]{true,false}) for (int sign : new int[]{1,-1}) {
            for (int n : new int[]{40,80,160}) run(n,sign,band,1);
            run(80,sign,band,2);
        }
        if (System.out.checkError()) throw new IOException("Table write failed");
    }
}
