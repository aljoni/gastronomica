import java.util.Locale;
import org.gastronomica.*;

public class FirstSlab {
    public static void main(String[] args) {
        var beef = Ingredients.builtIn().get("beef");
        var load = new Mixture().add(beef, 0.032, 8);
        var food = PorousFood.uniform(load, Geometry.slab(0.006, 0.005, 40),
                Transport.defaults(), MoistureMaterial.muscle());
        var pan = Boundary.contact(170, 310);
        var air = Boundary.air(25, 10, 0.9, 0.008, 1200);

        food.advance(60, pan, air);
        var state = food.observe();
        System.out.printf(Locale.ROOT, "%.2f g, mean %.2f °C%n",
                1000 * state.massKg(), state.meanC());
    }
}
