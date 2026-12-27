package org.gastronomica;

import org.junit.jupiter.api.Test;
import java.util.*;
import static java.lang.StrictMath.*;
import static org.junit.jupiter.api.Assertions.*;

final class WokExperimentTest {
    @Test void uniformEquilibriumAndSymmetricStencil() {
        var w=new WokExperiment(true,true,22);
        for(int i=0;i<60;i++)w.advance(0,"rest");
        for(double t:w.shell.t)assertEquals(22,t,1e-10);
        for(int i=0;i<60;i++)w.advance(1500,"rest");
        var s=w.shell;
        for(int i=0;i<s.n;i++)assertEquals(s.t[i/s.ns*s.ns],s.t[i],1e-9);
        assertEquals(1500,s.supplyJ,1e-9);
        assertTrue(s.peak>s.minimum);
        assertEquals(0,w.snapshot().stats().get("residualJ"),1e-7);
    }
    @Test void shellConductionCancelsAndMatchesTwoCellFlux() {
        var s=new HeatedShell(.18,0,.0015,12,24,true,22);
        int k=6*s.ns;
        s.t[k]=120; s.energy[k]=s.steelKg[k]*HeatedShell.sensible(120);
        double energy=Arrays.stream(s.energy).sum(), cold=s.energy[k+1];
        double h=2/(1/(54-.0333*120)+1/(54-.0333*22));
        double flux=h*.0015/(6.5*s.da)*98;
        s.step(.002,0,0);
        assertEquals(energy+s.environmentJ,Arrays.stream(s.energy).sum(),1e-8);
        assertEquals(flux*.002,s.energy[k+1]-cold,1e-11);
        assertEquals(s.t[k+s.ns-1],s.t[k+1],1e-11);
        assertTrue(s.maxFourier<1);
    }
    @Test void filmDescendsAndCarriesSensibleHeat() {
        var w=new WokExperiment(true,true,170);
        w.addOil(12);
        double r=w.snapshot().stats().get("oilRadius");
        for(int i=0;i<240;i++)w.advance(0,"rest");
        Map<String,Double> m=w.snapshot().stats();
        assertTrue(m.get("oilRadius")<r);
        assertEquals(12,m.get("oilG"),1e-9);
        assertTrue(Arrays.stream(w.shell.oil).allMatch(x->x>=0));
        assertEquals(0,m.get("residualJ"),1e-6);
        assertEquals(0,m.get("residualG"),1e-10);
        assertThrows(IllegalStateException.class,()->w.addOil(1));
    }
    @Test void localThermalResponseAndChronology() {
        var w=new WokExperiment(false,true,185);
        w.insert();
        w.advance(0,"rest");
        var m=w.snapshot().stats();
        assertTrue(m.get("contactJ")>0);
        assertTrue(m.get("foodC")>8);
        assertEquals(1,m.get("contact"));
        assertTrue(w.shell.t[0]<w.shell.t[w.shell.n-1]);
        assertThrows(IllegalStateException.class,w::insert);
        assertEquals(0,m.get("residualJ"),1e-6);
    }
    @Test void zeroContactWithHotVesselCannotHeatByConduction() {
        var w=new WokExperiment(true,true,210);
        w.insert();
        for(var p:w.load.pieces){p.body.contact=false;p.body.airborne=true;p.body.y+=.01;}
        w.load.exchange(w.shell,1./60);
        assertEquals(0,Arrays.stream(w.shell.take).sum());
        for(var p:w.load.pieces)assertEquals(0,p.heatJ);
    }
    @Test void movementCannotRewriteFoodHistory() {
        var w=new WokExperiment(true,true,175);
        w.insert();
        for(int i=0;i<60;i++)w.advance(1000,"rest");
        var p=w.load.pieces[45];
        var state=p.food.observe();
        var handle=p.food.cells[0];
        for(int i=1;i<=300;i++)w.load.move(1./300,BowlMotion.toss(i/300.),null);
        assertSame(handle,p.food.cells[0]);
        assertEquals(state,p.food.observe());
        assertTrue(p.body.travel>.01);
    }
    @Test void replayAndDetachedFrames() {
        var a=new WokExperiment(true,true,160);
        var b=new WokExperiment(true,true,160);
        for(var s:List.of(a,b)){
            s.addOil(12);s.insert();
            for(String cmd:List.of("stir","toss"))for(int i=0;i<180;i++)s.advance(1100,cmd);
        }
        var f=a.snapshot();var g=b.snapshot();
        assertEquals(f.stats(),g.stats());
        assertArrayEquals(f.parcels(),g.parcels());
        assertArrayEquals(f.steel(),g.steel());
        Arrays.fill(g.parcels(),0);
        assertArrayEquals(f.parcels(),b.snapshot().parcels());
        assertTrue(f.stats().get("airS")>0);
        assertTrue(f.stats().get("onS")<6);
        assertTrue(f.stats().get("turns")>0);
        assertEquals(0,f.stats().get("residualJ"),1e-5);
        assertEquals(0,f.stats().get("residualG"),1e-8);
    }
    @Test void thermalSolutionIgnoresVisualLabels() {
        var a=new WokExperiment(true,true,150);
        var b=new WokExperiment(true,true,150);
        a.insert(); b.insert();Arrays.fill(b.kind,3);
        for(int i=0;i<40;i++){a.advance(0,"stir");b.advance(0,"stir");}
        var f=a.snapshot();var g=b.snapshot();
        assertArrayEquals(f.steel(),g.steel());
        for(int i=0;i<f.parcels().length;i++)if(i%20!=6)assertEquals(f.parcels()[i],g.parcels()[i]);
    }
    @Test void invalidCommandsAndUnstableGridFail() {
        var w=new WokExperiment(true,false,100);
        assertThrows(IllegalArgumentException.class,()->w.advance(-1,"rest"));
        assertThrows(IllegalArgumentException.class,()->w.advance(500,"shuffle"));
        assertThrows(IllegalArgumentException.class,()->w.addOil(Double.NaN));
        w.advance(0,"toss");
        assertThrows(IllegalArgumentException.class,()->w.advance(0,"rest"));
        var s=new HeatedShell(.1,.02,.0015,32,64,true,22);
        assertThrows(IllegalArgumentException.class,()->s.step(.02,0,0));
    }
}
