import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.StringJoiner;
import org.gastronomica.*;

/** Headless phase benchmark. Independent experimental definitions consume Core. */
public final class HeatContactStudy {
    private static final Ingredients ITEMS = Ingredients.builtIn();
    private static BufferedWriter table(Path directory, String name, String header) throws IOException {
        var stream = Files.newBufferedWriter(directory.resolve(name), StandardOpenOption.CREATE_NEW);
        row(stream, header);
        return stream;
    }
    private static void row(BufferedWriter stream, Object... values) throws IOException {
        var line = new StringJoiner(",");
        for (var value : values) {
            if (value instanceof Double d && !Double.isFinite(d)) throw new ArithmeticException();
            line.add(value.toString());
        }
        stream.write(line + "\n");
    }
    private static Mixture water(double kg, double c) {
        return new Mixture().add(ITEMS.get("water"), kg, c);
    }
    private static Mixture hot() {
        var reservoir = new Environment(95, 8, 0, 0);
        return water(.2, 22).advance(112, reservoir, Action.STIR, .4);
    }
    private static void pair(BufferedWriter trace, BufferedWriter inputs, String name,
                             Mixture bath, Mixture cold, double g) throws IOException {
        var a = bath.observe();
        var b = cold.observe();
        var equilibrium = bath.combinedWith(cold).observe();
        var pair = PhaseExchange.start(a,b,g);
        row(inputs,name,a.massKg(),a.temperatureC(),a.seconds(),a.ledger().heatJ(),b.massKg(),
                b.temperatureC(),g,equilibrium.temperatureC(),equilibrium.iceKg());
        var running = pair;
        for (int t = 0; t <= 1200; ++t) {
            if (t != 0) running = running.advance(.25).advance(.75);
            var r = running.read();
            if (!r.equals(pair.advance(t).read())) throw new IllegalStateException("Sampling dependence");
            row(trace,name,t,r.liquidKg(),r.liquidC(),r.iceKg(),r.iceC(),r.sensibleJ(),r.fusionJ(),
                    r.enthalpyJ(),r.errorJ());
        }
    }
    public static void main(String[] args) throws IOException {
        var to = Path.of(args[0]);
        try (var trace = table(to,"contact.csv","case,s,liquid_kg,liquid_C,ice_kg,ice_C,warming_J,fusion_J,H_J,error_J");
             var inputs = table(to,"inputs.csv","case,liquid_kg,liquid_C,preparation_s,preheat_J,ice_kg,ice_C,G_W_K,ideal_C,ideal_ice_kg");
             var limits = table(to,"partition.csv","water_kg,water_C,butter_kg,butter_C,charge_J_K,fat_kg,initial_solid_kg,L_J_kg,limit_C,remaining_solid_kg,liquid_fat_kg,sensible_J,fusion_J,transfer_J,error_J")) {
            for (double g : new double[]{0, .25, 1, 4}) {
                pair(trace,inputs,"hot_"+g,hot(),water(.04,-12),g);
            }
            pair(trace,inputs,"colder",hot(),water(.04,-20),1);
            pair(trace,inputs,"limited",water(.1,8),water(.09,-8),1);
            for (double t : new double[]{25, 70}) for (double m : new double[]{.02,.2}) {
                for (double l : new double[]{0,68320,75000,77440}) {
                    var w = water(m,t).observe();
                    var spec = CookingMedium.Charge.from(ITEMS.get("butter"), .015, 4, -16, 36, l, .04, .001, 250);
                    var medium = CookingMedium.start(spec);
                    var r = PhaseExchange.partitionLimit(w, medium);
                    row(limits,m,t,r.chargeKg(),medium.temperatureC(),
                            spec.dryCapacityJPerK() + spec.waterKg()*Component.WATER.cp(),
                            medium.fatKg(),medium.solidFatKg(),l,r.temperatureC(),r.solidFatKg(),
                            r.liquidFatKg(),r.sensibleJ(),r.fusionJ(),r.transferredJ(),r.errorJ());
                }
            }
        }
    }
}
