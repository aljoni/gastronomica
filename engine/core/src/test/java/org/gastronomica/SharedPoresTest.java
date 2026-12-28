package org.gastronomica;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import org.gastronomica.SharedPores.*;

class SharedPoresTest {
    Store cell=new Store(1,1000,2);
    SharedPores pair=new SharedPores(List.of(cell,cell),List.of(new Path(0,1,.001,.00025)));
    double[] fill={.8,.2}, empty={0,0}, a={.5,.1}, b={.3,.1},open={1};

    @Test void materialWork() {
        assertEquals(0,cell.pressure(.2,.3));
        assertEquals(100,cell.pressure(.8,.7),1e-12);
        assertEquals(5,cell.energy(.8,.7),1e-13);
        assertThrows(IllegalArgumentException.class,()->cell.energy(2.1,0));
        Support free=SharedPores.support(1,1000,0,.2);
        Support spring=SharedPores.support(1,1000,1000,.2);
        assertEquals(0,free.pressure());assertEquals(.2,free.outwardVolume());
        assertEquals(100,spring.pressure());assertEquals(10,spring.storedJ());
    }
    @Test void donorAndWork() {
        pair.solve(.1,fill,empty,a,b,open,false);
        assertEquals(.03,pair.first(0),1e-15);assertEquals(.0045,pair.second(0),1e-15);
        assertEquals(0,pair.change(0)+pair.change(1));
        double w=0;
        for (int i=0;i<2;i++) w+=cell.energy(fill[i],0)-cell.energy(fill[i]+pair.change(i),0);
        assertEquals(w,pair.loss(),1e-12);
        pair.solve(.1,fill,new double[]{.8,0},a,b,open,true);
        assertEquals(-.001,pair.first(0),1e-15);assertEquals(-.00025,pair.second(0),1e-15);
    }
    @Test void rejectAndDoNotPublishPartialStep(){
        pair.solve(.1,fill,empty,a,b,open,false);
        assertThrows(IllegalArgumentException.class,()->pair.solve(2,fill,empty,a,b,open,false));
        assertThrows(IllegalStateException.class,()->pair.first(0));
        assertThrows(IllegalArgumentException.class,()->pair.solve(.1,fill,empty,a,b,new double[]{Double.NaN},false));
        assertThrows(IllegalArgumentException.class,()->pair.solve(.1,fill,empty,a,a,open,false));
        assertThrows(IllegalArgumentException.class,()->new Path(0,0,1,1));
        assertThrows(IllegalArgumentException.class,()->new Store(0,10,1));
    }
    @Test void pressureIsSharedButOnlyAccessibleMaterialMoves(){
        pair.solve(.1,fill,empty,a,empty,open,true);
        assertEquals(.03,pair.first(0),1e-15);assertEquals(0,pair.second(0));
        pair.solve(.1,fill,new double[]{.7,.1},a,b,new double[]{0},false);
        assertEquals(0,pair.loss());
        pair.solve(.1,new double[]{.5,.5},empty,empty,empty,open,true);
        assertEquals(0,pair.loss());
    }
    @Test void outletConvergesToInverseTimeDrain(){
        double last=10;
        for (int m=1;m<=32;m*=2) {
            SharedPores c=new SharedPores(List.of(cell),List.of(new Path(0,-1,.001,0)));
            double[] q={1},z={0};
            for (int i=0;i<100*m;i++) { c.solve(.1/m,q,z,q,z,open,true);q[0]+=c.change(0); }
            double err=Math.abs(q[0]-1./11);
            assertTrue(err<last && q[0]>0);last=err;
        }
    }
}
