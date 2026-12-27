import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * One serial lane per experiment. Same LabEngine.handle entrypoint as the pipe
 * server. A candidate session is isolated until verification succeeds. Never
 * mutate published JSON trees. Only the compact trace and commands are retained.
 */
final class Session {
    record Action(long tick, String command) {}
    record Recording(String format, String solver, int tickSeconds, long startTick,
                     String startCheckpoint, List<Action> actions, long endTick, String checkpoint) {}
    static final int MAX_BYTES = 8388608;
    static final Gson JSON = new GsonBuilder().disableHtmlEscaping().setPrettyPrinting()
            .setStrictness(Strictness.STRICT).create();
    static final String INITIAL = "new egg 1845 15 12 40 184 22 250 moving";
    private LabEngine engine = new LabEngine();
    private String start;
    private long startTick;
    private final List<Action> actions = new ArrayList<>();
    private final Deque<String> history = new ArrayDeque<>();
    final Deque<LabReading.Point> points=new ArrayDeque<>();
    JsonObject current;

    static long tick(JsonObject s) { return s.get("seconds").getAsLong(); }

    private static void require(boolean ok, String text) {
        if (!ok) throw new IllegalArgumentException(text);
    }

    private static void checkpoint(String token) {
        require(token != null && token.length() >= 4 && token.length() <= 3500000
                && token.matches("[A-Za-z0-9+/]+={0,2}"), "Malformed checkpoint.");
        Base64.getDecoder().decode(token);
    }

    private static boolean fresh(String op) {
        return op.equals("oven") || op.equals("new") || op.equals("empty");
    }

    private static int validate(String command) {
        require(command != null && command.length() <= 256 && command.matches("[ -~]+"), "Invalid command.");
        String[] p = command.strip().split(" +");
        int n = switch (p[0]) {
            case "new" -> p.length==10 ? 10 : 9;
            case "empty" -> 9;
            case "oven", "climate", "insert" -> 6;
            case "bake" -> 8;
            case "step" -> 2;
            case "heat" -> 4;
            case "butter" -> 3;
            case "turn", "pan", "rest" -> 1;
            default -> throw new IllegalArgumentException("Unsupported experiment action.");
        };
        require(p.length == n, "Incorrect argument count.");
        if (n==10) require(Set.of("moving","fixed","rim","oneway","dry","coupled","finite").contains(p[9]), "Invalid mechanics.");
        boolean food = Set.of("new","insert","empty").contains(p[0]);
        if (food) require(Set.of("egg","steak","bacon").contains(p[1]), "Unknown sample.");
        int from = food ? 2 : 1;
        if (food || p[0].equals("bake")) {
            Integer.parseUnsignedInt(p[from]);
            Integer.parseInt(p[from+3]);
        }
        for (int i=from; i<Math.min(n,9); i++)
            require(Double.isFinite(Double.parseDouble(p[i])), "Nonfinite parameter.");
        if (!p[0].equals("step")) return 0;
        int ticks = Integer.parseInt(p[1]);
        require(ticks >= 1 && ticks <= 60, "Advance by 1 to 60 seconds per action.");
        return ticks;
    }

    private JsonObject request(String command) {
        String wire = engine.handle(command);
        if (wire.length()>5_242_880) throw new IllegalStateException("Oversized observation.");
        JsonObject s = JSON.fromJson(wire, JsonObject.class);
        if (s.has("error")) throw new IllegalArgumentException(s.get("error").getAsString());
        return s;
    }

    private String save(boolean legacy) {
        String token = request(legacy?"save1":"save").get("checkpoint").getAsString();
        checkpoint(token);
        return token;
    }

    private void accept(JsonObject next, long expected, String cmd) {
        if (tick(next)!=expected) throw new IllegalStateException("Unexpected simulation time.");
        String row = Export.trace(next,cmd);
        if (history.size()==4096) history.removeFirst();
        history.addLast(row);
        if(current==null || !current.get("sample").equals(next.get("sample")))points.clear();
        var point = new LabReading(next).point;
        if(!points.isEmpty() && points.getLast().time()==point.time() && current.get("turned").equals(next.get("turned")))points.removeLast();
        if(points.size()>=600)points.removeFirst();
        points.addLast(point);
        current = next;
    }

    JsonObject send(String command) {
        int advance = validate(command);
        boolean reset = fresh(command.strip().split(" ",2)[0]);
        require(reset || current!=null,"Start an experiment first.");
        long at = reset ? 0 : tick(current);
        boolean roll = !reset && (actions.size()>=10000 || at+advance-startTick>20000);
        String boundary = roll ? save(false) : null;
        JsonObject next = request(command);
        if (reset || roll) {
            start = boundary;
            startTick = at;
            actions.clear();
            if (reset) { history.clear(); points.clear(); }
        }
        accept(next,at+advance,command);
        actions.add(new Action(at,command));
        return next;
    }

    String archive() {
        String text = JSON.toJson(new Recording("gastronomica-lab/4","gastronomica/0.10.0",1,startTick,
                start,actions,tick(current),save(false)));
        require(text.getBytes(StandardCharsets.UTF_8).length<=MAX_BYTES, "Recording exceeds 8 MiB.");
        return text;
    }

    static String read(Path file) throws IOException {
        try (InputStream in=Files.newInputStream(file)) {
            byte[] data=in.readNBytes(MAX_BYTES+1);
            require(data.length>0 && data.length<=MAX_BYTES,"Empty or oversized experiment.");
            return new String(data, StandardCharsets.UTF_8);
        }
    }

    private static Recording parse(String text) {
        require(text.length()<=MAX_BYTES,"Experiment too large.");
        JsonObject doc=JSON.fromJson(text,JsonObject.class);
        require(doc!=null && doc.has("startTick") && doc.has("endTick") && doc.has("actions") &&
                doc.get("actions").isJsonArray(), "Missing recording clock or actions.");
        for (var entry:doc.getAsJsonArray("actions"))
            require(entry.isJsonObject() && entry.getAsJsonObject().has("tick"),"Missing action time.");
        Recording r = JSON.fromJson(doc, Recording.class);
        require(r!=null && r.actions!=null && !r.actions.isEmpty() && r.actions.size()<=10000 &&
                r.startTick>=0 && r.startTick<=1_000_000_000_000L && r.tickSeconds==1, "Invalid experiment.");
        int v = List.of("gastronomica-lab/1","gastronomica-lab/2","gastronomica-lab/3","gastronomica-lab/4")
                .indexOf(Objects.requireNonNullElse(r.format,""));
        require(v>=0 && (("gastronomica/0."+(v+4)+".0").equals(r.solver)
                || (v==3 && ("gastronomica/0.8.0".equals(r.solver) || "gastronomica/0.9.0".equals(r.solver)
                || "gastronomica/0.10.0".equals(r.solver)))), "Incompatible Lab or Core version.");
        if (r.startCheckpoint!=null) checkpoint(r.startCheckpoint);
        else require(r.startTick==0,"Missing replay origin.");
        checkpoint(r.checkpoint);
        long t=r.startTick;
        for (int i=0;i<r.actions.size();i++) {
            Action a=r.actions.get(i);
            require(a!=null && a.tick==t,"Incorrect action time.");
            t+=validate(a.command);
            require(fresh(a.command.strip().split(" ",2)[0])==(i==0 && r.startCheckpoint==null),
                    "Invalid experiment reset.");
        }
        require(t==r.endTick && t-r.startTick<=20000,"Invalid replay interval.");
        return r;
    }

    private void restore(String token, long t) {
        accept(request("load "+token),t,"checkpoint");
        start=token;
        startTick=t;
    }

    static Session open(String text, boolean verify) throws InterruptedException {
        Recording r=parse(text);
        Session candidate = new Session();
        boolean legacy=r.format.endsWith("/1");
        if (!verify && !legacy) {
            candidate.restore(r.checkpoint,r.endTick);
            candidate.start=r.startCheckpoint;
            candidate.startTick=r.startTick;
            candidate.actions.addAll(r.actions);
        } else {
            if (r.startCheckpoint!=null) candidate.restore(r.startCheckpoint,r.startTick);
            for (Action a : r.actions) {
                if (Thread.interrupted()) throw new InterruptedException("Replay cancelled.");
                candidate.send(a.command);
            }
            require(candidate.save(legacy).equals(r.checkpoint),"Replay checkpoint differs. The previous experiment is unchanged.");
        }
        return candidate;
    }

    /** Rebuild worker state from accepted inputs, including a rolled checkpoint. */
    void recover() {
        Session replacement=new Session();
        if (start!=null) replacement.restore(start,startTick);
        for (Action a:actions) replacement.send(a.command);
        if (!Objects.equals(current,replacement.current))
            throw new IllegalStateException("Recovery does not reproduce the last observation.");
        engine=replacement.engine;
    }

    String export(String job) {
        return switch (job) {
            case "save" -> archive();
            case "profile" -> Export.profile(current);
            case "trace" -> Export.header(current)+String.join("",history);
            case "json" -> JSON.toJson(current);
            default -> throw new IllegalArgumentException("Unknown document type.");
        };
    }
}
