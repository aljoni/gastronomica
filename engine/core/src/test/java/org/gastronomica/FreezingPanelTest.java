package org.gastronomica;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;
import static org.junit.jupiter.api.Assertions.*;

/** Numerical verification of the research panel. The synthetic materials have no food identity. */
class FreezingPanelTest {
    private static final FreezeCurve CURVE = new FreezeCurve(-2, .4);
    private static final Boundary CLOSED = Boundary.insulated();
    private static final Transport PASSIVE = new Transport(0, 0, .5, false);
    private static final MoistureMaterial IMMOBILE =
            new MoistureMaterial(.1, 0, 0, 0, 8, .02, 0, 0, 50_000, .75, 0, 60, .17);

    private static Ingredient sample(String id, boolean reactive) {
        var composition = reactive ? Map.of(WATER, .7, PROTEIN, .2, GLUCOSE, .01, FAT, .09)
                : Map.of(WATER, .75, PROTEIN, .25);
        return new Ingredient(id, composition, 0, 0, 0, 6, .05, .002, 1000, 0, 35, .9, 60);
    }

    private static PorousFood slab(int rows, double depth, double width, String id, boolean reactive) {
        var grid = Geometry.slab(depth, width * .1, rows);
        var input = new Mixture().add(sample(id, reactive), 1000 * grid.volumeM3(), 10);
        return PorousFood.uniform(input, grid, reactive ? Transport.defaults() : PASSIVE,
                reactive ? MoistureMaterial.muscle() : IMMOBILE)
                .deform(reactive ? Deformation.pinned(.5) : Deformation.fixed());
    }

    private static FreezingPanel sealed(double[][] t, double depth, double span) {
        return new FreezingPanel(slab(t[0].length, depth, span / t.length, "x", false), span, t, CURVE);
    }

    private static double[][] split(int n, int rows, double left, double right) {
        var t = new double[n][rows];
        for (int j = 0; j < n; j++) Arrays.fill(t[j], j < n / 2 ? left : right);
        return t;
    }

    @Test
    void specificEnthalpyAndInverseMatchAnIndependentInventory() {
        Batch b = Batch.from(sample("a", false), 1, 0, 0);
        // At -8: 0.10 kg associated, 0.4875 kg frozen, 0.2625 kg liquid in all.
        // C = 0.25*2030 + 0.4875*2060 + 0.2625*4180 = 2609 J/K.
        // H = -8*2609 - 0.4875*333600 = -183502 J at liquid-zero datum.
        assertEquals(.4875, CURVE.ice(b, .75, -8), 1e-14);
        assertEquals(-183502, CURVE.energy(b, .75, -8), 1e-8);
        assertEquals(-8, CURVE.temperature(b, .75, -183502), 1e-11);
        assertEquals(-2, CURVE.temperature(b, .75, -7285), 1e-11);
        assertEquals(0, CURVE.ice(b, .75, -2));
        assertEquals(0, CURVE.ice(b, .05, -35));
        assertEquals(-35, CURVE.temperature(b, .05, -35 * (.25 * 2030 + .05 * 4180)), 1e-10);
    }

    @Test
    void inverseAndThermodynamicTangentsStayConsistentOnBothSidesOfOnset() {
        Batch b = Batch.from(sample("b", false), 1, 0, 0);
        for (double w : new double[]{.001, .099, .101, .5, .9}) {
            for (double t : new double[]{-40, -18, -2.001, -1.999, -.1, 0, 80}) {
                double h = CURVE.energy(b, w, t);
                assertEquals(t, CURVE.temperature(b, w, h), 2e-12);
                assertTrue(CURVE.dT(b, w, t) > 0);
                double dt = 1e-5, dw = 1e-6;
                double slopeT = (CURVE.energy(b,w,t+dt) - CURVE.energy(b,w,t-dt))/(2*dt);
                double slopeW = (CURVE.energy(b,w+dw,t) - CURVE.energy(b,w-dw,t))/(2*dw);
                assertEquals(slopeT, CURVE.dT(b,w,t), 1e-4);
                assertEquals(slopeW, CURVE.dW(b,w,t), 1e-4);
            }
        }
    }

    @Test
    void knownConstantFluxMeltsIceAndThenHeatsTheLiquid() {
        // Each 1 mm cell has mass 1 kg per m². Two symmetric faces keep both cells uniform.
        // -183502 J/kg → +43710 J/kg = 12°C requires 227212 J/m² at each face.
        var panel = sealed(split(2, 2, -8, -8), .002, .02);
        var flux = new Boundary(0, 0, 0, 0, 0, 0, 22721.2);
        panel.advance(5, 1, flux, flux, false, false, 0, true);
        for (var col : panel.columns) for (var b : col.cells) {
            assertTrue(b.temperatureC > -8 && b.temperatureC < -2);
            assertEquals(-183502 + 113606, b.enthalpy()/b.massKg(), 1e-5);
            assertTrue(b.iceKg > 0 && b.iceKg < .4875 * b.massKg());
        }
        panel.advance(5, 1, flux, flux, false, false, 0, true);
        for (var col : panel.columns) for (var b : col.cells) {
            assertEquals(12, b.temperatureC, 1e-8);
            assertEquals(0, b.iceKg);
        }
        checkLedgers(panel);
    }

    /** Independently close both balances per column, including outlet and link terms. */
    private static void checkLedgers(FreezingPanel panel) {
        double sum = 0;
        for (var col : panel.columns) {
            var a = col.totals;
            double mass = 0, energy = 0;
            for (var b : col.cells) {
                mass += b.massKg();
                energy += b.enthalpy();
                assertTrue(b.iceKg >= 0 && b.iceKg <= b.kg(WATER));
                assertTrue(b.temperatureC >= -40 && b.temperatureC <= 280);
                assertTrue(b.denatured >= b.coagulated && b.coagulated >= 0 && b.denatured <= 1);
            }
            assertEquals(a.initialKg + a.condensed, mass + a.evaporated + a.drip + a.lipid + a.gasKg, 1e-11);
            assertEquals(a.initialJ + a.lowHeat + a.highHeat + a.conversion + a.link + a.edge,
                    energy + a.vaporJ + a.dripJ + a.lipidJ + a.gasJ, 1e-6);
            sum += a.link;
        }
        assertEquals(0, sum, 1e-8);
    }

    @Test
    void lateralEquilibrationFreezesWarmWaterAndThawsColdWaterWithoutExternalHeat() {
        var init = split(2, 3, 40, -8);
        var coupled = sealed(init, .003, .0005);
        var isolated = sealed(init, .003, .0005);
        isolated.advance(180, 1, CLOSED, CLOSED, false, false, 0, false);
        coupled.advance(180, 1, CLOSED, CLOSED, false, false, 0, true);
        double equalH = (.5 * (40 * 3642.5 - 183502));
        assertEquals(40, isolated.columns[0].cells[1].temperatureC);
        assertEquals(-8, isolated.columns[1].cells[1].temperatureC);
        assertTrue(coupled.columns[0].totals.link < 0 && coupled.columns[1].totals.link > 0);
        for (var col : coupled.columns) for (var b : col.cells) {
            assertEquals(equalH, b.enthalpy()/b.massKg(), .001);
            assertTrue(b.iceKg > 0 && b.iceKg < .4875 * b.massKg());
        }
        checkLedgers(coupled);
    }

    // Insulated 2-D conduction with a product of two Neumann eigenfunctions.
    // Compare finite-volume means over the actual cells. Both axes carry nonzero flux.
    private static double modeError(int n) {
        double x = .014, z = .010, seconds = 18, alpha = .5 / (1000 * 3642.5);
        double sinc = sin(PI / (2*n)) / (PI / (2*n));
        double[][] initial = new double[n][n];
        for (int j = 0; j < n; j++) for (int i = 0; i < n; i++)
            initial[j][i] = 20 + 10 * sinc*sinc * cos(PI*(i+.5)/n) * cos(PI*(j+.5)/n);
        var trial = sealed(initial, z, x);
        trial.advance(seconds, .02, CLOSED, CLOSED, false, false, 0, true);
        double decay = exp(-PI*PI * (1/(x*x) + 1/(z*z)) * alpha * seconds);
        double maxError = 0;
        for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) {
            double exact = 20 + (initial[j][i] - 20) * decay;
            maxError = max(maxError, abs(exact - trial.columns[j].cells[i].temperatureC));
        }
        checkLedgers(trial);
        return maxError;
    }

    @Test
    void twoDimensionalDiffusionConvergesToTheNeumannSolution() {
        double coarse = modeError(6), medium = modeError(12), fine = modeError(24);
        System.out.printf(Locale.ROOT, "2D Neumann max error K (6, 12, 24): %.8f %.8f %.8f%n", coarse, medium, fine);
        assertTrue(coarse > 2.5*medium && medium > 2.5*fine && fine < .01);
    }

    @Test
    void seededMixedGridsRemainBoundedAndReproducibleUnderInsulation() {
        var rng = new Random(827301);
        for (int run = 0; run < 12; run++) {
            double[][] field = new double[3 + rng.nextInt(5)][2 + rng.nextInt(5)];
            for (double[] row : field) for (int i=0; i<row.length; i++) row[i] = -40 + rng.nextDouble()*120;
            field[0][0] = -40;
            field[1][0] = 80;
            var panel = sealed(field, .003, .001);
            var repeat = sealed(field, .003, .001);
            for (var trial : new FreezingPanel[]{panel, repeat}) {
                trial.advance(1.37, 1, CLOSED, CLOSED, run%2==0, false, 0, true);
                checkLedgers(trial);
            }
            for (int j = 0; j < field.length; j++) for (int i = 0; i < field[j].length; i++) {
                var b = panel.columns[j].cells[i];
                assertTrue(b.temperatureC <= 80);
                assertEquals(b.enthalpy(), repeat.columns[j].cells[i].enthalpy());
            }
        }
    }

    @Test
    void lateralAndDepthReflectionCommuteWithTurningOnUnequalMovingCells() {
        var slab = slab(8, .005, .002, "matrix", true);
        var a = new FreezingPanel(slab, .008, split(4, 8, 4, -18), CURVE);
        var alias = slab(8, .005, .002, "renamed", true);
        var b = new FreezingPanel(alias, .008, split(4, 8, -18, 4), CURVE);
        var air = Boundary.air(25, 10, .9, .008, 1200);
        for (boolean flip : new boolean[]{false, true}) {
            var down = Boundary.contact(220, 310);
            a.advance(40, .25, down, air, flip, true, .01, true);
            b.advance(40, .25, down, air, !flip, true, .01, true);
            checkLedgers(a);
            checkLedgers(b);
            assertTrue(abs(a.columns[0].grid.lengthM() - a.columns[3].grid.lengthM()) > 1e-8);
            for (int j = 0; j < 4; j++) for (int i = 0; i < 8; i++) {
                var c = a.columns[j].cells[i];
                var d = b.columns[3-j].cells[7-i];
                assertEquals(c.temperatureC, d.temperatureC, 2e-7);
                assertEquals(c.iceKg, d.iceKg, 1e-11);
                assertEquals(c.massKg(), d.massKg(), 1e-11);
                assertEquals(c.denatured, d.denatured, 1e-8);
            }
        }
        assertEquals(10, slab.cells[0].temperatureC);
        assertEquals(0, slab.totals.seconds);
        assertTrue(a.columns[0].totals.lipid > 0 && a.columns[0].totals.evaporated > 0);
    }

    @Test
    void coldFacesKeepTheMassFilmShutAndWarmSurfacesCanLoseHeat() {
        var slab = slab(4, .004, .01, "gel", true);
        var trial = new FreezingPanel(slab, .02, split(2, 4, -18, 40), CURVE);
        var wet = Boundary.air(25, 10, .9, .01, 1200);
        trial.advance(.25, .25, wet, wet, false, true, 0, false);
        var cold = trial.columns[0].totals;
        var warm = trial.columns[1].totals;
        assertEquals(0, cold.evaporated + cold.condensed + cold.drip);
        assertTrue(cold.lowHeat > 0 && cold.highHeat > 0);
        assertTrue(warm.lowHeat < 0 && warm.highHeat < 0);
        assertTrue(warm.evaporated > 0);
        checkLedgers(trial);
    }

    @Test
    void unfrozenUniformPanelMatchesTheOriginalColumn() {
        var ref = slab(8, .005, .002, "gel", true);
        var panel = new FreezingPanel(ref, .008, split(4, 8, 10, 10), CURVE);
        var heat = Boundary.contact(150, 200);
        var air = Boundary.air(25, 10, .9, .008, 1200);
        for (int i = 0; i < 80; i++) ref.advance(.25, heat, air, true, false);
        panel.advance(20, .25, heat, air, false, true, 0, true);
        for (var col : panel.columns) {
            for (int i = 0; i < 8; i++) {
                assertEquals(ref.cells[i].temperatureC, col.cells[i].temperatureC, 1e-7);
                assertEquals(ref.cells[i].massKg(), col.cells[i].massKg(), 1e-11);
                assertEquals(ref.cells[i].denatured, col.cells[i].denatured, 1e-8);
            }
            assertEquals(0, col.totals.link, 1e-9);
        }
        checkLedgers(panel);
    }

    private static FreezingPanel openTrial(double step) {
        var slab = slab(8, .006, .003, "matrix", true);
        var panel = new FreezingPanel(slab, .012, split(4, 8, 4, -18), CURVE);
        var heat = Boundary.contact(220, 310);
        var air = Boundary.air(25, 10, .9, .008, 1200);
        var rest = Boundary.air(22, 8, .9, .006, 1200);
        panel.advance(10, step, heat, air, false, true, .01, true);
        panel.advance(10, step, heat, air, true, true, .01, true);
        panel.advance(5, step, rest, rest, true, true, .01, true);
        checkLedgers(panel);
        assertTrue(panel.columns[3].cells[4].iceKg > 0);
        assertEquals(0, panel.columns[3].cells[7].iceKg);
        return panel;
    }

    @Test
    void halvingTimeStepsInAnOpenTrialReducesTemperatureError() {
        var fine = openTrial(.03125);
        double previous = Double.POSITIVE_INFINITY;
        for (double step : new double[]{.25, .125, .0625}) {
            var trial = openTrial(step);
            double sum = 0, massL1 = 0, iceL1 = 0, initial = 0;
            for (int j = 0; j < 4; j++) {
                initial += trial.columns[j].totals.initialKg;
                for (int i = 0; i < 8; i++) {
                    var c = trial.columns[j].cells[i];
                    var f = fine.columns[j].cells[i];
                    sum += pow(c.temperatureC - f.temperatureC, 2);
                    massL1 += abs(c.massKg() - f.massKg());
                    iceL1 += abs(c.iceKg - f.iceKg);
                }
            }
            double rms = sqrt(sum / 32);
            System.out.printf(Locale.ROOT, "dt %.4f s vs 0.03125 s, RMS K %.6g, mass L1/m0 %.6g, ice L1/m0 %.6g%n",
                    step, rms, massL1/initial, iceL1/initial);
            assertTrue(rms < previous);
            if (step == .0625) assertTrue(rms < .5 && massL1/initial < .005 && iceL1/initial < .005);
            previous = rms;
        }
    }

    @Test
    void invalidPhaseRangesGeometryAndStepsAreRejected() {
        var ref = slab(2, .002, .01, "x", false);
        var t = split(2, 2, 4, -18);
        var trial = new FreezingPanel(ref, .02, t, CURVE);
        for (double c : new double[]{-196, -40.001, 80.1, Double.NaN, Double.POSITIVE_INFINITY})
            assertThrows(IllegalArgumentException.class, () -> sealed(split(2,2,c,4), .002, .02));
        assertThrows(IllegalArgumentException.class, () -> new FreezeCurve(0, .1));
        assertThrows(IllegalArgumentException.class, () -> new FreezeCurve(-2, -1));
        assertThrows(IllegalArgumentException.class, () -> new FreezingPanel(ref, .02, new double[2][3], CURVE));
        assertThrows(IllegalArgumentException.class, () -> new FreezingPanel(ref, .02, new double[1][2], CURVE));
        assertThrows(IllegalArgumentException.class, () -> new FreezingPanel(ref, 0, t, CURVE));
        assertThrows(IllegalArgumentException.class, () -> new FreezingPanel(ref.deform(Deformation.isotropic(.5)), .02, t, CURVE));
        assertThrows(IllegalArgumentException.class, () -> trial.advance(-1, .1, CLOSED, CLOSED, false, false, 0, true));
        assertThrows(IllegalArgumentException.class, () -> trial.advance(1, 0, CLOSED, CLOSED, false, false, 0, true));
        assertThrows(IllegalArgumentException.class, () -> trial.advance(1, 1, CLOSED, CLOSED, false, false, -1, true));
        assertEquals(0, trial.columns[0].totals.seconds);
    }
}
