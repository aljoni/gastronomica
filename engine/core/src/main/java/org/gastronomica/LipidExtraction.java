package org.gastronomica;

import java.util.Objects;

import org.gastronomica.oil.OilTransfer.Layer;
import org.gastronomica.oil.OilTransfer.Oil;

import static org.gastronomica.Checks.range;

/**
 * Supported, well-mixed heating cell with one-way, oil-only drainage into
 * an independently heated receiver. An apparatus model, not a free pat.
 * The initial crystal population stays behind. The path is heating-only.
 * Release rates must be supplied independently of the thermal path.
 */
public final class LipidExtraction {
    public static final String VERSION = "extraction-cell/2";
    private static final double CF = Component.FAT.cp();

    /** Full-length parallel paths with area proportional to mobile volume. */
    public record Outlet(Oil oil, Layer bed, double areaM2, double valvePa) {
        public Outlet {
            Objects.requireNonNull(oil);
            if (bed.accessibleFraction() <= 0) throw new IllegalArgumentException("Need positive storage");
            range("manifold area", areaM2, 1e-12, 100);
            range("valve pressure Pa", valvePa, 0, 1e7);
        }
        public double capacityKg() {
            return areaM2 * bed.lengthM() * bed.accessibleFraction() * oil.densityKgM3();
        }
        public double ratePerS(double pressurePa) {
            range("pump pressure Pa", pressurePa, 0, 1e7);
            if (pressurePa <= valvePa) return 0;
            return bed.permeabilityM2() * (pressurePa - valvePa) /
                    (oil.viscosityPaS() * bed.accessibleFraction() * bed.lengthM() * bed.lengthM());
        }
    }

    /** The plate heats both regions. Receiver conductance scales with mass. */
    public record Fixture(double initialKg, double initialC, double plateC, double contactWPerK,
                          double receiverWPerKgK, double dtS, Outlet outlet) {
        public Fixture {
            range("initial mass kg", initialKg, 1e-9, 1e3);
            range("initial C", initialC, 0, 100);
            range("plate C", plateC, initialC, 100);
            range("specimen conductance", contactWPerK, 0, 1e6);
            range("receiver conductance per kg", receiverWPerKgK, 0, 1e6);
            range("step s", dtS, 1e-12, 1e6);
            Objects.requireNonNull(outlet);
        }
    }

    /** Imposed opening hazard and pump pressure over one constant segment. */
    public record Drive(double accessPerS, double pressurePa) {
        public Drive {
            range("access rate /s", accessPerS, 0, 1e6);
            range("pump pressure Pa", pressurePa, 0, 1e7);
        }
    }

    private final LipidHeating law;
    private final Fixture rig;
    private final double fat, nonfatCapacity, datum, qMax, startJ;

    public LipidExtraction(LipidHeating law, Fixture rig) {
        this.law = Objects.requireNonNull(law);
        this.rig = Objects.requireNonNull(rig);
        var food = law.material();
        fat = rig.initialKg * food.fraction(Component.FAT);
        nonfatCapacity = rig.initialKg * food.specificHeatJPerKgK() - fat * CF;
        if (fat <= 0 || nonfatCapacity <= 0)
            throw new IllegalArgumentException("Require fat and a non-fat support");
        if (fat > rig.outlet.capacityKg())
            throw new IllegalArgumentException("Manifold must accommodate the full lipid charge");
        var end = law.knots().getLast();
        if (end.solidFraction()!=0)
            throw new IllegalArgumentException("Extraction requires a defined fully liquid datum");
        for (var knot : law.knots()) {
            if (knot.solidFraction()==0 && knot.transitionJPerKgFat()!=end.transitionJPerKgFat())
                throw new IllegalArgumentException("Transition cannot continue after all crystals leave");
        }
        datum = law.minC();
        qMax = law.at(law.maxC()).transitionJPerKg();
        law.at(rig.plateC);
        if (rig.contactWPerK * rig.dtS > nonfatCapacity)
            throw new IllegalArgumentException("Unsafe heat step at maximum depletion");
        startJ = energy(rig.initialC, 0);
    }

    public Fixture fixture() { return rig; }
    public LipidHeating law() { return law; }

    // The reference state is completely liquid fat at the lower datum.
    private double energy(double c, double removed) {
        return (nonfatCapacity + (fat - removed) * CF) * (c - datum)
                + rig.initialKg * (law.at(c).transitionJPerKg() - qMax);
    }

    // Integrate along the original transition curve. Only the sensible
    // capacity decreases when already-liquid molecules are withdrawn.
    private double heated(double c, double removed, double input) {
        if (input == 0) return c;
        double base = energy(c, removed);
        for (var knot : law.knots()) {
            double end = knot.temperatureC();
            if (end <= c) continue;
            double needed = energy(end, removed) - base;
            if (input <= needed) return c + (end - c) * (input / needed);
            input -= needed;
            c = end;
            base = energy(c, removed);
        }
        throw new IllegalStateException("Energy exceeds heating path");
    }

    // Keep a second word for *each* oil inventory. Compensating only the
    // receiver loses the rounding terms on its two upstream debits. TwoSum
    // preserves the high-word addition error even in a near cancellation.
    private record Mass(double kg, double tail) {
        static final Mass ZERO = new Mass(0, 0);

        Mass add(double x) {
            double s = kg + x;
            double dx = s - kg;
            double y = ((kg - (s - dx)) + (x - dx)) + tail;
            double total = s + y;
            double dy = total - s;
            return new Mass(total, (s - (total - dy)) + (y - dy));
        }

        Mass add(Mass other) { return add(other.kg).add(other.tail); }

        Mass subtract(Mass other) { return add(-other.kg).add(-other.tail); }

        Mass times(double fraction) {
            if (fraction == 0) return ZERO;
            if (fraction == 1) return this;
            double product = kg * fraction;
            return new Mass(product, 0).add(Math.fma(kg, fraction, -product) + tail * fraction);
        }
    }

    public State initial() {
        double solid = fat * law.at(rig.initialC).solidFraction();
        return new State(0, rig.initialC, new Mass(fat, 0).add(-solid), Mass.ZERO, Mass.ZERO,
                0, 0, 0, 0, 0, 0, 0);
    }

    /** A retained immutable state is a replay branch point. */
    public final class State {
        private final long step;
        private final Mass trapped, mobile, collected;
        private final double c, receiverJ, carriedJ, plateJ, trayJ, pumpJ, valveJ, resistanceJ;

        private State(long step, double c, Mass trapped, Mass mobile, Mass collected,
                      double receiverJ, double carriedJ, double plateJ, double trayJ,
                      double pumpJ, double valveJ, double resistanceJ) {
            this.step = step;
            this.c = c;
            this.trapped = trapped;
            this.mobile = mobile;
            this.collected = collected;
            this.receiverJ = receiverJ;
            this.carriedJ = carriedJ;
            this.plateJ = plateJ;
            this.trayJ = trayJ;
            this.pumpJ = pumpJ;
            this.valveJ = valveJ;
            this.resistanceJ = resistanceJ;
            if (!(trapped.kg >= 0 && mobile.kg >= 0 && collected.kg >= 0 && collected.kg <= fat)
                    || !Double.isFinite(thermalResidualJ()) || !Double.isFinite(workResidualJ()))
                throw new ArithmeticException("Invalid extraction state");
        }

        public long step() { return step; }
        public double timeS() { return step * rig.dtS; }
        public double temperatureC() { return c; }
        public double solidKg() { return fat * law.at(c).solidFraction(); }
        public double trappedKg() { return trapped.kg; }
        public double mobileKg() { return mobile.kg; }
        public double activeAreaM2() {
            return rig.outlet.areaM2 * (mobile.kg / rig.outlet.capacityKg());
        }
        public double collectedKg() { return collected.kg; }
        public double retainedKg(Component component) {
            if (component == Component.FAT) return solidKg() + trapped.kg + mobile.kg;
            return rig.initialKg * law.material().fraction(component);
        }
        public double massResidualKg() { return retainedKg(Component.FAT) + collected.kg - fat; }
        public double receiverC() {
            if (collected.kg == 0) throw new IllegalStateException("Empty receiver");
            return datum + receiverJ / (collected.kg * CF);
        }
        public double specimenDeltaJ() { return energy(c, collected.kg) - startJ; }
        public double carriedJ() { return carriedJ; }
        public double receiverJ() { return receiverJ; }
        public double plateJ() { return plateJ; }
        public double trayJ() { return trayJ; }
        public double pumpJ() { return pumpJ; }
        public double valveJ() { return valveJ; }
        public double resistanceJ() { return resistanceJ; }
        public double donorResidualJ() { return specimenDeltaJ() + carriedJ - plateJ; }
        public double receiverResidualJ() { return receiverJ - carriedJ - trayJ; }
        public double thermalResidualJ() { return specimenDeltaJ() + receiverJ - plateJ - trayJ; }
        public double workResidualJ() { return pumpJ - valveJ - resistanceJ; }

        public State advance(Drive drive, int count) {
            if (count < 0) throw new IllegalArgumentException("Negative steps");
            double dt = rig.dtS;
            double a = drive.accessPerS * dt;
            double b = rig.outlet.ratePerS(drive.pressurePa) * dt;
            if (!(a <= 1 && b <= 1)) throw new IllegalArgumentException("Unsafe transfer step");
            double exchange = -StrictMath.expm1(-rig.receiverWPerKgK * dt / CF);
            State last = this;
            for (int i = 0; i < count; i++) {
                double q = rig.contactWPerK * (rig.plateC - last.c) * dt;
                double next = heated(last.c, last.collected.kg, q);
                if (next < last.c || next > rig.plateC)
                    throw new IllegalStateException("Temperature outside heating interval");
                var melted = new Mass(last.solidKg(), 0).add(-fat * law.at(next).solidFraction());
                var available = last.trapped.add(melted);
                var opened = available.times(a);
                var sent = last.mobile.times(b);
                double donor = sent.kg * CF * (next - datum);
                double tray = (last.collected.kg * CF * (rig.plateC - datum) - last.receiverJ) * exchange;
                double dv = sent.kg / rig.outlet.oil.densityKgM3();
                last = new State(Math.incrementExact(last.step), next, available.subtract(opened),
                        last.mobile.subtract(sent).add(opened), last.collected.add(sent),
                        last.receiverJ + tray + donor, last.carriedJ + donor,
                        last.plateJ + q, last.trayJ + tray, last.pumpJ + drive.pressurePa * dv,
                        last.valveJ + rig.outlet.valvePa * dv,
                        last.resistanceJ + (drive.pressurePa - rig.outlet.valvePa) * dv);
            }
            return last;
        }
    }
}
