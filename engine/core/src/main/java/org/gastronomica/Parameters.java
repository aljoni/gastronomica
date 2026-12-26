package org.gastronomica;

/**
 * Maximum internal interval in seconds, dimensionless rate multipliers and the
 * fraction of the current wet mass whose evaporation sets the surface drying scale.
 * Multipliers of zero disable the respective reactions.
 */
public record Parameters(double maxStepSeconds, double fermentationScale,
                         double browningScale, double dryingScale) {
    public Parameters {
        Checks.range("maxStepSeconds", maxStepSeconds, 0.01, 10);
        Checks.range("fermentationScale", fermentationScale, 0, 10);
        Checks.range("browningScale", browningScale, 0, 10);
        Checks.range("dryingScale", dryingScale, 0.005, 0.5);
    }

    public static Parameters defaults() {
        return new Parameters(1, 1, 1, 0.06);
    }
}
