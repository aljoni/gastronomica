package org.gastronomica;

import static java.lang.StrictMath.*;
import org.gastronomica.FilmChamber.*;
import static org.gastronomica.SeededChamber.*;
import static org.gastronomica.WetChamber.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SeededChamberTest {
    static final double V=2e-5, D=2e-7, CL=4180;
    static final Tie NONE=new Tie(0,0);
    static final Port CLOSED=new Port(0,0,0,0,.001);
    static final Film ACTIVE=new Film(.05,2,1,2,.001,1,1);
    static Cloud law(double r,double fraction,double speed,double k){
        return new Cloud(D,r,1000,fraction,speed,k,Area.GROWING,Coupling.DISTINCT);
    }
    static final Cloud ORDINARY=law(2e-6,.5,8,.03);
    static SeededChamber test(Cloud cloud,double gas,double drops,double vapor,double water){
        var frame=new Guides(.001,V-1e-5,.01,.01,.01,Support.CLAMPED,NONE,NONE,CLOSED,300);
        var s=new State(2e-7,vapor,0,gas,369,0,.01,0,0,0);
        return new SeededChamber(new FilmChamber(frame,ACTIVE,s,345),cloud,water,drops);
    }
    static void ledger(SeededChamber x,Exchange e){
        var y=e.next();
        assertEquals(x.waterKg()-e.phaseKg(),y.waterKg(),1e-20);
        assertEquals(x.chamber().state().vaporKg()+e.phaseKg(),y.chamber().state().vaporKg(),1e-20);
        assertEquals(x.energyJ(),y.energyJ(),1e-11);
        assertEquals(x.chamber().gasJ()+e.phaseJ()+e.heatJ(),y.chamber().gasJ(),1e-12);
        assertEquals(x.suspendedJ()-e.phaseJ()-e.heatJ(),y.suspendedJ(),1e-12);
        assertEquals(e.phaseKg()*(2500900-2445*(y.dropK()-ZERO)),e.latentJ(),1e-14);
    }
    @Test void analyticalThermalRelaxation(){
        double v=1e-6,dt=1e-5;
        var a=test(law(2e-6,1,0,.03),360,350,v,D);
        var z=a.exchange(dt);ledger(a,z);
        double h=dt*.03*(3*D/(1000*2e-6))/2e-6;
        double difference=10/(1+h*(1/(D*CL)+1/(v*(1735-RV)+2e-7*(1006-RA))));
        assertEquals(difference,z.next().chamber().state().fluidK()-z.next().dropK(),1e-12);
        assertEquals(-h*difference,z.heatJ(),1e-15);
        assertEquals(0,z.phaseKg());
    }
    @Test void saturationAtRest(){
        double t=370;
        var a=test(ORDINARY,t,t,V*saturationPa(t)/(RV*t),D);
        var z=a.exchange(2e-6);ledger(a,z);
        assertEquals(0,z.phaseKg(),1e-18);
        assertEquals(t,z.next().dropK(),1e-10);
    }
    @Test void hotterSuspensionCanEvaporateInSupersaturatedGas(){
        var a=test(ORDINARY,345,390,12e-6,D);
        assertTrue(a.chamber().vaporPa()>saturationPa(345));
        var z=a.exchange(1e-6);ledger(a,z);
        assertTrue(z.phaseKg()>0);
        assertTrue(z.next().radiusM()<a.radiusM());
    }
    @Test void coldSuspensionAcceptsLatentHeatBeforeConduction(){
        var a=test(law(2e-6,.5,8,0),345,345,12e-6,D);
        var z=a.exchange(1e-6);ledger(a,z);
        assertTrue(z.phaseKg()<0&&z.next().dropK()>345);
        assertTrue(z.next().chamber().state().fluidK()<345);
        assertEquals(0,z.heatJ(),0);
        assertEquals(4*PI*a.cloud().count()*pow(z.next().radiusM(),2),z.next().geometricM2(),1e-18);
    }
    @Test void commonTemperatureIsASeparateConservativeLimit(){
        var c=new Cloud(D,2e-6,1000,.5,8,0,Area.GROWING,Coupling.COMMON);
        var a=test(c,345,345,12e-6,D);
        var z=a.exchange(1e-6);ledger(a,z);
        assertEquals(z.next().dropK(),z.next().chamber().state().fluidK());
        assertTrue(z.next().dropK()>345);
        assertTrue(z.heatJ()>0);
    }
    @Test void exhaustedSeedCannotRenucleate(){
        var a=test(ORDINARY,430,430,1e-6,1e-12);
        var z=a.exchange(.001);ledger(a,z);
        assertEquals(0,z.next().waterKg());
        assertEquals(0,z.next().activeM2());
        var empty=test(ORDINARY,345,345,12e-6,0);
        assertEquals(empty,empty.exchange(.001).next());
        assertEquals(empty.chamber().step(1e-6,0).next(),empty.step(1e-6,0,Order.CLOUD_FIRST).next().chamber());
    }
    @Test void twoExactFamiliesOfIndistinguishableDynamics(){
        var a=test(ORDINARY,345,345,12e-6,D);
        var b=test(law(2e-6,1,4,.03),345,345,12e-6,D);
        var c=test(law(4e-6,.5,16,.12),345,345,12e-6,D);
        for(int j=0;j<100;j++){
            a=a.step(5e-6,0,Order.CLOUD_FIRST).next();
            b=b.step(5e-6,0,Order.CLOUD_FIRST).next();
            c=c.step(5e-6,0,Order.CLOUD_FIRST).next();
            for(var trial:new SeededChamber[]{b,c}){
                assertEquals(a.chamber(),trial.chamber());assertEquals(a.dropK(),trial.dropK());
                assertEquals(a.waterKg(),trial.waterKg());
            }
            assertEquals(2*a.radiusM(),c.radiusM());
        }
    }
    @Test void motionLeakAndRuptureBothOrders(){
        var s=test(ORDINARY,385,360,17e-6,D);
        var frame=new Guides(.001,V-1e-5,.01,.01,.01,Support.FLOOR,new Tie(200,.00001),
                NONE,new Port(1e-6,.02,0,0,.001),300);
        var x=new SeededChamber(new FilmChamber(frame,ACTIVE,s.chamber().state(),345),ORDINARY,D,360);
        for(var order:Order.values()){
            var z=x.step(1e-5,2,order);var m=z.mechanics();var y=z.next();
            assertEquals(x.energyJ()+2e-5+m.enthalpyJ(),y.energyJ()+m.ambientJ()+m.impactJ()+m.fractureJ()+m.implicitJ(),1e-10);
            assertTrue(m.vaporOutKg()>0&&m.fractureJ()>0&&m.gaugeWorkJ()>0);
            assertEquals(m.appliedPa()+z.pressureChangePa(),y.chamber().pressurePa(),1e-9);
            assertEquals(1e-5*(m.floorN()-.02*9.80665),y.chamber().momentumNs(),1e-12);
        }
    }
    @Test void deterministicRestartAndAtomicRejection(){
        var x=test(ORDINARY,345,345,12e-6,D).step(2e-6,0,Order.CLOUD_LAST).next();
        var before=x.save();
        assertThrows(IllegalStateException.class,()->x.step(1,-1e6,Order.CLOUD_FIRST));
        assertThrows(IllegalArgumentException.class,()->x.exchange(Double.NaN));
        assertThrows(IllegalArgumentException.class,()->law(0,1,1,1));
        assertThrows(IllegalArgumentException.class,()->test(ORDINARY,345,345,12e-6,-1));
        assertArrayEquals(before,x.save());
        assertEquals(x.step(1e-5,0,Order.CLOUD_FIRST),SeededChamber.restore(before).step(1e-5,0,Order.CLOUD_FIRST));
        before[8]^=1;
        assertThrows(IllegalArgumentException.class,()->SeededChamber.restore(before));
    }
}
