package org.gastronomica;

/**
 * One-sided instantaneous temperature reconstruction (slabs). The supplied boundary is the
 * current thermal condition, including any turn. Film evaporation and venting act on the cell.
 * The reconstructed value is neither a new storage node nor a fine-grid surface measurement.
 */
public record ThermalProbe(double temperatureC, double inwardWPerM2, double cellTemperatureC,
                           double halfCellResistanceM2KPerW) {
    public static ThermalProbe surface(MoistureProfile p, boolean high, Boundary boundary) {
        Geometry g = p.geometry();
        if (g.kind() != Geometry.Kind.SLAB) throw new IllegalArgumentException("Probe requires a slab");
        int i = high ? g.cells() - 1 : 0;
        var c = p.cells().get(i);
        double t = c.food().temperatureC();
        double r = g.widthM(i) / (2 * c.conductivityWPerMK());
        double rad = radiation(boundary, t);
        double h = boundary.convectionWPerM2K();
        double q = (h * (boundary.airC() - t) + rad * (boundary.radiantC() - t)
                + boundary.fluxWPerM2()) / (1 + r * (h + rad));
        return new ThermalProbe(t + r * q, q, t, r);
    }

    static double radiation(Boundary f, double t) {
        double wall = f.radiantC() + 273.15, surface = t + 273.15;
        return f.emissivity() * 5.670374419e-8 * (wall + surface) * (wall * wall + surface * surface);
    }

    /** Linear interpolation from A at x = 0 to B at the current thickness, in metres. */
    public static double atM(MoistureProfile p, double x, Boundary low, Boundary high) {
        var g = p.geometry();
        if (g.kind() != Geometry.Kind.SLAB) throw new IllegalArgumentException("Probe requires a slab");
        Checks.range("depth m", x, 0, g.lengthM());
        int i = 0;
        while (i < g.cells() && x > g.centerM(i)) i++;
        double l = i == 0 ? 0 : g.centerM(i - 1);
        double r = i == g.cells() ? g.lengthM() : g.centerM(i);
        double a = i == 0 ? surface(p, false, low).temperatureC() : p.cells().get(i - 1).food().temperatureC();
        double b = i == g.cells() ? surface(p, true, high).temperatureC() : p.cells().get(i).food().temperatureC();
        return a + (x - l) / (r - l) * (b - a);
    }
}
