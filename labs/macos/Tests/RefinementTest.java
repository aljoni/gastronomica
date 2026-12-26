import java.util.List;
import org.gastronomica.Component;

/** Lab 0.2 command, observation and recovery checks. Run without -ea. */
public final class RefinementTest {
    private static final String EGG = "new egg 1845 15 8 40 260 22 250";
    private static final String STEAK = "new steak 1845 28 8 20 232 22 250";
    private static final String BACON = "new bacon 1845 3 8 20 260 22 250";

    private RefinementTest() {}

    private static void check(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }

    private static void close(double actual, double expected, double tolerance, String label) {
        check(Math.abs(actual - expected) <= tolerance, label + " expected " + expected + " got " + actual);
    }

    private static String send(LabEngine engine, String input) {
        String reply = engine.handle(input);
        check(!reply.startsWith("{\"error\""), input.split(" ")[0] + " failed " + reply);
        return reply;
    }

    private static String token(LabEngine engine) {
        String response = send(engine, "save");
        String prefix = "{\"checkpoint\":\"";
        check(response.startsWith(prefix) && response.endsWith("\"}"), "GLAB envelope");
        return response.substring(prefix.length(), response.length() - 2);
    }

    private static Experiment state(LabEngine engine) {
        return LabCheckpoint.load(token(engine));
    }

    private static void reject(LabEngine engine, String command) {
        String before = token(engine);
        check(engine.handle(command).startsWith("{\"error\""), "Expected rejection of " + command);
        check(before.equals(token(engine)), "Invalid command published a new experiment");
    }

    private static double number(String json, String key) {
        String field = "\"" + key + "\":";
        int start = json.lastIndexOf(field);
        check(start >= 0, "Missing " + key);
        start += field.length();
        int end = start;
        while (end < json.length() && "-+.0123456789Ee".indexOf(json.charAt(end)) >= 0) end++;
        return Double.parseDouble(json.substring(start, end));
    }

    private static void accounting(String reply, Experiment x) {
        double boundary = 0, edge = 0, link = 0, steam = 0, drip = 0;
        for (var column : x.columns()) {
            var ledger = column.profile.balance();
            edge += ledger.edgeJ();
            boundary += ledger.lowHeatJ() + ledger.highHeatJ();
            link += ledger.linkJ();
            steam += column.vaporRate;
            drip += column.dripRate;
            close(ledger.residualJ(), 0, 1e-5, "regional heat balance");
            close(ledger.residualKg(), 0, 1e-11, "regional mass balance");
        }
        close(link, 0, 1e-8, "internal link cancellation");
        close(number(reply, "edgeJ"), edge, 1e-10, "wall heat");
        close(number(reply, "heatJ"), boundary + edge, 1e-8, "whole exterior heat");
        close(number(reply, "initialJ") + number(reply, "heatJ") + number(reply, "conversionJ")
                - number(reply, "gasJ") - number(reply, "vaporJ") - number(reply, "dripJ"),
                number(reply, "storedJ"), 1e-5, "wire energy closure");
        close(number(reply, "initialG") + number(reply, "condensedG") - number(reply, "evaporatedG")
                - number(reply, "dripG"), number(reply, "massG"), 1e-7, "wire mass closure");
        close(number(reply, "evaporationGPS"), steam, 1e-12, "regional vapour rates");
        close(number(reply, "dripGPS"), drip, 1e-12, "regional drip rates");
    }

    private static void geometryAndDose() {
        var fixed = new LabEngine();
        var moving = new LabEngine();
        check(send(fixed, EGG).equals(send(moving, EGG + " fixed")), "Default must remain fixed");
        send(moving, EGG + " moving");
        reject(moving, EGG + " rim");
        reject(moving, EGG + " unknown");
        reject(moving, "save1");
        var raw = state(moving);
        var hot = send(moving, "step 60");
        var heated = state(moving);
        accounting(hot, heated);
        send(fixed, "step 60");
        var baseline = state(fixed);
        for (int i = 0; i < raw.columns().size(); i++) {
            var start = raw.columns().get(i).profile;
            var next = heated.columns().get(i).profile;
            var old = baseline.columns().get(i).profile;
            close(start.massKg(), old.balance().initialKg(), 1e-12, "same initial mass");
            check(old.geometry().equals(baseline.columns().get(i).reference()), "fixed slab changed");
            double deltaV = next.geometry().volumeM3() - start.geometry().volumeM3();
            close(deltaV, .5 * (next.waterKg() - start.waterKg()) / 1000, 1e-15, "water-driven volume");
            check(deltaV < 0 && next.geometry().scale() < start.geometry().scale(), "face contraction");
            check(next.meanC() != old.meanC(), "new geometry must affect scientific state");
        }
        for (int i = 1; i < 60; i++) hot = send(moving, "step 60");
        var late = state(moving);
        accounting(hot, late);
        var white = late.columns().getFirst();
        var contact = white.profile.cells().getFirst();
        check(contact.food().temperatureC() > 200 && contact.decomposition() > 0, "hot dry protein");
        check(white.vaporRate < heated.columns().getFirst().vaporRate * 1e-4, "dry local vapour persists");
        check(late.evaporationGPS() > white.vaporRate, "local and whole rates confused");
        var yolk = late.columns().getLast().profile.cells().get(19).structure();
        check(yolk.gel() > 0 && yolk.stiffness() > 0, "heated yolk interior did not set");
        for (String key : List.of("gel", "stiffness", "mobility", "crust", "decomposition",
                "localVaporGPS", "surfaceAC", "midC", "surfaceBC", "initialFaceMm2"))
            check(Double.isFinite(number(hot, key)), "invalid diagnostic " + key);
        check(send(new LabEngine(), "load " + token(moving)).equals(hot), "long history recovery");
        System.out.println("PASS fixed reference, moving physics, local rates and one-hour egg");
    }

    private static double lipid(Experiment x) {
        return x.columns().stream().flatMap(c -> c.profile.cells().stream())
                .mapToDouble(c -> c.food().kg(Component.FAT)).sum();
    }

    private static void bacon() {
        var worker = new LabEngine();
        send(worker, BACON + " moving");
        var raw = state(worker);
        var active = send(worker, "step 60");
        var early = state(worker);
        accounting(active, early);
        check(early.dripGPS() > 0 && early.evaporationGPS() > 0, "distinct outlets");
        for (int i = 1; i < 20; i++) active = send(worker, "step 60");
        var late = state(worker);
        accounting(active, late);
        check(late.evaporationGPS() < early.evaporationGPS() * 1e-4, "dry bacon still sizzling");
        check(late.dripGPS() < early.dripGPS() * 1e-4, "drainage did not diminish");
        close(lipid(late), lipid(raw), 1e-12, "lipid melting must preserve mass");
        System.out.println("PASS bacon evaporation, liquid drainage and retained lipid");
    }

    private static void replay(String mode) {
        var engine = new LabEngine();
        var initial = send(engine, STEAK + " " + mode);
        boolean rim = mode.equals("rim");
        check(initial.contains("\"rim\":" + rim), "mode missing from snapshot");
        close(number(initial, "initialG"), 296.8, 1e-9, "one steak mass budget");
        String heated = send(engine, "step 60");
        var x = state(engine);
        accounting(heated, x);
        check(x.sample().moving() == !mode.equals("fixed"), "implicit motion");
        if (rim) {
            check(x.columns().size() == 2, "missing annulus");
            var disk = x.columns().getFirst().profile;
            var ring = x.columns().getLast().profile;
            close(disk.balance().edgeJ(), 0, 0, "disk exposed to air");
            check(ring.balance().edgeJ() != 0 && ring.balance().linkJ() != 0, "missing edge exchange");
            check(disk.meanC() != ring.meanC(), "spatial distinction absent");
        }
        var other = new LabEngine();
        String saved = token(engine);
        check(send(other, "load " + saved).equals(heated), "wire round trip");
        check(saved.equals(token(other)), "frame round trip");
        for (var command : List.of("turn", "heat 215 19 310", "step 60", "rest", "step 60", "pan", "step 60")) {
            String expected = send(engine, command);
            String result;
            if (command.startsWith("step")) {
                for (int i = 0; i < 59; i++) send(other, "step 1");
                result = send(other, "step 1");
            } else result = send(other, command);
            check(expected.equals(result), "wire grouping changed " + mode + " " + command);
            check(token(engine).equals(token(other)), "checkpoint grouping changed " + mode + " " + command);
            accounting(result, state(other));
        }
        check(state(other).seconds() == 240 && state(other).exposure().turned(), "replay clock or orientation");
        System.out.println("PASS " + mode + " steak energy, recovery and display-independent grouping");
    }

    public static void main(String[] args) {
        geometryAndDose();
        bacon();
        replay("fixed");
        replay("moving");
        replay("rim");
    }
}
