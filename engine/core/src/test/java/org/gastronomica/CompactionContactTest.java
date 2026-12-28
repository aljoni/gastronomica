package org.gastronomica;

import java.util.List;
import org.gastronomica.CompactionContact.Press;
import org.gastronomica.CompactionContact.Thermal;
import org.gastronomica.LipidHeating.Knot;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CompactionContactTest {
    private static final Ingredient MATERIAL=Ingredients.builtIn().get("butter");
    private static final LipidHeating PATH=new LipidHeating(MATERIAL,"piecewise",
            List.of(new Knot(10,.25,0),new Knot(20,0,20000),new Knot(60,0,20000)));

    private static Press drive(double mobility,double beta,double limit) {
        return new Press(1000,1e5,500,mobility,beta,.02,.15,900,limit);
    }
    private static Thermal wall(double from,double to) {
        return new Thermal(.020,.001,from,to,100,10,false);
    }
    @Test void isothermalMidpoint() {
        var s=new CompactionContact(PATH,wall(20,20),drive(1e-7,0,.02),1).initial();
        var end=s.advance(100);
        assertEquals(1000*Math.pow(.995/1.005,100),end.pressurePa(),1e-9);
        assertEquals(0,end.workResidualJ(),1e-17);
        assertEquals(0,end.heatResidualJ(),1e-12);
        assertEquals(0,end.plasticStrain());
        assertEquals(end.exportedKg(),900*(s.areaM2()-end.areaM2())*.001,1e-17);
        assertEquals(0,s.advance(0).strain());
    }

    @Test void sealedHeatingAndBound() {
        var s=new CompactionContact(PATH,wall(10,60),drive(0,5e-8,.02),1).initial();
        var end=s.advance(500);
        assertTrue(end.temperatureC()>20 && end.temperatureC()<end.plateC());
        assertTrue(end.plateC()<60);
        assertEquals(0,end.crystalKg());
        assertEquals(s.areaM2(),end.areaM2());
        assertEquals(s.connectedKg(),end.connectedKg());
        assertEquals(0,end.heatResidualJ(),1e-9);
        assertEquals(0,end.exportedKg());
        assertEquals(1000,end.pressurePa());
    }

    @Test void heatingShortensAndYields() {
        var s=new CompactionContact(PATH,wall(10,60),drive(1e-7,5e-8,.02),.25).initial();
        var end=s.advance(1200);
        assertEquals(end.exportedKg(),s.advance(403).advance(797).exportedKg());
        assertEquals(end.temperatureC(),s.advance(403).advance(797).temperatureC());
        assertTrue(end.hydraulicJ()>0 && end.elasticJ()>0 && end.slipJ()>0);
        assertTrue(end.conductanceWPerK()<s.conductanceWPerK());
        assertEquals(0,end.workResidualJ(),1e-16);
        assertEquals(0,end.heatResidualJ(),1e-9);
        assertEquals(0,end.lipidResidualKg(),1e-15);
        assertTrue(end.carriedJ()>2010*10*end.exportedKg());
        assertTrue(end.carriedJ()<2010*end.temperatureC()*end.exportedKg());
    }

    @Test void refuseBeforeExhaustion() {
        var s=new CompactionContact(PATH,wall(10,60),drive(1e-7,0,.001),.5).initial();
        assertThrows(ArithmeticException.class,()->s.advance(1200));
        assertThrows(IllegalArgumentException.class,()->s.advance(-1));
        assertEquals(0,s.exportedKg());
        assertThrows(IllegalArgumentException.class,()->new CompactionContact(
                PATH,wall(10,60),drive(1e-7,0,.02),500));
        assertThrows(IllegalArgumentException.class,()->new CompactionContact(
                PATH,wall(10,60),drive(1,0,.02),1));
        assertThrows(IllegalArgumentException.class,()->new CompactionContact(
                PATH,wall(10,60),new Press(0,1e5,0,0,0,0,.9,900,.02),1));
        assertThrows(IllegalArgumentException.class,()->new CompactionContact(
                PATH,wall(10,65),drive(0,0,.02),1));
    }
}
