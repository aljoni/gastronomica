package org.gastronomica;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.Arrays;

class DenseColumnTest {
    private static DenseColumn.Material medium(double active,double rho) {
        return new DenseColumn.Material(active,900,900,rho,1000,75000,20,30,2);
    }
    private static DenseColumn column(double active,double t) {
        return new DenseColumn(medium(active,810),8,.0072,.0004,t);
    }
    @Test void halfExtractionWithFixedTemperature() {
        var s=column(.2,25);
        var old=s.balance();
        s.step(.125,new DenseColumn.Drive(25,0,StrictMath.log(2)*8));
        var b=s.balance();
        assertEquals(.00036,b.receiverKg(),1e-16);
        assertEquals(.00036,b.liquidKg(),1e-16);
        assertEquals(.00072,b.solidKg(),1e-16);
        assertEquals(25,b.meanC(),1e-12);
        assertEquals(30.6,b.receiverJ(),1e-11);
        assertEquals(old.volumeM3()-.00036/810,b.volumeM3(),1e-18);
        assertEquals(old.insideJ(),b.insideJ()+b.receiverJ(),1e-11);
    }
    @Test void endStatesAndSymmetry() {
        for(double t:new double[]{10,20,25,30,42}) {
            var s=column(1,t);
            var before=s.balance();
            s.step(.125,new DenseColumn.Drive(t,100,0));
            assertEquals(0,s.balance().bathJ(),1e-14);
            assertEquals(before.liquidKg(),s.balance().liquidKg(),1e-15);
            assertEquals(t,s.cell(7).temperatureC(),1e-13);
            assertTrue(Arrays.equals(s.checkpoint(),DenseColumn.restore(s.checkpoint()).checkpoint()));
        }
    }
    @Test void invalidControlsLeaveStateIntact() {
        var s=column(.2,25);
        byte[] start=s.checkpoint();
        assertThrows(IllegalArgumentException.class,()->s.step(10,new DenseColumn.Drive(49,100,0)));
        assertThrows(IllegalArgumentException.class,()->s.step(Double.NaN,new DenseColumn.Drive(0,0,0)));
        assertThrows(IllegalArgumentException.class,()->new DenseColumn.Drive(30,1,-1));
        assertThrows(IllegalArgumentException.class,()->medium(.2,0));
        assertArrayEquals(start,s.checkpoint());
        start[30]^=1;
        assertThrows(IllegalArgumentException.class,()->DenseColumn.restore(start));
        assertThrows(IllegalArgumentException.class,()->DenseColumn.restore(Arrays.copyOf(start,40)));
    }
    @Test void noRecreationOverTwoCycles() {
        var s=column(.2,35);
        s.step(.0625,new DenseColumn.Drive(35,100,1));
        double removed=s.balance().receiverKg();
        for(double t:new double[]{10,45,10,45}){
            for(int i=0;i<16000;i++)s.step(.0625,new DenseColumn.Drive(t,100,0));
            var b=s.balance();
            assertEquals(removed,b.receiverKg(),0);
            assertEquals(.00144,b.liquidKg()+b.solidKg()+b.receiverKg(),1e-15);
            assertEquals(0,t==10?b.liquidKg():b.solidKg(),1e-16);
            assertEquals(0,b.errorJ(),1e-8);
        }
    }
    @Test void globalBalanceCanHideCatastrophicCancellation() {
        for(double share:new double[]{Math.nextDown(1.),.999999999999}){
            var s=new DenseColumn(medium(share,810),1,.0072,.0004,35);
            byte[] before=s.checkpoint();
            var failure=assertThrows(IllegalArgumentException.class,
                    ()->s.step(.125,new DenseColumn.Drive(35,0,1000)));
            assertTrue(failure.getMessage().contains("precision"));
            assertArrayEquals(before,s.checkpoint());
            s.step(.125,new DenseColumn.Drive(35,0,.01));
            assertEquals(35,s.cell(0).temperatureC(),1e-10);
        }
    }
    @Test void orderAndUnevenGridCheckpoint() {
        var s=new DenseColumn(medium(.2,810),7,.0072,.0004,15);
        var h=new DenseColumn.Drive(49,100,.004);
        for(int i=0;i<3200;i++)s.step(.0625,h);
        var copy=DenseColumn.restore(s.checkpoint());
        for(int i=0;i<80;i++){
            s.step(.0625,h);
            copy.step(.0625,h);
        }
        assertArrayEquals(copy.checkpoint(),s.checkpoint());
        assertTrue(s.cell(0).temperatureC()>s.cell(6).temperatureC());
        assertTrue(s.cell(0).w()>s.cell(6).w());
    }
}
