package org.gastronomica;

import java.util.Objects;

/**
 * Plane fixed-area closed specimen with cell-centred finite volumes.
 * Cell zero is next to the plate. All fluxes use the same old time level.
 * The only state variable per cell is enthalpy. Both surfaces use a film
 * resistance in series with half a cell. No evaporation, flow or work.
 */
public final class HeatingLayer {
    public static final String VERSION = "confined-heating/1";

    /** A prescribed reservoir. Zero conductance insulates this face. */
    public record Boundary(double reservoirC, double conductanceWPerM2K) {
        public Boundary {
            Checks.range("reservoir C", reservoirC, -273.15, 1000);
            Checks.range("surface conductance", conductanceWPerM2K, 0, 1e7);
        }
        private double effective(double internal) {
            return conductanceWPerM2K == 0 ? 0 : 1 / (1 / conductanceWPerM2K + 0.5 / internal);
        }
    }

    /** Numerical envelope for this bench calculation. No automatic step adaptation. */
    public record Setup(double massKg, double thicknessM, double conductivityWPerMK, int cells,
                        double dtS, double initialC, Boundary plate, Boundary top) {
        public Setup {
            Objects.requireNonNull(plate);
            Objects.requireNonNull(top);
            Checks.range("mass kg", massKg, 1e-9, 1e3);
            Checks.range("thickness m", thicknessM, 1e-6, 1);
            Checks.range("conductivity", conductivityWPerMK, 1e-6, 100);
            Checks.range("cells", cells, 1, 65536);
            Checks.range("time step s", dtS, 1e-12, 1e6);
            Checks.range("initial C", initialC, 0, 100);
        }
    }

    /** Energy changes since admission. Boundary heat is positive into the layer. */
    public record Totals(double meanC, double solidFatKg, double liquidFatKg, double sensibleJ,
                         double transitionJ, double plateJ, double topJ) {
        public double residualJ() { return sensibleJ + transitionJ - plateJ - topJ; }
    }

    private final Setup cfg;
    private final LipidHeating law;
    private final LipidHeating.Point start;
    private final double area, internal, lower, upper, dtOverArealMass, stepLimit;

    public HeatingLayer(LipidHeating law, Setup cfg) {
        this.law = Objects.requireNonNull(law);
        this.cfg = Objects.requireNonNull(cfg);
        start = law.at(cfg.initialC);
        double dz = cfg.thicknessM / cfg.cells;
        double rho = law.material().densityKgM3();
        area = cfg.massKg / (rho * cfg.thicknessM);
        internal = cfg.conductivityWPerMK / dz;
        lower = cfg.plate.effective(internal);
        upper = cfg.top.effective(internal);
        double maxG = cfg.cells == 1 ? lower + upper : internal +
                Math.max(Math.max(lower, upper), cfg.cells > 2 ? internal : 0);
        stepLimit = rho * dz * law.material().specificHeatJPerKgK() / maxG;
        if (cfg.dtS > stepLimit)
            throw new IllegalArgumentException("Explicit step exceeds " + stepLimit + " s");
        dtOverArealMass = cfg.dtS / (rho * dz);
        checkFaces(0, cfg.initialC, cfg.initialC);
    }

    public Setup setup() { return cfg; }
    public LipidHeating law() { return law; }
    public double areaM2() { return area; }
    public double maxStepS() { return stepLimit; }
    public double massKg(Component component) {
        return cfg.massKg * law.material().fraction(component);
    }

    // At admission the prescribed temperature is known exactly. Its inverse
    // from rounded h can introduce a fictitious flux in a uniform equilibrium.
    private double decode(double h) {
        return h == start.enthalpyJPerKg() ? start.temperatureC() : law.temperatureC(h);
    }

    private double plateFace(double c) { return c + 0.5 * lower / internal * (cfg.plate.reservoirC - c); }
    private double topFace(double c) { return c + 0.5 * upper / internal * (cfg.top.reservoirC - c); }

    private void checkFaces(long step, double first, double last) {
        double p = plateFace(first), t = topFace(last);
        if (!(p >= law.minC() && p <= law.maxC() && t >= law.minC() && t <= law.maxC()))
            throw new IllegalStateException("Face outside path at step " + step + " (plate " + p + " C, top " + t + " C)");
    }

    public State initial() {
        double[] h = new double[cfg.cells];
        java.util.Arrays.fill(h, start.enthalpyJPerKg());
        return new State(0, h, 0, 0);
    }

    /** Immutable branch point. An unsuccessful advance leaves this state untouched. */
    public final class State {
        private final long step;
        private final double[] h;
        private final double plateJ, topJ;

        private State(long step, double[] h, double plateJ, double topJ) {
            this.step = step;
            this.h = h;
            this.plateJ = plateJ;
            this.topJ = topJ;
        }

        public long step() { return step; }
        public double timeS() { return step * cfg.dtS; }
        public double plateFaceC() { return plateFace(decode(h[0])); }
        public double topFaceC() { return topFace(decode(h[h.length - 1])); }
        public LipidHeating.Point cell(int i) { return law.at(decode(h[i])); }
        public double specificEnthalpy(int i) { return h[i]; }

        public Totals totals() {
            double c = 0, solid = 0, sensible = 0, transition = 0;
            for (int i = 0; i < h.length; i++) {
                var p = cell(i);
                c += p.temperatureC();
                solid += p.solidFraction();
                sensible += p.sensibleJPerKg() - start.sensibleJPerKg();
                transition += p.transitionJPerKg() - start.transitionJPerKg();
            }
            double m = cfg.massKg / h.length;
            double fat = massKg(Component.FAT);
            double crystal = fat * (solid / h.length);
            return new Totals(c / h.length, crystal, fat - crystal, sensible * m,
                    transition * m, plateJ, topJ);
        }

        /** Perform exactly count fixed steps. Chunks use the identical sequence of additions. */
        public State advance(int count) {
            if (count < 0) throw new IllegalArgumentException("Negative step count");
            if (count == 0) return this;
            long end = Math.addExact(step, count);
            int n = h.length;
            double[] work = h.clone();
            double bottom = plateJ, top = topJ;
            for (long tick = step; tick < end; tick++) {
                double fromPlate = lower * (cfg.plate.reservoirC - decode(work[0]));
                double fromTop = upper * (cfg.top.reservoirC - decode(work[n - 1]));
                double incoming = fromPlate;
                for (int i = 0; i < n; i++) {
                    double outgoing = i + 1 < n ? internal * law.differenceK(work[i], work[i + 1]) : -fromTop;
                    double next = work[i] + (incoming - outgoing) * dtOverArealMass;
                    if (next < work[i] || !(next <= law.maxJPerKg()))
                        throw new IllegalStateException((next < work[i] ? "Cooling" : "Enthalpy outside path")
                                + " at cell " + i + " step " + (tick + 1));
                    work[i] = next;
                    incoming = outgoing;
                }
                checkFaces(tick + 1, decode(work[0]), decode(work[n - 1]));
                bottom += fromPlate * area * cfg.dtS;
                top += fromTop * area * cfg.dtS;
            }
            return new State(end, work, bottom, top);
        }
    }
}
