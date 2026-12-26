package org.gastronomica;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Locale;
import java.util.function.IntToDoubleFunction;

import static java.lang.StrictMath.*;
import static org.junit.jupiter.api.Assertions.*;

/** Continuum references independent of the spatial integrator. See docs/analytical.md. */
class TransportAnalyticTest {
    private static final Ingredients STOCK = Ingredients.builtIn();
    private static final Boundary SEALED = Boundary.insulated();
    private static final double AREA = 0.01;             // m²
    private static final double LENGTH = 0.01;           // slab half-thickness or sphere radius in m
    private static final double K = 0.31;                // W/(m K)
    private static final double DENSITY = 1000;          // kg/m³ of dry test material
    private static final double CP = 1240;               // J/(kg K), sucrose input
    private static final double ALPHA = K / (DENSITY * CP);
    private static final double DIFFUSIVITY = 6.25e-8;  // m²/s
    private static final double FINE_DT = 0.02;          // s

    private static Mixture sugar(double mass, double temperature, double dt) {
        return new Mixture(new Parameters(dt, 0, 0, .06)).add(STOCK.get("sugar"), mass, temperature);
    }

    // Bi = 1. The nth root of z tan(z) = 1 lies in (n pi, n pi + pi/2).
    private static double slabRoot(int n) {
        double left = n * PI;
        double right = left + PI / 2;
        for (int j = 0; j < 52; j++) {
            double mid = (left + right) / 2;
            if (mid * tan(mid) < 1) left = mid;
            else right = mid;
        }
        return (left + right) / 2;
    }

    // Uniform initial condition and a step in both the slab bath and sphere bath.
    private static double exactTemperature(boolean sphere, double position, double seconds) {
        double x = sphere ? position / LENGTH : abs(position - LENGTH) / LENGTH;
        double fourier = ALPHA * seconds / (LENGTH * LENGTH);
        double theta = 0;
        for (int n = 0; n < 8; n++) {
            double z = sphere ? (n + .5) * PI : slabRoot(n);
            double coefficient = sphere ? 2 * sin(z) / z : 4 * sin(z) / (2 * z + sin(2 * z));
            double shape = sphere ? sin(z * x) / (z * x) : cos(z * x);
            theta += coefficient * shape * exp(-z * z * fourier);
        }
        return 80 - 60 * theta;
    }

    private static double convectionError(boolean sphere, int n) {
        var g = sphere ? Geometry.sphere(LENGTH, n) : Geometry.slab(2 * LENGTH, AREA, n);
        var bath = Boundary.contact(80, K / LENGTH);
        var sample = sugar(DENSITY * g.volumeM3(), 20, FINE_DT);
        var profile = SpatialFood.uniform(sample, g, new Transport(0, 0, K, false))
                .advance(80, sphere ? SEALED : bath, bath).observe();
        double error = 0;
        for (int i = 0; i < n; i++) {
            double expected = exactTemperature(sphere, (i + .5) * g.lengthM() / n, 80);
            var cell = profile.cells().get(i);
            assertEquals(ALPHA, cell.thermalDiffusivityM2PerS(), 1e-14);
            double actual = cell.food().temperatureC();
            if (!sphere) assertEquals(actual, profile.cells().get(n - 1 - i).food().temperatureC(), 1e-7);
            error = max(error, abs(expected - actual));
        }
        assertEquals(0, profile.balance().residualJ(), 1e-5);
        return error;
    }

    private static void refinement(String label, double coarse, double medium, double fine,
                                   double ratio, double tolerance) {
        System.out.printf(Locale.ROOT, "%s max errors %.6g / %.6g / %.6g%n", label, coarse, medium, fine);
        assertTrue(medium * ratio < coarse, "Insufficient reduction on first refinement");
        assertTrue(fine * ratio < medium, "Insufficient reduction on second refinement");
        assertTrue(fine < tolerance, "Finest error exceeds target");
    }

    private static void spatial(String label, IntToDoubleFunction error, double tolerance) {
        refinement(label, error.applyAsDouble(8), error.applyAsDouble(16), error.applyAsDouble(32),
                2.5, tolerance);
    }

    @Test
    void planeWallWithConvectiveFacesConvergesToRobinSeries() {
        spatial("Robin slab K", n -> convectionError(false, n), .08);
    }

    @Test
    void radialShellsConvergeToSphereSeriesIncludingCentralCell() {
        spatial("Robin sphere K", n -> convectionError(true, n), .12);
    }

    // The first Neumann mode obeys the same scalar PDE for either dry temperature
    // or water mass per kg dry solids. The latter test also exercises water enthalpy.
    private static double modeError(boolean moisture, int n, double dt) {
        double length = moisture ? LENGTH : 2 * LENGTH;
        double diffusivity = moisture ? DIFFUSIVITY : ALPHA;
        double amplitude = moisture ? .3 : 20;
        double mean = moisture ? .8 : 40;
        double dryKg = (moisture ? 500 : DENSITY) * length * AREA / n;
        var loads = new ArrayList<Mixture>(n);
        for (int i = 0; i < n; i++) {
            double value = mean + amplitude * cos(PI * (i + .5) / n);
            var cell = sugar(dryKg, moisture ? 40 : value, dt);
            if (moisture) cell.add(STOCK.get("water"), dryKg * value, 40);
            loads.add(cell);
        }
        var profile = SpatialFood.layers(loads, Geometry.slab(length, AREA, n),
                new Transport(moisture ? DIFFUSIVITY : 0, 0, K, false))
                .advance(160, SEALED, SEALED).observe();
        double decay = exp(-PI * PI * diffusivity * 160 / (length * length));
        double error = 0;
        for (int i = 0; i < n; i++) {
            double expected = mean + amplitude * decay * cos(PI * (i + .5) / n);
            var reading = profile.cells().get(i).food();
            assertEquals(dryKg, reading.kg(Component.SUCROSE), 1e-13);
            if (moisture) assertEquals(40, reading.temperatureC(), 1e-6);
            double actual = moisture ? reading.kg(Component.WATER) / dryKg : reading.temperatureC();
            error = max(error, abs(expected - actual));
        }
        assertEquals(moisture ? .8 * n * dryKg : 0, profile.waterKg(), 1e-11);
        assertEquals(40, profile.meanTemperatureC(), 1e-6);
        assertEquals(0, profile.balance().residualJ(), 1e-5);
        assertEquals(0, profile.balance().residualKg(), 1e-11);
        return error;
    }

    @Test
    void insulatedThermalModeConvergesWithMeshRefinement() {
        spatial("Insulated heat K", n -> modeError(false, n, FINE_DT), .02);
    }

    @Test
    void isothermalWaterModeConvergesWithMeshRefinement() {
        spatial("Sealed diffusion kg/kg", n -> modeError(true, n, FINE_DT), .0003);
    }

    private static void temporal(boolean moisture, double tolerance) {
        refinement(moisture ? "Diffusion time kg/kg" : "Heat time K",
                modeError(moisture, 128, 8), modeError(moisture, 128, 4),
                modeError(moisture, 128, 2), 1.6, tolerance);
    }

    @Test
    void insulatedThermalModeConvergesWithSmallerSteps() {
        temporal(false, .08);
    }

    @Test
    void isothermalWaterModeConvergesWithSmallerSteps() {
        temporal(true, .001);
    }
}
