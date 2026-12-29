package org.gastronomica;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.gastronomica.LipidHeating.Knot;

class ThermalArrayTest {
    private static ThermalArray fixture(double initial, double step, double h) {
        return new ThermalArray(new ThermalArray.Setup(2,2,2,.001,step,1000,2000,.2,initial,
                List.of(new Knot(10,.75,0),new Knot(20,.5,5000),new Knot(35,.125,20000)),
                List.of(h,0.,0.,h)));
    }

    @Test void exactThermalEquilibriumAndFirstStep() {
        var a = fixture(10,1,100);
        a.advance(10,0);
        assertEquals(10,a.frame().ledger().meanC());
        a.advance(20,0);
        var f = a.frame();
        double q = 1e-6 * 10 / (.01 + .001/.4);
        assertEquals(q * 2,f.ledger().bathJ(),1e-17);
        assertEquals(f.ledger().bathJ(),f.ledger().bathInJ());
        assertEquals(0,f.ledger().bathOutJ());
        assertEquals(10 + q / (1e-6 * 2500),f.state(0).temperatureC(),1e-13);
        assertEquals(10,f.state(1).temperatureC());
        assertEquals(10,f.state(4).temperatureC());
    }

    @Test void repeatedWithdrawalsAndImmutableRestart() {
        var a = fixture(20,.1,80);
        a.advance(20,.5);
        var first = a.frame();
        var b = first.resume();
        for (var run : List.of(a,b)) {
            run.advance(20,.5);
            assertEquals(3e-6,run.frame().ledger().removedKg(),1e-19);
            for (int i=0; i<100; i++) run.advance(i<50 ? 13 : 34,0);
        }
        var f = a.frame();
        assertEquals(1,first.tick());
        assertEquals(2e-6,first.ledger().removedKg(),1e-19);
        assertEquals(f.ledger(),b.frame().ledger());
        assertTrue(f.ledger().bathInJ()>0 && f.ledger().bathOutJ()>0);
        assertEquals(f.ledger().bathJ(),f.ledger().bathInJ()-f.ledger().bathOutJ(),1e-14);
        assertEquals(0,f.ledger().massErrorKg(),1e-18);
        assertEquals(0,f.ledger().heatErrorJ(),1e-13);
        for (int j=0; j<3; j++) {
            double total=0;
            for (int i=0; i<8; i++) total+=f.state(i).removedKg(j);
            assertEquals(total,b.frame().removedKg(j),1e-19);
        }
    }

    @Test void simultaneousOppositeBathFluxes() {
        var a=new ThermalArray(new ThermalArray.Setup(2,2,2,.001,1,1000,2000,.2,10,
                List.of(new Knot(10,.75,0),new Knot(20,.5,5000),new Knot(35,.125,20000)),
                List.of(100.,10.,0.,0.)));
        a.advance(20,0);
        var first=a.frame();
        // The first cell is now hotter than the next bath, the second colder.
        double bath=10.2;
        assertTrue(first.state(0).temperatureC()>bath && first.state(1).temperatureC()<bath);
        double inward=1e-6*(bath-first.state(1).temperatureC())/(.1+.001/.4);
        double outward=1e-6*(first.state(0).temperatureC()-bath)/(.01+.001/.4);
        a.advance(bath,0);
        var l=a.frame().ledger();
        assertEquals(inward,l.bathInJ()-first.ledger().bathInJ(),1e-17);
        assertEquals(outward,l.bathOutJ(),1e-17);
        assertEquals(l.bathJ(),l.bathInJ()-l.bathOutJ(),1e-17);
    }

    @Test void failedInterventionIsAtomic() {
        assertThrows(IllegalArgumentException.class, () -> fixture(35,10,100));
        var a = fixture(35,1,100);
        var old = a.frame();
        assertThrows(IllegalArgumentException.class, () -> a.advance(20,1)); // CFL after depletion
        assertThrows(IllegalArgumentException.class, () -> a.advance(35.01,0));
        assertThrows(IllegalArgumentException.class, () -> a.advance(10,Double.NaN));
        assertEquals(old.tick(),a.frame().tick());
        assertEquals(old.ledger(),a.frame().ledger());
        a.advance(20,.5);
        var b=old.resume();
        b.advance(20,.5);
        assertEquals(b.frame().ledger(),a.frame().ledger());
    }
}
