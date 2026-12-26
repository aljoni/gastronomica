package org.gastronomica;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.StringJoiner;

/**
 * Immutable, independently extensible catalogue of validated materials. TSV input
 * is read once, retaining definition order. See docs/ingredients.md for the schema.
 */
public final class Ingredients {
    private static final Component[] INPUTS = Arrays.stream(Component.values())
            .filter(Component::isInput).toArray(Component[]::new);
    private static final String[] PROPERTIES = {
        "glutenFraction", "yeastFraction", "emulsifierFraction", "ph", "bufferCapacity",
        "particleSizeM", "densityKgM3", "umami", "fatMeltC", "coagulableFraction", "denaturationC"
    };
    private final Map<String, Ingredient> byId;

    private Ingredients(LinkedHashMap<String, Ingredient> entries) {
        byId = Collections.unmodifiableMap(entries);
    }

    /** Returns a shared immutable catalogue loaded lazily from the core JAR. */
    public static Ingredients builtIn() {
        return Standard.CATALOGUE;
    }

    private static final class Standard {
        private static final Ingredients CATALOGUE = readResource();

        private static Ingredients readResource() {
            var stream = Objects.requireNonNull(Ingredients.class.getResourceAsStream("ingredients.tsv"),
                    "Missing built-in ingredient catalogue");
            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return load(reader);
            } catch (IOException ex) {
                throw new UncheckedIOException("Cannot read built-in ingredient catalogue", ex);
            }
        }
    }

    /** Returns an ingredient or throws if this catalogue lacks the requested id. */
    public Ingredient get(String id) {
        Ingredient value = byId.get(id);
        if (value == null) throw new IllegalArgumentException("Unknown ingredient: " + id);
        return value;
    }

    /** Returns the immutable map in definition order. */
    public Map<String, Ingredient> all() {
        return byId;
    }

    /** Returns a new combined catalogue, rejecting duplicate ids. */
    public Ingredients plus(Ingredients additions) {
        var merged = new LinkedHashMap<>(byId);
        additions.byId.values().forEach(i -> add(merged, i));
        return new Ingredients(merged);
    }

    /** Returns the exact required tab-delimited header, without a line terminator. */
    public static String header() {
        var fields = new StringJoiner("\t").add("id");
        for (var input : INPUTS) fields.add(input.name());
        for (String property : PROPERTIES) fields.add(property);
        return fields.toString();
    }

    /** Loads a UTF-8 file. Validation failures include the path and line. */
    public static Ingredients load(Path path) throws IOException {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return load(reader);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(path + ": " + ex.getMessage(), ex);
        }
    }

    /**
     * Parses tab-delimited text. The caller retains ownership of the reader.
     *
     * @throws IllegalArgumentException for an invalid header, row or empty catalogue
     * @throws IOException if reading fails
     */
    public static Ingredients load(Reader reader) throws IOException {
        var in = reader instanceof BufferedReader buffered ? buffered : new BufferedReader(reader);
        var entries = new LinkedHashMap<String, Ingredient>();
        boolean needHeader = true;
        int lineNumber = 0;
        for (String line; (line = in.readLine()) != null;) {
            lineNumber++;
            if (line.isBlank() || line.stripLeading().startsWith("#")) continue;
            try {
                if (needHeader) {
                    if (!line.equals(header())) throw new IllegalArgumentException("Expected header: " + header());
                    needHeader = false;
                } else {
                    add(entries, parse(line));
                }
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("line " + lineNumber + ": " + ex.getMessage(), ex);
            }
        }
        if (entries.isEmpty()) {
            throw new IllegalArgumentException("line " + (lineNumber + 1)
                    + (needHeader ? ": missing header" : ": missing ingredient rows"));
        }
        return new Ingredients(entries);
    }

    private static void add(Map<String, Ingredient> entries, Ingredient ingredient) {
        if (entries.putIfAbsent(ingredient.id(), ingredient) != null) {
            throw new IllegalArgumentException("Duplicate ingredient id: " + ingredient.id());
        }
    }

    private static Ingredient parse(String line) {
        String[] values = line.split("\t", -1);
        int expected = 1 + INPUTS.length + PROPERTIES.length;
        if (values.length != expected) {
            throw new IllegalArgumentException("Expected " + expected + " columns, found " + values.length);
        }
        int cursor = 1;
        var fractions = new EnumMap<Component, Double>(Component.class);
        for (Component component : INPUTS) {
            fractions.put(component, number(component.name(), values[cursor++]));
        }
        var p = new double[PROPERTIES.length];
        for (int i = 0; i < p.length; i++) p[i] = number(PROPERTIES[i], values[cursor++]);
        return new Ingredient(values[0], fractions,
                p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], p[9], p[10]);
    }

    private static double number(String column, String value) {
        try {
            var decimal = new BigDecimal(value);
            double result = decimal.doubleValue();
            if (!Double.isFinite(result) || (result == 0 && decimal.signum() != 0)) {
                throw new NumberFormatException("Outside double range");
            }
            return result;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid decimal for " + column + ": '" + value + "'", ex);
        }
    }
}
