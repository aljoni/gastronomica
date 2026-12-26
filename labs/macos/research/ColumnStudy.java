import org.gastronomica.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;
import java.util.TreeSet;

/**
 * Core 0.4.0 counterfactuals. Compile separately from Lab 0.2.
 * All use actual public API calls in the original fixed-domain library.
 */
public final class ColumnStudy {
    private static final Ingredients CATALOGUE = Ingredients.builtIn();

    private static MoistureMaterial disconnected() {
        var d = MoistureMaterial.defaults();
        return new MoistureMaterial(d.proteinSites(), d.fibreSites(), d.starchSites(), d.gelSites(),
            d.affinity(), d.matrixSolubility(), 0, d.permeabilityM2(), d.modulusPa(),
            d.wetCapacity(), d.capacityDrop(), d.midpointC(), d.slopePerK());
    }

    private static PorousFood column(String name, double mm, int n, double fixedK) {
        var white = CATALOGUE.get("egg_white");
        var yolk = CATALOGUE.get("yolk");
        boolean dome = name.startsWith("dome");
        var grid = Geometry.slab(mm / 1000, dome ? .0012 : .004, n);
        var p = new Parameters(name.equals("shortStep") ? .25 : 1, 1, 1, .06);
        var t = new Transport(1e-9, 25000, fixedK, !name.equals("passive"));
        var m = name.equals("noGasPath") ? disconnected() : MoistureMaterial.defaults();
        if (!dome) {
            var mixture = new Mixture(p).add(white, white.densityKgM3() * grid.volumeM3(), 12);
            return PorousFood.uniform(mixture, grid, t, m);
        }
        var layers = new ArrayList<Mixture>();
        for (int i = 0; i < n; i++) {
            double f = Math.clamp(2.0 * n / mm - i, 0, 1);
            double v = grid.volumeM3(i);
            var load = new Mixture(p);
            if (f > 0) load.add(white, f * v * white.densityKgM3(), 12);
            if (f < 1) load.add(yolk, (1 - f) * v * yolk.densityKgM3(), 12);
            layers.add(load);
        }
        return PorousFood.layers(layers, grid, t, Collections.nCopies(n, m));
    }

    private static void run(String name, double mm, int n) {
        var state = column(name, mm, n, 0);
        if (name.equals("wetK")) state = column(name, mm, n, state.observe().cells().getFirst().conductivityWPerMK());
        var low = Boundary.contact(260, name.equals("lowContact") ? 125 : 250);
        // Keep the pressure-to-mass coefficient k_m/(R_v T_air) unchanged in the warmer-air case.
        double air = name.equals("warmAir") ? 45 : 25;
        double film = (name.equals("weakFilm") ? .0008 : .008) * ((air + 273.15) / 298.15);
        var high = Boundary.air(air, 10, .9, film, 1200);
        double area = state.geometry().scale();
        var times = new TreeSet<>(java.util.List.of(0, 102, 185, 585, 1907, 3601));
        for (int t = 10; t <= 3600; t += 10) times.add(t);
        var old = state.observe().balance();
        int last = 0;
        for (int t : times) {
            int dt = t - last;
            if (dt > 0) state.advance(dt, low, high, true, true);
            var s = state.observe();
            var b = s.balance();
            var a = s.cells();
            var top = a.getLast();
            double resistance = 0;
            for (var c : a) resistance += c.volumeM3() / area / c.conductivityWPerMK();
            double middle = (a.get(n / 2 - 1).food().temperatureC() + a.get(n / 2).food().temperatureC()) / 2;
            System.out.print(name + "," + n + "," + mm + "," + t + "," + dt);
            for (double x : new double[] { a.getFirst().food().temperatureC(), middle,
                    top.food().temperatureC(), s.waterKg() * 1000, top.food().moisture(),
                    top.activity(), top.pressurePa(), top.porosity(), top.conductivityWPerMK(),
                    resistance, top.food().texture().coagulated(), b.residualJ(), b.residualKg() * 1000 }) {
                System.out.print("," + x);
            }
            if (dt == 0) System.out.println(",,,,,");
            else {
                double steam = b.steamKg() - old.steamKg();
                double filmNet = b.evaporatedKg() - old.evaporatedKg() - steam - b.condensedKg() + old.condensedKg();
                System.out.println("," + ((b.lowHeatJ() - old.lowHeatJ()) / dt)
                    + "," + ((b.highHeatJ() - old.highHeatJ()) / dt)
                    + "," + ((b.vaporJ() - old.vaporJ()) / dt)
                    + "," + (filmNet * 1e6 / dt) + "," + (steam * 1e6 / dt));
            }
            old = b;
            last = t;
        }
    }

    public static void main(String[] args) {
        Locale.setDefault(Locale.ROOT);
        System.out.println("case,cells,depthMm,seconds,intervalS,bottomC,centreC,topC,waterG,topWetFraction,"
            + "topActivity,topVapourPa,topPorosity,topK_W_mK,resistance_m2K_W,topCoagulated,residualJ,"
            + "residualG,contactW,airW,vapourOutW,filmNetOutMgS,ventOutMgS");
        for (String name : new String[]{"reference","wetK","lowContact","warmAir","weakFilm","noGasPath","passive","shortStep"})
            run(name, 5, 40);
        for (int n : new int[]{16, 64, 96}) run("grid" + n, 5, n);
        for (int mm : new int[]{9, 15, 21}) run("dome" + mm, mm, 40);
    }
}
