package org.gastronomica;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import org.gastronomica.SharedPores.Store;

class AffineSupportTest {
    final Store[] cells={new Store(.5,500,.9),new Store(.5,500,.9)};
    final double[] relaxed={.5,.5};
    AffineSupport.Solution test(double a,double b,double free,double restraint){
        return AffineSupport.solve(2,cells,1,new double[]{a,b},relaxed,free,1000,restraint);
    }
    @Test void closedAndDrained(){
        assertEquals(.9,test(.5,.5,-.2,0).determinant(),1e-13);
        assertEquals(.8,test(.1,.1,-.2,0).determinant(),1e-13);
        assertEquals(.95,test(.5,.5,-.2,2000).determinant(),1e-13);
        assertEquals(10,test(.5,.5,-.2,0).springJ(),1e-11);
    }
    @Test void activeSubsetAndStop(){
        var a=test(.45,.2,-.2,0);
        assertEquals(.85,a.determinant(),1e-13);
        assertEquals(0,a.stress(),1e-10);
        assertEquals(1,test(.7,.65,-.1,0).determinant());
        assertEquals(-75,test(.7,.65,-.1,0).stress(),1e-10);
    }
    @Test void invalidOrInverted(){
        assertThrows(ArithmeticException.class,()->test(.9,.1,-.45,0));
        assertThrows(IllegalArgumentException.class,()->test(.5,.5,-1,0));
        assertThrows(ArithmeticException.class,()->test(Double.NaN,.1,0,0));
        assertThrows(IllegalArgumentException.class,()->AffineSupport.stretch(0));
        assertEquals(.9,AffineSupport.stretch(.81));
    }
}
