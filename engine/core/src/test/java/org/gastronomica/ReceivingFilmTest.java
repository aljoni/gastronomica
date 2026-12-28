package org.gastronomica;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.gastronomica.ReceivingFilm.*;
import org.gastronomica.oil.OilTransfer.Oil;

class ReceivingFilmTest {
    private static final Liquid FLUID=new Liquid(900,2010,0,100,.02,.02);
    private static final Plate FREE=new Plate(12000,0,0,0,0);
    private static ReceivingFilm pan(){
        return new ReceivingFilm(4,3,.02,3,FLUID,FREE,.0005,60,80);
    }
    @Test void equilibriumAndDimensionalReduction(){
        var s=pan();
        var start=s.ledger();
        s.advance(50,.5);
        assertEquals(start,s.ledger());
        // Frame-independent edge result compared to the inherited channel.
        for(int y=0;y<3;y++)s.add(s.index(1,y),1,.00018,.00018*2010*80);
        var row=new GravityCurrent(new Oil(900,.02),.02,.02,2010,80,0)
            .initial(new double[]{.0005,.001,.0005,.0005},new double[]{60,70,60,60}).advance(.1,50);
        s.advance(5,.1);
        assertEquals(row.dissipationJ()*3,s.ledger().viscousLossJ(),1e-16);
        for(int y=0;y<3;y++)for(int x=0;x<4;x++){
            int i=s.index(x,y);
            assertEquals(row.depthM(x),s.depthM(i),1e-16);
            assertEquals(row.temperatureC(x),s.temperatureC(i),1e-11);
        }
    }
    @Test void thermalPairAndLateralExchange(){
        var f=new ReceivingFilm(2,1,.02,1,FLUID,new Plate(12000,.06,20,0,0),.0005,60,80);
        var start=f.ledger();
        f.advance(1,1);
        assertEquals(60+20*20/(900*.0005*2010),f.temperatureC(0),1e-11);
        assertEquals(80-20*20./12000,f.plateC(0),1e-11);
        f.add(0,0,.00018,.00018*2010*45);
        f.advance(50,.5);
        assertTrue(f.plateC(0)<f.plateC(1));
        var end=f.ledger();
        assertEquals(start.filmJ()+end.inputJ()+end.plateToFilmJ(),end.filmJ(),1e-9);
        assertEquals(start.plateJ()-end.plateToFilmJ(),end.plateJ(),1e-9);
    }
    @Test void mixedLiftHasAnAccountAndFailedDrawsPreserveState(){
        var s=pan();
        var r=pan();
        s.add(2,2,.00036,.00036*2010*83);
        s.advance(1,.01);
        assertTrue(s.sourceKg(6,2)>0);
        var a=s.ledger();var b=r.ledger();
        for(double fraction:new double[]{0,1,Double.NaN,Double.MIN_VALUE}){
            assertThrows(IllegalArgumentException.class,()->s.moveTo(2,r,5,fraction,.08));
        }
        assertEquals(a,s.ledger());assertEquals(b,r.ledger());
        assertThrows(IllegalArgumentException.class,()->s.moveTo(2,s,5,.4,.08));
        double share=s.sourceKg(2,2);
        double lift=s.moveTo(2,r,5,.4,.08);
        assertEquals(share,r.sourceKg(5,2)+s.sourceKg(2,2),1e-16);
        assertEquals(.4*share,r.sourceKg(5,2),1e-16);
        var c=s.ledger();var d=r.ledger();
        assertEquals(a.kg()+b.kg(),c.kg()+d.kg(),1e-15);
        assertEquals(a.filmJ()+b.filmJ(),c.filmJ()+d.filmJ(),1e-12);
        assertEquals(lift,c.potentialJ()+d.potentialJ()-a.potentialJ()-b.potentialJ()+9.80665*.08*d.inputKg(),1e-17);
    }
    @Test void boundsAndTinyDepth(){
        var s=new ReceivingFilm(2,2,.02,2,FLUID,FREE,.0001,60,80);
        s.moveTo(0,pan2(),0,.9998,0);
        assertEquals(2e-8,s.depthM(0),1e-19);
        s.advance(5,.05);
        assertTrue(s.depthM(0)>2e-8);
        var old=s.ledger();
        assertThrows(IllegalArgumentException.class,()->s.add(0,1,.001,202));
        assertThrows(IllegalArgumentException.class,()->s.advance(1,1e-10));
        assertThrows(IllegalArgumentException.class,()->s.moveTo(0,pan(),0,.1,.0));
        assertEquals(old,s.ledger());
        assertThrows(IllegalArgumentException.class,()->new ReceivingFilm(2,2,.02,2,FLUID,FREE,0,60,80));
    }
    private static ReceivingFilm pan2(){
        return new ReceivingFilm(2,2,.02,2,FLUID,FREE,.0001,60,80);
    }
    @Test void interpolationAndTagResolution(){
        var law=new Liquid(900,2010,50,90,.04,.01);
        assertEquals(.02,law.viscosity(70),1e-15);
        assertThrows(IllegalArgumentException.class,()->law.viscosity(91));
        var a=pan();
        var b=new ReceivingFilm(4,3,.02,1,FLUID,FREE,.0005,60,80);
        for(int i=0;i<12;i++){
            a.add(i,i%3,.00003*(i+1),.00003*(i+1)*2010*82);
            b.add(i,0,.00003*(i+1),.00003*(i+1)*2010*82);
        }
        a.advance(18,.1);b.advance(18,.1);
        assertEquals(a.ledger(),b.ledger());
        for(int i=0;i<12;i++)assertEquals(a.sourceKg(i,0)+a.sourceKg(i,1)+a.sourceKg(i,2),b.sourceKg(i,0),1e-17);
    }
}
