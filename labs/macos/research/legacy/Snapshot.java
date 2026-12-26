import org.gastronomica.MoistureProfile;
import static org.gastronomica.Component.*;

/** Stable wire fields, grams for display, J for energy. No reflection, no dependency on a JSON runtime. */
final class Snapshot {
    private final StringBuilder json = new StringBuilder(32_768);

    private Snapshot() {}

    private void number(String key, double value) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Non-finite observation " + key);
        json.append(",\"").append(key).append("\":").append(value);
    }

    private void cell(MoistureProfile.Cell c) {
        var f = c.food();
        json.append("{\"temperatureC\":").append(f.temperatureC());
        number("peakC", c.peakC());
        number("moisture", f.moisture());
        number("associatedG", c.associatedKg() * 1000);
        number("mobileG", c.mobileKg() * 1000);
        number("excessG", c.excessKg() * 1000);
        number("activity", c.activity());
        number("pressurePa", c.pressurePa());
        number("denatured", f.texture().denatured());
        number("coagulated", f.texture().coagulated());
        number("browning", f.sensory().browning());
        number("degradation", f.sensory().degradation());
        number("liquidFatG", f.liquidFatKg() * 1000);
        number("massG", f.massKg() * 1000);
        number("waterG", f.kg(WATER) * 1000);
        number("proteinG", f.kg(PROTEIN) * 1000);
        number("fatG", f.kg(FAT) * 1000);
        number("porosity", c.porosity());
        number("volumeMm3", c.volumeM3() * 1e9);
        number("bulkVolumeMm3", f.volumeM3() * 1e9);
        number("aeration", f.texture().aeration());
        json.append('}');
    }

    private String write(Experiment x) {
        var s = x.sample();
        var e = x.exposure();
        // Both strings (sample and region) are from the fixed projection vocabulary.
        json.append("{\"sample\":\"").append(s.food()).append("\",\"seed\":").append(s.seed());
        number("thicknessMm", s.thicknessMm());
        number("initialC", s.initialC());
        number("panC", e.panC());
        number("ambientC", e.ambientC());
        number("h", e.h());
        number("seconds", x.seconds());
        json.append(",\"onPan\":").append(e.onPan()).append(",\"turned\":").append(e.turned());
        json.append(",\"regions\":[");
        double initial = 0, mass = 0, evap = 0, cond = 0, drip = 0, liquidFat = 0;
        double initialJ = 0, conversion = 0, gas = 0;
        double heat = 0, vapor = 0, dripJ = 0, stored = 0, residualJ = 0, residualKg = 0;
        for (var column : x.columns()) {
            if (column != x.columns().getFirst()) json.append(',');
            var p = column.profile;
            var b = p.balance();
            initial += b.initialKg();
            mass += p.massKg();
            evap += b.evaporatedKg();
            cond += b.condensedKg();
            drip += b.dripKg();
            initialJ += b.initialJ();
            conversion += b.conversionJ();
            gas += b.gasJ();
            heat += b.lowHeatJ() + b.highHeatJ();
            vapor += b.vaporJ();
            dripJ += b.dripJ();
            stored += b.storedJ();
            residualJ += b.residualJ();
            residualKg += b.residualKg();
            json.append("{\"name\":\"").append(column.name).append('"');
            number("depthMm", p.geometry().lengthM() * 1000);
            number("faceMm2", p.geometry().areaM2(0) * 1e6);
            json.append(",\"cells\":[");
            for (int i = 0; i < p.cells().size(); i++) {
                if (i > 0) json.append(',');
                var c = p.cells().get(i);
                liquidFat += c.food().liquidFatKg();
                cell(c);
            }
            json.append("]}");
        }
        json.append(']');
        number("initialG", initial * 1000);
        number("massG", mass * 1000);
        number("evaporatedG", evap * 1000);
        number("condensedG", cond * 1000);
        number("dripG", drip * 1000);
        number("evaporationGPS", x.evaporationGPS());
        number("dripGPS", x.dripGPS());
        number("initialJ", initialJ);
        number("conversionJ", conversion);
        number("gasJ", gas);
        number("heatJ", heat);
        number("vaporJ", vapor);
        number("dripJ", dripJ);
        number("storedJ", stored);
        number("residualJ", residualJ);
        number("residualG", residualKg * 1000);
        number("liquidFatG", liquidFat * 1000);
        return json.append('}').toString();
    }

    static String json(Experiment x) { return new Snapshot().write(x); }
}
