package org.gastronomica;

import java.util.List;
import org.gastronomica.DrainageGrid.*;
import org.gastronomica.LipidHeating.Knot;
import org.gastronomica.oil.OilTransfer.Oil;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OilReceiptTest {
    private static Run rig() {
        var curve = new LipidHeating(Ingredients.builtIn().get("butter"),"liquid-test",
                List.of(new Knot(40,0,0),new Knot(90,0,0)));
        Zone[] zones = {new Zone("near",curve,.23,1e-12), new Zone("far",curve,.23,1e-12)};
        return new DrainageGrid(new Grid(1,1,2,.01,.005), zones,40,1,0,
                new Vessel(90,0,0,0,20),new Oil(900,.02),.25).begin();
    }

    @Test void separateHeatSourcesAndRejectReuse() {
        var run=rig();
        assertThrows(IllegalStateException.class,()->OilReceipt.capture(run));
        run.advance(new Exposure(40,.02,.01),120);
        var frozen=run.account();
        assertTrue(frozen.waterOutKg()>0 && frozen.waterJ()>0);
        var ledger=OilReceipt.capture(run);
        var original=ledger.remaining();
        assertEquals(frozen.oilOutKg(), original.massKg(),1e-16);
        assertEquals(frozen.oilJ(), original.mixedJ(),1e-12);
        assertEquals(40*Component.FAT.cp()*original.massKg(), original.entryJ(),1e-12);
        assertTrue(original.temperatureC()>40 && original.temperatureC()<90);
        var a=ledger.withdraw(.25);
        var b=ledger.withdraw(1);
        assertEquals(original.temperatureC(),a.temperatureC(),1e-12);
        assertEquals(original.temperatureC(),b.temperatureC(),1e-12);
        for (var s:original.sources()) {
            var first=a.sources().get(s.source());
            var second=b.sources().get(s.source());
            assertEquals(s.origin(),first.origin());
            assertEquals(s.kg(),first.kg()+second.kg(),1e-18);
            assertEquals(s.entryJ(),first.entryJ()+second.entryJ(),1e-13);
            assertEquals(s.mixedJ(),first.mixedJ()+second.mixedJ(),1e-13);
        }
        assertEquals(0,ledger.remaining().massKg());
        assertThrows(IllegalStateException.class,()->ledger.remaining().temperatureC());
        assertThrows(IllegalStateException.class,()->ledger.withdraw(1));
        assertEquals(frozen,run.account());
    }

    @Test void rejectedDrawDoesNotChangeReceipt() {
        var run=rig();
        run.advance(new Exposure(40,.02,0),10);
        var ledger=OilReceipt.capture(run);
        var start=ledger.remaining();
        for (var f:new double[]{Double.NaN,-1,0,1.01})
            assertThrows(IllegalArgumentException.class,()->ledger.withdraw(f));
        assertThrows(ArithmeticException.class,()->ledger.withdraw(Double.MIN_VALUE));
        assertSame(start,ledger.remaining());
        assertThrows(UnsupportedOperationException.class,()->start.sources().clear());
    }
}
