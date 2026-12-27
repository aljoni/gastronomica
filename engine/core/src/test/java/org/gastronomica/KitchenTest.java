package org.gastronomica;

import java.util.*;
import org.gastronomica.Kitchen.*;
import org.gastronomica.oil.OilTransfer.*;
import org.junit.jupiter.api.Test;

import static java.lang.StrictMath.*;
import static org.junit.jupiter.api.Assertions.*;

class KitchenTest {
    static final Ingredients C=Ingredients.builtIn();
    static final Zone QUIET=new Zone("Q",Environment.insulated(),Action.REST,0);
    static final Zone HOT=new Zone("H",new Environment(95,2,.000015,.25),Action.STIR,.5);
    static final Zone COLD=new Zone("B",new Environment(10,.7,0,0),Action.REST,0);
    static Mixture make(String key,double mass,double t) {
        return new Mixture().add(C.get(key),mass,t);
    }
    static Import stock(String id,String key,double mass,double t) {
        return new Import(id,"Q",new Packet(make(key,mass,t).save()));
    }
    static Bath bath(int hz) {
        return new Bath("liquid",new Immersion.Solid(100,.02,.1,.01,1450,1700,.05,16),
                new Immersion.Law(12,5e-5,.1,16,1.3e-10,25000,1.1,.1,.4,250,false),
                new Immersion.Liquid(.04,0,0,0,0,0,22),3,95,2,hz);
    }
    static Kitchen basis() {
        var k=new Kitchen(2);
        k.apply(QUIET,HOT,COLD,bath(4),new Plate("plate",22,700,900,2.5,22,170,8));
        return k;
    }
    static void budget(Kitchen k) {
        assertEquals(0,k.account().massErrorKg(),1e-11);
        assertEquals(0,k.account().energyErrorJ(),1e-5);
    }
    static void failure(Kitchen k,Task... work) {
        byte[] old=k.save();
        assertThrows(IllegalArgumentException.class,()->k.apply(work));
        assertArrayEquals(old,k.save());
    }
    @Test void finiteThermalAnalyticalLimitAndIndependentRest() {
        var k=basis();
        k.apply(stock("a","water",.1,80),stock("b","water",.1,80),new Move("a","B"));
        k.advanceTo(200);
        assertEquals(10+70*exp(-.7*100/418),k.batch("a").temperatureC(),1e-10);
        assertEquals(80,k.batch("b").temperatureC(),1e-10);
        assertEquals(100,k.bath("liquid").seconds());
        assertEquals(100,k.plate("plate").seconds());
        assertTrue(k.plate("plate").plateC()>100);
        assertEquals(100,k.batch("b").seconds());
        budget(k);
    }
    @Test void commandsOnSameTickAreOrderedPendingAndInvertibleOnlyByChangingInputs() {
        var k=basis();
        k.schedule(3,stock("same","water",.1,20));
        k.schedule(3,new Divide("same","part",.25));
        k.schedule(3,new Move("part","H"));
        k.schedule(4,new Export("same"));
        var restored=Kitchen.restore(k.save());
        assertEquals(k.pending(),restored.pending());
        restored.advanceTo(3);
        assertEquals("H",restored.location("part"));
        assertEquals(.025,restored.batch("part").massKg(),1e-13);
        assertEquals(0,restored.batch("part").seconds());
        restored.advanceTo(4);
        assertEquals(.075,restored.history().getLast().removedKg(),1e-14);
        failure(restored,stock("same","water",.04,20));
        assertTrue(k.batches().isEmpty());
        budget(restored);
    }
    @Test void lateRejectedCommandRollsBackAllStepsAndEarlierSameTickReceipts() {
        var k=basis();
        k.schedule(25,stock("one","water",.05,10));
        k.schedule(25,new Target("plate",50));
        long bad=k.schedule(25,new Move("missing","B"));
        var bytes=k.save();
        assertThrows(IllegalArgumentException.class,()->k.advanceTo(30));
        assertArrayEquals(bytes,k.save());
        k.cancel(bad); k.advanceTo(30);
        assertEquals(2.5,k.batch("one").seconds());
        budget(k);
    }
    @Test void physicalPortionAndIndependentBranchesHaveDifferentAccounting() {
        var k=basis(); k.apply(stock("a","egg_white",.04,12));
        double input=k.account().inputKg();
        var other=k.branch();
        k.apply(new Divide("a","b",.25),new Move("b","H"));
        k.advanceTo(200); other.advanceTo(200);
        k.apply(new Blend("b","a","joint","B"));
        var receipt=k.history().getLast();
        assertEquals(input,k.account().inputKg());
        assertEquals(input,other.account().inputKg());
        assertEquals(Set.of("a"),other.batches());
        assertEquals(Set.of("joint"),k.batches());
        assertEquals(.04,k.batch("joint").massKg()+k.batch("joint").ledger().evaporatedKg(),1e-12);
        assertTrue(receipt.before().getFirst().observation().texture().denatured()>.5);
        assertEquals(0,receipt.before().getLast().observation().texture().denatured());
        assertEquals(k.batch("joint"),receipt.after().getFirst().observation());
        budget(k); budget(other);
    }
    @Test void priorLedgerCarriedOnImportIsNeverRecharged() {
        var m=make("tomato",.06,22).advance(300,HOT.boundary(),Action.STIR,.5);
        var k=basis(); var old=k.account();
        k.apply(new Import("prepared","H",new Packet(m.save())));
        var obs=k.batch("prepared");
        assertTrue(obs.ledger().heatJ()>0 && obs.ledger().evaporatedKg()>0);
        assertEquals(obs.unfrozenEnthalpyJ(),k.account().inputJ()-old.inputJ(),1e-8);
        k.advanceTo(120);
        var before=k.bath("liquid"); var ready=k.batch("prepared");
        k.apply(new Pour("prepared","liquid",.00036,Immersion.Projection.SUSPENSION));
        var receipt=k.history().getLast();
        assertEquals(360,receipt.before().getFirst().observation().seconds());
        assertEquals(ready.massKg(),k.bath("liquid").storedKg()-before.storedKg(),1e-13);
        assertEquals(before.shells(),k.bath("liquid").shells());
        assertEquals(0,receipt.admittedKg());
        assertTrue(k.batches().isEmpty());
        failure(k,new Pour("prepared","liquid",0,Immersion.Projection.SUSPENSION));
        var b=Kitchen.restore(k.save());
        b.advanceTo(250); k.advanceTo(250);
        assertEquals(k.history(),b.history());
        assertArrayEquals(k.save(),b.save()); budget(k);
    }
    @Test void pureContactWorksWhileFatAndFreezingOfSolutesFailAtomically() {
        var k=basis();
        k.apply(stock("cold","water",.04,-12),stock("hot","water",.2,70),
                stock("fat","butter",.01,70),stock("fruit","tomato",.06,25));
        failure(k,new Blend("hot","fat","x","Q"));
        failure(k,new Blend("cold","fruit","x","Q"));
        failure(k,new Contact("fruit","cold","x",5));
        for(String name:List.of("cold","fat")) failure(k,new Pour(name,"liquid",0,Immersion.Projection.SUSPENSION));
        k.apply(new Contact("hot","cold","pair",1));
        k.advanceTo(100);
        assertTrue(k.contact("pair").iceKg()>0 && k.contact("pair").iceKg()<.04);
        var b=Kitchen.restore(k.save());
        b.advanceTo(700);
        assertEquals(0,b.contact("pair").iceKg());
        assertEquals((.2*4180*70-.04*(12*2060+333600))/(.24*4180),b.contact("pair").liquidC(),1e-11);
        budget(b);
    }
    @Test void exhaustedOwnerSurvivesRoundTripAndDoesNotBreakRollback() {
        var k=new Kitchen(1);
        k.apply(new Zone("H",new Environment(200,100,0,0),Action.REST,0),
                new Import("a","H",new Packet(make("water",.001,95).save())));
        k.advanceTo(1);
        assertEquals(0,k.batch("a").massKg());
        var b=Kitchen.restore(k.save());
        failure(b,COLD,new Move("missing","B"));
        b.advanceTo(5); assertEquals(1,b.batch("a").seconds());
        assertEquals(.001,b.account().exportedKg(),1e-12); budget(b);
    }
    @Test void endpointCannotSmuggleLipidFusionThroughBulkMixOrCooling() {
        var k=basis();
        var slurry=make("water",.1,60).add(C.get("butter"),.01,70);
        k.apply(new Import("m","B",new Packet(slurry.save())),stock("c","water",.1,-12));
        failure(k,new Blend("m","c","bad","B"));
        var checkpoint=k.save();
        assertThrows(IllegalArgumentException.class,()->k.advanceTo(2000));
        assertArrayEquals(checkpoint,k.save());
    }
    @Test void kitchenRejectsDamagedSnapshotsAndWrongControlRates() {
        var k=basis();
        failure(k,new Plate("bad",22,700,900,2.5,22,100,3));
        var a=k.save();
        for(int n:new int[]{0,4,a.length-1}) assertThrows(IllegalArgumentException.class,()->Kitchen.restore(Arrays.copyOf(a,n)));
        a[29]^=1;
        assertThrows(IllegalArgumentException.class,()->Kitchen.restore(a));
        k.advanceTo(8);
        assertThrows(IllegalArgumentException.class,()->k.schedule(7,new Target("plate",80)));
    }
    @Test void transferBetweenTwoHoldersWhileAnotherHeaterRuns() {
        var oven=new KitchenOven(new KitchenOven.Design(4,20,900,.1,4000,750,1500,4,16,6,4,2,.01,1,.08));
        var tin=new KitchenOven.Tin(120,.012,2,280);
        oven.register("one",tin,20,true); oven.register("two",tin,40,false);
        var m=make("egg",.040,10);
        oven.admit("one","load",PorousFood.uniform(m,Geometry.slab(.008,.005,8),
                Transport.defaults(),MoistureMaterial.defaults()));
        var k=basis();
        k.apply(new Kitchen.Oven("o",new Packet(oven.save())),new Target("o",180));
        k.advanceTo(8);
        var p=k.tin("o","one");
        k.apply(new Shift("o","one","two"),new Door("o",true));
        assertNull(k.tin("o","one").profile());
        assertEquals(p.profile(),k.tin("o","two").profile());
        assertEquals(p.tinC(),k.tin("o","one").tinC());
        var b=Kitchen.restore(k.save()); b.advanceTo(20);
        assertEquals(10,b.tin("o","two").profile().seconds());
        assertTrue(b.oven("o").open()); budget(b);
    }
    @Test void interleavedViewerObservationsAndMidContactRestartPreserveAllOilFields() {
        var k=basis(); k.advanceTo(90);
        var oil=new OilPan.Model(new Oil(829,.0037),new Meniscus(10e-6,.0246,60),
                new Texture(new Meniscus(50e-6,.0246,60),.00015,.00006),
                2e-15,.0005,.0001,250,.17,250,0,true);
        var air=Boundary.air(22,8,.9,.006,1200);
        var q=PorousFood.uniform(make("egg_white",.030,12),Geometry.slab(.005,.006,8),
                Transport.defaults(),MoistureMaterial.defaults());
        Packet[] list={new Packet(q.save())};
        k.schedule(92,new Coating("plate","a",list,oil,air,air));
        list[0]=null;
        k.schedule(122,new Lift("plate"));
        var b=Kitchen.restore(k.save());
        assertEquals(b.pending(),k.pending());
        k.advanceTo(145);
        for(int t=91;t<=145;t++) {
            b.advanceTo(t); b.account(); b.plate("plate");
            if(t==103 || t==122) b=Kitchen.restore(b.save());
        }
        assertArrayEquals(k.save(),b.save()); budget(b);
    }
    @Test void awkwardPlateFrequencyHasExactlyTheSameStepsAcrossCommunicationRates() {
        var air=Boundary.air(22,10,.9,.008,1200);
        var slab=PorousFood.uniform(make("beef",.004,8),Geometry.slab(.004,.001,16),
                Transport.defaults(),MoistureMaterial.muscle()).deform(Deformation.isotropic(.5));
        var lane=new StripAssembly.Lane(slab,StripMechanics.Material.fibrous(0),PanPool.DEFAULT_DRAIN_RATE);
        var body=StripAssembly.start(73,.15,9.81,true,Collections.nCopies(7,List.of(lane)),null,
                new StripAssembly.Environment(0,310,air,false,false));
        var mount=new Mount("p","a",new Packet(body.save()));
        var slow=new Kitchen(1);
        var fast=new Kitchen(49);
        for(var k:List.of(slow,fast)) {
            k.apply(new Plate("p",165,700,900,2.5,22,170,49),mount);
            k.advanceTo(k.hz());
            budget(k);
        }
        assertEquals(slow.plate("p"),fast.plate("p"));
        for(var k:List.of(slow,fast)) {
            k.apply(new Unload("p",air));
            k.advanceTo(2L*k.hz());
            budget(k);
        }
        assertEquals(slow.plate("p"),fast.plate("p"));
    }
}
