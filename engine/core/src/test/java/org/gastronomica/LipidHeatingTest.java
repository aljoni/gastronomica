package org.gastronomica;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.gastronomica.HeatingLayer.Boundary;
import org.gastronomica.HeatingLayer.Setup;
import org.gastronomica.LipidHeating.Knot;

class LipidHeatingTest {
    private static final Ingredient BUTTER = Ingredients.builtIn().get("butter");
    private static final Boundary SEALED = new Boundary(10, 0);
    private static final List<Knot> TEST = List.of(new Knot(10, .5, 0),
            new Knot(20, .4, 10000), new Knot(35, .1, 13500));
    private static final LipidHeating LAW = new LipidHeating(BUTTER, "test/1", TEST);

    private static Setup setup(int n, double dt, double temp, double plate, double top) {
        return new Setup(.02, .01, .23, n, dt, temp, new Boundary(plate, 200), new Boundary(top, 8));
    }

    @Test void independentCalorimetryAndCrystallineMass() {
        double cp = .179 * 4180 + .009 * 2030 + .811 * 2010 + .001 * 1590;
        var p = LAW.at(15);
        assertEquals(.45, p.solidFraction(), 1e-15);
        assertEquals(cp * 5, p.sensibleJPerKg(), 1e-10);
        assertEquals(.811 * 5000, p.transitionJPerKg(), 1e-10);
        var end = LAW.heated(15, .02, .02 * (cp * 12.5 + .811 * 6750));
        assertEquals(27.5, end.temperatureC(), 1e-12);
        assertEquals(.25, end.solidFraction(), 1e-14);
        assertEquals(p, LAW.heated(15, .02, 0));
    }

    @Test void exactEndpointAndSubResolutionInput() {
        var law = new LipidHeating(BUTTER, "roundtrip/2", List.of(
                new Knot(10,.424,0), new Knot(20,.1389,61960*(.4907-.1487)),
                new Knot(30,.0271,61960*(.4907-.011)), new Knot(35,.0023,61960*(.4907-.0001))));
        double q = .02 * (law.maxJPerKg() - law.at(16.2).enthalpyJPerKg());
        assertEquals(35, law.heated(16.2,.02,q).temperatureC());
        assertThrows(IllegalArgumentException.class, () -> law.heated(16.2,.02,Math.nextUp(q)));
        assertThrows(ArithmeticException.class, () -> law.heated(20.5,.02,1e-16));
    }

    @Test void inverseAcrossKnotsAndLimits() {
        for (int i = 0; i <= 2500; i++) {
            double c = 10 + i * .01;
            var p = LAW.at(c);
            assertEquals(c, LAW.temperatureC(p.enthalpyJPerKg()), 1e-13);
            assertTrue(p.solidFraction() >= 0 && p.liquidFraction() >= 0);
            assertEquals(1, p.solidFraction() + p.liquidFraction());
        }
        assertThrows(IllegalArgumentException.class, () -> LAW.at(9.99));
        assertThrows(IllegalArgumentException.class, () -> LAW.at(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> LAW.temperatureC(Math.nextUp(LAW.maxJPerKg())));
        assertThrows(IllegalArgumentException.class, () -> LAW.heated(20, 1, -1));
        assertThrows(IllegalArgumentException.class, () -> LAW.heated(20, 0, 1));
    }

    @Test void rejectCorruptTables() {
        assertThrows(IllegalArgumentException.class, () -> new Knot(10, 1.01, 0));
        assertThrows(IllegalArgumentException.class, () -> new Knot(0, 0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new LipidHeating(BUTTER, "", TEST));
        assertThrows(IllegalArgumentException.class, () -> new LipidHeating(BUTTER, "v", List.of()));
        assertThrows(IllegalArgumentException.class, () -> new LipidHeating(BUTTER, "v", TEST.subList(1,3)));
        for (var bad : List.of(new Knot(10,.2,10), new Knot(20,.2,1), new Knot(35,.7,12000),
                              new Knot(30,.2,9999)))
            assertThrows(IllegalArgumentException.class, () -> new LipidHeating(BUTTER, "v",
                    List.of(TEST.get(0), TEST.get(1), bad)));
    }

    @Test void stableEquilibriumAndInsulatedLimit() {
        for (int n : new int[]{1, 2, 17}) {
            var a = new HeatingLayer(LAW, setup(n, .01, 20, 20, 20)).initial();
            var b = new HeatingLayer(LAW, new Setup(.02,.01,.23,n,.01,20,SEALED,SEALED)).initial();
            assertEquals(a.totals(), a.advance(1234).totals());
            assertEquals(a.totals(), b.advance(1234).totals());
            assertEquals(0, a.totals().residualJ());
        }
    }

    @Test void nonKnotEquilibriumHasNoFalseCoolingOrBoundaryHeat() {
        var law = new LipidHeating(BUTTER, "roundtrip/1", List.of(
                new Knot(10, .424, 0), new Knot(20, .1389, 61960 * (.4907 - .1487))));
        var layer = new HeatingLayer(law, new Setup(.02,.005,.2,1,80,14.1,
                new Boundary(14.1,250),SEALED));
        var s = layer.initial().advance(10);
        assertEquals(14.1, s.cell(0).temperatureC());
        assertEquals(0, s.totals().plateJ());
        assertEquals(0, s.totals().residualJ());
    }

    @Test void resolveGradientAtLeadingEdgeOfThermalWave() {
        var law = new LipidHeating(BUTTER, "front/1", List.of(new Knot(10,.424,0),
                new Knot(20,.1389,0),new Knot(30,.0271,0),new Knot(35,.0023,0)));
        double left = 6.184563972055914e-12, right = 2.1827872842550285e-12;
        assertEquals(law.temperatureC(left), law.temperatureC(right));
        assertEquals((left-right)/BUTTER.specificHeatJPerKgK(), law.differenceK(left,right),1e-29);
        assertEquals(-law.differenceK(left,right),law.differenceK(right,left));
        assertEquals(25, LAW.differenceK(LAW.maxJPerKg(),0), 1e-13);
        var cfg = new Setup(.02,.01,.23,64,.005,10,new Boundary(34,200),SEALED);
        var front = new HeatingLayer(law,cfg).initial().advance(410);
        assertTrue(front.advance(1).specificEnthalpy(37)>front.specificEnthalpy(37));
        assertEquals(0, front.advance(1000).totals().residualJ(), 1e-9);
    }

    @Test void eachConstituentAndSignedBoundaryHeat() {
        var layer = new HeatingLayer(LAW, setup(8, .05, 10, 35, 10));
        double total = 0;
        for (var component : Component.values()) {
            double kg = layer.massKg(component);
            assertEquals(.02 * BUTTER.fraction(component), kg);
            assertTrue(kg >= 0);
            total += kg;
        }
        assertEquals(.02, total, 1e-16);
        var s = layer.initial();
        for (int j = 0; j < 60; j++) {
            s = s.advance(100);
            var ledger = s.totals();
            assertEquals(.01622, ledger.liquidFatKg() + ledger.solidFatKg(), 1e-15);
            assertTrue(ledger.solidFatKg() > 0 && ledger.liquidFatKg() > 0);
            assertTrue(ledger.plateJ() > 0 && ledger.topJ() < 0);
            assertEquals(0, ledger.residualJ(), 2e-9);
            assertTrue(s.plateFaceC() <= 35 && s.topFaceC() >= 10);
            double previous = s.plateFaceC();
            for (int i = 0; i < 8; i++) {
                var p = s.cell(i);
                assertTrue(p.temperatureC() <= previous && p.temperatureC() >= s.topFaceC());
                assertEquals(s.specificEnthalpy(i), p.enthalpyJPerKg(), 5e-11);
                previous = p.temperatureC();
            }
        }
    }

    @Test void branchingAndPartitionedReplay() {
        var a = new HeatingLayer(LAW, setup(8, .02, 15, 33, 20)).initial();
        var b = a.advance(777);
        var direct = a.advance(1000);
        var replay = b.advance(223);
        assertEquals(direct.totals(), replay.totals());
        assertEquals(0, a.step());
        assertEquals(777, b.step());
        assertEquals(20, replay.timeS());
        for (int i = 0; i < 8; i++)
            assertEquals(direct.specificEnthalpy(i), replay.specificEnthalpy(i));
        assertThrows(IllegalArgumentException.class, () -> b.advance(-1));
    }

    @Test void rejectCoolingOvershootAndUnstableAdvanceTransactionally() {
        assertThrows(IllegalArgumentException.class, () -> new HeatingLayer(LAW, setup(32,1,10,34,20)));
        assertThrows(IllegalArgumentException.class, () -> setup(0,.01,10,34,20));
        assertThrows(IllegalArgumentException.class, () -> new Boundary(30, -1));
        assertThrows(IllegalStateException.class, () -> new HeatingLayer(LAW, setup(8,.01,30,90,30)));
        var hot = new HeatingLayer(LAW, setup(64,.001,30,90,30)).initial();
        var initial = hot.totals();
        assertThrows(IllegalStateException.class, () -> hot.advance(2000));
        assertEquals(initial, hot.totals());
        var cold = new HeatingLayer(LAW, setup(8,.01,25,34,10)).initial();
        assertThrows(IllegalStateException.class, () -> cold.advance(1));
        assertEquals(0, cold.timeS());
    }

    @Test void identityAndSaltDoNotSelectPhysics() {
        var pools = Map.of(Component.FAT,.8, Component.SALT,.02, Component.WATER,.18);
        var x = new Ingredient("x",pools,0,0,0,6,0,.001,930,0,18,0,60);
        var y = new Ingredient("y",pools,0,0,0,6,0,.001,930,0,18,0,60);
        var a = new HeatingLayer(new LipidHeating(x,"v",TEST), setup(4,.01,10,35,10));
        var b = new HeatingLayer(new LipidHeating(y,"v",TEST), setup(4,.01,10,35,10));
        assertEquals(.0004, a.massKg(Component.SALT), 1e-16);
        assertEquals(a.initial().advance(500).totals(), b.initial().advance(500).totals());
    }

    @Test void oneCellAgainstAnalyticRcAndForwardEuler() {
        double dt = .02;
        var cfg = new Setup(.02,.01,.23,1,dt,10,new Boundary(20,200),SEALED);
        var layer = new HeatingLayer(LAW, cfg);
        double tau = 920 * .01 * (BUTTER.specificHeatJPerKgK() + .811*1000) * (1./200 + .005/.23);
        var s = layer.initial().advance(10000);
        assertEquals(20 - 10 * StrictMath.pow(1 - dt/tau, 10000), s.cell(0).temperatureC(), 1e-11);
        assertEquals(20 - 10 * StrictMath.exp(-200/tau), s.cell(0).temperatureC(), .0001);
    }
}
