package org.gastronomica;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;
import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;

/** Analytical limiting cases and a separate coupled refinement experiment. */
public final class MoistureVerification {
    static final Ingredients FOODS = Ingredients.builtIn();
    static final Boundary CLOSED = Boundary.insulated();
    private MoistureVerification() {}

    static MoistureMaterial simple() {
        return new MoistureMaterial(0, 0, 0, 0, 0, .02, 0, 0, 50000, .77, .31, 62, .17);
    }

    static double cosine(boolean heat, int n, double dt) {
        // Integral cell averages of a cosine in an insulated slab.
        var grid = Geometry.slab(.01, .01, n);
        var loads = new ArrayList<Mixture>();
        var p = new Parameters(dt, 1, 1, .06);
        double[] mode = new double[n];
        for (int i = 0; i < n; i++) {
            mode[i] = n / PI * (sin(PI * (i + 1) / n) - sin(PI * i / n));
            double temperature = heat ? 50 + 10 * mode[i] : 25;
            double ratio = heat ? 1 : 1 + .5 * mode[i];
            loads.add(new Mixture(p).add(FOODS.get("sugar"), .05 / n, temperature)
                    .add(FOODS.get("water"), .05 * ratio / n, temperature));
        }
        var model = new Transport(heat ? 0 : 1e-8, 0, .5, false);
        var sample = PorousFood.layers(loads, grid, model, Collections.nCopies(n, simple()));
        double time = heat ? 50 : 1000;
        double diffusivity = heat ? .5 / (500 * (4180 + 1240)) : 1e-8;
        double attenuation = exp(-PI * PI * diffusivity * time / .0001);
        var result = sample.advance(time, CLOSED, CLOSED).observe();
        double worst = 0;
        for (int i = 0; i < n; i++) {
            var cell = result.cells().get(i).food();
            double error = heat ? cell.temperatureC() - (50 + 10 * mode[i] * attenuation)
                    : cell.kg(WATER) / cell.kg(SUCROSE) - (1 + .5 * mode[i] * attenuation);
            worst = max(worst, abs(error));
        }
        return worst;
    }

    static MoistureProfile coupled(int n, double dt) {
        var load = new Mixture(new Parameters(dt, 1, 1, .06)).add(FOODS.get("carrot"), .0624, 22);
        var grid = Geometry.slab(.006, .01, n);
        var air = Boundary.air(80, 20, .9, .018, 2500);
        return PorousFood.uniform(load, grid, new Transport(1e-9, 25000, 0, false),
                MoistureMaterial.defaults()).advance(1800, air, air).observe();
    }

    public static void main(String[] args) {
        System.out.println("experiment\tcells\tdt_s\tmaxError\tcore_C\twater_g\tresidual_kg\tresidual_J");
        for (boolean heat : new boolean[]{true, false}) {
            for (int n : new int[]{8, 16, 32, 64}) {
                double dt = (heat ? 1. : 8.) * 64 / (n * n);
                System.out.printf(Locale.ROOT, "%s\t%d\t%g\t%.10g\t\t\t\t%n",
                        heat ? "heat_K" : "liquid_X", n, dt, cosine(heat, n, dt));
            }
        }
        for (int n : new int[]{12, 24, 48, 96}) {
            for (double dt : new double[]{4, 1, .25}) {
                var p = coupled(n, dt);
                System.out.printf(Locale.ROOT, "coupled\t%d\t%g\t\t%.8f\t%.8f\t%.5g\t%.5g%n", n, dt,
                        p.cells().get(n / 2).food().temperatureC(), p.waterKg() * 1000,
                        p.balance().residualKg(), p.balance().residualJ());
            }
        }
    }
}
