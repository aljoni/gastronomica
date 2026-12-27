package org.gastronomica;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.gastronomica.Kitchen.*;
import static org.gastronomica.KitchenBodyTest.*;

class KitchenRingTest {
    private static AnnularBody specimen() {
        var cat=Ingredients.builtIn();
        var food=new Mixture().add(cat.get("flour"),.010,20).add(cat.get("egg"),.014,20)
                .add(cat.get("milk"),.016,20).advance(60,Environment.insulated(),Action.STIR,.8).rest(540);
        double r=.032;
        var tin=new CellularSlab.Vessel(StrictMath.PI*r*r,2*StrictMath.PI*r,.030,21,100,25,.008,.85);
        return new AnnularBody(food,tin,180,16,.035,new CellularSlab.Network(20,15000,5,.016,1500,0,0),
                Transport.defaults(),MoistureMaterial.defaults(),new Cavities.Law(1e-16,1e-8,.25,.05,50,4),
                new AnnularBody.Coupling(4,500,10000,1,.0001,1));
    }
    @Test void mixedFrameUsesIndependentPayloadsAndKeepsNewOwnersOutOfLegacyViews() {
        var k=new Kitchen(1);
        var prior=sample(true).save();
        k.apply(new Deform("column",new Packet(prior),4,RACK));
        var after=k.save();
        var source=specimen();
        var incoming=source.save();
        var task=new Deform("spatial",new Packet(incoming),4,RACK);
        k.schedule(10,task);
        incoming[7]^=1;
        var copy=Kitchen.restore(k.save());
        assertEquals(k.pending(),copy.pending());
        assertFalse(copy.isAnnular("column"));
        assertThrows(IllegalArgumentException.class,()->copy.rings("column"));
        copy.advanceTo(10);
        assertTrue(copy.isAnnular("spatial"));
        assertEquals(source.read(),copy.rings("spatial"));
        assertThrows(IllegalArgumentException.class,()->copy.body("spatial"));
        assertThrows(UnsupportedOperationException.class,()->copy.rings("spatial").clear());
        assertArrayEquals(source.save(),copy.bodyFrame("spatial"));
        var readout=copy.bodyFrame("spatial");
        readout[5]^=1;
        assertArrayEquals(source.save(),copy.bodyFrame("spatial"));
        assertArrayEquals(after,Kitchen.restore(after).save());
        assertArrayEquals(prior,k.bodyFrame("column"));
        assertEquals(source.totals().storedKg(),copy.history().getLast().admittedKg(),1e-15);
        verify(copy);
    }
    @Test void warmAdmissionChargesOnlyPresentStocksAndPostAdmissionFlows() {
        var body=specimen();
        for(int i=0;i<150;i++) body.step(.25,HOT);
        var start=body.totals();
        var k=new Kitchen(1);
        k.apply(new Deform("a",new Packet(body.save()),4,RACK));
        assertEquals(start.storedKg(),k.account().inputKg());
        assertEquals(start.storageJ(),k.account().inputJ());
        assertEquals(0,k.account().exportedKg());
        k.advanceTo(25);
        for(int i=0;i<100;i++) body.step(.25,ROOM);
        var end=body.totals();
        assertArrayEquals(body.save(),k.bodyFrame("a"));
        assertEquals(end,k.bodyBalance("a"));
        assertEquals(start.storedKg()+end.inAirKg()+end.inVaporKg()-start.inAirKg()-start.inVaporKg(),
                k.account().inputKg(),1e-13);
        assertEquals(end.outJ()-start.outJ(),k.account().exportedJ(),1e-8);
        assertEquals(end.heatJ()-start.heatJ()-end.atmosphereJ()+start.atmosphereJ(),k.account().boundaryJ(),1e-8);
        verify(k);
    }
    private static Kitchen pair(int hz) {
        var k=new Kitchen(hz);
        var load=new Packet(specimen().save());
        k.apply(oven("oven",210),oven("other",140),new Deform("a",load,4,CHAMBER),
                new Deform("b",load,8,CHAMBER));
        k.schedule(10L*hz,new Expose("a",RACK));
        k.schedule(20L*hz,new Expose("a",new Follow("other",12,.9,.012,.14)));
        k.schedule(35L*hz,new Expose("a",RACK));
        k.schedule(35L*hz,new Expose("a",CHAMBER));
        return k;
    }
    @Test void independentClocksAndOrderedExposuresPreserveSpatialFrames() {
        var k=pair(1);
        var grouped=pair(2);
        k.advanceTo(10);
        assertEquals(RACK,k.climate("a"));
        k=Kitchen.restore(k.save());
        k.advanceTo(20);
        assertEquals("other",((Follow)k.climate("a")).oven());
        k.advanceTo(35);
        assertEquals(CHAMBER,k.climate("a"));
        grouped.advanceTo(70);
        assertEquals(k.bodies(),Set.of("a","b"));
        for(String id:k.bodies()) assertArrayEquals(k.bodyFrame(id),grouped.bodyFrame(id));
        var direct=k.save();
        var branch=k.branch();
        branch.apply(new Expose("a",RACK));
        assertArrayEquals(direct,k.save());
        branch.advanceTo(100);
        k.advanceTo(100);
        assertFalse(Arrays.equals(branch.bodyFrame("a"),k.bodyFrame("a")));
        assertArrayEquals(branch.bodyFrame("b"),k.bodyFrame("b"));
        for(Kitchen candidate:List.of(k,branch,grouped)) verify(candidate);
    }
    @Test void validOuterEnvelopesDoNotOverrideNestedChecksumsOrTags() {
        var k=pair(1);
        k.advanceTo(10);
        var frame=k.save();
        for(int offset:new int[]{0,8}) {
            var bad=k.bodyFrame("a");
            bad[offset]^=1;
            assertThrows(IllegalArgumentException.class,()->k.apply(new Expose("b",RACK),
                    new Deform("c",new Packet(bad),4,RACK)));
            assertArrayEquals(frame,k.save());
            var state=KitchenWire.decode(frame,Kitchen.Extended.class,0x474b4932);
            var a=state.bodies()[0];
            state.bodies()[0]=new Deform(a.id(),new Packet(bad),a.hz(),a.climate());
            byte[] modified=KitchenWire.encode(state,0x474b4932);
            assertThrows(IllegalArgumentException.class,()->Kitchen.restore(modified));
        }
    }
    @Test void unsupportedDivisionOrExposureRollsBackClockLiveDataAndAgenda() {
        var k=pair(1);
        var before=k.save();
        for(Task rejected:new Task[]{new Divide("a","portion",.5),
                new Blend("a","b","c","oven"),new Expose("b",new Follow("missing",12,.9,.012,.14)),
                new Deform("a",new Packet(k.bodyFrame("a")),4,RACK),
                new Deform("c",new Packet(k.bodyFrame("a")),3,CHAMBER)}) {
            assertThrows(IllegalArgumentException.class,()->k.apply(new Expose("a",RACK),rejected));
            assertArrayEquals(before,k.save());
        }
        var token=k.schedule(15,new Export("a"));
        var pending=k.save();
        assertThrows(IllegalArgumentException.class,()->k.advanceTo(30));
        assertArrayEquals(pending,k.save());
        k.cancel(token);
        k.advanceTo(30);
        verify(k);
    }
}
