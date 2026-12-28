package org.gastronomica;

import org.gastronomica.DrainageGrid.*;
import org.gastronomica.oil.OilTransfer.Oil;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DrainageGridTest {
    static final Oil LIQUID=new Oil(900,.02);
    static final LipidHeating CURVE=new LipidHeating(Ingredients.builtIn().get("butter"),"synthetic/1",
            List.of(new LipidHeating.Knot(10,.6,0),new LipidHeating.Knot(40,0,30000),
                    new LipidHeating.Knot(100,0,30000)));
    static DrainageGrid rig(Grid grid,double t,double dt,double k,double air,Vessel plate){
        var zones=new Zone[grid.size()];
        Arrays.fill(zones,new Zone("test",CURVE,.4,k));
        return new DrainageGrid(grid,zones,t,dt,air,plate,LIQUID,.25);
    }
    static final Grid ONE=new Grid(1,1,1,.01,.005);
    static final Vessel CLOSED=new Vessel(40,0,0,0,0);
    static final Exposure STILL=new Exposure(40,0,0);

    @Test void indexAndEquilibrium(){
        var g=new Grid(2,3,4,.01,.005);
        assertEquals(23,g.index(1,2,3));
        assertThrows(IndexOutOfBoundsException.class,()->g.index(2,0,0));
        var r=rig(g,40,1,0,10,new Vessel(40,500,1,20,5)).begin();
        r.advance(STILL,300);
        assertEquals(40,r.account().centerC());
        assertEquals(40,r.account().plateC());
        assertEquals(0,r.account().oilOutKg());
        assertEquals(0,r.account().externalJ());
        assertEquals(0,r.account().energyResidualJ(),1e-10);
    }

    @Test void phaseBudgetMatchesClosedPath(){
        var r=rig(ONE,20,.1,0,0,new Vessel(85,0,0,80,0)).begin();
        var start=r.account();
        r.advance(STILL,4000);
        var end=r.account();
        double m=CURVE.material().densityKgM3()*1e-6;
        assertTrue(end.centerC()>40);
        assertEquals(CURVE.heated(20,m,end.externalJ()).temperatureC(),end.centerC(),1e-10);
        assertEquals(0,end.solidKg());
        assertTrue(start.solidKg()>0);
        assertEquals(0,end.energyResidualJ(),1e-9);
    }

    @Test void finiteVesselMatchesDiscreteTwoBodyReference(){
        var pan=new Vessel(90,2,0,80,0);
        var r=rig(ONE,45,.5,0,0,pan).begin();
        double c=CURVE.material().specificHeatJPerKgK()*CURVE.material().densityKgM3()*1e-6;
        double k=.0001/(1./80+.005/.4);
        double eq=(45*c+90*2)/(c+2);
        r.advance(STILL,400);
        double gap=45*StrictMath.pow(1-k*.5*(1/c+.5),400);
        assertEquals(eq-gap*2/(c+2),r.account().centerC(),1e-10);
        assertEquals(eq+gap*c/(c+2),r.account().plateC(),1e-10);
        assertEquals(0,r.account().externalJ());
        assertEquals(0,r.account().energyResidualJ(),1e-10);
    }

    @Test void independentAccessOutletAndWater(){
        var grid=rig(ONE,40,1,2e-13,0,CLOSED);
        var s=grid.begin();
        var drive=new Exposure(40,.005,.001);
        s.advance(drive,300);
        double a=StrictMath.exp(-.005);
        double b=StrictMath.exp(-2e-13*900*9.80665/(.25*.02*.01));
        double m=grid.initialFatKg();
        // Lie-split exponential updates, independent matrix power.
        double mobile=m*(1-a)*b*(Math.pow(a,300)-Math.pow(b,300))/(a-b);
        var c=s.cell(0);
        assertEquals(m*Math.exp(-1.5),c.trappedKg(),1e-15);
        assertEquals(mobile,c.mobileKg(),1e-15);
        assertEquals(grid.initialWaterKg()*Math.exp(-.3),c.waterKg(),1e-15);
        var d=c.delivered();
        assertEquals(d.oilKg()*2010*40,d.oilJ(),1e-10);
        assertEquals(d.waterKg()*4180*40,d.waterJ(),1e-10);
        assertEquals((d.waterKg()+d.oilKg())*.01*9.80665,s.account().dissipatedJ(),1e-15);
        assertEquals(0,s.account().mechanicalResidualJ(),1e-15);
        assertEquals(0,s.account().energyResidualJ(),1e-10);
        var replay=grid.begin();
        replay.advance(drive,3);
        replay.advance(drive,297);
        assertEquals(c,replay.cell(0));
        assertEquals(s.account(),replay.account());
    }

    @Test void rejectedStepLeavesState(){
        var r=rig(ONE,20,10,0,2,new Vessel(90,.001,2,50,0)).begin();
        var before=r.account();
        assertThrows(IllegalStateException.class,()->r.advance(STILL,1));
        assertEquals(before,r.account());
        var cold=rig(ONE,20,1,0,10,CLOSED).begin();
        assertThrows(IllegalStateException.class,()->cold.advance(new Exposure(15,0,0),1));
        assertEquals(0,cold.step());
        assertThrows(IllegalArgumentException.class,()->new Exposure(Double.NaN,0,0));
        assertThrows(IllegalArgumentException.class,()->new Grid(10000,10000,10000,.01,0));
    }

    @Test void depletionAndDisconnectedPath(){
        var forced=new Exposure(40,100,100);
        for(double k:new double[]{0,1e-7}){
            var grid=rig(ONE,40,1,k,0,CLOSED);
            var s=grid.begin();
            s.advance(forced,600);
            assertEquals(0,s.account().waterKg());
            assertEquals(k==0?0:grid.initialFatKg(),s.account().oilOutKg(),1e-15);
            assertEquals(0,s.account().oilResidualKg(),1e-15);
            assertEquals(0,s.account().waterResidualKg(),1e-15);
            assertEquals(0,s.account().energyResidualJ(),1e-10);
            assertTrue(s.cell(0).mobileKg()>=0);
        }
    }

    @Test void gradientsAlongThreeAxesAndRelabel(){
        var g=new Grid(4,5,6,.01,.005);
        var s=rig(g,50,1,0,15,new Vessel(90,0,0,15,0)).begin();
        s.advance(new Exposure(90,0,0),1);
        int interior=g.index(1,1,1);
        for(int boundary:new int[]{interior-1,interior-4,interior-20}){
            assertTrue(s.cell(boundary).temperatureC()>s.cell(interior).temperatureC());
        }
        assertEquals(50,s.cell(interior).temperatureC());
        var zones=new Zone[g.size()];
        Arrays.fill(zones,new Zone("other",CURVE,.4,0));
        var other=new DrainageGrid(g,zones,50,1,15,new Vessel(90,0,0,15,0),LIQUID,.25).begin();
        other.advance(new Exposure(90,0,0),1);
        assertEquals(s.account(),other.account());
    }

    @Test void noWaterBleedWithoutMatrix(){
        var law=new LipidHeating(Ingredients.builtIn().get("water"),"water/1",
                List.of(new LipidHeating.Knot(0,0,0),new LipidHeating.Knot(100,0,0)));
        var s=new DrainageGrid(ONE,new Zone[]{new Zone("water",law,.5,0)},40,1,0,CLOSED,
                LIQUID,.25).begin();
        var before=s.account();
        assertThrows(IllegalStateException.class,()->s.advance(new Exposure(40,0,100),1));
        assertEquals(before,s.account());
    }
}
