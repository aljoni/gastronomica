package org.gastronomica;

import java.util.List;

import static org.gastronomica.Checks.range;

/**
 * Whole-experiment accounting for one plate, its films and every specimen ever
 * placed on that plate. Inputs include the initial inventories of all later
 * additions. Export is net of vapour ingress. Net heat includes the model's
 * conversion term. Plate/film transfers and collected liquid are internal.
 * All terms use kg or J, with the constituent enthalpy references used by Core.
 */
public record PanBalance(double inputKg, double storedKg, double exportedKg,
                         double inputJ, double storedJ, double exportedJ, double netHeatJ) {
    public double residualKg() { return inputKg - storedKg - exportedKg; }
    public double residualJ() { return inputJ + netHeatJ - storedJ - exportedJ; }

    /**
     * Pass the original finite-plate temperature (ignored for prescribed heat)
     * and one current profile per material column, including any on the board.
     * Excludes transfers to or from other pans. Omitting a prior specimen,
     * counting a column twice or substituting a setpoint for the initial
     * temperature can invalidate the result. See docs/pan-lifecycle.md.
     */
    public static PanBalance of(PanPool pan, double initialPlateC, List<MoistureProfile> columns) {
        double input = 0, stored = pan.massKg(), exported = pan.evaporatedKg() - pan.dripKg();
        double initial = pan.capacityJPerK() * range("initial plate °C", initialPlateC, 0, 280);
        double energy = pan.enthalpyJ() + pan.capacityJPerK() * pan.panC();
        double removed = pan.vaporJ() - pan.dripJ();
        double heat = pan.suppliedJ() - pan.lossJ() + pan.airJ() - pan.directJ() - pan.toFoodJ();
        var charge = pan.medium();
        if (charge != null) {
            input += charge.initialKg();
            stored += charge.massKg();
            exported += charge.evaporatedKg();
            initial += charge.initialJ();
            energy += charge.enthalpyJ();
            removed += charge.vaporJ();
            heat += charge.airJ() - charge.toFoodJ();
        }
        for (var profile : columns) {
            var b = profile.balance();
            input += b.initialKg();
            stored += profile.massKg();
            exported += b.evaporatedKg() - b.condensedKg() + b.ventedCo2Kg() + b.dripKg();
            initial += b.initialJ();
            energy += b.storedJ();
            removed += b.vaporJ() + b.gasJ() + b.dripJ();
            heat += b.lowHeatJ() + b.highHeatJ() + b.linkJ() + b.edgeJ() + b.conversionJ();
            // Lipid outflow is always collected in the receiver, never exported.
        }
        return new PanBalance(input, stored, exported, initial, energy, removed, heat);
    }
}
