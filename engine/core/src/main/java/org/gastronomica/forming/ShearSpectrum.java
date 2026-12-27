package org.gastronomica.forming;

import java.util.List;
import static java.lang.StrictMath.*;

/**
 * Passive parallel Maxwell elements in isothermal, infinitesimal simple shear.
 * Input is engineering shear, dimensionless. Stress in Pa, work per volume in J/m³.
 * A prescribed strain history is required. No roller, temperature, or material law
 * is assumed. Branch a history simply by keeping its previous immutable state.
 */
public final class ShearSpectrum {
    /** A positive finite time describes a Maxwell branch. Positive infinity denotes a permanent spring. */
    public record Mode(double seconds, double pascals) {
        public static Mode spring(double pascals) { return new Mode(Double.POSITIVE_INFINITY,pascals); }
        public Mode {
            if (!(seconds > 0 && pascals >= 0 && Double.isFinite(pascals)))
                throw new IllegalArgumentException("Invalid relaxation time or strength");
        }
    }
    public record Moduli(double storagePa, double lossPa) {}
    public record Step(State end, double workJm3, double dissipatedJm3) {}
    private final List<Mode> modes;
    private final double instantaneous;

    public ShearSpectrum(List<Mode> modes) {
        this.modes = List.copyOf(modes);
        instantaneous = this.modes.stream().mapToDouble(Mode::pascals).sum();
        if (!(instantaneous > 0 && Double.isFinite(instantaneous)))
            throw new IllegalArgumentException("Expected finite positive total stiffness");
    }
    public List<Mode> modes() { return modes; }
    public double instantaneousPa() { return instantaneous; }

    /** G(t) after an infinitesimal step in shear. */
    public double relaxationPa(double elapsedS) {
        if (!(elapsedS >= 0 && Double.isFinite(elapsedS))) throw new IllegalArgumentException("Invalid time");
        double g = 0;
        for (var m : modes) g += m.pascals * exp(-elapsedS / m.seconds);
        return g;
    }
    /** In-phase and quadrature moduli for positive angular frequency, including the DC limit. */
    public Moduli response(double radiansPerSecond) {
        if (!(radiansPerSecond >= 0 && Double.isFinite(radiansPerSecond)))
            throw new IllegalArgumentException("Invalid angular frequency");
        double storage = 0, loss = 0;
        for (var m : modes) {
            if (Double.isInfinite(m.seconds)) { storage += m.pascals; continue; }
            double w = radiansPerSecond * m.seconds;
            // Reciprocal form avoids squaring very large frequencies.
            double z = w > 1 ? 1 / w : w;
            double k = m.pascals / (1 + z*z);
            storage += w > 1 ? k : k*z*z;
            loss += k*z;
        }
        return new Moduli(storage,loss);
    }
    public State relaxed() { return new State(new double[modes.size()]); }
    /** Restore the elastic shear of each spring, in the same order as modes(). */
    public State restore(double... strains) { return new State(strains.clone()); }

    public final class State {
        private final double[] memory;
        private final double stress, stored;
        private State(double[] x) {
            if (x.length != modes.size()) throw new IllegalArgumentException("Wrong state size");
            memory = x;
            double s = 0, e = 0;
            for (int i=0; i<x.length; i++) {
                double a = modes.get(i).pascals * x[i];
                s += a;
                e += 0.5*a*x[i];
            }
            if (!Double.isFinite(s) || !Double.isFinite(e)) throw new IllegalArgumentException("Invalid state");
            stress = s;
            stored = e;
        }
        public double[] elasticShear() { return memory.clone(); }
        public double stressPa() { return stress; }
        public double storedJm3() { return stored; }

        /**
         * Exact update for a linear ramp or constrained hold (increment zero).
         * Integrate stress times shear rate, and separately sum G integral(x²/tau dt).
         * Dissipation is reported, never silently added as a thermal source.
         */
        public Step ramp(double increment, double durationS) {
            if (!Double.isFinite(increment) || !(durationS > 0 && Double.isFinite(durationS)))
                throw new IllegalArgumentException("Expected a finite increment and positive duration");
            double work = 0, loss = 0;
            double[] next = new double[memory.length];
            for (int i=0; i<next.length; i++) {
                Mode m = modes.get(i);
                double x = memory[i], r = durationS / m.seconds;
                double a = -expm1(-r), b = r == 0 ? 1 : a/r;
                double d = -expm1(-2*r)/2;
                // Taylor limits for the average strain and integrated square.
                double c = r < .005 ? .5+r*(-1./6+r*(1./24+r*(-1./120+r*(1./720-r/5040)))) : (1-b)/r;
                double f = r < .005 ? r*(1./3+r*(-.25+r*(7./60+r*(-1./24+31*r/2520)))) : (1-2*b+d/r)/r;
                next[i] = exp(-r)*x + b*increment;
                work += m.pascals * (x*b + increment*c) * increment;
                loss += m.pascals * (d*x*x + a*b*x*increment + f*increment*increment);
            }
            if (!Double.isFinite(work) || !(loss >= 0 && Double.isFinite(loss)))
                throw new ArithmeticException("Unrepresentable work or dissipation");
            return new Step(new State(next),work,loss);
        }
    }
}
