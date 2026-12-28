package org.gastronomica;

import org.junit.jupiter.api.Test;
import static java.lang.StrictMath.*;
import static org.gastronomica.WetChamber.*;
import static org.gastronomica.WetChamber.Phase.*;
import static org.junit.jupiter.api.Assertions.*;

/** Independent balance and limiting tests for a single wet, venting, deforming chamber. */
class WetChamberTest {
    private static final double A=.001, B=1e-5, M=.01, G=9.80665;
    private static final Tie NONE=new Tie(0,0);
    private static final Port CLOSED=new Port(0,0,0,0,.001);

    private static WetChamber make(Phase phase,double k,double h,Port z,boolean fixed,double area,State state) {
        return new WetChamber(new Law(area,B,.01,M,M,fixed,NONE,NONE,z,.002,1,h,320,phase,k),state);
    }
    private static State dry(double t,double wall,double mass,double b,double gap,double speed) {
        return new State(mass,0,0,t,wall,b,gap,0,speed,0);
    }
    private static void close(WetChamber x,Step z,double dt,double power) {
        var y=z.next();var s=y.state();var a=x.state();
        assertEquals(x.energyJ()+dt*power+z.enthalpyJ(),y.energyJ()+z.ambientJ()+z.fractureJ()+z.impactJ()+z.implicitJ(),2e-10);
        assertEquals(x.fluidJ()+z.heatJ()+z.enthalpyJ(),y.fluidJ()+z.gaugeWorkJ()+z.ambientJ(),2e-10);
        assertEquals(x.wallJ()+dt*power,y.wallJ()+z.heatJ(),2e-10);
        assertEquals(x.momentumNs()+dt*(z.floorN()-G*(x.law().lowerKg()+x.law().upperKg()))+z.fixtureNs(),y.momentumNs(),1e-12);
        assertEquals(a.airKg()+z.airInKg(),s.airKg()+z.airOutKg(),1e-17);
        assertEquals(a.liquidKg()+a.vaporKg(),s.liquidKg()+s.vaporKg()+z.vaporOutKg(),1e-17);
        assertEquals(y.pressurePa(),z.appliedPa(),1e-7);
        assertEquals(0,z.floorN()*s.baseM(),1e-12);
        assertEquals(0,z.contactN()*s.gapM(),1e-12);
        assertTrue(z.impactJ()>=0&&z.implicitJ()>=0&&z.fractureJ()>=0&&z.contactN()>=0&&z.floorN()>=0);
    }

    @Test void closedFlashReproducesIndependentVIIIChallenge(){
        double t=73.77687888295165+ZERO,air=2.435064566263085E-7,v=1.2133218370850835E-5;
        double volume=t*(air*RA+v*RV)/99416.67605027558;
        var s=new State(air,v,0,t,370,0,(volume-B)/A,0,0,0);
        var x=make(EQUILIBRIUM,0,0,CLOSED,true,A,s);
        var z=x.step(.001,0);close(x,z,.001,0);
        var y=z.next();
        assertEquals(-1908.324,x.pressurePa()-ATM,.001);
        assertEquals(4049,y.pressurePa()-ATM,2);
        assertEquals(.2022,y.state().liquidKg()*1e6,.0001);
        assertEquals(saturationPa(y.state().fluidK()),y.state().vaporKg()*RV*y.state().fluidK()/volume,1e-6);
        assertEquals(101418,saturationPa(373.15),2);
    }

    @Test void filmRateUsesEndStateAndCannotOverdrawLiquid(){
        var s=new State(1e-6,6e-6,0,335,370,0,0,0,0,0);
        var x=make(FINITE,.5,0,CLOSED,true,A,s);
        var z=x.step(.0001,0);close(x,z,.0001,0);
        var f=z.next().state();
        assertEquals(.0001*.5*.002*(f.vaporKg()/B-saturationPa(f.fluidK())/(RV*f.fluidK())),f.liquidKg(),1e-17);
        assertTrue(f.liquidKg()>0&&f.fluidK()>335);
        var dry=make(FINITE,10,0,CLOSED,true,A,new State(1e-5,0,1e-10,360,360,0,0,0,0,0));
        var result=dry.step(.01,0);close(dry,result,.01,0);
        assertEquals(0,result.next().state().liquidKg());
        assertTrue(result.next().state().fluidK()<360);
    }

    @Test void finiteRateLimitsAndTimeRefinement(){
        var s=new State(3e-7,6e-6,0,335,370,0,0,0,0,0);
        var frozen=make(FROZEN,1,0,CLOSED,true,A,s);
        var x=make(FINITE,0,0,CLOSED,true,A,s);
        assertEquals(frozen.step(.001,0).next().state(),x.step(.001,0).next().state());
        double exact=make(EQUILIBRIUM,0,0,CLOSED,true,A,s).step(.001,0).next().pressurePa();
        double last=Double.POSITIVE_INFINITY;
        for(int n:new int[]{1,2,4,8}){
            var y=make(FINITE,1,0,CLOSED,true,A,s);
            for(int i=0;i<n;i++)y=y.step(.001/n,0).next();
            assertTrue(abs(y.pressurePa()-exact)<last);last=abs(y.pressurePa()-exact);
        }
        var rapid=make(FINITE,1e5,0,CLOSED,true,A,s);
        assertEquals(exact,rapid.step(.01,0).next().pressurePa(),.1);
    }

    @Test void wallHeatRelaxesAtFiniteCapacity(){
        double m=1e-5,c=m*(1006-RA),t=310,wall=370,dt=.01,h=100;
        var x=make(FROZEN,0,h,CLOSED,true,A,dry(t,wall,m,0,0,0));
        var z=x.step(dt,0);close(x,z,dt,0);
        assertEquals((wall-t)*.002*h*dt/(1+.002*h*dt*(1+1/c)),z.heatJ(),1e-12);
        assertTrue(t<z.next().state().fluidK()&&wall>z.next().state().wallK());
    }

    @Test void dryAdiabaticPistonConvergesToPoissonLaw(){
        double mass=150000*2*B/(RA*370);
        double previous=Double.POSITIVE_INFINITY;
        for(int n:new int[]{50,100,200,400}){
            var x=make(FROZEN,0,0,CLOSED,false,A,dry(370,315,mass,0,.01,0));
            double dt=.001/n;
            for(int i=0;i<n;i++){
                var z=x.step(dt,0);close(x,z,dt,0);x=z.next();
            }
            double error=abs(x.pressurePa()-150000*pow(2*B/x.volumeM3(),1006/(1006-RA)));
            assertTrue(error<previous*.55&&x.volumeM3()>2*B);previous=error;
        }
    }

    @Test void freeFallWithNoLoadAndBaseReaction(){
        var x=make(FROZEN,0,0,CLOSED,false,0,dry(320,320,1e-5,.001,.01,0));
        var z=x.step(.001,0);close(x,z,.001,0);
        assertEquals(-G*.001,z.next().state().upperMs(),1e-14);
        assertEquals(z.next().state().lowerMs(),z.next().state().upperMs(),1e-14);
        var y=make(FROZEN,0,0,CLOSED,false,0,dry(320,320,1e-5,0,0,0));
        var stop=y.step(.001,0);close(y,stop,.001,0);
        assertEquals(G*M,stop.contactN(),1e-13);assertEquals(2*G*M,stop.floorN(),1e-13);
    }

    @Test void independentContactImpactAndReopening(){
        for(double mass:new double[]{9e-6,1.2e-5}){
            var x=make(FROZEN,0,0,CLOSED,false,A,dry(350,350,mass,0,.00001,-2));
            var z=x.step(.00001,0);close(x,z,.00001,0);
            assertTrue(z.contactN()>0&&z.impactJ()>0);
            assertEquals(0,z.next().state().gapM());
            // Position-level contact can retain closing speed on first arrival.
            var stop=z.next().step(.00001,0);close(z.next(),stop,.00001,0);
            assertEquals(0,stop.next().state().gapM());
            assertEquals(0,stop.next().state().upperMs(),1e-12);
            var a=stop.next().step(.00001,0);close(stop.next(),a,.00001,0);
            if(mass==9e-6){
                assertTrue(a.next().pressurePa()<ATM&&a.contactN()>0);
                assertEquals(0,a.next().state().gapM());
            }else{
                assertTrue(a.next().pressurePa()>ATM&&a.contactN()==0&&a.next().state().gapM()>0);
            }
        }
    }

    @Test void twoWayPortCarriesEnthalpy(){
        for(double p:new double[]{50000,101325,180000,250000}){
            var x=make(FROZEN,0,0,new Port(1e-5,0,0,0,.001),true,A,dry(350,350,p*B/(RA*350),0,0,0));
            var z=x.step(.00001,0);close(x,z,.00001,0);
            if(p>ATM)assertTrue(z.airOutKg()>0&&z.airInKg()==0&&z.next().state().fluidK()<350);
            else if(p<ATM)assertTrue(z.airOutKg()==0&&z.airInKg()>0);
            else assertEquals(0,z.airInKg()+z.airOutKg(),1e-16);
            assertTrue(abs(z.next().pressurePa()-ATM)<=abs(p-ATM)+1e-7);
        }
    }

    @Test void permeationUsesUpstreamDensityAndPressureSquared(){
        var x=make(FROZEN,0,0,new Port(0,0,A,2e-15,.002),true,A,dry(355,355,1.6e-5,0,0,0));
        var z=x.step(.001,0);close(x,z,.001,0);
        double p=z.appliedPa();
        assertEquals(.001*A*2e-15*(p*p-ATM*ATM)/(2*2e-5*.002*RA*z.next().state().fluidK()),z.airOutKg(),1e-18);
    }

    @Test void failureAndRestartRetainAllInventories(){
        var law=new Law(A,B,.01,M,M,false,new Tie(100,.001),new Tie(50,.01),
                new Port(0,.02,0,0,.001),.002,1,100,320,FINITE,1);
        var x=new WetChamber(law,new State(1e-6,1.7e-5,0,362,400,0,.01,0,0,0));
        var z=x.step(.0001,1);close(x,z,.0001,1);
        assertEquals(1,z.next().state().broken());assertEquals(0,z.portM2());
        assertTrue(z.fractureJ()>0);
        var copy=WetChamber.restore(z.next().save());
        var a=copy.step(.0001,1);close(copy,a,.0001,1);
        assertEquals(z.next().step(.0001,1),a);assertTrue(a.portM2()>0);
        var bytes=copy.save();bytes[45]^=1;
        assertThrows(IllegalArgumentException.class,()->WetChamber.restore(bytes));
    }

    @Test void dryOutRequiringSubFreezingTemperatureRejectedEvenAtTinyEnergy(){
        var law=new Law(0,1e-12,.001,.001,.001,true,NONE,NONE,CLOSED,0,.001,0,300,EQUILIBRIUM,1);
        var x=new WetChamber(law,new State(1e-16,0,1e-17,273.16,300,0,0,0,0,0));
        var before=x.save();
        assertThrows(IllegalStateException.class,()->x.step(.001,0));
        assertArrayEquals(before,x.save());
        var more=new WetChamber(law,new State(1e-16,0,1e-17,300,300,0,0,0,0,0));
        assertThrows(IllegalStateException.class,()->more.step(.001,0));
        var warm=new WetChamber(law,new State(1e-16,0,1e-19,300,300,0,0,0,0,0));
        var y=warm.step(.001,0).next();
        assertEquals(0,y.state().liquidKg());
        assertTrue(y.state().fluidK()<300);
        assertEquals(warm.fluidJ(),y.fluidJ(),1e-25);
    }

    @Test void rejectionLeavesInitialStateIntact(){
        var x=make(EQUILIBRIUM,0,100,CLOSED,true,A,dry(330,350,1e-5,0,0,0));
        var before=x.save();
        assertThrows(IllegalArgumentException.class,()->x.step(.001,Double.NaN));
        assertThrows(RuntimeException.class,()->x.step(.1,-1e4));
        assertThrows(IllegalArgumentException.class,()->saturationPa(264));
        assertArrayEquals(before,x.save());
    }
}
