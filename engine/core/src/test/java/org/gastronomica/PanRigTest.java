package org.gastronomica;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class PanRigTest {
    @Test void respectsTheCommonContactPlane(){
        PanRig rig=new PanRig(3,16,true,true,false,1,false);
        rig.advance(120,55,.25,-.1,PanRig.Gate.OPEN,PanRig.ACCESS,0,.25);
        assertTrue(rig.film().mass()>0);
        double[] xyz=rig.body().xyz();
        for(int k=0;k<xyz.length;k+=3) assertTrue(xyz[k]<=.020);
        assertEquals(.020,rig.film().x(0)-rig.film().dx()/2,1e-16);
        assertEquals(.0072,rig.body().mass()+rig.film().mass(),1e-12);
        assertEquals(0,rig.originError(0),1e-12);
        assertEquals(0,rig.originError(1),1e-12);
        assertEquals(0,rig.residual(),1e-8);
        var copy=PanRig.restore(rig.checkpoint());
        for(var r:new PanRig[]{rig,copy})r.advance(2,15,-.2,.2,PanRig.Gate.OPEN,PanRig.ACCESS,0,.25);
        assertArrayEquals(rig.checkpoint(),copy.checkpoint());
    }
    @Test void rejectsInvalidUpdates(){
        var r=new PanRig(2,8,false,false,false,1,false);
        byte[] original=r.checkpoint();
        assertThrows(IllegalArgumentException.class,()->r.advance(5,56,0,0,PanRig.Gate.OPEN,0,0,.25));
        assertThrows(IllegalArgumentException.class,()->r.advance(5,15,.1,0,PanRig.Gate.OPEN,0,90,.25));
        assertArrayEquals(original,r.checkpoint());
        original[18]^=1;
        assertThrows(IllegalArgumentException.class,()->PanRig.restore(original));
    }
    @Test void meltingDoesNotImplyEscape(){
        var r=new PanRig(3,12,true,false,false,1,false);
        r.advance(180,55,0,0,PanRig.Gate.CLOSED,PanRig.ACCESS,0,.25);
        assertEquals(0,r.film().mass());
        assertTrue(r.body().latent()>0);
        r.advance(1,55,0,0,PanRig.Gate.OPEN,PanRig.ACCESS,0,.25);
        assertTrue(r.film().mass()>0);
    }
    @Test void disjointRowsNeverCommunicate(){
        assertEquals(0,PanRig.share(4,40,2,19,false));
        for(int n=2;n<=25;n++)for(int m=8;m<=100;m+=4){
            double slot=0;
            for(int y=0;y<n;y++){
                double all=0;
                for(int r=m/4;r<3*m/4;r++){
                    all+=PanRig.share(n,m,y,r,false);
                    slot+=PanRig.share(n,m,y,r,true)/n;
                }
                assertEquals(1,all,2e-15);
            }
            assertEquals(.25,slot,2e-15);
        }
    }
}
