package org.gastronomica;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

import static org.gastronomica.Component.*;

/**
 * Immutable material definition. Only {@code fractions} supplies mass. All other
 * fields describe the material already in those pools. See docs/ingredients.md.
 *
 * @param id unique lowercase identifier using letters, numbers, underscore or hyphen
 * @param fractions kg of each input pool per kg of ingredient, sum one within 1e-12
 * @param glutenFraction fraction of protein capable of gluten formation
 * @param yeastFraction kg of active dry yeast equivalent per kg of ingredient
 * @param emulsifierFraction effective kg of emulsifier per kg of ingredient
 * @param ph nominal pH when hydrated
 * @param bufferCapacity effective buffer capacity, mol per kg per pH unit
 * @param particleSizeM characteristic particle diameter in metres
 * @param densityKgM3 apparent material density in kg per cubic metre
 * @param umami relative savoury intensity from zero to one
 * @param fatMeltC effective melting temperature of lipid in degrees Celsius
 * @param coagulableFraction heat-sensitive fraction of protein, may include gluten
 * @param denaturationC reference temperature for protein denaturation in degrees Celsius
 */
public record Ingredient(
        String id, Map<Component, Double> fractions, double glutenFraction, double yeastFraction,
        double emulsifierFraction, double ph, double bufferCapacity, double particleSizeM,
        double densityKgM3, double umami, double fatMeltC, double coagulableFraction,
        double denaturationC) {
    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_-]{0,63}");
    private static final double TOLERANCE = 1e-12;

    /** Validates all fields and copies the input composition in component order. */
    public Ingredient {
        if (id == null || !ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Invalid ingredient id '" + id + "', expected " + ID);
        }
        var pools = new EnumMap<Component, Double>(Component.class);
        pools.putAll(Objects.requireNonNull(fractions, "fractions"));
        double total = 0;
        for (var entry : pools.entrySet()) {
            Component c = entry.getKey();
            if (!c.isInput()) {
                throw new IllegalArgumentException(id + ": " + c + " is reserved for processing");
            }
            double f = Objects.requireNonNull(entry.getValue(), c.name());
            Checks.range(c.name(), f, 0, 1);
            total += f;
        }
        if (Math.abs(total - 1) > TOLERANCE) {
            throw new IllegalArgumentException(id + ": mass fractions must sum to 1, got " + total);
        }
        for (Component c : Component.values()) {
            if (c.isInput()) pools.put(c, pools.getOrDefault(c, 0.0) / total);
        }
        fractions = Collections.unmodifiableMap(pools);

        double protein = pools.get(PROTEIN);
        double lipid = pools.get(FAT);
        Checks.range("glutenFraction", glutenFraction, 0, protein > 0 ? 1 : 0);
        Checks.range("coagulableFraction", coagulableFraction, 0, protein > 0 ? 1 : 0);
        Checks.range("yeastFraction", yeastFraction, 0, 1);
        if (yeastFraction > 0 && (protein == 0
                || yeastFraction > 1 - pools.get(WATER) + TOLERANCE)) {
            throw new IllegalArgumentException(id + ": yeast requires protein and sufficient dry mass");
        }
        Checks.range("emulsifierFraction", emulsifierFraction, 0, 1);
        if (emulsifierFraction > protein + lipid + TOLERANCE) {
            throw new IllegalArgumentException(id + ": emulsifier exceeds protein and lipid mass");
        }
        Checks.range("ph", ph, 0, 14);
        Checks.range("bufferCapacity", bufferCapacity, 0, 10);
        Checks.range("particleSizeM", particleSizeM, 1e-9, 1);
        Checks.range("densityKgM3", densityKgM3, 1, 5000);
        Checks.range("umami", umami, 0, 1);
        Checks.range("fatMeltC", fatMeltC, -100, 100);
        Checks.range("denaturationC", denaturationC, 20, 150);
    }

    /** Mass fraction in kg/kg. Absent input pools and all product pools return zero. */
    public double fraction(Component component) {
        return fractions.getOrDefault(Objects.requireNonNull(component), 0.0);
    }

    /** Nominal unfrozen specific heat in J/(kg K), neglecting heat of mixing. */
    public double specificHeatJPerKgK() {
        double cp = 0;
        for (var entry : fractions.entrySet()) cp += entry.getKey().cp() * entry.getValue();
        return cp;
    }
}
