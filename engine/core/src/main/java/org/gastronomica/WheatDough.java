package org.gastronomica;

import static org.gastronomica.Checks.range;

/**
 * A reproducible sample preparation using the supplied catalogue, separate from
 * the geometry and chemistry laws. No identification of a product is required by
 * the solver. The preparation ledger records gas production and losses before projection.
 */
public final class WheatDough {
    private WheatDough() {}

    /**
     * Initial mass in kilograms before fermentation. Hydration is added water / flour
     * by mass (0.65 means 65%). Dry yeast and salt are 1% and 2% of flour mass.
     * All materials start at the given temperature. Kneading adds 480 s before proof.
     */
    public static Mixture proofed(double doughKg, double hydration, double initialC, double proofSeconds) {
        range("initial kg", doughKg, .01, 10);
        range("hydration", hydration, .40, 1.2);
        range("initial C", initialC, 0, 40);
        range("proof seconds", proofSeconds, 0, 43200);
        Ingredients catalogue = Ingredients.builtIn();
        double flour = doughKg / (1.03 + hydration);
        return new Mixture().add(catalogue.get("flour"), flour, initialC)
                .add(catalogue.get("water"), flour * hydration, initialC)
                .add(catalogue.get("salt"), flour * .02, initialC)
                .add(catalogue.get("yeast"), flour * .01, initialC)
                .advance(480, Environment.insulated(), Action.KNEAD, 1)
                .rest(proofSeconds);
    }

    /** Project a prepared mixture at its estimated volume, with a laterally pinned footprint. */
    public static PorousFood slab(Mixture prepared, double thicknessM, int cells) {
        range("thickness m", thicknessM, .001, .30);
        var geometry = Geometry.slab(thicknessM, prepared.observe().volumeM3() / thicknessM, cells);
        return PorousFood.uniform(prepared, geometry, Transport.defaults(), MoistureMaterial.defaults()).aerate();
    }
}
