package org.gastronomica;

import java.util.List;

/** Detached observations. Distinguish equilibrium vapour pressure from mechanical pressure. */
public record MoistureProfile(double seconds, Geometry geometry, Transport transport, List<Cell> cells,
                              double massKg, double waterKg, double meanC, Balance balance) {
    public MoistureProfile { cells = List.copyOf(cells); }

    /** Associated and mobile sum to WATER. Excess is a subset of mobile. No stored gas-phase water.
     * Cell activity is for transport. The nested legacy observation retains its reaction activity proxy. */
    public record Cell(double centerM, double volumeM3, double conductivityWPerMK,
                       double liquidDiffusivityM2PerS, double vaporDiffusivityM2PerS, double porosity,
                       double activity, double pressurePa, double associatedKg, double mobileKg,
                       double excessKg, double peakC, MoistureMaterial material, Observation food,
                       double decomposition) {
        /** Constructor retained for 0.4 clients with no history of thermal exposure. */
        public Cell(double centerM, double volumeM3, double conductivityWPerMK, double liquidDiffusivityM2PerS,
                    double vaporDiffusivityM2PerS, double porosity, double activity, double pressurePa,
                    double associatedKg, double mobileKg, double excessKg, double peakC,
                    MoistureMaterial material, Observation food) {
            this(centerM, volumeM3, conductivityWPerMK, liquidDiffusivityM2PerS, vaporDiffusivityM2PerS,
                    porosity, activity, pressurePa, associatedKg, mobileKg, excessKg, peakC, material, food, 0);
        }

        public double densityKgM3() { return food.massKg() / volumeM3; }
        public MaterialState structure() { return MaterialState.from(this, decomposition); }
    }

    /** Since projection. External evaporation includes venting. VaporJ is net outgoing.
     * Internal transfer counts absolute face traffic and never contributes to the loss total.
     * Drip counts liquid water alone. Lipid outflow and its sensible energy have separate fields. */
    public record Balance(double initialKg, double initialJ, double lowHeatJ, double highHeatJ,
                          double evaporatedKg, double condensedKg, double steamKg, double vaporJ,
                          double dripKg, double dripJ, double internalVaporKg, double internalLiquidKg,
                          double ventedCo2Kg, double gasJ, double conversionJ, double storedJ,
                          double residualKg, double residualJ, double linkJ, double edgeJ,
                          double lipidKg, double lipidJ) {
        /** Prior balance with no lipid outflow. */
        public Balance(double initialKg, double initialJ, double lowHeatJ, double highHeatJ,
                       double evaporatedKg, double condensedKg, double steamKg, double vaporJ,
                       double dripKg, double dripJ, double internalVaporKg, double internalLiquidKg,
                       double ventedCo2Kg, double gasJ, double conversionJ, double storedJ,
                       double residualKg, double residualJ, double linkJ, double edgeJ) {
            this(initialKg, initialJ, lowHeatJ, highHeatJ, evaporatedKg, condensedKg, steamKg,
                 vaporJ, dripKg, dripJ, internalVaporKg, internalLiquidKg, ventedCo2Kg, gasJ,
                 conversionJ, storedJ, residualKg, residualJ, linkJ, edgeJ, 0, 0);
        }
        public Balance(double initialKg, double initialJ, double lowHeatJ, double highHeatJ,
                       double evaporatedKg, double condensedKg, double steamKg, double vaporJ,
                       double dripKg, double dripJ, double internalVaporKg, double internalLiquidKg,
                       double ventedCo2Kg, double gasJ, double conversionJ, double storedJ,
                       double residualKg, double residualJ) {
            this(initialKg, initialJ, lowHeatJ, highHeatJ, evaporatedKg, condensedKg, steamKg,
                 vaporJ, dripKg, dripJ, internalVaporKg, internalLiquidKg, ventedCo2Kg, gasJ,
                 conversionJ, storedJ, residualKg, residualJ, 0, 0);
        }
    }
}
