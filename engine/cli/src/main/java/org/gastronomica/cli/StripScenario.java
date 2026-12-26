package org.gastronomica.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.gastronomica.*;
import org.gastronomica.StripAssembly.Environment;

import static org.gastronomica.cli.Main.decimal;

/** Opt-in strip script. All time integration and contact updates belong to Core. */
final class StripScenario {
    private final Ingredients ingredients;
    private final double step;
    private final PrintStream out;
    private final List<StripAssembly.Lane> lanes = new ArrayList<>();
    private final List<Mixture> loads = new ArrayList<>();
    private final List<MoistureMaterial> moisture = new ArrayList<>();
    private int stations;
    private double length, thickness, gravity, width, rate;
    private Deformation deformation;
    private StripMechanics.Material law;
    private StripAssembly state;

    StripScenario(Ingredients ingredients, double step, PrintStream out) {
        this.ingredients = ingredients;
        this.step = step;
        this.out = out;
    }

    void execute(BufferedReader in, String source) throws IOException {
        int n = 0;
        for (String line; (line = in.readLine()) != null;) {
            n++;
            line = line.split("#", 2)[0].strip();
            if (line.isEmpty()) continue;
            String[] f = line.split("\\s+");
            try {
                if (state == null) build(f, line);
                else process(f, line);
            } catch (IOException ex) {
                throw new IOException(source + ": line " + n + ": " + ex.getMessage(), ex);
            } catch (IllegalArgumentException | IllegalStateException ex) {
                throw new IllegalArgumentException(source + ": line " + n + ": " + ex.getMessage(), ex);
            }
        }
        if (state == null) throw new IllegalArgumentException(source + ": expected start or restore");
        inspect("final");
    }

    private static void require(String[] f, int n, String usage) {
        if (f.length != n) throw new IllegalArgumentException("Expected " + usage);
    }

    private static String argument(String line) {
        String[] parts = line.split("\\s+", 2);
        if (parts.length != 2) throw new IllegalArgumentException("Missing argument for " + line);
        return parts[1];
    }

    private void build(String[] f, String line) throws IOException {
        if (stations == 0) {
            if (f[0].equals("restore")) {
                try (var in = Files.newInputStream(Path.of(argument(line)))) {
                    state = StripAssembly.restore(in.readNBytes(256_000_001));
                }
                return;
            }
            if (!f[0].equals("strip")) throw new IllegalArgumentException("Begin with strip or restore");
            require(f, 7, "strip LENGTH_M THICKNESS_M STATIONS GRAVITY_M_S2 COLLAPSE AREA_EXPONENT");
            length = decimal(f[1]);
            thickness = decimal(f[2]);
            stations = Integer.parseInt(f[3]);
            if (stations < 1 || stations > 64) throw new IllegalArgumentException("Expected 1–64 stations");
            gravity = decimal(f[4]);
            deformation = new Deformation(decimal(f[5]), decimal(f[6]));
            return;
        }
        switch (f[0]) {
            case "lane" -> {
                require(f, 9, "lane WIDTH_M RAW_PA SET_PA CRYSTAL_PA PARALLEL TRANSVERSE ANGLE_RAD DRAIN_PER_S");
                if (law != null) finishLane();
                if (lanes.size() == 8) throw new IllegalArgumentException("At most 8 lanes");
                width = decimal(f[1]);
                law = new StripMechanics.Material(decimal(f[2]), decimal(f[3]), decimal(f[4]),
                        decimal(f[5]), decimal(f[6]), decimal(f[7]));
                rate = decimal(f[8]);
            }
            case "layer" -> {
                require(f, 6, "layer ID KG TEMP_C CELLS PERMEABILITY_M2");
                if (law == null) throw new IllegalArgumentException("Define lane before layer");
                int cells = Integer.parseInt(f[4]);
                if (cells < 1 || cells > 512 - loads.size())
                    throw new IllegalArgumentException("Expected positive layer size and at most 512 cells per lane");
                var cell = new Mixture().add(ingredients.get(f[1]), decimal(f[2]) / stations / cells, decimal(f[3]));
                loads.addAll(Collections.nCopies(cells, cell));
                var material = MoistureMaterial.defaults().withPermeability(decimal(f[5]));
                moisture.addAll(Collections.nCopies(cells, material));
            }
            case "start" -> {
                boolean finite = f.length > 1 && f[1].equals("finite");
                require(f, finite ? 7 : 4, "start oneway|dry|pool|finite PLATE_C H [CAPACITY_J_K POWER_W LOSS_W_K]");
                finishLane();
                double target = decimal(f[2]);
                PanPool pool = switch (f[1]) {
                    case "oneway", "dry" -> null;
                    case "pool" -> PanPool.empty(target);
                    case "finite" -> PanPool.empty(target).finite(decimal(f[4]), decimal(f[5]), decimal(f[6]));
                    default -> throw new IllegalArgumentException("Unknown strip mode " + f[1]);
                };
                var air = Boundary.air(22, 10, .9, .004, 1200);
                var e = new Environment(target, decimal(f[3]), air, true, false);
                state = StripAssembly.start(0, length, gravity, !f[1].equals("oneway"),
                        Collections.nCopies(stations, lanes), pool, e);
            }
            default -> throw new IllegalArgumentException("Expected lane, layer or start");
        }
    }

    private void finishLane() {
        if (loads.size() < 2) throw new IllegalArgumentException("Each lane requires at least two cells");
        var grid = Geometry.slab(thickness, width * length / stations, loads.size());
        var column = PorousFood.layers(loads, grid, Transport.defaults(), moisture).deform(deformation);
        lanes.add(new StripAssembly.Lane(column, law, rate));
        loads.clear();
        moisture.clear();
    }

    private void process(String[] f, String line) throws IOException {
        var e = state.environment();
        switch (f[0]) {
            case "rest" -> {
                require(f, 2, "rest SECONDS");
                state = state.advance(decimal(f[1]), step);
            }
            case "turn", "remove", "return" -> {
                require(f, 1, f[0]);
                boolean turn = f[0].equals("turn");
                state = state.change(new Environment(e.targetC(), e.h(), e.air(),
                        turn ? e.onPan() : f[0].equals("return"), turn != e.turned()));
            }
            case "plate" -> {
                require(f, 3, "plate TEMP_C H");
                state = state.change(new Environment(decimal(f[1]), decimal(f[2]), e.air(), e.onPan(), e.turned()));
            }
            case "air" -> {
                require(f, 6, "air TEMP_C H EMISSIVITY TRANSFER_M_PER_S VAPOR_PA");
                var air = Boundary.air(decimal(f[1]), decimal(f[2]), decimal(f[3]), decimal(f[4]), decimal(f[5]));
                state = state.change(new Environment(e.targetC(), e.h(), air, e.onPan(), e.turned()));
            }
            case "butter" -> {
                require(f, 3, "butter KG TEMP_C");
                state = state.add(CookingMedium.butter(decimal(f[1]), decimal(f[2])));
            }
            case "save" -> Files.write(Path.of(argument(line)), state.save(), StandardOpenOption.CREATE_NEW);
            case "inspect" -> inspect(argument(line));
            default -> throw new IllegalArgumentException("Unknown strip operation " + f[0]);
        }
    }

    record Column(double massKg, double waterKg, double meanC, double centerC, ThermalProbe faceA,
                  ThermalProbe faceB, MoistureProfile.Balance balance) {}
    record Receiver(double panC, double capacityJPerK, double powerW, double lossWPerK, double suppliedJ,
                    double waterKg, double lipidKg, double evaporatedKg, double residualKg, double residualJ,
                    double plateResidualJ, CookingMedium charge) {}
    record Reading(double seconds, int piece, double referenceM, boolean feedback, Environment environment,
                   double massKg, double supported, StripMechanics.Shape shape, List<StripAssembly.Transfer> transfer,
                   List<List<Column>> columns, Receiver pool) {}

    private void inspect(String label) {
        var flux = new ArrayList<StripAssembly.Transfer>();
        var rows = new ArrayList<List<Column>>();
        double mass = 0;
        for (int j = 0; j < state.size(); j++) {
            flux.add(state.transfer(j));
            var row = new ArrayList<Column>();
            for (int k = 0; k < state.lanes(j); k++) {
                var p = state.profile(j, k);
                var a = state.face(j, k, false);
                var b = state.face(j, k, true);
                mass += p.massKg();
                row.add(new Column(p.massKg(), p.waterKg(), p.meanC(), ThermalProbe.atM(p, p.geometry().lengthM()/2, a, b),
                        ThermalProbe.surface(p, false, a), ThermalProbe.surface(p, true, b), p.balance()));
            }
            rows.add(row);
        }
        var pool = state.pool().map(p -> new Receiver(p.panC(), p.capacityJPerK(), p.powerW(), p.lossWPerK(),
                p.suppliedJ(), p.waterKg(), p.lipidKg(), p.evaporatedKg(), p.residualKg(), p.residualJ(),
                p.plateResidualJ(), p.medium())).orElse(null);
        out.println(Report.strip(label, new Reading(state.seconds(), state.piece(), state.referenceM(),
                state.feedback(), state.environment(), mass, state.supported(), state.shape(), flux, rows, pool)));
    }
}
