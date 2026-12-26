package org.gastronomica;

import java.util.List;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.gastronomica.Component.*;
import static org.junit.jupiter.api.Assertions.*;

class StripAssemblyTest {
    private static final Boundary AIR = Boundary.air(22,10,.9,.008,1200);
    private static StripAssembly.Environment env(boolean turn) {
        return new StripAssembly.Environment(170,310,AIR,true,turn);
    }
    private static PorousFood column(String key) {
        var i = new Ingredient(key, Map.of(WATER,.68,PROTEIN,.20,FAT,.12),0,0,0,6,.04,.001,1000,0,0,1,65);
        return PorousFood.uniform(new Mixture().add(i,.004,8), Geometry.slab(.004,.001,16),
                Transport.defaults(), MoistureMaterial.muscle()).deform(Deformation.isotropic(.5));
    }
    private static StripAssembly strip(PorousFood seed, boolean coupled, PanPool bath) {
        var lane = new StripAssembly.Lane(seed, StripMechanics.Material.fibrous(0), PanPool.DEFAULT_DRAIN_RATE);
        return StripAssembly.start(19,.15,9.81,coupled,Collections.nCopies(7,List.of(lane)),bath,env(false));
    }
    @Test void snapshotsAreDetachedAndIdentityIsIrrelevantThroughTheFeedbackLoop() {
        var seed = column("m");
        var a = strip(seed,true,PanPool.empty(170));
        var bytes = a.save();
        seed.advance(1,AIR,AIR);
        a.copyColumn(0,0).advance(1,AIR,AIR);
        var b = strip(column("egg"),true,PanPool.empty(170));
        var result = a.advance(80,.5).change(env(true)).advance(7,.5);
        assertArrayEquals(bytes,a.save());
        assertArrayEquals(result.save(), b.advance(80,.5).change(env(true)).advance(7,.5).save());
        assertEquals(19,result.piece());
        assertThrows(UnsupportedOperationException.class, () -> result.shape().stations().clear());
    }
    @Test void directPathAndGapsActuallyAdvanceDifferentStates() {
        var a = strip(column("a"),false,null);
        var b = strip(column("b"),true,null);
        assertEquals(1,b.supported(),1e-9);
        a = a.advance(70,1).change(env(true));
        b = b.advance(70,1);
        var turned = b.change(env(true));
        assertEquals(b.seconds(),turned.seconds());
        assertArrayEquals(b.copyColumn(0,0).save(),turned.copyColumn(0,0).save());
        assertEquals(AIR,turned.face(0,0,false));
        assertNotEquals(b.supported(),turned.supported(),.001);
        a=a.advance(4,1);
        b=turned.advance(4,1);
        assertEquals(310,a.transfer(0).conductance(),1e-10);
        assertTrue(b.transfer(0).conductance()<310);
        assertNotEquals(a.profile(0,0).meanC(),b.profile(0,0).meanC(),1e-4);
    }
    @Test void finiteWetTurnAndRecoveryCloseAllLedgers() {
        var pre = strip(column("m"),true,PanPool.empty(170).finite(600,400,1.5)).advance(90,1);
        var s = pre.change(env(true)).add(CookingMedium.butter(.01,4)).advance(30,.5);
        var again = StripAssembly.restore(s.save());
        assertEquals(s.shape(),again.shape());
        assertEquals(s.transfer(0),again.transfer(0));
        assertArrayEquals(s.advance(5,.5).save(),again.advance(5,.5).save());
        var p = s.pool().orElseThrow();
        assertTrue(p.lipidKg()>0);
        assertEquals(0,p.plateResidualJ(),1e-6);
        assertEquals(0,p.residualJ(),1e-6);
        assertEquals(0,p.residualKg(),1e-12);
        double lipid=0,drip=0,energy=0;
        for(int j=0;j<s.size();j++) {
            var l=s.profile(j,0).balance();
            assertEquals(0,l.residualJ(),1e-6);
            assertEquals(0,l.residualKg(),1e-12);
            // Only the downward face is intercepted. The other exports to the environment.
            var before = pre.copyColumn(j,0);
            var after = s.copyColumn(j,0);
            lipid+=l.lipidKg();
            drip+=before.traffic(false).dripKg()+after.traffic(true).dripKg()-before.traffic(true).dripKg();
            energy+=l.lipidJ()+before.traffic(false).dripJ()+after.traffic(true).dripJ()-before.traffic(true).dripJ();
        }
        assertEquals(p.lipidKg(),lipid,1e-12);
        assertEquals(p.dripKg(),drip,1e-12);
        assertEquals(p.dripJ()+p.lipidJ(),energy,1e-6);
    }
    @Test void malformedAndIncompatibleHistoriesFail() {
        var s = strip(column("m"),true,null);
        var bytes = s.save();
        bytes[bytes.length/2]^=1;
        assertThrows(IllegalArgumentException.class, ()->StripAssembly.restore(bytes));
        assertThrows(IllegalArgumentException.class, ()->s.advance(1,0));
        assertThrows(IllegalArgumentException.class, ()->strip(column("m"),false,PanPool.empty(170)));
        assertThrows(IllegalArgumentException.class, ()->strip(column("m").advance(1,AIR,AIR),true,PanPool.empty(170)));
        assertThrows(IllegalStateException.class, ()->s.add(CookingMedium.butter(.01,4)));
    }
}
