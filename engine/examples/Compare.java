import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import org.gastronomica.Action;
import org.gastronomica.Environment;
import org.gastronomica.Ingredients;
import org.gastronomica.Mixture;
import org.gastronomica.Observation;
import org.gastronomica.Parameters;
import org.gastronomica.ProcessModel;

/** External Java 21 consumer. Run with the core JAR as the only class path entry. */
public final class Compare {
    private Compare() {}

    /** A constant input of heat in addition to the built-in environment. */
    private record Heater(double watts) implements ProcessModel {
        public String key() { return "heater.v1." + watts; }
        public Change apply(Observation sample, Step step, double memory) {
            double joules = watts * step.seconds();
            return new Change(Map.of(), joules, memory + joules / sample.massKg());
        }
    }

    public static void main(String[] args) throws Exception {
        var ingredients = Ingredients.builtIn();
        var heater = new Heater(45);
        var base = new Mixture(Parameters.defaults(), heater)
                .add(ingredients.get("milk"), 0.45, 15);
        var thin = Mixture.restore(base.save(), heater);
        base.add(ingredients.get("cornstarch"), 0.03, 20);
        thin.add(ingredients.get("cornstarch"), 0.003, 20);
        var bath = new Environment(94, 14, 0, 0);
        Function<Observation, Double> body = sample -> sample.texture().consistency();
        for (var mixture : new Mixture[]{base, thin}) {
            mixture.advance(1200, bath, Action.STIR, 0.5);
            var reading = mixture.observe();
            System.out.printf(Locale.ROOT, "%.1f °C, consistency %.3f, heater %.0f J/kg%n",
                    reading.temperatureC(), mixture.evaluate(body), reading.modelMemory().get(heater.key()));
        }
        if (base.evaluate(body) <= thin.evaluate(body)) throw new AssertionError("Starch response");
        if (args.length != 0) {
            var target = Path.of(args[0]);
            Files.write(target, base.save(), java.nio.file.StandardOpenOption.CREATE_NEW);
            var resumed = Mixture.restore(Files.readAllBytes(target), heater);
            if (!resumed.observe().equals(base.observe())) throw new AssertionError("Restore mismatch");
        }
    }
}
