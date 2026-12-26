package org.gastronomica;

import java.util.List;

/**
 * Immutable spatial reading. Seconds and the balance start at discretisation.
 * Cells are ordered from low to high coordinate. Temperatures are cell averages.
 */
public record SpatialProfile(double seconds, Geometry geometry, Transport transport, List<Cell> cells,
                             double massKg, double waterKg, double meanTemperatureC, Balance balance) {
    public SpatialProfile { cells = List.copyOf(cells); }

    /** Water diffusivity and thermal conductivity at the current state. */
    public record Cell(double centerM, double volumeM3, double conductivityWPerMK,
                       double diffusivityM2PerS, Observation food) {
        public double thermalDiffusivityM2PerS() {
            return conductivityWPerMK * volumeM3 / food.heatCapacityJPerK();
        }
    }

    /** Boundary heat is positive inwards. Vapour and vented gas enthalpy are positive outwards.
     * Conversion is the signed sensible-energy change from isothermal composition changes. */
    public record Balance(double initialKg, double initialJ, double lowHeatJ, double highHeatJ,
                          double lowEvaporationKg, double highEvaporationKg, double boilingKg,
                          double vaporJ, double ventedCo2Kg, double gasJ, double conversionJ,
                          double storedJ, double residualKg, double residualJ) {}
}
