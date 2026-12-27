package org.gastronomica;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.gastronomica.PoreBalance.*;
import static org.gastronomica.CellularSlab.*;
import static org.gastronomica.MoistureLaw.*;

/** Manufactured gas and spring tests. No preparation protocol required. */
class CavityMechanicsTest {
    private static final double A=.002,V=1e-5,T=293.15,H=V/A;
    private static final Boundary ENV=new Boundary(20,0,20,0,0,.02*ATM,0);
    private static final Vessel TIN=new Vessel(A,.2,.03,32,400,200,.005,.8);
    private static final Network NET=new Network(100,9900,5,0,500,0,0);
    private static final PoreFlow.Flow IDLE=new PoreFlow.Flow(null,null,null,0,0);

    private static Cell gas(double p,double y) {
        Cell c=new Cell(new Batch(),V);
        c.air=p*V*y/(T*RA); c.vap=p*V*(1-y)/(T*RV); c.p=p; c.x=1;
        return c;
    }
    private static PoreFlow.Flow move(Cell[] cs,double k,double d,Meters m) {
        double[] lengths=new double[cs.length];
        for(int i=0;i<cs.length;i++) lengths[i]=cs[i].volume()/A;
        return PoreFlow.move(cs,lengths,new Cavities.Law(k,d,2,3,0,1),A,1,ENV,m);
    }
    @Test void uniformCompositionAndPressureStayStillAtHighConductance() {
        Cell c=gas(ATM,.98);
        var result=move(new Cell[]{c,c,c},1e-13,2.5e-5,new Meters());
        for(int i=0;i<3;i++) {
            assertEquals(c.air,result.air()[i],1e-17);
            assertEquals(c.vap,result.vapor()[i],1e-17);
            assertEquals(0,result.heat()[i],1e-10);
        }
    }
    @Test void backwardEulerDarcyLinkHasOneOpenHalfCellAndSealedBase() {
        double p=ATM+5000,k=3e-15;
        var c=gas(p,.8);
        var m=new Meters();
        var f=move(new Cell[]{c},k,0,m);
        double ratio=A*(p+ATM)*k/(2e-5*H*V);
        double expected=ATM+(p-ATM)/(1+ratio);
        assertEquals(expected,(RA*f.air()[0]+RV*f.vapor()[0])*T/V,1e-9);
        assertEquals(.8*expected*V/(RA*T),f.air()[0],1e-19);
        assertEquals(c.air-f.air()[0],m.outAir,1e-19);
        assertEquals(c.vap-f.vapor()[0],m.outV,1e-19);
        assertEquals(-m.outAir*1006*20-m.outV*2674400+m.outV*1735*80,f.heat()[0],1e-13);
    }
    @Test void binaryCounterdiffusionMatchesTwoByTwoInverseWithoutNetMolarAdvection() {
        Cell a=gas(ATM,.68), b=gas(ATM,.98);
        double d=1e-5,r=d/(H*H),den=(1+r)*(1+3*r)-r*r;
        var m=new Meters();
        var result=move(new Cell[]{a,b},0,d,m);
        for(int i=0;i<2;i++) {
            double air=result.air()[i]*RA,steam=result.vapor()[i]*RV;
            assertEquals(.98-.30*(i==0?1+3*r:r)/den,air/(air+steam),2e-15);
            assertEquals(ATM*V/T,air+steam,1e-17);
        }
        assertEquals(result.throughAir()*RA,result.throughVapor()*RV,1e-18);
        assertTrue(m.inAir>0 && m.outV>0 && m.inV==0 && m.outAir==0);
        assertEquals(m.gain-m.loss,result.heat()[0]+result.heat()[1],1e-14);
    }
    @Test void constrictedPathHasCapillarySquareResistance() {
        Cell c=gas(ATM-500,.95);
        c.b.setKg(Component.WATER,V*997);
        var m=new Meters();
        var f=move(new Cell[]{c},1e-14,0,m);
        double ratio=A*(c.p+ATM)*1e-14/(2e-5*2*H*V)*.25;
        assertEquals(ATM-500/(1+ratio),(f.air()[0]*RA+f.vapor()[0]*RV)*T/V,2e-10);
        assertTrue(m.inAir>0 && m.inV>0);
    }
    private static Cell spring(double sigma) {
        Cell c=gas(ATM+1000,.97);
        c.support=1; c.stress=sigma; c.elastic=V*sigma*sigma/20000;
        return c;
    }
    private static Cavities.State setup(double price,double adhesion) {
        return Cavities.start(new Cavities.Law(0,0,price,adhesion,15,1),2);
    }
    @Test void zoneBudgetPaysOnceAndRemapsRemainingSpringEnergy() {
        Cell[] c={spring(2000),spring(2000)};
        var intact=setup(1,10);
        var s=Cavities.advance(c,intact,TIN,NET,IDLE);
        assertEquals(0,intact.history().brokenBands());
        assertEquals(0,s.plane()[0]);
        assertEquals(.002,s.interfaceJ(),1e-15);
        assertEquals(.004,c[0].elastic+c[1].elastic+s.interfaceJ(),1e-15);
        assertEquals(.001,V*c[0].stress*c[0].stress/(2*5050),1e-15);
        assertEquals(.001,V*c[1].stress*c[1].stress/(2*10000),1e-15);
        assertEquals(s.interfaceJ(),Cavities.advance(c,s,TIN,NET,IDLE).interfaceJ());
    }
    @Test void noFractureBelowCostOrWithoutSupportTensionAndExcessPressure() {
        for(int i=0;i<4;i++) {
            var a=spring(i==0?100:3000);
            if(i==1) a.stress*=-1;
            if(i==2) a.p=ATM;
            if(i==3) a.support=0;
            var s=Cavities.advance(new Cell[]{a,spring(0)},setup(1,1),TIN,NET,IDLE);
            assertEquals(0,s.interfaceJ());
        }
    }
    @Test void wallDetachmentLosesContactAndOpensEdgeWithoutSplitting() {
        Cell[] c={spring(3000),spring(0)};
        var s=Cavities.advance(c,setup(10,.1),TIN,NET,IDLE);
        assertEquals(.1*.2*(2*H),s.interfaceJ(),1e-15);
        assertEquals(0,s.history().brokenBands());
        for(int i=0;i<2;i++) {
            assertEquals(0,Cavities.geometry(c,s,TIN)[i].contactM2());
            assertEquals(15,Cavities.response(s,2,i,NET).reliefPerS());
        }
    }
    @Test void onlyExcessVolumeAtStrongestSiteOpensAndReclosureDoesNotHeal() {
        Cell[] c={spring(0),spring(3000)};
        var s=Cavities.advance(c,setup(1,10),TIN,NET,IDLE);
        assertEquals(1,s.plane()[0]);
        for(double x:new double[]{1,1.5,.8,1.25}) {
            c[1].x=x;
            var d=Cavities.geometry(c,s,TIN)[1];
            assertEquals(Math.max(x-1,0)*H,d.gapHighM()-d.gapLowM(),1e-16);
            assertEquals(.2*Math.min(x,1)*H,d.contactM2(),1e-16);
            assertTrue(d.broken());
            assertEquals(A,d.freeM2(),1e-16);
        }
    }
    @Test void incompatiblePartitionsAndUnsupportedParallelVentsRejectCleanly() {
        assertThrows(IllegalArgumentException.class,()->Cavities.start(new Cavities.Law(0,0,1,1,0,3),8));
        assertThrows(IllegalArgumentException.class,()->new Cavities.Law(Double.NaN,0,1,1,0,1));
        var food=new Mixture().add(Ingredients.builtIn().get("flour"),.02,20)
                .add(Ingredients.builtIn().get("water"),.02,20);
        var before=food.save();
        assertThrows(IllegalArgumentException.class,()->new CellularSlab(food,TIN,20,8,.03,
                new Network(20,15000,1,0,100,2,0),Transport.defaults(),MoistureMaterial.defaults(),setup(1,1).law()));
        assertArrayEquals(before,food.save());
    }

    // Manufactured rigid 10 mm gas column. No flux at the base, fixed air
    // fraction above. Compare against the continuous half-wave eigenmode.
    private static double compositionError(int n,int steps) {
        double L=.01,D=1e-5,omega=StrictMath.PI/(2*L),dz=L/n;
        var law=new Cavities.Law(0,D,2,3,0,1);
        Cell[] cells=new Cell[n];
        double[] width=new double[n];
        for(int i=0;i<n;i++) {
            var c=cells[i]=new Cell(new Batch(),A*dz);
            double air=.98-.2*StrictMath.cos(omega*(i+.5)*dz);
            width[i]=dz; c.x=1;
            c.air=ATM*c.ref*air/(RA*T); c.vap=ATM*c.ref*(1-air)/(RV*T);
        }
        var ledger=new Meters();
        for(int j=0;j<steps;j++) {
            var flow=PoreFlow.move(cells,width,law,A,1./steps,ENV,ledger);
            for(int i=0;i<n;i++) {
                cells[i].air=flow.air()[i]; cells[i].vap=flow.vapor()[i];
            }
        }
        double max=0;
        for(int i=0;i<n;i++) {
            double exact=.98-.2*StrictMath.cos(omega*(i+.5)*dz)*StrictMath.exp(-D*omega*omega);
            double air=cells[i].air*RA*T/(ATM*A*dz);
            max=StrictMath.max(max,StrictMath.abs(exact-air));
        }
        return max;
    }
    @Test void constantCoefficientTransportConvergesToAnalyticalDecay() {
        double a=compositionError(8,16),b=compositionError(16,64),c=compositionError(32,256);
        // Halve dx and quarter dt for a spatially second, temporally first order method.
        assertTrue(a>0 && b>0 && c>0 && c<3e-5);
        assertEquals(4,a/b,.1);
        assertEquals(4,b/c,.1);
    }
}
