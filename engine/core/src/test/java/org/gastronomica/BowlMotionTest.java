package org.gastronomica;

import org.junit.jupiter.api.Test;
import static org.gastronomica.BowlMotion.*;
import static org.junit.jupiter.api.Assertions.*;
import static java.lang.StrictMath.*;

class BowlMotionTest {
    static final Pose REST=new Pose(0,0,0);
    static final double DT=1./300;
    static Body disc(double x) {return new Body(x,0,.0095,.0035,.002,0);}

    @Test void unphysicalInputAndDiscontinuousPathsRejected() {
        Body a=disc(0);
        assertThrows(IllegalArgumentException.class,()->new BowlMotion(.18,.095,new Body[]{a,a},REST));
        assertThrows(IllegalArgumentException.class,()->new BowlMotion(.18,.095,new Body[]{disc(.175)},REST));
        assertThrows(IllegalArgumentException.class,()->new Blade(0,0,.7,0,0,.088,.045));
        assertThrows(IllegalArgumentException.class,()->toss(Double.NaN));
        var m=new BowlMotion(.18,.095,new Body[]{a},REST);
        assertThrows(IllegalArgumentException.class,()->m.step(.02,REST,null));
        assertThrows(IllegalArgumentException.class,()->m.step(DT,new Pose(.1,0,0),null));
        m.step(DT,REST,new Blade(-.09,0,1,0,0,.088,.045));
        assertThrows(IllegalArgumentException.class,()->m.step(DT,REST,new Blade(.09,0,1,0,0,.088,.045)));
    }

    @Test void inertialBallisticCoordinatesIndependentOfVesselPose() {
        Body a=disc(.04);
        var m=new BowlMotion(.18,.095,new Body[]{a},REST);
        a.y=.065; a.vx=.15; a.vz=.05;
        for(int i=1;i<=24;i++) {
            double t=i*DT;
            Pose pose=new Pose(-.2*t,-.1*t,.9*t);
            m.step(DT,pose,null);
            assertTrue(a.airborne);
            assertFalse(a.contact || a.carried);
            assertEquals(.04+.15*t,pose.x()+a.x*cos(pose.pitch())-a.y*sin(pose.pitch()),1e-14);
            assertEquals(.065-.5*9.81*t*t,pose.y()+a.y*cos(pose.pitch())+a.x*sin(pose.pitch()),1e-14);
            assertEquals(.05*t,a.z,1e-14);
            assertEquals(-9.81*t,a.vy,1e-14);
        }
    }

    @Test void inclinedPlaneStickSlipMatchesCoulombLimit() {
        for(double radians:new double[]{0,.1,.45,-.45}) {
            Pose pose=new Pose(0,0,radians);
            Body a=disc(0);
            var m=new BowlMotion(.18,0,new Body[]{a},pose,.25);
            for(int i=1;i<=45;i++) {
                double t=i*DT;
                m.step(DT,pose,null);
                double acceleration=-signum(radians)*9.81*max(0,abs(sin(radians))-.25*cos(radians));
                assertEquals(.5*acceleration*t*t,a.x,1e-12);
                assertEquals(acceleration*t,a.vx*cos(radians)+a.vy*sin(radians),1e-12);
                assertTrue(a.contact && !a.airborne);
                assertEquals(0,a.gap,1e-12);
            }
        }
    }

    @Test void lossOfSupportOccursWhenFloorOutrunsGravity() {
        for(double g:new double[]{4,16}) {
            Body a=disc(0);
            var m=new BowlMotion(.18,0,new Body[]{a},REST);
            Pose pose=REST;
            for(int i=1;i<=18;i++) {
                double t=i*DT;
                pose=new Pose(0,-.5*g*t*t,0);
                m.step(DT,pose,null);
                assertEquals(g>9.81,a.airborne);
                assertEquals(max(0,.5*(g-9.81)*t*t),a.gap,1e-13);
            }
            for(int i=0;i<45;i++)m.step(DT,pose,null);
            assertTrue(a.contact && !a.airborne);
            assertEquals(0,a.vy,1e-14);
        }
    }

    @Test void inelasticPairConservesCentreAndMomentumInFreeFlight() {
        Body a=disc(-.0096), b=disc(.0096);
        a.mass=.003; b.mass=.001;
        var m=new BowlMotion(.18,0,new Body[]{a,b},REST);
        a.y=b.y=.04;
        a.vx=.12; b.vx=-.06;
        double x=(a.x*3+b.x)/4;
        m.step(DT,REST,null);
        assertEquals(.075,a.vx,1e-14);
        assertEquals(.075,b.vx,1e-14);
        assertEquals(x+.075*DT,(3*a.x+b.x)/4,1e-14);
        assertTrue(a.airborne && b.airborne);
        assertTrue(b.x-a.x>=a.r+b.r-1e-12);
        assertEquals(.004,a.mass+b.mass,1e-15);
    }

    @Test void upperMemberOfStackHasNeitherPlateContactNorFreeFlight() {
        Body a=disc(0),b=disc(-.03);
        var m=new BowlMotion(.18,0,new Body[]{a,b},REST);
        b.x=0; b.y=.017;
        for(int i=0;i<35;i++)m.step(DT,REST,null);
        assertTrue(a.contact);
        assertFalse(b.contact || b.airborne || b.carried);
        assertEquals(a.d+b.d,b.gap,1e-6);
        assertTrue(m.peakOverlap<.01);
    }

    @Test void mirroredCurvedSlidesAndRimGuard() {
        Body a=disc(.112), b=disc(-.112);
        var m=new BowlMotion(.18,.095,new Body[]{a,b},REST);
        for(int i=0;i<30;i++){
            m.step(DT,REST,null);
            assertEquals(a.x,-b.x,1e-14);
            assertEquals(a.vy,b.vy,1e-14);
        }
        assertTrue(a.x<.11 && a.contact);
        assertEquals(0,m.rimHits);
        for(double mu:new double[]{0,.25}) {
            Body lone=disc(.17);
            m=new BowlMotion(.18,0,new Body[]{lone},REST,mu);
            lone.vx=.3;
            m.step(DT,REST,null);
            assertTrue(m.rimHits>0);
            // The rim constraint acts first. The subsequent floor correction
            // also opposes tangential displacement during the current step.
            assertEquals(.18-lone.r-.5*mu*9.81*DT*DT,lone.x,1e-14);
            assertEquals(0,lone.vx,1e-14);
        }
    }

    @Test void onlyRearEdgeRollOffReversesMaterialFace() {
        Body loaded=disc(0), missed=new Body(0,.06,.0095,.0035,.002,0);
        var m=new BowlMotion(.18,.095,new Body[]{loaded},REST,0);
        var flat=new BowlMotion(.18,0,new Body[]{missed},REST);
        int rides=0, free=0;
        for(int i=1;i<=600;i++) {
            double t=i*DT, x=-.125*cos(PI*t/1.25);
            Blade b=t<1.25?new Blade(x,0,1,0,max(0,(x-.095)*.20),.088,.045):null;
            m.step(DT,REST,b);
            flat.step(DT,REST,b);
            if(loaded.carried)rides++;
            if(loaded.airborne)free++;
            assertFalse(loaded.contact && loaded.carried);
        }
        assertTrue(rides>0 && free>0 && loaded.contact);
        assertTrue(loaded.flipped && loaded.turns==1);
        assertTrue(missed.contact && !missed.flipped);
        assertEquals(0,missed.travel,1e-12);
    }

    @Test void isolatedTossReplayAndTimeStepComparison() {
        assertEquals(REST,toss(0)); assertEquals(REST,toss(1));
        Body a=singleToss(300),b=singleToss(300),refined=singleToss(600);
        assertEquals(a.travel,b.travel);
        assertEquals(a.x,b.x);
        assertEquals(a.travel,refined.travel,.005);
        assertEquals(a.x,refined.x,.002);
        assertTrue(a.travel>.20);
    }

    private Body singleToss(int hz) {
        Body a=disc(0);
        var m=new BowlMotion(.18,.095,new Body[]{a},REST);
        for(int i=1;i<=2*hz;i++){
            m.step(1./hz,toss((double)i/hz),null);
            // With this initial coordinate, no grain neighbours and these
            // controls, a false lift used to appear in the coarse run.
            assertFalse(a.airborne);
        }
        assertEquals(0,m.rimHits);
        return a;
    }
}
