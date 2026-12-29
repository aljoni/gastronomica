package org.gastronomica;

import static org.gastronomica.Clearance.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClearanceTest {
    @Test void railComplementarityAndHeat() {
        Rig r=new Rig(32,80e-6,0,.02,0);
        State start=prime(r,0);
        Drive idle=new Drive(0,0,0,0,0,48,null);
        assertEquals(MASS*G,inspect(r,start,idle).reaction(),1e-13);
        Drive peak=new Drive(600,0,0,0,0,48,null);
        State raised=advance(r,start,peak,.005);
        assertTrue(raised.lift()>0);
        assertEquals(0,inspect(r,raised,idle).reaction());
        assertTrue(inspect(r,raised,idle).speed()<0);
        assertEquals(raised.kg()-start.kg(),raised.sums().incoming()-raised.sums().expelled(),1e-16);
        assertEquals(raised.sums().advected()+raised.sums().heating()+raised.sums().loss(),
            raised.thermal()-start.thermal(),1e-10);
        assertEquals(0,start.lift());
        assertThrows(IllegalArgumentException.class,()->advance(r,start,peak,10));
        assertThrows(IllegalArgumentException.class,()->inspect(r,start,new Drive(0,0,0,0,0,20,-1e-6)));
    }
}
