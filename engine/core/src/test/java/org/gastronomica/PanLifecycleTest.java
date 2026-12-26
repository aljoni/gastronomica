package org.gastronomica;

import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PanLifecycleTest {
    private static final Boundary AIR = Boundary.air(22, 10, .9, .008, 1200);

    private static StripAssembly specimen(int piece) {
        var m = new Mixture().add(Ingredients.builtIn().get("beef"), .004, 8);
        var slab = PorousFood.uniform(m, Geometry.slab(.004,.001,16),
                Transport.defaults(), MoistureMaterial.muscle()).deform(Deformation.isotropic(.5));
        var lane = new StripAssembly.Lane(slab, StripMechanics.Material.fibrous(0), PanPool.DEFAULT_DRAIN_RATE);
        return StripAssembly.start(piece,.15,9.81,true, Collections.nCopies(7,List.of(lane)), null,
                new StripAssembly.Environment(0,310,AIR,false,false));
    }

    private static PanPool heat(PanPool plate, int seconds) {
        return plate.advance(seconds,22,false,false,List.of());
    }

    private static PanBalance check(PanPool plate, StripAssembly... specimens) {
        var columns = List.of(specimens).stream().flatMap(body ->
                IntStream.range(0,body.size()).mapToObj(i -> body.profile(i,0))).toList();
        var result = PanBalance.of(plate,22,columns);
        assertEquals(0,result.residualKg(),1e-11);
        assertEquals(0,result.residualJ(),1e-5);
        assertEquals(0,plate.plateResidualJ(),1e-6);
        return result;
    }

    @Test void emptyPlateHasFiniteWarmupAndPassiveCooling() {
        var initial = PanPool.empty(22).finite(700,900,2.5).setpoint(170);
        var hot = heat(initial,120);
        assertEquals(22 + 900/2.5*(1-Math.pow(700/702.5,120)),hot.panC(),1e-10);
        assertEquals(120*900,hot.suppliedJ());
        var cool = heat(hot.setpoint(10),60);
        assertEquals(22 + (hot.panC()-22)*Math.pow(700/702.5,60),cool.panC(),1e-10);
        assertEquals(hot.suppliedJ(),cool.suppliedJ());
        assertEquals(0,check(cool).inputKg());
        assertEquals(170,heat(hot,100).panC(),1e-10);
        assertEquals(22,initial.panC());
    }

    @Test void preheatChargeServeAndReuseWithoutResettingAnyClocks() {
        var preheated = heat(PanPool.empty(22).finite(700,900,2.5).setpoint(185),200);
        var pan = heat(preheated.add(CookingMedium.butter(.015,4)),60);
        assertTrue(pan.medium().liquidFatKg()>0);
        assertEquals(.015,check(pan).inputKg());
        var off = specimen(41).advance(4,1);
        var on = off.attach(pan);
        assertEquals(4,on.seconds());
        assertEquals(260,on.pool().orElseThrow().seconds());
        assertEquals(60,on.pool().orElseThrow().medium().seconds());
        assertEquals(185,on.environment().targetC());
        assertArrayEquals(off.copyColumn(3,0).save(),on.copyColumn(3,0).save());
        assertThrows(IllegalStateException.class, () -> on.attach(pan));
        assertThrows(IllegalStateException.class, () -> off.detach(AIR));
        var first = on.advance(140,1);
        assertArrayEquals(first.save(), StripAssembly.restore(on.save()).advance(140,1).save());
        var split = first.detach(AIR);
        assertEquals(AIR,split.specimen().face(0,0,false));
        assertTrue(split.pan().lipidKg()>0);
        assertEquals(.043,check(split.pan(),split.specimen()).inputKg(),1e-12);

        var hot = heat(PanPool.restore(split.pan().save()),30);
        assertEquals(split.pan().directJ(),hot.directJ());
        assertEquals(split.pan().lipidKg(),hot.lipidKg());
        assertEquals(230,hot.medium().seconds());
        var firstRested = split.specimen().advance(10,1);
        var second = specimen(42).attach(hot).advance(40,1).detach(AIR);
        var balance = check(second.pan(),firstRested,second.specimen());
        assertEquals(.071,balance.inputKg(),1e-12);
        assertTrue(balance.exportedKg()>0);
        var again = firstRested.attach(second.pan()).advance(5,1);
        assertEquals(41,again.piece());
        assertEquals(159,again.seconds());
        assertEquals(475,again.pool().orElseThrow().seconds());
        check(again.pool().orElseThrow(),again,second.specimen());
    }

    @Test void prescribedSourceHasNoPlateInventoryAndCanBeYoungerThanTheFood() {
        var item = specimen(13).advance(8,1).attach(PanPool.empty(142)).advance(2,1);
        var loaded = StripAssembly.restore(item.save());
        var plate = loaded.pool().orElseThrow();
        assertEquals(2,plate.seconds());
        assertEquals(142,plate.panC());
        var ledger = check(plate,loaded);
        assertEquals(7*loaded.profile(0,0).balance().initialJ(),ledger.inputJ(),1e-9);
        assertTrue(plate.directJ()>0);
    }
}
