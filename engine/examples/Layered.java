import java.util.ArrayList;
import java.util.Locale;
import org.gastronomica.*;

/** Public API only. Two adjacent layers, independent drainage and a restart. */
public class Layered {
    public static void main(String[] args) {
        var catalogue = Ingredients.builtIn();
        var grid = Geometry.slab(.018, .01, 18);
        var loads = new ArrayList<Mixture>();
        var laws = new ArrayList<MoistureMaterial>();
        for (int i = 0; i < grid.cells(); i++) {
            boolean coating = i < 3;
            // A porous starch-rich cap over a pressure-bearing interior.
            double v = grid.volumeM3(i);
            var m = new Mixture();
            if (coating) {
                m.add(catalogue.get("flour"), 420 * v, 20).add(catalogue.get("water"), 280 * v, 20);
            } else {
                m.add(catalogue.get("chicken"), 1040 * v, 8);
            }
            loads.add(m);
            laws.add(coating ? MoistureMaterial.defaults() : MoistureMaterial.muscle());
        }
        var sample = PorousFood.layers(loads, grid, Transport.defaults(), laws);
        var air = Boundary.air(85, 25, .9, .012, 1600);
        var plate = Boundary.contact(82, 220);
        System.out.println("s,cell,center_mm,temperature_C,water_g,associated_g,mobile_g,excess_g,void_fraction,drip_total_g");
        for (int i = 0; i <= 10; i++) {
            var p = sample.observe();
            for (int j = 0; j < p.cells().size(); j++) {
                var cell = p.cells().get(j);
                System.out.printf(Locale.ROOT, "%.0f,%d,%.3f,%.6f,%.8f,%.8f,%.8f,%.8f,%.6f,%.6f%n",
                        p.seconds(), j, cell.centerM() * 1000, cell.food().temperatureC(),
                        cell.food().kg(Component.WATER) * 1000, cell.associatedKg() * 1000,
                        cell.mobileKg() * 1000, cell.excessKg() * 1000, cell.porosity(), 1000 * p.balance().dripKg());
            }
            if (i == 10) break;
            if (i == 5) sample = PorousFood.restore(sample.save());
            sample.advance(120, air, plate, false, true);
        }
    }
}
