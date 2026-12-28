package org.gastronomica;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.gastronomica.ThermalJoint.*;
import static org.junit.jupiter.api.Assertions.*;
import static java.lang.StrictMath.*;

class ThermalJointTest {
    static final Law IDEAL=new Law(250,250,0,0,.026,.6);
    static final Law ROUGH=new Law(1000,500,50e-6,2e-6,.026,.6);

    @Test void solidAndInsulatedLimits(){
        var closed=evaluate(ROUGH,List.of(new Patch(.1,0,1,.5)));
        assertEquals(100,closed.solidWK());
        assertEquals(0,closed.gasM3()+closed.liquidM3());
        var off=evaluate(new Law(0,0,0,0,.026,.6),List.of(new Patch(.1,0,.2,.5)));
        assertEquals(0,off.totalWK());
        assertEquals(20,off.exchange(100,1,20,1,30).secondC());
    }
    @Test void gasConductanceIncludesSeriesResistanceAndJumpButNotInGasVolume(){
        var r=evaluate(ROUGH,List.of(new Patch(.005,52e-6,0,0)));
        assertEquals(.005/(.002+104e-6/.026),r.gasWK(),1e-14);
        assertEquals(102e-6*.005,r.gasM3(),1e-18);
        assertEquals(0,r.liquidWK()+r.solidWK());
    }
    @Test void solidThenLiquidShareAndParallelPaths(){
        var r=evaluate(ROUGH,List.of(new Patch(.004,0,.25,1./3)));
        assertEquals(1,r.solidWK(),1e-15);
        assertEquals(.002/(.002+52e-6/.026),r.gasWK(),1e-15);
        assertEquals(.001/(.002+50e-6/.6),r.liquidWK(),1e-15);
        assertEquals(50e-9,r.liquidM3(),1e-20);
        assertEquals(100e-9,r.gasM3(),1e-20);
        assertEquals(r.totalWK(),.004*r.meanWm2K(),1e-15);
    }
    @Test void equalMeanOpeningsHaveDifferentConductances(){
        double y=.026/250;
        var bimodal=evaluate(IDEAL,List.of(new Patch(.5,0,1,0),new Patch(.5,2*y,0,0)));
        var uniform=evaluate(IDEAL,List.of(new Patch(1,y,0,0)));
        assertEquals(bimodal.gasM3(),uniform.gasM3());
        assertEquals(125,uniform.totalWK(),1e-12);
        assertEquals(500./3,bimodal.totalWK(),1e-12);
    }
    @Test void linearWedgeQuadratureApproachesLogMean(){
        double d=.001, exact=.026/d*log1p(250*d/.026);
        double previous=Double.POSITIVE_INFINITY;
        for(int n:new int[]{16,32,64,128,256,512}){
            var patches=new ArrayList<Patch>();
            for(int i=0;i<n;i++)patches.add(new Patch(1./n,d*(i+.5)/n,0,0));
            var r=evaluate(IDEAL,patches);
            double error=abs(r.meanWm2K()-exact);
            assertTrue(error<.275*previous);
            assertEquals(.5*d,r.gasM3(),1e-17);
            previous=error;
        }
        assertTrue(previous<.0004);
    }
    @Test void exactTransientConservesHeatAcrossReversalAndPartition(){
        var r=evaluate(IDEAL,List.of(new Patch(.004,0,1,0)));
        var a=r.exchange(80,4,20,6,3);
        assertEquals(60*exp(-1.25),a.firstC()-a.secondC(),1e-12);
        assertEquals((80-a.firstC())*4,a.firstToSecondJ(),1e-12);
        assertEquals((a.secondC()-20)*6,a.firstToSecondJ(),1e-12);
        assertEquals(-a.firstToSecondJ(),r.exchange(20,6,80,4,3).firstToSecondJ());
        var b=r.exchange(80,4,20,6,1);
        var c=r.exchange(b.firstC(),4,b.secondC(),6,2);
        assertEquals(a.firstC(),c.firstC(),1e-12);
        assertEquals(a.secondC(),c.secondC(),1e-12);
        assertEquals(44,r.exchange(80,4,20,6,1e5).secondC(),1e-12);
        assertTrue(r.exchange(80,4,20,6,1e-20).firstToSecondJ()>0);
    }
    @Test void structuralAmbiguityInGasOnlyCanBreakWithChangedMedium(){
        var alternative=new Law(250,500,52e-6,0,.026,.6);
        for(double y:new double[]{0,1e-6,2e-3}){
            assertEquals(IDEAL.gasH(y),alternative.gasH(y),1e-12);
            assertNotEquals(IDEAL.liquidH(y),alternative.liquidH(y),1e-3);
        }
    }
    @Test void rejectsUnsupportedInputs(){
        assertThrows(IllegalArgumentException.class,()->new Patch(1,1e-8,.01,0));
        assertThrows(IllegalArgumentException.class,()->new Patch(1,-1e-9,0,0));
        assertThrows(IllegalArgumentException.class,()->new Patch(0,0,0,0));
        assertThrows(IllegalArgumentException.class,()->new Patch(1,0,0,1.1));
        assertThrows(IllegalArgumentException.class,()->new Law(100,100,0,0,0,.5));
        assertThrows(IllegalArgumentException.class,()->new Law(100,100,Double.NaN,0,.026,.5));
        assertThrows(IllegalArgumentException.class,()->evaluate(IDEAL,List.of()));
        var r=evaluate(IDEAL,List.of(new Patch(.1,0,1,0)));
        assertThrows(IllegalArgumentException.class,()->r.exchange(1,10,2,0,4));
        assertThrows(IllegalArgumentException.class,()->r.exchange(1,10,2,10,-1));
    }
}
