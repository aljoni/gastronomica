package org.gastronomica;

import java.util.Arrays;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TiltingFilmTest {
    static final TiltingFilm.Fluid F = new TiltingFilm.Fluid(900,2000,0,5,60,.03,.03);
    static double[] fill(int n,double x){var a=new double[n];Arrays.fill(a,x);return a;}
    static TiltingFilm make(double[] h,double contact){
        return new TiltingFilm(F,.1,.02,h,fill(h.length,15),45,8,contact);
    }

    @Test void stationaryAndAnalyticHeatExchange(){
        var f=make(fill(16,.001),0);
        f.advanceTo(5,.1,.8);
        assertEquals(0,f.budget().residualJ(),0);
        assertEquals(15,f.temperature(0));
        double cl=3.6,cs=8,k=.002*20;
        double eq=(cl*15+cs*45)/(cl+cs);
        double analytic=eq+(15-eq)*Math.exp(-30*k*(1/cl+1/cs));
        double previous=1;
        for(double dt:new double[]{.04,.02,.01,.005}){
            var g=make(fill(4,.001),20);
            g.advanceTo(30,dt,.8);
            double err=Math.abs(g.temperature(0)-analytic);
            assertTrue(err<previous*.51 && err>0);
            previous=err;
            assertEquals(0,g.budget().residualJ(),1e-9);
            assertEquals(0,g.flux(1),0);
        }
    }

    @Test void analyticUniformSlopeAndSteadyHydrostaticHead(){
        var f=make(fill(16,.001),0);
        f.tilt(.3);
        double theta=Math.toRadians(.3);
        assertEquals(-.02*900*900*9.80665*1e-9*Math.sin(theta)/.09,f.flux(5),1e-17);
        f.advanceTo(300,1,.8);
        for(int i=0;i<16;i++)assertEquals(.001-(i-7.5)*.1/16*Math.tan(theta),f.depth(i),1e-10);
        assertEquals(0,f.flux(15));
        assertTrue(f.budget().dissipatedJ()>0);
        assertEquals(0,f.budget().residualJ(),1e-9);
    }

    @Test void pulseDecayAgreesWithLinearisedContinuum(){
        double prev=1;
        for(int n:new int[]{8,16,32,64}){
            var h=fill(n,.001);
            for(int i=0;i<n;i++) h[i]+=1e-8*Math.cos((i+.5)*Math.PI/n);
            var f=make(h,0);
            f.advanceTo(6,1,.1);
            double amp=0;
            for(int i=0;i<n;i++)amp+=2*(f.depth(i)-.001)*Math.cos((i+.5)*Math.PI/n)/n/1e-8;
            double error=Math.abs(amp-Math.exp(-6*900*9.80665*1e-9/.09*Math.pow(Math.PI/.1,2)));
            assertTrue(error<prev*.27,Double.toString(error));
            prev=error;
        }
    }

    @Test void turnPreservesBothSourcesAndBalancesMechanicalAndSensibleEnergy(){
        var g=make(fill(32,.001),50);
        g.tilt(.35);
        double u=g.budget().potentialJ();
        g.advanceTo(20,.2,.85);
        assertEquals(u-g.budget().potentialJ(),g.budget().dissipatedJ(),1e-16);
        assertTrue(g.originB(15)>0);
        g.tilt(-.35);
        assertTrue(g.flux(15)>0);
        g.advanceTo(80,.2,.85);
        assertEquals(.0009,g.budget().leftOriginKg(),1e-15);
        assertEquals(.0009,g.budget().rightOriginKg(),1e-15);
        assertTrue(g.originA(16)>0);
        assertEquals(0,g.budget().residualJ(),1e-9);
        for(int i=0;i<32;i++)assertTrue(g.originA(i)>=0 && g.originB(i)>=0);
    }

    @Test void refusesMissingPhysics(){
        assertThrows(IllegalArgumentException.class,()->make(new double[]{.01,0},20));
        assertThrows(IllegalArgumentException.class,()->make(new double[]{.01},20));
        assertThrows(IllegalArgumentException.class,()->F.viscosity(4));
        var f=make(fill(2,.001),0);
        var start=f.budget();
        assertThrows(IllegalArgumentException.class,()->f.tilt(Double.NaN));
        assertThrows(IllegalArgumentException.class,()->f.advanceTo(1,.1,1));
        assertThrows(IllegalArgumentException.class,()->f.advanceTo(1,Double.MIN_VALUE,.8));
        assertEquals(start,f.budget());
    }
}
