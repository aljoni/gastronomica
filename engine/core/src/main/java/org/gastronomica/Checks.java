package org.gastronomica;

final class Checks {
    private Checks() {}

    static double range(String name, double value, double min, double max) {
        if (!(value >= min && value <= max)) {
            throw new IllegalArgumentException(name + " must be in [" + min + ", " + max + "], got " + value);
        }
        return value;
    }

    static double unit(double value) {
        return Math.clamp(value, 0.0, 1.0);
    }
}
