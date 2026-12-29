package org.gastronomica;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.gastronomica.PhaseCell.*;

class PhaseCellTest {
    final Rates r = new Rates(.1, .03, 2);
    final Band start = new Band("first",2000,60000,20.,.01,0);
    final PhaseCell cell = new PhaseCell(10,35,10,List.of(start));
    @Test void isothermalAnalytic() {
        var warm = cell.hold(25,2,Path.KINETIC,r);
        assertEquals(.01*(1-Math.exp(-1)),warm.next().liquidKg(),1e-16);
        assertEquals(300+600*(1-Math.exp(-1)),warm.heatJ(),1e-11);
        var cold = warm.next().hold(10,3,Path.KINETIC,r);
        assertEquals(warm.next().liquidKg()*Math.exp(-.72),cold.next().liquidKg(),1e-16);
    }
    @Test void reversalAndDraw() {
        for (Path path : Path.values()) {
            var hot = cell.hold(35,10,path,r).next();
            var split = hot.remove(new double[]{.003});
            assertEquals(hot.energyJ(),split.packet().energyJ()+split.next().energyJ(),1e-12);
            var cold = split.next().hold(10,1,path,r).next();
            var again = cold.hold(35,1,path,r).next();
            assertEquals(.007,again.massKg(),1e-16);
            assertTrue(again.liquidKg()<=again.massKg());
            if(path==Path.ONE_WAY) assertEquals(split.next().liquidKg(),cold.liquidKg());
            if(path==Path.REVERSIBLE) assertEquals(0,cold.liquidKg());
        }
    }
    @Test void adiabaticRecalescenceAndMelting() {
        var supercooled = cell.hold(35,2,Path.REVERSIBLE,r).next().hold(10,2,Path.ONE_WAY,r).next();
        var e = supercooled.step(10,0,0,10,r);
        assertTrue(e.next().temperatureC()>10 && e.next().temperatureC()<18);
        assertEquals(supercooled.energyJ(),e.next().energyJ(),1e-11);
        // Solve 20*(T-10)+600*(T-20)/(1+T-20)=q at T=21.
        var a = cell.step(10,0,520,10,r);
        assertEquals(21,a.next().temperatureC(),1e-12);
        assertEquals(.005,a.next().liquidKg(),1e-15);
    }
    @Test void noConversionWithoutDrivingForce() {
        var liquid = cell.hold(30,1,Path.REVERSIBLE,r).next();
        var y = liquid.hold(18,2,Path.KINETIC,r).next();
        assertEquals(.01,y.liquidKg());
        assertEquals(18,y.step(18,1,0,30,r).next().temperatureC(),1e-13);
        assertEquals(15,cell.step(20,2,0,10,r).next().temperatureC(),1e-13);
    }
    @Test void repeatedMixAndSeparate() {
        var x = new PhaseCell(10,35,20,List.of(start,new Band("second",3000,0,null,0,.003)));
        var d = x.remove(new double[]{0,.001});
        var hot = d.next().hold(25,2,Path.KINETIC,r);
        var two = hot.next().remove(new double[]{.001,.001});
        assertEquals(.001,two.next().bands().getLast().liquidKg(),1e-16);
        assertEquals(.009,two.next().bands().getFirst().solidKg()+two.next().bands().getFirst().liquidKg(),1e-16);
        assertEquals(x.energyJ()+hot.heatJ(),d.packet().energyJ()+two.packet().energyJ()+two.next().energyJ(),1e-11);
        assertEquals(0,two.packet().bands().getFirst().solidKg());
    }
    @Test void exactRootsAndInvisibleDraw() {
        var edge = new PhaseCell(0,35,0,List.of(new Band("x",2000,67000,0.,.01,0)));
        var still = edge.step(0,0,0,3600,r).next();
        assertEquals(0.,still.temperatureC());
        assertEquals(0.,still.liquidKg());
        var hot = cell.hold(35,1,Path.REVERSIBLE,r).next();
        assertEquals(35.,hot.step(35,10,0,1,r).next().temperatureC());
        assertThrows(ArithmeticException.class,()->hot.remove(new double[]{1e-20}));
    }
    @Test void refuse() {
        assertThrows(IllegalArgumentException.class,()->new PhaseCell(10,35,10,List.of(start,start)));
        assertThrows(IllegalArgumentException.class,()->cell.remove(new double[]{1e-15}));
        assertThrows(IllegalArgumentException.class,()->cell.remove(new double[]{0}));
        assertThrows(IllegalArgumentException.class,()->new Rates(0,-1,0));
        assertThrows(IllegalArgumentException.class,()->cell.hold(4,1,Path.KINETIC,r));
        assertThrows(IllegalArgumentException.class,()->cell.step(90,1,0,1,r));
        assertThrows(IllegalArgumentException.class,()->cell.step(10,0,-1,1,r));
        assertThrows(IllegalArgumentException.class,()->cell.step(35,0,1e6,1,r));
        assertThrows(IllegalArgumentException.class,()->cell.step(10,1,0,Double.NaN,r));
    }
}
