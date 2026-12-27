package org.gastronomica.oil;

import org.gastronomica.Component;
import org.gastronomica.Geometry;
import org.gastronomica.MoistureProfile;
import org.gastronomica.Observation;
import org.gastronomica.Transport;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.gastronomica.oil.OilTransfer.*;
import static org.junit.jupiter.api.Assertions.*;

/** Synthetic hydraulic reference cases in SI. No egg-specific calibration. */
class OilTransferTest {
    private static final Oil OIL = new Oil(800, .02);
    private static final Meniscus WET = new Meniscus(10e-6, .02, 0);
    private static final Defender GAS = Defender.vented();
    private static final double AREA = .01, PHI = .25, LENGTH = .003;
    // Parallel cylindrical capillaries, permeability based on gross area.
    private static final double K = PHI * 10e-6 * 10e-6 / 8;
    private static final Layer UNIFORM = new Layer(LENGTH, PHI, K);

    private static Patch patch(Meniscus throat, Defender resident, double kg, Layer... layers) {
        return new Patch(OIL, AREA, List.of(layers), throat, resident, kg, 165000, 295000);
    }

    private static void checkBalance(Patch p, State s) {
        assertTrue(s.panKg() >= 0 && s.surfaceKg() >= 0 && s.absorbedKg() >= 0);
        assertTrue(s.remainingWaterKg() >= 0 && s.waterOutKg() >= 0);
        assertEquals(p.initialOilKg(), s.panKg() + s.surfaceKg() + s.absorbedKg(), 1e-15);
        assertEquals(p.resident().movableKg(), s.remainingWaterKg() + s.waterOutKg(), 1e-15);
        assertEquals(0, s.residualKg(), 1e-15);
        assertEquals(0, s.residualJ(), 1e-10);
    }

    @Test void ventedBundleObeysLucasWashburnUntilFull() {
        Patch p = patch(WET, GAS, .01, UNIFORM);
        assertEquals(4000, WET.suctionPa(), 1e-12);
        for (double t : new double[]{0, .001, .2, .8, 1.8, 60}) {
            State s = p.start().advance(t, 0);
            double x = Math.min(LENGTH, Math.sqrt(.02 * 10e-6 * t / (2 * .02)));
            assertEquals(x, s.frontM(), 1e-15);
            assertEquals(AREA * PHI * x * 800, s.absorbedKg(), 1e-15);
            assertEquals(0, s.waterOutKg());
            assertEquals(0, s.surfaceKg());
            checkBalance(p, s);
        }
    }

    @Test void equalViscositiesGiveLinearDarcyFlowAndDisplaceEqualVolumes() {
        Patch p = patch(WET, new Defender(1000, .02, .01), .01, UNIFORM);
        for (double t : new double[]{.01, .1, 1.2, 3.6, 10}) {
            State s = p.start().advance(t, 0);
            double movedM3 = Math.min(AREA * LENGTH * PHI, AREA * K * 4000 * t / (.02 * LENGTH));
            assertEquals(movedM3 * 800, s.absorbedKg(), 1e-15);
            assertEquals(movedM3 * 1000, s.waterOutKg(), 1e-15);
            assertEquals(movedM3 / (AREA * PHI), s.frontM(), 1e-15);
            checkBalance(p, s);
        }
    }

    @Test void layeredSeriesResistanceMatchesIndependentTravelTimeAndSubsteps() {
        // Integrate pressure loss by trapezoids, exact on either side of the interface.
        double u = .001, v = .002, k1 = 1e-12, k2 = 3e-12, h = v / 3;
        for (double mu : new double[]{0, .001, .02, .08}) {
            Defender d = mu == 0 ? GAS : new Defender(1000, mu, .01);
            Patch p = patch(WET, d, .01, new Layer(u, .2, k1), new Layer(v, .3, k2));
            double a = mu * (u / k1 + v / k2);
            double b = .02 * u / k1 + mu * v / k2;
            double c = .02 * (u / k1 + h / k2) + mu * (v - h) / k2;
            double t = (.2 * u * (a + b) + .3 * h * (b + c)) / (2 * 4000);
            for (int n : new int[]{1, 3, 127}) {
                State s = p.start();
                for (int j = 0; j < n; j++) s = s.advance(t / n, 0);
                assertEquals(u + h, s.frontM(), 1e-15);
                double volume = AREA * (.2 * u + .3 * h);
                assertEquals(800 * volume, s.absorbedKg(), 1e-15);
                assertEquals(d.densityKgM3() * volume, s.waterOutKg(), 1e-15);
                checkBalance(p, s);
            }
        }
    }

    @Test void wettingAndNonwettingEntryThresholdsAndNoRetreat() {
        for (double angle : new double[]{0, 90, 180}) {
            Meniscus m = new Meniscus(10e-6, .02, angle);
            double threshold = -m.suctionPa();
            assertEquals((angle - 90) * 4000 / 90, threshold, 1e-12);
            State start = patch(m, GAS, .01, UNIFORM).start();
            assertEquals(0, start.advance(1, threshold - 1).frontM());
            assertEquals(0, start.advance(1, threshold).frontM());
            State entered = start.advance(1, threshold + 1);
            assertTrue(entered.frontM() > 0);
            assertEquals(entered.frontM(), entered.advance(10, threshold - 100).frontM());
            assertEquals(0, start.absorbedKg());
        }
    }

    @Test void finiteSourceAndBarriersStopEntry() {
        Patch limited = patch(WET, new Defender(1000, .001, .01), .001, UNIFORM);
        State empty = limited.start().advance(100, 0).advance(100, 5000);
        assertEquals(0, empty.panKg(), 1e-18);
        assertEquals(.0005, empty.frontM(), 1e-15);
        assertEquals(.00125, empty.waterOutKg(), 1e-15);
        checkBalance(limited, empty);
        for (Layer barrier : new Layer[]{new Layer(.001, .5, 0), new Layer(.001, 0, K)}) {
            Patch p = patch(WET, GAS, .01, UNIFORM, barrier, UNIFORM);
            State s = p.start().advance(100, 0);
            assertEquals(LENGTH, s.frontM());
            assertEquals(.006, s.absorbedKg(), 1e-15);
            checkBalance(p, s);
        }
        assertEquals(0, patch(WET, GAS, 0, UNIFORM).start().advance(1, 0).frontM());
        assertEquals(0, patch(WET, GAS, .01).start().advance(1, 0).absorbedKg());
    }

    @Test void liftIsolatesPanAndOnlyCarriedFilmCanFeedTheFront() {
        Patch p = patch(WET, GAS, .01, UNIFORM);
        State contact = p.start().advance(.2, 0);
        State lifted = contact.liftVertical(.025, .001);
        double coat = AREA * 800 * Withdrawal.thicknessM(800, .02, .025, .001);
        assertFalse(contact.lifted());
        assertTrue(lifted.lifted());
        assertEquals(contact.absorbedKg(), lifted.absorbedKg());
        assertEquals(coat, lifted.surfaceKg(), 1e-15);
        State later = lifted.advance(100, 0);
        assertEquals(lifted.panKg(), later.panKg());
        assertEquals(0, later.surfaceKg(), 1e-15);
        assertEquals(contact.absorbedKg() + coat, later.absorbedKg(), 1e-15);
        assertThrows(IllegalStateException.class, () -> later.liftVertical(.025, .001));
        for (State s : List.of(contact, lifted, later)) checkBalance(p, s);
    }

    @Test void competingRecessesHoldExteriorOilUntilPressureOvercomesPinning() {
        Texture texture = new Texture(WET, 40e-6, 20e-6);
        Patch p = patch(WET, GAS, .01, UNIFORM);
        State held = p.start().liftPinned(texture).advance(100, 0);
        assertEquals(AREA * 800 * 20e-6 * Math.PI / 16, held.surfaceKg(), 1e-15);
        assertEquals(0, held.absorbedKg());
        State forced = held.advance(10, 100);
        assertEquals(held.surfaceKg(), forced.absorbedKg(), 1e-15);
        assertEquals(held.panKg(), forced.panKg());
        checkBalance(p, forced);
        State trace = patch(WET, GAS, 1e-7, UNIFORM).start().liftPinned(texture);
        assertEquals(1e-7, trace.surfaceKg());
        assertEquals(0, trace.panKg());
    }

    @Test void movingSkinAgreesWithVentedLimitAndExpelsExcessOnContraction() {
        double volume = LENGTH * AREA * PHI;
        double first = poreKg(OIL, 4000, K, AREA, LENGTH, volume, 0, .01, .2);
        double next = poreKg(OIL, 4000, K, AREA, LENGTH, volume, first, .008, .6);
        assertEquals(.002, first, 1e-15);
        assertEquals(.004, next, 1e-15);
        assertEquals(first, poreKg(OIL, -1, K, AREA, LENGTH, volume, first, .01, 10));
        assertEquals(first + .0001, poreKg(OIL, 4000, K, AREA, LENGTH, volume, first, .0001, 10));
        assertEquals(.0015, poreKg(OIL, 0, 0, AREA, LENGTH, volume / 4, next, 0, 0), 1e-15);
        assertEquals(0, poreKg(OIL, 4000, K, 0, LENGTH, 0, next, .008, 1));
    }

    // Detached synthetic profiles isolate the capacity calculation from heat transport.
    private static MoistureProfile profile(double time, double... waterFractions) {
        Geometry g = Geometry.slab(.001 * waterFractions.length, AREA, waterFractions.length);
        var cells = new ArrayList<MoistureProfile.Cell>();
        double mass = 0;
        for (int i = 0; i < g.cells(); i++) {
            double volume = g.volumeM3(i), water = volume * waterFractions[i] * 997;
            mass += water;
            Observation o = new Observation(time, water, Map.of(Component.WATER, water), 20, 20, 0,
                    0, volume, water * 4180, 0, 7, 1, 0, null, null, null, null, Map.of());
            cells.add(new MoistureProfile.Cell(g.centerM(i), volume, .6, 0, 0, 1 - waterFractions[i],
                    1, 0, 0, water, 0, 20, null, o));
        }
        return new MoistureProfile(time, g, Transport.defaults(), cells, mass, mass, 20, null);
    }

    @Test void vacatedStorageExcludesPreexistingVoidsAndStopsAtFirstUnchangedCell() {
        var before = profile(0, .8, .8, .8);
        var after = profile(1, .7, .8, .5);
        var low = vacated(before, after, false, K);
        var high = vacated(before, after, true, K);
        assertEquals(1, low.size());
        assertEquals(1, high.size());
        assertEquals(.1, low.getFirst().accessibleFraction(), 1e-15);
        assertEquals(.3, high.getFirst().accessibleFraction(), 1e-15);
        assertThrows(IllegalArgumentException.class, () -> vacated(after, before, true, K));
        assertThrows(IllegalArgumentException.class, () -> vacated(before, profile(1, .8, .8), false, K));
    }

    @Test void invalidInputsAndUnventedLiquidPathAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Oil(0, .02));
        assertThrows(IllegalArgumentException.class, () -> new Oil(800, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new Meniscus(0, .02, 0));
        assertThrows(IllegalArgumentException.class, () -> new Meniscus(.001, .02, 181));
        assertThrows(IllegalArgumentException.class, () -> new Texture(WET, 10e-6, .001));
        assertThrows(IllegalArgumentException.class, () -> new Layer(.001, 1.01, K));
        assertThrows(IllegalArgumentException.class, () -> new Layer(.001, .1, -K));
        assertThrows(IllegalArgumentException.class, () -> new Defender(0, 0, .001));
        Defender shortSupply = new Defender(1000, .001, .007);
        assertThrows(IllegalArgumentException.class, () -> patch(WET, shortSupply, .01, UNIFORM));
        assertThrows(IllegalArgumentException.class, () -> patch(WET, shortSupply, .01, new Layer(.001, .1, 0)));
        assertThrows(IllegalArgumentException.class, () -> patch(WET, GAS, -1, UNIFORM));
        assertThrows(IllegalArgumentException.class, () -> poreKg(OIL, 0, K, AREA, LENGTH, .01, 0, 0, 0));
        State start = patch(WET, GAS, .01, UNIFORM).start();
        assertThrows(IllegalArgumentException.class, () -> start.advance(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> start.advance(1, Double.POSITIVE_INFINITY));
    }

    @Test void saturatedCapacityAcceptsDecimalRoundOffOnly() {
        var water=new Defender(1000,.001,.0075);
        var layers=List.of(new Layer(.003,.25,1e-15));
        assertDoesNotThrow(()->new Patch(OIL,.01,layers,WET,water,.01,0,0));
        assertThrows(IllegalArgumentException.class,()->new Patch(OIL,.010001,layers,WET,water,.01,0,0));
        assertThrows(IllegalArgumentException.class,()->new Layer(.003,.25,Double.MIN_VALUE));
    }
}
