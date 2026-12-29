package org.gastronomica;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.gastronomica.ShearCreep.Mode;
import org.gastronomica.forming.ShearSpectrum;
import org.junit.jupiter.api.Test;

class ShearCreepTest {
    private static final ShearCreep TEST = new ShearCreep("fixture/1", 5000, 20000,
            List.of(new Mode(800, 2), new Mode(2000, 10)));

    @Test void instantaneousSpringAndUnloadingHaveSignedWork() {
        var start = TEST.initial();
        var loaded = start.load(10);
        assertEquals(.002, loaded.strain(), 1e-16);
        assertEquals(.01, loaded.workJPerM3(), 1e-16);
        assertEquals(0, loaded.residualJPerM3(), 1e-16);
        var un = loaded.load(0);
        assertEquals(0, un.timeS());
        assertEquals(0, un.strain());
        assertEquals(0, un.storedJPerM3());
        assertEquals(0, un.dissipatedJPerM3());
        assertEquals(0, un.workJPerM3());
        assertEquals(0, start.strain());
        assertSame(start, start.hold(0));
        assertSame(loaded, loaded.load(10));
    }

    @Test void maxwellLimitAndRemainder() {
        var m = new ShearCreep("maxwell/1", 1000, 40000, List.of());
        var s = m.initial().load(-20).hold(10);
        assertEquals(-.025, s.strain(), 1e-16);
        assertEquals(.1, s.dissipatedJPerM3(), 1e-16);
        assertEquals(.2, s.storedJPerM3(), 1e-16);
        var k = s.load(0).hold(100);
        assertEquals(-.005, k.strain(), 1e-16);
        assertEquals(.1, k.workJPerM3(), 1e-16);
        assertEquals(0, k.residualJPerM3(), 1e-16);
    }

    @Test void oneMaxwellElementMatchesTheExistingStrainDrivenSolver() {
        // The creep solution prescribes a ramp that should hold exactly 20 Pa.
        var compliance = new ShearCreep("maxwell/1", 1000, 40000, List.of());
        var modulus = new ShearSpectrum(List.of(new ShearSpectrum.Mode(40,1000)));
        var start = compliance.initial().load(20);
        var end = start.hold(10);
        var check = modulus.restore(start.instantaneousStrain()).ramp(end.strain()-start.strain(),10);
        assertEquals(end.stressPa(),check.end().stressPa(),1e-12);
        assertEquals(end.storedJPerM3(),check.end().storedJm3(),1e-14);
        assertEquals(end.dissipatedJPerM3(),check.dissipatedJm3(),1e-14);
        assertEquals(end.workJPerM3()-start.workJPerM3(),check.workJm3(),1e-14);
    }

    @Test void boltzmannSuperpositionAndDissipation() {
        var a = TEST.initial().load(10).hold(5);
        var b = a.load(-4).hold(2);
        var c = b.load(0).hold(4);
        assertEquals(10 * compliance(11) - 14 * compliance(6) + 4 * compliance(4),
                c.strain(), 1e-16);
        assertTrue(a.dissipatedJPerM3() > 0);
        assertTrue(b.dissipatedJPerM3() > a.dissipatedJPerM3());
        assertTrue(c.dissipatedJPerM3() > b.dissipatedJPerM3());
        assertEquals(b.load(0).workJPerM3(), c.workJPerM3());
        for (var s : List.of(a,b,c)) assertEquals(0, s.residualJPerM3(), 1e-15);
    }

    private static double compliance(double t) {
        return 1./5000 + t/20000 + (1-Math.exp(-t/2))/800 + (1-Math.exp(-t/10))/2000;
    }

    @Test void branchesCannotRewriteHistoryAndSplitHoldsAgree() {
        var a = TEST.initial().load(10);
        var step = a;
        for (int i=0; i<1024; i++) step = step.hold(1./128);
        var direct = a.hold(8);
        assertEquals(direct.strain(), step.strain(), 2e-15);
        assertEquals(direct.dissipatedJPerM3(), step.dissipatedJPerM3(), 2e-14);
        assertEquals(0, step.residualJPerM3(), 2e-14);
        assertEquals(0, a.modeStrain(0));
        assertEquals(direct.strain(), a.hold(8).strain());
        assertEquals(direct.workJPerM3(), a.hold(8).workJPerM3());
    }

    @Test void veryShortStepAndLongRecovery() {
        var s = TEST.initial().load(1).hold(1e-16);
        assertEquals(1e-16 / 1600, s.modeStrain(0), 1e-35);
        var z = TEST.initial().load(1).hold(2000).load(0).hold(100);
        assertEquals(Math.exp(-50)/800, z.modeStrain(0), 1e-39);
        var end = z.hold(1e6);
        assertEquals(.1, end.strain(), 1e-15);
        assertEquals(0, end.storedJPerM3());
        assertEquals(0, end.residualJPerM3(), 1e-15);
    }

    @Test void rejectInvalidParametersAndKeepOriginal() {
        var modes = new ArrayList<>(TEST.modes());
        var law = new ShearCreep("x",1,1,modes);
        modes.clear();
        assertEquals(2,law.modes().size());
        assertThrows(UnsupportedOperationException.class, () -> law.modes().clear());
        assertThrows(IllegalArgumentException.class, () -> new Mode(0,1));
        assertThrows(IllegalArgumentException.class, () -> new Mode(2,-1));
        assertThrows(IllegalArgumentException.class, () -> new ShearCreep("x",1,0,List.of()));
        assertThrows(IllegalArgumentException.class, () -> new ShearCreep(" ",1,1,List.of()));
        var a = TEST.initial().load(1).hold(1);
        assertThrows(IllegalArgumentException.class, () -> a.load(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> a.hold(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> a.hold(-1));
        assertThrows(ArithmeticException.class, () -> a.hold(1e-19));
        assertThrows(ArithmeticException.class, () -> a.load(Double.MAX_VALUE));
        assertEquals(1,a.timeS());
        assertEquals(1,a.stressPa());
    }
}
