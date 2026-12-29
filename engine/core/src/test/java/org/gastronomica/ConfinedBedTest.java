package org.gastronomica;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.gastronomica.ConfinedBed.*;

class ConfinedBedTest {
    private static Material sample(double mobile,double a,double b,double mobility) {
        return new Material(.35,mobile,a,b,1000,900,2000,75000,22,30,.4,50000,mobility,
                false,1e7,1000,10000);
    }
    private static ConfinedBed rig(int n) {
        return new ConfinedBed(sample(.20,.20,.25,2e-12),n,.006,.0004,15);
    }
    @Test void closedLoadSupportsNoVolumeChange(){
        var bed=rig(8);
        var press=new Drive(46,120,4000,false,0);
        for(int j=0;j<1600;j++)bed.step(.125,press);
        assertEquals(0,bed.totals().collectedKg(),0);
        assertEquals(.006,bed.totals().heightM(),1e-16);
        assertEquals(4000,bed.layer(0).pressurePa(),1e-12);
        assertTrue(bed.layer(0).liquidAkg()>0);
        assertEquals(0,bed.totals().errorJ(),1e-8);
    }
    @Test void fixedSpeedAndLedger(){
        var bed=rig(1);
        var move=new Drive(15,0,0,true,1e-6);
        bed.step(.25,move);
        double volume=1e-6*.25*.0004;
        assertEquals(volume*900,bed.totals().collectedKg(),1e-19);
        assertEquals(.006-1e-6*.25,bed.totals().heightM(),1e-16);
        assertEquals(1e-6*.006/(2*2e-12),bed.totals().loadPa(),1e-9);
        assertEquals(1500*volume,bed.totals().workJ(),1e-17);
        assertEquals(0,bed.totals().errorJ(),1e-12);
    }
    @Test void impossibleInputsAndAtomicRejection(){
        assertThrows(IllegalArgumentException.class,()->sample(.4,.2,.25,2e-12));
        assertThrows(IllegalArgumentException.class,()->new Drive(32,50,0,false,1e-6));
        assertThrows(IllegalArgumentException.class,()->new Drive(32,50,300,true,1e-6));
        var bed=rig(8);
        var before=bed.checkpoint();
        assertThrows(IllegalArgumentException.class,()->bed.step(1000,new Drive(30,120,4000,true,0)));
        assertArrayEquals(before,bed.checkpoint());
        before[20]^=1;
        assertThrows(IllegalArgumentException.class,()->ConfinedBed.restore(before));
        var dry=new ConfinedBed(sample(0,.4,.25,2e-12),2,.006,.0004,15);
        assertThrows(IllegalArgumentException.class,()->dry.step(.01,new Drive(15,0,0,true,1e-6)));
    }
    @Test void partialStateAndBranch(){
        var bed=rig(6);
        var force=new Drive(46,120,4000,true,0);
        for(int j=0;j<600;j++)bed.step(.125,force);
        var copy=ConfinedBed.restore(bed.checkpoint());
        var branch=ConfinedBed.restore(bed.checkpoint());
        for(int j=0;j<800;j++){
            bed.step(.125,force);
            copy.step(.125,force);
            branch.step(.125,new Drive(12,120,0,false,0));
        }
        assertArrayEquals(bed.checkpoint(),copy.checkpoint());
        assertTrue(branch.totals().collectedKg()<bed.totals().collectedKg());
        assertEquals(0,bed.totals().errorJ(),1e-8);
    }
    private static void refuse(ConfinedBed s,double dt,Drive d,String expected){
        var before=s.checkpoint();
        assertEquals(expected,assertThrows(IllegalArgumentException.class,()->s.step(dt,d)).getMessage());
        assertArrayEquals(before,s.checkpoint());
    }
    @Test void rejectUndebitedOutletAndUnresolvedPress(){
        for(double f:new double[]{.2,1e-13,1e-6}){
            var m=new Material(.35,f,.4,.25-f,1000,900,2000,75000,22,30,.4,50000,2e-12,true,1e7,1000,10000);
            var s=new ConfinedBed(m,1,.006,.0004,15);
            if(f==1e-6)refuse(s,.01,new Drive(15,0,0,true,3e-7),"Piston rating");
            else refuse(s,.125,new Drive(15,0,f==.2?1e-12:4000,true,0),"Below outlet precision");
        }
    }
    @Test void noUnresolvedVacuumDuringUnloading(){
        var m=new Material(.35,.2,.2,.25,1000,900,2000,75000,22,30,.4,2e6,2e-12,false,2e6,0,0);
        var s=new ConfinedBed(m,1,.006,.0004,15);
        s.step(.5,new Drive(15,0,0,true,.0012));
        refuse(s,1,new Drive(15,0,0,false,0),"Pressure before flux");
        byte[] valid=s.checkpoint();
        assertThrows(IllegalArgumentException.class,()->ConfinedBed.restore(java.util.Arrays.copyOf(valid,valid.length-1)));
    }
    @Test void hydraulicLimitAndLocalExhaustion(){
        var s=new ConfinedBed(sample(1e-6,.40,.25-1e-6,2e-12),1,.006,.0004,15);
        refuse(s,.125,new Drive(15,0,0,true,3e-7),"Disconnected or exhausted donor");
        refuse(s,400,new Drive(15,0,4000,true,0),"Hydraulic timestep");
    }
    @Test void filterInSeriesWithKnownMotion(){
        assertThrows(IllegalArgumentException.class,()->new Drive(15,0,0,true,0,-.01));
        var s=rig(1);
        s.step(.25,new Drive(15,0,0,true,1e-6,3e9));
        assertEquals(4500,s.totals().loadPa(),1e-10);
        assertEquals(0,s.totals().errorJ(),1e-12);
    }
}
