package org.gastronomica;

import java.util.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.Kitchen.*;
import static org.gastronomica.CellularSlab.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class KitchenBodyTest {
    static final Forcing ROOM=new Forcing(Boundary.air(20,8,.9,.006,1200),20,0);
    static final Forcing HOT=new Forcing(Boundary.air(190,12,.9,.012,1200),180,.14);
    static final Exposure RACK=new Exposure(ROOM);
    static final Follow CHAMBER=new Follow("oven",12,.9,.012,.14);
    static CellularSlab sample(boolean connected) {
        var cat=Ingredients.builtIn();
        var input=new Mixture().add(cat.get("flour"),.010,20).add(cat.get("egg"),.014,20)
                .add(cat.get("milk"),.016,20).advance(60,Environment.insulated(),Action.STIR,.8).rest(540);
        var tin=new CellularSlab.Vessel(.0032,.2,.030,21,100,25,.008,.85);
        var law=new Network(20,15000,5,.016,1500,connected?0:50,connected?0:.01);
        if(connected) return new CellularSlab(input,tin,180,16,.035,law,
                Transport.defaults(),MoistureMaterial.defaults(),new Cavities.Law(1e-16,1e-8,.25,.05,50,4));
        return new CellularSlab(input,tin,180,16,.035,law,Transport.defaults(),MoistureMaterial.defaults());
    }
    static Kitchen.Oven oven(String id,double set) {
        var o=new KitchenOven(new KitchenOven.Design(8,20,1200,.052,10500,480,2400,4,12,5,2,3,.015,.30,.05));
        o.target(set); o.advance(8*600);
        return new Kitchen.Oven(id,new Packet(o.save()));
    }
    static void verify(Kitchen k) {
        var a=k.account();
        assertEquals(0,a.massErrorKg(),1e-10);
        assertEquals(0,a.energyErrorJ(),1e-5);
    }
    @Test void olderKitchenVersionSurvivesSchedulingAndCancellation() {
        var k=new Kitchen(1);
        var old=k.save();
        assertEquals('1',old[3]);
        long token=k.schedule(20,new Deform("x",new Packet(sample(false).save()),4,RACK));
        var pending=k.save();
        assertEquals('2',pending[3]);
        var other=Kitchen.restore(pending);
        assertEquals(k.pending(),other.pending());
        other.advanceTo(30);
        assertEquals(10,other.body("x").seconds());
        k.cancel(token);
        assertEquals('1',k.save()[3]);
        assertArrayEquals(old,Kitchen.restore(old).save());
        verify(other);
    }
    @Test void wetCellsAboveAtmosphericBoilingAndAllHistoryRemainBitExact() {
        var s=sample(false);
        for(int i=0;i<3600;i++) s.step(.25,HOT);
        assertTrue(s.read().layers().stream().anyMatch(l->l.c()>100 && l.waterKg()>0));
        var saved=s.save();
        var t=CellularSlab.restore(saved);
        assertEquals(s.read(),t.read());
        assertArrayEquals(saved,t.save());
        for(int i=0;i<80;i++) { s.step(.25,ROOM); t.step(.25,ROOM); }
        assertArrayEquals(s.save(),t.save());
    }
    @Test void grossImportsAndExportsBookOnlyChangesAfterAdmission() {
        var s=sample(false);
        for(int i=0;i<40;i++) s.step(.25,HOT);
        var first=s.read().balance();
        assertTrue(first.outVaporKg()>0 && first.inAirKg()>0);
        var k=new Kitchen(1);
        k.apply(new Deform("x",new Packet(s.save()),4,RACK));
        assertEquals(first.storedKg(),k.account().inputKg());
        assertEquals(first.storageJ(),k.account().inputJ());
        assertEquals(0,k.account().exportedKg());
        k.advanceTo(60);
        var b=k.body("x").balance();
        double kg=b.inVaporKg()+b.inAirKg()-first.inAirKg()-first.inVaporKg();
        assertEquals(first.storedKg()+kg,k.account().inputKg(),1e-14);
        assertEquals(b.outJ()-first.outJ(),k.account().exportedJ(),1e-9);
        assertEquals(b.heatJ()-first.heatJ()-b.atmosphereJ()+first.atmosphereJ(),k.account().boundaryJ(),1e-9);
        verify(k);
    }
    static Kitchen study(int hz) {
        var body=new Packet(sample(true).save());
        var k=new Kitchen(hz);
        k.apply(oven("oven",210),oven("second",140),new Deform("a",body,4,CHAMBER),new Deform("b",body,8,CHAMBER));
        k.schedule(20L*hz,new Expose("b",RACK));
        k.schedule(45L*hz,new Expose("b",new Follow("second",12,.9,.012,.14)));
        k.schedule(60L*hz,new Door("oven",true));
        k.schedule(80L*hz,new Door("oven",false));
        return k;
    }
    @Test void concurrentTinsFollowTheSameSubstepsRegardlessOfTickGrouping() {
        var a=study(1);
        var b=study(2);
        a.advanceTo(20); b.advanceTo(40);
        assertEquals(RACK,a.climate("b"));
        assertEquals(0,a.history().getLast().admittedKg());
        assertEquals(0,a.history().getLast().removedJ());
        assertArrayEquals(a.bodyFrame("b"),b.bodyFrame("b"));
        b=Kitchen.restore(b.save());
        a.advanceTo(180);
        for(int i=42;i<=360;i+=2) b.advanceTo(i);
        for(var id:Set.of("a","b")) {
            assertArrayEquals(a.bodyFrame(id),b.bodyFrame(id));
            assertEquals(180,a.body(id).seconds());
        }
        assertEquals(a.pending(),b.pending());
        assertEquals(a.oven("oven"),b.oven("oven"));
        assertEquals(a.oven("second"),b.oven("second"));
        assertNotEquals(a.body("a").tinC(),a.body("b").tinC());
        verify(a); verify(b);
    }
    @Test void branchesAndWrongTransferCannotMutateLiveOwners() {
        var k=study(1);
        k.advanceTo(30);
        var state=k.save();
        var b=k.branch();
        b.apply(new Expose("a",RACK));
        k.advanceTo(60); b.advanceTo(60);
        assertNotEquals(k.body("a"),b.body("a"));
        assertArrayEquals(k.bodyFrame("b"),b.bodyFrame("b"));
        var expected=k.save();
        var r=Kitchen.restore(state);
        r.advanceTo(60);
        assertArrayEquals(expected,r.save());
        for(Task rejected:new Task[]{new Move("a","second"),new Divide("b","c",.5),
                new Blend("a","b","c","oven"),new Expose("a",new Follow("missing",12,.9,.01,.2)),
                new Deform("a",new Packet(k.bodyFrame("a")),4,RACK),
                new Deform("x",new Packet(k.bodyFrame("a")),3,CHAMBER)}) {
            assertThrows(IllegalArgumentException.class,()->r.apply(new Expose("a",RACK),rejected));
            assertArrayEquals(expected,r.save());
        }
    }
    @Test void lateUnsupportedTaskReversesWholeAdvanceAndOtherEvents() {
        var k=study(1);
        long bad=k.schedule(60,new Blend("a","b","mixed","oven"));
        var state=k.save();
        assertThrows(IllegalArgumentException.class,()->k.advanceTo(100));
        assertArrayEquals(state,k.save());
        k.cancel(bad);
        k.advanceTo(90);
        assertEquals(90,k.body("b").seconds());
        verify(k);
    }
    private static SlabWire.Element change(SlabWire.Element e,double air,double pressure,double stress) {
        return new SlabWire.Element(e.reference(),e.tempC(),e.surfaceC(),e.waterKg(),e.ref(),e.dry(),
                air,e.vap(),e.x(),pressure,e.activity(),e.support(),stress,e.elastic());
    }
    @Test void malformedNestedStatesFailEvenWithFreshOuterChecksum() {
        var k=study(1);
        byte[] live=k.save(), frame=k.bodyFrame("a");
        var f=KitchenWire.decode(frame,SlabWire.Frame.class,SlabWire.MAGIC);
        // The fresh state contains no stored elastic energy. Editing stress
        // alone leaves both whole-kitchen inventories and gas balance intact.
        var e=f.elements()[0];
        f.elements()[0]=change(e,e.air(),e.p(),1e4);
        var force=new Packet(KitchenWire.encode(f,SlabWire.MAGIC));
        var problem=assertThrows(IllegalArgumentException.class,
                ()->k.apply(new Expose("b",RACK),new Deform("x",force,4,RACK)));
        assertEquals("Stress exceeds elastic budget",problem.getMessage());
        assertArrayEquals(live,k.save());
        // Removing all dry air must fail even at consistent ideal gas pressure.
        double vaporPa=e.vap()*MoistureLaw.RV*(e.tempC()+PoreBalance.K0)/(e.x()*e.ref());
        f.elements()[0]=change(e,0,vaporPa,e.stress());
        var vacuum=KitchenWire.encode(f,SlabWire.MAGIC);
        assertTrue(assertThrows(IllegalArgumentException.class,()->CellularSlab.restore(vacuum))
                .getMessage().startsWith("dry air"));
        f.elements()[0]=e;
        // Check that all diagnostic law switches persist in the closed schema.
        f.structure()[0]=Cavities.start(new Cavities.Law(1e-16,1e-8,.25,.05,50,4,true,true,true),16);
        byte[] switches=KitchenWire.encode(f,SlabWire.MAGIC);
        assertArrayEquals(switches,CellularSlab.restore(switches).save());
        f.structure()[0].plane()[1]=4;
        var bad=new Packet(KitchenWire.encode(f,SlabWire.MAGIC));
        assertThrows(IllegalArgumentException.class,()->k.apply(new Deform("x",bad,4,RACK)));
        assertArrayEquals(live,k.save());
        frame[frame.length/2]^=1;
        assertThrows(IllegalArgumentException.class,()->CellularSlab.restore(frame));
        live[80]^=1;
        assertThrows(IllegalArgumentException.class,()->Kitchen.restore(live));
    }
}
