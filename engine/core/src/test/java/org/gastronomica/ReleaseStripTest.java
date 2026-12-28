package org.gastronomica;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.gastronomica.ReleaseStrip.*;
import static org.junit.jupiter.api.Assertions.*;

/** Mechanics and accounting checks for a frozen section. No calibration values. */
class ReleaseStripTest {
    @Test void uniformLaminateHasOnlyMembraneRestraint(){
        var a=section(List.of(new Ply(.002,10,-.05),new Ply(.001,5,-.05)),0);
        assertEquals(.75,a.axialNm(),1e-14);
        assertEquals(0,a.freePerM());
        assertEquals(.0015,a.elasticCenterM(),1e-14);
        assertEquals(15*.003*.003/12,a.bendingNm(),1e-18);
        assertEquals(0,a.relaxedJm2());
        assertEquals(15*.05*.05/2,a.flatJm2(),1e-15);
    }

    @Test void bilayerCurvatureAndEnergyMatchTheExactSection(){
        var a=new Ply(.001,20,0);
        var b=new Ply(.001,20,-.02);
        var s=section(List.of(a,b),-.01);
        assertEquals(0,s.axialNm(),1e-14);
        assertEquals(1.5*.02/.002,s.freePerM(),1e-12);
        assertEquals(0,s.freePerM()+section(List.of(b,a),0).freePerM(),1e-12);
        assertEquals(s.flatJm2(),s.relaxedJm2()+s.momentN()*s.freePerM()/2,1e-15);
        var half=new Ply(.0005,10,-.02);
        assertEquals(s.freePerM(),section(List.of(a,half,half),-.01).freePerM(),1e-12);
    }

    @Test void inheritedShapeHasNoUnassignedAxialReaction(){
        var grid=Geometry.slab(.005,.002,3);
        var loss=new double[]{.1,.3,.6};
        var law=new DryingSlab.Law(.1,DryingSlab.Footprint.LAMINATE);
        var shape=DryingSlab.shape(grid,law,loss);
        var a=section(shape,20000,true);
        assertEquals(0,a.axialNm(),1e-12);
        assertTrue(a.freePerM()>0);
        var b=section(shape,100000,true);
        assertEquals(a.freePerM(),b.freePerM(),1e-12);
        assertEquals(5*a.bendingNm(),b.bendingNm(),1e-15);
    }

    @Test void zeroWeightReflectsAboutTheNaturalArc(){
        var a=release(.1,2,.01,0,0);
        var b=release(.1,-2,.01,0,0);
        for(int i=0;i<=40;i++){
            double x=(i-20)*.0025;
            assertEquals(x*x,a.liftM(x),1e-16);
            assertEquals(.0025-x*x,b.liftM(x),1e-16);
        }
        assertEquals(.1,b.maxSlope(),1e-16);
        assertEquals(1,release(.1,0,.01,10,0).flatFraction());
    }

    @Test void partialEdgeReleaseBalancesWeightAndOpeningEnergy(){
        var a=release(.1,.8,.01,10,.0008);
        double arm=StrictMath.sqrt(2*.4/1000);
        assertEquals(arm,a.armM(),1e-15);
        assertEquals(.8*arm*arm/2-1000*StrictMath.pow(arm,4)/8,a.peakM(),1e-16);
        assertEquals(10*arm,a.rootReactionNm(),1e-13);
        assertTrue(a.flatFraction()>0&&a.flatFraction()<1);
        assertEquals(Form.FLAT,release(.1,.8,.01,10,edgeDriveJm2(.8,.01)).form());
        assertTrue(release(.1,.8,.01,10,0).armM()>a.armM());
    }

    @Test void unsupportedCentralSpanMatchesSimplySupportedDeflection(){
        var a=release(.1,-2,.01,10,0);
        assertEquals(Form.ARCH,a.form());
        assertEquals(0,a.flatFraction());
        for(int i=0;i<=100;i++) {
            double v=i*.001;
            double free=v*(.1-v);
            double sag=10*v*(.001-2*.1*v*v+v*v*v)/(24*.01);
            assertEquals(free-sag,a.liftM(v-.05),2e-15);
        }
        assertEquals(.5,a.tipReactionNm(),1e-15);
    }

    @Test void lineContactsBalanceEvenAtZeroFlatArea(){
        for(double k:new double[]{.1,.8,3,-.1,-.625,-.83,-1.041,-1.2,-3}){
            var a=release(.1,k,.01,10,0);
            assertTrue(a.rootReactionNm()>=0&&a.tipReactionNm()>=0);
            assertEquals(.5,a.rootReactionNm()+a.tipReactionNm()+.5*a.flatFraction(),1e-13);
            double peak=0;
            for(int i=0;i<=1000;i++){
                double z=a.liftM(i*.00005);
                assertTrue(z>=-1e-16&&z<=a.peakM()+1e-16);
                peak=StrictMath.max(peak,z);
            }
            assertEquals(peak,a.peakM(),5e-9);
        }
    }

    @Test void equilibriumContinuousAtContactChanges(){
        for(double k:new double[]{1.25,-.625,-12.5/12}){
            var a=release(.1,k-1e-8,.01,10,0);
            var b=release(.1,k+1e-8,.01,10,0);
            if(k>0) {
                assertTrue(a.flatFraction()>0);
                assertEquals(0,b.flatFraction());
            } else assertNotEquals(a.form(),b.form());
            for(int i=0;i<=50;i++)assertEquals(a.liftM(i*.001),b.liftM(i*.001),1e-10);
            assertEquals(a.flatFraction(),b.flatFraction(),1e-7);
        }
    }

    @Test void independentDiscreteBeamApproachesObstacleSolution(){
        for(double k:new double[]{.32,2,-.25,-.8,-1.1,-2}) {
            var theory=release(.1,k,.01,10,0);
            double previous=1;
            for(int count:new int[]{8,128}) {
                var s=new StripMechanics.Section(0,k,.00005,.002,.0005,.005/9.80665);
                var beam=StripMechanics.solve(.1,List.of(s),false,9.80665,count,0);
                double worst=0;
                for(int i=0;i<=count;i++)
                    worst=Math.max(worst,Math.abs(theory.liftM(.1*((double)i/count-.5))-beam.points().get(i).liftM()));
                assertFalse(beam.limited());
                assertTrue(worst<previous);
                previous=worst;
            }
            assertTrue(previous<1.6e-5);
        }
    }

    @Test void rejectUnsupportedCases(){
        assertThrows(IllegalArgumentException.class,()->new Ply(.001,0,0));
        assertThrows(IllegalArgumentException.class,()->section(List.of(),0));
        assertThrows(IllegalArgumentException.class,()->release(.1,-1,.1,1,.01));
        assertThrows(IllegalArgumentException.class,()->release(.1,Double.NaN,.1,1,0));
        assertThrows(IllegalArgumentException.class,()->release(.1,1,.1,-1,0));
        assertThrows(IllegalArgumentException.class,()->held(.1).liftM(.051));
    }
}
