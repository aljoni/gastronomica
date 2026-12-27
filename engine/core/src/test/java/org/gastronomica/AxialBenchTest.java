package org.gastronomica;

import java.util.List;
import org.junit.jupiter.api.Test;
import static java.lang.StrictMath.*;
import static org.gastronomica.AxialAssembly.*;
import static org.junit.jupiter.api.Assertions.*;

/** Independent limiting problems for the axial dynamic test fixture. SI unless noted. */
class AxialBenchTest {
    private static final double H=1e-4, M=.020, A=1e-4, DEAD=1e-6, ATM=101325;
    private static final Law SEALED=new Law(H,0,0,1,0,0);
    private static Piece piece(int ring,double z,double shift,double speed) {
        return new Piece(ring,z,z+.01,M,1,shift,speed,0);
    }
    private static Bond bond(int left,int right,boolean shear,double k,double strength) {
        return new Bond(left,right,shear,.02,A,k,strength,false);
    }
    private static Pocket pocket(int lower,double area,double temp,double pressure) {
        // 90% air and 10% vapour by partial pressure, initial aperture 10 mm.
        double factor=pressure*(DEAD+area*.01)/(temp+273.15);
        return new Pocket(lower,lower+1,0,area,DEAD,temp,.90*factor/287.05,.10*factor/461.5,0);
    }
    private static void ledger(Report start,Report end) {
        assertEquals(start.massKg(),end.massKg(),1e-14);
        assertEquals(end.inAirKg()-start.inAirKg(),end.airKg()-start.airKg(),1e-16);
        assertEquals(end.inVaporKg()-start.inVaporKg(),end.vaporKg()-start.vaporKg(),1e-16);
        assertEquals(end.externalNs()-start.externalNs(),end.momentumNs()-start.momentumNs(),1e-10);
        assertEquals(end.pressureWorkJ()-start.pressureWorkJ()-(end.lossJ()-start.lossJ()),
                end.energyJ()-start.energyJ(),1e-9);
        assertEquals(end.implicitJ()+end.impactJ()+end.fractureJ(),end.lossJ(),1e-12);
        double work=end.ambientJ()-start.ambientJ()+end.quadratureJ()-start.quadratureJ()
                +end.pressureWorkJ()-start.pressureWorkJ();
        assertEquals(end.bathJ()-start.bathJ()+end.enthalpyJ()-start.enthalpyJ()-work,
                end.gasEnergyJ()-start.gasEnergyJ(),1e-9);
    }
    private static double fall(double h) {
        var body=AxialAssembly.create(new Law(h,0,0,0,0,0),List.of(piece(0,.005,0,0)),
                List.of(),List.of(),List.of());
        var zero=body.report();
        body.advance(.01);
        var free=body.pieces().getFirst();
        assertEquals(-G*.01,free.velocityMs(),1e-13);
        assertEquals(-.5*G*.01*(.01+h),free.displacementM(),1e-13);
        body.advance(.04);
        var stopped=body.pieces().getFirst();
        assertEquals(0,stopped.lowM()+stopped.displacementM(),1e-13);
        assertEquals(0,stopped.velocityMs(),1e-10);
        assertEquals(M*G,stopped.baseN(),1e-9);
        assertEquals(M*G*.005,body.report().lossJ(),1e-10);
        ledger(zero,body.report());
        return abs(free.displacementM()+.5*G*.01*.01);
    }
    @Test void unsupportedFallHasFirstOrderPositionErrorBeforeUnilateralSettlement() {
        assertEquals(2,fall(H)/fall(H/2),1e-8);
    }
    @Test void staticSupportIsAnExplicitReactionAndBalancesWeight() {
        double k=200;
        var coupon=AxialAssembly.create(SEALED,List.of(piece(0,.1,-M*G/k,0)),List.of(),
                List.of(bond(-1,0,false,k,1e6)),List.of());
        var zero=coupon.report();
        coupon.advance(.02);
        var p=coupon.pieces().getFirst();
        assertEquals(-M*G,coupon.forceN(coupon.bonds().getFirst()),1e-10);
        assertEquals(0,p.baseN());
        assertEquals(0,p.velocityMs(),1e-12);
        ledger(zero,coupon.report());
    }
    @Test void normalAndShearPairsTransmitEqualAndOppositeImpulsesWithKnownCompliance() {
        double k=200;
        for(boolean shear:List.of(true,false)) for(double dx:new double[]{-.001,.001}) {
            var pair=AxialAssembly.create(SEALED,List.of(piece(0,.1,0,0),piece(1,.1,dx,0)),
                    List.of(),List.of(bond(0,1,shear,k,1e6)),List.of());
            var zero=pair.report();
            pair.advance(H);
            double f=k*dx/(1+2*k*H*H/M);
            assertEquals(f,pair.forceN(pair.bonds().getFirst()),1e-12);
            assertEquals( H*f,M*(pair.pieces().getFirst().velocityMs()+G*H),1e-14);
            assertEquals(-H*f,M*(pair.pieces().getLast().velocityMs()+G*H),1e-14);
            ledger(zero,pair.report());
        }
    }
    @Test void pressureActingOnBothFacesPreservesFreePairMomentumUnderTranslation() {
        for(double speed:new double[]{0,.32}) {
            var pair=AxialAssembly.create(SEALED,List.of(piece(0,.1,0,speed),piece(0,.12,0,speed)),
                    List.of(pocket(0,A,80,150000)),List.of(),List.of());
            var zero=pair.report();
            pair.advance(H);
            // Solve the scalar endpoint force balance independently by bisection.
            double lo=.010,hi=.011;
            for(int n=0;n<50;n++) {
                double x=.5*(lo+hi);
                double gauge=150000*(DEAD+A*.01)/(DEAD+A*x)-ATM;
                if(x-.01>2*H*H*A*gauge/M) hi=x; else lo=x;
            }
            var a=pair.pieces().getFirst(); var b=pair.pieces().getLast();
            assertEquals(lo,.010+b.displacementM()-a.displacementM(),1e-13);
            assertEquals(speed-G*H,(a.velocityMs()+b.velocityMs())/2,1e-13);
            assertEquals(0,pair.pockets().getFirst().contactN(),1e-9);
            ledger(zero,pair.report());
        }
    }
    @Test void pressureBreaksWeakSupportAndMotionContinuesAfterReleaseAndRestore() {
        for(double strength:new double[]{20,200}) {
            var pair=AxialAssembly.create(SEALED,List.of(piece(0,.1,0,0),piece(0,.12,0,0)),
                    List.of(pocket(0,A,80,150000)),List.of(bond(-1,1,false,2000,strength)),List.of());
            var zero=pair.report();
            pair.advance(H);
            double displacement=pair.pieces().getLast().displacementM();
            assertEquals(2000*displacement/A,pair.report().maxStressPa(),1e-7);
            assertEquals(strength==20,pair.bonds().getFirst().broken());
            if(strength==20) {
                assertEquals(1000*displacement*displacement,pair.report().fractureJ(),1e-15);
                assertEquals(0,pair.forceN(pair.bonds().getFirst()));
                var frame=pair.save();
                var branch=pair.branch();
                var resumed=AxialAssembly.restore(frame);
                branch.advance(H);
                resumed.advance(H);
                assertArrayEquals(branch.save(),resumed.save());
                assertArrayEquals(frame,pair.save());
                assertTrue(branch.pieces().getLast().displacementM()>displacement);
                assertTrue(resumed.bonds().getFirst().broken());
                ledger(zero,resumed.report());
            }
            ledger(zero,pair.report());
        }
    }
    @Test void fixedReservoirExchangeHasExponentialPressureDecayOrIsolationAndNoPhantomTension() {
        for(double seal:new double[]{0,.015}) {
            var x=AxialAssembly.create(new Law(H,0,0,0,500,0),List.of(
                    piece(0,.1,0,0),piece(0,.12,0,0),piece(1,.1,0,0),piece(1,.12,0,0)),
                    List.of(pocket(0,0,80,150000),pocket(2,0,60,100000)),List.of(),List.of(new Port(0,1,seal)));
            var zero=x.report();
            x.advance(.001);
            double diff=x.pressurePa(x.pockets().getFirst())-x.pressurePa(x.pockets().getLast());
            assertEquals(50000*(seal==0?exp(-.5):1),diff,1e-7);
            for(var p:x.pieces()) assertEquals(-.001*G,p.velocityMs(),1e-12);
            for(var p:x.pockets()) assertEquals(0,p.contactN(),1e-12);
            assertEquals(seal==0,x.report().trafficKg()>0);
            ledger(zero,x.report());
        }
    }
    @Test void ventedIndependentSurfacesCloseAndSettleOnTheBaseWithoutPenetrating() {
        var x=AxialAssembly.create(new Law(H,0,0,0,0,500),
                List.of(piece(0,0,0,0),piece(0,.02,0,0)),
                List.of(pocket(0,0,80,150000)),List.of(),List.of());
        var zero=x.report();
        x.advance(.001);
        assertEquals(ATM+(150000-ATM)*exp(-.5),x.pressurePa(x.pockets().getFirst()),1e-7);
        assertTrue(x.report().transferKg()<0);
        assertEquals(0,x.pieces().getFirst().velocityMs(),1e-12);
        assertEquals(-G*.001,x.pieces().getLast().velocityMs(),1e-12);
        x.advance(.05);
        var p=x.pieces();
        assertEquals(0,p.getFirst().lowM()+p.getFirst().displacementM(),1e-11);
        assertEquals(.01,p.getLast().lowM()+p.getLast().displacementM(),1e-11);
        assertEquals(M*G,x.pockets().getFirst().contactN(),1e-8);
        assertEquals(2*M*G,p.getFirst().baseN(),1e-8);
        ledger(zero,x.report());
    }
    @Test void invalidInputOrExceededSubstepBudgetCannotPartiallyAdvanceMaterial() {
        assertThrows(IllegalArgumentException.class,()->AxialAssembly.create(SEALED,
                List.of(piece(0,.10,0,0),piece(0,.105,0,0)),
                List.of(pocket(0,A,80,150000)),List.of(),List.of()));
        var x=AxialAssembly.create(new Law(1e-8,0,0,1,0,0),
                List.of(piece(0,.005,0,0)),List.of(),List.of(),List.of());
        byte[] start=x.save();
        assertThrows(IllegalArgumentException.class,()->x.advance(.01));
        assertArrayEquals(start,x.save());
        start[4]^=1;
        assertThrows(IllegalArgumentException.class,()->AxialAssembly.restore(start));
    }
}
