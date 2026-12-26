package org.gastronomica;

import java.util.Arrays;
import java.util.Objects;

import static java.lang.StrictMath.*;

/**
 * Reduced radial heat exchange between two vertical porous slabs. Face areas
 * represent a central disk and an outer annulus. A single owner must control
 * both objects throughout the call. See docs/rim.md for assumptions and checks.
 */
public final class RimCoupling {
    private static final int MAX_STEPS = 10_000_000;

    private RimCoupling() {}

    /**
     * Advance both samples transactionally over the same interval. Axial boundaries
     * and drains always follow material faces. Turning controls overlap alignment only.
     * The outer cylindrical wall transfers sensible heat without transferring water.
     *
     * @param core inner disk, a slab whose face area is the disk area in m²
     * @param rim separate slab whose face area is just the annulus area in m²
     * @param seconds simulated duration in s
     * @param low common low-coordinate face boundary
     * @param high common high-coordinate face boundary
     * @param drainLow enable drainage on both low faces
     * @param drainHigh enable drainage on both high faces
     * @param turned align high faces when true, low faces otherwise
     * @param edgeAirC external air temperature in °C
     * @param edgeH lateral convection coefficient in W/(m² K), zero for insulation
     */
    public static void advance(PorousFood core, PorousFood rim, double seconds,
                               Boundary low, Boundary high, boolean drainLow, boolean drainHigh,
                               boolean turned, double edgeAirC, double edgeH) {
        Objects.requireNonNull(low);
        Objects.requireNonNull(high);
        if (core == rim || core.grid.kind() != Geometry.Kind.SLAB || rim.grid.kind() != Geometry.Kind.SLAB)
            throw new IllegalArgumentException("Expected two distinct vertical slabs");
        if (core.totals.seconds != rim.totals.seconds)
            throw new IllegalArgumentException("Disk and annulus clocks differ");
        Checks.range("seconds", seconds, 0, 1e12 - core.totals.seconds);
        Checks.range("edge air °C", edgeAirC, 0, 350);
        Checks.range("edge h W/m²K", edgeH, 0, 1e6);
        if (seconds == 0) return;
        if (core.totals.seconds + seconds == core.totals.seconds)
            throw new IllegalArgumentException("Duration below clock precision");
        // Whole-second windows make replay with one call per Lab tick reproducible.
        double maxStep = min(1, min(core.parameters.maxStepSeconds(), rim.parameters.maxStepSeconds()));
        if (seconds > MAX_STEPS * maxStep)
            throw new IllegalArgumentException("Too many coupled steps");
        Zone a = new Zone(core.copy());
        Zone b = new Zone(rim.copy());
        int count = 0;
        for (int window = 0; window < seconds; window++) {
            double duration = min(1, seconds - window);
            int parts = (int) ceil(duration / maxStep);
            for (int part = 0; part < parts; part++) {
                double left = duration / parts;
                while (left > 0) {
                    double dt = min(left, assemble(a, b, turned, edgeAirC, edgeH));
                    if (++count > MAX_STEPS || !(dt > 0 && left - dt < left))
                        throw new IllegalArgumentException("Coupled step count or stability limit exceeded");
                    a.sample.forcedStep(dt, low, high, drainLow, drainHigh, a.link, a.edge);
                    b.sample.forcedStep(dt, low, high, drainLow, drainHigh, b.link, b.edge);
                    left -= dt;
                }
            }
        }
        a.finish(core, seconds);
        b.finish(rim, seconds);
        core.adopt(a.sample);
        rim.adopt(b.sample);
    }

    private static double assemble(Zone a, Zone b, boolean turned, double air, double h) {
        a.reset();
        b.reset();
        Geometry disk = a.sample.grid, ring = b.sample.grid;
        double r = sqrt(disk.scale() / PI);
        double outer = sqrt((disk.scale() + ring.scale()) / PI);
        // Area-weighted mean radii. Factor expressions to retain thin annulus precision.
        double width = ring.scale() / (PI * (outer + r));
        double fromInner = width * (r + 2 * outer) / (3 * (r + outer));
        double fromOuter = width * (2 * r + outer) / (3 * (r + outer));

        // Merge the two sorted face sequences, measured from the supporting plane.
        int shift = turned ? -1 : 1;
        int i = turned ? disk.cells() - 1 : 0, j = turned ? ring.cells() - 1 : 0;
        double z = 0;
        while (i >= 0 && i < disk.cells() && j >= 0 && j < ring.cells()) {
            double topA = turned ? disk.lengthM() - disk.faceM(i) : disk.faceM(i + 1);
            double topB = turned ? ring.lengthM() - ring.faceM(j) : ring.faceM(j + 1);
            double end = min(topA, topB);
            double g = PorousSolver.conductance(2 * PI * r * (end - z), r / 3, a.k[i], fromInner, b.k[j]);
            double watts = g * (b.sample.cells[j].temperatureC - a.sample.cells[i].temperatureC);
            a.link[i] += watts;
            b.link[j] -= watts;
            a.sumG[i] += g;
            b.sumG[j] += g;
            z = end;
            if (topA <= end) i += shift;
            if (topB <= end) j += shift;
        }
        if (h > 0) {
            for (int layer = 0; layer < ring.cells(); layer++) {
                double g = 2 * PI * outer * ring.widthM(layer) / (fromOuter / b.k[layer] + 1 / h);
                b.edge[layer] = g * (air - b.sample.cells[layer].temperatureC);
                b.sumG[layer] += g;
            }
        }
        return min(a.limit(), b.limit());
    }

    private static final class Zone {
        final PorousFood sample;
        final double[] k, link, edge, sumG;

        Zone(PorousFood sample) {
            this.sample = sample;
            int n = sample.cells.length;
            k = new double[n];
            link = new double[n];
            edge = new double[n];
            sumG = new double[n];
        }

        void reset() {
            Arrays.fill(link, 0);
            Arrays.fill(sumG, 0);
            // The core edge stays zero. A convective annulus overwrites every entry.
            for (int i = 0; i < k.length; i++)
                k[i] = sample.transport.conductivity(sample.cells[i], sample.grid.volumeM3(i));
        }

        double limit() {
            double dt = Double.POSITIVE_INFINITY;
            for (int i = 0; i < k.length; i++)
                if (sumG[i] > 0) dt = min(dt, .45 * sample.cells[i].heatCapacity() / sumG[i]);
            return dt;
        }

        void finish(PorousFood original, double seconds) {
            sample.totals.seconds = original.totals.seconds + seconds;
            for (int i = 0; i < sample.cells.length; i++)
                sample.cells[i].seconds = original.cells[i].seconds + seconds;
            sample.validate();
        }
    }
}
