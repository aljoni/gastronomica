package org.gastronomica.cli;

import org.gastronomica.Boundary;
import org.gastronomica.Component;
import org.gastronomica.MoistureProfile;
import org.gastronomica.Observation;
import org.gastronomica.SpatialProfile;

import java.util.Comparator;
import java.util.Formatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Observation formatting kept outside the simulation and its binary checkpoint format. */
final class Report {
    private Report() {}

    static String text(String label, Observation o) {
        var t = o.texture();
        var s = o.sensory();
        var l = o.ledger();
        return String.format(Locale.ROOT, """
                [%s]  %.2f s   %.6f kg   bulk %.2f °C   surface %.2f °C   volume %.3f L
                  moisture %.2f%%   pH %.2f   water activity %.3f   particle size %.3f mm
                  ice %.6f kg   liquid fat %.6f kg   heat exchanged %.1f J
                  hydration %.3f   gluten %.3f   gelatinized %.3f   denatured %.3f   coagulated %.3f
                  consistency %.3f   firmness %.3f   aeration %.3f   dispersed %.3f   strength %.3f
                  browning %.3f   degradation %.3f   sweetness %.3f   saltiness %.3f   umami %.3f
                  CO₂ generated %.6f kg   retained %.6f kg   vented %.6f kg
                  CO₂ in bubbles %.6f kg   dissolved %.6f kg
                  evaporated %.6f kg   drained %.6f kg   skimmed %.6f kg   residual %.2g kg""",
                quote(label), o.seconds(), o.massKg(), o.temperatureC(), o.surfaceC(), o.volumeM3() * 1000,
                o.moisture() * 100, o.ph(), o.waterActivity(), o.particleSizeM() * 1000,
                o.iceKg(), o.liquidFatKg(), l.heatJ(),
                t.hydration(), t.gluten(), t.gelatinized(), t.denatured(), t.coagulated(),
                t.consistency(), t.firmness(), t.aeration(), t.dispersed(), t.strength(),
                s.browning(), s.degradation(), s.sweetness(), s.saltiness(), s.umami(),
                l.generatedCo2Kg(), o.kg(Component.CO2), l.ventedKg(),
                o.bubbleCo2Kg(), o.dissolvedCo2Kg(),
                l.evaporatedKg(), l.drainedKg(), l.skimmedKg(), l.residualKg(o.massKg()));
    }

    static String text(String label, SpatialProfile p) {
        var b = p.balance();
        try (var report = new Formatter(Locale.ROOT)) {
            report.format("[%s]  %.2f s   %s   %d cells   %.6f kg   mean %.2f °C   water %.6f kg%n",
                    quote(label), p.seconds(), p.geometry().kind(), p.cells().size(),
                    p.massKg(), p.meanTemperatureC(), p.waterKg());
            report.format("   x (mm)    T (°C)    water (%%)   k (W/m/K)    D (m²/s)    gel    denatured    browning    damage%n");
            for (var c : p.cells()) {
                var o = c.food();
                report.format("%9.3f %9.2f %12.2f %11.4f %11.3g %7.3f %12.3f %11.3f %9.3f%n",
                        1000 * c.centerM(), o.temperatureC(), 100 * o.moisture(),
                        c.conductivityWPerMK(), c.diffusivityM2PerS(), o.texture().gelatinized(),
                        o.texture().denatured(), o.sensory().browning(), o.sensory().degradation());
            }
            report.format("  boundary heat (low/high) %.1f / %.1f J   vapour enthalpy %.1f J%n",
                    b.lowHeatJ(), b.highHeatJ(), b.vaporJ());
            report.format("  evaporation (low/high) %.6f / %.6f kg   boiled %.6f kg   CO₂ lost %.6f kg%n",
                    b.lowEvaporationKg(), b.highEvaporationKg(), b.boilingKg(), b.ventedCo2Kg());
            report.format("  residual %.2g kg   %.2g J", b.residualKg(), b.residualJ());
            return report.toString();
        }
    }

    static String text(String label, MoistureProfile p) {
        var b = p.balance();
        try (var report = new Formatter(Locale.ROOT)) {
            report.format("[%s]  %.2f s   porous %s   %d cells   %.6f kg   mean %.2f °C   water %.6f kg%n",
                    quote(label), p.seconds(), p.geometry().kind(), p.cells().size(),
                    p.massKg(), p.meanC(), p.waterKg());
            report.format("   x (mm)    T (°C)  water (%%)      aw   associated (g)   mobile (g)   excess (g)"
                    + "   vapour (Pa)    gel   denatured   browning%n");
            for (var c : p.cells()) {
                var o = c.food();
                report.format("%9.3f %9.2f %10.2f %7.4f %16.5f %12.5f %12.5f %13.1f %6.3f %11.3f %10.3f%n",
                        1000 * c.centerM(), o.temperatureC(), 100 * o.moisture(), c.activity(),
                        1000 * c.associatedKg(), 1000 * c.mobileKg(), 1000 * c.excessKg(), c.pressurePa(),
                        o.texture().gelatinized(), o.texture().denatured(), o.sensory().browning());
            }
            report.format("  evaporated %.6f kg   condensed %.6f kg   drip %.6f kg%n",
                    b.evaporatedKg(), b.condensedKg(), b.dripKg());
            report.format("  cumulative internal transport   vapour %.6f kg   liquid %.6f kg%n",
                    b.internalVaporKg(), b.internalLiquidKg());
            report.format("  boundary heat (low/high) %.1f / %.1f J   vapour %.1f J   drip %.1f J%n",
                    b.lowHeatJ(), b.highHeatJ(), b.vaporJ(), b.dripJ());
            report.format("  residual %.2g kg   %.2g J", b.residualKg(), b.residualJ());
            return report.toString();
        }
    }

    private static StringBuilder profile(String label, Boundary low, Boundary high, int count) {
        var body = new StringBuilder(2048 * count);
        body.append("{\"label\":").append(quote(label));
        body.append(",\"low\":");
        write(body, low);
        body.append(",\"high\":");
        write(body, high);
        return body;
    }

    static String json(String label, SpatialProfile p, Boundary low, Boundary high) {
        var body = profile(label, low, high, p.cells().size());
        fields(body, p, true);
        return body.append('}').toString();
    }

    static String json(String label, MoistureProfile p, Boundary low, Boundary high,
                       boolean drainLow, boolean drainHigh) {
        var body = profile(label, low, high, p.cells().size());
        body.append(",\"mode\":\"porous\",\"drainLow\":").append(drainLow);
        body.append(",\"drainHigh\":").append(drainHigh);
        fields(body, p, true);
        if (p.geometry().kind() == org.gastronomica.Geometry.Kind.SLAB) {
            body.append(",\"surfaceA\":");
            write(body, org.gastronomica.ThermalProbe.surface(p, false, low));
            body.append(",\"surfaceB\":");
            write(body, org.gastronomica.ThermalProbe.surface(p, true, high));
        }
        return body.append('}').toString();
    }

    static String json(String label, Observation o) {
        var body = new StringBuilder(1600);
        body.append("{\"label\":").append(quote(label));
        derived(body, o);
        fields(body, o, true);
        return body.append('}').toString();
    }

    static String oven(String label, OvenScenario.Reading reading) {
        var body = new StringBuilder("{\"label\":").append(quote(label)).append(",\"mode\":\"oven\"");
        fields(body, reading, true);
        return body.append('}').toString();
    }

    static String strip(String label, StripScenario.Reading reading) {
        var body = new StringBuilder("{\"label\":").append(quote(label)).append(",\"mode\":\"strip\"");
        fields(body, reading, true);
        return body.append('}').toString();
    }

    private static void derived(StringBuilder body, Observation o) {
        body.append(",\"moisture\":").append(o.moisture());
        body.append(",\"residualKg\":").append(o.ledger().residualKg(o.massKg()));
        body.append(",\"dissolvedCo2Kg\":").append(o.dissolvedCo2Kg());
        body.append(",\"bubbleCo2Kg\":").append(o.bubbleCo2Kg());
    }

    // Only the public reading types and their constituent values are serialized.
    // Follow declaration order and sort map keys even when the JDK randomizes map iteration.
    private static void fields(StringBuilder body, Record record, boolean comma) {
        for (var field : record.getClass().getRecordComponents()) {
            if (comma) body.append(',');
            comma = true;
            body.append(quote(field.getName())).append(':');
            try {
                write(body, field.getAccessor().invoke(record));
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Cannot read observation field " + field.getName(), ex);
            }
        }
    }

    private static void write(StringBuilder body, Object value) {
        switch (value) {
            case null -> body.append("null");
            case Double d when Double.isFinite(d) -> body.append(d);
            case String s -> body.append(quote(s));
            case Integer n -> body.append(n);
            case Boolean b -> body.append(b);
            case Enum<?> e -> body.append(quote(e.name()));
            case Record r -> {
                body.append('{');
                fields(body, r, false);
                if (r instanceof Observation o) derived(body, o);
                if (r instanceof MoistureProfile.Cell c) {
                    body.append(",\"densityKgM3\":").append(c.densityKgM3()).append(",\"structure\":");
                    write(body, c.structure());
                }
                if (r instanceof SpatialProfile.Cell c) {
                    body.append(",\"thermalDiffusivityM2PerS\":");
                    write(body, c.thermalDiffusivityM2PerS());
                }
                body.append('}');
            }
            case List<?> list -> {
                body.append('[');
                boolean comma = false;
                for (var element : list) {
                    if (comma) body.append(',');
                    comma = true;
                    write(body, element);
                }
                body.append(']');
            }
            case Map<?, ?> map -> {
                body.append('{');
                var entries = map.entrySet().stream()
                        .sorted(Comparator.comparing(e -> e.getKey().toString())).toList();
                boolean comma = false;
                for (var entry : entries) {
                    if (comma) body.append(',');
                    comma = true;
                    body.append(quote(entry.getKey().toString())).append(':');
                    write(body, entry.getValue());
                }
                body.append('}');
            }
            default -> throw new IllegalStateException("Unsupported observation value " + value);
        }
    }

    private static String quote(String s) {
        var result = new StringBuilder(s.length() + 2).append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') result.append('\\').append(c);
            else if (Character.isISOControl(c) || c == 0x2028 || c == 0x2029) {
                result.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
            } else result.append(c);
        }
        return result.append('"').toString();
    }
}
