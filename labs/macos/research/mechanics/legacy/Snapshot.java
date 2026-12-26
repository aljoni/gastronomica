import org.gastronomica.MoistureProfile;
import org.gastronomica.ThermalProbe;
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
        number("centerMm", c.centerM() * 1000);
        number("conductivityWPerMK", c.conductivityWPerMK());
        number("densityKgM3", c.densityKgM3());
        var network = c.structure();
        number("gel", network.gel());
        number("mobility", network.mobility());
        number("stiffness", network.stiffness());
        number("crust", network.crust());
        number("decomposition", network.decomposition());
        number("maillardG", network.maillardKg() * 1000);
        number("caramelG", network.caramelKg() * 1000);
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
        json.append(",\"moving\":").append(s.moving());
        json.append(",\"rim\":").append(s.rim());
        number("panC", e.panC());
        number("ambientC", e.ambientC());
        number("h", e.h());
        number("seconds", x.seconds());
        json.append(",\"onPan\":").append(e.onPan()).append(",\"turned\":").append(e.turned());
        json.append(",\"regions\":[");
        double initial = 0, mass = 0, evap = 0, cond = 0, drip = 0, liquidFat = 0;
        double initialJ = 0, conversion = 0, gas = 0;
        double edge = 0, heat = 0, vapor = 0, dripJ = 0, stored = 0, residualJ = 0, residualKg = 0;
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
            heat += b.lowHeatJ() + b.highHeatJ() + b.edgeJ();
            edge += b.edgeJ();
            vapor += b.vaporJ();
            dripJ += b.dripJ();
            stored += b.storedJ();
            residualJ += b.residualJ();
            residualKg += b.residualKg();
            json.append("{\"name\":\"").append(column.name).append('"');
            number("depthMm", p.geometry().lengthM() * 1000);
            number("faceMm2", p.geometry().areaM2(0) * 1e6);
            json.append(",\"completeDose\":").append(column.complete());
            number("linkJ", b.linkJ());
            number("localVaporGPS", column.vaporRate);
            number("localDripGPS", column.dripRate);
            number("initialDepthMm", column.reference().lengthM() * 1000);
            number("initialFaceMm2", column.reference().scale() * 1e6);
            number("surfaceAC", ThermalProbe.surface(p, false, x.face(false)).temperatureC());
            number("surfaceBC", ThermalProbe.surface(p, true, x.face(true)).temperatureC());
            number("midC", ThermalProbe.atM(p, p.geometry().lengthM() / 2, x.face(false), x.face(true)));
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
        number("edgeJ", edge);
        number("vaporJ", vapor);
        number("dripJ", dripJ);
        number("storedJ", stored);
        number("residualJ", residualJ);
        number("residualG", residualKg * 1000);
        number("liquidFatG", liquidFat * 1000);
        if (x.medium() != null) {
            var m = x.medium();
            json.append(",\"medium\":{\"seconds\":").append(m.seconds());
            number("massKg", m.massKg());
            number("initialKg", m.initialKg());
            number("initialTemperatureC", m.initialTemperatureC());
            number("solidFatKg", m.solidFatKg());
            number("liquidFatKg", m.liquidFatKg());
            number("fatKg", m.fatKg());
            number("waterKg", m.waterKg());
            number("solidsKg", m.solidsKg());
            number("temperatureC", m.temperatureC());
            number("enthalpyJ", m.enthalpyJ());
            number("initialJ", m.initialJ());
            number("areaM2", m.areaM2());
            number("vaporKgPerS", m.vaporKgPerS());
            number("evaporatedKg", m.evaporatedKg());
            number("vaporJ", m.vaporJ());
            number("panJ", m.panJ());
            number("airJ", m.airJ());
            number("toFoodJ", m.toFoodJ());
            number("dripKg", m.dripKg());
            number("dripJ", m.dripJ());
            number("browning", m.browning());
            number("degradation", m.degradation());
            number("foam", m.foam());
            number("residualKg", m.residualKg());
            number("residualJ", m.residualJ());
            number("blockVolumeM3", m.blockVolumeM3());
            number("filmVolumeM3", m.filmVolumeM3());
            number("filmAreaM2", m.filmAreaM2());
            number("filmFatKg", m.filmFatKg());
            number("filmLiquidFatKg", m.filmLiquidFatKg());
            number("boilingKgPerS",m.boilingKgPerS());
            number("proteinKg", m.proteinKg());
            number("lactoseKg", m.lactoseKg());
            number("maillardKg", m.maillardKg());
            number("coverage", x.contactArea() == 0 ? 0 : m.coverage(x.contactArea()));
            json.append('}');
        }
        return json.append('}').toString();
    }

    static String json(Experiment x) { return new Snapshot().write(x); }
}
