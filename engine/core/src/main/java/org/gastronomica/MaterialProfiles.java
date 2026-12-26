package org.gastronomica;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Optional, recipe-independent import for incomplete measurements. A row names
 * a complete reference ingredient. Blank or omitted columns inherit its assumptions
 * except OTHER, which closes the mass balance. No estimate of statistical confidence
 * is inferred. See docs/materials.md for the format and examples.
 */
public final class MaterialProfiles {
    /** Provenance is host metadata, outside the simulated mass and the checkpoint. */
    public record Evidence(String template, String source, String uncertainty,
                           List<String> inherited, boolean otherByDifference) {
        public Evidence { inherited = List.copyOf(inherited); }
    }

    private final Ingredients ingredients;
    private final String tsv;
    private final Map<String, Evidence> evidence;

    private MaterialProfiles(Ingredients ingredients, String tsv, Map<String, Evidence> evidence) {
        this.ingredients = ingredients;
        this.tsv = tsv;
        this.evidence = Collections.unmodifiableMap(new LinkedHashMap<>(evidence));
    }

    public Ingredients ingredients() { return ingredients; }
    public Map<String, Evidence> evidence() { return evidence; }
    /** Fully resolved input for the ordinary catalogue and CLI. Retain the source for attribution. */
    public String toTsv() { return tsv; }

    /** Resolve one level of inheritance from an explicitly supplied catalogue. */
    public static MaterialProfiles load(Path path, Ingredients templates) throws IOException {
        var fields = List.of(Ingredients.header().split("\t"));
        var records = new LinkedHashMap<String, Evidence>();
        var table = new StringBuilder(Ingredients.header()).append('\n');
        try (var in = Files.newBufferedReader(path)) {
            List<String> header = null;
            int line = 0;
            try {
                for (String text; (text = in.readLine()) != null;) {
                    line++;
                    if (text.isBlank() || text.stripLeading().startsWith("#")) continue;
                    var row = List.of(text.split("\t", -1));
                    if (header == null) {
                        if (row.size() < 4 || !row.subList(0, 4).equals(List.of("id", "template", "source", "uncertainty"))
                                || row.stream().distinct().count() != row.size()
                                || !fields.containsAll(row.subList(4, row.size()))) {
                            throw new IllegalArgumentException("Invalid or repeated profile columns");
                        }
                        header = row;
                        continue;
                    }
                    if (row.size() != header.size() || row.subList(0, 4).stream().anyMatch(String::isBlank)) {
                        throw new IllegalArgumentException("Expected complete metadata and " + header.size() + " fields");
                    }
                    String id = row.getFirst();
                    var ref = templates.get(row.get(1));
                    var values = new LinkedHashMap<String, String>();
                    values.put("id", id);
                    for (var c : Component.values()) {
                        if (c.isInput()) values.put(c.name(), Double.toString(ref.fraction(c)));
                    }
                    var traits = new double[]{ref.glutenFraction(), ref.yeastFraction(), ref.emulsifierFraction(),
                            ref.ph(), ref.bufferCapacity(), ref.particleSizeM(), ref.densityKgM3(), ref.umami(),
                            ref.fatMeltC(), ref.coagulableFraction(), ref.denaturationC()};
                    for (int i = 0; i < traits.length; i++) values.put(fields.get(i + fields.size() - traits.length),
                            Double.toString(traits[i]));

                    var inherited = new ArrayList<String>();
                    for (String field : fields.subList(1, fields.size())) {
                        int col = header.indexOf(field);
                        if (col >= 0 && !row.get(col).isEmpty()) values.put(field, row.get(col));
                        else inherited.add(field);
                    }
                    boolean residual = inherited.remove("OTHER");
                    if (residual) {
                        BigDecimal other = BigDecimal.ONE;
                        for (Component c : Component.values()) {
                            if (!c.isInput() || c == Component.OTHER) continue;
                            var x = new BigDecimal(values.get(c.name()));
                            if (Math.abs((long) x.scale()) > 1024) throw new IllegalArgumentException("Invalid scale");
                            other = other.subtract(x);
                        }
                        if (other.doubleValue() < -1e-12) throw new IllegalArgumentException("Fractions exceed one");
                        values.put("OTHER", other.max(BigDecimal.ZERO).toPlainString());
                    }
                    var resolved = String.join("\t", fields.stream().map(values::get).toList());
                    Ingredients.load(new StringReader(Ingredients.header() + "\n" + resolved));
                    var info = new Evidence(ref.id(), row.get(2), row.get(3), inherited, residual);
                    if (records.put(id, info) != null) throw new IllegalArgumentException("Duplicate profile " + id);
                    table.append(resolved).append('\n');
                }
                if (records.isEmpty()) throw new IllegalArgumentException("Empty profiles file");
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException(path + " line " + line + ": " + e.getMessage(), e);
            }
        }
        var resolved = table.toString();
        return new MaterialProfiles(Ingredients.load(new StringReader(resolved)), resolved, records);
    }
}
