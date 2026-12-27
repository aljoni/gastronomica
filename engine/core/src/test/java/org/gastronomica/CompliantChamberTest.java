package org.gastronomica;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.gastronomica.CompliantChamber.State;
import static java.lang.StrictMath.*;

/** Dimensionless checks independent of the annular release. */
class CompliantChamberTest {
    private static State geometry(double radius,double height) {
        return new State(0,radius,height,0,0,0,0,0);
    }

    @Test void offAxisForcesAreDerivativesOfNetGasWorkIncludingExternalPressure() {
        var chamber=new CompliantChamber(1.5,1.4,2,3,4,false);
        for(double r:new double[]{.8,1.16})for(double h:new double[]{.92,1.31}){
            double d=1.e-6;
            var force=chamber.forces(geometry(r,h));
            assertEquals((chamber.available(geometry(r+d,h))-chamber.available(geometry(r-d,h)))/(2*d),
                    force.radial(),1.e-9);
            assertEquals((chamber.available(geometry(r,h+d))-chamber.available(geometry(r,h-d)))/(2*d),
                    force.axial(),1.e-9);
        }
    }
    @Test void equalInitialPressureIsStationaryAndFixedSideCannotDoWork() {
        var neutral=new CompliantChamber(1,1.4,1,2,2,false);
        assertEquals(geometry(1,1).volume(),neutral.step(neutral.start(),.1).volume());
        var fixed=new CompliantChamber(1.5,1.4,1,2,2,true);
        var s=fixed.start();
        for(int i=0;i<100;i++)s=fixed.step(s,.01);
        assertTrue(s.height()>1);
        assertEquals(1,s.radius());
        assertEquals(0,s.radialWork());
        assertEquals(s.axialWork(),s.frozenAreaWork());
        assertThrows(IllegalArgumentException.class,()->fixed.step(geometry(1.01,1),.01));
        assertThrows(IllegalArgumentException.class,()->geometry(1,-.01));
    }

    private static double energyError(int n) {
        var c=new CompliantChamber(1.5,1.4,1,2,2,false);
        var s=c.start();
        for(int i=0;i<n;i++)s=c.step(s,1./n);
        assertEquals(s.height(),s.radius(),1e-14);
        assertEquals(s.axialSpeed(),s.radialSpeed(),1e-14);
        assertEquals(2*s.axialWork(),s.radialWork(),1e-14);
        assertTrue(abs(s.axialWork()-s.frozenAreaWork())>1e-4);
        assertEquals(c.available(s),s.axialWork()+s.radialWork(),.1/(n*n));
        return abs(c.kinetic(s)+c.elastic(s)-c.available(s));
    }
    @Test void matchedInertiaSharesWorkAndConvergesAtSecondOrder() {
        assertEquals(4,energyError(128)/energyError(256),.01);
    }
}
