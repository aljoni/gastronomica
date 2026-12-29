package org.gastronomica;

import org.gastronomica.LiquidCircuit.Chamber;
import org.gastronomica.LiquidCircuit.Link;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LiquidCircuitTest {
    final Chamber cell=new Chamber(1,100,0);
    final double[] open={1};
    final LiquidCircuit pair=new LiquidCircuit(List.of(cell,cell),List.of(new Link(0,1,.001)),1000);

    @Test void communicatingVessels(){
        double[] m={.8,.2};
        double w=0;
        for(int i=0;i<20;i++){
            pair.solve(m,.5,open,false);
            m[0]=pair.remaining(0);m[1]=pair.remaining(1);
            w+=pair.dissipatedJ();
        }
        assertEquals(.5+.3*Math.pow(.9,20),m[0],1e-14);
        assertEquals(1,m[0]+m[1],1e-14);
        assertEquals(pair.stored(0,.8)+pair.stored(1,.2),
                     pair.stored(0,m[0])+pair.stored(1,m[1])+w,1e-15);
    }
    @Test void equilibriumAndReversal(){
        double[] m={.3,.3};
        pair.solve(m,1,open,true);
        assertEquals(0,pair.sent(0));
        pair.solve(new double[]{.2,.7},1,open,true);
        assertEquals(-.05*.7*.8,pair.sent(0),1e-16);
        pair.solve(new double[]{.7,.2},1,new double[]{0},true);
        assertEquals(0,pair.sent(0));
        var elevated=new Chamber(1,100,.005);
        var rig=new LiquidCircuit(List.of(elevated,cell),List.of(new Link(0,1,.01)),1000);
        rig.solve(new double[]{.25,.25+LiquidCircuit.G*.05},.001,open,true);
        assertEquals(0,rig.sent(0),1e-17);
    }
    @Test void oneWayDrainAndNearEmpty(){
        var d=new LiquidCircuit(List.of(cell),List.of(new Link(0,-1,.001)),1000);
        d.solve(new double[]{1e-15},1,open,true);
        assertEquals(1e-31,d.sent(0),1e-45);
        d.solve(new double[]{0},1,open,true);
        assertEquals(0,d.sent(0));
        d.solve(new double[]{1},1,open,true);
        assertEquals(.1,d.sent(0),1e-15);
        assertEquals(d.stored(0,1)-d.stored(0,.9),d.dissipatedJ(),1e-16);
    }
    @Test void competingBranchesAndAdjoint(){
        var q=new LiquidCircuit(List.of(cell,cell,cell),List.of(new Link(0,2,.001),
                new Link(1,2,.002),new Link(2,-1,.001)),1000);
        double[] m={.8,.05,.3}, label={.8,0,.09}, rem=new double[3],w=new double[3];
        q.solve(m,1,new double[]{1,1,1},true);
        assertTrue(q.sent(1)<0 && q.sent(0)>0);
        q.advect(label,rem);
        double[] f={q.fraction(0),q.fraction(1),q.fraction(2)};
        q.pullback(f,new double[]{0,1,0},new double[]{0,0,1},w);
        assertEquals(rem[1]+label[2]*f[2],w[0]*label[0]+w[2]*label[2],1e-16);
        assertEquals(.89,rem[0]+rem[1]+rem[2]+label[2]*f[2],1e-15);
    }
    @Test void refuseInvalidAndUnsafe(){
        double[] m={.7,.2};
        assertThrows(ArithmeticException.class,()->pair.solve(m,100,open,false));
        assertThrows(IllegalStateException.class,()->pair.remaining(0));
        assertArrayEquals(new double[]{.7,.2},m);
        assertThrows(IllegalArgumentException.class,()->pair.solve(m,1,new double[]{Double.NaN},true));
        assertThrows(IllegalArgumentException.class,()->new Chamber(1,2,Double.NaN));
        assertThrows(IllegalArgumentException.class,()->new Link(0,0,1));
        // dt=8 dissipates total energy but swaps the high and low pressure sides.
        assertThrows(ArithmeticException.class,()->pair.solve(new double[]{.8,.2},8,open,false));
        assertThrows(ArithmeticException.class,()->pair.solve(new double[]{.55,.45},15,open,false));
    }
}
