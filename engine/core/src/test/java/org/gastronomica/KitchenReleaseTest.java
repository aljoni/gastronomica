package org.gastronomica;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.gastronomica.Kitchen.*;
import static org.gastronomica.KitchenBodyTest.*;

class KitchenReleaseTest {
    private static final int RATE=128;
    private static final AxialAssembly.Law LAW=new AxialAssembly.Law(1./131072,50000,2000,1,500,0);
    private static final Packet HOT_BODY=heated();
    private static Packet heated() {
        var cat=Ingredients.builtIn();
        var mix=new Mixture().add(cat.get("flour"),.010,20).add(cat.get("egg"),.014,20)
                .add(cat.get("milk"),.016,20).advance(60,Environment.insulated(),Action.STIR,.8).rest(540);
        var cup=new CellularSlab.Vessel(StrictMath.PI*.032*.032,2*StrictMath.PI*.032,.03,21,100,25,.008,.85);
        var network=new CellularSlab.Network(20,15000,5,.016,1500,0,0);
        var body=new AnnularBody(mix,cup,180,16,.035,network,Transport.defaults(),
                MoistureMaterial.defaults(),new Cavities.Law(1e-16,1e-8,.25,.05,50,4),
                new AnnularBody.Coupling(4,500,10000,1,.0001,1),CavitySystem.Law.reference());
        for(int i=0;i<1920;i++) body.step(.25,HOT);
        return new Packet(body.save());
    }
    private static Kitchen load() {
        var k=new Kitchen(RATE);
        k.apply(new Deform("x",HOT_BODY,RATE,RACK));
        return k;
    }
    @Test void projectionRemainsOneOwnerWithNoChangeToStocksOrPriorHistory() {
        var k=load();
        var original=k.save();
        var before=k.account();
        var prior=k.bodyBalance("x");
        k.schedule(0,new Release("x",LAW));
        k=Kitchen.restore(k.save());
        k.advanceTo(0);
        assertEquals(Set.of("x"),k.bodies());
        assertFalse(k.isAnnular("x"));
        assertTrue(k.isReleased("x"));
        assertEquals(new Isothermal(),k.climate("x"));
        assertEquals(before,k.account());
        assertEquals(prior,k.releaseBalance("x").source());
        assertEquals(0,k.history().getLast().admittedKg());
        assertEquals(0,k.history().getLast().removedJ());
        assertArrayEquals(HOT_BODY.bytes(),k.releaseSource("x"));
        assertEquals(0,k.releaseBalance("x").seconds());
        assertArrayEquals(original,Kitchen.restore(original).save());
        var detached=k.releaseSource("x");
        detached[0]^=1;
        k.advanceTo(2);
        assertArrayEquals(HOT_BODY.bytes(),k.releaseSource("x"));
        assertEquals(2./RATE,k.releaseBalance("x").seconds(),1e-12);
        assertEquals(0,k.releaseBalance("x").massErrorKg(),1e-13);
        assertEquals(0,k.releaseBalance("x").energyErrorJ(),1e-6);
        assertEquals(k.releaseBalance("x").boundaryJ(),k.account().boundaryJ(),1e-10);
        assertEquals(k.releaseBalance("x").storageJ(),k.account().storedJ());
        verify(k);
    }
    @Test void directMotionReentryAndGroupedContinuationPreserveOwnerAndBoundaryDifferences() {
        var k=load();
        var direct=AxialAssembly.from(AnnularBody.restore(HOT_BODY.bytes()),LAW);
        k.apply(new Release("x",LAW));
        k.advanceTo(1);
        direct.advance(1./RATE);
        var frame=k.save();
        var other=Kitchen.restore(frame);
        assertArrayEquals(direct.save(),other.releaseFrame("x"));
        assertEquals(direct.report().broken(),other.releaseBalance("x").report().broken());
        var reentered=new Kitchen(RATE/2);
        reentered.apply(new Deform("x",new Packet(k.bodyFrame("x")),RATE,new Isothermal()));
        assertEquals(k.account().storedJ(),reentered.account().inputJ());
        assertEquals(0,reentered.account().boundaryJ());
        var branch=k.branch();
        branch.advanceTo(2);
        branch.advanceTo(3);
        other.advanceTo(3);
        reentered.advanceTo(1);
        direct.advance(1./RATE);
        direct.advance(1./RATE);
        assertArrayEquals(frame,k.save());
        assertArrayEquals(branch.save(),other.save());
        assertArrayEquals(branch.bodyFrame("x"),reentered.bodyFrame("x"));
        assertArrayEquals(direct.save(),branch.releaseFrame("x"));
        assertEquals(branch.account().boundaryJ()-k.account().boundaryJ(),
                reentered.account().boundaryJ(),1e-10);
        verify(reentered); verify(branch);
    }
    @Test void unsupportedTransitionsFailWithoutChangingOwnersAgendaOrClock() {
        var k=load();
        assertThrows(IllegalArgumentException.class,()->new Release("x",
                new AxialAssembly.Law(1./131072,50000,2000,1,500,1)));
        assertThrows(IllegalArgumentException.class,()->k.apply(new Expose("x",new Isothermal())));
        k.apply(new Release("x",LAW),new Deform("y",HOT_BODY,RATE,RACK));
        k.advanceTo(1);
        var original=k.save();
        for(Task bad:List.of(new Release("x",LAW),new Expose("x",RACK),new Export("x"),
                new Divide("x","z",.5),new Deform("z",new Packet(k.bodyFrame("x")),RATE,RACK))) {
            assertThrows(IllegalArgumentException.class,()->k.apply(new Release("y",LAW),bad));
            assertArrayEquals(original,k.save());
        }
        assertThrows(IllegalArgumentException.class,()->k.rings("x"));
        assertThrows(IllegalArgumentException.class,()->k.bodyBalance("x"));
        assertThrows(IllegalArgumentException.class,()->k.releaseSource("y"));
        k.schedule(2,new Release("y",LAW));
        k.schedule(2,new Expose("x",RACK));
        var pending=k.save();
        assertThrows(IllegalArgumentException.class,()->k.advanceTo(3));
        assertArrayEquals(pending,k.save());
    }
    @Test void repairedOuterChecksumsCannotHideDamagedInnerFrames() {
        var k=load();
        k.apply(new Release("x",LAW));
        k.advanceTo(1);
        var original=k.save();
        for(boolean archive:List.of(true,false)) {
            var outer=KitchenWire.decode(original,Kitchen.Extended.class,0x474b4932);
            var item=outer.bodies()[0];
            var state=KitchenWire.decode(item.checkpoint().bytes(),Kitchen.Fixture.class,0x41474b31);
            var broken=archive?state.origin().bytes():state.motion().bytes();
            broken[broken.length-1]^=1;
            var altered=archive?new Kitchen.Fixture(new Packet(broken),state.motion())
                    :new Kitchen.Fixture(state.origin(),new Packet(broken));
            outer.bodies()[0]=new Deform("x",new Packet(KitchenWire.encode(altered,0x41474b31)),
                    RATE,new Isothermal());
            var tampered=KitchenWire.encode(outer,0x474b4932);
            assertThrows(IllegalArgumentException.class,()->Kitchen.restore(tampered));
            assertArrayEquals(original,k.save());
        }
    }
}
