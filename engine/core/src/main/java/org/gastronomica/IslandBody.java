package org.gastronomica;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.concurrent.CancellationException;

/**
 * Independently versioned derivative of the Lipids XIV guided Q1 benchmark.
 * Optional signed axial plastic set and ordered removal of mobile fractions.
 * Open pore space, no advected skeleton, inertia, lift-off or calibration to food.
 * SI, Celsius. A checkpoint is required for continuation. Single owner.
 */
public final class IslandBody {
    public static final String VERSION = "island-Q1/1";
    public static final double EDGE = .020, RHO = 900, CAPACITY = 1000, LATENT = 15000;
    public static final double COLD = 1600, HOT = 50, RATIO = 3, K = 2, CONTACT = 100;
    public static final double DRAG = 1.6e7, INITIAL = 15, START = 20, WIDTH = 10;
    private static final double CV = RHO * CAPACITY, L = RHO * LATENT, DM = COLD - HOT;
    private static final double T0 = INITIAL + 273.15, TS = START + 273.15;

    private final int n, cells, nodes, plane, layer;
    // Single planar mode. Nonuniform through-thickness displacements remain free.
    private double[] bath, exchangeJ;
    private boolean pin, asymmetric;
    public double low(){return u[0];}
    public double high(){return EDGE-u[0];}
    private double mode(int a,int k){
        int j=k==0?a%(n+1):a/(n+1)%(n+1);
        return (2.*j-n)/n;
    }
    private double weightTop(int a) {
        return asymmetric?eastLoadArea(a):top[a];
    }
    double eastLoadArea(int a){

        int twice=2*(a%(n+1));
        if(twice==n)return .5*top[a];
        // Integrate a half-face beginning at x=L/2 on odd meshes.
        if((n&1)==1 && Math.abs(twice-n)==1)return (twice<n?.125:.875)*top[a];
        return twice<n?0:top[a];
    }
    void distributed(double seconds,double[] surface,double[] debit,boolean lock,double loadPa,boolean half) {
        bath=surface;exchangeJ=debit;pin=lock;asymmetric=half;
        try{advance(seconds,15,loadPa);}
        finally{bath=null;exchangeJ=null;pin=false;asymmetric=false;}
    }
    private double ax, ay, az, tilt;
    private final double gravity, stepFactor, drag, d, area, vol, nominalDt;
    private final boolean actualArea;
    // Material cells and vertices both use x-fast order. u is displacement.
    private final int[] origin, corner = new int[8];
    private final double[] load, top, u, force;
    private final double[] h, melt, delta, psi, pressure, jac, gradient, base;
    private final double[] local = new double[24], grad = new double[192];
    private double elapsed, supplied, absoluteHeat, work, lost, dragEstimate;
    private long steps;

    public static final double ACTIVE = .20, ETA = 30000;
    private final double[] set, taken, weight, horizontal, axial;
    private final boolean memory;
    private double converted, outHeat, outPotential;
    /** Initial temperature 15 C, fixed vertical material axis. */
    public IslandBody(int n) {
        this(n, 9.81, 1, DRAG, true, true);
    }

    /** Research variants for independent gravity, integration and contact tests. */
    public IslandBody(int n, double gravity, double stepFactor, double drag, boolean actualArea, boolean memory) {
        require(n >= 2 && gravity >= 0 && gravity <= 12 && stepFactor > 0 && stepFactor <= 1
                && drag >= DRAG / 4 && drag <= 4 * DRAG, "Unsupported specimen or time control");
        this.n = n;
        this.gravity = gravity; az = gravity;
        this.stepFactor = stepFactor;
        this.drag = drag;
        this.actualArea = actualArea;
        layer = Math.multiplyExact(n, n);
        cells = Math.multiplyExact(layer, n);
        int m = n + 1;
        plane = m * m;
        nodes = Math.multiplyExact(plane, m);
        long bytes = 480L * cells + 180L * nodes + 8L * layer;
        require(bytes < Runtime.getRuntime().maxMemory() / 2, "Allow more heap for mesh and restart");
        d = EDGE / n;
        area = d * d;
        vol = d * area;
        // Explicit strain relaxation and explicit material-coordinate heat diffusion.
        // At the bottom replace one missing neighbour with at most two links.
        nominalDt = stepFactor * Math.min(.21 * drag * area / ((2 + RATIO) * COLD),
                .8 * CV * area / (7 * K));
        require(nominalDt > 0, "Unrepresentable timestep");
        origin = new int[cells];
        load = new double[nodes];
        top = new double[nodes];
        u = new double[3 * nodes];
        force = new double[3 * nodes];
        h = new double[cells];
        melt = new double[cells];
        delta = new double[cells];
        psi = new double[cells];
        pressure = new double[cells];
        jac = new double[cells];
        gradient = new double[24 * cells];
        base = new double[layer];
        for (int b = 0; b < 8; b++) {
            corner[b] = (b & 1) + ((b >> 1) & 1) * m + (b >> 2) * plane;
        }
        for (int i = 0; i < cells; i++) {
            int p = origin[i] = i % n + (i / n % n) * m + i / layer * plane;
            for (int b = 0; b < 8; b++) {
                int a = p + corner[b];
                load[a] += vol / 8;
                if (a >= n * plane) top[a] += area / 4;
            }
        }
        // Reference gradients times d at the tensor Gauss points.
        for (int q = 0; q < 8; q++) {
            for (int b = 0; b < 8; b++) {
                for (int a = 1, k = 0; k < 3; k++, a *= 2) {
                    double v = (b & a) == 0 ? -1 : 1;
                    for (int j = 1; j <= 4; j *= 2) {
                        if (a != j) v *= (1 + (((b ^ q) & j) == 0 ? 1 : -1) / Math.sqrt(3)) / 2;
                    }
                    grad[24 * q + 3 * b + k] = v;
                }
            }
        }
        this.memory = memory;
        set = new double[cells];
        taken = new double[cells];
        horizontal = new double[cells];
        axial = new double[cells];
        weight = load.clone();
        geometry();
    }

    private static void require(boolean ok, String reason) {
        if (!ok) throw new IllegalArgumentException(reason);
    }

    /**
     * Advance by a positive interval with constant basal bath and downward dead
     * traction per unit reference top area. No follower pressure or rigid platen.
     * Keep the same calls, including times, to repeat a trajectory exactly.
     */
    public void advance(double seconds, double bathC, double topPa) {
        double end = elapsed + seconds;
        require(seconds > 0 && end > elapsed && Double.isFinite(end)
                && bathC >= 10 && bathC <= 55 && topPa >= 0 && topPa <= 80,
                "Require positive time, 10–55 °C bath and 0–80 Pa compression");
        long count = (long) Math.ceil(seconds / nominalDt);
        double dt = seconds / count;
        require(count > 0 && count < Long.MAX_VALUE && dt > 0 && dt <= nominalDt * (1 + 1e-14)
                && dt >= Math.ulp(end), "Invalid substep count or clock precision");
        long next = Math.addExact(steps, count);
        double[] prevU = u.clone(), prevH = h.clone(), prevM = melt.clone(), prevP = set.clone();
        double prevD = converted;
        double prevHeat = supplied, prevAbs = absoluteHeat, prevWork = work;
        double prevLost = lost, prevEstimate = dragEstimate;
        try {
            for (long i = 0; i < count; i++) {
                if (Thread.currentThread().isInterrupted()) throw new CancellationException();
                step(dt, bathC, topPa);
            }
            elapsed = end;
            steps = next;
        } catch (ArithmeticException | CancellationException ex) {
            System.arraycopy(prevU, 0, u, 0, u.length);
            System.arraycopy(prevH, 0, h, 0, h.length);
            System.arraycopy(prevM, 0, melt, 0, melt.length);
            converted = prevD;
            System.arraycopy(prevP, 0, set, 0, set.length);
            supplied = prevHeat;
            absoluteHeat = prevAbs;
            work = prevWork;
            lost = prevLost;
            dragEstimate = prevEstimate;
            geometry();
            throw ex;
        }
    }

    private void forces(double topPa) {
        if (dirtyWeights) reload();
        Arrays.fill(force, 0);
        for (int a = 0; a < nodes; a++) {
            force[3*a] = RHO * ax * weight[a];
            force[3*a+1] = RHO * ay * weight[a];
            force[3*a+2] = -RHO * az * weight[a] - topPa * weightTop(a);
        }
        for (int i = 0; i < cells; i++) {
            double factor = -area * modulus(i) / 8;
            int p = origin[i];
            for (int b = 0; b < 8; b++) {
                int off = 24*i + 3*b, a = 3*(p + corner[b]);
                for (int k = 0; k < 3; k++) force[a+k] += factor * gradient[off+k];
            }
        }
    }

    private void step(double dt, double bathC, double topPa) {
        double e0 = elastic();
        forces(topPa);
        double total=0,inertia=0;
        for(int a=0;a<nodes;a++)for(int k=0;k<2;k++){
            double q=mode(a,k);
            total+=q*force[3*a+k];inertia+=load[a]*q*q;
        }
        double planar=-u[0]+(pin?0:dt*total/(drag*inertia));
        double ext = 0, gravityWork = 0, linear = 0;
        for (int a = 0; a < nodes; a++) {
            double scale = dt / (drag * load[a]);
            for (int k = 0; k < (a < plane ? 2 : 3); k++) {
                int j = 3*a+k;
                double target = k<2?mode(a,k)*planar:u[j]+scale*force[j];
                double du=target-u[j];
                u[j]=target;
                linear += force[j] * du;
                if (k == 2) {
                    ext -= topPa * weightTop(a) * du;
                    gravityWork -= RHO * az * weight[a] * du;
                } else gravityWork += RHO * (k==0?ax:ay) * weight[a] * du;
            }
        }
        geometry();
        // Discrete potential drop at frozen f, versus differential drag work.
        double diss = e0 - elastic() + ext + gravityWork;
        if (!(diss >= .05 * linear - 1e-14))
            throw new ArithmeticException("No dissipative descent. Reject run and refine time");
        lost += diss;
        dragEstimate += linear;
        work += ext;
        if (memory) relax(dt);
        heatStep(dt, bathC);
    }

    // Directional isochoric plastic flow. Hold shape and phase fixed here.
    static double increment(double x, double z, double mu, double yield, double dt) {
        double driving = mu * (x - z);
        return Math.copySign(Math.max(Math.abs(driving)-yield,0)*dt/ETA, driving);
    }

    private void relax(double dt) {
        boolean changed = false;
        for (int i=0; i<cells; i++) {
            double mu = modulus(i);
            double yield = 200*(1-melt[i]) + 20*melt[i];
            double dp = increment(horizontal[i], axial[i], mu, yield, dt);
            if (dp == 0) continue;
            double next = set[i] + dp;
            dp = next - set[i];
            double de = -mu*(horizontal[i]*Math.expm1(-dp) + .5*axial[i]*Math.expm1(2*dp));
            if (!(de >= 0 && de + 1e-12 >= yield*Math.abs(dp)))
                throw new ArithmeticException("Inelastic step outside dissipative range");
            set[i] = next;
            h[i] += de;
            converted += de * vol;
            changed = true;
        }
        if (changed) geometry();
    }

    private void heatStep(double dt, double bathC) {
        // Each material link contributes equal and opposite energy densities.
        Arrays.fill(delta, 0);
        double factor = dt * K / area;
        for (int i = 0; i < cells; i++) {
            double t = temp(i);
            if (i % n > 0) exchange(i, i-1, t, factor);
            if (i / n % n > 0) exchange(i, i-n, t, factor);
            if (i >= layer) exchange(i, i-layer, t, factor);
            else {
                double a = actualArea ? base[i] : area;
                double q = dt * ((bath==null?bathC:bath[i]) - t) / (1 / (CONTACT * a) + d / (2 * K * area));
                delta[i] += q / vol;
                if(exchangeJ!=null)exchangeJ[i]+=q;
                supplied += q;
                absoluteHeat += Math.abs(q);
            }
        }
        for (int i = 0; i < cells; i++) {
            // U = h + (COLD − DM f) psi. Solve in one cell at fixed new shape.
            double shift = DM * psi[i], rem = 1 - shift / L;
            if (!(rem > 0)) throw new ArithmeticException("Non-positive phase energy slope");
            double b = h[i] + delta[i] - melt[i]*shift;
            double cv = CV * (1-ACTIVE*taken[i]);
            double low = cv * (rem*(TS + WIDTH*taken[i]) - T0) - taken[i]*shift;
            double band = (cv*WIDTH + L)*rem;
            double f = b <= low ? taken[i] : b >= low + band*(1-taken[i]) ? 1 :
                    taken[i] + (b-low)/band;
            h[i] = b + f * shift;
            melt[i] = f;
            if (!(f >= taken[i] && f <= 1 && temp(i) > -273.15 && Double.isFinite(h[i])))
                throw new ArithmeticException("Invalid caloric state");
        }
    }

    private void exchange(int i, int j, double t, double factor) {
        double v = factor * (temp(j) - t);
        delta[i] += v;
        delta[j] -= v;
    }

    private double temp(int i) { return INITIAL + (h[i] - L * (melt[i]-taken[i])) / (CV*(1-ACTIVE*taken[i])); }
    private double modulus(int i) { return COLD - DM * melt[i]; }

    // F is trilinear or lower in each local coordinate. Positive definite
    // symmetric part at every corner implies strong monotonicity throughout
    // the convex reference body, a sufficient global non-overlap test here.
    private void admissible(int b) {
        int x = 3*(b & 6), y = 3*(b & 5), z = 3*(b & 3);
        double a = 1 + local[x+3] - local[x];
        double d1 = 1 + local[y+7] - local[y+1];
        double h1 = 1 + local[z+14] - local[z+2];
        double xy = .5*(local[x+4]-local[x+1]+local[y+6]-local[y]);
        double xz = .5*(local[x+5]-local[x+2]+local[z+12]-local[z]);
        double yz = .5*(local[y+8]-local[y+2]+local[z+13]-local[z+1]);
        double r = a*d1 - xy*xy;
        if (!(a > 0 && r > 0 && r*h1 + 2*xy*xz*yz > d1*xz*xz+a*yz*yz))
            throw new ArithmeticException("Cannot certify injectivity");
    }

    private void geometry() {
        for (int i=0;i<nodes;i++) {
            if (!(low()>-.009 && low()<.005 && u[3*i]==-low()*mode(i,0) && u[3*i+1]==-low()*mode(i,1)))
                throw new ArithmeticException("Invalid square dilation or restart mode");
        }
        Arrays.fill(gradient, 0);
        for (int i = 0; i < cells; i++) {
            for (int b = 0; b < 8; b++) {
                int j = 3 * (origin[i] + corner[b]);
                for (int k = 0; k < 3; k++) local[3*b+k] = u[j+k] / d;
            }
            for (int b = 0; b < 8; b++) admissible(b);
            if (i < layer) {
                // Projected area = half the cross product of basal diagonals.
                base[i] = .5 * area * ((1+local[9]-local[0]) * (1+local[7]-local[4])
                        - (1+local[10]-local[1]) * (local[6]-local[3]-1));
                if (!(base[i] > 0)) throw new ArithmeticException("Invalid basal area");
            }
            double e = 0, volume = 0, stress = 0, ax = 0, hor = 0;
            double xw = Math.exp(-set[i]), zw = Math.exp(2*set[i]);
            for (int q = 0; q < 192; q += 24) {
                double a = 1, b = 0, c = 0, f = 0, g = 1, h1 = 0, j = 0, k = 0, l = 1;
                for (int v = 0; v < 24; v += 3) {
                    double x = grad[q+v], y = grad[q+v+1], z = grad[q+v+2];
                    double u0 = local[v], u1 = local[v+1], u2 = local[v+2];
                    a+=x*u0; b+=y*u0; c+=z*u0;
                    f+=x*u1; g+=y*u1; h1+=z*u1;
                    j+=x*u2; k+=y*u2; l+=z*u2;
                }
                double aa=g*l-h1*k, bb=h1*j-f*l, cc=f*k-g*j;
                double ff=c*k-b*l, gg=a*l-c*j, hh=b*j-a*k;
                double jj=b*h1-c*g, kk=c*f-a*h1, ll=a*g-b*f;
                double det = a*aa + b*bb + c*cc;
                if (!(det > 0 && Double.isFinite(det))) throw new ArithmeticException("Invalid deformation");
                volume += det;
                double log = Math.log(det), pen = RATIO*log - 1;
                double zz = j*j + k*k + l*l;
                double xy = xw*(a*a + b*b + f*f + g*g + j*j + k*k);
                double vertical = zw*(c*c + h1*h1 + l*l);
                hor += .5*xy;
                ax += vertical;
                double norm = set[i] == 0 ? a*a+b*b+c*c+f*f+g*g+h1*h1+zz : xy+vertical;
                e += .5*(norm - 3 + RATIO*log*log) - log;
                stress -= (set[i] == 0 ? zz : xw*(j*j+k*k)+zw*l*l) + pen;
                double r = pen / det;
                a=a*xw+r*aa; b=b*xw+r*bb; c=c*zw+r*cc;
                f=f*xw+r*ff; g=g*xw+r*gg; h1=h1*zw+r*hh;
                j=j*xw+r*jj; k=k*xw+r*kk; l=l*zw+r*ll;
                for (int v = 0; v < 24; v += 3) {
                    double x = grad[q+v], y = grad[q+v+1], z = grad[q+v+2];
                    int idx = 24*i + v;
                    gradient[idx] += a*x + b*y + c*z;
                    gradient[idx+1] += f*x + g*y + h1*z;
                    gradient[idx+2] += j*x + k*y + l*z;
                }
            }
            axial[i] = ax / 8;
            horizontal[i] = hor / 8;
            psi[i] = e / 8;
            jac[i] = volume / 8;
            pressure[i] = stress / volume;
            // Test capacity per material element, not at an unresolved pore scale.
            if (!(jac[i] >= RHO*(1-ACTIVE)/2400 + ACTIVE*(1-taken[i])))
                throw new ArithmeticException("Negative available pore space");

        }
    }

    public double[] xyz() {
        double[] q = u.clone();
        for (int a = 0; a < nodes; a++) {
            q[3*a] += a % (n+1) * d;
            q[3*a+1] += a / (n+1) % (n+1) * d;
            q[3*a+2] += a / plane * d;
        }
        return q;
    }
    public double[] temperature() {
        double[] q = new double[cells];
        for (int i=0; i<cells; i++) q[i] = temp(i);
        return q;
    }
    /** Ordered spectrum coordinates, not the liquid mass after extraction. */
    public double[] phase() { return melt.clone(); }
    public double[] plastic() { return set.clone(); }
    public double[] withdrawal() { return taken.clone(); }
    public double[] liquid() {
        var out = phase();
        for (int i=0; i<cells; i++) out[i] -= taken[i];
        return out;
    }
    public double stiffness(int i) { return modulus(i); }
    public double activeKg() { return ACTIVE*RHO*vol; }
    public double mobileKg(int i) { return activeKg()*(melt[i]-taken[i]); }
    public double cellMass(int i) { return RHO*vol*(1-ACTIVE*taken[i]); }
    public double elevation(int i) {
        double z = 0;
        for (int b=0; b<8; b++) z += u[3*(origin[i]+corner[b])+2];
        return z/8 + (i/layer+.5)*d;
    }
    private boolean dirtyWeights;
    private void reload() {
        dirtyWeights = false;
        System.arraycopy(load,0,weight,0,nodes);
        for (int i=0; i<cells; i++)
            for (int b=0; b<8; b++) weight[origin[i]+corner[b]] -= ACTIVE*taken[i]*vol/8;
    }
    public record Parcel(double mass, double heat, double gravitational) {}
    /** Transfer the lowest-threshold liquid. Owner must credit the receiving system once. */
    public Parcel withdraw(int i, double fraction) {
        require(i>=0 && i<cells && fraction>=0 && fraction<=1,"Invalid outlet");
        double to = fraction==1 ? melt[i] : taken[i] + fraction*(melt[i]-taken[i]);
        require(to>=taken[i] && to<=melt[i],"Transfer exceeds available liquid");
        double dz = to-taken[i], dm = activeKg()*dz;
        double q = (L+ACTIVE*CV*(temp(i)-INITIAL))*dz;
        double potential = potential(i)*dm;
        h[i] -= q;
        taken[i] = to;
        outHeat += vol*q;
        outPotential += potential;
        dirtyWeights = true;
        return new Parcel(dm,vol*q,potential);
    }
    public double plasticHeat() { return converted; }
    public double exportedHeat() { return outHeat; }
    public double exportedPotential() { return outPotential; }
    public double exportedKg() { return activeKg()*sum(taken); }
    public double centreHeight() {
        double q = 0;
        for (int i=0;i<cells;i++) q += cellMass(i)*elevation(i);
        return q/mass();
    }
    /** Cell-average vertical Cauchy compression (−sigma_zz), Pa in current volume. */
    public double[] stress() {
        double[] q = new double[cells];
        for (int i=0; i<cells; i++) q[i] = modulus(i) * pressure[i];
        return q;
    }
    public double[] volume() {
        double[] q = new double[cells];
        for (int i=0; i<cells; i++) q[i] = vol * jac[i];
        return q;
    }
    /** Positive reaction supports downward loading. Negative values mean tension on guide. */
    public double[] reaction() {
        forces(0);
        double[] q = new double[plane];
        for (int i=0; i<plane; i++) q[i] = -force[3*i+2];
        return q;
    }
    public double height() {
        double z = 0;
        for (int a=nodes-plane; a<nodes; a++) z = Math.max(z, EDGE + u[3*a+2]);
        return z;
    }
    public double contact() { return sum(base); }
    public double time() { return elapsed; }
    public int resolution() { return n; }
    /** True only for the requested resolution and the standard laboratory protocol. */
    public boolean conforms(int resolution, boolean enabled) {
        return memory == enabled && n == resolution && gravity == 9.81 && stepFactor == 1 && drag == DRAG && actualArea;
    }
    public long steps() { return steps; }
    boolean rigCompatible(){return gravity==9.81 && drag==DRAG && memory;}
    public double maximumStep() { return nominalDt; }
    public double heat() { return supplied; }
    public double absoluteHeat() { return absoluteHeat; }
    public double mass() { return RHO * EDGE * EDGE * EDGE - exportedKg(); }
    public double thermal() { return vol * sum(h); }
    public double latent() { return vol * L * (sum(melt)-sum(taken)); }
    public double elastic() {
        double e = 0;
        for (int i=0; i<cells; i++) e += modulus(i)*psi[i];
        return vol * e;
    }
    public double centre(int i,int k){
        double a=0;
        for(int j:corner)a+=u[3*(origin[i]+j)+k];
        return a/8+d*(.5+(k==0?i%n:k==1?i/n%n:i/layer));
    }
    public double potential(int i){
        return az*elevation(i)-ax*centre(i,0)-ay*centre(i,1);
    }
    public double gravityChange() {
        double g=0;
        for(int i=0;i<cells;i++)g+=cellMass(i)*potential(i);
        return g-gravity*RHO*EDGE*EDGE*EDGE*EDGE/2;
    }
    public void orient(double x,double y) {
        double h=x*x+y*y;
        require(h<=1 && h<=gravity*gravity,"Unsupported tilt");
        if(ax==x && ay==y)return;
        double before=gravityChange();
        ax=x;ay=y;az=StrictMath.sqrt(gravity*gravity-h);
        tilt+=gravityChange()-before;
    }
    public double ax(){return ax;}
    public double ay(){return ay;}
    public double az(){return az;}
    public double tiltWork(){return tilt;}
    public boolean evolving(){return actualArea;}
    public boolean hasMemory(){return memory;}
    public double factor(){return stepFactor;}
    public double work() { return work; }
    public double dragLoss() { return lost; }
    public double firstOrderDrag() { return dragEstimate; }
    public double residual() { return thermal() + elastic() + gravityChange() + outPotential + outHeat + lost - work - tilt - supplied; }
    private static double sum(double[] a) {
        double s = 0;
        for (double v : a) s += v;
        return s;
    }

    private static byte[] hash(byte[] data, int length) {
        try {
            var md = MessageDigest.getInstance("SHA-256");
            md.update(data, 0, length);
            return md.digest();
        } catch (NoSuchAlgorithmException ex) {
            throw new AssertionError(ex);
        }
    }

    /** Exact state between integration calls. Derived geometry and forces are rebuilt. */
    public byte[] checkpoint() {
        try {
            var buffer = new ByteArrayOutputStream();
            var out = new DataOutputStream(buffer);
            out.writeUTF(VERSION);
            out.writeInt(n);
            out.writeDouble(gravity);
            out.writeDouble(stepFactor);
            out.writeDouble(drag);
            out.writeBoolean(actualArea);
            out.writeBoolean(memory);
            out.writeDouble(ax);out.writeDouble(ay);out.writeDouble(tilt);
            out.writeDouble(converted);
            out.writeDouble(outHeat);
            out.writeDouble(outPotential);
            out.writeLong(steps);
            for (double v : new double[]{elapsed, supplied, absoluteHeat, work, lost, dragEstimate})
                out.writeDouble(v);
            for (double[] field : new double[][]{u,h,melt,set,taken})
                for (double v : field) out.writeDouble(v);
            out.write(hash(buffer.toByteArray(), buffer.size()));
            return buffer.toByteArray();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** Rejects damaged files. Hash is an integrity check, not proof of authorship. */
    public static IslandBody restore(byte[] bytes) {
        int length = bytes.length - 32;
        require(length > 0 && MessageDigest.isEqual(hash(bytes,length),
                Arrays.copyOfRange(bytes,length,bytes.length)), "Restart checksum mismatch");
        try {
            var in = new DataInputStream(new ByteArrayInputStream(bytes,0,length));
            require(in.readUTF().equals(VERSION), "Different solid version");
            int n = in.readInt();
            require(n >= 2 && n <= Math.cbrt(length / 40.) + 1, "Restart resolution");
            require(in.available() == 130 + 8L*(3L*(n+1)*(n+1)*(n+1) + 4L*n*n*n), "Restart length");
            var s = new IslandBody(n, in.readDouble(), in.readDouble(), in.readDouble(), in.readBoolean(), in.readBoolean());
            s.orient(in.readDouble(),in.readDouble()); s.tilt=in.readDouble();
            s.converted = in.readDouble();
            s.outHeat = in.readDouble();
            s.outPotential = in.readDouble();
            require(s.converted>=0 && s.outHeat>=0 &&
                    Double.isFinite(s.outHeat+s.converted+s.outPotential), "Invalid outlet ledger");
            s.steps = in.readLong();
            s.elapsed = in.readDouble();
            s.supplied = in.readDouble();
            s.absoluteHeat = in.readDouble();
            s.work = in.readDouble();
            s.lost = in.readDouble();
            s.dragEstimate = in.readDouble();
            require(s.elapsed >= 0 && s.steps >= 0 && s.absoluteHeat >= Math.abs(s.supplied)
                    && s.dragEstimate >= 0 && Double.isFinite(s.elapsed+s.absoluteHeat+s.dragEstimate+s.work+s.lost),
                    "Restart clock or ledgers");
            for (double[] field : new double[][]{s.u,s.h,s.melt,s.set,s.taken})
                for (int i=0; i<field.length; i++) {
                    field[i] = in.readDouble();
                    require(Double.isFinite(field[i]), "Nonfinite state");
                }
            for (int i=0; i<s.plane; i++) require(s.u[3*i+2] == 0, "Guide dislocation");
            s.reload();
            s.geometry();
            for (int i=0; i<s.cells; i++) {
                double f = s.melt[i], rem = 1 - DM*s.psi[i]/L;
                double err = s.temp(i) + 273.15 - rem*(TS + WIDTH*f);
                require((s.memory || s.set[i]==0) && s.taken[i]>=0 && f >= s.taken[i] && f <= 1 && rem > 0 && s.temp(i) > -273.15
                        && (f == s.taken[i] || err >= -1e-10) && (f == 1 || err <= 1e-10), "Invalid phase state");
            }
            require(Math.abs(s.residual()) < 1e-9*(1+s.absoluteHeat+Math.abs(s.work)), "Energy mismatch");
            return s;
        } catch (IOException ex) {
            throw new IllegalArgumentException("Unreadable restart", ex);
        }
    }
}
