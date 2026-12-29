package org.gastronomica;

import java.util.Collections;
import java.util.List;
import org.gastronomica.HeadReceiver.Donor;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HeadReceiverTest {
    private static final HeadReceiver LAW = new HeadReceiver(900, 9.81, 2.5e-5);
    private static final double M = 22.5e-6, A = 4e-9;
    private static final Donor HIGH = new Donor(M, .0105), LOW = new Donor(M, .0015);

    @Test void traceCannotCapHighDonorAndEarlyLowReleaseSurvives() {
        var only = LAW.step(A, 0, .25, List.of(HIGH));
        var trace = LAW.step(A, 0, .25, List.of(HIGH, new Donor(M * 1e-12, .0015)));
        var both = LAW.step(A, 0, .25, List.of(HIGH, LOW));
        assertEquals(only.deliveredKg().getFirst(), trace.deliveredKg().getFirst(), M * 1e-12);
        assertTrue(trace.deliveredKg().getLast() > 0);
        // Rounded witness from the published XX continuous benchmark.
        assertEquals(.369798e-9, both.deliveredKg().getLast(), 5.1e-16);
        assertTrue(both.heightM() > LOW.heightM());
        var stop = both.stops().getFirst();
        assertEquals(LOW.heightM(), stop.heightM());
        assertTrue(0 < stop.elapsedS() && stop.elapsedS() < .25);
        var first = LAW.step(A, 0, stop.elapsedS(), List.of(HIGH, LOW));
        assertEquals(LOW.heightM(), first.heightM(), 1e-17);
        assertEquals(first.deliveredKg().getLast(), both.deliveredKg().getLast(), 1e-22);
        var next = LAW.step(A, both.heightM(), .25, List.of(new Donor(M - both.deliveredKg().getLast(), .0015)));
        assertEquals(0., next.deliveredKg().getFirst());
    }

    @Test void equalCapacityAndRateScaling() {
        double mass = 900 * A * .0105;
        var donors = List.of(new Donor(mass, .0105));
        var run = LAW.step(A, 0, .25, donors);
        double u = 2.5e-5 * 9.81 / A * mass * .25;
        assertEquals(mass * u / (1 + u), run.deliveredKg().getFirst(), 1e-24);
        assertTrue(run.stops().isEmpty());
        assertTrue(run.dissipatedJ() > 0);
        var slow = new HeadReceiver(900, 9.81, 1.25e-5);
        assertEquals(LAW.step(A, 0, .125, donors), slow.step(A, 0, .25, donors));
        assertTrue(slow.step(A, 0, .25, donors).heightM() < run.heightM());
    }

    @Test void inactiveAndDisabledRemainAtRest() {
        var inactive = List.of(LOW, new Donor(M, .001), new Donor(0, .019));
        var quiet = LAW.step(A, .0015, .25, inactive);
        assertEquals(List.of(0., 0., 0.), quiet.deliveredKg());
        assertEquals(.0015, quiet.heightM());
        assertTrue(quiet.stops().isEmpty());
        assertEquals(0., quiet.dissipatedJ());
        assertTrue(LAW.step(A, 0, .25, List.of()).deliveredKg().isEmpty());
        assertEquals(0., new HeadReceiver(900, 9.81, 0).step(A, 0, .25, List.of(HIGH)).heightM());
    }

    @Test void groupsReorderAndRetainWork() {
        var donors = List.of(HIGH, new Donor(.4 * M, .004), LOW, new Donor(.25 * M, .0015));
        var run = LAW.step(1e-9, .0005, .25, donors);
        var back = LAW.step(1e-9, .0005, .25, donors.reversed());
        assertEquals(2, run.stops().size());
        assertEquals(2, run.stops().getFirst().donors());
        assertEquals(1, run.stops().getLast().donors());
        assertEquals(run.stops(), back.stops());
        assertEquals(run.deliveredKg(), back.deliveredKg().reversed());
        assertEquals(run.dissipatedJ(), back.dissipatedJ());
        double kg = 0, loss = 0;
        for (int i = 0; i < donors.size(); i++) {
            double q = run.deliveredKg().get(i);
            kg += q;
            loss += 9.81 * q * (donors.get(i).heightM() - .5 * (.0005 + run.heightM()));
        }
        assertEquals(kg, (run.heightM() - .0005) * 900e-9, 1e-21);
        assertEquals(loss, run.dissipatedJ(), 1e-22);
        assertThrows(UnsupportedOperationException.class, () -> run.deliveredKg().clear());
        assertThrows(UnsupportedOperationException.class, () -> run.stops().clear());
    }

    @Test void unsupportedInputAndInvisibleDebit() {
        assertThrows(IllegalArgumentException.class, () -> new HeadReceiver(900, 9.81, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new HeadReceiver(0, 9.81, 1e-6));
        assertThrows(IllegalArgumentException.class, () -> new HeadReceiver(900, 0, 1e-6));
        assertThrows(IllegalArgumentException.class, () -> new Donor(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Donor(M, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> LAW.step(0, 0, .25, List.of(HIGH)));
        assertThrows(IllegalArgumentException.class, () -> LAW.step(1e-14, 0, .25, List.of(HIGH)));
        assertThrows(IllegalArgumentException.class, () -> LAW.step(A, -.001, .25, List.of(HIGH)));
        assertThrows(IllegalArgumentException.class, () -> LAW.step(A, 0, .26, List.of(HIGH)));
        assertThrows(IllegalArgumentException.class, () -> LAW.step(A, 0, 0, List.of(HIGH)));
        assertThrows(IllegalArgumentException.class, () -> LAW.step(A, 0, .25, Collections.nCopies(65, HIGH)));
        assertThrows(ArithmeticException.class, () -> LAW.step(A, Math.nextDown(.0105), .25, List.of(HIGH)));
    }
}
