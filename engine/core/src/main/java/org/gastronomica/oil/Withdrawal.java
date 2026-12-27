package org.gastronomica.oil;

import static java.lang.StrictMath.pow;
import static java.lang.StrictMath.sqrt;

/**
 * Smooth, fully wetted, impermeable vertical plate in a Newtonian fluid.
 * Coating assumes steady withdrawal from a bath. Subsequent gravity drainage
 * assumes a stationary, initially uniform film, constant properties, a free
 * surface without shear, no supply from above and no edge retention.
 * Roughness, pores, drop detachment and lift from a horizontal pan are outside
 * this limit. The caller owns the actual material and its enthalpy.
 */
public final class Withdrawal {
    private static final double G = 9.80665;

    private Withdrawal() {}

    /** Landau–Levich–Derjaguin film in metres, using oil–gas tension in N/m.
     * Rejects capillary number at or above 0.01 and capillary-length Weber
     * number at or above unity. These screens cannot establish full wetting.
     */
    public static double thicknessM(double densityKgM3, double viscosityPaS, double tensionNm, double speedMS) {
        fluid(densityKgM3, viscosityPaS);
        positive("tension N/m", tensionNm);
        nonnegative("withdrawal speed m/s", speedMS);
        if (speedMS == 0) return 0;
        double ca = viscosityPaS * speedMS / tensionNm;
        double capillaryM = sqrt(tensionNm / (densityKgM3 * G));
        positive("capillary length", capillaryM);
        double we = speedMS * speedMS / (G * capillaryM);
        if (!(ca > 0 && ca < .01 && we < 1))
            throw new IllegalArgumentException("Outside slow withdrawal regime");
        return positive("film thickness", .944 * capillaryM * pow(ca, 2.0 / 3));
    }

    /** Jeffreys film thickness at x metres below the upper edge after the plate stops.
     * At time zero the entire film has its initial thickness, including the top.
     */
    public static double localM(double densityKgM3, double viscosityPaS, double initialM,
                                double xM, double seconds) {
        fluid(densityKgM3, viscosityPaS);
        nonnegative("initial thickness m", initialM);
        nonnegative("distance below top m", xM);
        nonnegative("elapsed seconds", seconds);
        if (seconds == 0 || initialM == 0) return initialM;
        if (xM == 0) return 0;
        double z = frontRatio(densityKgM3, viscosityPaS, initialM, xM, seconds);
        return z <= 1 ? initialM : initialM / sqrt(z);
    }

    /** Fraction of the initial film mass remaining on a constant-width vertical strip.
     * Supply positive initial thickness and total elapsed time since stopping.
     * A drained profile is nonuniform, so restarting from its mean gives a different flow.
     */
    public static double remainingFraction(double densityKgM3, double viscosityPaS, double initialM,
                                            double lengthM, double seconds) {
        fluid(densityKgM3, viscosityPaS);
        positive("initial thickness m", initialM);
        positive("strip length m", lengthM);
        nonnegative("elapsed seconds", seconds);
        if (seconds == 0) return 1;
        double z = frontRatio(densityKgM3, viscosityPaS, initialM, lengthM, seconds);
        // Integrate the square-root profile down to the front and the plateau below it.
        return z <= 1 ? 1 - z / 3 : 2 / (3 * sqrt(z));
    }

    private static double frontRatio(double density, double viscosity, double h, double x, double seconds) {
        return positive("drainage front ratio", density * G * h * h * seconds / (viscosity * x));
    }

    private static void fluid(double density, double viscosity) {
        positive("density kg/m³", density);
        positive("dynamic viscosity Pa s", viscosity);
    }

    private static double positive(String name, double x) {
        if (!(x > 0 && Double.isFinite(x))) throw new IllegalArgumentException("Expected positive finite " + name);
        return x;
    }

    private static void nonnegative(String name, double x) {
        if (!(x >= 0 && Double.isFinite(x))) throw new IllegalArgumentException("Expected nonnegative finite " + name);
    }
}
