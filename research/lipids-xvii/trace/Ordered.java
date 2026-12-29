package org.gastronomica.research;

import static java.lang.Math.*;
import static org.gastronomica.research.Mixture.require;

/**
 * One-dimensional periodic, incompressible, co-moving passive origins.
 * A face pointer locates a cut in an immutable sequence of carrier parcels.
 * All carrier widths and signed transfers use exact integer mass ticks.
 */
final class Ordered {
    private final long[] cut, next;
    private final long total;

    Ordered(long[] initial) {
        require(initial.length > 1);
        cut = new long[initial.length];
        next = new long[initial.length];
        long sum = 0;
        for (int i = 0; i < initial.length; i++) {
            require(initial[i] > 0);
            cut[i] = sum;
            sum = addExact(sum, initial[i]);
        }
        total = sum;
    }

    private long span(long[] edges, int i) {
        int j = (i+1) % cut.length;
        return floorMod(edges[j]-edges[i], total);
    }

    // flux[i] crosses the right face of i. Reject excessive withdrawal at either end.
    void advance(long[] flux, long[] expected) {
        int n = cut.length;
        require(flux.length == n && expected.length == n);
        for (int i = 0; i < n; i++) {
            long left = flux[(i+n-1)%n];
            require(left > -total && left < total);
            if (subtractExact(max(0,flux[i]), min(0,left)) > span(cut,i))
                throw new IllegalArgumentException("Donor exceeded at cell "+i);
            next[i] = floorMod(subtractExact(cut[i],left),total);
        }
        long occupied = 0;
        for (int i = 0; i < n; i++) {
            long width = span(next,i);
            require(width > 0 && width == expected[i]);
            occupied = addExact(occupied,width);
        }
        require(occupied == total);
        System.arraycopy(next,0,cut,0,n);
    }

    /** These are projected observations, insufficient for continuation. */
    record View(double[][] mean, double[][] lower, double[][] upper) {}

    // Input bounds delimit one full circuit in material order starting at zero.
    // share[k][p] is the mean fraction of origin k over source parcel p.
    // View values returned in user mass units.
    View observe(long[] bounds, double[][] share, long unit) {
        int n = cut.length, kMax = share.length;
        require(kMax > 0 && unit > 0 && bounds.length > 1);
        require(bounds[0] == 0 && bounds[bounds.length-1] == total);
        for (double[] f : share) require(f.length+1 == bounds.length);
        for (int p = 0; p+1 < bounds.length; p++) {
            require(bounds[p+1] > bounds[p]);
            double sum = 0;
            for (double[] f : share) {
                require(f[p] >= 0 && f[p] <= 1);
                sum += f[p];
            }
            require(abs(sum-1) < 1e-12);
        }
        var view = new View(new double[kMax][n],new double[kMax][n],new double[kMax][n]);
        int p = 0;
        while (bounds[p+1] <= cut[0]) p++;
        long walked = 0;
        for (int i = 0; i < n; i++) {
            long x = cut[i], left = span(cut,i);
            while (left > 0) {
                require(x >= bounds[p] && x < bounds[p+1]);
                long width = bounds[p+1]-bounds[p], take = min(left,bounds[p+1]-x);
                for (int k = 0; k < kMax; k++) {
                    double f = share[k][p], all = f*width;
                    view.mean[k][i] += (f*take)/unit;
                    // Sharp marginal limits for unknown ordering within the source parcel.
                    view.lower[k][i] += max(0,all-(width-take))/unit;
                    view.upper[k][i] += min(all,take)/unit;
                }
                walked += take;
                left -= take;
                x += take;
                if (x == bounds[p+1]) p++;
                if (x == total) { p = 0; x = 0; }
            }
            require(x == cut[(i+1)%n]);
        }
        require(walked == total);
        return view;
    }
}
