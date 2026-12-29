package org.gastronomica;

import java.util.Arrays;
import java.util.concurrent.CancellationException;
import org.gastronomica.PoreVolume.Gravity;
import org.gastronomica.PoreVolume.Medium;
import org.gastronomica.TiltingFilm.Fluid;
import org.junit.jupiter.api.Test;
import static java.lang.Math.*;
import static org.junit.jupiter.api.Assertions.*;

/** Synthetic controls in SI. Dyadic inputs isolate truncation from representation error. */
class PoreVolumeTest {
    private static final Fluid FLUID = new Fluid(1024,2048,0,4,68,1./32,1./32);
    private static final Gravity ZERO = new Gravity(0,0,0);
    private static final double PHI = .5, CAP = 524288., D = 1./64, K = 1./268435456;
    private static double[] fill(int n, double v) {
        var a = new double[n*n*n];
        Arrays.fill(a,v);
        return a;
    }
    private static Medium medium(double permeability,double stiffness,double k,double h) {
        return new Medium(FLUID,PHI,permeability,stiffness,CAP,k,h,56);
    }
    private static void same(PoreVolume v,PoreVolume w) {
        assertEquals(v.audit(),w.audit());
        assertEquals(v.size(),w.size());
        assertEquals(v.pitch(),w.pitch());
        assertEquals(v.gravity(),w.gravity());
        assertEquals(v.medium(),w.medium());
        for(int i=0;i<v.size()*v.size()*v.size();i++) {
            assertEquals(v.originA(i),w.originA(i));
            assertEquals(v.originB(i),w.originB(i));
            assertEquals(v.temperature(i),w.temperature(i));
        }
    }

    @Test void gravityExchangeHasRationalDecayAndFirstOrderTimeConvergence() {
        // Four independent two-cell columns. With no retention pressure, the upper
        // saturation u and lower void fraction agree. Hence du/dt = -R u².
        double permeability = 1./262144, acceleration = 1./16;
        double rate = permeability*FLUID.rho()*acceleration/(PHI*FLUID.lowPaS()*D);
        double duration=2, exact=1/(1+duration*rate);
        assertEquals(1.,rate);
        var m=medium(permeability,0,0,0);
        double previous=Double.NaN;
        for(double dt:new double[]{.125,.0625,.03125,.015625}) {
            var a=fill(2,0);var b=fill(2,0);
            Arrays.fill(a,4,8,.375);Arrays.fill(b,4,8,.625);
            var v=new PoreVolume(m,2,2*D,new Gravity(0,0,-acceleration),a,b,fill(2,24));
            double initial=v.audit().sensibleJ();
            assertEquals(-rate*PHI*D,v.flux(0,2));
            v.advance(duration,dt,.875);
            var r=v.audit();
            assertEquals((long)(duration/dt),r.steps());
            double u=v.fraction(4),error=exact-u;
            assertTrue(error>0);
            if(Double.isFinite(previous))assertTrue(error/previous>.48 && error/previous<.51);
            previous=error;
            for(int i=0;i<8;i++) {
                double s=i<4?1-u:u;
                assertEquals(.375*s,v.originA(i),2e-15);
                assertEquals(.625*s,v.originB(i),2e-15);
                assertEquals(i<4?-rate*PHI*D*u*u:0,v.flux(i,2),1e-16);
            }
            double released=4*v.fullKg()*acceleration*D*(1-u);
            assertEquals(released,r.heatingJ(),1e-18);
            assertEquals(initial+released,r.sensibleJ(),2e-12);
            assertEquals(4*D*D*(1-u),r.contactM2(),1e-17);
            assertEquals(0,r.errorJ(),2e-12);
        }
    }

    @Test void hydrostaticBalanceInThreeDirectionsAndExactTiltWork() {
        int n=4;
        var a=fill(n,0);var b=fill(n,0);
        var g=new Gravity(2,-3,1);
        for(int i=0;i<a.length;i++) {
            int x=i%n,y=i/n%n,z=i/n/n;
            // A one-cell change in storage pressure balances rho * gravity * pitch.
            double s=.5+(2*x-3*y+z)/64.;
            a[i]=s*(i%4)/4;b[i]=s-a[i];
        }
        var v=new PoreVolume(medium(K,1024,0,0),n,n*D,g,a,b,fill(n,24));
        var before=v.audit();
        v.advance(2,.125,.875);
        for(int i=0;i<a.length;i++) {
            for(int axis=0;axis<3;axis++)assertEquals(0,v.flux(i,axis),0);
            assertEquals(a[i],v.originA(i));
            assertEquals(b[i],v.originB(i));
            assertEquals(24,v.temperature(i));
        }
        assertEquals(0,v.audit().heatingJ());
        v.tilt(new Gravity(-2,3,-1));
        var tilted=v.audit();
        double work=2*(before.aKg()+before.bKg())*(2*before.xM()-3*before.yM()+before.zM());
        assertEquals(work,tilted.workJ(),1e-17);
        assertEquals(before.potentialJ()+work,tilted.potentialJ(),1e-17);
        assertEquals(before.sensibleJ(),tilted.sensibleJ());
        assertTrue(v.flux(0,0)<0 && v.flux(0,1)>0 && v.flux(0,2)<0);
        v.advance(3,.0625,.875);
        var end=v.audit();
        assertTrue(end.heatingJ()>0);
        assertEquals(tilted.potentialJ()-end.potentialJ(),end.heatingJ(),1e-16);
        assertEquals(tilted.sensibleJ()+end.heatingJ(),end.sensibleJ(),3e-12);
    }

    // Insulated cosine eigenmode along all three axes, constant volumetric heat capacity.
    private static double mode(int i,int n) {
        return cos(PI*(i%n+.5)/n)*cos(PI*(i/n%n+.5)/n)*cos(PI*(i/n/n+.5)/n);
    }
    private static double checkMode(int n,double dt,double duration,boolean spatial) {
        double length=.0625, pitch=length/n, conductivity=16;
        double alpha=conductivity/(CAP+PHI*.5*FLUID.rho()*FLUID.cp());
        double rate=12*alpha*pow(sin(PI/(2*n))/pitch,2);
        var t=fill(n,0);
        for(int i=0;i<t.length;i++)t[i]=36+18*mode(i,n);
        var v=new PoreVolume(medium(0,0,conductivity,0),n,length,ZERO,fill(n,.5),fill(n,0),t);
        v.advance(duration,dt,.875);
        var b=v.audit();
        assertEquals((long)(duration/dt),b.steps());
        double exactDiscrete=pow(1-rate*dt,b.steps());
        for(int i=0;i<t.length;i++) {
            assertEquals(36+18*mode(i,n)*exactDiscrete,v.temperature(i),2e-13);
            assertEquals(.5,v.fraction(i));
        }
        double amplitude=(v.temperature(0)-36)/(18*mode(0,n));
        if(spatial) {
            // Invert Euler damping before comparing to the continuum decay rate.
            double measuredRate=-expm1(log(amplitude)/b.steps())/dt;
            return abs(measuredRate-3*alpha*pow(PI/length,2));
        }
        return abs(amplitude-exp(-rate*duration));
    }

    @Test void insulatedHeatEigenmodeSeparatesTimeAndSpaceError() {
        double previous=Double.NaN;
        for(int n:new int[]{4,8,16,32}) {
            double error=checkMode(n,1./64,.25,true);
            if(Double.isFinite(previous))assertEquals(.25,error/previous,.005);
            previous=error;
        }
        previous=Double.NaN;
        for(double dt:new double[]{.25,.125,.0625,.03125}) {
            double error=checkMode(6,dt,8,false);
            if(Double.isFinite(previous))assertEquals(.5,error/previous,.006);
            previous=error;
        }
    }

    @Test void lowerBoundaryUsesWetAreaAndSeriesResistance() {
        var a=new double[]{0,.25,.5,1,.25,.5,.75,1};
        var v=new PoreVolume(medium(0,0,4,128),2,2*D,ZERO,a,fill(2,0),fill(2,24));
        double area=D*D*(.25+.5+1);
        double dt=.125,heatPerArea=dt*(56-24)/(1./128+D/(2*4));
        v.advance(dt,dt,.875);
        var r=v.audit();
        assertEquals(1,r.steps());
        assertEquals(area,r.contactM2());
        assertEquals(heatPerArea*area,r.bathJ(),1e-16);
        for(int i=0;i<8;i++) {
            double q=i<4?heatPerArea*a[i]*D*D:0;
            assertEquals(24+q/(CAP*D*D*D+v.fullKg()*FLUID.cp()*a[i]),v.temperature(i),1e-14);
        }
    }

    private static int turn(int i,int n) {
        return (n-1-i/n%n)+n*(i%n)+n*n*(i/n/n);
    }
    @Test void verticalAxisQuarterTurnPreservesThermalAndHydraulicSolutions() {
        int n=5;
        var a=fill(n,0);var b=fill(n,0);var t=fill(n,0);
        var x=a.clone();var y=a.clone();var u=a.clone();
        for(int i=0;i<a.length;i++) {
            int j=turn(i,n);
            x[j]=a[i]=(i*29%41)/100.;
            y[j]=b[i]=(i*11%37)/100.;
            u[j]=t[i]=16+(i*7%23);
        }
        var oil=new Fluid(1024,2048,0,4,68,.08,.02);
        var m=new Medium(oil,PHI,K,512,CAP,4,128,56);
        var v=new PoreVolume(m,n,n*D,new Gravity(2,-3,-8),a,b,t);
        var w=new PoreVolume(m,n,n*D,new Gravity(3,2,-8),x,y,u);
        v.advance(1,.03125,.8);w.advance(1,.03125,.8);
        var rv=v.audit();var rw=w.audit();
        assertEquals(n*D-rv.yM(),rw.xM(),1e-16);
        assertEquals(rv.xM(),rw.yM(),1e-16);
        assertEquals(rv.bathJ(),rw.bathJ(),1e-13);
        assertEquals(rv.heatingJ(),rw.heatingJ(),1e-13);
        for(int i=0;i<a.length;i++) {
            int j=turn(i,n);
            assertEquals(v.originA(i),w.originA(j),2e-15);
            assertEquals(v.originB(i),w.originB(j),2e-15);
            assertEquals(v.temperature(i),w.temperature(j),2e-13);
            assertEquals(v.flux(i,0),w.flux(j,1),1e-16);
            if(i/n%n<n-1)assertEquals(v.flux(i,1),-w.flux(j-1,0),1e-16);
            assertEquals(v.flux(i,2),w.flux(j,2),1e-16);
        }
    }

    @Test void signedDarcyFluxAdvectsLabelAndSensibleEnergyWithDissipation() {
        var oil=new Fluid(1024,2048,0,4,68,.08,.02);
        var m=new Medium(oil,PHI,K,256,CAP,0,0,56);
        var a=fill(2,0);var b=fill(2,0);var t=fill(2,12);
        for(int i=0;i<8;i+=2){a[i]=.75;t[i]=52;b[i+1]=.125;}
        var v=new PoreVolume(m,2,2*D,new Gravity(4,0,0),a,b,t);
        double dp=256*(.75-.125)+4*D*oil.rho();
        double mu=.5*(oil.viscosity(52)+oil.viscosity(12));
        double flux=K*dp/(mu*D)*.75*(1-.125);
        double dt=.125, volume=flux*D*D*dt, ds=volume/(PHI*D*D*D);
        double heat=volume*(dp-256*ds);
        double advected=volume*oil.rho()*oil.cp()*(52-oil.lowC());
        double matrix=CAP*D*D*D, liquid=v.fullKg()*oil.cp();
        assertEquals(flux,v.flux(0,0),1e-17);
        v.advance(dt,dt,.875);
        var r=v.audit();
        assertEquals(1,r.steps());
        assertEquals(4*heat,r.heatingJ(),1e-18);
        assertEquals(.75-ds,v.originA(0),1e-15);
        assertEquals(ds,v.originA(1),1e-15);
        assertEquals(0,v.originB(0));
        assertEquals(.125,v.originB(1));
        double donor=(matrix+liquid*.75)*48-advected+.5*heat;
        double receiver=(matrix+liquid*.125)*8+advected+.5*heat;
        assertEquals(4+donor/(matrix+liquid*(.75-ds)),v.temperature(0),1e-13);
        assertEquals(4+receiver/(matrix+liquid*(.125+ds)),v.temperature(1),1e-13);
    }

    @Test void pressureWorkAndGravityOfAdmittedLiquidAreDistinct() {
        var v=new PoreVolume(medium(K,1024,0,0),2,2*D,new Gravity(0,0,-8),
                fill(2,.25),fill(2,0),fill(2,20));
        var start=v.audit();
        double kg=.125*v.fullKg(),volume=kg/FLUID.rho();
        double sensible=kg*FLUID.cp()*(36-FLUID.lowC());
        double gravity=8*kg*1.5*D;
        double pump=512*volume;
        double storage=PHI*D*D*D*1024*(.375*.375-.25*.25)/2;
        v.admit(7,false,kg,36,512);
        var b=v.audit();
        assertEquals(.25,v.originA(7));
        assertEquals(.125,v.originB(7));
        assertEquals(start.aKg(),b.aKg());
        assertEquals(kg,b.bKg());
        assertEquals(sensible+gravity,b.inletJ());
        assertEquals(pump,b.pumpJ());
        assertEquals(pump-storage,b.heatingJ());
        assertEquals(start.potentialJ()+storage+gravity,b.potentialJ());
        assertEquals(start.sensibleJ()+sensible+pump-storage,b.sensibleJ());
        assertEquals(0,b.errorJ());
        // Exactly the final storage pressure is sufficient for a second increment.
        v.admit(7,true,kg,20,512);
        assertEquals(.375,v.originA(7));
        assertEquals(0,v.audit().errorJ());
    }

    @Test void interventionForkIsDeepAndBitExactUnderIdenticalContinuation() {
        var a=fill(3,.125);var b=fill(3,.25);var t=fill(3,20);
        var v=new PoreVolume(medium(K,512,4,64),3,3*D,new Gravity(1,2,-8),a,b,t);
        Arrays.fill(a,0);Arrays.fill(b,0);Arrays.fill(t,0);
        assertEquals(.125,v.originA(0));
        assertEquals(.25,v.originB(0));
        assertEquals(20,v.temperature(0));
        v.admit(20,true,.125*v.fullKg(),40,800);
        v.advance(.5,.125,.85);
        v.tilt(new Gravity(4,-2,-8));
        v.advance(.7,.125,.85);
        var branch=v.fork();var retained=v.fork();
        same(v,branch);
        branch.admit(1,false,.0625*v.fullKg(),16,600);
        branch.tilt(new Gravity(-3,4,-2));
        branch.advance(2.4,.0625,.8);
        same(v,retained);
        v.admit(1,false,.0625*v.fullKg(),16,600);
        v.tilt(new Gravity(-3,4,-2));
        v.advance(2.4,.0625,.8);
        same(v,branch);
        assertEquals(.7,retained.second());
        assertEquals(2.4,branch.second());
        assertNotEquals(retained.audit().bKg(),branch.audit().bKg());
        assertEquals(0,branch.audit().errorJ(),1e-11);
    }

    @Test void validTemperatureEndpointSurvivesRoundTripAndFork() {
        // C * (60 - 5) / C + 5 would round to 60.00000000000001 here.
        var f=new Fluid(900,2000,0,5,60,.03,.03);
        var m=new Medium(f,.5,0,0,1e6,0,0,60);
        var v=new PoreVolume(m,2,.02,ZERO,fill(2,.5),fill(2,0),fill(2,60));
        assertEquals(60,v.temperature(0));
        var w=v.fork();
        v.advance(1,1,.8);
        w.advance(1,1,.8);
        same(v,w);
        assertEquals(60,v.temperature(7));
        assertThrows(IllegalArgumentException.class,()->new PoreVolume(m,2,.02,ZERO,
                fill(2,.5),fill(2,0),fill(2,nextUp(60.))));
    }

    @Test void dryFullAndNearDepletionRemainBoundedDuringReversal() {
        var g=new Gravity(3,-4,-8);
        for(double s:new double[]{0,1}) {
            var v=new PoreVolume(medium(K,512,0,0),3,3*D,g,fill(3,s),fill(3,0),fill(3,24));
            v.advance(3,1,.95);
            assertEquals(0,v.audit().heatingJ());
            for(int i=0;i<27;i++)assertEquals(s,v.fraction(i));
        }
        var a=fill(3,1e-14);var b=fill(3,0);
        b[13]=1-1e-14;
        var v=new PoreVolume(medium(K,512,4,128),3,3*D,g,a,b,fill(3,24));
        var start=v.audit();
        for(int second=1;second<=8;second++) {
            v.advance(second,1,.95);
            var r=v.audit();
            assertEquals(start.aKg(),r.aKg(),1e-28);
            assertEquals(start.bKg(),r.bKg(),1e-17);
            for(int i=0;i<27;i++) {
                assertTrue(v.originA(i)>=0 && v.originB(i)>=0 && v.fraction(i)<=1);
            }
            v.tilt(second%2==0?g:new Gravity(-3,4,8));
        }
        assertTrue(v.originB(13)<1-1e-14);
        assertTrue(v.audit().heatingJ()>0);
    }

    @Test void malformedStatesAndPressureOvershootsHaveNoPartialEffect() {
        var m=medium(K,1024,0,0);
        assertThrows(IllegalArgumentException.class,()->medium(K,0,0,1));
        assertThrows(IllegalArgumentException.class,()->new Gravity(0,Double.NaN,0));
        assertThrows(IllegalArgumentException.class,()->new PoreVolume(m,1,D,ZERO,
                fill(1,0),fill(1,0),fill(1,20)));
        assertThrows(IllegalArgumentException.class,()->new PoreVolume(m,2,2*D,ZERO,
                fill(2,0),fill(3,0),fill(2,20)));
        for(double a:new double[]{Double.NaN,Double.NEGATIVE_INFINITY,-1e-25,.76})
            assertThrows(IllegalArgumentException.class,()->new PoreVolume(m,2,2*D,ZERO,
                    fill(2,a),fill(2,.25),fill(2,20)));
        var v=new PoreVolume(m,2,2*D,ZERO,fill(2,.25),fill(2,0),fill(2,20));
        double kg=.125*v.fullKg();
        var copy=v.fork();
        assertThrows(IllegalArgumentException.class,()->v.flux(0,3));
        assertThrows(IllegalArgumentException.class,()->v.flux(8,1));
        assertThrows(IllegalArgumentException.class,()->v.admit(-1,true,kg,20,400));
        assertThrows(IllegalArgumentException.class,()->v.admit(0,false,kg,20,nextDown(384.)));
        assertThrows(IllegalArgumentException.class,()->v.admit(0,true,kg,20,1e12));
        assertThrows(IllegalArgumentException.class,()->v.admit(0,true,kg,69,400));
        for(double invalid:new double[]{0,-kg,Double.NaN,Double.MIN_VALUE,v.fullKg()})
            assertThrows(IllegalArgumentException.class,()->v.admit(0,false,invalid,20,2048));
        assertThrows(IllegalArgumentException.class,()->v.advance(-1,1,.8));
        assertThrows(IllegalArgumentException.class,()->v.advance(1,0,.8));
        assertThrows(IllegalArgumentException.class,()->v.advance(1,1,1));
        same(copy,v);
    }

    @Test void rejectedHotLastCellDoesNotLeakTentativeTransfersAndCancelCanResume() {
        var a=fill(2,0);var t=fill(2,24);
        a[7]=1;t[7]=FLUID.highC();
        var v=new PoreVolume(medium(K,0,0,0),2,2*D,new Gravity(0,0,-8),a,fill(2,0),t);
        var copy=v.fork();
        // Work converted to heat takes the donor outside the qualified interval.
        assertThrows(IllegalArgumentException.class,()->v.advance(.125,.125,.8));
        same(v,copy);
        v.tilt(ZERO);copy.tilt(ZERO);
        try {
            Thread.currentThread().interrupt();
            assertThrows(CancellationException.class,()->v.advance(.125,.125,.8));
        } finally {
            Thread.interrupted();
        }
        same(v,copy);
        v.advance(.125,.125,.8);copy.advance(.125,.125,.8);
        same(v,copy);
    }

    @Test void rejectUnderresolvedClockBeforeFirstDriftButAllowExactFinalInterval() {
        var a=fill(2,0);
        Arrays.fill(a,4,8,1);
        var v=new PoreVolume(medium(1./262144,0,0,0),2,2*D,ZERO,a,fill(2,0),fill(2,24));
        double start=0x1.0p29, ulp=Math.ulp(start);
        v.advance(start,1e9,.875);
        v.tilt(new Gravity(0,0,-64));
        var before=v.fork();
        // A naive clock adds one ulp per 0.625 ulp of integrated flow. Energy still balances.
        assertThrows(IllegalStateException.class,()->v.advance(start+1./2048,.625*ulp,.875));
        same(before,v);
        v.advance(start+ulp,ulp,.875);
        assertEquals(start+ulp,v.second());
        assertEquals(1-1024*ulp,v.fraction(4));
        assertEquals(2,v.audit().steps());
    }
}
