package org.gastronomica;

import static org.gastronomica.Bearing.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class BearingTest {
    @Test void curveBoundary(){
        for(double t:new double[]{35,65}){
            Rig r=new Rig(16,64,50e-6,100e-6,t,150,1e-9,1e-8,Ports.ALL,0,1,1,0,0,new Bridge.Curve(.05,.04,.03));
            State s=advance(r,prime(r),new Drive(.01,0,t,Gate.CLOSED,Mode.STAGE,0),.005);
            assertEquals(t,s.mean());assertEquals(t,s.lid());
            assertThrows(IllegalArgumentException.class,()->inspect(r,s,new Drive(.01,0,34.999,Gate.CLOSED,Mode.FREE,0)));
        }
    }
    @Test void stopAndShortExcursion(){
        Rig r=new Rig(4,64,2e-4,2e-4,45,400,1e-11,1e-6,Ports.ALL,0,1,1,0,0,new Bridge.Curve(.05,.05,.05));
        State s=advance(r,prime(r),new Drive(.032,0,45,Gate.OPEN,Mode.FREE,0),.1);
        assertTrue(s.top()>2e-4&&s.stopAt()>0);
        assertEquals(r.stop(),s.gap());assertEquals(0,s.volumeError(r),3e-17);
        assertEquals(0,s.workError(r),5e-17);
        assertThrows(IllegalArgumentException.class,()->advance(r,s,new Drive(0,0,45,Gate.CLOSED,Mode.STAGE,1e-6),.001));
    }
}
