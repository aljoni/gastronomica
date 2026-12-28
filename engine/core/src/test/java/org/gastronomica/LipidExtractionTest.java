package org.gastronomica;

import java.util.List;
import org.gastronomica.LipidHeating.Knot;
import org.gastronomica.LipidExtraction.*;
import org.gastronomica.oil.OilTransfer.Oil;
import org.gastronomica.oil.OilTransfer.Layer;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LipidExtractionTest {
    private static final Ingredient FOOD = Ingredients.builtIn().get("butter");
    private static final Oil OIL = new Oil(900,.02);
    private static final Layer BED = new Layer(.002,.25,2e-13);
    private static final LipidHeating LAW = new LipidHeating(FOOD,"test/1",List.of(
            new Knot(10,.6,0),new Knot(40,0,30000),new Knot(90,0,30000)));
    private static final Outlet OUT = new Outlet(OIL,BED,.04,100);
    private static final Drive OPEN = new Drive(.005,1100);

    private static LipidExtraction rig(double start,double end,double dt) {
        return new LipidExtraction(LAW,new Fixture(.02,start,end,.2,20,dt,OUT));
    }

    @Test void pressuresAndGeometry() {
        assertEquals(0,OUT.ratePerS(100));
        assertEquals(0,OUT.ratePerS(99));
        assertEquals(.01,OUT.ratePerS(1100),1e-16);
        assertEquals(.018,OUT.capacityKg(),1e-16);
        assertThrows(IllegalArgumentException.class, () -> new LipidExtraction(LAW,new Fixture(
                .02,30,90,.2,20,.1,new Outlet(OIL,BED,.01,0))));
        assertThrows(IllegalArgumentException.class, () -> new Outlet(OIL,new Layer(.002,0,1e-13),1,0));
    }

    @Test void refusalIsTransactional() {
        var s=rig(30,90,.1).initial();
        assertThrows(IllegalArgumentException.class, () -> s.advance(new Drive(11,1),1));
        assertThrows(IllegalArgumentException.class, () -> s.advance(new Drive(1,2e6),1));
        assertThrows(IllegalArgumentException.class, () -> s.advance(OPEN,-1));
        assertThrows(IllegalArgumentException.class, () -> rig(30,90,500));
        assertThrows(IllegalArgumentException.class, () -> rig(30,20,.1));
        assertThrows(IllegalArgumentException.class, () -> rig(30,91,.1));
        assertThrows(IllegalArgumentException.class, () -> new Drive(Double.NaN,1));
        assertEquals(0,s.timeS());
        assertThrows(IllegalStateException.class, s::receiverC);
    }

    @Test void noLatentEnergyLeftAfterMelting() {
        var fixture=rig(30,90,.1).fixture();
        for (var last : List.of(new Knot(90,.1,3e4),new Knot(90,0,3e4))) {
            var curve=new LipidHeating(FOOD,"bad/1",List.of(new Knot(10,.9,0),
                    new Knot(40,last.solidFraction(),2e4),last));
            assertThrows(IllegalArgumentException.class, () -> new LipidExtraction(curve,fixture));
        }
    }

    @Test void isolationAccessAndReleaseAreDifferent() {
        var s=rig(30,90,.1).initial();
        var sealed=s.advance(new Drive(.01,100),3000);
        var intact=s.advance(new Drive(0,1100),3000);
        assertEquals(0,sealed.solidKg());
        assertEquals(0,sealed.collectedKg());
        assertTrue(sealed.mobileKg()>0);
        assertEquals(0,intact.mobileKg());
        assertEquals(0,intact.collectedKg());
        assertEquals(sealed.temperatureC(),intact.temperatureC());
        assertEquals(.01622,intact.trappedKg(),1e-15);
        assertEquals(0,sealed.workResidualJ());
    }

    @Test void twoStageAssayAndOrderAmbiguity() {
        var s=rig(40,40,.1).initial();
        var first=s.advance(OPEN,3000);
        var swap=s.advance(new Drive(.01,600),3000);
        double a=StrictMath.pow(1-.1*.005,3000), b=StrictMath.pow(1-.1*.01,3000);
        assertEquals(.01622*(1-2*a+b),first.collectedKg(),1e-14);
        assertEquals(first.collectedKg(),swap.collectedKg(),1e-15);
        assertNotEquals(first.mobileKg(),swap.mobileKg(),.0001);
        assertEquals(40,first.receiverC(),1e-10);
        assertEquals(first.collectedKg()*1100/900,first.pumpJ(),1e-13);
        assertEquals(first.collectedKg()*100/900,first.valveJ(),1e-13);
        assertEquals(0,first.workResidualJ(),1e-14);
    }

    @Test void heatTransportAndImmutableBranches() {
        var s=rig(20,90,.1).initial();
        var x=s.advance(OPEN,1000);
        assertTrue(x.collectedKg()>0 && x.receiverC()<=90 && x.temperatureC()>20 && x.temperatureC()<40 && x.solidKg()>0);
        var y=x.advance(OPEN,2000);
        assertTrue(y.temperatureC()>40 && y.temperatureC()<90 && y.solidKg()==0);
        assertEquals(s.advance(OPEN,3000).receiverJ(),y.receiverJ());
        assertEquals(s.advance(OPEN,3000).temperatureC(),y.temperatureC());
        assertEquals(x.collectedKg(),x.advance(new Drive(.2,0),20).collectedKg());
        for (var a : List.of(s,x,y)) {
            assertEquals(0,a.thermalResidualJ(),1e-9);
            assertEquals(0,a.receiverResidualJ(),1e-9);
            assertEquals(0,a.donorResidualJ(),1e-9);
            assertEquals(0,a.massResidualKg(),1e-15);
            assertTrue(a.activeAreaM2()<=OUT.areaM2());
            double sum=0;
            for (var component : Component.values()) {
                sum+=a.retainedKg(component);
                if (component!=Component.FAT) assertEquals(.02*FOOD.fraction(component),a.retainedKg(component));
            }
            assertEquals(.02,sum+a.collectedKg(),1e-15);
        }
    }

    @Test void preserveSmallDrainageIncrementsNearDepletion() {
        var s=rig(40,40,1).initial().advance(new Drive(.1,10100),600);
        assertEquals(.01622,s.collectedKg(),1e-16);
        assertTrue(s.mobileKg()>0 && s.mobileKg()<1e-26);
        assertEquals(0,s.massResidualKg(),1e-16);
        assertEquals(0,s.thermalResidualJ(),1e-9);
        assertEquals(s.collectedKg(),s.advance(new Drive(0,0),2).collectedKg());
    }

    @Test void checkBothSidesOfEveryTransferAtDepletion() {
        double total=rig(40,40,1).initial().trappedKg();
        for (double rate : new double[]{.1,.2,.4,.5,.9,1}) {
            var drive = new Drive(rate,100+rate*100000);
            var s = rig(40,40,1).initial();
            for (int i=1; i<=600; i++) {
                var next=s.advance(drive,1);
                assertTrue(next.collectedKg()>=s.collectedKg() && next.collectedKg()<=total);
                assertEquals(total*StrictMath.pow(1-rate,i),next.trappedKg(),1e-16);
                assertEquals(0,next.massResidualKg(),1e-16);
                assertEquals(0,next.thermalResidualJ(),1e-9);
                s=next;
            }
            assertEquals(total,s.collectedKg());
            if (rate==.2) assertTrue(s.mobileKg()>0 && s.mobileKg()<1e-54);
        }
    }

    @Test void collectedParcelGetsNoSecondFusionCharge() {
        var s=rig(20,20,.05).initial().advance(OPEN,2000);
        assertEquals(.01622*.4,s.solidKg(),1e-16);
        assertEquals(s.collectedKg()*2010*10,s.carriedJ(),1e-11);
        assertEquals(0,s.donorResidualJ(),1e-10);
    }
}
