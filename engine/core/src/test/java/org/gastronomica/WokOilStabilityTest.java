package org.gastronomica;

import org.junit.jupiter.api.Test;
import static java.lang.StrictMath.*;
import static org.junit.jupiter.api.Assertions.*;

/** Isothermal transport checks on the actual reference and fine meshes. */
final class WokOilStabilityTest {
    private static final double DT = 1.0 / 60;
    private static final double RHO = 917, CP = 2010, ROOM = 22;
    private static final int[] RINGS = {12, 18};

    private static HeatedShell vessel(int rings, boolean curved) {
        return new HeatedShell(.18, curved ? .095 : 0, .0015, rings,
                               rings == 12 ? 24 : 32, true, ROOM);
    }

    // Build controlled initial fields that a ring deposition cannot produce.
    private static void seed(HeatedShell s, int i, double kg) {
        double heat = CP * ROOM * kg;
        s.oilInKg += kg;
        s.oilInJ += heat;
        s.oil[i] = kg;
        s.depth[i] = kg / (RHO * s.area[i]);
        s.energy[i] += heat;
    }

    private static double bed(HeatedShell s, int i, double pitch) {
        double r = (i / s.ns + .5) * s.dr;
        double x = r * cos((i % s.ns + .5) * s.da);
        return x * sin(pitch) + s.height * (r / s.radius) * (r / s.radius) * cos(pitch);
    }

    private static void inventory(HeatedShell s) {
        double mass = 0, energy = 0;
        for (int i = 0; i < s.n; i++) {
            assertTrue(s.oil[i] >= 0);
            assertEquals(s.oil[i], RHO * s.area[i] * s.depth[i], 1e-16);
            assertEquals(ROOM, s.t[i], 1e-9);
            mass += s.oil[i];
            energy += s.energy[i];
        }
        assertEquals(s.oilInKg, mass, 1e-13);
        assertEquals(s.initialJ + s.oilInJ + s.environmentJ, energy, 1e-8);
    }

    @Test void outerRingPulseCrossesPeriodicSeamWithoutLosingOil() {
        for (int n : RINGS) {
            HeatedShell s = vessel(n, false);
            int i = s.n - s.ns;
            seed(s, i, .012);
            s.step(DT, 0, 0);
            assertTrue(s.oil[i + 1] > 0 && s.oil[i - s.ns] > 0);
            assertEquals(s.oil[i + 1], s.oil[s.n - 1], 1e-15);
            assertEquals(0, s.oil[0]);
            inventory(s);
            for (int k = 1; k < 120; k++) s.step(DT, 0, 0);
            inventory(s);
        }
    }

    @Test void partlyDryLakeAtRestIsStationaryIncludingOnTilt() {
        for (int n : RINGS) for (double pitch : new double[]{0, -.2, .2}) {
            HeatedShell s = vessel(n, true);
            double level = pitch == 0 ? .0045 : .001;
            for (int i = 0; i < s.n; i++) {
                double depth = max(0, (level - bed(s, i, pitch)) / cos(pitch));
                seed(s, i, RHO * s.area[i] * depth);
            }
            assertTrue(s.oilInKg > 0 && s.oilInKg < .020);
            double[] start = s.depth.clone();
            for (int k = 0; k < 120; k++) s.step(DT, 0, pitch);
            assertArrayEquals(start, s.depth, 1e-14);
            inventory(s);
        }
    }

    @Test void alternatingInnerSectorsDampWithoutSwappingHighAndLow() {
        for (int n : RINGS) {
            HeatedShell s = vessel(n, true);
            // No radial head gradient at the centre. Here both angular edges
            // are limiter-bound, moving 1/8 of the difference on each side.
            double base = .0045, amplitude = .0002;
            for (int i = 0; i < s.n; i++) {
                double level = base + (i % 2 == 0 ? amplitude : -amplitude);
                seed(s, i, RHO * s.area[i] * max(0, level - bed(s, i, 0)));
            }
            s.step(DT, 0, 0);
            for (int j = 0; j < s.ns; j++) {
                double expected = base + (j % 2 == 0 ? .5 : -.5) * amplitude;
                assertEquals(expected, bed(s, j, 0) + s.depth[j], 1e-14);
            }
            inventory(s);
        }
    }

    @Test void localHeadBoundsAndSettlingAfterTiltAtBothResolutions() {
        for (int n : RINGS) {
            HeatedShell s = vessel(n, true);
            s.coat(.012);
            double[] head = new double[s.n];
            double lateJump = 0;
            for (int k = 0; k < 720; k++) {
                double pitch = k >= 300 && k < 360 ? .2 : 0;
                double c = cos(pitch);
                // Re-evaluate both endpoints at the same prescribed tilt.
                for (int i = 0; i < s.n; i++) head[i] = bed(s, i, pitch) + c * s.depth[i];
                s.step(DT, 0, pitch);
                double change = 0;
                for (int i = 0; i < s.n; i++) {
                    int j = i % s.ns;
                    double left = head[j == 0 ? i + s.ns - 1 : i - 1];
                    double right = head[j == s.ns - 1 ? i - s.ns + 1 : i + 1];
                    double inner = head[i < s.ns ? i : i - s.ns];
                    double outer = head[i >= s.n - s.ns ? i : i + s.ns];
                    double lo = min(head[i], min(min(left, right), min(inner, outer)));
                    double hi = max(head[i], max(max(left, right), max(inner, outer)));
                    double after = bed(s, i, pitch) + c * s.depth[i];
                    // Four faces each replace at most 1/8 of local head.
                    assertTrue(after >= .5 * (head[i] + lo) - 1e-14);
                    assertTrue(after <= .5 * (head[i] + hi) + 1e-14);
                    change += s.area[i] * (after - head[i]) * (after + head[i]);
                    if (k >= 660) lateJump = max(lateJump, abs(after - head[i]));
                }
                assertTrue(change <= 1e-16, "area-weighted squared head increased");
                inventory(s);
            }
            // The rejected explicit run oscillated by over 1 mm per step
            // here. Check every tile, not just total oil or mean radius.
            assertTrue(lateJump < 1e-5, "late depth jump in metres: " + lateJump);
        }
    }

    @Test void insertionDuringBladePassFailsWithoutChangingTheLoad() {
        WokExperiment w = new WokExperiment(true, true, ROOM);
        w.addOil(12);
        for (int i = 0; i < 36; i++) w.advance(0, "stir");
        assertEquals(ShellLoad.REST, w.pose);
        assertNotNull(w.blade);
        var before = w.snapshot();
        assertThrows(IllegalStateException.class, w::insert);
        assertNull(w.load);
        assertEquals(before.stats(), w.snapshot().stats());
        assertArrayEquals(before.steel(), w.snapshot().steel());
        for (int i = 36; i < 180; i++) w.advance(0, "stir");
        assertNull(w.blade);
        w.insert();
        assertNotNull(w.load);
    }
}
