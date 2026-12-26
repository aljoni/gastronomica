package org.gastronomica;

/**
 * Mutually exclusive mass pools. Moisture, ice and bound water are all part of WATER.
 * Properties are coarse room-temperature estimates. See docs/ingredients.md.
 */
public enum Component {
    /** Total water, in any condensed phase. */
    WATER(4180),
    /** Includes both native and transformed protein remaining in the pool. */
    PROTEIN(2030),
    /** Total lipid, including phospholipids. */
    FAT(2010),
    /** Native and gelatinised starch. */
    STARCH(1590),
    /** Fermentable reducing hexose equivalents, including fructose. */
    GLUCOSE(1590),
    /** Non-reducing table sugar. */
    SUCROSE(1240),
    /** Reducing milk sugar, unavailable to the simulated baker's yeast. */
    LACTOSE(1590),
    /** Dietary fibre, excluded from starch. */
    FIBRE(1880),
    /** Explicit sodium chloride, excluded from minerals. */
    SALT(865),
    /** Remaining ash. */
    MINERALS(1130),
    /** Residual material such as organic acids and unmodelled carbohydrates. */
    OTHER(1590),
    /** Fermentation product, liquid. */
    ETHANOL(2440, false),
    /** Total retained carbon dioxide, including the dissolved share. */
    CO2(845, false),
    /** Aggregate Maillard products. */
    MAILLARD(1590, false),
    /** Aggregate caramelisation products. */
    CARAMEL(1590, false);

    private final double cp;
    private final boolean input;

    Component(double cp) {
        this(cp, true);
    }

    Component(double cp, boolean input) {
        this.cp = cp;
        this.input = input;
    }

    /** Nominal specific heat capacity in J/(kg K). WATER uses its liquid value. */
    public double cp() {
        return cp;
    }

    /** Whether this pool may appear in an unprocessed ingredient definition. */
    public boolean isInput() {
        return input;
    }
}
