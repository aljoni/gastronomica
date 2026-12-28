package org.gastronomica;

import org.gastronomica.WetChamber.Port;
import org.gastronomica.WetChamber.State;
import org.gastronomica.WetChamber.Tie;
import org.gastronomica.FilmChamber.Film;
import org.gastronomica.FilmChamber.Guides;
import org.gastronomica.FilmChamber.Support;
import org.junit.jupiter.api.Test;
import static java.lang.StrictMath.*;
import static org.gastronomica.MistChamber.*;
import static org.gastronomica.FilmChamber.Support.*;
import static org.gastronomica.WetChamber.ATM;
import static org.gastronomica.WetChamber.RA;
import static org.gastronomica.WetChamber.RV;
import static org.gastronomica.WetChamber.ZERO;
import static org.gastronomica.WetChamber.saturationPa;
import static org.junit.jupiter.api.Assertions.*;

class MistChamberTest {
    static final double A=.001, V=2e-5, M=.01, G=9.80665;
    static final Tie NONE=new Tie(0,0);
    static final Port SHUT=new Port(0,0,0,0,.001);
    static final Film DRY=new Film(.05,.6,0,0,0,1,1);
    static final Film WET=new Film(.05,.6,0,0,2*A,1,1);
    static final Suspension ON=new Suspension(2*A,1,1);
    static Guides body(Support support,Port port,Tie tie){
        return new Guides(A,V-A*.01,.01,M,M,support,tie,NONE,port,300);
    }
    static MistChamber arm(Film f,double tg,double ti,double v,double film,double mist){
        return new MistChamber(body(CLAMPED,SHUT,NONE),f,new State(2e-7,v,film,tg,390,0,.01,0,0,0),ti,ON,mist);
    }
    static void balance(MistChamber x,Step z,double dt,double power){
        MistChamber y=z.next();
        var a=x.state();var b=y.state();
        assertEquals(x.energyJ()+power*dt+z.enthalpyJ(),y.energyJ()+z.ambientJ()+z.impactJ()+z.fractureJ()+z.implicitJ(),1e-10);
        assertEquals(x.wallJ()+power*dt,y.wallJ()+z.backingHeatJ(),1e-10);
        assertEquals(x.gasJ()+x.mistJ()+z.heatJ()+z.phaseJ()+z.enthalpyJ(),y.gasJ()+y.mistJ()+z.gaugeWorkJ()+z.ambientJ(),1e-10);
        assertEquals(x.interfaceJ()+x.liquidJ()+z.backingHeatJ(),y.interfaceJ()+y.liquidJ()+z.heatJ()+z.phaseJ(),1e-10);
        assertEquals(a.airKg()+z.airInKg(),b.airKg()+z.airOutKg(),1e-18);
        assertEquals(a.vaporKg()+z.phaseKg()+z.mistPhaseKg(),b.vaporKg()+z.vaporOutKg(),1e-18);
        assertEquals(x.mistKg()-z.mistPhaseKg(),y.mistKg()+z.mistOutKg(),1e-18);
        assertEquals(a.liquidKg()-b.liquidKg(),z.phaseKg(),1e-18);
        double pair=A*(z.appliedPa()-ATM)+z.contactN()-z.tieN();
        assertEquals(dt*(z.floorN()+z.lowerFixtureN()-pair-M*G),M*(b.lowerMs()-a.lowerMs()),1e-13);
        assertEquals(dt*(z.upperFixtureN()+pair-M*G),M*(b.upperMs()-a.upperMs()),1e-13);
        assertEquals(y.pressurePa(),z.appliedPa(),1e-7);
        assertEquals(0,b.baseM()*z.floorN(),1e-16);
        assertEquals(0,b.gapM()*z.contactN(),1e-16);
        assertEquals(z.mistOutKg()*4180*(b.fluidK()-ZERO),z.mistOutJ(),1e-14);
        double expected=dt*x.suspension().areaM2()*x.suspension().speedMs()
                *(saturationPa(b.fluidK())-y.vaporPa())/(RV*b.fluidK());
        assertEquals(min(x.mistKg(),expected),z.mistPhaseKg(),1e-18);
    }

    @Test void aWarmSurfaceMayStayDryWhileMistAppears(){
        var x=arm(WET,345,390,12e-6,0,0);
        var z=x.step(5e-6,0);
        assertEquals(0,z.phaseKg());assertTrue(z.mistPhaseKg()<0);
        assertTrue(z.next().state().fluidK()>345);
        balance(x,z,5e-6,0);
    }

    @Test void bothPathsShareTheSameSupply(){
        var x=arm(WET,345,345,12e-6,0,0);
        var z=x.step(5e-6,0);var y=z.next();
        assertTrue(z.mistPhaseKg()<0&&z.phaseKg()<0);
        assertEquals(5e-6*2*A*(saturationPa(y.interfaceK())-y.vaporPa())/(RV*y.interfaceK()),z.phaseKg(),1e-18);
        assertEquals(-z.latentJ(),.05*(y.interfaceK()-x.interfaceK()),1e-12);
        assertEquals(z.mistPhaseKg()*(2500900-2445*(y.state().fluidK()-ZERO)),z.mistLatentJ(),1e-12);
        balance(x,z,5e-6,0);
    }

    @Test void warmerGasCanEvaporateMistWhileTheSurfaceCollectsWater(){
        var x=arm(WET,390,335,12e-6,0,1e-7);
        var z=x.step(5e-6,0);
        assertTrue(z.mistPhaseKg()>0&&z.phaseKg()<0);
        balance(x,z,5e-6,0);
    }

    @Test void tinyInventoriesCanBothBeExhausted(){
        var x=arm(WET,390,390,1e-6,2e-12,1e-12);
        var z=x.step(1e-4,0);
        assertEquals(0,z.next().mistKg());assertEquals(0,z.next().state().liquidKg());
        balance(x,z,1e-4,0);
    }

    @Test void saturatedMixtureIsStationary(){
        double t=375;
        var x=arm(WET,t,t,V*saturationPa(t)/(RV*t),1e-6,1e-6);
        var z=x.step(.001,0);
        assertEquals(0,z.phaseKg(),1e-19);assertEquals(0,z.mistPhaseKg(),1e-19);
        assertEquals(t,z.next().state().fluidK(),1e-12);
        balance(x,z,.001,0);
    }

    @Test void uptakeAreaAndSpeedAreConfounded(){
        var x=arm(WET,345,345,12e-6,0,0);
        var a=new MistChamber(x.body(),WET,x.state(),345,new Suspension(A/4,1,1),0);
        var b=new MistChamber(x.body(),WET,x.state(),345,new Suspension(A,.25,1),0);
        for(int i=0;i<200;i++){
            a=a.step(5e-6,0).next();b=b.step(5e-6,0).next();
            assertEquals(a.state(),b.state());assertEquals(a.mistKg(),b.mistKg());
        }
        assertTrue(a.mistKg()>0);
    }

    @Test void noActiveSitesPreservesTheSurfaceOnlySolution(){
        var s=arm(WET,345,345,12e-6,0,0);
        var x=new MistChamber(s.body(),WET,s.state(),345,new Suspension(0,1,1),0);
        var y=new FilmChamber(s.body(),WET,s.state(),345);
        for(int i=0;i<200;i++){
            x=x.step(5e-6,0).next();y=y.step(5e-6,0).next();
            assertEquals(x.state(),y.state());assertEquals(x.interfaceK(),y.interfaceK());
            assertEquals(0,x.mistKg());
        }
    }

    @Test void retainedLiquidAddsHeatCapacityWithoutAddingPressure(){
        double dt=1e-4,c=.02;
        double a=c/2/(1006-RA),d=c/2/4180;
        var x=new MistChamber(body(CLAMPED,SHUT,NONE),new Film(c,c,1,1,0,1,1),
                new State(a,0,0,360,360,0,.01,0,0,0),330,new Suspension(0,0,0),d);
        var z=x.step(dt,0);double amp=10/(1+3*dt/c);
        assertEquals(350+amp,z.next().state().fluidK(),1e-12);
        assertEquals(350-2*amp,z.next().interfaceK(),1e-12);
        assertEquals(z.appliedPa(),a*RA*(350+amp)/V,1e-7);
        balance(x,z,dt,0);
    }

    @Test void gasAndSuspensionOutflowSampleTheSameVolume(){
        for(double carry:new double[]{0,.25,1}){
            var x=new MistChamber(body(CLAMPED,new Port(.00001,0,0,0,.001),NONE),DRY,
                    new State(1e-5,14e-6,0,370,390,0,.01,0,0,0),350,new Suspension(2*A,1,carry),2e-7);
            var z=x.step(1e-5,0);var y=z.next();
            assertTrue(z.airOutKg()>0);
            assertEquals(carry*z.airOutKg()/y.state().airKg(),z.mistOutKg()/y.mistKg(),1e-14);
            balance(x,z,1e-5,0);
        }
    }

    @Test void intakeCarriesNoLiquidOrVapour(){
        var x=new MistChamber(body(FLOOR,new Port(.00001,0,0,0,.001),NONE),WET,
                new State(2e-7,12e-6,0,345,390,0,.01,0,0,0),345,ON,1e-7);
        var z=x.step(1e-5,4);
        assertTrue(z.airInKg()>0&&z.enthalpyJ()>0);
        assertEquals(0,z.mistOutKg());assertEquals(0,z.vaporOutKg());
        balance(x,z,1e-5,4);
    }

    @Test void ventOpensAfterFractureWithIndependentMotion(){
        var x=new MistChamber(body(FLOOR,new Port(0,.02,0,0,.001),new Tie(100,.00001)),WET,
                new State(1e-5,14e-6,0,370,390,0,.01,0,0,0),350,ON,1e-7);
        var z=x.step(1e-5,0);var next=z.next().step(1e-5,0);
        assertTrue(z.fractureJ()>0&&z.next().state().broken()==1);
        assertEquals(0,z.portM2());assertTrue(next.portM2()>0&&next.mistOutKg()>0);
        assertTrue(z.floorN()>0&&next.vaporOutKg()>0);
        balance(x,z,1e-5,0);balance(z.next(),next,1e-5,0);
    }

    @Test void wetSurfacesAndSuspendedWaterSurviveCheckpoint(){
        var x=arm(WET,345,345,12e-6,0,0).step(5e-6,0).next();
        assertTrue(x.mistKg()>0&&x.state().liquidKg()>0);
        var bytes=x.save();var y=MistChamber.restore(bytes);
        assertEquals(x,y);assertEquals(x.step(.00001,1),y.step(.00001,1));
        bytes[12]^=1;
        assertThrows(IllegalArgumentException.class,()->MistChamber.restore(bytes));
    }

    @Test void rejectInvalidInputsWithoutMutation(){
        var x=arm(WET,345,345,12e-6,0,0);byte[] before=x.save();
        assertThrows(IllegalStateException.class,()->x.step(.1,-2000));
        assertThrows(IllegalArgumentException.class,()->new Suspension(A,1,1.2));
        assertThrows(IllegalArgumentException.class,()->new Suspension(-1,1,1));
        assertThrows(IllegalArgumentException.class,()->new MistChamber(x.body(),WET,x.state(),345,ON,-1));
        assertArrayEquals(before,x.save());
    }
}
