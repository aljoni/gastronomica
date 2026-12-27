package org.gastronomica.layered;

import org.gastronomica.Action;
import org.gastronomica.Environment;
import org.gastronomica.Ingredients;
import org.gastronomica.Mixture;
import org.gastronomica.MoistureProfile;
import org.gastronomica.Parameters;
import org.gastronomica.Transport;
import org.gastronomica.layered.LayeredOven.Layer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;

/** Manual resolution study. No recorder or renderer dependencies. See lasagne/Layers.md. */
public final class LayeredDiagnostic {
    private LayeredDiagnostic() {}

    // Synthetic loads exercise adjacent cold, hot, wet and dry materials before coupling to the protocol.
    private static List<Layer> synthetic() {
        var p = new Parameters(1, 0, 1, .06);
        var stock = Ingredients.builtIn();
        var wet = new Mixture(p).add(stock.get("beef"), .075, 70).add(stock.get("tomato"), .073, 70)
                .add(stock.get("onion"), .012, 70);
        var film = new Mixture(p).add(stock.get("flour"), .060, 20).add(stock.get("egg"), .030, 20)
                .advance(300, Environment.insulated(), Action.KNEAD, 1).rest(600);
        var gel = new Mixture(p).add(stock.get("milk"), .100, 80).add(stock.get("butter"), .010, 80)
                .add(stock.get("flour"), .010, 80).rest(300);
        var cold = new Mixture(p).add(stock.get("beef"), .006, 8).add(stock.get("butter"), .006, 8)
                .add(stock.get("flour"), .004, 8);
        var layers = new ArrayList<Layer>();
        for (int j = 0; j < 5; j++) {
            layers.add(new Layer("wet", wet, .0026, 3));
            layers.add(new Layer("film", film, .0013, 2));
            layers.add(new Layer("gel", gel, .002, 3));
            layers.add(new Layer("cold", cold, .0005, 2));
        }
        return layers;
    }

    // Reconstruct the default CLI study from unheld bulk inputs and portion masses.
    // This independent subdivision may differ in the last bit from progressive transfers.
    private static List<Layer> prepared(Path dir) throws IOException {
        var layers = new ArrayList<Layer>();
        var lines = Files.readAllLines(dir.resolve("transfer.csv"));
        for (String line : lines.subList(1, lines.size())) {
            String[] fields = line.split(",");
            if (!fields[2].matches("ragu|white|sheet[0-4]|cheese")) throw new IllegalArgumentException("Load");
            var bulk = Mixture.restore(Files.readAllBytes(dir.resolve(fields[2] + ".gmst")));
            double fraction = Double.parseDouble(fields[4]) / bulk.observe().massKg();
            if (abs(fraction - 1) > 1e-12) bulk = bulk.split(fraction);
            var a = bulk.observe();
            if (abs(a.seconds() - Double.parseDouble(fields[3])) > 1e-8
                    || abs(a.temperatureC() - Double.parseDouble(fields[5])) > 1e-8)
                throw new IllegalArgumentException("Use unheld standard input checkpoints");
            double height = Double.parseDouble(fields[15]) * .001;
            layers.add(new Layer(fields[1], bulk, height, Integer.parseInt(fields[16])));
        }
        return layers;
    }

    private static final class Oscillation {
        private double last, previous;
        private double weakest, amplitude;
        private int count, longest;

        // A reversal has to alternate sign for three consecutive increments.
        // Also record the longest such run above the given resolution floor.
        void update(double value, double resolution) {
            double change = value - last;
            last = value;
            if (abs(change) <= resolution) count = 0;
            else if (count == 0 || change * previous >= 0) {
                count = 1;
                weakest = abs(change);
            } else {
                count++;
                weakest = min(weakest, abs(change));
                if (count >= 3) amplitude = max(amplitude, weakest);
            }
            previous = change;
            longest = max(count, longest);
        }
    }

    private static void run(List<Layer> original, int refinement, double dt, boolean moving, double setting) {
        var layers = original.stream().map(l -> new Layer(l.id(), l.load(), l.thicknessM(),
                l.cells() * refinement)).toList();
        var x = new LayeredOven(layers, .06, dt, moving);
        var start = x.observe();
        int n = start.cells().size();
        var temperature = new Oscillation[n];
        var moisture = new Oscillation[n];
        double massError = 0, energyError = 0, peakFill = 0, peakT = 0, peakW = 0;
        int runT = 0, runW = 0;
        for (int step = 0; step <= 2700/dt; step++) {
            double t = step * dt;
            if (step > 0) {
                if (t <= 1800) x.bake(dt, setting);
                else x.rest(dt, 22);
            }
            MoistureProfile p = x.observe();
            var ledger = x.ledger();
            massError = max(massError, abs(ledger.residualKg()));
            energyError = max(energyError, abs(ledger.residualJ()));
            if (!(massError < 1e-10 && energyError < 1e-5)) throw new ArithmeticException("Balance failure");
            for (int i = 0; i < n; i++) {
                var cell = p.cells().get(i);
                var a = cell.food();
                double w = a.kg(WATER), f = a.kg(FAT), pr = a.kg(PROTEIN);
                double occupied = w / 997 + f / 925 + pr / 1330 + (a.massKg() - w - f - pr) / 1550;
                peakFill = max(peakFill, occupied / cell.volumeM3());
                if (step > 0) {
                    temperature[i].update(a.temperatureC(), 1e-8);
                    moisture[i].update(a.moisture(), 1e-10);
                    peakT = max(peakT, temperature[i].amplitude);
                    peakW = max(peakW, moisture[i].amplitude);
                    runT = max(runT, temperature[i].longest);
                    runW = max(runW, moisture[i].longest);
                }
                if (step == 0 || t == 1800) {
                    temperature[i] = new Oscillation();
                    moisture[i] = new Oscillation();
                    temperature[i].last = a.temperatureC();
                    moisture[i].last = a.moisture();
                }
            }
            if (t == 1800 || t == 2700) {
                System.out.println(setting + "," + n + "," + dt + "," + moving + "," + t + "," + p.meanC()
                        + "," + p.massKg() + "," + p.waterKg() + "," + p.geometry().lengthM() * 1000 + ","
                        + peakFill + "," + massError + "," + energyError + "," + peakT + "," + runT + ","
                        + peakW + "," + runW);
            }
        }
    }

    // Deliberately disable liquid mobility to separate vapour fluxes in a limiting case.
    // Report every sampled interval that cannot be explained by one-directional evaporation.
    private static void vapor(List<Layer> layers, double setting) {
        var x = new LayeredOven(layers, .06, .5, LayeredOven.Dish.stainless(),
                new Transport(0, 25000, 0, true), 0, 1);
        var before = x.observe().balance();
        for (int t = 10; t <= 2700; t += 10) {
            if (t <= 1800) x.bake(10, setting);
            else x.rest(10, 22);
            var after = x.observe().balance();
            double out = after.evaporatedKg() - before.evaporatedKg();
            double in = after.condensedKg() - before.condensedKg();
            double steam = after.steamKg() - before.steamKg();
            double net = out - in;
            double energy = after.vaporJ() - before.vaporJ();
            double ambient = t <= 1800 ? setting : 22;
            double exported = energy + in * (2674400 + 1735 * (ambient - 100));
            if (!(out >= steam - 1e-12 && in >= 0 && steam >= 0
                    && exported >= 2500900 * out - 1e-5 && exported <= 2986700 * out + 1e-5))
                throw new ArithmeticException("Gross vapour enthalpy out of range at " + t);
            if (energy < min(2500900 * net, 2986700 * net) - 1e-5
                    || energy > max(2500900 * net, 2986700 * net) + 1e-5)
                System.out.println(setting + "," + t + "," + steam + "," + out + "," + in + ","
                        + net + "," + energy + "," + exported);
            before = after;
        }
    }

    /** No arguments for an independent synthetic stack, or the default study directory for input loads. */
    public static void main(String[] args) throws IOException {
        if (args.length == 2 && args[1].equals("--vapour")) {
            var input = prepared(Path.of(args[0]));
            System.out.println("ovenC,endS,steamKg,outKg,inKg,netKg,netJ,outJ");
            vapor(input, 180);
            vapor(input, 160);
            return;
        }
        if (args.length > 1) throw new IllegalArgumentException("Expected [DEFAULT_RUN [--vapour]]");
        boolean pilot = args.length == 1;
        List<Layer> layers = pilot ? prepared(Path.of(args[0])) : synthetic();
        System.out.println("ovenC,cells,dt,moving,t,meanC,kg,waterKg,depthMm,maxFill,maxResidualKg,maxResidualJ,"
                + "maxAlternatingC,maxRunT,maxAlternatingMoisture,maxRunW");
        if (pilot) {
            for (double setting : new double[]{180, 160}) {
                run(layers, 1, .5, true, setting);
                run(layers, 1, .25, true, setting);
                run(layers, 2, .5, true, setting);
            }
        } else {
            for (boolean moving : new boolean[]{false, true}) {
                for (int n : new int[]{1, 2}) {
                    for (double dt : new double[]{1, .5}) run(layers, n, dt, moving, 180);
                }
            }
        }
    }
}
