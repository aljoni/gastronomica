package org.gastronomica;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.gastronomica.BatterColumn.*;

class BatterColumnTest {
    private static Mixture feed() {
        var c=Ingredients.builtIn();
        return new Mixture().add(c.get("egg"),.015,30).add(c.get("flour"),.009,30)
                .add(c.get("milk"),.012,30);
    }
    private static BatterColumn projection(Mixture m,Response law) {
        return new BatterColumn(m,.003,8,Transport.defaults(),MoistureMaterial.defaults(),law);
    }

    @Test void twoPhaseDensityRejectsNegativeVoid() {
        assertEquals(.1,inferredGasFraction(900.12,1000,1.2),1e-12);
        assertEquals(0,inferredGasFraction(1000,1000,1.2));
        assertThrows(IllegalArgumentException.class,()->inferredGasFraction(1100,1000,1.2));
        assertThrows(IllegalArgumentException.class,()->inferredGasFraction(1000,1000,1000));
    }
    @Test void projectionRejectsIceAndActiveCulture() {
        var c=Ingredients.builtIn();
        var m=new Mixture().add(c.get("egg"),.02,-15);
        assertThrows(IllegalArgumentException.class,()->projection(m,Response.RELAXED));
        assertThrows(IllegalArgumentException.class,()->projection(feed().add(c.get("yeast"),.001,22),Response.LOCKED));
    }
    @Test void openDryingChangesSubsequentMoistureAndHeatWithoutOverfillingCells() {
        var m=feed();
        var start=m.save();
        var a=projection(m,Response.RELAXED);
        var b=projection(m,Response.LOCKED);
        assertEquals(condensedM3(m.observe()),a.observe().geometry().volumeM3(),1e-18);
        for(int t=0;t<120;t++) {
            var high=Boundary.air(160,12,.9,.012,1500);
            for(var body:new BatterColumn[]{a,b}) {
                body.step(.5,Boundary.contact(180,100),high);
                var p=body.observe();
                assertEquals(0,p.balance().residualKg(),1e-11);
                assertEquals(0,p.balance().residualJ(),1e-5);
                for(var cell:p.cells()) assertTrue(condensedM3(cell.food())<=cell.volumeM3()+1e-18);
            }
        }
        assertTrue(a.observe().geometry().volumeM3()<b.observe().geometry().volumeM3());
        assertTrue(a.observe().cells().stream().allMatch(x->x.porosity()<1e-12));
        assertNotEquals(a.observe().meanC(),b.observe().meanC(),1e-5);
        assertNotEquals(a.observe().waterKg(),b.observe().waterKg(),1e-9);
        assertArrayEquals(start,m.save());
    }
    @Test void badStepLeavesBothTransportAndGeometryIntact() {
        var a=projection(feed(),Response.HEAT_SET);
        a.step(.25,Boundary.contact(110,85),Boundary.insulated());
        var before=a.observe();
        double lock=a.support(4);
        assertThrows(IllegalArgumentException.class,()->a.step(2,Boundary.insulated(),Boundary.insulated()));
        assertEquals(before,a.observe());
        assertEquals(lock,a.support(4));
    }
}
