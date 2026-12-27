package org.gastronomica.forming;

import org.gastronomica.Mixture;
import org.gastronomica.Observation;
import static java.lang.StrictMath.*;

/**
 * A constrained strip of homogeneous material at fixed width. The gap is a boundary
 * condition. Length follows from volume. The single Maxwell mode stores stress
 * divided by the unknown elastic scale. It is diagnostic, never a force estimate.
 * All methods return detached branches and leave their inputs untouched.
 */
public final class Sheet {
    public record Cut(Sheet piece, Sheet remainder) {}
    private final Mixture matter;
    private final double width, thickness, strain, memory, tau;

    public Sheet(Mixture load, double widthM, double thicknessM, double halfLifeS) {
        this(load.copy(), widthM, thicknessM, 0, 0, halfLifeS / log(2));
    }

    private Sheet(Mixture load, double width, double h, double strain, double memory, double tau) {
        if (!(width > 0 && h > 0 && tau > 0 && Double.isFinite(width+h+tau+memory+strain)))
            throw new IllegalArgumentException("Invalid width, thickness, time or history");
        matter = load;
        this.width = width;
        thickness = h;
        this.strain = strain;
        this.memory = memory;
        this.tau = tau;
        if (!(lengthM()>0 && Double.isFinite(lengthM())))
            throw new IllegalArgumentException("No finite sheet volume");
    }

    public Mixture material() { return matter.copy(); }
    public Observation food() { return matter.observe(); }
    public double widthM() { return width; }
    public double thicknessM() { return thickness; }
    public double lengthM() { return food().volumeM3() / (width * thickness); }
    public double logStrain() { return strain; }
    public double normalizedStress() { return memory; }
    public double halfLifeS() { return tau * log(2); }

    /** Advance under a constant logarithmic strain rate, or hold the present gap to relax. */
    public Sheet press(double gapM, double seconds) {
        if (!(gapM > 0 && gapM <= thickness && seconds > 0 && Double.isFinite(seconds)))
            throw new IllegalArgumentException("A positive compression gap and duration are required");
        double increment = log(thickness / gapM);
        double r = seconds / tau;
        double ramp = r == 0 ? 1 : -expm1(-r)/r;
        Mixture next = matter.copy().rest(seconds);
        if (abs(next.observe().volumeM3() / food().volumeM3() - 1) > 1e-10)
            throw new IllegalArgumentException("Sheet forming assumes constant packed volume");
        return new Sheet(next, width, gapM, strain+increment, memory*exp(-r)+increment*ramp, tau);
    }

    /** Make an ideal transverse cut. A real blade can also squeeze liquid out of the cut. */
    public Cut cut(double lengthM) {
        double fraction = lengthM/lengthM();
        if (!(fraction > 0 && fraction < 1)) throw new IllegalArgumentException("Cut must be internal");
        Mixture tail = material();
        Mixture front = tail.split(fraction);
        return new Cut(new Sheet(front,width,thickness,strain,memory,tau),
                       new Sheet(tail,width,thickness,strain,memory,tau));
    }
}
