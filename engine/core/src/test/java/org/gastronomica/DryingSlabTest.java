package org.gastronomica;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.gastronomica.DryingSlab.Footprint.*;
import static org.junit.jupiter.api.Assertions.*;

/** Mathematical limits, balances and ownership. No fitted culinary targets. */
class DryingSlabTest {
    private static final DryingSlab.Law FREE = new DryingSlab.Law(.1, LAMINATE);
    private static final Ingredients STOCK = Ingredients.builtIn();
    private static final Geometry GRID = Geometry.slab(.002,.0045,20);
    private static final Boundary CLOSED = Boundary.insulated();
    private static final Boundary PAN = Boundary.contact(53,250);
    private static final Boundary AIR = Boundary.air(25,10,.9,.008,1200);

    static PorousFood sample() {
        return PorousFood.uniform(new Mixture().add(STOCK.get("egg_white"),.00936,12),
                GRID,Transport.defaults(),MoistureMaterial.defaults());
    }

    @Test void exactTangentAndRewettingLimits() {
        for(double chi:new double[]{0,.01,.1,1,1000}) {
            var law=new DryingSlab.Law(chi,LAMINATE);
            assertEquals(1,law.ratio(0));
            assertEquals(1.3,law.ratio(-.3));
            for(double d:new double[]{.1,.5,.9}) {
                assertTrue(1-d<=law.ratio(d) && law.ratio(d)<=1);
                double slope=(law.ratio(d+1e-6)-law.ratio(d-1e-6))/2e-6;
                assertEquals(-1/(1+chi/(1-d)),slope,4e-10);
                if(chi==0)assertEquals(1-d,law.ratio(d));
            }
        }
    }

    @Test void homogeneousVolumeGivesCubeRootOrPinnedThickness() {
        var g=Geometry.slab(.005,.002,3);
        double[] loss={.5,.5,.5};
        for(var mode:DryingSlab.Footprint.values()){
            var law=new DryingSlab.Law(0,mode);
            var s=DryingSlab.shape(g,law,loss);
            assertEquals(.5,s.geometry().volumeM3()/g.volumeM3(),1e-14);
            assertEquals(mode==PINNED?.5:Math.cbrt(.5),s.geometry().lengthM()/g.lengthM(),1e-14);
            assertEquals(mode==PINNED?1:Math.pow(.5,2./3),s.geometry().scale()/g.scale(),1e-14);
        }
    }

    @Test void opposingLayerResidualsCancelAtCommonStretch() {
        var g=new Geometry(Geometry.Kind.SLAB,.005,.002,2,List.of(0.,.001,.005));
        double[] loss={.75,.2};
        var state=DryingSlab.shape(g,FREE,loss);
        double force=0;
        for(int i=0;i<2;i++){
            var m=state.layers().get(i);
            force+=m.relativeStiffness()*m.constrainedMinusPreferred()*g.volumeM3(i);
            assertEquals(g.volumeM3(i)*m.ratio(),state.geometry().volumeM3(i),1e-19);
        }
        assertTrue(state.layers().getFirst().constrainedMinusPreferred()>0);
        assertTrue(state.layers().getLast().constrainedMinusPreferred()<0);
        assertEquals(0,force,1e-19);
    }

    @Test void noTransportNoGeometricDrift() {
        var g=Geometry.slab(.002,.004,8);
        var p=PorousFood.uniform(new Mixture().add(STOCK.get("egg_white"),.008,12),g,
                new Transport(0,0,0,false),MoistureMaterial.defaults());
        var slab=new DryingSlab(p,FREE);
        assertEquals(g,slab.shape().geometry());
        var f=slab.advance(30,CLOSED,CLOSED).observe();
        assertEquals(g.volumeM3(),f.geometry().volumeM3(),1e-18);
        assertEquals(.008,f.massKg(),1e-15);
        assertEquals(0,f.balance().vaporJ(),1e-9);
    }

    @Test void redistributionInClosedLayerPairIsNotExternalLoss() {
        var g=Geometry.slab(.002,.004,2);
        var film=MoistureMaterial.defaults();
        var high=new Mixture().add(STOCK.get("egg_white"),.004,20);
        var low=new Mixture().add(STOCK.get("yolk"),.004,20);
        var p=PorousFood.layers(List.of(high,low),g,new Transport(1e-8,0,0,false),List.of(film,film));
        var slab=new DryingSlab(p,new DryingSlab.Law(0,PINNED));
        var f=slab.advance(30,CLOSED,CLOSED).observe();
        assertTrue(f.balance().internalLiquidKg()>0);
        assertTrue(f.geometry().widthM(0)<.001);
        assertEquals(0,f.balance().evaporatedKg());
        assertEquals(p.observe().waterKg(),f.waterKg(),1e-13);
        assertEquals(g.volumeM3(),f.geometry().volumeM3(),1e-16);
        assertEquals(0,f.balance().residualJ(),1e-6);
    }

    @Test void geometryFeedsBackOnlyAfterAcceptedStep() {
        var initial=sample();
        var pinned=new DryingSlab(initial,new DryingSlab.Law(.1,PINNED));
        var free=new DryingSlab(initial,FREE);
        var a=free.advance(1,PAN,AIR).observe();
        var b=pinned.advance(1,PAN,AIR).observe();
        assertEquals(a.balance(),b.balance());
        assertNotEquals(a.geometry().scale(),b.geometry().scale());
        var c=free.advance(600,PAN,AIR).observe();
        var d=pinned.advance(600,PAN,AIR).observe();
        assertNotEquals(c.waterKg(),d.waterKg());
        assertEquals(GRID.scale(),d.geometry().scale());
        for(var q:List.of(c,d)){
            var y=q.balance();
            assertEquals(initial.observe().waterKg(),q.waterKg()+y.evaporatedKg()-y.condensedKg(),1e-12);
            assertEquals(y.initialJ()+y.lowHeatJ()+y.highHeatJ()+y.conversionJ(),
                    y.storedJ()+y.vaporJ(),1e-6);
            assertTrue(y.vaporJ()>0);
        }
    }

    @Test void overpackingIsVisibleEvenWhereTransportClips() {
        var q=sample().observe().cells().getFirst();
        assertTrue(DryingSlab.condensedM3(q.food())>q.volumeM3());
        assertEquals(0,q.porosity());
    }

    @Test void copyAndRejectedStepLeaveOriginalIntact() {
        var src=sample();
        byte[] before=src.save();
        var f=new DryingSlab(src,FREE).advance(100,PAN,AIR);
        var saved=f.observe();
        var branch=f.copy();
        assertThrows(IllegalArgumentException.class,()->f.advance(Double.NaN,PAN,AIR));
        assertThrows(IllegalArgumentException.class,()->f.advance(100,CLOSED,Boundary.contact(350,1e6)));
        assertEquals(saved,f.observe());
        assertEquals(branch.advance(3,PAN,AIR).observe(),f.advance(3,PAN,AIR).observe());
        branch.advance(10,CLOSED,CLOSED);
        assertNotEquals(f.observe(),branch.observe());
        assertArrayEquals(before,src.save());
    }

    @Test void incompatibleInputsRejectedBeforeStepping() {
        assertThrows(IllegalArgumentException.class,()->new DryingSlab.Law(-1,LAMINATE));
        assertThrows(IllegalArgumentException.class,()->FREE.ratio(1));
        assertThrows(IllegalArgumentException.class,()->DryingSlab.shape(GRID,FREE,new double[1]));
        assertThrows(IllegalArgumentException.class,()->new DryingSlab(sample().deform(Deformation.isotropic(.5)),FREE));
        assertThrows(IllegalArgumentException.class,()->new DryingSlab(sample().advance(1,PAN,AIR),FREE));
        var impossible=PorousFood.uniform(new Mixture().add(STOCK.get("egg_white"),.011,20),
                GRID,Transport.defaults(),MoistureMaterial.defaults());
        assertThrows(IllegalArgumentException.class,()->new DryingSlab(impossible,FREE));
    }
}
