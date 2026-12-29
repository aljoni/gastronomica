package org.gastronomica;

import java.util.Arrays;
import java.util.Objects;

import org.gastronomica.oil.OilTransfer.Oil;

import static org.gastronomica.Checks.range;

/**
 * One-dimensional isothermal step compression of an initially saturated,
 * incompressible biphasic pad in a horizontal rigid sleeve. The load acts at
 * the sealed end. A constant-pressure valve drains the opposite end. Pore
 * liquid is already accessible. No melting, topology change or damage rule.
 * Small-strain transport uses reference coordinates. Material planes move.
 */
public final class ConfinedDrainage {
    public static final String VERSION = "confined-drainage/1";

    /** Stress is positive in compression. Lengths and porosity refer to admission. */
    public record Fixture(double areaM2, double lengthM, double mobileVolumeFraction,
                          double constrainedModulusPa, double imposedStressPa, double valvePa,
                          double strainLimit, Oil liquid, double specificHeatJPerKgK,
                          double thermostatC, double datumC, double dtS) {
        public Fixture {
            range("area m2", areaM2, 1e-12, 100);
            range("length m", lengthM, 1e-6, 10);
            range("mobile volume fraction", mobileVolumeFraction, 1e-9, 1);
            if (mobileVolumeFraction == 1) throw new IllegalArgumentException("Need solid support");
            range("constrained modulus Pa", constrainedModulusPa, 1e-3, 1e12);
            range("load Pa", imposedStressPa, 0, 1e9);
            range("valve Pa", valvePa, 0, 1e9);
            range("qualified strain", strainLimit, 0, 1);
            double strain = Math.max(imposedStressPa - valvePa, 0) / constrainedModulusPa;
            if (strain >= mobileVolumeFraction || strain > strainLimit)
                throw new IllegalArgumentException("Would exhaust connected oil or exceed strain envelope");
            Objects.requireNonNull(liquid);
            range("specific heat J/(kg K)", specificHeatJPerKgK, 1, 1e5);
            range("thermostat C", thermostatC, -100, 200);
            range("sensible datum C", datumC, -100, 200);
            range("dt s", dtS, 1e-12, 1e6);
        }
    }

    private final Fixture f;
    private final double[] face;
    private final double dx, cellVolume, head, poreBase, compliance, liquidJPerKg;

    /** One effective Darcy permeability per reference cell. Cell 0 touches the valve. */
    public ConfinedDrainage(Fixture fixture, double[] permeabilityM2) {
        f = Objects.requireNonNull(fixture);
        double[] k = permeabilityM2.clone();
        if (k.length < 1 || k.length > 65536) throw new IllegalArgumentException("cell count");
        dx = f.lengthM / k.length;
        cellVolume = f.areaM2 * dx;
        compliance = cellVolume / f.constrainedModulusPa;
        poreBase = Math.min(f.valvePa, f.imposedStressPa);
        head = f.imposedStressPa - poreBase;
        liquidJPerKg = f.specificHeatJPerKgK * (f.thermostatC - f.datumC);
        face = new double[k.length + 1];
        double scale = f.dtS * f.constrainedModulusPa / (f.liquid.viscosityPaS() * dx * dx);
        for (int i = 0; i < k.length; i++) {
            range("permeability m2", k[i], k[i] == 0 ? 0 : 1e-45, 1e-6);
            if (i == 0) face[i] = 2 * scale * k[i];
            else if (k[i-1] > 0 && k[i] > 0)
                face[i] = 2 * scale / (1 / k[i-1] + 1 / k[i]);
        }
        for (int i = 0; i < k.length; i++)
            if (face[i] + face[i+1] > 1)
                throw new IllegalArgumentException("Explicit pressure step exceeds cell capacity");
    }

    public Fixture fixture() { return f; }
    public double initialLiquidKg() {
        return f.liquid.densityKgM3() * f.areaM2 * f.lengthM * f.mobileVolumeFraction;
    }

    /** Zero-time state just after loading. No instantaneous compression. */
    public State initial() {
        double[] u = new double[face.length-1];
        Arrays.fill(u, head);
        return new State(0, u, 0, 0);
    }

    /** Immutable time sample. The pressure, flux and work accounts are independent. */
    public final class State {
        private final long step;
        private final double[] u;
        private final double volumeOut, viscous;

        private State(long step, double[] u, double volumeOut, double viscous) {
            this.step = step;
            this.u = u;
            this.volumeOut = volumeOut;
            this.viscous = viscous;
        }

        public long step() { return step; }
        public double timeS() { return step * f.dtS; }
        public int cells() { return u.length; }
        public double porePressurePa(int i) { return poreBase + u[i]; }
        public double strain(int i) { return (head - u[i]) / f.constrainedModulusPa; }
        public double meanStrain() {
            double sum = 0;
            for (int i = 0; i < cells(); i++) sum += strain(i);
            return sum / cells();
        }
        public double lengthM() { return f.lengthM * (1 - meanStrain()); }
        public double mobileKg(int i) {
            return (f.mobileVolumeFraction - strain(i)) * cellVolume * f.liquid.densityKgM3();
        }
        public double mobileKg() {
            double total = 0;
            for (int i = 0; i < cells(); i++) total += mobileKg(i);
            return total;
        }
        public double collectedKg() { return volumeOut * f.liquid.densityKgM3(); }
        public double liquidResidualKg() { return mobileKg() + collectedKg() - initialLiquidKg(); }
        public double loadWorkJ() { return f.imposedStressPa * meanStrain() * f.areaM2 * f.lengthM; }
        public double storedJ() {
            double sum = 0;
            for (int i = 0; i < cells(); i++) sum += strain(i) * strain(i);
            return .5 * sum * f.constrainedModulusPa * cellVolume;
        }
        public double valveJ() { return volumeOut * f.valvePa; }
        public double viscousJ() { return viscous; }
        public double workResidualJ() { return loadWorkJ() - storedJ() - viscousJ() - valveJ(); }
        public double carriedJ() { return liquidJPerKg * collectedKg(); }
        /** Change of sensible inventory relative to the datum. Constant support cancels. */
        public double sensibleResidualJ() {
            return liquidJPerKg * (mobileKg() - initialLiquidKg()) + carriedJ();
        }

        public State advance(int steps) {
            if (steps < 0) throw new IllegalArgumentException("Negative count");
            if (steps == 0) return this;
            long end = Math.addExact(step, steps);
            double[] p = u.clone(), next = new double[p.length], flux = new double[p.length+1];
            double receiver = volumeOut, loss = viscous;
            // Positive flux points towards cell zero. flux * compliance is
            // the volume transferred per unit step. Last face is impermeable.
            for (int n = 0; n < steps; n++) {
                flux[0] = face[0] * p[0];
                for (int i = 1; i < p.length; i++) flux[i] = face[i] * (p[i] - p[i-1]);
                for (int i = 0; i < p.length; i++) {
                    next[i] = p[i] + (flux[i+1] - flux[i]);
                    if (!(next[i] >= 0 && next[i] <= head))
                        throw new ArithmeticException("Outside admissible pressure range");
                }
                // Work = volume transfer times mean end-point pressure drop.
                double work = flux[0] * (p[0] + next[0]);
                for (int i = 1; i < p.length; i++)
                    work += flux[i] * ((p[i] - p[i-1]) + (next[i] - next[i-1]));
                if (!(work >= 0)) throw new ArithmeticException("Negative total hydraulic loss");
                receiver += compliance * flux[0];
                loss += .5 * compliance * work;
                double[] tmp = p;
                p = next;
                next = tmp;
            }
            return new State(end, p, receiver, loss);
        }
    }
}
