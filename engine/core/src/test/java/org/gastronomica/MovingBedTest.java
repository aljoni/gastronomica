package org.gastronomica;

import java.util.Random;
import org.junit.jupiter.api.Test;
import static java.lang.StrictMath.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.gastronomica.Component.*;

class MovingBedTest {
    static final double P=.01,A=P*P*sqrt(3)/2;
    static final Ingredient E=Ingredients.builtIn().get("egg");
    static final MovingBed.Law S=new MovingBed.Law(.106,.20,true,false,.00025,310,22,.02);
    static final MovingBed.Law G=new MovingBed.Law(.106,.20,false,true,0,310,22,.02);
    static MovingBed.Parcel parcel(int i,double x,double z,double t,Ingredient source) {
        var load=new Mixture().add(source,A*.006*1030,t);
        var food=PorousFood.uniform(load,Geometry.slab(.006,A,4),
             new Transport(0,0,.50,true),MoistureMaterial.defaults());
        return new MovingBed.Parcel(i,x,z,food);
    }
    static MovingBed two(double a,double b,MovingBed.Law law){
        return new MovingBed(new MovingBed.Parcel[]{parcel(0,-P/2,0,a,E),parcel(1,P/2,0,b,E)},law,155);
    }
    static MovingBed.Blade at(double x) {return new MovingBed.Blade(x,0,1,0,0,.064,.038);}

    @Test void equalStatesNoSpuriousSideHeatAndSingleCostOfInterface() {
        var b=two(8,8,S);
        for(double[] r:b.links)for(double x:r)assertEquals(0,x,1e-12);
        assertEquals(2*A,b.contact,1e-14);
        assertEquals(2*A+10*.006*P/sqrt(3),b.exposed,1e-14);
        assertEquals(2,b.sizes[0]);
    }
    @Test void fourierPairReversesWithoutCreatingEnergy() {
        var b=two(10,50,S); var r=two(50,10,S);
        double expected=.50*40*.006/sqrt(3);
        for(int i=0;i<4;i++){
            assertEquals(expected/4,b.links[0][i],1e-13);
            assertEquals(-b.links[0][i],b.links[1][i]);
            assertEquals(r.links[1][i],b.links[0][i]);
        }
        for(int j=0;j<40;j++){ b.heat(.05); r.heat(.05); }
        for(int i=0;i<4;i++)assertEquals(b.p[0].layer(i).temperatureC,r.p[1].layer(i).temperatureC,1e-10);
    }
    @Test void raisedHalfHasHalfTheSideAndReducedHeat() {
        var b=two(10,50,S);
        double q=b.links[0][0];
        b.p[0].gap=.003;
        b.interfaces(.1);
        assertEquals(A,b.contact,1e-15);
        assertEquals(q,b.links[0][0],1e-12);
        assertEquals(0,b.links[0][3],1e-12);
        assertEquals(0,b.links[1][0],1e-12);
        assertTrue(b.patches[0].down().convectionWPerM2K()<10);
        assertEquals(310,b.patches[1].down().convectionWPerM2K());
        b.p[0].gap=.01; b.interfaces(.1);
        for(double[] r:b.links)for(double x:r)assertEquals(0,x,1e-12);
    }
    @Test void turnoverChangesWorldBoundaryAndNoStateResets() {
        var b=two(20,20,S);
        b.p[1].flipped=true; b.heat(.1);
        for(int k=0;k<4;k++)assertEquals(b.p[0].layer(k).temperatureC,b.p[1].layer(k).temperatureC,1e-9);
        assertTrue(b.p[1].food.cells[3].temperatureC>20.2);
        assertTrue(b.p[0].food.cells[0].temperatureC>20.2);
    }
    @Test void pureMechanicalPassTearsLinksWithByteExactParcelHistory() {
        var b=two(75,82,S);
        for(int i=0;i<100;i++)b.heat(.1);
        assertTrue(b.p[1].layer(0).denatured>0);
        byte[] a=b.p[0].food.save(), c=b.p[1].food.save();
        for(int j=0;j<180;j++) {
            b.nearby();
            // Sweep the blade edge along the line between the particles.
            b.move(new MovingBed.Blade(-.032,-.015+j*.001,0,1,0,.064,.038),
                   new MovingBed.Blade(-.032,-.014+j*.001,0,1,0,.064,.038),.02);
        }
        b.groups();
        assertEquals(1,b.broken);
        assertTrue(b.p[0].travel>0);
        assertTrue(b.p[0].turns>0);
        assertArrayEquals(a,b.p[0].food.save());
        assertArrayEquals(c,b.p[1].food.save());
        assertEquals(1,b.sizes[0]);
    }
    @Test void commonShallowRideDoesNotFractureThePair(){
        var b=two(75,82,S);
        for(int j=0;j<80;j++) {
            b.nearby();
            b.move(at(-.015+j*.001),at(-.014+j*.001),.02);
        }
        assertTrue(b.p[0].travel>0);
        assertEquals(0,b.broken);
    }
    @Test void gelCreatesLinksOnlyOnHeatingAndDamageIsIrreversible() {
        var b=two(82,82,G);
        assertEquals(0,b.formed);
        for(int i=0;i<800;i++) b.heat(.1);
        assertEquals(1,b.formed);
        b.p[1].x+=P;
        b.heat(.1); b.p[1].x-=P; b.heat(.1);
        assertEquals(1,b.broken);assertEquals(1,b.formed);
        assertEquals(1,b.sizes[1]);
    }
    @Test void ingredientNamesNeverChooseNumerics(){
        var alias=new Ingredient("unnamed",E.fractions(),E.glutenFraction(),E.yeastFraction(),E.emulsifierFraction(),
              E.ph(),E.bufferCapacity(),E.particleSizeM(),E.densityKgM3(),E.umami(),E.fatMeltC(),E.coagulableFraction(),E.denaturationC());
        var a=two(70,70,G);
        var b=new MovingBed(new MovingBed.Parcel[]{parcel(0,-P/2,0,70,alias),parcel(1,P/2,0,70,alias)},G,155);
        for(int j=0;j<80;j++)for(MovingBed v:new MovingBed[]{a,b}){
            v.move(at(-.015+j*.001),at(-.014+j*.001),.02);
            v.heat(.02);
        }
        for(int j=0;j<2;j++){
            assertEquals(a.p[j].x,b.p[j].x);
            assertArrayEquals(a.p[j].food.save(),b.p[j].food.save());
        }
    }
    @Test void contactOnlyAgreesWithPublicPool(){
        var b=two(8,8,S);
        var left=b.p[0].food.copy();
        var right=b.p[1].food.copy();
        var pool=b.pool.advance(.1,22,true,false,java.util.List.of(
                new PanPool.Patch(left, b.patches[0].down(),b.patches[0].up(),0,S.drain()),
                new PanPool.Patch(right,b.patches[1].down(),b.patches[1].up(),0,S.drain())));
        b.heat(.1);
        assertEquals(b.pool.suppliedJ(),pool.suppliedJ(),1e-11);
        assertArrayEquals(left.save(),b.p[0].food.save());
    }
    @Test void seededNonuniformLongRunClosesFoodAndPool(){
        Random rng=new Random(19383);
        var parcels=new MovingBed.Parcel[9];
        for(int i=0;i<9;i++)parcels[i]=parcel(i,(i%3-1)*P,(i/3-1)*P,4+rng.nextDouble()*40,E);
        var b=new MovingBed(parcels,S,175);
        for(int k=0;k<6000;k++){
            double x=-.05+.001*(k%110);
            b.move(at(x),at(x+.001),.02);
            b.heat(.1);
        }
        for(var p:parcels){
            p.food.validate();
            assertTrue(p.mass>0 && p.mass<=p.food.totals.initialKg);
            for(Batch c:p.food.cells){
                assertTrue(c.kg(WATER)>=0 && c.coagulated<=c.denatured);
                assertTrue(c.temperatureC>=0 && c.temperatureC<=175.01);
            }
        }
        assertEquals(0,b.pool.residualKg(),1e-10);assertEquals(0,b.pool.residualJ(),1e-6);
        assertTrue(b.pool.lipidKg()>0);
    }
    @Test void invalidInputsFailClosed(){
        assertThrows(IllegalArgumentException.class,()->new MovingBed.Blade(0,0,1,2,0,.01,.01));
        assertThrows(IllegalArgumentException.class,()->two(10,10,G).heat(Double.NaN));
        assertThrows(IllegalArgumentException.class,()->two(10,10,S).move(at(0),at(.05),.01));
        assertThrows(IllegalArgumentException.class,()->new MovingBed(new MovingBed.Parcel[]{parcel(0,0,0,20,E),
                parcel(1,0,0,20,E)},G,100));
    }
}
