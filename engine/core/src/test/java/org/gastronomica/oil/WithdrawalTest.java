package org.gastronomica.oil;

import org.junit.jupiter.api.Test;

import static org.gastronomica.oil.Withdrawal.*;
import static org.junit.jupiter.api.Assertions.*;

class WithdrawalTest {
    @Test void coatingScaleAndQuiescentLimit() {
        double h = thicknessM(829, .00429, .02266, .001);
        assertEquals(0, thicknessM(829, .00429, .02266, 0));
        assertEquals(4 * h, thicknessM(829, .00429, .02266, .008), 1e-16);
        assertEquals(h / 2, thicknessM(3316, .00429, .02266, .001), 1e-16);
        assertEquals(24.1191835057e-6, thicknessM(829, .00429, .02266, .01), 1e-15);
    }

    @Test void compareSiliconeOilOnSmoothWafer() {
        // Maleki et al. (2011), Fig. 4a. Approximate plateau, not a fitted parameter.
        double microns = 1e6 * thicknessM(970, .100, .020, 25e-6);
        assertEquals(3.5, microns, .1);
    }

    @Test void reproduceSmoothDrainageButMissTrappingOnMicroposts() {
        // Seiwert et al. (2011), Fig. 2. Probe about 1 cm below top.
        double h = 45e-6;
        assertEquals(h, localM(970, .0195, h, .01, 10));
        assertTrue(localM(970, .0195, h, .01, 11) < h);
        double later = localM(970, .0195, h, .012, 100);
        assertEquals(later / 2, localM(970, .0195, h, .012, 400), 1e-18);
        // The smooth solution drains below the observed 10.2 µm post-height floor.
        double smooth = localM(970, .0195, h, .012, 800);
        assertEquals(5.5451938166e-6, smooth, 1e-15);
        assertTrue(smooth < 10.2e-6);
    }

    @Test void meanMatchesIndependentSpatialQuadratureBeforeAndAfterFrontArrival() {
        double h = 40e-6, length = .05, rho = 829, mu = .00429;
        double arrival = mu * length / (rho * 9.80665 * h * h);
        assertEquals(h, localM(rho, mu, h, 0, 0));
        assertEquals(0, localM(rho, mu, h, 0, 1));
        assertEquals(0, localM(rho, mu, 0, length, 1));
        assertEquals(1, remainingFraction(rho, mu, h, length, 0));
        assertEquals(2.0 / 3, remainingFraction(rho, mu, h, length, arrival), 1e-15);
        double last = 1;
        for (double z : new double[]{.1, .5, .999, 1, 1.001, 2, 10, 100}) {
            double t = z * arrival;
            double fraction = remainingFraction(rho, mu, h, length, t);
            assertTrue(fraction > 0 && fraction < last);
            int n = 16384;
            double sum = 0;
            for (int i = 0; i < n; i++) sum += localM(rho, mu, h, length * (i + .5) / n, t);
            assertEquals(sum / (n * h), fraction, 2e-7);
            last = fraction;
        }
    }

    @Test void integratedLossEqualsOutgoingGravityFlux() {
        double h = 30e-6, length = .08, mu = .005, rho = 850;
        for (double t : new double[]{5, 200}) {
            double dt = .001;
            double before = remainingFraction(rho, mu, h, length, t - dt);
            double after = remainingFraction(rho, mu, h, length, t + dt);
            double outlet = localM(rho, mu, h, length, t);
            double flux = rho * 9.80665 * outlet * outlet * outlet / (3 * mu);
            assertEquals(flux, (before - after) * length * h / (2 * dt), flux * 1e-8);
        }
    }

    @Test void rejectInvalidInputsAndUnsupportedRegimes() {
        for (double x : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> thicknessM(829, .00429, .02266, x));
            assertThrows(IllegalArgumentException.class, () -> localM(829, .00429, x, .02, 0));
            assertThrows(IllegalArgumentException.class, () -> localM(829, .00429, 50e-6, x, 1));
            assertThrows(IllegalArgumentException.class, () -> remainingFraction(829, .00429, 50e-6, .02, x));
        }
        assertThrows(IllegalArgumentException.class, () -> thicknessM(0, .1, .02, 0));
        assertThrows(IllegalArgumentException.class, () -> thicknessM(970, .1, 0, .001));
        assertThrows(IllegalArgumentException.class, () -> localM(970, 0, 50e-6, .1, 0));
        assertThrows(IllegalArgumentException.class, () -> remainingFraction(970, .1, 0, .1, 1));
        assertThrows(IllegalArgumentException.class, () -> remainingFraction(970, .1, 50e-6, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> thicknessM(970, .1, .02, .002)); // Ca = .01
        assertThrows(IllegalArgumentException.class, () -> thicknessM(970, .0001, .02, .2)); // We > 1
    }
}
