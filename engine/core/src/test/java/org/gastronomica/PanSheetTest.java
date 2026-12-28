package org.gastronomica;

import java.nio.ByteBuffer;
import java.util.zip.CRC32;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.gastronomica.Component.*;

class PanSheetTest {
    private static final Ingredients I = Ingredients.builtIn();
    private static final PanSheet.Stroke ACROSS = new PanSheet.Stroke(-.07,0,.07,0);
    private static Mixture sample() {
        return new Mixture().add(I.get("egg"),.080,20).advance(6,Environment.insulated(),Action.STIR,.75);
    }

    @Test void preserveInputCompositionVolumeAndThermalHistory() {
        var m = sample();
        var in = m.observe();
        var bytes = m.save();
        var pan = PanSheet.spread(bytes);
        var out = pan.observe();
        assertArrayEquals(bytes,m.save());
        assertEquals(in.unfrozenEnthalpyJ(),out.unfrozenEnthalpyJ(),1e-8);
        assertEquals(in.volumeM3(),out.volumeM3(),1e-14);
        assertEquals(in.seconds(),out.seconds());
        assertEquals(in.texture().dispersed(),out.texture().dispersed(),1e-12);
        for (var c : values()) assertEquals(in.kg(c),out.kg(c),1e-12);
        assertEquals(37,pan.read().parcels().size());
        assertEquals(.017,pan.read().contactM2(),1e-12);
        assertThrows(UnsupportedOperationException.class,()->pan.read().parcels().clear());
        assertThrows(UnsupportedOperationException.class,()->pan.read().parcels().getFirst().cells().clear());
    }

    @Test void branchesExposeRealStrokeAndThermalConsequences() {
        var quiet = PanSheet.spread(sample().save());
        var swept = quiet.branch();
        var miss = quiet.branch();
        quiet.advance(125,false,null);
        miss.advance(125,false,new PanSheet.Stroke(-.015,.098,.015,.098));
        swept.advance(125,false,ACROSS);
        assertEquals(quiet.read(),miss.read());
        var r = swept.read();
        assertTrue(r.maxGapM()>0 && r.bladeEngaged()>0 && r.travelM()>0);
        assertTrue(r.meanContactM2()<quiet.read().meanContactM2());
        assertTrue(r.temperatureC()<quiet.read().temperatureC());
        assertTrue(r.parcels().stream().allMatch(p->p.gap()==0));
        assertEquals(0,swept.account().massErrorKg(),1e-11);
        assertEquals(0,swept.account().energyErrorJ(),1e-5);
    }

    @Test void equalPropertiesSurviveRenamingAndHeating() {
        var a = I.get("egg");
        var b = new Ingredient("alternate",a.fractions(),a.glutenFraction(),a.yeastFraction(),
                a.emulsifierFraction(),a.ph(),a.bufferCapacity(),a.particleSizeM(),a.densityKgM3(),
                a.umami(),a.fatMeltC(),a.coagulableFraction(),a.denaturationC());
        var x = PanSheet.spread(new Mixture().add(a,.080,20).save());
        var y = PanSheet.spread(new Mixture().add(b,.080,20).save());
        for (var s : new PanSheet[]{x,y}) s.advance(155,false,ACROSS);
        assertArrayEquals(x.save(),y.save());
    }

    @Test void checkpointIncludesTornNetworkAndIndependentCooling() {
        var pan = PanSheet.spread(sample().save());
        for (int i=0;i<104;i++) pan.advance(125,false,null);
        pan.advance(125,false,ACROSS);
        assertTrue(pan.read().broken()>0);
        var restored = PanSheet.restore(pan.save());
        var hot = pan.branch();
        for (int i=0;i<5;i++) {
            pan.advance(125,true,null);
            restored.advance(125,true,null);
            hot.advance(125,false,null);
        }
        assertArrayEquals(pan.save(),restored.save());
        assertEquals(pan.read(),restored.read());
        assertTrue(pan.read().temperatureC()<hot.read().temperatureC());
        assertEquals(0,pan.observe().ledger().drainedKg(),1e-12);
    }

    @Test void unsupportedActionsAndAlteredHistoryFailWithoutMutation() {
        var pan = PanSheet.spread(sample().save());
        pan.advance(125,false,ACROSS);
        var before = pan.save();
        assertThrows(IllegalArgumentException.class,()->pan.advance(221,false,null));
        assertThrows(IllegalArgumentException.class,()->pan.advance(125,true,ACROSS));
        assertThrows(IllegalArgumentException.class,()->new PanSheet.Stroke(0,0,0,0));
        assertThrows(IllegalArgumentException.class,()->new PanSheet.Stroke(0,0,.11,0));
        assertThrows(IllegalArgumentException.class,()->new PanSheet.Stroke(0,0,0,Double.NaN));
        for (String name : new String[]{"water","flour"})
            assertThrows(IllegalArgumentException.class,()->PanSheet.spread(new Mixture().add(I.get(name),.080,20).save()));
        assertArrayEquals(before,pan.save());
        byte[] altered = before.clone();
        altered[altered.length-16] ^= 1;
        assertThrows(IllegalArgumentException.class,()->PanSheet.restore(altered));
        var crc = new CRC32();
        crc.update(altered,0,altered.length-4);
        ByteBuffer.wrap(altered).putInt(altered.length-4,(int)crc.getValue());
        assertThrows(IllegalArgumentException.class,()->PanSheet.restore(altered));
        assertArrayEquals(before,pan.save());
    }
}
