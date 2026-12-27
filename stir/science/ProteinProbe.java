package org.gastronomica;

import java.util.Locale;

/**
 * Replays ideal sample-temperature histories through the existing whole-egg kinetics.
 * No pan, evaporation or utensil. A network index cannot measure G' or G''.
 * See Literature.md for the protocols, interpretation and scope.
 */
public final class ProteinProbe {
    private static final Ingredient WHOLE = Ingredients.builtIn().get("egg");

    private ProteinProbe() {}

    public static void main(String[] args) {
        System.out.println("history,dtS,elapsedS,sampleC,denatured,coagulated,thermalGel,consistency");
        for (int hz : new int[]{2, 20, 200}) {
            ramp(hz);
            for (int c : new int[]{55, 58, 61, 64, 67}) {
                Batch b = Batch.from(WHOLE, .1, c, 0);
                advance(b, 240.0, hz, false);
                record("hold", b, hz);
                checkHold(b, c);
            }
        }
    }

    // Independent closed form for this fixed, fully hydrated 12.5% protein reference.
    // The five holds have distinct positive rates and remain below the kinetic cap.
    private static void checkHold(Batch b, int c) {
        double equivalentC = c + 8.0;
        double k1 = Math.log(2) / 72 * Math.exp((430000.0 / 8.314462618)
                * (1 / 353.15 - 1 / (equivalentC + 273.15)));
        double k2 = .025 * 1.25 * (equivalentC - 50) / 30;
        double n = Math.exp(-240 * k1);
        double a = 1 - (k2 * n - k1 * Math.exp(-240 * k2)) / (k2 - k1);
        if (Math.abs((1 - n) - b.denatured) > 1e-11 || Math.abs(a - b.coagulated) > 1e-11) {
            throw new AssertionError("Isothermal series solution disagrees with Core");
        }
    }

    private static void ramp(int hz) {
        Batch b = Batch.from(WHOLE, .1, 25, 0);
        advance(b, 840, hz, true);
        advance(b, 600, hz, false);
        record("afterRampHold", b, hz);
    }

    private static void advance(Batch b, double duration, int hz, boolean ramp) {
        boolean linked = false;
        double start = b.seconds;
        double mass = b.massKg();
        for (int i = 1; i <= hz * duration; i++) {
            if (ramp) b.temperatureC = 25 + (i - .5) / (12.0 * hz);
            Structure.step(b, Action.REST, 0, 1.0 / hz);
            b.seconds = start + (double) i / hz;
            if (ramp) b.temperatureC = 25 + i / (12.0 * hz);
            if (!(0 <= b.coagulated && b.coagulated <= b.denatured
                    && b.denatured <= 1 && b.massKg() == mass)) {
                throw new AssertionError("Invalid state");
            }
            if (!ramp) continue;
            if (!linked && MaterialState.thermalGel(b) > 0) {
                linked = true;
                record("firstNetwork", b, hz);
            }
            if (i % (12 * hz) == 0) record("ramp", b, hz);
        }
    }

    private static void record(String history, Batch b, int hz) {
        System.out.printf(Locale.ROOT, "%s,%.4f,%.4f,%.6f,%.10f,%.10f,%.10f,%.10f\n",
                history, 1.0 / hz, b.seconds, b.temperatureC,
                b.denatured, b.coagulated, MaterialState.thermalGel(b), Structure.consistency(b));
    }
}
