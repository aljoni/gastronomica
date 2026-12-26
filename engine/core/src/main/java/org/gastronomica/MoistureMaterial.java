package org.gastronomica;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import static org.gastronomica.Checks.range;

/**
 * Per-cell constitutive assumptions. Site densities are kg water per kg constituent.
 * Gas connectivity is a multiplier on the porous gas path. Zero permeability
 * disables mechanical water release. See docs/moisture.md for sources and limitations.
 */
public record MoistureMaterial(double proteinSites, double fibreSites, double starchSites,
                               double gelSites, double affinity, double matrixSolubility,
                               double gasConnectivity, double permeabilityM2, double modulusPa,
                               double wetCapacity, double capacityDrop, double midpointC,
                               double slopePerK) {
    public MoistureMaterial {
        range("proteinSites", proteinSites, 0, 2);
        range("fibreSites", fibreSites, 0, 2);
        range("starchSites", starchSites, 0, 2);
        range("gelSites", gelSites, 0, 2);
        range("affinity", affinity, 0, 100);
        range("matrixSolubility", matrixSolubility, .0001, 1);
        range("gasConnectivity", gasConnectivity, 0, 1);
        range("permeabilityM2", permeabilityM2, 0, 1e-14);
        range("modulusPa", modulusPa, 1, 1e6);
        range("wetCapacity", wetCapacity, .01, .99);
        range("capacityDrop", capacityDrop, 0, wetCapacity - .001);
        range("midpointC", midpointC, 0, 120);
        range("slopePerK", slopePerK, 0, 2);
    }

    /** Illustrative sorption prior, no mechanically driven flow. */
    public static MoistureMaterial defaults() {
        return new MoistureMaterial(.10, .10, .07, .11, 8, .02, 1, 0, 50000,
                .77, .31, 315 - 273.15 + StrictMath.log(30) / .17, .17);
    }

    /** Exploratory transfer of a chicken-breast WHC curve. No species lookup. */
    public static MoistureMaterial muscle() { return defaults().withPermeability(3e-17); }

    public MoistureMaterial withPermeability(double value) {
        return new MoistureMaterial(proteinSites, fibreSites, starchSites, gelSites, affinity,
                matrixSolubility, gasConnectivity, value, modulusPa, wetCapacity, capacityDrop, midpointC, slopePerK);
    }

    /** UTF-8 key=value subset of record components, one per line, # comments. */
    public static MoistureMaterial read(Path path) throws IOException {
        var values = new HashMap<String, Double>();
        int i = 0;
        for (String line : Files.readAllLines(path)) {
            i++;
            String raw = line.split("#", -1)[0].strip();
            if (raw.isBlank()) continue;
            String[] fields = raw.split("=", -1);
            if (fields.length != 2) throw new IllegalArgumentException(path + ":" + i + " expected key=value");
            String key = fields[0].strip();
            try {
                if (values.put(key, Double.valueOf(fields[1].strip())) != null)
                    throw new IllegalArgumentException(path + ":" + i + " duplicate " + key);
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException(path + ":" + i + " invalid value for " + key, ex);
            }
        }
        var d = defaults();
        var result = new MoistureMaterial(
                values.getOrDefault("proteinSites", d.proteinSites),
                values.getOrDefault("fibreSites", d.fibreSites),
                values.getOrDefault("starchSites", d.starchSites),
                values.getOrDefault("gelSites", d.gelSites),
                values.getOrDefault("affinity", d.affinity),
                values.getOrDefault("matrixSolubility", d.matrixSolubility),
                values.getOrDefault("gasConnectivity", d.gasConnectivity),
                values.getOrDefault("permeabilityM2", d.permeabilityM2),
                values.getOrDefault("modulusPa", d.modulusPa),
                values.getOrDefault("wetCapacity", d.wetCapacity),
                values.getOrDefault("capacityDrop", d.capacityDrop),
                values.getOrDefault("midpointC", d.midpointC),
                values.getOrDefault("slopePerK", d.slopePerK));
        for (var field : MoistureMaterial.class.getRecordComponents()) values.remove(field.getName());
        if (!values.isEmpty()) throw new IllegalArgumentException(path + " unknown parameters " + values.keySet());
        return result;
    }
}
