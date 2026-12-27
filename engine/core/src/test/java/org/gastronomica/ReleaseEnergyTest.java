package org.gastronomica;

import java.util.*;
import org.junit.jupiter.api.Test;
import static java.lang.StrictMath.*;
import static org.gastronomica.AxialAssembly.*;
import static org.junit.jupiter.api.Assertions.*;

class ReleaseEnergyTest {
    final Law isolated=new Law(.00001,0,0,1,0,0);
    final Piece lower=new Piece(0,0,.005,.01,0,0,0,0);
    final Piece upper=new Piece(0,.010,.015,.01,0,0,0,0);
    final Pocket cell=new Pocket(0,1,0,.001,5e-6,20,145000e-5/(287.05*293.15),0,0);
    @Test void isentropicExpansionObeysPoissonRelationAndClosedEnergyBudget() {
        var a=AxialAssembly.create(isolated,List.of(lower,upper),List.of(cell),List.of(),List.of());
        var start=a.report();
        a.advance(.001,new AxialAssembly.Boundary(false,0,0,512,true));
        double end=1e-5+.001*(a.pieces().getLast().displacementM()-a.pieces().getFirst().displacementM());
        assertTrue(end>1e-5);
        assertEquals(0,a.pockets().getFirst().contactN());
        assertTrue(a.report().peakEndPa()<.001);
        assertEquals(145000*pow(1e-5/end,1006/(1006-287.05)),a.pressurePa(a.pockets().getFirst()),1e-6);
        var r=a.report();
        assertEquals(0,r.bathJ(),1e-12);
        assertEquals(start.gasEnergyJ(),r.gasEnergyJ()+r.energyJ()+r.lossJ()+r.ambientJ()+r.quadratureJ(),1e-10);
    }
    @Test void noGeometricCeilingAndVentingNeedsAPath() {
        var p=new Piece(0,.01,.015,.01,0,.04,0,0);
        var buried=AxialAssembly.create(new Law(.00001,0,0,1,0,5000),List.of(lower,p),List.of(cell),List.of(),List.of());
        var exposed=buried.branch();var bytes=buried.save();
        assertThrows(IllegalArgumentException.class,()->buried.advance(.001,new AxialAssembly.Boundary(false,0,0,512,true)));
        assertArrayEquals(bytes,buried.save());
        buried.advance(.0001,new AxialAssembly.Boundary(true,.1,0,512));
        exposed.advance(.0001,new AxialAssembly.Boundary(true,.03,0,512));
        assertEquals(0,buried.report().transferKg());
        assertTrue(exposed.report().transferKg()>0);
        assertTrue(exposed.pieces().getLast().displacementM()>.03);
    }
    @Test void contactsMustMatchEachStackOnce() {
        assertThrows(IllegalArgumentException.class,()->AxialAssembly.create(isolated,List.of(lower,upper),List.of(),List.of(),List.of()));
        assertThrows(IllegalArgumentException.class,()->AxialAssembly.create(isolated,List.of(lower,upper),List.of(cell,cell),List.of(),List.of()));
    }
}
