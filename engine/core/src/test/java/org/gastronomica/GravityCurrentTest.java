package org.gastronomica;

import org.junit.jupiter.api.Test;
import org.gastronomica.oil.OilTransfer.Oil;
import static org.junit.jupiter.api.Assertions.*;

class GravityCurrentTest {
    private GravityCurrent channel(double h) {
        return new GravityCurrent(new Oil(900,.02),.002,.1,2010,90,h);
    }

    @Test void dryAndStableUniformLimits() {
        var dry=channel(20).initial(new double[2],new double[2]).advance(.5,100);
        assertEquals(0,dry.massKg());
        assertEquals(0,dry.heatJ());
        assertThrows(IllegalStateException.class,()->dry.temperatureC(0));
        var wet=channel(20).initial(new double[]{.001,.001},new double[]{60,60}).advance(.001,1000);
        assertEquals(.001,wet.depthM(1));
        assertEquals(90-30*StrictMath.exp(-20/(900*2010*.001)),wet.temperatureC(0),1e-10);
        assertEquals(0,wet.dissipationJ());
    }

    @Test void conservativeSymmetricFlowAndHeat() {
        for (int h:new int[]{0,100}) {
            double[] d={0,0,.001,.0005,.001,0,0};
            var s=channel(h).initial(d,new double[]{0,0,40,80,40,0,0});
            d[2]=0;
            assertEquals(.001,s.depthM(2));
            var end=s.advance(.001,300);
            for (int i=0;i<7;i++) {
                assertEquals(end.depthM(i),end.depthM(6-i),1e-16);
                assertTrue(end.depthM(i)>0 && end.depthM(i)<.001);
                assertTrue(end.temperatureC(i)>=40 && end.temperatureC(i)<=90);
                assertEquals(end.depthM(i),s.advance(.001,90).advance(.001,210).depthM(i));
            }
            assertEquals(s.massKg(),end.massKg(),1e-16);
            assertTrue(end.dissipationJ()>0);
            assertEquals(s.potentialJ()-end.potentialJ(),end.dissipationJ(),1e-16);
            assertEquals(s.energyJ()+end.heatJ(),end.energyJ(),1e-10);
        }
    }

    @Test void dryTemperatureCannotInfluenceEitherDonor() {
        for (double placeholder : new double[]{0,20,100}) {
            var m=channel(0);
            var d=new double[]{.001,0,.0001};
            var same=m.initial(d,new double[]{0,placeholder,0}).advance(.001,1);
            var split=m.initial(d,new double[]{20,placeholder,80}).advance(.001,1);
            assertEquals(0,same.temperatureC(1));
            assertEquals(20+60./10001,split.temperatureC(1),1e-13);
        }
    }

    @Test void noUnstableOrInvalidFields() {
        var m=channel(1);
        assertThrows(IllegalArgumentException.class,()->m.initial(new double[]{.001,-1},new double[2]));
        assertThrows(IllegalArgumentException.class,()->m.initial(new double[]{.001,.001},new double[3]));
        var s=m.initial(new double[]{.001,0},new double[]{10,0});
        assertThrows(IllegalArgumentException.class,()->s.advance(Math.nextUp(s.maxStepS()),1));
        assertEquals(0,s.timeS());
    }
}
