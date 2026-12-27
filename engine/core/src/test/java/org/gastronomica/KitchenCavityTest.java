package org.gastronomica;

import java.nio.ByteBuffer;
import java.util.*;
import java.util.zip.CRC32;
import org.junit.jupiter.api.Test;
import static java.lang.StrictMath.PI;
import static org.junit.jupiter.api.Assertions.*;
import static org.gastronomica.Kitchen.*;
import static org.gastronomica.KitchenBodyTest.*;

class KitchenCavityTest {
    private static AnnularBody material(boolean connected) {
        var ingredients=Ingredients.builtIn();
        var mix=new Mixture().add(ingredients.get("flour"),.010,20).add(ingredients.get("egg"),.014,20)
            .add(ingredients.get("milk"),.016,20).advance(60,Environment.insulated(),Action.STIR,.8).rest(540);
        var cup=new CellularSlab.Vessel(PI*.032*.032,2*PI*.032,.03,21,100,25,.008,.85);
        var network=new CellularSlab.Network(20,15000,5,.016,1500,0,0);
        var law=new Cavities.Law(1e-16,1e-8,.25,.05,50,4);
        var motion=new AnnularBody.Coupling(4,500,10000,1,.0001,1);
        if(!connected) return new AnnularBody(mix,cup,180,16,.035,network,Transport.defaults(),
            MoistureMaterial.defaults(),law,motion);
        return new AnnularBody(mix,cup,180,16,.035,network,Transport.defaults(),
            MoistureMaterial.defaults(),law,motion,CavitySystem.Law.reference());
    }
    private static Packet fresh() { return new Packet(material(true).save()); }
    private static AnnularBody get(Kitchen k) { return AnnularBody.restore(k.bodyFrame("new")); }
    private static void agrees(AnnularBody a,AnnularBody b) {
        assertEquals(a.cavityLaw(),b.cavityLaw());
        assertEquals(a.faces(),b.faces());
        assertEquals(a.links(),b.links());
        assertEquals(a.communication(),b.communication());
        assertEquals(a.geometry(),b.geometry());
        assertEquals(a.history(),b.history());
        assertEquals(a.traffic(),b.traffic());
        assertEquals(a.read(),b.read());
        assertEquals(a.totals(),b.totals());
        assertArrayEquals(a.save(),b.save());
    }
    @Test void pendingPacketsAndThreeActiveSchemasHaveSeparateOwners() {
        var k=new Kitchen(1);
        assertEquals('1',k.save()[3]);
        var seed=material(true).save();
        var command=new Deform("new",new Packet(seed),4,RACK);
        seed[0]^=1;
        long ticket=k.schedule(1,command);
        var next=Kitchen.restore(k.save());
        assertEquals('2',next.save()[3]);
        k.cancel(ticket);
        assertEquals('1',k.save()[3]);
        next.apply(new Deform("single",new Packet(sample(true).save()),4,RACK),
            new Deform("old",new Packet(material(false).save()),4,RACK));
        next.advanceTo(1);
        assertEquals(Set.of("single","old","new"),next.bodies());
        assertFalse(next.isAnnular("single"));
        assertTrue(next.isAnnular("old") && next.isAnnular("new"));
        assertEquals('1',next.bodyFrame("old")[3]);
        assertEquals('2',next.bodyFrame("new")[3]);
        assertEquals(CavitySystem.Law.reference(),get(next).cavityLaw());
        assertEquals(0,get(next).seconds());
        next.bodyFrame("new")[10]^=1;
        assertArrayEquals(command.checkpoint().bytes(),next.bodyFrame("new"));
        assertArrayEquals(next.save(),Kitchen.restore(next.save()).save());
        verify(next);
    }
    // Recompute both CRCs after changing a live hydraulic aperture. The
    // saved route must still be compatible with the recorded geometry.
    private static void rejectFalsePort(Kitchen kitchen) {
        var outer=KitchenWire.decode(kitchen.save(),Kitchen.Extended.class,0x474b4932);
        var op=outer.bodies()[0];
        var packet=KitchenWire.decode(op.checkpoint().bytes(),AnnularBody.Connected.class,AnnularBody.PORTS);
        var routes=packet.state().links();
        assertTrue(routes.length>0);
        var edge=routes[0];
        routes[0]=new CavitySystem.Link(edge.left(),edge.right(),edge.apertureM()/2);
        var invalid=new Packet(KitchenWire.encode(packet,AnnularBody.PORTS));
        outer.bodies()[0]=new Deform(op.id(),invalid,op.hz(),op.climate());
        byte[] falseFrame=KitchenWire.encode(outer,0x474b4932);
        assertThrows(IllegalArgumentException.class,()->Kitchen.restore(falseFrame));
    }
    @Test void damagedAdmissionPreservesInterfacesGasAndPriorTraffic() {
        var a=material(true);
        for(int i=0;i<1920;i++) a.step(.25,HOT);
        assertFalse(a.faces().isEmpty(),"exercise damaged interfaces");
        var before=a.totals();
        var k=new Kitchen(1);
        k.apply(new Deform("new",new Packet(a.save()),4,RACK));
        agrees(a,get(k));
        rejectFalsePort(k);
        assertEquals(before.storedKg(),k.account().inputKg());
        assertEquals(before.storageJ(),k.account().inputJ());
        assertEquals(0,k.account().exportedJ());
        var copy=Kitchen.restore(k.save());
        var altered=k.branch();
        altered.apply(new Expose("new",new Exposure(HOT)));
        altered.advanceTo(20);
        agrees(a,get(k));
        for(int i=0;i<80;i++) a.step(.25,ROOM);
        copy.advanceTo(20);
        for(int i=1;i<=20;i++) k.advanceTo(i);
        assertArrayEquals(copy.save(),k.save());
        agrees(a,get(k));
        assertFalse(Arrays.equals(altered.bodyFrame("new"),k.bodyFrame("new")));
        var after=a.totals();
        assertEquals(after.outAirKg()+after.outVaporKg()-before.outAirKg()-before.outVaporKg(),
            k.account().exportedKg(),1e-14);
        assertEquals(after.heatJ()-before.heatJ()-after.atmosphereJ()+before.atmosphereJ(),
            k.account().boundaryJ(),1e-8);
        verify(altered); verify(k);
    }
    @Test void validEnvelopeRejectsDamagedLivePayloadOrFalseVersion() {
        var k=new Kitchen(1);
        k.apply(new Deform("new",fresh(),4,RACK));
        var original=k.save();
        for(boolean falseVersion:new boolean[]{true,false}) {
            byte[] raw=k.bodyFrame("new");
            if(falseVersion) {
                raw[3]='1';
                var crc=new CRC32();
                crc.update(raw,0,raw.length-4);
                ByteBuffer.wrap(raw).putInt(raw.length-4,(int)crc.getValue());
            } else raw[raw.length-1]^=1;
            var bad=new Deform("new",new Packet(raw),4,RACK);
            var frame=KitchenWire.decode(original,Kitchen.Extended.class,0x474b4932);
            frame.bodies()[0]=bad;
            byte[] corrupted=KitchenWire.encode(frame,0x474b4932);
            assertThrows(IllegalArgumentException.class,()->Kitchen.restore(corrupted));
            assertThrows(IllegalArgumentException.class,()->k.apply(new Expose("new",new Exposure(HOT)),
                new Deform("second",bad.checkpoint(),4,RACK)));
            assertArrayEquals(original,k.save());
        }
    }
    private static Kitchen pair(int hz) {
        var k=new Kitchen(hz);
        var seed=fresh();
        k.apply(oven("oven",210),new Deform("new",seed,4,CHAMBER),new Deform("peer",seed,8,CHAMBER));
        k.schedule(4L*hz,new Expose("new",RACK));
        k.schedule(6L*hz,new Expose("new",CHAMBER));
        k.schedule(6L*hz,new Expose("new",RACK));
        return k;
    }
    @Test void failedOperationRollsBackTheEntireIntervalAndPendingAgenda() {
        var k=pair(1);
        var other=pair(2);
        long order=k.schedule(8,new Divide("new","invalid",.5));
        var before=k.save();
        var restored=Kitchen.restore(before);
        assertThrows(IllegalArgumentException.class,()->restored.advanceTo(10));
        assertArrayEquals(before,restored.save());
        restored.cancel(order);
        restored.advanceTo(10);
        other.advanceTo(20);
        assertEquals(RACK,restored.climate("new"));
        assertEquals(CHAMBER,restored.climate("peer"));
        for(String id:restored.bodies()) assertArrayEquals(other.bodyFrame(id),restored.bodyFrame(id));
        verify(restored); verify(other);
    }
}
