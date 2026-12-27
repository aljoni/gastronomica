package org.gastronomica.forming;

import org.junit.jupiter.api.Test;
import java.util.List;
import static java.lang.StrictMath.*;
import static org.junit.jupiter.api.Assertions.*;
import org.gastronomica.forming.ShearSpectrum.Mode;

class ShearSpectrumTest {
    final ShearSpectrum model = new ShearSpectrum(List.of(new Mode(.05,20000),new Mode(5,10000)));
    @Test void oneModeCrossoverAndStep() {
        var m = new ShearSpectrum(List.of(new Mode(2,300)));
        assertEquals(new ShearSpectrum.Moduli(150,150), m.response(.5));
        assertEquals(new ShearSpectrum.Moduli(0,0), m.response(0));
        assertEquals(300,m.response(Double.MAX_VALUE).storagePa());
        assertEquals(150,m.relaxationPa(2*log(2)),1e-12);
        assertEquals(150e-4,m.restore(1e-4).ramp(0,2*log(2)).end().stressPa(),1e-14);
        assertEquals(300, m.relaxationPa(0));
    }
    @Test void relaxationAndMemoryIsolation() {
        double[] start = {.0001,.0001};
        var s = model.restore(start);
        start[0] = 0;
        s.elasticShear()[1] = 0;
        assertEquals(3,s.stressPa());
        double last = 3;
        for (double t=.01;t<100;t*=1.5) {
            var h=s.ramp(0,t);
            assertTrue(h.end().stressPa()<last);
            assertEquals(0,h.workJm3());
            assertEquals(s.storedJm3(),h.dissipatedJm3()+h.end().storedJm3(),1e-18);
            last=h.end().stressPa();
            assertEquals(model.relaxationPa(t)*.0001,last,1e-15);
        }
    }
    @Test void splitRampIncludingWork() {
        var s=model.restore(-1e-4,2e-5);
        var a=s.ramp(.0002,.7);
        var b=s.ramp(.00008,.28);
        var c=b.end().ramp(.00012,.42);
        assertEquals(a.end().stressPa(),c.end().stressPa(),1e-14);
        assertEquals(a.workJm3(),b.workJm3()+c.workJm3(),1e-18);
        assertEquals(a.dissipatedJm3(),b.dissipatedJm3()+c.dissipatedJm3(),1e-18);
        assertEquals(c.end().stressPa(),model.restore(c.end().elasticShear()).stressPa());
    }
    @Test void signedLoadingPassiveAcrossTimescales() {
        for (int k=-16;k<=12;k++) for(double f:new double[]{.995,1.,1.005,2.}) {
            double dt=f*pow(10,k);
            var s=model.restore(1e-4,-1e-4);
            for(double dg:new double[]{-1e-4,1e-4,1e-4,0.,-2e-4}) {
                var h=s.ramp(dg,dt);
                assertTrue(h.dissipatedJm3()>=0);
                assertEquals(h.workJm3(),h.end().storedJm3()-s.storedJm3()+h.dissipatedJm3(),1e-16);
                s=h.end();
            }
        }
    }
    @Test void exactRampAndIntegratedWork() {
        var s=new ShearSpectrum(List.of(new Mode(.2,1000))).relaxed();
        var a=s.ramp(1e-4,.2);
        assertEquals(.1*(1-exp(-1)),a.end().stressPa(),1e-15);
        assertEquals(1e-5*exp(-1),a.workJm3(),1e-18);
        assertEquals(1e-5*(-.5+2/exp(1)-.5/exp(2)),a.dissipatedJm3(),1e-18);
    }
    @Test void optionalElasticPlateauAndSuperposition() {
        var mixed = new ShearSpectrum(List.of(Mode.spring(800),new Mode(.5,1200)));
        assertEquals(new ShearSpectrum.Moduli(800,0),mixed.response(0));
        assertEquals(new ShearSpectrum.Moduli(1400,600),mixed.response(2));
        assertEquals(800,mixed.relaxationPa(1e6));
        var h=mixed.relaxed().ramp(.0002,.2).end().ramp(0,100);
        assertEquals(.16,h.end().stressPa(),1e-15);
        assertEquals(.000016,h.end().storedJm3(),1e-18);
        var first=mixed.relaxed().ramp(.0001,.2).end().ramp(0,1);
        var second=mixed.relaxed().ramp(0,.2).end().ramp(-.0002,1);
        var both=mixed.relaxed().ramp(.0001,.2).end().ramp(-.0002,1);
        assertEquals(first.end().stressPa()+second.end().stressPa(),both.end().stressPa(),1e-15);
    }
    @Test void rejectInconsistentStateOrInput() {
        assertThrows(IllegalArgumentException.class,()->new Mode(-1,3));
        assertThrows(IllegalArgumentException.class,()->new Mode(1,-3));
        assertThrows(IllegalArgumentException.class,()->new ShearSpectrum(List.of(new Mode(1,0))));
        assertThrows(IllegalArgumentException.class,()->model.restore(1));
        assertThrows(IllegalArgumentException.class,()->model.restore(1,Double.NaN));
        assertThrows(IllegalArgumentException.class,()->model.response(-1));
        assertThrows(IllegalArgumentException.class,()->model.relaxationPa(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class,()->model.relaxed().ramp(0,0));
        assertThrows(IllegalArgumentException.class,()->model.relaxed().ramp(Double.NaN,1));
        assertThrows(UnsupportedOperationException.class,()->model.modes().clear());
    }
}
