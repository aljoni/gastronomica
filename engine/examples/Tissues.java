import org.gastronomica.*;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Locale;

/** Run from the project root. Pass two IDs to model a hypothetical layered sample. */
public class Tissues {
    private static final Geometry GRID = Geometry.slab(.018, .01, 18);
    private static final Transport PASSIVE = new Transport(0, 0, 0, false);
    private static final Boundary PLATE = Boundary.contact(80, 250);

    public static void main(String[] args) throws Exception {
        var dir = Path.of("examples/materials");
        var profiles = MaterialProfiles.load(dir.resolve("animal.tsv"),
                Ingredients.load(dir.resolve("reference.tsv")));
        if (args.length == 1 && args[0].equals("--tsv")) {
            System.out.print(profiles.toTsv());
            return;
        }
        System.out.println("low\thigh\tinitialLowK_WmK\tinitialHighK_WmK\tcenterC\tremainingKg");
        var materials = profiles.ingredients();
        if (args.length == 0) {
            for (var material : materials.all().values()) run(material, material);
        } else if (args.length == 2) {
            run(materials.get(args[0]), materials.get(args[1]));
        } else throw new IllegalArgumentException("Expected no args, two material IDs or --tsv");
    }

    private static void run(Ingredient low, Ingredient high) {
        var layers = new ArrayList<Mixture>();
        for (int i = 0; i < GRID.cells(); i++) {
            var material = i < GRID.cells() / 2 ? low : high;
            layers.add(new Mixture().add(material, GRID.volumeM3(i) * material.densityKgM3(), 12));
        }
        var slab = SpatialFood.layers(layers, GRID, PASSIVE);
        var start = slab.observe().cells();
        var end = slab.advance(300, PLATE, PLATE).observe();
        double mid = .5 * (end.cells().get(8).food().temperatureC() + end.cells().get(9).food().temperatureC());
        System.out.printf(Locale.ROOT, "%s\t%s\t%.4f\t%.4f\t%.3f\t%.6f%n", low.id(), high.id(),
                start.getFirst().conductivityWPerMK(), start.getLast().conductivityWPerMK(), mid, end.massKg());
    }
}
