package org.gastronomica.research;

import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import org.gastronomica.PanFilm;
import static java.lang.Math.*;
import static org.gastronomica.research.TraceSweep.check;

/** Passive phase labels driven by a live, unaltered PanFilm. Never writes alternative labels to Core. */
public final class PhaseTrace {
    private final int m, n;
    private final PanFilm film;
    private final TraceSheet[] sheets;
    private final double[] out, h, l, dm, de, before;
    private final double origin0, origin1, initialHeat;

    private PhaseTrace(PanFilm f) {
        m = f.nx(); n = m*m;
        film = f;
        int[] edges = TraceSheet.geometry(m,false);
        double[] p = new double[n], q = new double[n];
        for (int i = 0; i < n; i++) {
            p[i] = f.origin0(i)-f.frozenOrigin0(i);
            q[i] = f.origin1(i)-f.frozenOrigin1(i);
        }
        sheets = Arrays.stream(TraceSweep.Rule.values()).map(r -> new TraceSheet(r,edges,p,q))
                .toArray(TraceSheet[]::new);
        for (var s : sheets) for (int i = 0; i < n; i++) {
            s.iceP[i] = f.frozenOrigin0(i);
            s.iceQ[i] = f.frozenOrigin1(i);
        }
        origin0 = f.origin0(); origin1 = f.origin1(); initialHeat = f.enthalpy()-f.heat();
        out = new double[4*n]; h = new double[n]; l = new double[n];
        dm = new double[n]; de = new double[n]; before = new double[n];
    }

    private void face(int i, int j, int d, double accel, double scale) {
        double g = film.az(), diff = h[i] - h[j], tilt = accel * film.dx();
        double head = g * diff + tilt;
        if (head < 0) {
            int k = i; i = j; j = k;
            d ^= 1; diff = -diff; head = -head; tilt = -tilt;
        }
        if (head == 0 || l[i] == 0) return;
        double u = l[i], v = min(u,max(0,u-diff));
        double secant = (u+v)*(u*u+v*v);
        double integrated = tilt > 0 && diff > 0 ? g*diff*secant + 4*tilt*u*u*u : head*secant;
        double share = scale*integrated/u;
        double mass = share*film.liquidMass(i);
        if (mass < Double.MIN_NORMAL) return;
        out[4*i+d] = share;
        double heat = mass*(60000 + 1000*film.temperature(i));
        dm[i] -= mass; dm[j] += mass;
        de[i] -= heat; de[j] += heat;
    }

    private void step(double dt, double bath) {
        double dx = film.dx(), scale = .25*dt*(900/(3*dx*dx));
        Arrays.fill(out,0); Arrays.fill(dm,0); Arrays.fill(de,0);
        for (int i = 0; i < n; i++) {
            h[i] = film.height(i); l[i] = film.liquidMass(i)/(900*dx*dx);
        }
        for (int i = 0; i < n; i++) {
            if (i%m < m-1) face(i,i+1,1,film.ax(),scale);
            if (i < n-m) face(i,i+m,3,film.ay(),scale);
        }
        for (int i = 0; i < n; i++) {
            double kg = film.mass(i)+dm[i];
            double energy = film.enthalpy(i)+de[i];
            before[i] = kg == 0 ? 0 : min(1,max(0,(energy/kg - 5000)/75000));
        }
        long previous = film.steps();
        film.step(dt,bath);
        check(film.steps() == previous + 1);
        for (var s : sheets) s.move(out);
        for (int i = 0; i < n; i++) if (film.mass(i) > 0) {
            double after = film.liquidMass(i)/film.mass(i);
            for (var s : sheets) {
                s.equilibrate(i,before[i]);
                s.equilibrate(i,after);
            }
        }
    }

    private static PanFilm mound(int m) {
        int quad = 640;
        var f = new PanFilm(m,true,false);
        double[] a = new double[m*m], b = new double[m*m];
        double pitch = .04/quad;
        for (int x = 0; x < quad; x++) for (int y = 0; y < quad; y++) {
            double u = (x+.5)*pitch-.020, v = (y+.5)*pitch-.020;
            double r = (u*u+v*v)/(.005*.005);
            if (r >= 1) continue;
            var field = r < .25 ? a : b;
            field[x*m/quad + m*(y*m/quad)] += 900*pitch*pitch*.0005*(1-r);
        }
        for (int i = 0; i < m*m; i++) f.add(i,a[i],b[i],90000*(a[i]+b[i]));
        check(abs(f.mass()/(.5*900*PI*.005*.005*.0005)-1)<1e-5);
        return f;
    }

    private record State(int m, double[] a, double[] b) {}
    private static double distance(double[] p, double[] q) {
        int small = (int)sqrt(p.length), large = (int)sqrt(q.length);
        check(large % small == 0);
        double[] projected = new double[p.length];
        for (int i = 0; i < q.length; i++)
            projected[(i%large)*small/large + small*((i/large)*small/large)] += q[i];
        double error = 0;
        for (int i = 0; i < p.length; i++) error += abs(p[i]-projected[i]);
        return error/Arrays.stream(q).sum();
    }

    private State sample(String study, int t, double dt, TraceSheet s, State ref) {
        double[] a = new double[n], b = new double[n];
        double mismatch = 0, donor = 0, x0 = 0, x1 = 0, trackedIce = 0;
        for (int i = 0; i < n; i++) {
            check(s.p[i] >= 0 && s.q[i] >= 0 && s.iceP[i] >= 0 && s.iceQ[i] >= 0);
            a[i] = s.first(i); b[i] = s.second(i);
            mismatch += abs(s.p[i]+s.q[i]-film.liquidMass(i))
                    + abs(s.iceP[i]+s.iceQ[i]-film.frozenOrigin0(i)-film.frozenOrigin1(i));
            donor += abs(a[i] - film.origin0(i));
            x0 += a[i] * film.x(i);
            x1 += b[i] * film.x(i);
            trackedIce += s.iceP[i];
        }
        double closure = max(abs(Arrays.stream(a).sum()-origin0),abs(Arrays.stream(b).sum()-origin1));
        check(closure < 1e-15 && mismatch < 1e-15);
        if (s.rule == TraceSweep.Rule.DONOR) check(donor < 1e-15);
        check(abs(film.enthalpy()-film.heat()-initialHeat) < 1e-10);
        check(abs(film.gravity()+film.dissipation()-film.tiltWork()-film.lift()) < 1e-14);
        System.out.printf(Locale.ROOT,
            "%s,%d,%s,%d,%s,%.10g,%.10g,%.10g,%.10g,%.10g,%.10g,%.10g,%.5g,%.5g,%d%n",
            study,m,dt,t,s.rule,film.liquidMass()/film.mass(),trackedIce/origin0,1000*x0/origin0,1000*x1/origin1,
            donor/origin0,ref == null ? Double.NaN : distance(a,ref.a),ref == null ? Double.NaN : distance(b,ref.b),
            closure,mismatch,s.limited);
        return new State(m,a,b);
    }

    private static State[][] cycle(int m, double dt, State[][] ref, String study) {
        long start = System.nanoTime();
        var f = mound(m);
        var trial = new PhaseTrace(f);
        f.orient(.8,0);
        int[] clock = {16,28,64,72,96};
        var data = new State[clock.length][trial.sheets.length];
        for (int j = 0; j < clock.length; j++) {
            int t = clock[j];
            while (f.time() < t) trial.step(dt,t <= 16 ? 30 : t <= 72 ? 10 : 40);
            check(f.time()==t);
            if (t == 64) f.orient(-.8,0);
            if (t == 64 || t == 72) check(f.liquidMass()==0);
            if (t == 96) check(f.liquidMass()==f.mass());
            for (int k = 0; k < trial.sheets.length; k++) {
                var s = trial.sheets[k];
                data[j][k] = trial.sample(study,t,dt,s,ref == null ? null : ref[j][k]);
                if (t == 72) {
                    check(Arrays.equals(data[j][k].a,data[j-1][k].a));
                    check(Arrays.equals(data[j][k].b,data[j-1][k].b));
                }
            }
        }
        System.err.printf(Locale.ROOT,"phase n=%d split=%s steps=%d elapsed_s=%.4f%n",
                m,dt,f.steps(),(System.nanoTime()-start)*1e-9);
        return data;
    }

    /** A stationary labelled bed with a second mobile label passing over it. */
    private static void bed() {
        int m = 40;
        var f = new PanFilm(m,true,false);
        double base = 900*f.dx()*f.dx()*.0001;
        for (int i = 0; i < m*m; i++) f.add(i,base,0,80000*base);
        f.step(40,10); f.step(96,20);
        check(f.liquidMass()==0);
        for (int i = 0; i < m*m; i++) if (i%m >= m/4 && i%m < m/2) f.add(i,0,2*base,160000*base);
        var trial = new PhaseTrace(f);
        f.orient(.8,0);
        double dt = .125;
        for (int t : new int[]{0,32,64}) {
            for (int k = 0; k < (t==0 ? 0 : 256); k++) trial.step(dt,t<=32 ? 20 : 40);
            for (var s : trial.sheets) {
                var state = trial.sample("bed",t,dt,s,null);
                double dist = 0, motion = 0;
                for (int i = 0; i < m*m; i++) {
                    dist += abs(state.a[i]-base);
                    if (i%m >= m/2) motion += state.b[i];
                }
                if (t <= 32) check(dist < 1e-15);
                if (t == 32) check(motion > 1e-7);
                if (t == 64) check(f.liquidMass()==f.mass() && dist > 1e-7);
            }
            if (t == 32) f.orient(-.8,0);
        }
    }

    public static void main(String[] args) throws IOException {
        System.out.println("study,n,dt_s,t_s,rule,mobileShare,frozenFirstShare,firstX_mm,secondX_mm,"
                + "firstVsCore_L1,firstVsFine_L1,secondVsFine_L1,labelResidual_kg,phaseMismatch_kg,limited");
        bed();
        var ref = cycle(160,.015625,null,"space");
        cycle(80,.015625,ref,"space");
        var time = cycle(40,.015625,ref,"space");
        cycle(20,.015625,ref,"space");
        cycle(40,.0625,time,"time");
        cycle(40,.03125,time,"time");
        if (System.out.checkError()) throw new IOException("Table write failed");
    }
}
