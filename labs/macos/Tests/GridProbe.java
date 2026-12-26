import java.util.List;
import java.util.Locale;

/** CSV comparison of equal simulated times and different finite-volume sampling depths. */
public final class GridProbe {
    private GridProbe() {}
    private record Run(String food, double thicknessMm, int panC, int h, int seconds) {}

    public static void main(String[] args) {
        System.out.println("sample,region,pan_C,h_W_per_m2K,t_s,n_cells,first_centre_mm,mass_g,evaporated_g,"
                + "drip_g,contact_cell_C,middle_C,air_cell_C,contact_water_fraction,contact_browning");
        for (var run : List.of(new Run("egg", 15, 180, 250, 60), new Run("bacon", 3, 210, 250, 180),
                new Run("steak", 28, 210, 250, 180), new Run("steak", 28, 230, 400, 180))) {
            for (int n : new int[]{16, 40, 96}) {
                var sample = new Experiment.Sample(run.food, 2, run.thicknessMm, 8, n);
                var conditions = new Experiment.Exposure(run.panC, 22, run.h, true, false);
                var x = new Experiment(sample, conditions, sample.project(), 0, 0);
                while (x.seconds() < run.seconds) x = x.step(60);
                double mass = 0, evaporated = 0, drip = 0;
                for (var c : x.columns()) {
                    mass += c.profile.massKg();
                    evaporated += c.profile.balance().evaporatedKg();
                    drip += c.profile.balance().dripKg();
                }
                for (var c : x.columns()) {
                    var cells = c.profile.cells();
                    var low = cells.getFirst().food();
                    var high = cells.getLast().food();
                    double midC = (cells.get(n / 2 - 1).food().temperatureC()
                            + cells.get(n / 2).food().temperatureC()) / 2;
                    System.out.printf(Locale.ROOT, "%s,%s,%d,%d,%d,%d,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f,%.6f%n",
                            run.food, c.name, run.panC, run.h, run.seconds, n, cells.getFirst().centerM() * 1000,
                            mass * 1000, evaporated * 1000, drip * 1000, low.temperatureC(), midC, high.temperatureC(),
                            low.moisture(), low.sensory().browning());
                }
            }
        }
    }
}
