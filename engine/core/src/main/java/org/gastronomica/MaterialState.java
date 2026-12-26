package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.range;
import static org.gastronomica.Component.*;

/**
 * Local network and dry-heat diagnostics. All indices are dimensionless proxies in [0, 1].
 * These do not determine a safety endpoint, an absolute viscosity, a modulus or a char yield.
 * The two masses are existing sugar-equivalent pools already counted in the food.
 * See docs/material-state.md for the reduced physical assumptions and the restricted evidence.
 *
 * @param gel participating fraction in a spanning network of model junctions
 * @param mobility relative aqueous flow opportunity, distinct from the mobile water mass
 * @param stiffness relative connectivity of the network backbone
 * @param crust dry set-matrix index, meaningful as a crust cue at an exposed surface
 * @param decomposition cumulative dry-protein thermal exposure, referenced to ovalbumin
 * @param maillardKg Maillard products, kg of consumed sugar equivalent
 * @param caramelKg caramel products, kg of consumed sugar equivalent
 */
public record MaterialState(double gel, double mobility, double stiffness, double crust,
                            double decomposition, double maillardKg, double caramelKg) {
    // Inferred reference loadings in kg network former / kg food, not universal gel points.
    private static final double PROTEIN_SCALE = .075;
    private static final double STARCH_SCALE = .015;
    // Activated dry-protein event. A linear temperature ramp with first-order loss
    // has k(Tpeak) = (dT/dt) E/(R Tpeak^2). No extrapolated prefactor is needed.
    private static final double PEAK_K = 320 + 273.15;
    private static final double E_OVER_R_K = 45.30 * 4184 / 8.314462618;
    private static final double K_PER_S = (20.0 / 60) * E_OVER_R_K / (PEAK_K * PEAK_K);

    public MaterialState {
        range("gel", gel, 0, 1);
        range("mobility", mobility, 0, 1);
        range("stiffness", stiffness, 0, 1);
        range("crust", crust, 0, 1);
        range("decomposition", decomposition, 0, 1);
        range("maillardKg", maillardKg, 0, Double.MAX_VALUE);
        range("caramelKg", caramelKg, 0, Double.MAX_VALUE);
    }

    /** Apply for the accepted local time interval with transport activity frozen. */
    static double advance(double previous, Batch b, double seconds, double activity) {
        if (b.kg(PROTEIN) <= 0 || activity >= 1 || previous == 1 || seconds == 0) return previous;
        double k = K_PER_S * exp(E_OVER_R_K * (1 / PEAK_K - 1 / (273.15 + b.temperatureC)));
        return previous + (1 - previous) * -expm1(-seconds * k * (1 - activity));
    }

    /**
     * Reconstruct diagnostics using a cell's transport activity and partition.
     * The last argument is the integrated severity carried by the material element.
     */
    public static MaterialState from(MoistureProfile.Cell cell, double decomposition) {
        return from(cell.food(), cell.mobileKg(), cell.activity(), decomposition,
                PROTEIN_SCALE, STARCH_SCALE);
    }

    /**
     * Explicit observation calculation. Supply the mobile liquid water mass in kg, local
     * activity and cumulative dry-protein exposure. The two reference concentrations
     * are kg/kg wet food. Adjust them for controlled sensitivity experiments. This
     * operation never changes transport, reaction history, composition or energy.
     */
    public static MaterialState from(Observation food, double mobileKg, double activity,
                                     double decomposition, double proteinScale, double starchScale) {
        range("mobile water kg", mobileKg, 0, food.kg(WATER) - food.iceKg());
        range("activity", activity, 0, 1);
        range("decomposition", decomposition, 0, 1);
        range("protein reference", proteinScale, 1e-6, 1);
        range("starch reference", starchScale, 1e-6, 1);
        double mass = food.massKg();
        if (mass == 0) return new MaterialState(0, 0, 0, 0, 0, 0, 0);
        var t = food.texture();
        // Count gluten only among the fraction still outside the heat-set population.
        double gluten = t.gluten() * t.hydration() * food.traits().glutenFormingKg();
        double protein = food.kg(PROTEIN) * t.coagulated() + gluten * (1 - t.coagulated());
        double starch = food.kg(STARCH) * t.gelatinized();
        double links = ((1 - decomposition) * protein / proteinScale + starch / starchScale) / mass;
        double gel = connected(links);
        double backbone = max(0, gel - links * gel * exp(-links * gel));
        double flow = mobileKg / mass * exp(-links);
        double drySet = gel * (1 - food.moisture()) * (1 - activity);
        return new MaterialState(gel, flow, backbone, drySet, decomposition,
                food.kg(MAILLARD), food.kg(CARAMEL));
    }

    // Heat-formed connectivity only. Hydrated native gluten supports bubbles
    // before baking but is not an irreversibly heat-set junction.
    static double thermalGel(Batch b) {
        return connected((b.kg(PROTEIN) * b.coagulated / PROTEIN_SCALE
                + b.kg(STARCH) * b.gelatinized / STARCH_SCALE) / b.massKg());
    }

    /** Nonzero root of g = 1 - exp(-links*g) above percolation. */
    static double connected(double links) {
        if (links <= 1) return 0;
        // -log(1-g) >= g + g²/2 gives an upper bound. Newton iterates descend
        // on the convex branch. expm1 retains the residual near the transition.
        double g = min(1, 2 * (links - 1));
        for (int i = 0; i < 10; i++) {
            double implied = -expm1(-links * g);
            double residual = g - implied;
            if (residual <= 0) break;
            double slope = (1 - links) + links * implied;
            if (slope <= 0) break;
            g = max(0, g - residual / slope);
        }
        return g;
    }
}
