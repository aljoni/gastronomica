package org.gastronomica;

/**
 * Boundary conditions at one atmosphere. Conductance includes effective exposed area.
 * Evaporation coefficient is the mass rate at a one-atmosphere vapor pressure deficit.
 * Relative humidity is a fraction. See docs/thermal.md for the hot-air convention.
 */
public record Environment(double ambientC, double conductanceWPerK,
                          double evaporationKgPerS, double relativeHumidity) {
    public Environment {
        Checks.range("ambientC", ambientC, -60, 350);
        Checks.range("conductanceWPerK", conductanceWPerK, 0, 100_000);
        Checks.range("evaporationKgPerS", evaporationKgPerS, 0, 1);
        Checks.range("relativeHumidity", relativeHumidity, 0, 1);
    }

    /** No environmental exchange. Chemistry and structure continue to evolve. */
    public static Environment insulated() {
        return new Environment(20, 0, 0, 0);
    }
}
