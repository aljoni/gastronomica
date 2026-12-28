package org.gastronomica;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.gastronomica.Component.*;

class SeparateFilmTest {
    private static byte[] packet(String id,double g,double temp){
        return new Mixture().add(Ingredients.builtIn().get(id),g/1000,temp).save();
    }
    @Test void cylinderAndConicalSegment(){
        double pi=Math.PI;
        var s=new LevelSurface(new double[]{.1,.1,.2},new double[]{0,.1,.2});
        var f=s.fill(.0005*pi);
        assertEquals(.05,f.depthM(),1e-15);
        assertEquals(.01*pi,f.wallM2(),1e-15);
        assertEquals(.01*pi,f.freeM2(),1e-15);
        assertEquals(.001*pi+pi*.1*(.01+.02+.04)/3,s.capacityM3(),1e-16);
        for(int i=0;i<=200;i++)assertEquals(i*.001,s.fill(s.at(i*.001).volumeM3()).depthM(),1e-15);
        assertThrows(IllegalArgumentException.class,()->s.fill(.1));
        assertThrows(IllegalArgumentException.class,()->s.fill(Double.NaN));
        assertThrows(IllegalArgumentException.class,()->new LevelSurface(new double[]{.1,.2},new double[]{0,0}));
    }
    @Test void thermalPathDoesNotBlend(){
        var m=packet("egg",100,20);
        var dry=PanSheet.spread(m);
        var wet=PanSheet.overLiquid(m,packet("oil",10,20));
        assertEquals(wet.read(),dry.read());
        assertEquals(.11,wet.account().storedKg(),1e-12);
        var initial=wet.observe();
        assertEquals(.010,wet.medium().massKg(),1e-14);
        for(int i=0;i<20;i++){
            var tool=i==12?new PanSheet.Stroke(-.075,0,.075,0):null;
            dry.advance(120,false,tool);
            wet.advance(120,false,tool);
            wet.account().verify();
        }
        assertTrue(wet.medium().toFoodJ()>0);
        assertTrue(Math.abs(wet.read().temperatureC()-dry.read().temperatureC())>.1);
        assertEquals(initial.kg(FAT),wet.observe().kg(FAT),1e-12);
        assertEquals(.010,wet.medium().massKg(),1e-14);
        assertEquals(.11,wet.account().storedKg()+wet.account().exportedKg(),1e-12);
        var resumed=PanSheet.restore(wet.save());
        var other=wet.branch();
        other.advance(200,false,null);
        resumed.advance(200,false,null);
        assertArrayEquals(other.save(),resumed.save());
        assertEquals(20,wet.read().seconds());
    }
    @Test void rejectUnresolvedTransport(){
        var m=packet("egg",70,20);
        for (String id:new String[]{"butter","milk","water","egg"})
            assertThrows(IllegalArgumentException.class,()->PanSheet.overLiquid(m,packet(id,10,20)));
        var p=PanSheet.overLiquid(m,packet("oil",5,75));
        var before=p.save();
        assertThrows(IllegalArgumentException.class,()->p.advance(20,true,null));
        assertThrows(IllegalStateException.class,p::currentOnly);
        assertThrows(IllegalArgumentException.class,()->PanSheet.restoreCurrent(before));
        assertArrayEquals(before,p.save());
        p.advance(20,false,null);
        assertTrue(p.medium().temperatureC()<75);
        assertTrue(p.read().temperatureC()>20);
    }
}
