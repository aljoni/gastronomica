package org.gastronomica;

import java.util.ArrayList;
import static java.lang.StrictMath.max;
import static org.gastronomica.Component.*;
import static org.gastronomica.Checks.range;

/**
 * Material-coordinate volume increment at constant atmospheric pressure.
 * Thermal junctions progressively lock the geometry at which they formed.
 * Gas and liquid masses continue to belong exclusively to the cell's Batch.
 */
final class Aeration {
    final double[] volume, set;
    private final double[] mobile;

    Aeration(Geometry reference, Batch[] cells) {
        if (reference.kind() != Geometry.Kind.SLAB)
            throw new IllegalArgumentException("Aeration requires a slab");
        volume = new double[cells.length];
        set = new double[cells.length];
        mobile = new double[cells.length];
        for (int i = 0; i < cells.length; i++) {
            volume[i] = reference.volumeM3(i);
            set[i] = MaterialState.thermalGel(cells[i]);
            mobile[i] = mobileVolume(cells[i]);
        }
    }

    private Aeration(Aeration source) {
        volume = source.volume.clone();
        set = source.set.clone();
        mobile = source.mobile.clone();
    }

    Aeration copy() { return new Aeration(this); }

    void check() {
        for (int i = 0; i < volume.length; i++) {
            range("setting fraction", set[i], 0, 1);
            // This quantity cannot decrease as junctions form. It is the minimum
            // load-bearing volume were all mobile gas and water subsequently lost.
            if (!(volume[i] > (1 - set[i]) * mobile[i]))
                throw new IllegalArgumentException("Insufficient matrix volume for aeration at cell " + i);
        }
    }

    private static double mobileVolume(Batch b) {
        double water = b.kg(WATER);
        double bubbles = max(0, b.kg(CO2) - GasRetention.saturationKg(water, b.temperatureC));
        return water / 1000 + bubbles * GasRetention.specificGasVolume(b.temperatureC);
    }

    Geometry update(Geometry reference, Batch[] cells) {
        for (int i = 0; i < cells.length; i++) {
            double next = max(set[i], MaterialState.thermalGel(cells[i]));
            double free = mobileVolume(cells[i]);
            // Trapezoidal integration of the still-compliant fraction over the increment.
            volume[i] += (1 - .5 * (set[i] + next)) * (free - mobile[i]);
            set[i] = next;
            mobile[i] = free;
        }
        return geometry(reference);
    }

    Geometry geometry(Geometry reference) {
        var edges = new ArrayList<Double>(volume.length + 1);
        double total = 0;
        edges.add(total);
        for (double v : volume) {
            total += v / reference.scale();
            edges.add(total);
        }
        return new Geometry(Geometry.Kind.SLAB, total, reference.scale(), volume.length, edges);
    }
}
