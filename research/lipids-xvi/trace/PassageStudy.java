package org.gastronomica.research;

import java.util.Arrays;
import java.util.Locale;
import java.util.SplittableRandom;

import static java.lang.Math.*;
import static org.gastronomica.research.Mixture.require;

/** Three simultaneous passive origins. Known kinematics with a covered reach and an exposed reach. */
public final class PassageStudy {
    private static final double MOVE = .237, EDGE = .207;
    private static final String[] STAGE = {"inside","hold","turn","reenter","return"};
    private static final double[] POS = {MOVE,MOVE,2*MOVE,MOVE,0};
    private static final int[] DIR = {1,0,1,-1,-1};

    private static double smooth(double l, double r) {
        return .5*(r-l) + .35*(cos(6*PI*l)-cos(6*PI*r))/(6*PI);
    }

    // All lengths here are normalized by circuit length. "gap" is a depth ratio.
    private static double capacity(int i, int n, double gap) {
        return i >= 2*n/5 && i < 3*n/5 ? gap : 1;
    }

    private static double coordinate(int i, int n, double gap) {
        double x = i/(double)n;
        return (x - (1-gap)*max(0,min(x,.6)-.4))/(.8+.2*gap);
    }

    // Intersect a cell with all copies of the periodic pulse, integrating the smooth background
    // only in the complement. All carrier masses are measured in units of a single cell.
    private static double[][] profile(int n, double width, double shift, double gap) {
        double[][] m = new double[3][n];
        for (int i = 0; i < n; i++) {
            double l = coordinate(i,n,gap)-shift, r = coordinate(i+1,n,gap)-shift;
            double a = 0, b = 0, c = 0, x = l;
            for (int j = -1; j <= 1; j++) {
                double p = max(l,EDGE+j), q = min(r,EDGE+width+j);
                if (p >= q) continue;
                a += q-p;
                b += smooth(x,p);
                c += p-x-smooth(x,p);
                x = q;
            }
            b += smooth(x,r);
            c += r-x-smooth(x,r);
            require(a >= 0 && b >= 0 && c >= 0 && abs(a+b+c-(r-l)) < 1e-14);
            m[0][i] = capacity(i,n,gap)*a/(r-l);
            m[1][i] = capacity(i,n,gap)*b/(r-l);
            m[2][i] = capacity(i,n,gap)*c/(r-l);
        }
        return m;
    }

    // Exact translation of piecewise constant initial cell inventories. No re-mixing.
    private static double[][] ordered(double[][] start, double shift) {
        int n = start[0].length;
        double[][] m = new double[3][n];
        int offset = (int)floor(n*shift);
        double f = n*shift-offset;
        for (int k = 0; k < m.length; k++) {
            for (int i = 0; i < n; i++) {
                int j = Math.floorMod(i-offset,n);
                m[k][i] = (1-f)*start[k][j] + f*start[k][(j+n-1)%n];
            }
        }
        return m;
    }

    private static void report(double ratio, double width, int factor, int step, Mixture t, String method, double[][] exact) {
        int n = exact[0].length;
        for (int k = 0; k < exact.length; k++) {
            double gap = 0, open = 0, ref = 0, peak = 0, mixing = 0, bias = 0;
            for (int i = 0; i < n; i++) {
                double x = t.mass[k][i], y = exact[k][i];
                double m = t.mass[0][i]+t.mass[1][i]+t.mass[2][i];
                double f = x/m, v = y/capacity(i,n,ratio);
                require(f >= 0 && f <= 1);
                double e = abs(x-y);
                ref += y;
                peak = max(peak,abs(f-v));
                if (i >= 2*n/5 && i < 3*n/5) {
                    gap += e;
                    bias += x-y;
                } else open += e;
                mixing += m*f*(1-f)-y*(1-v);
            }
            System.out.printf(Locale.ROOT,
                "%.3f,%d,%d,%.6f,%s,%s,%c,%.10g,%.10g,%.10g,%.10g,%.10g,%.10g,%.5g,%.5g,%.5g,%d%n",
                width,n,factor*n,MOVE*(.8+.2*ratio)/(factor*ratio),STAGE[step],method,'A'+k,
                (gap+open)/ref,gap/ref,open/ref,bias/ref,peak,mixing/ref,
                t.worstDrift,t.worstMismatch,t.worstTransfer,t.rounded);
            if (method.equals("ORDER") && step == 4) require(gap+open == 0);
        }
    }

    private static void run(int n, double width, int factor, double ratio) {
        double[] carrier = new double[n], faces = new double[n];
        for (int i = 0; i < n; i++) carrier[i] = capacity(i,n,ratio);
        double[][] start = profile(n,width,0,ratio);
        var trials = WaveStudy.studies(start);
        Mixture order = new Mixture(Mixture.Law.DONOR,start);
        for (int j = 0; j < STAGE.length; j++) {
            double[][] ref = profile(n,width,POS[j],ratio);
            for (int i = 0; i < n; i++) {
                int donor = DIR[j] < 0 ? (i+1)%n : i;
                faces[i] = DIR[j]*MOVE*(.8+.2*ratio)/(factor*carrier[donor]);
            }
            for (var law : Mixture.Law.values()) {
                var t = trials[law.ordinal()];
                if (DIR[j] == 0) {
                    double[][] saved = {t.mass[0].clone(),t.mass[1].clone(),t.mass[2].clone()};
                    for (int k = 0; k < 16; k++) {
                        t.advance(faces,true);
                        t.audit(carrier);
                    }
                    require(Arrays.deepEquals(saved,t.mass));
                } else {
                    for (int k = 0; k < n*factor; k++) {
                        t.advance(faces,true);
                        t.audit(carrier);
                    }
                }
                report(ratio,width,factor,j,t,law.name(),ref);
            }
            if (factor == 2 && ratio == 1) {
                order.mass = ordered(start,POS[j]);
                order.audit(carrier);
                report(ratio,width,factor,j,order,"ORDER",ref);
            }
        }
    }

    private static void adversarial() {
        double[][] common = {{.125,.125,.125,.125,.125},{.25,.25,.25,.25,.25},{.625,.625,.625,.625,.625}};
        for (var t : WaveStudy.studies(common)) {
            for (int step = 0; step < 100; step++) t.advance(new double[]{.5,.5,.5,.5,.5},true);
            require(Arrays.deepEquals(common,t.mass));
        }
        for (double bad : new double[]{Double.NaN,Double.POSITIVE_INFINITY,.5000001}) {
            boolean refused = false;
            try {
                new Mixture(Mixture.Law.SWITCH,common).advance(new double[]{0,-.5,bad,0,0},false);
            } catch (IllegalArgumentException expected) { refused = true; }
            require(refused);
        }
        var r = new SplittableRandom(1603);
        int n = 16;
        for (int sample = 0; sample < 2000; sample++) {
            double[][] start = new double[4][n];
            double[] carrier = new double[n], end = new double[n], signed = new double[n];
            for (int i = 0; i < n; i++) {
                for (int k = 0; k < 4; k++) {
                    start[k][i] = k != i && r.nextBoolean() ? 0 : r.nextDouble();
                    carrier[i] += start[k][i];
                }
                end[i] = carrier[i];
                signed[i] = r.nextDouble()-.5;
            }
            if (sample%2 == 0) { signed[0] = 0; signed[1] = 1; signed[2] = 0; }
            for (int i = 0; i < n; i++) {
                int j = (i+1)%n;
                double v = signed[i]*carrier[signed[i]>0 ? i : j];
                end[i] -= v;
                end[j] += v;
            }
            for (var t : WaveStudy.studies(start)) {
                t.advance(signed,true);
                t.audit(end);
            }
        }
    }

    public static void main(String[] args) {
        require(args.length == 0 || Arrays.equals(args,new String[]{"narrow-gap"}));
        double ratio = args.length == 0 ? 1 : .6;
        if (ratio == 1) adversarial();
        System.out.println("pulseWidth,n,stepsPerLeg,Courant,stage,method,origin,L1,gapL1,openL1,gapBias,"
            + "maxFractionError,excessMix,maxDrift,maxMismatch,maxTransferResidual,roundoffEvents");
        for (double width : new double[]{.117,.003}) {
            for (int n : new int[]{40,80,160,320,640}) run(n,width,2,ratio);
            for (int f : new int[]{1,4,8}) run(320,width,f,ratio);
        }
        require(!System.out.checkError());
    }
}
