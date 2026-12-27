package org.gastronomica;

import java.util.List;
import org.junit.jupiter.api.Test;
import static java.lang.StrictMath.*;
import static org.gastronomica.ThermoAssembly.*;
import org.gastronomica.ThermoAssembly.Boundary;
import static org.junit.jupiter.api.Assertions.*;

/** Independent oracles use dry-gas limits, unequal mixtures and prescribed geometries. */
class ThermoAssemblyTest {
    private static final double H=1.e-4,M=.02,A=1.e-4,V=1.e-6,ATM=101325,K=273.15,
            R=287.05,CV=1006-R,GAMMA=1006/CV;
    private static final Law VENT=new Law(H,0,0,0,0,500,0);

    private static Piece piece(int ring,double low,double speed) {
        return new Piece(ring,low,low+.01,M,1,0,speed,0);
    }
    private static Pocket pocket(int lower,double area,double pressure,double vaporFraction,double gasC,double wallC) {
        double amount=pressure*(V+.01*area)/(K+gasC);
        return new Pocket(lower,lower+1,0,area,V,gasC,amount*(1-vaporFraction)/R,
                amount*vaporFraction/461.5,0,wallC,.002,2*A,0,0);
    }
    private static ThermoAssembly pair(Law law,Pocket c,double speed) {
        return create(law,List.of(piece(0,.1,speed),piece(0,.12,speed)),List.of(c),List.of(),List.of());
    }
    private static void ledger(Report zero,Report z) {
        assertEquals(zero.massKg(),z.massKg(),1e-15);
        assertEquals(z.inAirKg(),z.intakeAirKg()-z.escapedAirKg(),1e-16);
        assertEquals(z.airKg()-zero.airKg(),z.inAirKg()-zero.inAirKg(),1e-16);
        assertEquals(z.vaporKg()-zero.vaporKg(),zero.escapedVaporKg()-z.escapedVaporKg(),1e-16);
        assertEquals(z.momentumNs()-zero.momentumNs(),z.externalNs()-zero.externalNs(),1e-11);
        assertEquals(z.lossJ(),z.implicitJ()+z.fractureJ()+z.impactJ(),1e-12);
        assertEquals(z.pressureWorkJ()-zero.pressureWorkJ(),z.energyJ()-zero.energyJ()+z.lossJ()-zero.lossJ(),1e-9);
        assertEquals(zero.wallJ()-z.wallJ(),z.heatJ()-zero.heatJ(),1e-9);
        double flow=z.enthalpyJ()-zero.enthalpyJ();
        double total=z.energyJ()-zero.energyJ()+z.gasEnergyJ()-zero.gasEnergyJ()+z.wallJ()-zero.wallJ();
        assertEquals(flow,total+z.lossJ()-zero.lossJ()+z.ambientJ()-zero.ambientJ()+
                z.quadratureJ()-zero.quadratureJ(),1e-9);
    }

    @Test void finiteWallBothGivesAndReceivesHeatWithoutOvershoot() {
        for(double wall:new double[]{10,140}) {
            var c=pocket(0,0,ATM,0,75,wall);
            var x=pair(new Law(H,0,0,0,0,0,500),c,0);
            var start=x.report();
            double cg=c.airKg()*CV,cw=c.capacityJK();
            double eq=(cg*c.tempC()+cw*wall)/(cg+cw);
            x.advance(.005);
            var y=x.pockets().getFirst();
            double decay=exp(-.005*500*2*A*(1/cg+1/cw));
            assertEquals(eq+(75-eq)*decay,y.tempC(),1e-12);
            assertEquals(eq+(wall-eq)*decay,y.wallC(),1e-12);
            assertEquals(cg*(y.tempC()-75),x.report().heatJ(),1e-12);
            assertEquals(0,x.report().enthalpyJ());
            ledger(start,x.report());
        }
    }

    @Test void fixedVolumeBlowdownIntegratesEnthalpyAndFillingUsesExternalTemperature() {
        for(double pressure:new double[]{65000,150000}) {
            var c=pocket(0,0,pressure,0,75,120);
            var x=pair(VENT,c,.25);
            var before=x.report();
            x.advance(H,new Boundary(false,0,0,512,40));
            double end=ATM+(pressure-ATM)*exp(-500*H);
            var y=x.pockets().getFirst();
            assertEquals(end,x.pressurePa(y),1e-8);
            if(pressure>ATM) {
                assertEquals(c.airKg()*pow(end/pressure,1/GAMMA),y.airKg(),1e-18);
                assertEquals((K+75)*pow(end/pressure,1-1/GAMMA),y.tempC()+K,1e-11);
            } else {
                double admitted=(end-pressure)*V/(GAMMA*R*(K+40));
                assertEquals(admitted,x.report().intakeAirKg(),1e-18);
                assertEquals(admitted*1006*40,x.report().enthalpyJ(),1e-12);
            }
            assertEquals(abs(c.airKg()-y.airKg())*.25,x.report().flowImpulseScaleNs(),1e-18);
            assertEquals(y.airKg()*(.25-H*G),x.report().gasImpulseScaleNs(),1e-18);
            ledger(before,x.report());
        }
    }

    @Test void reverseMixedFlowTransfersSpeciesAndEnergyOnlyWhenTheSlotConnects() {
        for(double seal:new double[]{.015,0}) {
            var law=new Law(H,0,0,0,500,0,0);
            var x=create(law,List.of(piece(0,.1,0),piece(0,.12,0),piece(1,.1,0),piece(1,.12,0)),
                    List.of(pocket(0,0,70000,0,35,35),pocket(2,0,180000,.65,125,125)),
                    List.of(),List.of(new Port(0,1,seal)));
            var initial=x.report();
            x.advance(.001);
            var low=x.pockets().getFirst();var high=x.pockets().getLast();
            assertEquals(110000*(seal>0?1:exp(-.5)),x.pressurePa(high)-x.pressurePa(low),1e-6);
            assertEquals(seal==0,low.vaporKg()>0);
            assertEquals(seal==0,high.tempC()<125);
            assertEquals(seal==0,x.report().trafficKg()>0);
            assertEquals(initial.gasEnergyJ(),x.report().gasEnergyJ(),1e-12);
            assertEquals(0,x.report().enthalpyJ());
            ledger(initial,x.report());
        }
    }

    @Test void pairedForcesAndWorkUseTheSameStrokeAndPressureAsTheInsulatedGas() {
        for(double pressure:new double[]{70000,180000}) {
            var x=pair(new Law(H,0,0,1,0,0,0),pocket(0,A,pressure,0,80,100),.2);
            var initial=x.report();
            x.advance(H);
            var lo=x.pieces().getFirst();var hi=x.pieces().getLast();
            double dv=A*(hi.displacementM()-lo.displacementM());
            double p=pressure*pow((V+.01*A)/(V+.01*A+dv),GAMMA);
            assertEquals(p,x.pressurePa(x.pockets().getFirst()),1e-8);
            assertEquals((p-ATM)*A*H,M*(hi.velocityMs()-.2+G*H),1e-13);
            assertEquals((ATM-p)*A*H,M*(lo.velocityMs()-.2+G*H),1e-13);
            assertEquals((p-ATM)*dv,x.report().pressureWorkJ(),1e-14);
            assertTrue(x.report().quadratureJ()>0);
            assertEquals(0,x.report().heatJ());
            ledger(initial,x.report());
        }
    }

    @Test void partialExposureUsesAContinuousFiniteConductanceAndContactClosesIt() {
        var x=pair(VENT,pocket(0,0,160000,.5,120,120),0);
        var initial=x.report();
        x.advance(H,new Boundary(true,.114,.001,512,20));
        var z=x.pockets().getFirst();
        assertEquals(.5,z.exposed(),1e-14);
        assertEquals(.5,z.leak(),1e-14);
        assertEquals(ATM+(160000-ATM)*exp(-250*H),x.pressurePa(z),1e-8);
        assertTrue(x.report().escapedVaporKg()>0);
        ledger(initial,x.report());

        var settling=create(VENT,List.of(piece(0,0,0),piece(0,.02,-1)),
                List.of(pocket(0,0,150000,.3,90,90)),List.of(),List.of());
        var zero=settling.report();
        var outside=new Boundary(true,0,.0001,512,20);
        settling.advance(.02,outside);
        assertEquals(0,settling.pockets().getFirst().leak());
        assertEquals(M*G,settling.pockets().getFirst().contactN(),1e-9);
        assertEquals(2*M*G,settling.pieces().getFirst().baseN(),1e-9);
        double out=settling.report().escapedAirKg();
        settling.advance(.001,outside);
        assertEquals(out,settling.report().escapedAirKg());
        ledger(zero,settling.report());
    }

    @Test void buriedRuptureOpensOnlyAnUnobstructedFlankAndCanBeReplayed() {
        var pieces=List.of(piece(0,.1,0),piece(0,.12,.2),new Piece(1,.08,.16,M,1,0,0,0));
        var weak=new Bond(1,2,true,.01,A,1000,100,false);
        var gas=List.of(pocket(0,0,170000,.4,80,120));
        var room=new Boundary(true,.17,.001,512,25);
        var x=create(VENT,pieces,gas,List.of(weak),List.of());
        var zero=x.report();
        x.advance(H,room);
        assertTrue(x.bonds().getFirst().broken());
        assertEquals(0,x.report().escapedAirKg());
        assertTrue(x.report().fractureJ()>0);
        var frame=x.save();var a=x.branch();var b=restore(frame);
        a.advance(H,room);b.advance(H,room);
        assertArrayEquals(a.save(),b.save());
        assertArrayEquals(frame,x.save());
        assertEquals(1,b.pockets().getFirst().damage());
        assertEquals(0,b.pockets().getFirst().exposed());
        assertTrue(b.report().escapedAirKg()>0);
        x.advance(H,new Boundary(true,.17,.001,512,25,false));
        assertEquals(0,x.report().escapedAirKg());
        ledger(zero,b.report());
        var strong=new Bond(1,2,true,.01,A,1000,1.e6,false);
        var blocked=create(VENT,pieces,gas,List.of(weak,strong),List.of());
        blocked.advance(2*H,room);
        assertEquals(1,blocked.report().broken());
        assertEquals(0,blocked.report().escapedAirKg());
    }

    @Test void exhaustedSweepsRejectTheEntireIntervalAndCorruptFramesCannotResume() {
        var x=create(VENT,List.of(piece(0,2*G*H*H,0)),List.of(),List.of(),List.of());
        byte[] before=x.save();
        var limit=new Boundary(true,0,0,1,20);
        x.branch().advance(H,limit);
        assertThrows(IllegalStateException.class,()->x.advance(2*H,limit));
        assertArrayEquals(before,x.save());
        before[10]^=1;
        assertThrows(IllegalArgumentException.class,()->restore(before));
        assertThrows(IllegalArgumentException.class,()->new Law(H,0,0,1,0,0,Double.NaN));
    }

    @Test void connectedMaterialProjectionOwnsExactlyOneHeatStorePerSlitAndLeavesItsSourceUnchanged() {
        var cat=Ingredients.builtIn();
        var food=new Mixture().add(cat.get("flour"),.01,20).add(cat.get("water"),.018,20)
                .add(cat.get("egg"),.012,20);
        var cup=new CellularSlab.Vessel(PI*.032*.032,2*PI*.032,.03,21,100,25,.008,.85);
        var source=new AnnularBody(food,cup,190,8,.035,new CellularSlab.Network(20,15000,5,.016,1500,0,0),
                Transport.defaults(),MoistureMaterial.defaults(),new Cavities.Law(1.e-16,1.e-8,.25,.05,50,4),
                new AnnularBody.Coupling(2,500,10000,1,.0001,1),CavitySystem.Law.reference());
        for(int i=0;i<1920;i++)source.step(.25,KitchenBodyTest.HOT);
        var before=source.save();var sectors=source.read();
        var x=from(source,new Law(1.e-5,15000,1000,.5,500,5000,100));
        assertFalse(x.pockets().isEmpty());
        double expected=0;
        for(var c:x.pockets()){
            int ring=x.pieces().get(c.lower()).ring();
            var cell=sectors.get(ring).layers().get(c.cell());
            assertEquals(cell.c(),c.wallC());
            assertEquals(cell.enthalpyJ(),c.wallC()*c.capacityJK(),1e-10);
            assertEquals(cell.pressurePa(),x.pressurePa(c),1e-5);
            assertEquals(2*source.areasM2()[ring],c.faceM2());
            expected+=cell.enthalpyJ();
        }
        assertEquals(expected,x.report().wallJ(),1e-9);
        var start=x.report();
        var room=new Boundary(true,.03,.0001,4096,20);
        x.advance(.002,room);
        var copy=restore(x.save());
        x.advance(.002,room);copy.advance(.002,room);
        ledger(start,x.report());
        assertArrayEquals(x.save(),copy.save());
        assertArrayEquals(before,source.save());
    }
}
