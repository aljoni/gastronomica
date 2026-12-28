package org.gastronomica;

import java.util.List;
import java.util.Objects;

/**
 * One monotone heating path. A fat-specific calorimetric curve accounts for
 * transition energy, separately from an assay of the crystalline fraction.
 * The lower endpoint is the specific enthalpy datum. No state is released.
 * This does not select a law from the descriptive ingredient name.
 */
public final class LipidHeating {
    /** Cumulative excess heat in J/kg of lipid. The first value must be zero. */
    public record Knot(double temperatureC, double solidFraction, double transitionJPerKgFat) {
        public Knot {
            Checks.range("temperature C", temperatureC, 0, 100);
            Checks.range("solid fraction of lipid", solidFraction, 0, 1);
            Checks.range("transition energy", transitionJPerKgFat, 0, Double.MAX_VALUE);
        }
    }

    /** Phase fractions are on a lipid basis. Both energies are on a whole-food basis. */
    public record Point(double temperatureC, double solidFraction, double sensibleJPerKg,
                        double transitionJPerKg) {
        public double liquidFraction() { return 1 - solidFraction; }
        public double enthalpyJPerKg() { return sensibleJPerKg + transitionJPerKg; }
    }

    public static final String VERSION = "lipid-heating/1";
    private final Ingredient material;
    private final String path;
    private final List<Knot> knots;
    private final double[] energies;
    private final double cp;
    private final double fat;

    public LipidHeating(Ingredient material, String path, List<Knot> knots) {
        this.material = Objects.requireNonNull(material);
        if (path == null || path.isBlank()) throw new IllegalArgumentException("Missing curve version");
        this.path = path;
        this.knots = List.copyOf(knots);
        cp = material.specificHeatJPerKgK();
        fat = material.fraction(Component.FAT);
        if (this.knots.size() < 2 || this.knots.get(0).transitionJPerKgFat() != 0)
            throw new IllegalArgumentException("Need at least two knots and a zero energy datum");
        energies = new double[this.knots.size()];
        for (int i = 1; i < energies.length; i++) {
            Knot a = this.knots.get(i - 1), b = this.knots.get(i);
            energies[i] = cp * (b.temperatureC - minC()) + fat * b.transitionJPerKgFat;
            if (a.temperatureC >= b.temperatureC || a.solidFraction < b.solidFraction
                    || a.transitionJPerKgFat > b.transitionJPerKgFat
                    || !Double.isFinite(energies[i]) || energies[i] <= energies[i - 1])
                throw new IllegalArgumentException("Invalid heating interval ending at knot " + i);
        }
    }

    public Ingredient material() { return material; }
    public String path() { return path; }
    public List<Knot> knots() { return knots; }
    public double minC() { return knots.getFirst().temperatureC; }
    public double maxC() { return knots.getLast().temperatureC; }
    public double maxJPerKg() { return energies[energies.length - 1]; }

    private static double interpolate(double a, double b, double u) {
        return u <= 0.5 ? a + (b - a) * u : b + (a - b) * (1 - u);
    }

    public Point at(double c) {
        Checks.range("temperature C", c, minC(), maxC());
        int i = 1;
        while (c > knots.get(i).temperatureC) i++;
        Knot a = knots.get(i - 1), b = knots.get(i);
        double u = (c - a.temperatureC) / (b.temperatureC - a.temperatureC);
        return new Point(c, interpolate(a.solidFraction, b.solidFraction, u), cp * (c - minC()),
                fat * interpolate(a.transitionJPerKgFat, b.transitionJPerKgFat, u));
    }

    /** Invert the tabulation, with no extrapolation. Not a crystallisation model. */
    public double temperatureC(double jPerKg) {
        Checks.range("enthalpy J/kg", jPerKg, 0, maxJPerKg());
        int i = 1;
        while (jPerKg > energies[i]) i++;
        double u = (jPerKg - energies[i - 1]) / (energies[i] - energies[i - 1]);
        return interpolate(knots.get(i - 1).temperatureC, knots.get(i).temperatureC, u);
    }

    // Subtract energies *before* converting to degrees. Rounding both states
    // to absolute temperatures first can erase a one-ulp interior gradient.
    // Inputs are admitted specific enthalpies in [0,maxJPerKg()].
    double differenceK(double left, double right) {
        if (left == right) return 0;
        double hi = Math.max(left, right);
        double lo = Math.min(left, right);
        double rise = 0;
        for (int i = 1; i < energies.length && lo < hi; i++) {
            if (energies[i] <= lo) continue;
            double end = Math.min(hi, energies[i]);
            double slope = (knots.get(i).temperatureC - knots.get(i-1).temperatureC)
                    / (energies[i] - energies[i-1]);
            rise += (end - lo) * slope;
            lo = end;
        }
        return left > right ? rise : -rise;
    }

    /** Adiabatic heating of a closed uniform specimen by a specified energy input. */
    public Point heated(double initialC, double massKg, double heatJ) {
        Checks.range("mass kg", massKg, Double.MIN_NORMAL, Double.MAX_VALUE);
        Checks.range("heat supplied J", heatJ, 0, Double.MAX_VALUE);
        var start = at(initialC);
        if (heatJ == 0) return start;
        double available = massKg * (maxJPerKg() - start.enthalpyJPerKg());
        if (heatJ > available) throw new IllegalArgumentException("Heat exceeds path capacity");
        // Preserve an exactly specified endpoint despite roundoff in the inverse division.
        if (heatJ == available) return at(maxC());
        double h = start.enthalpyJPerKg() + heatJ / massKg;
        if (h <= start.enthalpyJPerKg() || h >= maxJPerKg())
            throw new ArithmeticException("Heat increment unresolved at enthalpy precision");
        double c = temperatureC(h);
        if (c <= initialC || c >= maxC())
            throw new ArithmeticException("Heat increment unresolved at temperature precision");
        return at(c);
    }
}
