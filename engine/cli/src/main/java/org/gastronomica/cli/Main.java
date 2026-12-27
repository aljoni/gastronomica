package org.gastronomica.cli;

import org.gastronomica.Action;
import org.gastronomica.Boundary;
import org.gastronomica.Environment;
import org.gastronomica.FilmStudies;
import org.gastronomica.Geometry;
import org.gastronomica.Ingredients;
import org.gastronomica.Mixture;
import org.gastronomica.MoistureMaterial;
import org.gastronomica.Parameters;
import org.gastronomica.PorousFood;
import org.gastronomica.SpatialFood;
import org.gastronomica.Transport;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;

/** Streaming scenario interpreter. See docs/cli.md and docs/moisture-cli.md. */
public final class Main {
    private static final String USAGE = """
            Usage: gastronomica [--json] [--ingredients PATH] [--step SECONDS] FILE
                   gastronomica --strip [--ingredients PATH] [--step SECONDS] FILE
                   gastronomica --oven FILE
                   gastronomica --study list
                   gastronomica --study fire|egg|mince OUTPUT [--summary] [--replay PREVIOUS]
                   gastronomica --kitchen pair NEW_DIR [hz cells openPerS preheatS]
                   gastronomica --kitchen inspect INPUT.gki
                   gastronomica --kitchen continue INPUT.gki END_TICK NEW.gki
                   gastronomica --layers list
                   gastronomica --layers run|prepare OUTPUT [key=value ...]
                   gastronomica --layers bake PREPARED OUTPUT
                   gastronomica --layers replay PREVIOUS OUTPUT
                   gastronomica --wok list
                   gastronomica --wok TRIAL OUTPUT [PREVIOUS]
            --wok records a curved vessel study or replays an earlier recording.
            --study records a film experiment in a new directory. See docs/studies.md.
            --oven reads empty, baking and cooling commands and emits JSON Lines.
            See docs/oven-cli.md and examples/loaf.oven for units and commands.
            --strip reads assembly commands and emits JSON Lines. See docs/strip-cli.md
            and examples/laminate.strip for lane, layer, contact and turn commands.
            Use - for standard input. Temperatures are °C and masses are kg.
            Commands
              add ID KG TEMP_C
              env AMBIENT_C W_PER_K KG_PER_S RH
              rest SECONDS
              stir|knead|grind SECONDS INTENSITY
              drain KG
              skim KG
              inspect LABEL
              save PATH       (new file only)
              restore PATH    (first command, reset external conditions)
            Optional spatial mode, after forming a mixture
              transport D60_M2_PER_S EA_J_PER_MOL K_W_PER_M_K on|off   (before grid)
              grid slab THICKNESS_M AREA_M2 CELLS
              grid cylinder RADIUS_M HEIGHT_M CELLS
              grid sphere RADIUS_M CELLS
              porous [MATERIAL.properties]   (optional, immediately after grid)
              deform COLLAPSE AREA_EXPONENT  (slab only, immediately after porous)
              drain low|high|both on|off     (porous mode only)
              face low|high|both insulated
              face low|high|both contact TEMP_C H
              face low|high|both air TEMP_C H EMISSIVITY TRANSFER_M_PER_S VAPOR_PA
              face low|high|both full AIR_C H RADIANT_C EMISSIVITY TRANSFER_M_PER_S VAPOR_PA FLUX_W_PER_M2
            H is in W/(m² K). Radial shapes expose only the high face.
            After grid, set faces and use rest, inspect or save.
            Both faces start insulated with drains closed.
            Example
              add water 0.2 20
              env 95 10 0 0
              rest 60
              inspect warm water
            A final observation is automatic. Experimental model, unsuitable for safety decisions.
            """;

    private Main() {}

    /** Run one scenario. Errors go to standard error and set a nonzero exit status. */
    public static void main(String[] args) {
        int status = run(args, System.in, System.out, System.err);
        if (status != 0) System.exit(status);
    }

    static int run(String[] args, InputStream in, PrintStream out, PrintStream err) {
        if (args.length == 1 && args[0].equals("--help")) {
            out.print(USAGE);
            return 0;
        }
        try {
            if (args.length > 0 && args[0].equals("--kitchen")) {
                if(args.length>1 && args[1].equals("pair")) OvenPair.run(args,out);
                else KitchenFiles.run(args,out);
                return 0;
            }
            if (args.length > 0 && args[0].equals("--layers")) {
                LayersStudy.run(args,out);
                if (out.checkError()) throw new IOException("Failed to write layer study status");
                return 0;
            }
            if (args.length > 0 && (args[0].equals("--study") || args[0].equals("--wok"))) {
                if (args[0].equals("--wok")) FilmStudies.wok(args, out);
                else FilmStudies.run(args, out);
                if (out.checkError()) throw new IOException("Failed to write study status");
                return 0;
            }
            var options = Options.parse(args);
            var ingredients = Ingredients.builtIn();
            if (options.extra() != null) ingredients = ingredients.plus(Ingredients.load(options.extra()));
            Script scenario = options.oven() ? new OvenScenario(out)::execute : options.strip()
                    ? new StripScenario(ingredients, options.parameters().maxStepSeconds(), out)::execute
                    : new Scenario(ingredients, new Mixture(options.parameters()), options.json(), out)::execute;
            if (options.source().equals("-")) {
                var reader = new InputStreamReader(in, StandardCharsets.UTF_8.newDecoder());
                scenario.execute(new BufferedReader(reader), "stdin");
            } else {
                try (var reader = Files.newBufferedReader(Path.of(options.source()))) {
                    scenario.execute(reader, options.source());
                }
            }
            if (out.checkError()) throw new IOException("Failed to write observations");
            return 0;
        } catch (IllegalArgumentException ex) {
            err.println("gastronomica: " + ex.getMessage());
            return 2;
        } catch (IOException ex) {
            err.println("gastronomica: I/O error: " + ex.getMessage());
            return 1;
        }
    }

    @FunctionalInterface
    private interface Script {
        void execute(BufferedReader in, String source) throws IOException;
    }

    private record Options(String source, Path extra, Parameters parameters, boolean json, boolean strip, boolean oven) {
        static Options parse(String[] args) {
            boolean json = false, strip = false, oven = false;
            Path extra = null;
            Double step = null;
            String file = null;
            for (int i = 0; i < args.length; i++) {
                switch (args[i]) {
                    case "--oven" -> {
                        if (oven) throw new IllegalArgumentException("Duplicate --oven");
                        oven = true;
                    }
                    case "--strip" -> {
                        if (strip) throw new IllegalArgumentException("Duplicate --strip");
                        strip = true;
                    }
                    case "--json" -> {
                        if (json) throw new IllegalArgumentException("Duplicate --json");
                        json = true;
                    }
                    case "--ingredients" -> {
                        if (extra != null) throw new IllegalArgumentException("Duplicate --ingredients");
                        extra = Path.of(value(args, ++i));
                    }
                    case "--step" -> {
                        if (step != null) throw new IllegalArgumentException("Duplicate --step");
                        step = decimal(value(args, ++i));
                    }
                    default -> {
                        if (args[i].startsWith("-") && !args[i].equals("-")) {
                            throw new IllegalArgumentException("Unknown option " + args[i]);
                        }
                        if (file != null) throw new IllegalArgumentException("Expected one scenario file");
                        file = args[i];
                    }
                }
            }
            if (file == null) throw new IllegalArgumentException(USAGE);
            if (oven && (strip || step != null || extra != null))
                throw new IllegalArgumentException("--oven uses a built-in preparation and fixed one-second ticks");
            if (strip) {
                if (step == null) step = .25;
                if (step > 1) throw new IllegalArgumentException("Strip --step must be 0.01–1 s");
            }
            var defaults = Parameters.defaults();
            var parameters = step == null ? defaults : new Parameters(step, defaults.fermentationScale(),
                    defaults.browningScale(), defaults.dryingScale());
            return new Options(file, extra, parameters, json, strip, oven);
        }

        private static String value(String[] args, int i) {
            if (i >= args.length || args[i].startsWith("--")) {
                throw new IllegalArgumentException("Expected value for " + args[i - 1]);
            }
            return args[i];
        }
    }

    private static final class Scenario {
        private final Ingredients ingredients;
        private Mixture mixture;
        private final boolean json;
        private final PrintStream out;
        private Environment environment = Environment.insulated();
        private Transport transport = Transport.defaults();
        private SpatialFood spatial;
        private PorousFood porous;
        private Boundary low = Boundary.insulated();
        private Boundary high = Boundary.insulated();
        private boolean drainLow;
        private boolean drainHigh;

        Scenario(Ingredients ingredients, Mixture mixture, boolean json, PrintStream out) {
            this.ingredients = ingredients;
            this.mixture = mixture;
            this.json = json;
            this.out = out;
        }

        void execute(BufferedReader in, String source) throws IOException {
            int number = 0;
            boolean added = false;
            String previous = null;
            for (String line; (line = in.readLine()) != null;) {
                number++;
                int comment = line.indexOf('#');
                line = (comment < 0 ? line : line.substring(0, comment)).strip();
                if (line.isEmpty()) continue;
                try {
                    String[] fields = line.split("\\s+");
                    if (!added && fields[0].equals("save")) {
                        throw new IllegalArgumentException("Add ingredients or restore a checkpoint before save");
                    }
                    perform(fields, line, previous);
                    previous = fields[0];
                    if (previous.equals("add") || previous.equals("restore")) added = true;
                } catch (IOException ex) {
                    throw new IOException(source + ": line " + number + ": " + ex.getMessage(), ex);
                } catch (IllegalArgumentException | IllegalStateException ex) {
                    throw new IllegalArgumentException(source + ": line " + number + ": " + ex.getMessage(), ex);
                }
            }
            if (!added) throw new IllegalArgumentException(source + ": no ingredients added");
            inspect("final");
        }

        private void perform(String[] f, String line, String previous) throws IOException {
            if (spatial != null || porous != null) {
                switch (f[0]) {
                    case "face", "rest", "inspect", "save", "porous", "deform" -> { }
                    case "drain" -> {
                        if (porous == null) throw new IllegalArgumentException("Spatial drainage requires porous mode");
                        drainage(f);
                        return;
                    }
                    default -> throw new IllegalArgumentException("Unavailable after grid: " + f[0]);
                }
            }
            switch (f[0]) {
                case "restore" -> {
                    if (previous != null) throw new IllegalArgumentException("restore must be the first command");
                    restore(path(f[0], line));
                }
                case "save" -> {
                    var target = path(f[0], line);
                    byte[] state = porous != null ? porous.save() : spatial != null ? spatial.save() : mixture.save();
                    Files.write(target, state, StandardOpenOption.CREATE_NEW);
                }
                case "transport" -> {
                    require(f, 5, "transport D60_M2_PER_S EA_J_PER_MOL K_W_PER_M_K on|off");
                    boolean transform = switch (f[4]) {
                        case "on" -> true;
                        case "off" -> false;
                        default -> throw new IllegalArgumentException("Set transformations to on or off");
                    };
                    transport = new Transport(decimal(f[1]), decimal(f[2]), decimal(f[3]), transform);
                }
                case "grid" -> spatial = SpatialFood.uniform(mixture, grid(f), transport);
                case "porous" -> {
                    if (!"grid".equals(previous)) {
                        throw new IllegalArgumentException("porous must immediately follow grid");
                    }
                    var material = f.length == 1 ? MoistureMaterial.defaults() : MoistureMaterial.read(path(f[0], line));
                    porous = PorousFood.from(spatial, material);
                    spatial = null;
                }
                case "deform" -> {
                    require(f, 3, "deform COLLAPSE AREA_EXPONENT");
                    if (porous == null || !"porous".equals(previous))
                        throw new IllegalArgumentException("deform must immediately follow porous");
                    porous.deform(new org.gastronomica.Deformation(decimal(f[1]), decimal(f[2])));
                }
                case "face" -> {
                    if (spatial == null && porous == null) throw new IllegalArgumentException("Set a grid before face");
                    if (f.length < 3) throw new IllegalArgumentException("Expected face low|high|both MODE ...");
                    Boundary boundary = boundary(f);
                    checkSide(f[1], !f[2].equals("insulated"));
                    if (!f[1].equals("high")) low = boundary;
                    if (!f[1].equals("low")) high = boundary;
                }
                case "add" -> {
                    require(f, 4, "add ID KG TEMP_C");
                    mixture.add(ingredients.get(f[1]), decimal(f[2]), decimal(f[3]));
                }
                case "env" -> {
                    require(f, 5, "env AMBIENT_C W_PER_K KG_PER_S RH");
                    environment = new Environment(decimal(f[1]), decimal(f[2]), decimal(f[3]), decimal(f[4]));
                }
                case "rest" -> {
                    require(f, 2, "rest SECONDS");
                    double seconds = decimal(f[1]);
                    if (porous != null) porous.advance(seconds, low, high, drainLow, drainHigh);
                    else if (spatial != null) spatial.advance(seconds, low, high);
                    else mixture.advance(seconds, environment);
                }
                case "stir", "knead", "grind" -> {
                    require(f, 3, f[0] + " SECONDS INTENSITY");
                    var action = Action.valueOf(f[0].toUpperCase(Locale.ROOT));
                    mixture.advance(decimal(f[1]), environment, action, decimal(f[2]));
                }
                case "drain", "skim" -> {
                    require(f, 2, f[0] + " KG");
                    if (f[0].equals("drain")) mixture.drain(decimal(f[1]));
                    else mixture.skim(decimal(f[1]));
                }
                case "inspect" -> {
                    if (f.length < 2) throw new IllegalArgumentException("Expected inspect LABEL");
                    inspect(line.substring(f[0].length()).strip());
                }
                default -> throw new IllegalArgumentException("Unknown command " + f[0]);
            }
        }

        private static Path path(String command, String line) {
            String argument = line.substring(command.length()).strip();
            if (argument.isEmpty()) throw new IllegalArgumentException("Expected " + command + " PATH");
            return Path.of(argument);
        }

        private void restore(Path source) throws IOException {
            // Bound the read even for untrusted files. The core validates the entire frame.
            final int limit = 1 << 20;
            byte[] state;
            try (var stream = Files.newInputStream(source)) {
                state = stream.readNBytes(limit + 1);
            }
            if (state.length < 4 || state.length > limit) throw new IllegalArgumentException("Invalid checkpoint size");
            switch (new String(state, 0, 4, StandardCharsets.US_ASCII)) {
                case "GAST" -> mixture = Mixture.restore(state);
                case "GSPT" -> spatial = SpatialFood.restore(state);
                case "GMST" -> porous = PorousFood.restore(state);
                default -> throw new IllegalArgumentException("Unknown checkpoint format");
            }
        }

        private void checkSide(String side, boolean active) {
            if (!side.equals("high") && !side.equals("low") && !side.equals("both")) {
                throw new IllegalArgumentException("Expected low, high or both");
            }
            var grid = porous != null ? porous.geometry() : spatial.geometry();
            if (grid.kind() != Geometry.Kind.SLAB && !side.equals("high") && active) {
                throw new IllegalArgumentException("Radial grids expose only the high face");
            }
        }

        private void drainage(String[] f) {
            require(f, 3, "drain low|high|both on|off");
            boolean open = switch (f[2]) {
                case "on" -> true;
                case "off" -> false;
                default -> throw new IllegalArgumentException("Set drainage to on or off");
            };
            checkSide(f[1], open);
            if (!f[1].equals("high")) drainLow = open;
            if (!f[1].equals("low")) drainHigh = open;
        }

        private static Geometry grid(String[] f) {
            if (f.length < 2) throw new IllegalArgumentException("Expected grid slab|cylinder|sphere ...");
            return switch (f[1]) {
                case "slab" -> {
                    require(f, 5, "grid slab THICKNESS_M AREA_M2 CELLS");
                    yield Geometry.slab(decimal(f[2]), decimal(f[3]), cells(f[4]));
                }
                case "cylinder" -> {
                    require(f, 5, "grid cylinder RADIUS_M HEIGHT_M CELLS");
                    yield Geometry.cylinder(decimal(f[2]), decimal(f[3]), cells(f[4]));
                }
                case "sphere" -> {
                    require(f, 4, "grid sphere RADIUS_M CELLS");
                    yield Geometry.sphere(decimal(f[2]), cells(f[3]));
                }
                default -> throw new IllegalArgumentException("Unknown grid " + f[1]);
            };
        }

        private static int cells(String token) {
            try {
                return Integer.parseInt(token);
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Cell count must be an integer", ex);
            }
        }

        private static Boundary boundary(String[] f) {
            return switch (f[2]) {
                case "insulated" -> {
                    require(f, 3, "face SIDE insulated");
                    yield Boundary.insulated();
                }
                case "contact" -> {
                    require(f, 5, "face SIDE contact TEMP_C H");
                    yield Boundary.contact(decimal(f[3]), decimal(f[4]));
                }
                case "air" -> {
                    require(f, 8, "face SIDE air TEMP_C H EMISSIVITY TRANSFER_M_PER_S VAPOR_PA");
                    yield Boundary.air(decimal(f[3]), decimal(f[4]), decimal(f[5]), decimal(f[6]), decimal(f[7]));
                }
                case "full" -> {
                    require(f, 10, "face SIDE full AIR_C H RADIANT_C EMISSIVITY TRANSFER_M_PER_S VAPOR_PA FLUX_W_PER_M2");
                    yield new Boundary(decimal(f[3]), decimal(f[4]), decimal(f[5]), decimal(f[6]),
                            decimal(f[7]), decimal(f[8]), decimal(f[9]));
                }
                default -> throw new IllegalArgumentException("Unknown boundary " + f[2]);
            };
        }

        private void inspect(String label) {
            if (porous != null) {
                var profile = porous.observe();
                out.println(json ? Report.json(label, profile, low, high, drainLow, drainHigh)
                        : Report.text(label, profile));
                return;
            }
            if (spatial != null) {
                var profile = spatial.observe();
                out.println(json ? Report.json(label, profile, low, high) : Report.text(label, profile));
                return;
            }
            var observation = mixture.observe();
            out.println(json ? Report.json(label, observation) : Report.text(label, observation));
        }

        private static void require(String[] fields, int count, String usage) {
            if (fields.length != count) throw new IllegalArgumentException("Expected " + usage);
        }
    }

    static double decimal(String token) {
        try {
            var number = new BigDecimal(token);
            double value = number.doubleValue();
            if (Double.isFinite(value) && (value != 0 || number.signum() == 0)) return value;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid decimal '" + token + "'", ex);
        }
        throw new IllegalArgumentException("Outside numeric range: " + token);
    }
}
