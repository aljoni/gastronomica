package org.gastronomica.research;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.SplittableRandom;
import org.gastronomica.PanFilm;
import static java.lang.Math.*;
import static org.gastronomica.research.TraceSweep.check;

/** Independent strip integration and analytical translations. No physical diffusion or phase change. */
public final class TracerCheck {
    private static final double AX = .9, G = 9.81, AZ = sqrt(G*G - AX*AX), H = .0001;
    private static final double RHO = 900, MU = 1, L = AZ*H/AX, C = RHO*AX*H*H/(3*MU);
    private static final double SHIFT = .003;
    private enum Tag { TIP, COSINE, BAND, THIN, SINE, CONSTANT }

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

    private static double labelled(Tag tag, double z) {
        if (tag == Tag.TIP) return volume(min(.002,z));
        double v = volume(z), k = 2*PI / (H*.004);
        return .5*v + .35*sin(k*v)/k;
    }

    private static void profile(Tag tag, double[] p, double[] q, double front) {
        double dx = .04 / p.length;
        for (int i = 0; i < p.length; i++) {
            double z = front - i*dx;
            double total = RHO*dx*(volume(z)-volume(z-dx));
            p[i] = RHO*dx*(labelled(tag,z)-labelled(tag,z-dx));
            q[i] = total - p[i];
            check(p[i] >= 0 && q[i] >= 0);
        }
    }

    private static TraceSweep[] rules(double[] a, double[] b) {
        return Arrays.stream(TraceSweep.Rule.values()).map(r -> new TraceSweep(r,a,b)).toArray(TraceSweep[]::new);
    }

    /** Use only initial cell inventories and final bulk masses. No use of analytical marker position. */
    private static TraceSweep ordered(double[] a, double[] b, double[] carrier) {
        var result = new TraceSweep(TraceSweep.Rule.DONOR, a, b);
        int j = a.length-1;
        double left = a[j]+b[j];
        for (int i = carrier.length-1; i >= 0; i--) {
            double amount = carrier[i];
            result.a[i] = result.b[i] = 0;
            while (amount > 0) {
                while (left == 0 && j > 0) { j--; left = a[j] + b[j]; }
                if (left == 0) {
                    check(i == 0 && amount < 1e-11*carrier[0]);
                    break;
                }
                double cut = min(left,amount);
                result.a[i] += cut * (a[j]/(a[j]+b[j]));
                result.b[i] += cut * (b[j]/(a[j]+b[j]));
                left -= cut;
                amount -= cut;
            }
        }
        result.audit(carrier);
        return result;
    }

    private record Score(double depth, double first, double second, double meanFraction, double maxFraction) {}
    private static Score score(TraceSweep test, double[] a, double[] b, double[] kg, int begin, double detect) {
        double mass = 0, first = 0, second = 0, common = 0;
        double dm = 0, da = 0, db = 0, mean = 0, peak = 0;
        for (int i = begin; i < a.length; i++) {
            double w = a[i]+b[i], u = test.a[i]+test.b[i];
            mass += w; first += a[i]; second += b[i];
            dm += abs(w-kg[i]); da += abs(test.a[i]-a[i]); db += abs(test.b[i]-b[i]);
            if (min(w,u) >= detect) {
                double e = abs(test.a[i]/u - a[i]/w);
                common += min(w,u);
                mean += min(w,u)*e;
                peak = max(peak,e);
            }
        }
        return new Score(dm/mass, da/first, db/second, mean/common, peak);
    }

    // Full 2D, unchanged XIV Core. Square columns share the same y-independent initial condition.
    private static void old(double[] a, double[] b, double[] kg, TraceSweep test, int steps) {
        int n = a.length;
        var film = new PanFilm(n,false,false);
        film.orient(AX,0);
        for (int i = 0; i < n*n; i++) {
            int j = i % n;
            film.add(i,a[j],b[j],90000*(a[j]+b[j]));
        }
        film.step(SHIFT/C,30);
        check(film.steps() == steps);
        double bulk = 0, tip = 0, back = 0;
        for (int i = 0; i < n*n; i++) {
            int j = i % n;
            bulk += abs(kg[j] - film.mass(i));
            tip += abs(test.a[j] - film.origin0(i));
            back += abs(test.b[j] - film.origin1(i));
        }
        System.err.printf(Locale.ROOT,
            "pan-film/2 n=%d steps=%d full vs strip L1_kg bulk=%.5g tip=%.5g back=%.5g%n",
            n, steps, bulk, tip, back);
        check(bulk + tip + back < 1e-13);
    }

    private static void print(String run, Tag tag, int n, double mm, double control, int steps, String rule,
                              Score e, TraceSweep test) {
        System.out.printf(Locale.ROOT,"%s,%s,%d,%.3f,%.8g,%d,%s,%.10g,%.10g,%.10g,%.10g,%.10g,%.5g,%.5g%n",
                run,tag,n,mm,control,steps,rule,e.depth,e.first,e.second,e.meanFraction,e.maxFraction,
                test.worstClosure,test.worstMismatch);
    }

    private static void wave(Tag tag, int n, double front, int fixed, boolean full, Path profileDir) throws IOException {
        double dx = .04/n, line = RHO*dx*dx, rate = RHO/(3*MU*dx*dx);
        double[] a = new double[n], b = new double[n], kg = new double[n], h = new double[n];
        double[] signed = new double[n], net = new double[n];
        profile(tag,a,b,front);
        var tests = rules(a,b);
        for (int i = 0; i < n; i++) kg[i] = a[i]+b[i];
        int steps = 0;
        double duration = SHIFT/C, left = duration;
        while (fixed > 0 ? steps < fixed : left > 0) {
            double peak = 0;
            for (int i = 0; i < n; i++) {
                h[i] = kg[i]/line;
                peak = max(peak,h[i]);
            }
            double limit = .2 / (rate*peak*peak*(AZ*peak + 3*dx*AX));
            double dt = fixed > 0 ? duration/fixed : min(left,limit);
            check(dt > 0 && dt <= limit && left-dt < left);
            Arrays.fill(net,0);
            for (int i = 0; i < n-1; i++) {
                double diff = h[i]-h[i+1], head = AZ*diff + AX*dx;
                int j = head > 0 ? i : i+1;
                double u = h[j], v = min(h[i],h[i+1]);
                double secant = (u+v)*(u*u+v*v)*.25;
                double flux = diff > 0 ? AZ*diff*secant + AX*dx*u*u*u : head*secant;
                double f = u == 0 ? 0 : rate*dt*flux/u;
                check(abs(f) <= .201);
                signed[i] = abs(f*kg[j]) < Double.MIN_NORMAL ? 0 : f;
                net[i] -= signed[i]*kg[j];
                net[i+1] += signed[i]*kg[j];
            }
            for (int i = 0; i < n; i++) kg[i] += net[i];
            for (var test : tests) { test.move(signed,false); test.audit(kg); }
            left -= dt;
            steps++;
        }
        if (full) old(a,b,kg,tests[0],steps);
        var order = ordered(a,b,kg);
        profile(tag,a,b,front+SHIFT);
        if (profileDir != null) TraceProfile.write(profileDir,a,b,kg,line,tests,order);
        int begin = 0;
        while (begin*dx + 1e-14 < front-.005) begin++;
        for (var test : new TraceSweep[]{tests[0],tests[1],tests[2],order}) {
            var e = score(test,a,b,kg,begin,.1*H*line);
            print("wave",tag,n,front*1000,fixed,steps,test == order ? "ORDER" : test.rule.name(),e,test);
            if (n==320 && tag==Tag.TIP && front==.020 && fixed==0) {
                check(abs(e.depth-.006740790)<2e-9);
                if (test==tests[0]) check(abs(e.first-.2920721)<1e-7);
                if (test==tests[1]) check(e.first < .12);
                if (test==tests[2] || test==order) check(e.first < .03);
            }
        }
    }

    private static double primitive(Tag tag, double x) {
        double cycles = floor(x), r = x - cycles;
        return switch(tag) {
            case CONSTANT -> .37*x;
            case SINE -> .5*x - .4*cos(6*PI*x)/(6*PI);
            case BAND, THIN -> {
                double width = tag == Tag.BAND ? .117 : .003;
                yield cycles*width + min(width,max(0,r-.207));
            }
            default -> throw new AssertionError();
        };
    }

    private static void period(Tag tag, double[] a, double[] b, double shift) {
        int n = a.length;
        for (int i = 0; i < n; i++) {
            double x = i / (double)n - shift, y = (i+1.) / n - shift;
            a[i] = (primitive(tag,y)-primitive(tag,x))/(y-x);
            check(a[i] >= -1e-12 && a[i] <= 1+1e-12);
            a[i] = min(1,max(0,a[i]));
            b[i] = 1 - a[i];
        }
    }

    private static void period(Tag tag, int n, int factor) {
        double[] kg = new double[n], a = new double[n], b = new double[n], signed = new double[n];
        Arrays.fill(kg,1);
        period(tag,a,b,0);
        var tests = rules(a,b);
        double cfl = .237/factor;
        for (int leg = 1; leg <= 2; leg++) {
            Arrays.fill(signed, leg == 1 ? cfl : -cfl);
            for (int step = 0; step < n*factor; step++) {
                for (var test : tests) {
                    test.move(signed,true);
                    test.audit(kg);
                }
            }
            period(tag,a,b,leg == 1 ? .237 : 0);
            for (var test : tests) {
                var e = score(test,a,b,kg,0,.1);
                if (tag == Tag.CONSTANT) check(e.maxFraction < 1e-11);
                print(leg == 1 ? "turn" : "return",tag,n,0,cfl,n*factor*leg,test.rule.name(),e,test);
            }
        }
    }

    // Simultaneous opposite outflows, including stencils with a pure or nearly pure label.
    private static void checks() {
        var random = new SplittableRandom(4109);
        for (int k = 0; k < 100000; k++) {
            double a = random.nextDouble(), b = random.nextDouble(), c = random.nextDouble();
            if (k % 4 == 0) a = 0;
            if (k % 4 == 1) c = 1;
            if (k % 4 == 2) b = 1e-14;
            double f = random.nextDouble(), g = random.nextDouble()*(1-f);
            for (var rule : TraceSweep.Rule.values()) {
                double u = TraceSweep.end(rule,a,b,c,f), v = TraceSweep.end(rule,c,b,a,g);
                double comp = TraceSweep.end(rule,1-a,1-b,1-c,f);
                check(u >= 0 && v >= 0 && u+v <= b+1e-14 && abs(u+comp-f)<1e-14);
            }
        }
        // Two bands of width 1/8 at opposite ends of one cell have identical cell
        // averages. Half a cell of translation separates their exact destination cells.
        for (var test : rules(new double[]{0,.125,0},new double[]{1,.875,1})) {
            test.move(new double[]{.5,.5,.5},true);
            test.audit(new double[]{1,1,1});
            double near = 0, far = 0;
            for (int i = 0; i < 3; i++) {
                near += abs(test.a[i] - (i==1 ? .125 : 0));
                far += abs(test.a[i] - (i==2 ? .125 : 0));
            }
            check(max(near,far) >= .125);
        }
        System.err.println("PASS 100000 paired interval tests per local rule and subcell ambiguity bound");
    }

    public static void main(String[] args) throws IOException {
        boolean full = !Arrays.equals(args,new String[]{"strip"});
        if (args.length > 1) throw new IllegalArgumentException("Use strip or a profile directory");
        Path profileDir = args.length == 1 && full ? Path.of(args[0]) : null;
        checks();
        System.out.println("case,signal,n,front_mm,fixedStepsOrCFL,steps,rule,depth_L1,first_L1,second_L1,"
                + "fraction_MAE,fraction_peak,maxLabelResidual,maxCarrierMismatch");
        for (int n : new int[]{20,40,80,160,320,640,1280})
            wave(Tag.TIP,n,.020,0,full && (n==80 || n==320),n==320 ? profileDir : null);
        wave(Tag.TIP,320,.030,0,false,null);
        wave(Tag.TIP,320,.02013,0,false,null);
        for (int n : new int[]{40,80,160,320,640}) wave(Tag.COSINE,n,.020,0,false,null);
        for (int fixed : new int[]{2048,4096,8192}) wave(Tag.TIP,320,.020,fixed,false,null);
        for (Tag tag : new Tag[]{Tag.SINE,Tag.BAND,Tag.THIN,Tag.CONSTANT}) {
            for (int n : new int[]{40,80,160,320,640}) period(tag,n,2);
            for (int factor : new int[]{1,4,8}) period(tag,320,factor);
        }
        if (System.out.checkError()) throw new IOException("Table write failed");
    }
}
