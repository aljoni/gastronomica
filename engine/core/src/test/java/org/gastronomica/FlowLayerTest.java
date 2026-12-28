package org.gastronomica;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.gastronomica.Component.*;

class FlowLayerTest {
    private static final FlowLayer.Law BASE=FlowLayer.Law.standard(21);
    private static final PanSheet.Stroke BLADE=new PanSheet.Stroke(-.075,0,.075,0);
    private static byte[] packet(String id,double kg,double t){
        return new Mixture().add(Ingredients.builtIn().get(id),kg,t).save();
    }
    private static FlowLayer pan(){return FlowLayer.spread(packet("egg",.10,20),BASE);}
    private static byte[] input(String name){
        var i=new Ingredient(name,Map.of(WATER,.426,FAT,.537,PROTEIN,.016,LACTOSE,.017,MINERALS,.004),
            0,0,.004,6.7,.02,3e-6,940,0,30,.2,75);
        return new Mixture().add(i,.020,6).save();
    }
    private static FlowLayer pour(FlowLayer p){return p.withEmulsion(input("test"),-.028,0,.043);}
    @Test void localAdditionConservesBothSources(){
        var p=pan().evolved(120,10,null);var q=pour(p);
        assertFalse(p.hasEmulsion());assertEquals(.02,q.read().emulsionKg(),1e-14);
        assertEquals(p.read().kg()+.020,q.read().kg(),1e-14);
        var f=q.read().cells().stream().filter(c->c.emulsion()>0).toList();
        assertTrue(f.stream().allMatch(c->Math.abs(c.emulsionC()-6)<1e-10&&c.x()<.016));
        assertTrue(f.stream().anyMatch(c->c.matrixC()>20));
        assertEquals(.020* .537,q.observe().kg(FAT)-p.observe().kg(FAT),1e-14);
        double v=q.read().cells().stream().mapToDouble(c->c.depth()*q.read().dx()*q.read().dx()).sum();
        assertEquals(p.observe().volumeM3()+.020/940,v,1e-15);
        q.account().verify();
    }
    @Test void conservativeSpreadingAndReflection(){
        var p=FlowLayer.spread(packet("egg",.10,20),new FlowLayer.Law(21,25,2,1,0,0,0,0));
        var q=p.evolved(10,10,null).read();
        assertEquals(.1,q.kg(),1e-13);assertEquals(20,q.meanC(),1e-10);
        assertTrue(q.contactM2()>p.read().contactM2());
        for(var c:q.cells()){
            var r=q.cells().get(440-c.id());assertEquals(c.depth(),r.depth(),1e-13);
            assertTrue(c.depth()>=0&&c.massKg()>=0);
        }
    }
    @Test void compositionAndEnergySurviveToolAndEvaporation(){
        var p=pour(pan().evolved(145,50,null));var q=p.evolved(145,1,BLADE).evolved(145,30,null);
        var b=q.budget();q.account().verify();
        assertTrue(b.toMatrixJ()<0&&b.dispersedWaterLossKg()>0&&b.matrixWaterLossKg()>0);
        for(var c:Component.values())if(c!=WATER)assertEquals(p.observe().kg(c),q.observe().kg(c),1e-13);
        assertEquals(.12,q.read().kg()+b.matrixWaterLossKg()+b.dispersedWaterLossKg(),1e-12);
        assertEquals(q.observe().temperatureC(),q.read().meanC(),1e-10);
        assertTrue(q.read().setting()>p.read().setting());
    }
    @Test void labelDoesNotChangeMotionOrReaction(){
        var a=pan().withEmulsion(input("dairy"),0,0,.043).evolved(120,1,BLADE);
        var b=pan().withEmulsion(input("plant"),0,0,.043).evolved(120,1,BLADE);
        assertEquals(a.read(),b.read());assertEquals(a.account(),b.account());assertEquals(a.budget(),b.budget());
    }
    @Test void toolChangesLocalStateAndZeroGripLimit(){
        var p=pour(pan());
        var a=p.evolved(100,1,BLADE);var b=p.evolved(100,1,null);
        assertTrue(a.read().touched()>0&&a.budget().travelKgM()>b.budget().travelKgM());
        var zero=pour(FlowLayer.spread(packet("egg",.1,20),new FlowLayer.Law(21,25,2,2,300,300,2e-8,0)));
        assertEquals(zero.evolved(100,1,null).read().meanC(),zero.evolved(100,1,BLADE).read().meanC(),1e-12);
    }
    @Test void restartAndIntegrity(){
        var a=pour(pan()).evolved(100,1,BLADE);
        var data=a.save();var b=FlowLayer.restore(data);
        assertArrayEquals(a.evolved(145,8,null).save(),b.evolved(145,3,null).evolved(145,5,null).save());
        data[88]^=1;assertThrows(IllegalArgumentException.class,()->FlowLayer.restore(data));
    }
    @Test void refusalPreservesState(){
        var a=pour(pan());var before=a.save();
        assertThrows(IllegalArgumentException.class,()->a.evolved(220,1,null));
        assertThrows(IllegalArgumentException.class,()->a.evolved(100,10,BLADE));
        assertThrows(IllegalStateException.class,()->pour(a));
        for(String id:new String[]{"chicken","beef","butter","water","oil","flour"})
            assertThrows(IllegalArgumentException.class,()->FlowLayer.spread(packet(id,.1,30),BASE),id);
        assertArrayEquals(before,a.save());
    }
}
