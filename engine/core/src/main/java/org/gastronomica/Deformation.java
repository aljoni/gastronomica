package org.gastronomica;

import java.util.ArrayList;

/**
 * Partial-volume model for a free or laterally restrained porous slab.
 * Each kg of local water loss removes collapse / 1000 cubic metres of material volume.
 * The face area ratio equals the total volume ratio raised to areaExponent.
 * Both parameters are dimensionless scenario inputs, not measured universal constants.
 * The material coordinate follows the dry skeleton. See docs/deformation.md.
 */
public record Deformation(double collapse, double areaExponent) {
    public Deformation {
        Checks.range("collapse", collapse, 0, 1);
        Checks.range("area exponent", areaExponent, 0, 1);
    }

    public static Deformation fixed() { return new Deformation(0, 0); }
    public static Deformation isotropic(double fraction) { return new Deformation(fraction, 2.0 / 3); }
    public static Deformation pinned(double fraction) { return new Deformation(fraction, 0); }

    /** Ratio relative to the reference volume. Water change is signed, in kg. */
    public double volumeRatio(double referenceM3, double waterChangeKg) {
        Checks.range("reference volume", referenceM3, Double.MIN_NORMAL, 1e9);
        double ratio = 1 + collapse * waterChangeKg / (1000 * referenceM3);
        if (!(ratio > 0 && Double.isFinite(ratio))) throw new IllegalArgumentException("Degenerate volume");
        return ratio;
    }

    Geometry update(Geometry reference, double[] initialWater, Batch[] cells) {
        if (collapse == 0) return reference;
        if (reference.kind() != Geometry.Kind.SLAB) throw new IllegalArgumentException("Only slabs can deform");
        int n = reference.cells();
        double total = 0;
        var edges = new ArrayList<Double>(n + 1);
        edges.add(0.0);
        for (int i = 0; i < n; i++) {
            double v = reference.volumeM3(i);
            double w0 = initialWater[i];
            // Require positive skeleton volume even at zero water. No artificial water or thickness floor.
            Checks.range("initial water kg", w0, 0, 3000 * v * (1 + 1e-12));
            volumeRatio(v, -w0);
            total += v * volumeRatio(v, cells[i].kg(Component.WATER) - w0);
            edges.add(total);
        }
        double area = reference.scale() * StrictMath.pow(total / reference.volumeM3(), areaExponent);
        for (int i = 1; i <= n; i++) edges.set(i, edges.get(i) / area);
        return new Geometry(Geometry.Kind.SLAB, total / area, area, n, edges);
    }
}
