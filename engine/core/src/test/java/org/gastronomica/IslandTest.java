package org.gastronomica;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.gastronomica.IslandRig.Gate.*;

class IslandTest {
    @Test void closedContactKeepsEverything() {
        for (var gate : new IslandRig.Gate[]{CLOSED, OPEN}) {
            var r = new IslandRig(2,12,true,true,false,1,false);
            r.advance(90,55,0,0,gate,gate==OPEN?0:IslandRig.ACCESS,0,.25);
            assertEquals(0,r.film().mass());
            assertEquals(-1,r.firstRelease());
            assertTrue(r.body().mobileKg(0)>0);
            r.audit();
        }
    }
    @Test void rotationAndJointSupply() {
        var a=new IslandRig(3,18,true,true,false,1,false);
        var b=IslandRig.restore(a.checkpoint());
        a.advance(100,55,.5,0,OPEN,IslandRig.ACCESS,0,.25);
        b.advance(100,55,0,.5,OPEN,IslandRig.ACCESS,0,.25);
        assertTrue(a.sideKg(0)>a.sideKg(2));
        assertEquals(a.sideKg(0),b.sideKg(1),1e-15);
        for(int k=0;k<324;k++){
            int j=k/18+18*(k%18);
            assertEquals(a.film().mass(k),b.film().mass(j),1e-15);
            assertEquals(a.plate(k),b.plate(j),1e-10);
        }
    }
    @Test void aSweptStripDisplacesOnlyOneNeighbour() {
        var f=new IslandFilm(30,true,false);
        int k=15*30+20;
        double kg=1e-6;
        f.add(k,.25*kg,.75*kg,.090);
        f.move(-.001);
        assertEquals(.5*kg,f.mass(k),1e-20);
        assertEquals(.5*kg,f.mass(k+1),1e-20);
        assertEquals(.375*kg,f.origin1(k+1),1e-20);
        assertEquals(.045,f.enthalpy(k+1),1e-15);
        assertEquals(f.lift()+f.wallWork(),f.gravity(),1e-18);
        f.move(-.002);
        assertTrue(f.blocked(k));
        assertEquals(0,f.mass(k));
        assertEquals(kg,f.mass(k+1),1e-20);
        f.move(-.001);
        assertEquals(0,f.mass(k));
        assertEquals(.090,f.enthalpy(),1e-15);
    }
    @Test void twoOrthogonalSweepsShareCorner() {
        var f=new IslandFilm(30,false,false);
        int k=20*30+20;
        f.add(k,1e-6,0,.09);
        f.move(-.001);
        assertEquals(.75e-6,f.mass(k),1e-20);
        assertEquals(.125e-6,f.mass(k+1),1e-20);
        assertEquals(.125e-6,f.mass(k+30),1e-20);
    }
    @Test void lockedBedHasNoLateralExchange() {
        var f=new IslandFilm(30,true,false);
        int k=15*30+20;
        f.add(k,1e-6,0,.09);
        double[] t=new double[900];
        java.util.Arrays.fill(t,10);
        f.step(50,t,new double[900],1);
        assertTrue(f.pinned());
        assertThrows(ArithmeticException.class,()->f.move(-.0001));
        assertEquals(0,f.liquidMass());
        double[] x=new double[900];
        for(int i=0;i<900;i++)x[i]=f.mass(i);
        f.orient(.4,.3);
        f.step(2,t,new double[900],1);
        for(int i=0;i<900;i++)assertEquals(x[i],f.mass(i));
    }
    @Test void halfLoadConservesForceAndMoment() {
        for(int n=2;n<=7;n++){
            var s=new IslandBody(n);
            double sum=0,moment=0,d=.020/n;
            for(int a=n*(n+1)*(n+1);a<(n+1)*(n+1)*(n+1);a++){
                double area=s.eastLoadArea(a);
                sum+=area;moment+=area*d*(a%(n+1));
            }
            assertEquals(.0002,sum,1e-17);
            assertEquals(.015,moment/sum,1e-15);
        }
    }
    @Test void restorationRejectionAndRollback() {
        var r=new IslandRig(3,18,true,true,false,1,false);
        r.advance(70,55,0,0,OPEN,IslandRig.ACCESS,0,.25);
        byte[] before=r.checkpoint();
        var b=IslandRig.restore(before);
        assertThrows(IllegalArgumentException.class,()->b.advance(10,55,.4,0,OPEN,IslandRig.ACCESS,100,.25));
        assertArrayEquals(before,b.checkpoint());
        before[100]^=1;
        assertThrows(IllegalArgumentException.class,()->IslandRig.restore(before));
        for(var s:new IslandRig[]{r,b})s.advance(10,15,-.5,0,OPEN,IslandRig.ACCESS,30,.25);
        assertArrayEquals(r.checkpoint(),b.checkpoint());
        assertThrows(IllegalArgumentException.class,()->new IslandFilm(11,true,false));
    }
}
