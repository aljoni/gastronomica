package org.gastronomica;

import java.io.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.gastronomica.StripMechanics.*;
import static org.gastronomica.Component.*;
import static org.junit.jupiter.api.Assertions.*;

class StripMechanicsTest {
    private static final double G = 9.81;
    private static final Material PASSIVE = Material.isotropic(100000);
    private static final Material ACTIVE = new Material(100000,100000,0,.02,0,0);

    /** Equal composition in all layers. Change only the assigned constitutive law. */
    private static PorousFood matrix(String key, int cells) {
        var i = new Ingredient(key, Map.of(WATER,.74, PROTEIN,.24, MINERALS,.02), 0,0,0,
                7,.04,.001,1000,0,0,1,65);
        var slab = PorousFood.uniform(new Mixture().add(i,.012,85),
                Geometry.slab(.004,.003,cells), Transport.defaults(), MoistureMaterial.defaults());
        return slab.advance(600, Boundary.insulated(), Boundary.insulated());
    }

    @Test void twoEqualLayersRecoverFreeBimetalSolutionAndIgnoreFoodName() {
        for (int cells : new int[]{2,8,40}) {
            var a = matrix("test_matrix_a",cells);
            var b = matrix("egg",cells);
            byte[] before = a.save();
            double length = .1;
            Assignment laws = (lane,k) -> k<cells/2 ? PASSIVE : ACTIVE;
            Section s = laminate(length,List.of(a),laws);
            assertEquals(s,laminate(length,List.of(b),laws));
            assertArrayEquals(before,a.save());
            assertEquals(-.01,s.strain(),1e-10);
            // Equal moduli and half-thickness layers, k = 3*DeltaStrain/(2*h).
            assertEquals(1.5*.02/.004,s.naturalPerM(),1e-7);
            double arc = length*.99;
            assertEquals(100000*(.003/arc)*Math.pow(.004,3)/12,s.rigidityNm2(),1e-13);
            var turned = solve(length,List.of(s),true,0,32,0);
            var unturned = solve(length,List.of(s),false,0,32,0);
            assertEquals(s.naturalPerM()*arc*arc/8,turned.stations().getFirst().liftM(),1e-10);
            assertEquals(turned.stations().getFirst().liftM(),unturned.nodes().getFirst().liftM(),1e-10);
            assertEquals(turned.spanM(),unturned.spanM(),1e-14);
            assertEquals(-s.naturalPerM(),turned.stations().getFirst().curvaturePerM(),1e-9);
            assertFalse(turned.limited());
        }
    }

    @Test void symmetricThroughDepthOrParallelLanesShortenWithoutCurl() {
        var a = matrix("test_matrix",8);
        List<Section> checks = List.of(
                laminate(.1,List.of(a),(lane,k) -> k<2 || k>=6 ? ACTIVE : PASSIVE),
                section(.1,List.of(a,a),List.of(PASSIVE,ACTIVE)),
                section(.1,List.of(a),List.of(ACTIVE)));
        for (Section s : checks) {
            assertEquals(0,s.naturalPerM(),1e-10);
            Shape x = solve(.1,List.of(s),false,G);
            assertTrue(x.lengthM()<.1);
            assertEquals(x.lengthM(),x.spanM(),1e-14);
            assertEquals(1,x.stations().getFirst().contact());
            assertEquals(s.massKg()*G,x.stations().getFirst().reactionN(),1e-11);
        }
    }

    @Test void centredLoadedArchConvergesQuadraticallyToSimplySupportedSolution() {
        double length = .1, kappa = -8, ei = .001, total = .01;
        var input = new Section(0,kappa,ei,.004,.006,total);
        double analytical = -kappa*length*length/8 - 5*G*total*Math.pow(length,3)/(384*ei);
        double previous = Double.POSITIVE_INFINITY;
        for (int n : new int[]{8,16,32,64,128}) {
            Shape shape = solve(length,List.of(input),false,G,n,0);
            Station c = shape.stations().getFirst();
            double error = Math.abs(c.liftM()-analytical);
            assertTrue(error < previous*.26);
            assertEquals(0,shape.points().getFirst().liftM());
            assertEquals(0,shape.points().getLast().liftM());
            assertEquals(total*G,c.reactionN(),1e-8);
            assertEquals(0,c.contact(),1e-12);
            previous = error;
        }
        assertTrue(previous<7e-8);
    }

    @Test void unilateralSupportDetachesTheEndsAndAStifferStripLiftsFurther() {
        double length = .15, kappa = 15, ei = 3e-5, mass = .036;
        Section a = new Section(0,kappa,ei,.004,.009,mass);
        // y'''' = -q/EI on each free end. Detachment at distance b has y=y'=y''=0.
        double b = Math.sqrt(2*ei*kappa*length/(mass*G));
        Shape s = solve(length,List.of(a),false,G,128,0);
        assertEquals(1-2*b/length,s.stations().getFirst().contact(),2./128);
        assertEquals(kappa*b*b/4,s.points().getFirst().liftM(),1e-6);
        assertEquals(0,s.stations().getFirst().liftM());
        Section stiff = new Section(0,kappa,2*ei,.004,.009,mass);
        var lifted = solve(length,List.of(stiff),false,G,128,0);
        assertTrue(lifted.points().getFirst().liftM() > s.points().getFirst().liftM());
        assertTrue(lifted.stations().getFirst().contact() < s.stations().getFirst().contact());
        assertEquals(s.points(),solve(length,List.of(a),false,G,128,.001).points());
        assertTrue(solve(length,List.of(a),false,G,128,.001).stations().getFirst().contact() >
                s.stations().getFirst().contact());
    }

    @Test void thicknessChangeAndTurningAlterSupportedShape() {
        var thin = new Section(0,20,3e-5,.004,.009,.036);
        // Double h, same E, width, density and differential strain.
        var thick = new Section(0,10,24e-5,.008,.009,.072);
        var a = solve(.15,List.of(thin),false,G,64,0);
        var b = solve(.15,List.of(thin),true,G,64,0);
        var c = solve(.15,List.of(thick),false,G,64,0);
        assertTrue(a.points().getFirst().liftM()>0);
        assertEquals(0,b.points().getFirst().liftM());
        assertNotEquals(a.stations().getFirst().contact(),b.stations().getFirst().contact());
        assertTrue(c.stations().getFirst().contact()<a.stations().getFirst().contact());
    }

    @Test void mechanicalClosureSeparatesFibreOrientationWaterAndActivation() {
        var along = Material.fibrous(0);
        var across = Material.fibrous(Math.PI/2);
        assertEquals(0,along.freeStrain(1,90,0));
        assertTrue(across.freeStrain(1,60,1)<along.freeStrain(1,60,1));
        assertTrue(along.freeStrain(1,90,1)<across.freeStrain(1,90,1));
        assertTrue(along.freeStrain(.8,80,1)<along.freeStrain(1,80,1));
        assertEquals(-.1, PASSIVE.freeStrain(.729,85,0),1e-14);
        // Independent expression in tools/beam/predict.py for the held-out limit.
        for (int temperature=40; temperature<=100; temperature++) for (int loss=0; loss<=60; loss++) {
            double t = Math.max(0,Math.min(1,(temperature-60)/25.));
            double factor = Math.pow(1-.005*loss,1./3)*(1-.15*t*t*(3-2*t));
            assertEquals(factor,1+along.freeStrain(1-.005*loss,temperature,1),1e-13);
        }
    }

    @Test void crystalSupportCanSoftenWithoutLosingFat() {
        var lipid = Ingredients.builtIn().get("butter");
        double[] rigidity = new double[2];
        for(int i=0;i<2;i++) {
            var f = PorousFood.uniform(new Mixture().add(lipid,.01,4+46*i), Geometry.slab(.004,.003,8),
                    Transport.defaults(), MoistureMaterial.defaults());
            var s = section(.1,List.of(f),List.of(Material.soft()));
            assertEquals(.01,s.massKg(),1e-14);
            rigidity[i] = s.rigidityNm2();
        }
        assertTrue(rigidity[0]>rigidity[1]);
    }

    @Test void randomAdmissibleSectionsHaveBalancedForcesAndConserveLengthAndArea() {
        Random random = new Random(73);
        int limited = 0;
        for (int r=0; r<250; r++) {
            int n = 1+random.nextInt(25);
            var input = new ArrayList<Section>();
            double g = r%10==0 ? 0 : G;
            double length = .05+.20*random.nextDouble();
            double total = 0;
            for (int j=0; j<n; j++) {
                double mass = (.01+.04*random.nextDouble())/n;
                total += mass;
                input.add(new Section(-.3*random.nextDouble(),200*random.nextDouble()-100,
                        Math.pow(10,-5.9+2.7*random.nextDouble()),.004,.009/n,mass));
            }
            var result = solve(length,input,false,g);
            if (result.limited()) limited++;
            double arc = 0;
            double forces = 0;
            for (int k=0; k<n; k++) {
                var s = result.stations().get(k);
                assertTrue(s.contact()>=0 && s.contact()<=1 && s.gapM()>=0 && s.reactionN()>=0);
                assertEquals(input.get(k).areaM2(),s.lengthM()*s.widthM(),1e-16);
                forces += s.reactionN();
            }
            for(int i=1; i<result.points().size(); i++) {
                var l = result.points().get(i-1);
                var p = result.points().get(i);
                assertTrue(l.liftM()>=0 && p.liftM()>=0 && p.xM()>l.xM());
                arc += Math.hypot(p.xM()-l.xM(),p.liftM()-l.liftM());
            }
            assertEquals(total*g,forces,1e-8);
            assertEquals(result.lengthM(),arc,1e-13);
        }
        assertTrue(limited>0 && limited<250);
    }

    @Test void materialRoundTripAndInvalidInputs() throws IOException {
        var saved = new ByteArrayOutputStream();
        Material material = Material.fibrous(.7);
        material.write(new DataOutputStream(saved));
        assertEquals(material,Material.read(new DataInputStream(new ByteArrayInputStream(saved.toByteArray()))));
        assertThrows(IllegalArgumentException.class, () -> Material.fibrous(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> solve(.1,List.of(),false,G));
        assertThrows(IllegalArgumentException.class, () -> new Section(-1,1,0,.1,.01,.1));
        assertThrows(IllegalArgumentException.class, () -> section(.1,List.of(),List.of()));
    }
}
