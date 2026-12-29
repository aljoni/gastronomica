package org.gastronomica;

import static org.gastronomica.Bridge.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BridgeTest {
    @Test void isothermalLowerBoundAndRefusals() {
        Curve c=new Curve(.04629,.02718,.01807);
        Rig r=new Rig(8,8e-5,2e-4,39e-9,35,0,1.2,c);
        State s=advance(r,prime(r),new Drive(0,35),.00125);
        assertEquals(35,s.mean());
        assertEquals(0,s.workJ());
        assertThrows(IllegalArgumentException.class,()->inspect(r,s,new Drive(.001,34.999)));
        assertThrows(IllegalArgumentException.class,()->new Rig(8,8e-5,2e-4,0,35,0,1,c));
        Rig fast=new Rig(8,8e-5,2e-4,11e-9,38,0,1,new Curve(.005,.005,.005));
        assertThrows(IllegalArgumentException.class,()->inspect(fast,prime(fast),new Drive(.1,38)));
    }
    @Test void changingArea() {
        Rig r=new Rig(16,8e-5,2e-4,39e-9,38,0,1.2,new Curve(.04629,.02718,.01807));
        State a=prime(r);
        Drive d=new Drive(.005,60);
        State b=advance(r,a,d,.002);
        assertTrue(r.area(b.gap())>r.area(a.gap()));
        assertEquals(0,b.outJ());
        assertEquals(d.load()*(a.gap()-b.gap()),b.workJ(),1e-18);
        assertEquals(0,b.residual(r),1e-11);
        double[] copy=b.t();
        copy[0]=0;
        assertTrue(b.at(0)>38);
    }
}
