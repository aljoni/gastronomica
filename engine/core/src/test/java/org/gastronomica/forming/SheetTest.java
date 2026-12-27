package org.gastronomica.forming;
import static org.junit.jupiter.api.Assertions.*;
import org.gastronomica.*;
import org.junit.jupiter.api.Test;

class SheetTest {
    private Mixture batch() {
        var s=Ingredients.builtIn();
        return new Mixture(new Parameters(1,0,1,.06)).add(s.get("flour"),.3,22).add(s.get("egg"),.15,12)
            .advance(300,Environment.insulated(),Action.KNEAD,.7);
    }
    @Test void twoStepsMatchAnalyticResponseAndHold() {
        var a=new Sheet(batch(),.20,.005,1.5);
        var b=a.press(.002,3);
        var c=a.press(StrictMath.sqrt(.002*.005),1.5).press(.002,1.5);
        assertEquals(StrictMath.log(2.5)*.75/(2*StrictMath.log(2)),b.normalizedStress(),1e-14);
        assertEquals(b.normalizedStress(),c.normalizedStress(),1e-14);
        assertEquals(b.normalizedStress()*.5,b.press(.002,1.5).normalizedStress(),1e-14);
        assertEquals(a.lengthM()*2.5,b.lengthM(),1e-13);
        assertEquals(0,a.logStrain());
    }
    @Test void cutCarriesEveryPoolAndTheRelaxationHistory() {
        var m=batch();
        var a=new Sheet(m,.2,.008,3).press(.001,4);
        m.drain(.01);
        var c=a.cut(.3);
        assertEquals(.30,c.piece().lengthM(),1e-14);
        assertEquals(a.lengthM(),c.piece().lengthM()+c.remainder().lengthM(),1e-14);
        var x=c.piece().food();
        var y=c.remainder().food();
        for(Component p:Component.values()) assertEquals(a.food().kg(p),x.kg(p)+y.kg(p),1e-14);
        assertEquals(.45,x.massKg()+y.massKg(),1e-13);
        assertEquals(a.food().texture().gluten(),x.texture().gluten());
        assertEquals(a.food().temperatureC(),y.temperatureC());
        assertEquals(a.normalizedStress(),c.piece().normalizedStress());
        assertEquals(a.food().heatCapacityJPerK()*a.food().temperatureC(),
            x.heatCapacityJPerK()*x.temperatureC()+y.heatCapacityJPerK()*y.temperatureC(),1e-9);
    }
    @Test void rejectsImpossibleGeometryBeforeMutatingSource() {
        var a=new Sheet(batch(),.2,.003,3);
        var data=a.material().save();
        assertThrows(IllegalArgumentException.class,()->a.press(.006,1));
        assertThrows(IllegalArgumentException.class,()->a.press(.001,Double.NaN));
        assertThrows(IllegalArgumentException.class,()->a.cut(a.lengthM()));
        assertThrows(IllegalArgumentException.class,()->a.cut(-.01));
        assertThrows(IllegalArgumentException.class,()->new Sheet(batch(),.2,0,3));
        assertArrayEquals(data,a.material().save());
    }
}
