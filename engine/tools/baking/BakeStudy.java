import org.gastronomica.*;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Prespecified scenario contrasts. No measurement files, fitting, or graphical host. */
public final class BakeStudy {
    private BakeStudy() {}

    private record Case(String label, int ovenC, double waterRatio, int depthMm, int proofS,
                        int cells, double step, boolean moving) {
        PorousFood slab() {
            var m = WheatDough.proofed(.300, waterRatio, 26, proofS);
            double h = depthMm / 1000.;
            return moving ? WheatDough.slab(m, h, cells)
                    : PorousFood.uniform(m, Geometry.slab(h, m.observe().volumeM3() / h, cells),
                            Transport.defaults(), MoistureMaterial.defaults());
        }
    }

    private static final List<Case> CASES = List.of(
        new Case("reference", 210, .65, 45, 3600, 40, 1, true),
        new Case("cooler",    180, .65, 45, 3600, 40, 1, true),
        new Case("hotter",    240, .65, 45, 3600, 40, 1, true),
        new Case("drier",     210, .55, 45, 3600, 40, 1, true),
        new Case("wetter",    210, .75, 45, 3600, 40, 1, true),
        new Case("thin",      210, .65, 30, 3600, 40, 1, true),
        new Case("thick",     210, .65, 60, 3600, 40, 1, true),
        new Case("no_rest",   210, .65, 45,    0, 40, 1, true),
        new Case("long_rest", 210, .65, 45, 5400, 40, 1, true),
        new Case("fixed",     210, .65, 45, 3600, 40, 1, false),
        new Case("coarse",    210, .65, 45, 3600, 20, 1, true),
        new Case("fine",      210, .65, 45, 3600, 80, 1, true),
        new Case("half",      210, .65, 45, 3600, 40, .5, true),
        new Case("quarter",   210, .65, 45, 3600, 40, .25, true)
    );

    private static PrintWriter output(Path path, String header) throws IOException {
        var out = new PrintWriter(Files.newBufferedWriter(path, StandardCharsets.UTF_8));
        out.println(header);
        return out;
    }

    private static double centre(MoistureProfile p, Boundary low, Boundary high) {
        return ThermalProbe.atM(p, .5 * p.geometry().lengthM(), low, high);
    }

    /** Material values are reported on the nearest sampled cell, no reconstructed moisture BC. */
    private static int nearest(MoistureProfile p) {
        int best = 0;
        double x = .5 * p.geometry().lengthM();
        for (int i = 1; i < p.geometry().cells(); i++) {
            if (Math.abs(p.geometry().centerM(i) - x) < Math.abs(p.geometry().centerM(best) - x)) best = i;
        }
        return best;
    }

    private static void trial(Case c, PrintWriter out, PrintWriter layers) {
        var body = c.slab();
        var oven = Oven.at(c.ovenC);
        for (int at : new int[]{0, 120, 300, 600, 900, 1200, 1500, 1800, 2100, 2160, 2400, 2700, 3300}) {
            boolean rack = at > 2100;
            for (int n = (int) Math.round((at - body.observe().seconds()) / c.step); n > 0; n--) {
                if (rack) {
                    oven = oven.advance(c.step);
                    Oven.cool(22, c.step, body);
                } else oven = oven.advance(c.step, body);
            }
            var lo = rack ? Oven.cooling(22) : oven.tray();
            var hi = rack ? Oven.cooling(22) : oven.exposed();
            var p = body.observe();
            int index = nearest(p);
            var core = p.cells().get(index);
            var top = p.cells().getLast();
            var b = p.balance();
            double bubbles = p.cells().stream().mapToDouble(k -> k.food().bubbleCo2Kg()).sum();
            if (oven.seconds() != at || p.seconds() != at || Math.abs(b.residualJ()) > 1e-5
                    || Math.abs(b.residualKg()) > 1e-11) throw new AssertionError(c.label + " at " + at);
            out.printf("%s,%d,%.2f,%d,%d,%d,%.2f,%s,%d,%s,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%d,%.6f,%.6f,"
                    + "%.6f,%.6f,%.6f,%s,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6e,%.6e%n",
                    c.label, c.ovenC, c.waterRatio, c.depthMm, c.proofS, c.cells, c.step, c.moving, at, rack ? "rack" : "tray",
                    p.massKg() * 1e3, p.waterKg() * 1e3, p.geometry().lengthM() * 1e3, p.geometry().volumeM3() * 1e6,
                    bubbles * 1e3, b.ventedCo2Kg() * 1e3, index, core.centerM() * 1e3, centre(p, lo, hi),
                    core.food().moisture(), core.food().texture().gelatinized(), core.food().texture().coagulated(),
                    c.moving ? String.format("%.6f", body.setFraction(index)) : "",
                    top.food().temperatureC(), ThermalProbe.surface(p, true, hi).temperatureC(),
                    ThermalProbe.surface(p, false, lo).temperatureC(), top.food().moisture(), top.structure().crust(),
                    top.food().sensory().browning(), b.evaporatedKg() * 1e3, b.condensedKg() * 1e3,
                    b.lowHeatJ(), b.highHeatJ(), b.vaporJ(), b.residualJ(), b.residualKg());
            if (c.label.equals("reference")) {
                for (int i = 0; i < c.cells; i++) {
                    var cell = p.cells().get(i);
                    var f = cell.food();
                    layers.printf("%d,%d,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f%n",
                            at, i, p.geometry().faceM(i) * 1e3, p.geometry().faceM(i + 1) * 1e3, f.massKg() * 1e3,
                            f.temperatureC(), f.moisture(), cell.activity(), cell.porosity(), f.bubbleCo2Kg() * 1e3,
                            f.texture().gelatinized(), f.texture().coagulated(), body.setFraction(i), cell.structure().crust(),
                            f.sensory().browning());
                }
            }
        }
    }

    /** Inputs specified separately from the reference outcomes. 1 s first crossing, right censored. */
    private static void proxy(PrintWriter out) {
        var prepared = WheatDough.proofed(.700, 1715. / 2700, 30, 2400);
        for (int depth : new int[]{90, 45}) {
            for (int c : new int[]{200, 220, 240}) {
                var oven = Oven.at(c);
                var body = WheatDough.slab(prepared, depth / 1000., 40);
                var p = body.observe();
                double start = p.massKg();
                int[] targets = {90, 95, 98};
                int next = 0;
                for (int i = 1; i <= 5400 && next < targets.length; i++) {
                    oven = oven.advance(1, body);
                    p = body.observe();
                    double middle = centre(p, oven.tray(), oven.exposed());
                    while (next < targets.length && (middle >= targets[next] || i == 5400)) {
                        int target = targets[next++];
                        out.printf("%d,%d,%d,%s,%d,%.6f,%.6f,%.6f,%.6f,%.6f,%.6e,%.6e%n",
                                depth, c, target, middle >= target, i, middle, p.geometry().lengthM() * 1e3, start * 1e3,
                                p.massKg() * 1e3, 100 * (1 - p.massKg() / start), p.balance().residualJ(),
                                p.balance().residualKg());
                    }
                }
            }
        }
    }

    private static void timing(PrintWriter out) {
        for (int n : new int[]{20, 40, 80}) for (boolean moving : new boolean[]{false, true}) {
            var prepared = new Case("timing", 210, .65, 45, 3600, n, 1, moving).slab();
            long[] durations = new long[5];
            double check = 0;
            for (int warm = -2; warm < durations.length; warm++) {
                var body = prepared.copy();
                var oven = Oven.at(210);
                long begin = System.nanoTime();
                for (int i = 0; i < 2100; i++) oven = oven.advance(1, body);
                long elapsed = System.nanoTime() - begin;
                if (warm >= 0) durations[warm] = elapsed;
                check += body.observe().massKg();
            }
            Arrays.sort(durations);
            out.printf("%d,%s,%.3f,%.3f,%.3f,%.3f,%.9f%n", n, moving, durations[0] / 1e6,
                    durations[2] / 1e6, durations[4] / 1e6, 2100e9 / durations[2], check);
        }
    }

    public static void main(String[] args) throws IOException {
        Locale.setDefault(Locale.ROOT);
        var folder = Path.of(args[0]);
        try (var out = output(folder.resolve("proxy.csv"), "initial_mm,oven_C,target_C,reached,observation_s,centre_C,"
                + "height_mm,start_g,mass_g,loss_percent,residual_J,residual_kg")) {
            proxy(out);
            if (out.checkError()) throw new IOException("Writing proxy predictions failed");
        }
        try (var out = output(folder.resolve("treatments.csv"), "case,oven_C,hydration,initial_mm,proof_s,cells,step_s,"
                + "aerated,time_s,location,mass_g,water_g,height_mm,volume_ml,bubble_co2_g,vented_co2_g,nearest_cell,"
                + "nearest_depth_mm,centre_C,centre_water_fraction,centre_gelatinized,centre_coagulated,centre_set,"
                + "top_cell_C,top_probe_C,bottom_probe_C,top_water_fraction,top_crust,top_browning,evaporated_g,"
                + "condensed_g,tray_face_J,upper_face_J,vapor_J,residual_J,residual_kg");
             var layers = output(folder.resolve("profiles.csv"), "time_s,cell,low_mm,high_mm,mass_g,cell_C,"
                + "water_fraction,activity,porosity,bubble_co2_g,gelatinized,coagulated,set,crust,browning")) {
            for (var c : CASES) trial(c, out, layers);
            if (out.checkError() || layers.checkError()) throw new IOException("Writing study failed");
        }
        if (args.length > 1 && args[1].equals("--time")) {
            try (var out = output(folder.resolve("performance.csv"),
                    "cells,aerated,min_ms,median_ms,max_ms,median_simulated_s_per_s,check_kg")) {
                timing(out);
                if (out.checkError()) throw new IOException("Writing timings failed");
            }
        }
    }
}
