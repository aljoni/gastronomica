package org.gastronomica;

/**
 * Two parallel paths to one surface, each covering part of the face.
 * Reconstruct signed energies from the actual time-integrated face flux.
 * The wet path represents conduction from the middle of a well-mixed film.
 * Both h values are independently specified per unit path area, in W/(m² K).
 */
public final class FilmContact {
    private final double wet, total, filmC;
    private final Boundary boundary;

    public FilmContact(double panC, double filmC, double coverage, double thicknessM,
                       double conductivityWPerMK, double dryH, double wetContactH) {
        Checks.range("coverage", coverage, 0, 1);
        Checks.range("pan °C", panC, 0, 350);
        Checks.range("film °C", filmC, 0, 350);
        Checks.range("film thickness m", thicknessM, 0, 1);
        Checks.range("conductivity", conductivityWPerMK, 1e-6, 1e3);
        Checks.range("dry coefficient", dryH, 0, 1e6);
        Checks.range("wet coefficient", wetContactH, 0, 1e6);
        this.filmC = filmC;
        wet = coverage * wetContactH / (1 + wetContactH * .5 * thicknessM / conductivityWPerMK);
        double dry = (1 - coverage) * dryH;
        total = dry + wet;
        double effective = wet == 0 ? panC : dry == 0 ? filmC : panC + (filmC - panC) * (wet / total);
        boundary = Boundary.contact(effective, total);
    }

    public Boundary boundary() { return boundary; }

    /** Area-weighted coefficient of just the wet path, W/(m² K). */
    public double wetH() { return wet; }

    /** Apply only to differences across a step under this exact boundary.
     * Positive means heat leaves the medium and enters the food. */
    public double fromFilmJ(PorousFood.FaceTraffic before, PorousFood.FaceTraffic after) {
        double areaTime = Checks.range("integrated area", after.areaSecondsM2() - before.areaSecondsM2(), 0, 1e24);
        if (wet == 0) return 0;
        return (after.heatJ() - before.heatJ()) * (wet / total)
                + wet * (filmC - boundary.airC()) * areaTime;
    }
}
