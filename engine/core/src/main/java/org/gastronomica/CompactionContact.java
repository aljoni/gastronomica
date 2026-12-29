package org.gastronomica;

import java.util.Objects;
import static org.gastronomica.Checks.range;

/**
 * A laterally compressed thin pad heating on a finite plate. Lumped temperatures
 * and uniform pressure. Already connected liquid lipid exits through an external
 * resistance into a thermally isolated receiver. The remaining constituents stay
 * with the pad. All mechanical losses leave to an independent ideal sink.
 * No evidence of free slump, opening of new paths or material-specific strength.
 */
public final class CompactionContact {
    public static final String VERSION = "compaction-contact/1";

    /** The pad's rectangular footprint contracts along the horizontal loading axis. */
    public record Thermal(double massKg, double thicknessM, double initialC, double plateC,
                          double plateJPerK, double conductanceWPerM2K, boolean fixedTotalConductance) {
        public Thermal {
            range("mass kg", massKg, 1e-9, 1e3);
            range("thickness m", thicknessM, 1e-7, 1);
            range("initial C", initialC, 0, 100);
            range("plate C", plateC, initialC, 100);
            range("plate J/K", plateJPerK, 1e-6, 1e9);
            range("contact W/m2/K", conductanceWPerM2K, 0, 1e7);
        }
    }

    /** Constant total stress, elastic modulus and yield stress in Pa. Both mobilities in 1/(Pa s). */
    public record Press(double loadPa, double modulusPa, double yieldPa,
                        double drainMobility, double plasticMobility, double logSlopePerK,
                        double connectedVolumeFraction, double oilKgPerM3, double maxStrain) {
        public Press {
            range("stress", loadPa, 0, 1e8);
            range("modulus", modulusPa, 1, 1e10);
            range("yield", yieldPa, 0, 1e8);
            range("drain mobility", drainMobility, 0, 1);
            range("plastic mobility", plasticMobility, 0, 1);
            range("plastic log slope", logSlopePerK, 0, .2);
            range("connected fraction", connectedVolumeFraction, 0, 1);
            range("oil density", oilKgPerM3, 1, 1e4);
            range("strain ceiling", maxStrain, 1e-9, .1);
            if (connectedVolumeFraction <= maxStrain)
                throw new IllegalArgumentException("Need oil reserve beyond strain ceiling");
        }
    }

    private static final double CF = Component.FAT.cp();
    private final Thermal t;
    private final Press p;
    private final LipidHeating path;
    private final double dt, capacity, volume, fat, connected, area;

    public CompactionContact(LipidHeating path, Thermal t, Press p, double dtS) {
        this.path = Objects.requireNonNull(path);
        this.t = Objects.requireNonNull(t);
        this.p = Objects.requireNonNull(p);
        this.dt = range("time step s", dtS, 1e-9, 1e5);
        volume = t.massKg / path.material().densityKgM3();
        area = volume / t.thicknessM;
        capacity = t.massKg * path.material().specificHeatJPerKgK();
        fat = t.massKg * path.material().fraction(Component.FAT);
        connected = p.oilKgPerM3 * volume * p.connectedVolumeFraction;
        if (connected > fat * path.at(t.initialC).liquidFraction())
            throw new IllegalArgumentException("Initial connected charge exceeds liquid supply");
        path.at(t.plateC);
        double minC = capacity - CF * connected;
        if (!(minC > 0 && dt * area * t.conductanceWPerM2K * (1/minC + 1/t.plateJPerK) <= 1))
            throw new IllegalArgumentException("Unresolved thermal step or capacity");
        if (dt * p.modulusPa * (p.drainMobility + mobility(t.plateC)) > 2)
            throw new IllegalArgumentException("Unresolved mechanical step");
    }

    private double mobility(double c) {
        return p.plasticMobility * StrictMath.exp(p.logSlopePerK * (c-t.initialC));
    }

    /** New run just after load application. Interstitial oil supports the initial load. */
    public State initial() {
        return new State(0, t.initialC, t.plateC, 0,0,0,0,0,0);
    }

    /** Invert the donor enthalpy increment at current composition, with no cooling branch. */
    private double warmed(double c, double outKg, double heatJ) {
        if (heatJ == 0) return c;
        var knots = path.knots();
        for (int i=1; i<knots.size(); i++) {
            var a=knots.get(i-1);
            var b=knots.get(i);
            if (c>=b.temperatureC()) continue;
            double slope = capacity - outKg*CF + fat*(b.transitionJPerKgFat()-a.transitionJPerKgFat())
                    / (b.temperatureC()-a.temperatureC());
            double left = slope * (b.temperatureC()-c);
            if (heatJ <= left) return c + heatJ / slope;
            heatJ -= left;
            c = b.temperatureC();
        }
        throw new ArithmeticException("Heat outside tabulated path");
    }

    /** Independent thermomechanical ledger at a completed time step. Oil energy uses liquid at 0 C. */
    public final class State {
        private final long step;
        private final double c, plate, strain, plastic, exported, carried, hydraulic, slip;

        private State(long n, double temperature, double plateTemperature, double epsilon, double z,
                      double oil, double energy, double loss, double yielded) {
            step=n;
            c=temperature;
            plate=plateTemperature;
            strain=epsilon;
            plastic=z;
            exported=oil;
            carried=energy;
            hydraulic=loss;
            slip=yielded;
        }

        public double timeS() { return dt*step; }
        public double temperatureC() { return c; }
        public double plateC() { return plate; }
        public double strain() { return strain; }
        public double plasticStrain() { return plastic; }
        public double pressurePa() { return p.loadPa-p.modulusPa*(strain-plastic); }
        public double areaM2() { return area*(1-strain); }
        public double conductanceWPerK() {
            return t.conductanceWPerM2K * (t.fixedTotalConductance ? area : areaM2());
        }
        public double crystalKg() { return fat*path.at(c).solidFraction(); }
        public double trappedKg() { return fat-connected-crystalKg(); }
        public double connectedKg() { return connected-p.oilKgPerM3*volume*strain; }
        public double exportedKg() { return exported; }
        public double carriedJ() { return carried; }
        public double lipidResidualKg() { return crystalKg()+trappedKg()+connectedKg()+exported-fat; }
        public double padDeltaJ() {
            return t.massKg*(path.at(c).enthalpyJPerKg()-path.at(t.initialC).enthalpyJPerKg())
                    - p.oilKgPerM3*volume*strain*CF*c;
        }
        public double heatResidualJ() { return padDeltaJ()+carried+t.plateJPerK*(plate-t.plateC); }
        public double loadJ() { return p.loadPa*volume*strain; }
        public double elasticJ() { return .5*volume*p.modulusPa*(strain-plastic)*(strain-plastic); }
        public double hydraulicJ() { return hydraulic; }
        public double slipJ() { return slip; }
        public double workResidualJ() { return loadJ()-elasticJ()-hydraulic-slip; }

        /** Advance fixed steps with a constant load. A failed request leaves this state unchanged. */
        public State advance(int count) {
            if (count < 0) throw new IllegalArgumentException("Negative step count");
            State s=this;
            for (int i=0; i<count; i++) s=s.next();
            return s;
        }

        private State next() {
            double heat = dt*conductanceWPerK()*(plate-c);
            double hot = warmed(c,exported,heat);
            double cold = plate-heat/t.plateJPerK;
            if (!(c <= hot && hot <= cold && cold <= plate) || (heat>0 && (c==hot || cold==plate)))
                throw new ArithmeticException("Unresolved thermal exchange");
            double a=p.drainMobility, b=mobility(hot);
            // Solve the two linear pieces of the midpoint stress equation directly.
            double h=.5*dt*p.modulusPa;
            double numerator=p.modulusPa*(strain-plastic)+h*a*p.loadPa;
            double stress=numerator/(1+h*a);
            if (stress > p.yieldPa) stress=(numerator+h*b*p.yieldPa)/(1+h*(a+b));
            double pressure=p.loadPa-stress;
            double de=dt*a*pressure, dz=dt*b*Math.max(stress-p.yieldPa,0);
            double e=strain+de, z=plastic+dz;
            if (!(de>=0 && z<=e && e<=p.maxStrain && (e-z)*p.modulusPa<=p.loadPa)
                    || (de>0 && e==strain) || (dz>0 && z==plastic))
                throw new ArithmeticException("Unresolved stress or strain outside tested range");
            double sent=p.oilKgPerM3*volume*de;
            return new State(Math.incrementExact(step),hot,cold,e,z,exported+sent,
                    carried+sent*CF*hot,hydraulic+volume*de*pressure,slip+volume*dz*stress);
        }
    }
}
