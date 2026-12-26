package org.gastronomica.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.util.List;
import java.util.stream.IntStream;

import org.gastronomica.MoistureProfile;
import org.gastronomica.Observation;
import org.gastronomica.Oven;
import org.gastronomica.PorousFood;
import org.gastronomica.ThermalProbe;
import org.gastronomica.WheatDough;

import static org.gastronomica.cli.Main.decimal;

/** One oven and one optional specimen. All scientific integration belongs to Core. */
final class OvenScenario {
    private final PrintStream output;
    private Oven oven;
    private double roomC = 22;
    private Preparation preparation;
    private PorousFood specimen;
    private boolean onRack;

    OvenScenario(PrintStream output) { this.output = output; }

    void execute(BufferedReader in, String source) throws IOException {
        int n = 0;
        for (String raw; (raw = in.readLine()) != null;) {
            n++;
            String line = raw.split("#",2)[0].strip();
            if (line.isEmpty()) continue;
            try {
                command(line);
            } catch (IllegalStateException | IllegalArgumentException error) {
                throw new IllegalArgumentException(source + ": line " + n + ": " + error.getMessage(), error);
            }
        }
        if (oven == null) throw new IllegalArgumentException(source + ": expected oven");
        inspect("final");
    }

    private static void expect(String[] args, int count, String usage) {
        if (args.length != count) throw new IllegalArgumentException("Expected " + usage);
    }

    private void command(String line) {
        String[] args = line.split("\\s+");
        if (oven == null) {
            if (!args[0].equals("oven") || (args.length != 2 && args.length != 3))
                throw new IllegalArgumentException("Begin with oven TEMPERATURE_C [ROOM_C]");
            oven = Oven.at(decimal(args[1]));
            if (args.length == 3) roomC = decimal(args[2]);
            Oven.cooling(roomC); // Validate even if no rack exposure is requested.
            return;
        }
        switch (args[0]) {
            case "climate" -> {
                expect(args,7,"climate AIR_C WALL_C TRAY_C H_AIR H_TRAY VAPOR_PA");
                oven = new Oven(oven.seconds(),decimal(args[1]),decimal(args[2]),decimal(args[3]),
                        decimal(args[4]),oven.emissivity(),oven.transferMPerS(),decimal(args[6]),decimal(args[5]));
            }
            case "dough" -> {
                expect(args,7,"dough KG HYDRATION INITIAL_C PROOF_S HEIGHT_M CELLS");
                if (specimen != null) throw new IllegalArgumentException("One specimen per scenario");
                double hydration = decimal(args[2]), initial = decimal(args[3]), proof = decimal(args[4]);
                double height = decimal(args[5]);
                var prepared = WheatDough.proofed(decimal(args[1]),hydration,initial,proof);
                specimen = WheatDough.slab(prepared,height,Integer.parseInt(args[6]));
                preparation = new Preparation(hydration,initial,proof,height,prepared.observe().ledger());
            }
            case "out", "in" -> {
                expect(args,1,args[0]);
                if (specimen == null) throw new IllegalArgumentException("No specimen");
                boolean cooling = args[0].equals("out");
                if (cooling == onRack) throw new IllegalArgumentException("Specimen already in that location");
                onRack = cooling;
            }
            case "advance", "wait" -> {
                expect(args,2,args[0] + " WHOLE_SECONDS");
                if (args[0].equals("wait") && specimen != null)
                    throw new IllegalArgumentException("Use advance when a specimen exists");
                int seconds = Integer.parseInt(args[1]);
                if (seconds < 1 || seconds > 86400) throw new IllegalArgumentException("Expected 1–86400 seconds");
                if (specimen == null) oven = oven.advance(seconds);
                else for (int i=0; i<seconds; i++) {
                    if (onRack) {
                        oven = oven.advance(1);
                        Oven.cool(roomC,1,specimen);
                    } else oven = oven.advance(1,specimen);
                }
            }
            case "inspect" -> {
                if (args.length < 2) throw new IllegalArgumentException("Expected inspect LABEL");
                inspect(line.split("\\s+",2)[1]);
            }
            default -> throw new IllegalArgumentException("Unknown oven command " + args[0]);
        }
    }

    record Preparation(double hydration, double initialC, double proofSeconds, double heightM,
                       Observation.Ledger ledger) {}
    record Specimen(Preparation preparation, double centerC, ThermalProbe low, ThermalProbe high,
                    List<Double> setFraction, MoistureProfile profile) {}
    record Reading(Oven oven, double roomC, String location, Specimen specimen) {}

    private void inspect(String label) {
        Specimen reading = null;
        if (specimen != null) {
            var p = specimen.observe();
            var low = onRack ? Oven.cooling(roomC) : oven.tray();
            var high = onRack ? Oven.cooling(roomC) : oven.exposed();
            var set = IntStream.range(0,p.cells().size()).mapToDouble(specimen::setFraction).boxed().toList();
            reading = new Specimen(preparation,ThermalProbe.atM(p,p.geometry().lengthM()/2,low,high),
                    ThermalProbe.surface(p,false,low),ThermalProbe.surface(p,true,high),set,p);
        }
        String location = specimen == null ? "empty" : onRack ? "rack" : "oven";
        output.println(Report.oven(label,new Reading(oven,roomC,location,reading)));
    }
}
