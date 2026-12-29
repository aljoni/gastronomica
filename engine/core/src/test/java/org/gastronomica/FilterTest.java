package org.gastronomica;

import org.gastronomica.DrainageGrid.Filter;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FilterTest {
    @Test void nonlinearResidenceAndHydraulicUpperBound(){
        for(double ratio:new double[]{0,1e-9,.01,1,10,1e5})
            for(double duration:new double[]{1e-10,.003,.1,1,4}){
                double f=Filter.fraction(duration,ratio);
                assertTrue(f>=0 && f<=1);
                assertEquals(duration,-StrictMath.log1p(-f)+ratio*f,1e-13*duration);
                assertTrue(ratio*f<=duration+1e-14);
                double a=Filter.fraction(duration/2,ratio);
                double b=Filter.fraction(duration/2,ratio*(1-a));
                assertEquals(f,a+(1-a)*b,1e-14);
            }
        assertEquals(0,Filter.fraction(0,0));
        assertEquals(1,Filter.fraction(1000,1));
        assertThrows(IllegalArgumentException.class,()->new Filter(1,1e-12,1.01));
        assertThrows(IllegalArgumentException.class,()->Filter.fraction(-1,1));
    }
}
