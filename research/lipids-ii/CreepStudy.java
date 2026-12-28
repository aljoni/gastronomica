import java.util.List;
import org.gastronomica.ShearCreep;
import org.gastronomica.ShearCreep.Mode;

/**
 * Isothermal parameter reconstructions and counterfactual recovery.
 * Source, discrepancies and applicability in Structure.md. SI coefficients.
 */
public final class CreepStudy {
    private static final double STRESS = 250;
    private record Case(String id, String fit, int c, ShearCreep law) {}

    private static Case specimen(String id, String fit, int c, double g0, double eta0, Mode... modes) {
        return new Case(id, fit, c, new ShearCreep(fit + "/" + id, g0, eta0, List.of(modes)));
    }

    private static final List<Case> CASES = List.of(
        specimen("pams-5", "table-2011", 5, 1.3e6, 1.5e8, new Mode(470000,46.4)),
        specimen("pams-20", "table-2011", 20, 54000, 1.2e7, new Mode(26000,46.9)),
        specimen("mainland-5", "table-2011", 5, 1.7e6, 1.6e8, new Mode(560000,46.6)),
        specimen("mainland-20", "table-2011", 20, 73000, 1.7e7, new Mode(37000,47.4)),
        specimen("pams-5", "table-2009", 5, 1309000, 156e6,
                new Mode(149800,200), new Mode(49200,1210), new Mode(11000,8640)),
        specimen("pams-20", "table-2009", 20, 72300, 12e6,
                new Mode(7400,240), new Mode(2500,1500), new Mode(1200,5190))
    );

    // Independent integral of the creep compliance for a rectangular stress pulse.
    private static double expected(ShearCreep law, int held, int unloaded, boolean loaded) {
        double compliance = held/law.freeViscosityPaS() + (loaded ? 1/law.instantaneousPa() : 0);
        for (var m : law.modes()) {
            double tau = m.retardationS();
            compliance += (1-StrictMath.exp(-held/tau))*StrictMath.exp(-unloaded/tau)/m.modulusPa();
        }
        return STRESS*compliance;
    }

    private static void write(Case c, int pulse, String stage, ShearCreep.State s) {
        int held = Math.min((int)s.timeS(),pulse);
        double reference = expected(c.law, held, (int)s.timeS()-held, stage.equals("hold"));
        if (Math.abs(s.strain()-reference) > 2e-15 || Math.abs(s.residualJPerM3()) > 1e-11 ||
                s.storedJPerM3() < 0 || s.dissipatedJPerM3() < 0)
            throw new AssertionError(c.id + " at " + s.timeS() + " s");
        System.out.println(c.id + "," + c.fit + "," + c.c + ",pulse-" + pulse + "," + stage + "," +
                s.timeS() + "," + s.stressPa() + "," + s.strain() + "," + s.instantaneousStrain() + "," +
                s.delayedStrain() + "," + s.permanentStrain() + "," + s.workJPerM3() + "," +
                s.storedJPerM3() + "," + s.dissipatedJPerM3() + "," + s.residualJPerM3());
    }

    public static void main(String[] args) {
        System.out.println("id,fit,temperature_C,protocol,stage,time_s,stress_Pa,strain,instantaneous," +
                "delayed,permanent,work_J_m3,stored_J_m3,dissipated_J_m3,residual_J_m3");
        for (var c : CASES) {
            for (int pulse : new int[]{300,30}) {
                var s = c.law.initial();
                write(c,pulse,"start",s);
                s = s.load(STRESS);
                write(c,pulse,"hold",s);
                for (int t=0; t<pulse; t+=5) {
                    s = s.hold(5);
                    write(c,pulse,"hold",s);
                }
                s = s.load(0);
                write(c,pulse,"recover",s);
                for (int t=0; t<300; t+=5) {
                    s = s.hold(5);
                    write(c,pulse,"recover",s);
                }
            }
        }
        if (System.out.checkError()) throw new IllegalStateException("Incomplete creep output");
    }
}
