import org.gastronomica.*;

/** Conditional fractions from public API instances, without advancing simulated time. */
public final class ButterProbe {
    public static void main(String[] args) {
        var butter = Ingredients.builtIn().get("butter");
        for (var arg : args) {
            double t = Double.parseDouble(arg);
            var generic = new Mixture().add(butter, .015, t).observe();
            var film = CookingMedium.butter(.015, t);
            double oldPct = 100 * (1 - generic.liquidFatKg() / generic.kg(Component.FAT));
            double newPct = 100 * film.solidFatKg() / film.fatKg();
            System.out.println(t + "," + oldPct + "," + newPct + "," + film.waterKg() / film.massKg());
        }
    }
}
