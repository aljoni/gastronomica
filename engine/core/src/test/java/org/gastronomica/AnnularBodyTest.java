package org.gastronomica;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.gastronomica.CellularSlab.*;
import static org.gastronomica.AnnularBody.*;
import static org.gastronomica.KitchenBodyTest.*;
import static java.lang.StrictMath.*;

class AnnularBodyTest {
    private static final Vessel CUP=new Vessel(PI*.032*.032,2*PI*.032,.03,21,100,25,.008,.85);
    private static final Network NET=new Network(20,15000,5,.016,1500,0,0);
    private static final Cavities.Law LAW=new Cavities.Law(1.e-16,1.e-8,.25,.05,50,4);
    private static Mixture mix() {
        var cat=Ingredients.builtIn();
        return new Mixture().add(cat.get("flour"),.01,20).add(cat.get("water"),.018,20)
                .add(cat.get("egg"),.012,20);
    }
    private static AnnularBody body(int n) {
        return new AnnularBody(mix(),CUP,190,8,.035,NET,Transport.defaults(),
                MoistureMaterial.defaults(),LAW,new Coupling(n,500,10000,1,0));
    }
    @Test void exactLegacyLimitRetainsPressureAndMaterialHistory() {
        var a=body(1);
        var b=new CellularSlab(mix(),CUP,190,8,.035,NET,Transport.defaults(),MoistureMaterial.defaults(),LAW);
        for(int i=0;i<1200;i++) {
            b.step(.25,HOT); a.step(.25,HOT);
        }
        assertEquals(b.read(),a.read().getFirst());
        assertEquals(b.geometry(),a.geometry().getFirst());
        assertEquals(b.history(),a.history().getFirst());
        assertEquals(b.totals(),a.totals());
    }
    @Test void pairExchangeApproachesButDoesNotOvershootEquilibrium() {
        assertEquals(0,RingExchange.transfer(10,10,4,2,7));
        assertEquals(0,RingExchange.transfer(10,5,4,2,0));
        double q=RingExchange.transfer(20,10,4,2,1e6);
        assertEquals(20-q/4,10+q/2,1e-13);
        assertEquals(-q,RingExchange.transfer(10,20,2,4,1e6));
        double part=RingExchange.transfer(20,10,4,2,.2);
        assertEquals(RingExchange.transfer(20,10,4,2,.4),
                part+RingExchange.transfer(20-part/4,10+part/2,4,2,.2),1e-14);
    }
    @Test void compressionResistantStationaryPointHasAnalyticalRoots() {
        assertEquals(1.4,positive(1,1.4,400,0,0),1e-14);
        assertEquals(.5,positive(1,1,400,0,400),1e-14);
        assertEquals(sqrt(2),positive(1,2,400,200,0),1e-14);
        assertEquals(1,positive(1,1,400,1.e7,0),1e-14);
    }
    @Test void areaConstraintAndVirtualWorkHoldAtFiniteDrag() {
        double[] a={1,1,1},q={.8,2.1,.24};
        for(double drag:new double[]{0,1,1.e4}) {
            double lambda=multiplier(a,q,300,drag),sum=0;
            for(int i=0;i<3;i++) {
                double x=positive(a[i],q[i],300,drag,lambda);
                assertTrue(x>0);
                assertEquals(0,300*(1/q[i]-1/x)+drag*(x-1)+lambda,1.e-10);
                sum+=x*(2*i+1)/9.;
            }
            assertEquals(1,sum,1e-14);
        }
    }
    @Test void quadraticControlCanFailWhileLogPotentialStillHasPositiveAreas() {
        double[] a={1,1},q={9,.01};
        assertThrows(IllegalStateException.class,()->project(a,q,1,0));
        double lambda=multiplier(a,q,1,0);
        double x=positive(1,q[0],1,0,lambda),y=positive(1,q[1],1,0,lambda);
        assertTrue(x>1 && y>0 && y<1);
        assertEquals(1,.25*x+.75*y,1e-14);
    }
    @Test void unilateralDampingNeverDoesNegativeWorkEvenAcrossReclosure() {
        for(double old:new double[]{.2,1,1.5}) for(double x:new double[]{.2,1,1.5}) {
            double change=PoreBalance.apertureIncrement(old,x,1);
            assertTrue(change*(x-old)>=0);
            assertEquals(change,-PoreBalance.apertureIncrement(x,old,1),1e-15);
        }
        assertEquals(0,PoreBalance.apertureIncrement(.2,.8,1));
        assertEquals(-.5,PoreBalance.apertureIncrement(1.5,.2,1));
        // Constant forcing, scalar backward Euler for an open plane.
        double x=1.5,eq=1.2;
        for(int n=1;n<=20;n++) {
            double next=(3*x+eq)/4;
            assertEquals(eq-next,3*PoreBalance.apertureIncrement(x,next,1),1.e-14);
            assertEquals(eq+.3*pow(.75,n),next,1.e-14);
            assertTrue(next<=x && next>=eq);
            x=next;
        }
    }
    @Test void movingInterfacesConserveVolumeAndFixedDryLabels() {
        var b=body(4);var initial=b.read();var before=b.radiiM();
        for(int i=0;i<900;i++) b.step(.25,HOT);
        var now=b.read();var a=b.areasM2();
        assertTrue(b.traffic().heatJ()>0 && b.traffic().liquidKg()>0 && b.traffic().vaporKg()>0);
        assertTrue(b.traffic().airKg()>0 && b.shapeJ()>0 && b.traffic().shapeLossJ()>0);
        assertNotEquals(before[2],b.radiiM()[2]);
        double sum=0,mass=0,energy=b.shapeJ();
        for(int i=0;i<4;i++) {
            assertEquals(now.getFirst().tinC(),now.get(i).tinC());
            sum+=a[i];mass+=now.get(i).balance().storedKg();energy+=now.get(i).balance().storageJ();
            for(int j=0;j<8;j++) {
                assertEquals(initial.get(i).layers().get(j).dryKg(),now.get(i).layers().get(j).dryKg());
                if(i<3) assertEquals(0,b.geometry().get(i).get(j).contactM2());
            }
        }
        assertEquals(CUP.areaM2(),sum,1e-16);
        assertEquals(b.totals().storedKg(),mass,1e-15);
        assertEquals(b.totals().storageJ(),energy,1e-10);
        assertEquals(0,b.totals().massErrorKg(),1e-13);
        assertEquals(0,b.totals().energyErrorJ(),1e-6);
    }
    @Test void checksumCleanButInconsistentShapeOrPressureIsRefused() {
        var a=body(2);
        for(int i=0;i<600;i++) a.step(.25,HOT);
        var f=KitchenWire.decode(a.save(),Frame.class,MAGIC);
        for(int i=0;i<2;i++) {
            byte[] bad=KitchenWire.encode(new Frame(f.cup(),f.law(),f.kg(),f.joules(),f.volume(),
                    f.workPa()+(i==0?1:0),f.shapeJ()+i,f.traffic(),f.balance(),f.states()),MAGIC);
            assertThrows(IllegalArgumentException.class,()->AnnularBody.restore(bad));
        }
        assertArrayEquals(a.save(),AnnularBody.restore(a.save()).save());
    }
    @Test void independentRestoreAndRejectedOperationKeepCompleteState() {
        var a=body(4);
        for(int i=0;i<600;i++) a.step(.25,HOT);
        var b=a.branch(); var c=AnnularBody.restore(a.save());
        byte[] event=a.save();
        assertThrows(IllegalArgumentException.class,()->a.step(1.01,HOT));
        assertArrayEquals(event,a.save());
        a.areasM2()[0]=0;
        a.radiiM()[1]=-1;
        for(int i=0;i<40;i++) { a.step(.25,HOT); b.step(.25,ROOM); c.step(.25,HOT); }
        assertNotEquals(a.totals(),b.totals());
        assertArrayEquals(a.save(),c.save());
    }

    @Test void uniformRackDoesNotScaleWithSubdivision() {
        var tin=new Vessel(CUP.areaM2(),CUP.perimeterM(),.03,21,0,0,0,0);
        var climate=new Forcing(Boundary.insulated(),200,.14);
        double expected=(21*20+.25*.14*200)/(21+.25*.14);
        for(int n:new int[]{1,2,4,8}) {
            var a=new AnnularBody(mix(),tin,20,8,.035,NET,Transport.defaults(),
                    MoistureMaterial.defaults(),LAW,new Coupling(n,0,0,0,0));
            a.step(.25,climate);
            assertEquals(expected,a.read().getFirst().tinC(),1e-12);
            assertEquals(21*(expected-20),a.totals().heatJ(),1.e-11);
        }
    }
}
