package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;

/**
 * Water diffusivity at 60 °C and activation energy govern the effective liquid flux.
 * A positive conductivity replaces the composition model. Disable transformations for
 * passive materials and numerical benchmarks. See docs/transport.md for validity limits.
 */
public record Transport(double diffusivity60M2PerS, double activationJPerMol,
                        double conductivityWPerMK, boolean transformations) {
    public Transport {
        Checks.range("diffusivity60M2PerS", diffusivity60M2PerS, 0, 1e-7);
        Checks.range("activationJPerMol", activationJPerMol, 0, 80000);
        Checks.range("conductivityWPerMK", conductivityWPerMK, 0, 20);
    }

    public static Transport defaults() { return new Transport(1e-9, 25000, 0, true); }

    double diffusion(double c) {
        return diffusivity60M2PerS * exp(activationJPerMol / 8.314462618 *
                (1 / 333.15 - 1 / (273.15 + clamp(c, 0, 100))));
    }

    // Choi–Okos constituent polynomials. Nominal constituent densities, parallel
    // condensed paths and a Maxwell correction for unresolved gas-filled space.
    double conductivity(Batch b, double volume) {
        if (conductivityWPerMK > 0) return conductivityWPerMK;
        double t = clamp(b.temperatureC, 0, 150);
        double water = b.kg(WATER) / 997;
        double protein = b.kg(PROTEIN) / 1330;
        double lipid = b.kg(FAT) / 925;
        double other = (b.kg(STARCH) + b.kg(FIBRE) + b.kg(GLUCOSE) + b.kg(SUCROSE)
                + b.kg(LACTOSE) + b.kg(MINERALS) + b.kg(SALT) + b.kg(OTHER)
                + b.kg(CARAMEL) + b.kg(MAILLARD) + b.kg(ETHANOL)) / 1550;
        double condensed = water + protein + lipid + other;
        double k = (water * (.57109 + t * (.0017625 - 6.7036e-6 * t))
                + protein * (.17881 + t * (.0011958 - 2.7178e-6 * t))
                + lipid * (.18071 - t * (.00027604 + 1.7749e-7 * t))
                + other * (.20141 + t * (.0013874 - 4.3312e-6 * t))) / condensed;
        double voids = max(0, 1 - condensed / volume);
        double air = .026;
        double contrast = voids * (air - k);
        return k * (air + 2 * k + 2 * contrast) / (air + 2 * k - contrast);
    }
}
