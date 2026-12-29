package org.gastronomica;

import java.util.Arrays;
import static java.lang.StrictMath.*;

/**
 * Axisymmetric, thickness-averaged metal disk and one equivalent sidewall.
 * SI and degrees Celsius. Absorbed heat is a prescribed input. Constant
 * properties and environmental conductance are research assumptions. See
 * research/lipids-xix for limits. Single-owner, deterministic mutable state.
 */
public final class PanHeat {
    public static final double RADIUS = .100, RIM = .120, THICKNESS = .004;
    public static final double HEIGHT = .043, WALL_THICKNESS = .003;
    public static final double SOURCE_EDGE = .050, RING_EDGE = .080;
    public static final double DENSITY = 2700, HEAT_CAPACITY = 896, CONDUCTIVITY = 167;
    public static final double LOSS_PER_FACE = 10;
    private static final double SLANT = hypot(HEIGHT, RIM-RADIUS);

    private final int n;
    private final double initial, dr;
    private final double[] t, capacity, conductance, leakage, centre, annulus;
    private final double[] pivot, rhs;
    private double input, loss, transfer;
    // Preserve low-order bits of long pulse trains across exact restart.
    private double inputError, lossError, transferError;

    public PanHeat(int rings, double initialC) {
        this(rings, initialC, true, LOSS_PER_FACE, CONDUCTIVITY, THICKNESS);
    }

    /** Package-local metrology controls. A disabled sidewall leaves an insulated edge. */
    PanHeat(int rings, double initialC, boolean wall, double h, double k, double thickness) {
        check(rings > 0 && rings < Integer.MAX_VALUE, "Positive ring count and index space required");
        check(h >= 0 && k > 0 && thickness > 0 && Double.isFinite(h+k+thickness),
              "Invalid thermal coefficients");
        n = rings;
        initial = temperature(initialC);
        dr = RADIUS/n;
        int size = n + (wall ? 1 : 0);
        t = new double[size];
        Arrays.fill(t,initial);
        capacity = new double[size];
        conductance = new double[size];
        leakage = new double[size];
        centre = new double[size];
        annulus = new double[size];
        pivot = new double[size];
        rhs = new double[size];
        for (int i=0; i<n; i++) {
            double area = PI*dr*dr*(2.0*i+1);
            capacity[i] = area*thickness*DENSITY*HEAT_CAPACITY;
            leakage[i] = 2*h*area;
            if (i+1 < n) conductance[i] = 2*PI*(i+1)*k*thickness;
            centre[i] = weight(i,SOURCE_EDGE);
            double ratio = SOURCE_EDGE/RING_EDGE;
            annulus[i] = i+1 <= SOURCE_EDGE/dr ? 0
                : (weight(i,RING_EDGE)-ratio*ratio*centre[i])/(1-ratio*ratio);
        }
        if (wall) {
            double area = PI*(RADIUS+RIM)*SLANT;
            capacity[n] = area*WALL_THICKNESS*DENSITY*HEAT_CAPACITY;
            leakage[n] = 2*h*area;
            double foot = dr/(4*PI*RADIUS*k*thickness);
            double side = SLANT/(4*PI*RADIUS*k*WALL_THICKNESS);
            conductance[n-1] = 1/(foot+side);
        }
    }

    /** Exact area fraction of a central patch falling in one ring, including sub-grid disks. */
    private double weight(int i, double radius) {
        if (radius <= 0 || i >= n) return 0;
        double a = radius/dr;
        if (a <= 1) return i == 0 ? 1 : 0;
        if (i >= a) return 0;
        double edge = min(i+1,a);
        return ((edge-i)/a)*((edge+i)/a);
    }

    private static void check(boolean ok,String why) {
        if (!ok) throw new IllegalArgumentException(why);
    }

    private static double temperature(double t) {
        check(Double.isFinite(t) && t > -273.15, "Nonphysical metal or surroundings temperature");
        return t;
    }

    /** Power is uniform on either the central disk or surrounding annulus.
     * Positive toSpecimenW removes watts from the base inside patchRadiusM.
     * Caller supplies the same transfer with opposite sign to its other ledger.
     * Split steps at each intervention. No writes to the physical state on rejection.
     */
    public void step(double dtS, double absorbedW, boolean ring, double ambientC,
                     double patchRadiusM, double toSpecimenW) {
        integrate(dtS,absorbedW,ring,ambientC,patchRadiusM,toSpecimenW,null);
    }
    /** Per-ring watts leaving metal. Same solve as a centred patch. */
    public void exchange(double dtS,double watts,boolean ring,double airC,double[] radial){
        check(radial.length==n,"Check ring exchange dimensions");
        double sum=0;
        for(double w:radial)sum+=w;
        integrate(dtS,watts,ring,airC,RADIUS,sum,radial);
    }
    private void integrate(double dtS,double absorbedW,boolean ring,double ambientC,double patchRadiusM,
                           double toSpecimenW,double[] radial){
        check(dtS>0 && Double.isFinite(dtS) && absorbedW>=0 && Double.isFinite(absorbedW),
              "Require positive seconds and nonnegative finite absorbed watts");
        temperature(ambientC);
        check(patchRadiusM>=0 && patchRadiusM<=RADIUS && Double.isFinite(toSpecimenW)
              && (patchRadiusM>0 || toSpecimenW==0), "Invalid patch or exchange with zero area");
        double[] fractions = ring ? annulus : centre;
        double left = 0, series = 0, carry = 0;
        // Backward Euler in temperature increments. Eliminate the inner neighbour.
        for (int i=0; i<t.length; i++) {
            double right = i+1 < t.length ? conductance[i]*(t[i+1]-t[i]) : 0;
            double debit=radial==null?toSpecimenW*weight(i,patchRadiusM):(i<n?radial[i]:0);
            double forcing = absorbedW*fractions[i] - debit
                           + leakage[i]*(ambientC-t[i]) + right-left;
            rhs[i] = forcing*dtS+carry;
            double shunt = capacity[i]+dtS*leakage[i]+series;
            double g = dtS*conductance[i];
            pivot[i] = shunt+g;
            double ratio = g/pivot[i];
            series = ratio*shunt;
            carry = ratio*rhs[i];
            left = right;
        }
        double delta = 0, watts = 0;
        for (int i=t.length-1; i>=0; i--) {
            delta = (rhs[i]+dtS*conductance[i]*delta)/pivot[i];
            rhs[i] = temperature(t[i]+delta);
            watts += leakage[i]*(rhs[i]-ambientC);
        }
        double addIn = dtS*absorbedW-inputError;
        double addLoss = dtS*watts-lossError;
        double addFeed = dtS*toSpecimenW-transferError;
        double nextIn = input + addIn;
        double nextLoss = loss + addLoss;
        double nextFeed = transfer + addFeed;
        check(Double.isFinite(nextIn) && Double.isFinite(nextLoss) && Double.isFinite(nextFeed),
              "Nonfinite heat account");
        System.arraycopy(rhs,0,t,0,t.length);
        inputError = (nextIn-input)-addIn;
        lossError = (nextLoss-loss)-addLoss;
        transferError = (nextFeed-transfer)-addFeed;
        input = nextIn;
        loss = nextLoss;
        transfer = nextFeed;
    }

    public double[] base() { return Arrays.copyOf(t,n); }
    public double wall() {
        check(n<t.length,"This control omits the sidewall");
        return t[n];
    }
    public double initialC() { return initial; }
    public double inputJ() { return input; }
    public double lossJ() { return loss; }
    public double transferJ() { return transfer; }
    public double[] corrections() { return new double[]{inputError,lossError,transferError}; }

    /** Signed change in stored energy from the uniform initial temperature. */
    public double storedJ() {
        double e = 0;
        for (int i=0; i<t.length; i++) e += capacity[i]*(t[i]-initial);
        return e;
    }
    public double residualJ() { return input-loss-transfer-storedJ(); }

    /** Piecewise constant radial cell values. The sloping wall is one thermal node. */
    public double at(double radiusM) {
        check(radiusM>=0 && radiusM<=RIM,"Probe lies outside the pan");
        return radiusM>RADIUS ? wall() : t[min(n-1,(int)(radiusM/dr))];
    }

    /** Mean over a centred disk. Radius zero returns the first ring. */
    public double average(double radiusM) {
        check(radiusM>=0 && radiusM<=RADIUS,"Average requires a disk on the flat base");
        if (radiusM<=dr) return t[0];
        double x = 0;
        for (int i=0; i<n; i++) x += (t[i]-t[0])*weight(i,radiusM);
        return t[0]+x;
    }

    /** Restore standard geometry and coefficients. Journal framing and intervention
     * history are the responsibility of the caller. No interpolation or fitting. */
    public static PanHeat restore(double initialC, double[] baseC, double wallC,
                                  double inputJ, double lossJ, double transferJ) {
        return restore(initialC,baseC,wallC,inputJ,lossJ,transferJ,new double[3]);
    }

    /** Preserve corrections as well as reported joules for byte-exact continuation. */
    public static PanHeat restore(double initialC, double[] baseC, double wallC,
                                  double inputJ, double lossJ, double transferJ,
                                  double[] corrections) {
        check(baseC!=null && corrections!=null && corrections.length==3,
              "Provide base and three summation corrections");
        PanHeat p = new PanHeat(baseC.length,initialC);
        for (int i=0; i<p.n; i++) p.t[i]=temperature(baseC[i]);
        p.t[p.n]=temperature(wallC);
        p.input=inputJ;
        p.loss=lossJ;
        p.transfer=transferJ;
        check(abs(corrections[0])<=ulp(inputJ) && abs(corrections[1])<=ulp(lossJ)
              && abs(corrections[2])<=ulp(transferJ),"Invalid summation correction");
        p.inputError=corrections[0];
        p.lossError=corrections[1];
        p.transferError=corrections[2];
        double norm = abs(inputJ)+abs(lossJ)+abs(transferJ);
        check(inputJ>=0 && Double.isFinite(norm) && abs(p.residualJ())<=1e-7+1e-10*norm,
              "Stored heat and supplied joules disagree");
        return p;
    }
    // Share geometry coefficients only. These never change after construction.
    private PanHeat(PanHeat source) {
        n = source.n;
        initial = source.initial;
        dr = source.dr;
        capacity = source.capacity;
        conductance = source.conductance;
        leakage = source.leakage;
        annulus = source.annulus;
        centre = source.centre;
        t = source.t.clone();
        pivot = new double[t.length];
        rhs = new double[t.length];
        input = source.input;
        loss = source.loss;
        transfer = source.transfer;
        inputError = source.inputError;
        lossError = source.lossError;
        transferError = source.transferError;
    }
    public PanHeat copy() { return new PanHeat(this); }
}
