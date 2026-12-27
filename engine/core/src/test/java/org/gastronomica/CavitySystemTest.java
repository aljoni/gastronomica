package org.gastronomica;

import org.junit.jupiter.api.Test;
import static java.lang.StrictMath.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.gastronomica.CavitySystem.*;
import static org.gastronomica.CellularSlab.*;
import static org.gastronomica.KitchenBodyTest.ROOM;

class CavitySystemTest {
    @Test void positiveSlitConductanceAndNoOvershoot() {
        double a=200000,b=90000,l=1e-9,r=2e-9;
        assertEquals(0,flow(a,b,l,r,.1,0,.02,300,1));
        double q=flow(a,b,l,r,.1,.00001,.02,300,10000);
        assertEquals(a-q/l,b+q/r,1.e-9);
        assertEquals(-q,flow(b,a,r,l,.1,.00001,.02,300,10000));
        assertEquals(l*(a-b),flow(a,b,l,Double.POSITIVE_INFINITY,.1,.00001,.02,300,10000),1.e-18);
    }
    @Test void equalStorageExactPressureRelaxation() {
        double c=1e-6/300;
        double f=flow(120000,80000,c,c,.025,1.e-5,.008,300,.25);
        double rate=2*.025*1.e-15*100000/(12*2.e-5*.008*1e-6);
        assertEquals(40000*exp(-rate*.25),40000-2*f/c,1.e-9);
    }
    @Test void sharedExteriorDoesNotJoinInternalComponents() {
        boolean[] set={true,true,false,true,true};
        var graph=new Link[]{new Link(0,1,.001),new Link(3,4,.001),new Link(1,-2,.001),new Link(3,-1,.001)};
        assertArrayEquals(new int[]{0,0,-1,3,3},groups(set,graph));
        graph[2]=new Link(1,3,.001);
        assertArrayEquals(new int[]{0,0,-1,0,0},groups(set,graph));
        assertArrayEquals(new int[]{0,1,-1,3,4},groups(set,new Link[0]));
    }
    private static CellularSlab slab() {
        var i=Ingredients.builtIn();
        var a=new CellularSlab(new Mixture().add(i.get("water"),.02,20).add(i.get("flour"),.02,20),
                new Vessel(.001,0,.03,21,100,25,.008,.85),20,8,.1,
                new Network(20,15000,5,.016,1500,0,0),Transport.defaults(),
                MoistureMaterial.defaults(),new Cavities.Law(1.e-16,1.e-8,.25,.05,50,4));
        // Manufactured aperture. Topology and gas transport only.
        a.cavities.plane()[0]=0; a.cavities.onset()[0]=.05;
        return a;
    }
    @Test void splitDoesNotRedistributeAndFlowConservesBothSpeciesAndEnergy() {
        var s=new CellularSlab[]{slab(),slab()};
        var a=s[0].cells[0]; var b=s[1].cells[0];
        a.air*=2;
        RingExchange.apply(s[0],a,0,0,0,0);
        double energy=a.storage()+b.storage(),air=a.air+b.air,v=a.vap+b.vap;
        var sys=new CavitySystem(new Law(true,.00001,0,false,1,0,0),s,.08,.002);
        assertEquals(1,sys.stats().edges());
        double p=a.p;
        sys.exchange(s,new double[]{0,.01,.02},ROOM.air(),.25);
        assertTrue(a.p<p && b.p>101325);
        assertEquals(energy,a.storage()+b.storage(),1e-11);
        assertEquals(air,a.air+b.air,1e-19);
        assertEquals(v,a.vap+b.vap,1e-19);
        double before=a.air;
        s[1].cavities.onset()[0]=b.x;
        sys.update(s);
        assertEquals(1,sys.stats().linksClosed());
        sys.exchange(s,new double[]{0,.01,.02},ROOM.air(),.25);
        assertEquals(before,a.air);
        s[1].cavities.onset()[0]=.05;
        sys.update(s);
        assertEquals(2,sys.stats().linksOpened());
        assertEquals(before,a.air);
        assertEquals(energy,a.storage()+b.storage(),1e-11);
        var blocked=new CavitySystem(new Law(true,.00001,.005,false,1,0,0),s,.08,.002);
        assertEquals(2,blocked.stats().components());
    }
    @Test void unilateralSeriesComplianceAndEnergy() {
        var a=new Pair(0,100,0,10,0,0,0,0,.01);
        assertEquals(30,a.solve(.3,0,300),1e-12);
        assertEquals(.2,a.y,1e-15);
        assertEquals(75,a.tangent(300));
        assertEquals(0,a.reaction);
        assertEquals(.04,a.cost(),1e-15);
        var b=new Pair(a.y,100,0,10,0,0,a.stress,a.energy,.01);
        assertEquals(0,b.solve(-.3,30,300),1e-12);
        assertEquals(0,b.y);
        assertEquals(10,b.reaction,1e-12);
        assertEquals(300,b.tangent(300));
        assertEquals(-.04,b.cost(),1e-15);
        assertEquals(0,b.energy,1e-15);
    }
    @Test void compressiveContactCanReleaseWithoutCarryoverReaction() {
        var a=new Pair(0,300,0,3,0,0,0,0,.001);
        a.solve(-.01,0,300);
        assertEquals(6,a.reaction);
        a.solve(.02,0,300);
        assertEquals(0,a.reaction);
        assertEquals(.005,a.y,1e-15);
    }
    @Test void neighbourAndViscosityChangeResistance() {
        var a=new Pair(0,100,40,10,60,-6,0,0,.001);
        assertEquals(36,a.solve(.28,0,300),1.e-12);
        assertEquals(.16,a.y,1.e-15);
        assertEquals(120,a.tangent(300));
        a.cost();
        assertEquals(.00128,a.energy,1e-15);
        assertEquals(-.000192,a.loadWork,1e-15);
    }
    @Test void disconnectedVentedCapNeedsSupport() {
        var a=new NormalSupport.Section(.001,.2,100000,0,0);
        assertEquals(-.2,a.assess(.01,100000).unbalancedN());
        assertEquals(.2,a.vented().stopN());
        assertEquals(0,a.vented().heightM());
        var b=a.sealed(1.002);
        assertEquals(.01,b.heightM(),1.e-14);
        assertEquals(0,b.stopN());
        assertEquals(200,b.gaugePa(),1.e-9);
        assertTrue(a.assess(.01,101000).unbalancedN()>0);
    }
    @Test void compressionOnlyMemberLosesContact() {
        var a=new NormalSupport.Section(.001,.2,100000,.004,100);
        assertEquals(.002,a.vented().heightM());
        assertEquals(.0002,a.vented().elasticJ(),1e-14);
        for(double pv:new double[]{.001,.05,.3,.5,1}) {
            var u=a.sealed(pv);
            assertEquals(0,u.unbalancedN(),1.e-12);
            assertEquals(pv,(100000+u.gaugePa())*u.heightM()*.001,1e-12);
            assertEquals(pv<.4008,u.propN()>0);
        }
    }
    @Test void badInputsAreErrors() {
        assertThrows(IllegalArgumentException.class,()->new Law(true,0,0,true,1,0,0));
        assertThrows(IllegalArgumentException.class,()->new Law(false,.00001,0,true,1,1,0));
        assertThrows(IllegalArgumentException.class,()->new NormalSupport.Section(.001,0,100000,0,0));
        assertThrows(IllegalArgumentException.class,()->new NormalSupport.Section(.001,.2,100000,0,0).sealed(Double.NaN));
    }
}
