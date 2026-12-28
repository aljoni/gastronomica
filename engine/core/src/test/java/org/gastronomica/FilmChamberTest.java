package org.gastronomica;

import org.gastronomica.WetChamber.Port;
import org.gastronomica.WetChamber.State;
import org.gastronomica.WetChamber.Tie;
import org.junit.jupiter.api.Test;
import static java.lang.StrictMath.*;
import static org.gastronomica.FilmChamber.*;
import static org.gastronomica.FilmChamber.Support.*;
import static org.gastronomica.WetChamber.ATM;
import static org.gastronomica.WetChamber.RA;
import static org.gastronomica.WetChamber.RV;
import static org.gastronomica.WetChamber.saturationPa;
import static org.junit.jupiter.api.Assertions.*;

class FilmChamberTest {
    static final double A=.001, V=2e-5, M=.01, G=9.80665;
    static final Tie NONE=new Tie(0,0);
    static final Port SHUT=new Port(0,0,0,0,.001);
    static final Film DRY=new Film(.03,.6,0,0,0,1,1);
    static final Film WET=new Film(.03,.6,.2,9,2*A,1,1);
    static Guides body(Support support,double area,Port port,Tie tie){
        return new Guides(area,V-area*.01,.01,M,M,support,tie,NONE,port,300);
    }
    static FilmChamber arm(Film f,double tg,double ti,double tw,double vapor,double liquid){
        return new FilmChamber(body(CLAMPED,A,SHUT,NONE),f,new State(2e-7,vapor,liquid,tg,tw,0,.01,0,0,0),ti);
    }
    static void balance(FilmChamber x,Step z,double dt,double power){
        FilmChamber y=z.next();
        var a=x.state();var b=y.state();
        assertEquals(x.energyJ()+power*dt+z.enthalpyJ(),y.energyJ()+z.ambientJ()+z.impactJ()+z.fractureJ()+z.implicitJ(),1e-10);
        assertEquals(x.wallJ()+power*dt,y.wallJ()+z.backingHeatJ(),1e-10);
        assertEquals(x.gasJ()+z.heatJ()+z.phaseJ()+z.enthalpyJ(),y.gasJ()+z.gaugeWorkJ()+z.ambientJ(),1e-10);
        assertEquals(x.interfaceJ()+x.liquidJ()+z.backingHeatJ(),y.interfaceJ()+y.liquidJ()+z.heatJ()+z.phaseJ(),1e-10);
        assertEquals(z.phaseJ(),z.latentJ()+z.phaseKg()*4180*(y.interfaceK()-273.15),1e-12);
        assertEquals(a.airKg()+z.airInKg(),b.airKg()+z.airOutKg(),1e-18);
        assertEquals(a.liquidKg()+a.vaporKg(),b.liquidKg()+b.vaporKg()+z.vaporOutKg(),1e-18);
        assertEquals(a.liquidKg()-b.liquidKg(),z.phaseKg(),1e-18);
        double pair=x.body().areaM2()*(z.appliedPa()-ATM)+z.contactN()-z.tieN();
        assertEquals(dt*(z.floorN()+z.lowerFixtureN()-pair-M*G),M*(b.lowerMs()-a.lowerMs()),1e-13);
        assertEquals(dt*(z.upperFixtureN()+pair-M*G),M*(b.upperMs()-a.upperMs()),1e-13);
        assertEquals(y.pressurePa(),z.appliedPa(),1e-7);
        assertEquals(0,b.baseM()*z.floorN(),1e-16);
        assertEquals(0,b.gapM()*z.contactN(),1e-16);
    }

    @Test void condensationIsSetBySurfaceRatherThanBulkSaturation(){
        var hot=arm(WET,345,390,390,12e-6,0);
        var cold=arm(WET,345,345,390,12e-6,0);
        assertTrue(hot.vaporPa()>saturationPa(hot.state().fluidK()));
        assertTrue(hot.vaporPa()<saturationPa(hot.interfaceK()));
        Step a=hot.step(1e-4,0),b=cold.step(1e-4,0);
        assertEquals(0,a.phaseKg());assertTrue(b.phaseKg()<0);
        assertTrue(b.next().interfaceK()>345&&b.next().state().fluidK()<345);
        balance(cold,b,1e-4,0);balance(hot,a,1e-4,0);
    }
    @Test void vapourPressureAndFiniteLiquidBoundRateInBothDirections(){
        for(double ti:new double[]{337,390}){
            var x=arm(WET,355,ti,360,10e-6,3e-6);
            var z=x.step(1e-5,2);var y=z.next();
            assertEquals((saturationPa(y.interfaceK())-y.vaporPa())*2*A*1e-5/(RV*y.interfaceK()),z.phaseKg(),1e-19);
            assertEquals(ti>360,z.phaseKg()>0);
            balance(x,z,1e-5,2);
        }
        var small=arm(WET,390,390,390,1e-6,1e-12);
        var z=small.step(1e-4,0);
        assertEquals(0,z.next().state().liquidKg());assertEquals(1e-12,z.phaseKg());
        balance(small,z,1e-4,0);
    }
    @Test void amountAndRateAreConfoundedWhenConductancesFixed(){
        var area=arm(new Film(.05,.2,3,2,A/4,1,2),345,345,390,12e-6,0);
        var rate=arm(new Film(.05,.2,3,2,A,.25,.5),345,345,390,12e-6,0);
        double maxLiquid=0;
        for(int i=0;i<500;i++){
            area=area.step(.0001,5).next();rate=rate.step(.0001,5).next();
            assertEquals(area.state(),rate.state());assertEquals(area.interfaceK(),rate.interfaceK());
            maxLiquid=max(maxLiquid,area.state().liquidKg());
        }
        assertTrue(maxLiquid>area.state().liquidKg());
    }
    @Test void closedDryThreeCapacityModeHasKnownDiscreteSolution(){
        double c=.02,m=c/(1006-RA),dt=.0001;
        var x=new FilmChamber(body(CLAMPED,A,SHUT,NONE),new Film(c,c,1,1,0,0,0),
                new State(m,0,0,360,360,0,.01,0,0,0),330);
        var z=x.step(dt,0);double amp=10/(1+3*dt/c);
        assertEquals(350+amp,z.next().state().fluidK(),1e-12);
        assertEquals(350-2*amp,z.next().interfaceK(),1e-12);
        assertEquals(350+amp,z.next().state().wallK(),1e-12);
        balance(x,z,dt,0);
    }
    @Test void isolatedFiniteSurfaceCondensesAndStoresEnergy(){
        var x=arm(new Film(.05,1,0,0,A,1,1),345,345,390,12e-6,0);
        Step z=x.step(.0001,0);
        assertEquals(0,z.heatJ());assertEquals(0,z.backingHeatJ());
        assertTrue(z.latentJ()<0&&z.next().pressurePa()<x.pressurePa());
        assertEquals(-z.latentJ(),.05*(z.next().interfaceK()-x.interfaceK()),1e-12);
        balance(x,z,.0001,0);
    }
    @Test void isolatedSaturationIsStationary(){
        double t=375;
        var x=arm(WET,t,t,t,V*saturationPa(t)/(RV*t),1e-6);
        var z=x.step(.001,0);
        assertEquals(0,z.phaseKg(),1e-19);assertEquals(t,z.next().interfaceK(),1e-12);
        assertEquals(t,z.next().state().fluidK(),1e-12);
        balance(x,z,.001,0);
    }
    @Test void suctionCanLiftFreeBaseAndFixtureMustPullDown(){
        for(Support support:Support.values()){
            var x=new FilmChamber(body(support,A,SHUT,NONE),DRY,new State(1e-5,0,0,340,340,0,.01,0,0,0),340);
            var z=x.step(1e-5,0);balance(x,z,1e-5,0);
            assertEquals(support==FLOOR,z.next().state().baseM()>0);
            assertEquals(support!=FLOOR,z.lowerFixtureN()<0);
            assertEquals(0,z.floorN());
        }
    }
    @Test void brokenTieConductsOnFollowingInterval(){
        var x=new FilmChamber(body(FLOOR,A,new Port(0,.02,0,0,.001),new Tie(100,.00001)),WET,
                new State(1e-5,14e-6,0,370,390,0,.01,0,0,0),350);
        var z=x.step(1e-5,0);var next=z.next().step(1e-5,0);
        assertTrue(z.fractureJ()>0&&z.next().state().broken()==1);
        assertEquals(0,z.portM2());assertTrue(next.portM2()>0);
        assertTrue(z.floorN()>0&&next.vaporOutKg()>0&&next.airOutKg()>0);
        balance(x,z,1e-5,0);balance(z.next(),next,1e-5,0);
    }
    @Test void intakeCarriesDryAirAlone(){
        var x=new FilmChamber(body(FLOOR,A,new Port(.00001,0,0,0,.001),NONE),WET,
                new State(2e-7,12e-6,0,345,390,0,.01,0,0,0),345);
        var z=x.step(1e-5,4);
        assertTrue(z.airInKg()>0&&z.enthalpyJ()>0);
        assertEquals(0,z.vaporOutKg());assertEquals(0,z.airOutKg());
        balance(x,z,1e-5,4);
    }
    @Test void bothSupportsCanEngageTogether(){
        var x=new FilmChamber(body(FLOOR,A,SHUT,NONE),DRY,new State(9e-6,0,0,350,350,0,.00001,0,-2,0),350);
        var z=x.step(.00001,0);
        assertTrue(z.floorN()>0&&z.contactN()>0&&z.impactJ()>0);
        balance(x,z,.00001,0);
    }
    @Test void wetStateAndRateLawRoundTripDuringMotion(){
        var x=new FilmChamber(body(FLOOR,A,new Port(0,.03,0,0,.001),new Tie(100,.001)),WET,
                new State(1e-5,14e-6,0,370,390,0,.01,0,0,0),350);
        for(int i=0;i<20;i++)x=x.step(.00001,-3).next();
        var bytes=x.save();var copy=FilmChamber.restore(bytes);
        assertEquals(x,copy);assertEquals(x.step(.00001,1),copy.step(.00001,1));
        bytes[14]^=1;
        assertThrows(IllegalArgumentException.class,()->FilmChamber.restore(bytes));
    }
    @Test void tinySurfaceAvoidsIterationCycleAtDryEndpoint(){
        var x=arm(new Film(1e-8,1,0,0,2*A,1,1),345,345,390,12e-6,0);
        for(int i=0;i<200;i++){
            Step z=x.step(5e-6,0);
            balance(x,z,5e-6,0);x=z.next();
        }
        assertTrue(x.state().liquidKg()>0&&x.state().liquidKg()<1e-12);
        assertEquals(x.vaporPa(),saturationPa(x.interfaceK()),1e-4);
    }
    @Test void overcoolingAndUnsupportedConfigurationFailWithoutMutation(){
        var x=arm(WET,345,345,390,12e-6,0);byte[] before=x.save();
        assertThrows(IllegalStateException.class,()->x.step(.1,-2000));
        assertThrows(IllegalArgumentException.class,()->new Film(0,1,1,1,A,1,1));
        assertThrows(IllegalArgumentException.class,()->new FilmChamber(x.body(),WET,
                new State(1e-5,0,0,350,350,0,.01,0,1,0),350));
        assertArrayEquals(before,x.save());
    }
}
