package org.gastronomica;

import java.util.Arrays;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PanStudyTest {
    @Test void insulatedDiskStoresAbsorbedPowerForEitherFootprint() {
        for (boolean ring : new boolean[]{false,true}) {
            var pan = new PanHeat(17,22,false,0,167,.004);
            pan.step(.5,80,ring,22,0,0);
            assertEquals(40,pan.storedJ(),1e-10);
            assertEquals(ring,pan.at(.065)>pan.at(0));
        }
    }

    @Test void squareProjectionPreservesAreaAndCancelsOppositeMirrorLoads() {
        var map = PanPatch.of(10);
        double[] area = new double[900];
        Arrays.fill(area,.002*.002);
        double[] rings = map.watts(area,1);
        // The first three 10 mm annuli fit completely inside the 60 mm square.
        assertEquals(Math.PI*.030*.030,rings[0]+rings[1]+rings[2],1e-15);
        assertEquals(.060*.060,Arrays.stream(rings).sum(),1e-15);
        double[] q = new double[900];
        q[9]=1;
        q[20]=-1;
        assertArrayEquals(new double[10],map.watts(q,.25),0);
    }

    @Test void directFloorDebitsTheSameJoulesOnce() {
        var pan = new PanHeat(32,49);
        var map = PanPatch.of(32);
        var rig = new IslandRig(2,30,true,true,false,1,false);
        double[] q = rig.floorStep(.25,map.read(pan.base()),IslandRig.ACCESS);
        pan.exchange(.25,32,false,22,map.watts(q,.25));
        assertTrue(rig.body().heat()>0);
        assertEquals(0,rig.plateJ());
        assertEquals(rig.body().heat()+rig.film().heat(),pan.transferJ(),1e-12);
        assertEquals(8,pan.storedJ()+pan.lossJ()+pan.transferJ(),1e-9);
        rig.audit();
    }

    @Test void insulatedColumnStaysColdAndCoolingIsRefused() {
        var isolated = new PanSample(4,12,105000,0);
        assertEquals(0,isolated.advance(.05,38));
        assertEquals(0,isolated.storedJ());
        var sample = new PanSample(4,12,105000,200);
        double w = sample.advance(.05,38);
        assertTrue(w>0);
        assertEquals(.05*w,sample.storedJ(),1e-12);
        double[] before = sample.state();
        assertThrows(IllegalArgumentException.class,()->sample.advance(.05,10));
        assertArrayEquals(before,sample.state());
    }

    @Test void tiltedFilmConservesVolumeAndRecordsLostPotential() {
        var oil = new PanOil(16,new double[]{.04629,.02718,.01807},0);
        oil.seed(1.6e-6,.032,0,0);
        double[] t = new double[16*16];
        Arrays.fill(t,50);
        double start = oil.potential(2);
        oil.advance(t,.1,2);
        assertEquals(1.6e-6,oil.volume(),1e-18);
        assertTrue(oil.loss()>0);
        assertEquals(start,oil.potential(2)+oil.loss(),1e-16);
        double[] before = oil.depth();
        Arrays.fill(t,34);
        assertThrows(IllegalArgumentException.class,()->oil.advance(t,.1,2));
        assertArrayEquals(before,oil.depth());
    }
}
