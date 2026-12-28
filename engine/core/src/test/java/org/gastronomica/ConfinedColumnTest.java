package org.gastronomica;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import org.gastronomica.ConfinedColumn.*;

class ConfinedColumnTest {
    final Law linear=new Law(.8,1000,0,.0001,0);
    final Law nonlinear=new Law(.941,40000,7,9.78e-12,18.72);
    final Receiver sink=new Receiver(0,0,0);
    final Receiver chamber=new Receiver(.0004,.1,100);
    ConfinedColumn single(Receiver r){
        return new ConfinedColumn(1,1,new Law[]{linear},r,false);
    }
    @Test void stressDerivatives(){
        for(Law l:new Law[]{linear,nonlinear}) for(double e:new double[]{.00001,.04,.18,.4}){
            double h=1e-7;
            assertEquals(l.tangent(e),(l.stress(e+h)-l.stress(e-h))/(2*h),l.tangent(e)*2e-8);
            assertEquals(l.stress(e),(l.potential(e+h)-l.potential(e-h))/(2*h),l.stress(e)*2e-8);
        }
    }
    @Test void singleLinearExactUpdate(){
        var c=single(sink);
        var s=c.advance(c.start(),5,100,0);
        // v e = dt g (100 - 1000 e), g = 2e-4
        assertEquals(.05,s.state().at(0),1e-14);
        assertEquals(.01,s.drain(),1e-15);
        assertEquals(5,s.state().work(),1e-14);
        assertEquals(1.25,c.energy(s.state()),1e-14);
        assertEquals(1.25,s.state().integrationLoss(),1e-14);
        assertEquals(2.5,s.state().drag(),1e-14);
    }
    @Test void finiteStorageEquilibriumAndReturn(){
        var c=single(chamber);
        var s=c.start();
        for(int i=0;i<100;i++) s=c.advance(s,1,100,0).state();
        assertEquals(100/(1+1000*.0004),s.pressure(),1e-9);
        assertEquals(0,s.bath());
        assertEquals(0,c.residual(s),1e-12);
        assertTrue(c.advance(s,1,50,0).rate()[1]<0);
    }
    @Test void independentBranch(){
        var c=single(chamber);
        var a=c.advance(c.start(),.5,50,.00001);
        double e=a.state().at(0);
        a.state().compression()[0]=.75;
        assertEquals(e,a.state().at(0));
        var b=c.advance(a.state(),.5,50,0);
        assertNotEquals(c.advance(a.state(),.5,50,.00001).state().pressure(),b.state().pressure());
        assertArrayEquals(b.rate(),c.advance(a.state(),.5,50,0).rate());
        assertEquals(0,c.residual(b.state()),1e-15);
    }
    @Test void layerBalances(){
        var c=new ConfinedColumn(.004,.0001,new Law[]{nonlinear,nonlinear,
                  new Law(.85,50000,5,8e-12,11)},new Receiver(2e-12,3e-8,1e12),true);
        var s=c.start();
        for(int i=0;i<1000;i++){
            var a=c.advance(s,.25,i<500?7500:2900,1e-13);
            for(int j=0;j<3;j++) assertEquals(4e-7/3*(a.state().at(j)-s.at(j)),
                    .25*(a.rate()[j+1]-a.rate()[j]),3e-20);
            s=a.state();
            assertEquals(0,c.residual(s),1e-17);
            assertEquals(s.work(),c.energy(s)+s.integrationLoss()+s.drag(),1e-13);
        }
    }
    @Test void incrementalFlowAndPressureAgree(){
        for(boolean open:new boolean[]{true,false}){
            var c=new ConfinedColumn(.004,.0001,new Law[]{nonlinear,nonlinear,
                        new Law(.85,50000,5,8e-12,11)},open?sink:new Receiver(2e-12,3e-8,1e12),true);
            var a=c.start();
            var b=c.start();
            for(int i=0;i<1440;i++){
                double load=i<640?7500:2900,g=open?0:1e-13;
                var s=c.advance(a,.25,load,g);
                var t=c.advanceMixed(b,.25,load,g);
                a=s.state();
                b=t.state();
                assertArrayEquals(a.compression(),b.compression(),1e-11);
                assertArrayEquals(s.rate(),t.rate(),1e-17);
                assertEquals(a.pressure(),b.pressure(),1e-6);
                assertEquals(0,c.residual(b),1e-16);
                assertEquals(b.work(),c.energy(b)+b.drag()+b.integrationLoss(),1e-13);
            }
        }
    }
    @Test void fineIncrementConservesWithShallowFront(){
        var cells=new Law[5120];
        java.util.Arrays.fill(cells,nonlinear);
        var c=new ConfinedColumn(.004,.0001,cells,new Receiver(2e-12,3e-8,1e12),true);
        var s=c.start();
        for(int i=1;i<=32;i++) {
            var a=c.advanceMixed(s,1./32,375.*i/32,1e-13);
            assertTrue(a.maxBalanceVolume()<=4e-7/5120*2.001e-13);
            s=a.state();
            assertEquals(0,c.residual(s),1e-16);
            assertEquals(s.work(),c.energy(s)+s.drag()+s.integrationLoss(),1e-15);
        }
    }
    @Test void invalidDomain(){
        assertThrows(IllegalArgumentException.class,()->new Law(1,100,0,.01,0));
        assertThrows(IllegalArgumentException.class,()->new Receiver(0,.1,0));
        var c=single(sink);
        assertThrows(IllegalArgumentException.class,()->c.advance(c.start(),1,100,1));
        assertThrows(IllegalArgumentException.class,()->c.advance(c.start(),Double.NaN,0,0));
        assertThrows(ArithmeticException.class,()->c.advance(c.start(),1e3,2000,0));
        assertThrows(ArithmeticException.class,()->nonlinear.stress(.941));
        for(double e:new double[]{-.01,1,Double.NaN})
            assertThrows(IllegalArgumentException.class,()->new State(0,0,new double[]{e},0,0,0,0,0));
        var d=single(chamber);
        assertThrows(ArithmeticException.class,()->d.advance(new State(0,0,new double[]{0},-251,0,0,0,0),1,0,0));
    }
}
