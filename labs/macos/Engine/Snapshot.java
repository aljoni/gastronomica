import org.gastronomica.*;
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

    private void cell(MoistureProfile.Cell c) { cell(c, -1); }

    private void cell(MoistureProfile.Cell c, double set) {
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
        if (set >= 0) {
            number("setFraction", set);
            number("gelatinised", f.texture().gelatinized());
            number("bubbleG", f.bubbleCo2Kg()*1000);
        }
        json.append('}');
    }

    private void regions(Experiment x,int station) {
        var body=x.strip()==null ? null:x.strip().body();
        int n = body==null ? x.columns().size():body.lanes(station);
        for (int k=0;k<n;k++) {
            if (k>0) json.append(',');
            var column=x.columns().get(station*n+k);
            var p=column.profile;
            var b=p.balance();
            var low=body==null ? x.face(false) : body.face(station,k,false);
            var high=body==null ? x.face(true) : body.face(station,k,true);
            json.append("{\"name\":\"").append(column.name).append('"');
            number("depthMm", p.geometry().lengthM() * 1000);
            number("faceMm2", p.geometry().areaM2(0) * 1e6);
            json.append(",\"completeDose\":").append(column.complete());
            number("linkJ", b.linkJ());
            number("localVaporGPS", column.vaporRate);
            number("localDripGPS", column.dripRate);
            number("initialDepthMm", column.reference().lengthM() * 1000);
            number("initialFaceMm2", column.reference().scale() * 1e6);
            number("surfaceAC", ThermalProbe.surface(p, false, low).temperatureC());
            number("surfaceBC", ThermalProbe.surface(p, true, high).temperatureC());
            number("midC", ThermalProbe.atM(p, p.geometry().lengthM() / 2, low, high));
            json.append(",\"cells\":[");
            for (int i = 0; i < p.cells().size(); i++) {
                if (i > 0) json.append(',');
                var c = p.cells().get(i);
                cell(c);
            }
            json.append("]}");
        }
    }

    private void nodes(String key, java.util.List<StripMechanics.Node> points) {
        json.append(",\"").append(key).append("\":[");
        for (int i=0;i<points.size();i++) {
            if(i!=0) json.append(',');
            var p=points.get(i);
            json.append("{\"xMm\":").append(p.xM()*1000);
            number("liftMm",p.liftM()*1000);
            json.append('}');
        }
        json.append(']');
    }

    private void strip(Experiment x,double lipid,double lipidEnergy) {
        var trial=x.strip();
        var a=trial.body();
        var g=a.shape();
        json.append(",\"strip\":{\"mode\":\"").append(trial.mode()).append("\",\"piece\":").append(a.piece());
        json.append(",\"limited\":").append(g.limited());
        number("lengthMm",g.lengthM()*1000);
        number("spanMm",g.spanM()*1000);
        number("referenceMm",a.referenceM()*1000);
        number("maxLiftMm",g.points().stream().mapToDouble(StripMechanics.Node::liftM).max().orElseThrow()*1000);
        number("contact",a.supported());
        number("areaMm2",a.areaM2()*1e6);
        number("lipidG",lipid*1000);
        number("lipidJ",lipidEnergy);
        nodes("nodes",g.nodes());
        nodes("points",g.points());
        json.append(",\"stations\":[");
        for (int i=0;i<a.size();i++) {
            var st=g.stations().get(i);
            var flux=a.transfer(i);
            if (i>0) json.append(',');
            json.append("{\"id\":").append(i);
            number("xMm",st.xM()*1000);
            number("liftMm",st.liftM()*1000);
            number("gapMm",st.gapM()*1000);
            number("slope",st.slope());
            number("thicknessMm",st.thicknessM()*1000);
            number("widthMm",st.widthM()*(a.lanes(i)==1?1000:500));
            double lean=x.columns().get(i*a.lanes(i)).profile.geometry().scale();
            number("lean",Math.min(1,lean/(st.widthM()*st.lengthM())));
            number("contact",st.contact());
            number("lengthMm",st.lengthM()*1000);
            number("strain",st.strain());
            number("naturalPerM",st.naturalPerM());
            number("curvaturePerM",st.curvaturePerM());
            number("rigidityNm2",st.rigidityNm2());
            number("reactionN",st.reactionN());
            number("wet",flux.wet());
            number("fluxWm2",flux.fluxWm2());
            number("conductance",flux.conductance());
            json.append(",\"regions\":[");
            regions(x,i);
            json.append("]}");
        }
        json.append(']');
        a.pool().ifPresent(q -> pool("pool", q));
        json.append('}');
    }

    private void pool(String key, PanPool q) {
            json.append(",\"").append(key).append("\":{\"panC\":").append(q.panC());
            number("areaMm2",q.areaM2()*1e6);
            number("temperatureC",q.temperatureC());
            number("waterG",q.waterKg()*1000);
            number("lipidG",q.lipidKg()*1000);
            number("vaporGPS",q.vaporKgPerS()*1000);
            number("depthMm",q.depthM()*1000);
            number("dripG",q.dripKg()*1000);
            number("evaporatedG",q.evaporatedKg()*1000);
            number("lipidJ",q.lipidJ());
            number("dripJ",q.dripJ());
            number("toFoodJ",q.toFoodJ());
            number("panJ",q.panJ());
            number("directJ",q.directJ());
            number("airJ",q.airJ());
            number("vaporJ",q.vaporJ());
            number("enthalpyJ",q.enthalpyJ());
            number("capacityJPerK",q.capacityJPerK());
            number("powerW",q.powerW());
            number("suppliedJ",q.suppliedJ());
            number("lossJ",q.lossJ());
            number("plateResidualJ",q.plateResidualJ());
            number("residualG",q.residualKg()*1000);
            number("residualJ",q.residualJ());
            json.append('}');
    }

    private String write(Experiment x) {
        var s = x.sample();
        var e = x.exposure();
        // Both strings (sample and region) are from the fixed projection vocabulary.
        json.append("{\"sample\":\"").append(x.empty() ? "empty" : s.food()).append("\",\"seed\":").append(s.seed());
        if (x.independent()) {
            json.append(",\"preset\":\"").append(s.food()).append('"');
            number("gridCells", s.cells());
            number("foodSeconds", x.foodSeconds());
            pool("vessel", x.pan());
        }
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
        var trial = x.strip();
        regions(x,trial==null ? 0 : trial.body().size()/2);
        double lipid = 0, lipidEnergy = 0;
        for (var column : x.columns()) {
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
            for (var c : p.cells()) liquidFat += c.food().liquidFatKg();
            lipid += b.lipidKg();
            lipidEnergy += b.lipidJ();
        }
        json.append(']');
        if (trial!=null) strip(x,lipid,lipidEnergy);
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

    private String write(OvenBench x) {
        var o=x.oven();
        var l=x.load();
        var f=x.food();
        var p=f==null ? null : f.observe();
        var b=p==null ? null : p.balance();
        json.append("{\"sample\":\"").append(f==null ? "oven":"dough").append("\",\"seed\":").append(l.seed());
        number("thicknessMm", l.mm());
        number("initialC", l.initialC());
        number("gridCells", l.cells());
        number("panC", o.airC());
        number("h", o.trayWPerM2K());
        number("ambientC", x.room());
        number("seconds", o.seconds());
        number("foodSeconds", p==null ? 0:p.seconds());
        json.append(",\"moving\":true,\"rim\":false,\"turned\":false,\"onPan\":").append(x.inside());
        json.append(",\"oven\":{\"convection\":").append(o.convectionWPerM2K());
        number("vaporPa", o.vaporPa());
        number("hydration", l.hydration());
        number("proofSeconds", l.proof());
        number("grams", l.grams());
        number("ventedG", b==null ? 0:b.ventedCo2Kg()*1000);
        json.append("},\"regions\":[");
        double fat=0;
        if(p!=null) {
            var low=x.inside()?o.tray():Oven.cooling(x.room());
            var high=x.inside()?o.exposed():Oven.cooling(x.room());
            json.append("{\"name\":\"Crumb\",\"completeDose\":").append(f.completeDecompositionHistory());
            number("depthMm", p.geometry().lengthM()*1000);
            number("faceMm2", p.geometry().areaM2(0)*1e6);
            number("initialDepthMm", f.referenceGeometry().lengthM()*1000);
            number("initialFaceMm2", f.referenceGeometry().areaM2(0)*1e6);
            number("surfaceAC", ThermalProbe.surface(p,false,low).temperatureC());
            number("surfaceBC", ThermalProbe.surface(p,true,high).temperatureC());
            number("midC", ThermalProbe.atM(p,p.geometry().lengthM()/2,low,high));
            number("linkJ", b.linkJ());
            number("localVaporGPS", x.vapor());
            number("localDripGPS", 0);
            json.append(",\"cells\":[");
            for(int i=0;i<p.cells().size();i++) {
                if(i>0) json.append(',');
                var c=p.cells().get(i);
                cell(c,f.setFraction(i));
                fat+=c.food().liquidFatKg();
            }
            json.append("]}");
        }
        json.append(']');
        number("initialG", b==null ? 0:b.initialKg()*1000);
        number("massG", p==null ? 0:p.massKg()*1000);
        number("evaporatedG", b==null ? 0:b.evaporatedKg()*1000);
        number("condensedG", b==null ? 0:b.condensedKg()*1000);
        number("dripG", b==null ? 0:b.dripKg()*1000);
        number("evaporationGPS", x.vapor());
        number("dripGPS", 0);
        number("initialJ", b==null ? 0:b.initialJ());
        number("conversionJ", b==null ? 0:b.conversionJ());
        number("gasJ", b==null ? 0:b.gasJ());
        number("heatJ", b==null ? 0:b.lowHeatJ()+b.highHeatJ()+b.edgeJ());
        number("edgeJ", b==null ? 0:b.edgeJ());
        number("vaporJ", b==null ? 0:b.vaporJ());
        number("dripJ", b==null ? 0:b.dripJ());
        number("storedJ", b==null ? 0:b.storedJ());
        number("residualJ", b==null ? 0:b.residualJ());
        number("residualG", b==null ? 0:b.residualKg()*1000);
        number("liquidFatG", fat*1000);
        return json.append('}').toString();
    }

    static String json(OvenBench x) { return new Snapshot().write(x); }
    static String json(Experiment x) { return new Snapshot().write(x); }
}
