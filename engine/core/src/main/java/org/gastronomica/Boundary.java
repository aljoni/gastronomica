package org.gastronomica;

/**
 * Spatial boundary per unit area. The vapour partial pressure is in Pa.
 * Use either a grey radiative enclosure or a known absorbed net flux.
 * Nonzero mass transfer opens a vent path for steam. PorousFood supports
 * signed vapour exchange. SpatialFood supports evaporation only.
 */
public record Boundary(double airC, double convectionWPerM2K, double radiantC, double emissivity,
                       double transferMPerS, double vaporPa, double fluxWPerM2) {
    public Boundary {
        Checks.range("airC", airC, 0, 350);
        Checks.range("convectionWPerM2K", convectionWPerM2K, 0, 1e6);
        Checks.range("radiantC", radiantC, 0, 350);
        Checks.range("emissivity", emissivity, 0, 1);
        Checks.range("transferMPerS", transferMPerS, 0, 1);
        Checks.range("vaporPa", vaporPa, 0, 101325);
        Checks.range("fluxWPerM2", fluxWPerM2, 0, 1e5);
        if (fluxWPerM2 > 0 && emissivity > 0) throw new IllegalArgumentException("Use flux or emissivity");
    }

    public static Boundary insulated() { return contact(0, 0); }

    /** Heat transfer without water exchange, e.g. an impermeable pan. */
    public static Boundary contact(double temperatureC, double coefficientWPerM2K) {
        return new Boundary(temperatureC, coefficientWPerM2K, 0, 0, 0, 0, 0);
    }

    /** Same air and radiant temperatures. */
    public static Boundary air(double temperatureC, double h, double emissivity, double transferMPerS,
                               double vaporPa) {
        return new Boundary(temperatureC, h, temperatureC, emissivity, transferMPerS, vaporPa, 0);
    }

    boolean inactive() {
        return convectionWPerM2K == 0 && emissivity == 0 && fluxWPerM2 == 0 && transferMPerS == 0;
    }
}
