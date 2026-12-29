package org.gastronomica.research;

import java.util.Arrays;
import java.util.Locale;
import static java.lang.StrictMath.*;
import static org.gastronomica.research.Mixture.require;

/** Synthetic test. Distances are fractions of total carrier mass unless otherwise indicated. */
public final class PulseStudy {
    private static final int[] R = {1,4,16,64};
    private record Leg(String name, int endPermille, int gapPermille) {}
    private static final Leg HOLD = new Leg("hold",237,600);
    private static final Leg[] BASE = {
        new Leg("inside",237,600), HOLD, new Leg("turn",474,600),
        new Leg("reenter",237,600), new Leg("return",0,600)
    };
    private static final Leg[] LAPS = {
        BASE[0], HOLD, BASE[2], new Leg("lap1",1474,600), new Leg("lap2",2474,600),
        new Leg("lap3",3474,600), new Leg("reverse1",2474,600),
        new Leg("reverse2",1474,600), new Leg("reverse3",474,600), BASE[3], BASE[4]
    };
    private static final Leg[] SQUEEZE = {
        new Leg("compress",291,150), new Leg("stationary",291,150),
        new Leg("squeeze",291,75), new Leg("open",291,150), new Leg("turn",474,600),
        new Leg("reverse",291,150), BASE[4]
    };

    // Source averaging in exact tick intervals. Use the sinusoid midpoint integral
    // on either side of the pulse to avoid subtracting almost equal antiderivatives.
    private static double smooth(long x, long y, long total) {
        if (x >= y) return 0;
        double period = 3*PI/total;
        return .5*(y-x)+.35*sin((x+y)*period)*sin((y-x)*period)/period;
    }

    private record Source(long[] edge, double[][] share) {
        Source(long[] width, int r, long total, long start, long end) {
            this(new long[width.length*r+1],new double[3][width.length*r]);
            for (int i = 0; i+1 < edge.length; i++) {
                long a = edge[i], span = width[i/r]/r, b = edge[i+1] = a+span;
                if (start == end) {
                    share[0][i] = .25;
                    share[1][i] = .75*smooth(a,b,total)/span;
                    share[2][i] = .75-share[1][i];
                    continue;
                }
                long occupied = max(0,min(b,end)-max(a,start));
                double background = smooth(a,min(start,b),total) + smooth(max(a,end),b,total);
                share[0][i] = (double)occupied/span;
                share[1][i] = background/span;
                share[2][i] = ((span-occupied)-background)/span;
            }
            require(edge[edge.length-1] == total);
        }
    }

    // Independent exact oracle in cumulative mass, evaluated directly from the imposed
    // boundary geometry and total displacement. No face integration or parcel samples.
    private static double cdf(double x, double start, double end, int k) {
        if (start == end) {
            double b = .75*(.5*x+.35*(1-cos(6*PI*x))/(6*PI));
            return k == 0 ? .25*x : k == 1 ? b : .75*x-b;
        }
        if (k == 0) return max(0,min(end,x)-start);
        double b = .5*x + .35*(1-cos(6*PI*x))/(6*PI);
        double edge = min(end,max(start,x));
        b -= .5*(edge-start)+.35*(cos(6*PI*start)-cos(6*PI*edge))/(6*PI);
        return k == 1 ? b : x-cdf(x,start,end,0)-b;
    }

    private static double primitive(double x, double p, double q, int k) {
        double turns = floor(x);
        return turns*cdf(1,p,q,k) + cdf(x-turns,p,q,k);
    }

    private static double[][] exact(int n, Leg leg, double start, double end) {
        double[][] result = new double[3][n];
        double g = leg.gapPermille*.001, h = (4.6-g)/4;
        double l = -leg.endPermille*.001;
        for (int i = 0; i < n; i++) {
            double x = (i+1.0)/n;
            double r = (h*x + (g-h)*max(0,min(x,.6)-.4))/.92 - leg.endPermille*.001;
            for (int k = 0; k < 3; k++) {
                result[k][i] = .92*n*(primitive(r,start,end,k)-primitive(l,start,end,k));
            }
            l = r;
        }
        return result;
    }

    private final int n, factor, width, phase;
    private final long unit, total, start, end;
    private final long[] depth, next, flux;
    private final double[] fractions, carrier;
    private final Ordered path;
    private final Source[] input = new Source[R.length];
    private final Mixture sw;
    private final String name;
    private long gap;
    private int displacement;
    private double maxCourant;

    private PulseStudy(String name, int n, int factor, int width, int phase) {
        require(n%5 == 0 && phase >= 0 && phase < 400);
        this.n = n;
        this.name = name;
        this.width = width;
        this.phase = phase;
        this.factor = factor;
        unit = multiplyExact(1_000_000L,factor*n);
        total = multiplyExact(unit/100*n,92);
        start = total/1000*207 + unit/400*phase;
        end = start+total/1000*width;
        require(total%1000 == 0 && end < total);
        gap = unit/10*6;
        depth = new long[n];
        next = new long[n];
        flux = new long[n];
        carrier = new double[n];
        fractions = new double[n];
        fill(depth,gap);
        path = new Ordered(depth);
        for (int j = 0; j < R.length; j++) input[j] = new Source(depth,R[j],total,start,end);
        sw = new Mixture(Mixture.Law.SWITCH,path.observe(input[0].edge,input[0].share,unit).mean());
    }

    private void fill(long[] dst, long g) {
        require((unit*46/10-g)%4 == 0);
        long h = (unit*46/10-g)/4;
        for (int i = 0; i < n; i++) dst[i] = i >= 2*n/5 && i < 3*n/5 ? g : h;
    }

    private void move(Leg leg) {
        long change = unit/1000*leg.gapPermille-gap;
        long travel = total/1000*(leg.endPermille-displacement);
        boolean stopped = change == 0 && travel == 0;
        int steps = stopped ? 16 : factor*n*max(1,(abs(leg.endPermille-displacement)+299)/300);
        require(change%steps == 0 && travel%steps == 0);
        fill(next,gap+change/steps);
        long q = travel/steps;
        for (int i = 0; i < n; i++) {
            q += depth[i]-next[i];
            flux[i] = q;
        }
        require(q == travel/steps);
        double[][] frozen = stopped ? Arrays.stream(sw.mass).map(double[]::clone).toArray(double[][]::new) : null;
        for (int t = 1; t <= steps; t++) {
            for (int i = 0; i < n; i++) {
                long donor = depth[flux[i] >= 0 ? i : (i+1)%n];
                fractions[i] = (double)flux[i]/donor;
                maxCourant = max(maxCourant,abs(fractions[i]));
            }
            path.advance(flux,next);
            sw.advance(fractions,true);
            for (int i = 0; i < n; i++) {
                depth[i] = next[i];
                carrier[i] = (double)depth[i]/unit;
            }
            sw.audit(carrier);
            if (t < steps) fill(next,gap+change/steps*(t+1));
        }
        if (stopped) require(Arrays.deepEquals(frozen,sw.mass));
        gap += change;
        displacement = leg.endPermille;
    }

    private void score(String stage, int r, double[][] value, Ordered.View allowed, double[][] exact) {
        double closure = 0;
        for (int i = 0; i < n; i++) closure += abs(value[0][i]+value[1][i]+value[2][i]-carrier[i]);
        closure /= .92*n;
        require(closure < 1e-10);
        for (int k = 0; k < 3; k++) {
            double absL1 = 0, peak = 0, mix = 0, uncertainty = 0, beyond = 0, mass = 0;
            double ref = .92*n*cdf(1,(double)start/total,(double)end/total,k);
            for (int i = 0; i < n; i++) {
                double m = value[k][i], y = exact[k][i], capacity = carrier[i];
                double lo = allowed.lower()[k][i], hi = allowed.upper()[k][i];
                require(m >= 0 && m <= capacity+1e-10);
                require(y >= lo-1e-10 && y <= hi+1e-10);
                double e = abs(m-y);
                mass += m;
                absL1 += e;
                peak = max(peak,e/capacity);
                mix += m*(1-m/capacity)-y*(1-y/capacity);
                uncertainty = max(uncertainty,(hi-lo)/capacity);
                beyond += max(0,max(m-hi,lo-m));
            }
            double drift = abs(mass-ref)/ref;
            require(drift < 1e-10);
            if (r != 0) {
                require(beyond/ref < 1e-10);
                if (stage.equals("return")) require(absL1/ref < 1e-10);
            }
            if (name.equals("base") && phase == 0 && n == 320 && factor == 2 && width == 3 &&
                    stage.equals("turn") && r == 0 && k == 0) require(abs(absL1/ref-1.269988191)<1e-5);
            System.out.printf(Locale.ROOT,
                "%s,%d,%d,%d,%d,%s,%s,%d,%c,%.10g,%.10g,%.10g,%.10g,%.10g,%.10g,%.6g,%.5g,%.5g,%d,%d%n",
                name,width,n,factor,phase,stage,r == 0 ? "SWITCH" : "ORDER",max(1,r),'A'+k,
                absL1/(.92*n),absL1/ref,peak,mix/ref,uncertainty,beyond/ref,maxCourant,
                r == 0 ? sw.worstDrift : drift, r == 0 ? sw.worstMismatch : closure,
                r == 0 ? sw.rounded : 0,r == 0 ? sw.divergent : 0);
        }
    }

    private void run(Leg[] history) {
        for (Leg leg : history) {
            move(leg);
            var ref = exact(n,leg,(double)start/total,(double)end/total);
            for (int j = 0; j < input.length; j++) {
                var view = path.observe(input[j].edge,input[j].share,unit);
                if (j == 0) score(leg.name,0,sw.mass,view,ref);
                score(leg.name,R[j],view.mean(),view,ref);
            }
        }
    }

    public static void main(String[] args) {
        require(args.length == 0);
        try {
            new PulseStudy("rejected",160,2,3,0).move(SQUEEZE[0]);
            throw new AssertionError("Coarse changing-gap step accepted");
        } catch (IllegalArgumentException invalid) {
            require(invalid.getMessage().startsWith("Donor exceeded"));
        }
        System.out.println("experiment,widthPermille,n,factor,offset400,stage,rule,sourceBinsPerCell,origin,"
            + "absoluteL1,relativeL1,peakFractionError,excessMix,peakBoundWidth,outsideBoundsRelative,"
            + "maxCourant,drift,closure,roundoffEvents,twoExitEvents");
        for (int width : new int[]{3,117}) {
            for (int n : new int[]{80,160,320,640,1280})
                new PulseStudy("base",n,2,width,0).run(BASE);
            for (int factor : new int[]{1,4,8})
                new PulseStudy("base",320,factor,width,0).run(BASE);
            for (int n : new int[]{160,320,325,640})
                new PulseStudy("changing",n,4,width,0).run(SQUEEZE);
            new PulseStudy("laps",320,2,width,0).run(LAPS);
        }
        for (int j = 1; j < 16; j++) new PulseStudy("base",320,2,3,j*25).run(BASE);
        // The first phase sweep is commensurate with 16 and 64 source bins.
        for (int j = 1; j < 25; j++) new PulseStudy("base",320,2,3,j*16).run(BASE);
        for (int j : new int[]{1,7}) new PulseStudy("base",1280,2,3,j*25).run(BASE);
        // Independent spatial comparison at 1280 steps per leg.
        for (int n : new int[]{80,160,1280}) new PulseStudy("base",n,1280/n,3,0).run(BASE);
        for (int n : new int[]{160,320}) new PulseStudy("changing",n,2560/n,3,0).run(SQUEEZE);
        for (int n : new int[]{160,320,640}) new PulseStudy("smooth",n,2,0,0).run(BASE);
        require(!System.out.checkError());
    }
}
