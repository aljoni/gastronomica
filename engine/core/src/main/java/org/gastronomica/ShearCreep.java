package org.gastronomica;

import java.util.List;

/**
 * Isothermal linear shear under prescribed stress. The series chain contains an
 * instantaneous spring, a free dashpot and zero or more Kelvin-Voigt elements.
 * Strains are dimensionless engineering shear strains. No yield criterion,
 * structural healing, damage or lipid transport follows from this law.
 * Callers must respect each calibration's stress, time and temperature limits.
 */
public final class ShearCreep {
    public static final String VERSION = "series-creep/1";

    /** Kelvin-Voigt pair with retardation time equal to viscosity divided by modulus. */
    public record Mode(double modulusPa, double retardationS) {
        public Mode {
            positive("modulus Pa", modulusPa);
            positive("retardation s", retardationS);
        }
    }

    private final String calibration;
    private final double instantaneousPa, freeViscosityPaS;
    private final List<Mode> modes;

    public ShearCreep(String calibration, double instantaneousPa, double freeViscosityPaS,
                      List<Mode> modes) {
        if (calibration == null || calibration.isBlank())
            throw new IllegalArgumentException("Missing shear calibration identifier");
        this.calibration = calibration;
        this.instantaneousPa = positive("instantaneous modulus Pa", instantaneousPa);
        this.freeViscosityPaS = positive("free viscosity Pa s", freeViscosityPaS);
        this.modes = List.copyOf(modes);
    }

    private static double positive(String name, double x) {
        return Checks.range(name, x, Double.MIN_NORMAL, Double.MAX_VALUE);
    }

    private static double finite(double x) {
        if (!Double.isFinite(x)) throw new ArithmeticException("Unrepresentable shear state");
        return x;
    }

    public String calibration() { return calibration; }
    public double instantaneousPa() { return instantaneousPa; }
    public double freeViscosityPaS() { return freeViscosityPaS; }
    public List<Mode> modes() { return modes; }

    /** Unloaded, relaxed specimen. */
    public State initial() { return new State(0, 0, new double[modes.size()], 0, 0, 0); }

    /** Immutable branch point. Work enters the specimen. Heat generation is reported separately. */
    public final class State {
        private final double time, stress, permanent, work, dissipation, stored, delayed;
        private final double[] strains;

        private State(double time, double stress, double[] strains, double permanent,
                      double work, double dissipation) {
            this.time = finite(time);
            this.stress = stress;
            this.strains = strains;
            this.permanent = finite(permanent);
            this.work = finite(work);
            this.dissipation = finite(dissipation);
            double energy = .5 * stress * instantaneousStrain();
            double sum = 0;
            for (int i = 0; i < strains.length; i++) {
                double x = strains[i];
                sum += x;
                energy += .5 * modes.get(i).modulusPa * x * x;
            }
            this.stored = finite(energy);
            this.delayed = finite(sum);
            finite(strain());
            finite(residualJPerM3());
        }

        public double timeS() { return time; }
        public double stressPa() { return stress; }
        public double instantaneousStrain() { return stress / instantaneousPa; }
        public double modeStrain(int i) { return strains[i]; }
        public double delayedStrain() { return delayed; }
        public double permanentStrain() { return permanent; }
        public double strain() { return instantaneousStrain() + delayed + permanent; }

        public double workJPerM3() { return work; }
        public double storedJPerM3() { return stored; }
        public double dissipatedJPerM3() { return dissipation; }
        public double residualJPerM3() { return work - stored - dissipation; }

        /**
         * Quasistatic stress jump with only the instantaneous spring changing strain.
         * Unloading returns its stored energy. There is no impact or change of time.
         */
        public State load(double stressPa) {
            Checks.range("stress Pa", stressPa, -Double.MAX_VALUE, Double.MAX_VALUE);
            if (stressPa == stress) return this;
            double jumpWork = (.5 * stressPa + .5 * stress) *
                    (stressPa / instantaneousPa - instantaneousStrain());
            return new State(time, stressPa, strains, permanent, work + jumpWork, dissipation);
        }

        /** Integrate one constant-stress interval exactly up to floating-point error. */
        public State hold(double seconds) {
            Checks.range("duration s", seconds, 0, Double.MAX_VALUE);
            if (seconds == 0) return this;
            if (time + seconds == time) throw new ArithmeticException("Unresolved time increment");
            double[] next = new double[strains.length];
            double flow = stress / freeViscosityPaS * seconds;
            double change = flow;
            double heat = stress * flow;
            for (int i = 0; i < next.length; i++) {
                Mode m = modes.get(i);
                double u = seconds / m.retardationS;
                double target = stress / m.modulusPa;
                double gap = target - strains[i];
                double increment = gap * -StrictMath.expm1(-u);
                // Small steps need the accurate increment. Long recovery tails
                // need the decaying exponential rather than subtraction from one.
                next[i] = u < 0.5 ? strains[i] + increment : target - gap * StrictMath.exp(-u);
                change += increment;
                heat += .5 * m.modulusPa * gap * gap * -StrictMath.expm1(-2 * u);
            }
            return new State(time + seconds, stress, next, permanent + flow, work + stress * change,
                    dissipation + heat);
        }
    }
}
