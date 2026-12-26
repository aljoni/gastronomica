import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import org.gastronomica.MoistureProfile;

/** Dependency-free worker regression tests. Optional CLI argument is the complete sear-turn-rest JSONL file. */
public final class LabEngineTest {
    private static int groups;
    private static final String STEAK = "new steak 4294967295 28 8 40 210 22 250";
    private static final String EGG = "new egg 422 15 8 40 180 22 250";
    private static final String BACON = "new bacon 8 3 8 40 210 22 250";
    private LabEngineTest() {}

    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    private static void close(double a, double b, double tolerance, String key) {
        check(Math.abs(a - b) <= tolerance, key + " expected " + b + " got " + a);
    }

    private static void pass(String name) {
        groups++;
        System.out.println("PASS " + name);
    }

    private static String command(LabEngine engine, String line) {
        String response = engine.handle(line);
        if (!response.startsWith("{") || response.contains("\"error\"") || response.contains("\n")
                || response.contains("NaN") || response.contains("Infinity"))
            throw new AssertionError(line.substring(0, Math.min(32, line.length())) + " failed " + response);
        return response;
    }

    private static void reject(LabEngine engine, String line) {
        check(engine.handle(line).startsWith("{\"error\":"), "Expected rejection of " + line.substring(0, Math.min(32, line.length())));
    }

    private static String save(LabEngine engine) {
        String json = command(engine, "save");
        String prefix = "{\"checkpoint\":\"";
        check(json.startsWith(prefix) && json.endsWith("\"}"), "Checkpoint JSON");
        return json.substring(prefix.length(), json.length() - 2);
    }

    // Extract numeric fields in order from the two known flat-cell output formats.
    // The Swift bridge tests independently decode whole JSON records.
    private static final Pattern NUMBER = Pattern.compile("\"([a-zA-Z_0-9]+)\":([-+0-9.eE]+)");
    private record Fields(Map<String, List<Double>> all) {
        static Fields read(String row) {
            var matcher = NUMBER.matcher(row);
            var values = new HashMap<String, List<Double>>();
            while (matcher.find()) {
                double v = Double.parseDouble(matcher.group(2));
                values.computeIfAbsent(matcher.group(1), k -> new ArrayList<>()).add(v);
            }
            return new Fields(values);
        }

        double value(String field) { return all.get(field).getLast(); }
        double at(String field, int index) { return all.get(field).get(index); }

        void balance() {
            // Independently reconstruct the control volume using the physical unit conversions on the wire.
            close(value("initialG") + value("condensedG") - value("dripG") - value("evaporatedG"),
                    value("massG"), 1e-7, "whole sample mass, g");
            close(value("initialJ") + value("conversionJ") + value("heatJ") - value("dripJ")
                    - value("vaporJ") - value("gasJ"), value("storedJ"), 1e-5, "energy, J");
            double grams = 0, liquid = 0;
            for (int i = 0; i < all.get("waterG").size(); i++) {
                close(at("associatedG", i) + at("mobileG", i), at("waterG", i), 1e-11, "partition");
                close(at("waterG", i), at("massG", i) * at("moisture", i), 1e-11, "wet mass fraction");
                check(at("mobileG", i) >= at("excessG", i) && at("excessG", i) >= 0, "excess");
                check(at("fatG", i) >= at("liquidFatG", i) && at("liquidFatG", i) >= 0, "liquid fat");
                for (var name : List.of("browning", "degradation", "activity", "porosity", "moisture",
                        "denatured", "coagulated", "aeration"))
                    check(at(name, i) >= 0 && at(name, i) <= 1, "out of bounds " + name);
                grams += at("massG", i);
                liquid += at("liquidFatG", i);
            }
            close(grams, value("massG"), 1e-9, "cell mass sum");
            close(liquid, value("liquidFatG"), 1e-9, "fat sum");
        }
    }

    private static void projections() {
        var e = new LabEngine();
        var p = Fields.read(command(e, EGG));
        p.balance();
        close(p.value("initialG"), 48.568, 1e-9, "egg mass from three area budgets");
        check(p.all.get("depthMm").equals(List.of(2., 5., 15.)), "egg depth");
        close(p.all.get("volumeMm3").stream().mapToDouble(Double::doubleValue).sum(), 47_000, 1e-9, "egg volume");
        close(p.at("faceMm2", 2), 1200, 1e-9, "yolk face");
        close(p.at("moisture", 80), .878, 1e-12, "albumen support");
        close(p.at("moisture", 119), .488, 1e-12, "yolk cap");
        var b = Fields.read(command(e, BACON));
        b.balance();
        close(b.value("initialG"), .009 * 3 * (.55 * 1050 + .45 * 940), 1e-9, "bacon partition");
        check(b.at("fatG", 5) < b.at("fatG", 45), "fatty band");
        var steak = Fields.read(command(e, STEAK));
        steak.balance();
        close(steak.value("initialG"), 296.8, 1e-9, "steak mass");
        close(steak.all.get("volumeMm3").stream().mapToDouble(Double::doubleValue).sum(), 280_000, 1e-9, "steak volume");
        close(steak.value("seed"), 4294967295L, 0, "unsigned seed");
        close(steak.at("temperatureC", 0), 8, 1e-12, "initial temperature");
        pass("material partition, initial temperatures, seed and wire units");
    }

    private static void response() {
        var engine = new LabEngine();
        command(engine, EGG);
        var egg = Fields.read(command(engine, "step 60"));
        egg.balance();
        check(egg.at("denatured", 0) > egg.at("denatured", 39), "warm underside of white");
        check(egg.at("coagulated", 39) > egg.at("coagulated", 79), "thin sets earlier");
        check(egg.at("temperatureC", 79) > egg.at("temperatureC", 119), "warm white over cooler yolk");
        check(egg.value("evaporationGPS") > 0 && egg.value("dripG") == 0, "egg exchange");
        pass("different local egg transformation histories");

        var raw = Fields.read(command(engine, BACON));
        for (int i = 0; i < 3; i++) command(engine, "step 60");
        var hot = Fields.read(command(engine, "step 1"));
        hot.balance();
        check(hot.value("liquidFatG") > raw.value("liquidFatG") && hot.value("dripG") > 0, "melt and drip");
        check(hot.at("browning", 0) > hot.at("browning", 39), "contact-side browning");
        check(hot.all.get("volumeMm3").equals(raw.all.get("volumeMm3")), "static finite volumes");
        check(hot.at("bulkVolumeMm3", 0) < raw.at("bulkVolumeMm3", 0), "bulk volume declines as water leaves");
        for (int i = 0; i < 80; i++)
            close(hot.at("fatG", i), raw.at("fatG", i), 1e-12, "fat conserved despite melt");
        pass("bacon melt, conserved fat, moisture and browning");

        command(engine, STEAK);
        var original = save(engine);
        var heated = Fields.read(command(engine, "step 60"));
        command(engine, "load " + original);
        command(engine, "heat 100 22 30");
        var gentle = Fields.read(command(engine, "step 60"));
        check(heated.at("temperatureC", 0) > gentle.at("temperatureC", 0), "contact boundary changed");
        check(heated.value("heatJ") > gentle.value("heatJ"), "heater energy");
        command(engine, STEAK.replace(" 28 ", " 14 "));
        var thin = Fields.read(command(engine, "step 60"));
        close(thin.value("initialG"), heated.value("initialG") * .5, 1e-9, "thickness changed mass");
        check(thin.at("temperatureC", 20) > heated.at("temperatureC", 20), "thickness changed transport");
        pass("heat transfer and geometry change solver state");
    }

    private static void persistence() {
        var a = new LabEngine();
        var b = new LabEngine();
        for (var scenario : List.of(EGG, BACON, STEAK)) {
            command(a, scenario);
            command(b, scenario);
            var one = command(a, "step 60");
            String many = "";
            for (int i = 0; i < 60; i++) many = command(b, "step 1");
            check(one.equals(many) && save(a).equals(save(b)), "grouping changed solver or wire rates");
            command(a, "turn");
            command(a, "heat 200 30 280");
            var turned = command(a, "rest");
            var checkpoint = save(a);
            check(turned.equals(command(b, "load " + checkpoint)), "full snapshot on restore");
            check(checkpoint.equals(save(b)), "checkpoint byte stability");
            check(turned.contains("\"onPan\":false,\"turned\":true"), "rest orientation");
            for (var step : List.of("step 1", "pan", "step 14", "turn", "step 8", "save")) {
                check(command(a, step).equals(command(b, step)), "post-restore continuation " + step);
            }
        }
        pass("exact command batching, checkpoints, independent branches and continuation");

        var start = command(a, STEAK);
        command(a, "turn");
        check(start.equals(command(a, "turn")), "turning twice should consume no time");
        command(a, "rest");
        check(start.equals(command(a, "pan")), "pan switch should consume no time");
        check(command(a, "step 1").contains("\"seconds\":1.0,"), "single step");
        pass("paused actions, orientation and one explicit tick");
    }

    private static void badInputs() {
        var a = new LabEngine();
        reject(a, "turn");
        reject(a, "save");
        command(a, EGG);
        String before = save(a);
        for (String s : List.of("new pork 7 28 8 40 210 22 250", "new bacon 7 3 8 40 500 22 250",
                "new egg -1 15 8 40 200 22 100", "new steak 1 28 -4 4 10 20 30", "load %%%",
                "step -1", "step 0", "step 61", "step 1.25", "turn 1", "", "heat NaN 20 300",
                "heat 190 25 Infinity", "save file", "load " + before.substring(0, before.length() - 8))) {
            reject(a, s);
            check(save(a).equals(before), "invalid command changed state");
        }
        byte[] broken = Base64.getDecoder().decode(before);
        broken[7] = 3;
        var crc = new CRC32();
        crc.update(broken, 0, broken.length - 4);
        ByteBuffer.wrap(broken).putInt(broken.length - 4, (int) crc.getValue());
        reject(a, "load " + Base64.getEncoder().encodeToString(broken));
        check(save(a).equals(before), "future checkpoint changed state");
        pass("unsupported samples, malformed requests, corrupt and unknown checkpoints");
    }

    private static void prolonged() {
        var engine = new LabEngine();
        for (var start : List.of(EGG, BACON, STEAK)) {
            command(engine, start);
            command(engine, "heat 255 16 750");
            for (int i = 0; i < 30; i++) {
                var row = Fields.read(command(engine, "step 60"));
                row.balance();
                if (i == 29) check(row.at("degradation", 0) > 0, "thermal damage " + start);
            }
            command(engine, "turn");
            command(engine, "heat 30 20 0");
            command(engine, "rest");
            var end = Fields.read(command(engine, "step 60"));
            end.balance();
            close(end.value("seconds"), 1860, 0, "prolonged time");
        }
        pass("hot sustained cooking, degradation and cooling all three samples");
    }

    private static void cli(Path path) throws IOException {
        // Compact regression extract from 0.4.0 CLI, examples/moisture/sear-turn-rest.gastro.
        double[][] reference = {
            {0, 8, 296.8, 8386.7320212480},
            {90, 8.3299103847, 292.6920189441, 21139.3665358284},
            {180, 11.9410015806, 289.8867466127, 26464.4073874847},
            {270, 17.8127065293, 285.0006867626, 36433.0053313172},
            {360, 25.6330926013, 281.9236286161, 40572.2257806174},
            {420, 30.5982647579, 281.2951066944, 38492.7565951236},
            {540, 36.1443905847, 280.7377157323, 36573.0765266784},
            {720, 36.9403870739, 279.9404767802, 34638.8235979016},
            {960, 35.2228825086, 278.5135455578, 32526.5374547152}
        };
        var lines = path == null ? List.<String>of() : Files.readAllLines(path);
        if (path != null) check(lines.size() == reference.length, "expected 9 CLI inspection points");
        var engine = new LabEngine();
        String reply = command(engine, STEAK);
        int time = 0;
        for (int row = 0; row < reference.length; row++) {
            double[] ref = reference[row];
            if (time == 180) command(engine, "turn");
            if (time == 360) command(engine, "rest");
            while (time < ref[0]) {
                int dt = Math.min(60, (int) ref[0] - time);
                reply = command(engine, "step " + dt);
                time += dt;
            }
            var p = Fields.read(reply);
            p.balance();
            close(p.value("seconds"), time, 0, "CLI time");
            close(p.at("temperatureC", 20), ref[1], 1e-9, "CLI high middle cell");
            close(p.value("massG"), ref[2], 1e-9, "CLI sample mass");
            close(p.value("storedJ"), ref[3], 1e-7, "CLI stored sensible heat");
            if (path != null) compare(p, Fields.read(lines.get(row)));
        }
        pass("CLI reference trajectory including turning and carryover at nine times");
        if (path != null) pass("live CLI parity for nine profiles, 360 cells, 21 fields each");
    }

    private static void compare(Fields worker, Fields cli) {
        for (var key : List.of("temperatureC", "peakC", "moisture", "activity", "pressurePa", "denatured",
                "coagulated", "browning", "degradation", "porosity", "aeration"))
            for (int i = 0; i < 40; i++) close(worker.at(key, i), cli.at(key, i), 0, key);
        close(worker.value("faceMm2"), cli.value("scale") * 1e6, 0, "face area");
        for (int i = 0; i < 40; i++) {
            close(worker.at("volumeMm3", i), cli.at("volumeM3", 2 * i) * 1e9, 0, "finite volume");
            close(worker.at("bulkVolumeMm3", i), cli.at("volumeM3", 2 * i + 1) * 1e9, 0, "bulk volume");
        }
        String[][] masses = {{"massG", "massKg"}, {"waterG", "WATER"}, {"proteinG", "PROTEIN"},
                {"fatG", "FAT"}, {"associatedG", "associatedKg"}, {"mobileG", "mobileKg"},
                {"excessG", "excessKg"}, {"liquidFatG", "liquidFatKg"}};
        for (var keys : masses)
            for (int i = 0; i < 40; i++)
                close(worker.at(keys[0], i), 1000 * cli.at(keys[1], i), 0, keys[0]);
        for (var field : List.of("mass", "evaporated", "drip", "condensed", "initial", "residual"))
            close(worker.value(field + "G"), cli.value(field + "Kg") * 1000, 0, field);
        for (var field : List.of("storedJ", "vaporJ", "dripJ", "initialJ", "residualJ", "conversionJ", "gasJ"))
            close(worker.value(field), cli.value(field), 0, field);
        close(worker.value("heatJ"), cli.value("lowHeatJ") + cli.value("highHeatJ"), 0, "net heat");
    }

    public static void main(String[] args) throws IOException {
        if (args.length > 1) throw new IllegalArgumentException("Usage: LabEngineTest [CLI_JSONL]");
        projections();
        response();
        persistence();
        badInputs();
        prolonged();
        cli(args.length == 0 ? null : Path.of(args[0]));
        System.out.println(groups + " worker groups passed");
    }
}
