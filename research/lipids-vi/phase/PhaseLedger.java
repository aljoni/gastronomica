import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.gastronomica.Component;
import org.gastronomica.Ingredients;
import org.gastronomica.LipidHeating;

/** Lipids I monotone branch. Origin lots remain separate even in the same vessel. */
final class PhaseLedger {
    static final double L = 61960;
    static final String VERSION = "AMF-2024/dsc/1";

    static LipidHeating load() throws Exception {
        var raw = Files.readAllLines(Path.of("../../lipids/paths.csv"));
        if (!raw.removeFirst().equals("C,pNMR,DSC")) throw new IllegalArgumentException("schema");
        var knots = new ArrayList<LipidHeating.Knot>();
        double base = Double.parseDouble(raw.getFirst().split(",")[2]);
        for (String line : raw) {
            String[] f = line.split(",");
            knots.add(new LipidHeating.Knot(Double.parseDouble(f[0]), Double.parseDouble(f[1]),
                                          L*(base-Double.parseDouble(f[2]))));
        }
        return new LipidHeating(Ingredients.builtIn().get("butter"), VERSION, knots);
    }

    record Lot(String origin, double kg, double initialC, double currentC, double suppliedJ) {
        Lot {
            if (origin.isBlank() || !(kg>0 && currentC>=initialC && suppliedJ>=0 &&
                Double.isFinite(kg+initialC+currentC+suppliedJ)))
                throw new IllegalArgumentException("invalid lot");
        }
        double energy(LipidHeating path) {
            var point = path.at(currentC);
            double stored = kg*point.enthalpyJPerKg();
            check(stored - kg*path.at(initialC).enthalpyJPerKg() - suppliedJ,1e-10);
            return stored;
        }
        Lot warm(LipidHeating path, double targetC) {
            if (!(targetC>=currentC)) throw new IllegalArgumentException("unsupported cooling");
            double input = kg*(path.at(targetC).enthalpyJPerKg()-path.at(currentC).enthalpyJPerKg());
            double next = path.heated(currentC,kg,input).temperatureC();
            check(next-targetC,1e-11);
            return new Lot(origin,kg,initialC,next,suppliedJ+input);
        }
    }

    /** One origin lane with either a charged source or a charged receiver. */
    record Lane(Optional<Lot> source, Optional<Lot> receiver) {
        Lane {
            if (source.isPresent()==receiver.isPresent())
                throw new IllegalArgumentException("expect one stock");
        }
        Lane transferIntact(LipidHeating path, String receiverProfile, String receiverDatum, double kgOut) {
            var lot = source.orElseThrow(() -> new IllegalArgumentException("source empty"));
            if (!(receiverProfile.equals(path.path()) && receiverDatum.equals("10C")
                    && kgOut==lot.kg())) throw new IllegalArgumentException("incompatible or partial transfer");
            lot.energy(path);
            return new Lane(Optional.empty(),source);
        }
    }

    static void check(double gap,double tol) {
        if (!(Math.abs(gap)<=tol)) throw new AssertionError(gap);
    }
    static void reject(Runnable f) {
        try { f.run(); }
        catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("missing refusal");
    }
    public static void main(String[] args) throws Exception {
        var path = load();
        var m = path.material();
        var dir = Path.of(args[0]);
        var stocks = new StringBuilder("origin,path,initial_C,temperature_C,kg,solid_kg,liquid_kg,water_kg,other_kg,sensible_J,excess_J,stored_J,supplied_J\n");
        var alternatives = new StringBuilder("temperature_C,liquid_fraction,bulk_excess_J_per_kg_fat,liquid_excess_A_J_per_kg,liquid_excess_B_J_per_kg,difference_per_g_J\n");
        double fat = m.fraction(Component.FAT);
        for (var node : path.knots()) {
            var p = path.at(node.temperatureC());
            double x = p.liquidFraction(), q = p.transitionJPerKg()/fat;
            // Two possible allocations of the same lipid-average excess. Neither is adopted.
            double a = q, b = q/x;
            check(x*a + (1-x)*a - q,1e-10);
            check(x*b - q,1e-10);
            alternatives.append(p.temperatureC()+","+x+","+q+","+a+","+b+","+(b-a)*.001+"\n");
        }
        var lots = List.of(new Lot("A",.012,10,10,0), new Lot("B",.008,20,20,0));
        double start = 0, input = 0, end = 0, total = 0, liquid = 0;
        for (var source : lots) {
            start += source.energy(path);
            var lot = source;
            for (double t : new double[]{10,20,30,35}) {
                if (t < source.initialC()) continue;
                lot = lot.warm(path,t);
                if (t==30) {
                    Lot first = lot;
                    var before = new Lane(Optional.of(first),Optional.empty());
                    reject(() -> first.warm(path,20));
                    reject(() -> before.transferIntact(path,path.path(),"10C",.001));
                    reject(() -> before.transferIntact(path,path.path(),"0C",first.kg()));
                    reject(() -> before.transferIntact(path,"uncharacterised", "10C",first.kg()));
                    var after = before.transferIntact(path,path.path(),"10C",first.kg());
                    reject(() -> after.transferIntact(path,path.path(),"10C",first.kg()));
                    lot = after.receiver().orElseThrow();
                    if (!lot.equals(first) || after.source().isPresent()) throw new AssertionError("transfer");
                }
                var p=path.at(lot.currentC());
                double w = lot.kg()*m.fraction(Component.WATER);
                double l = lot.kg()*fat*p.liquidFraction(), s = lot.kg()*fat*p.solidFraction();
                double nonfat = lot.kg()*(m.fraction(Component.PROTEIN)+m.fraction(Component.LACTOSE));
                check(l+s+w+nonfat-lot.kg(),1e-15);
                stocks.append(lot.origin()+","+path.path()+","+lot.initialC()+","+lot.currentC()+","+
                        lot.kg()+","+s+","+l+","+w+","+nonfat+","+lot.kg()*p.sensibleJPerKg()+","+
                        lot.kg()*p.transitionJPerKg()+","+lot.energy(path)+","+lot.suppliedJ()+"\n");
            }
            check(lot.suppliedJ()-source.warm(path,35).suppliedJ(),1e-10);
            input+=lot.suppliedJ();
            end+=lot.energy(path);
            total+=lot.kg();
            liquid+=lot.kg()*fat*path.at(lot.currentC()).liquidFraction();
        }
        check(total-.02,1e-15);
        check(liquid-.02*.811*(1-.0023),1e-15);
        check(end-start-input,1e-10);
        check(end-(.02*2398.19*25+.02*.811*L*(.4907-.0001)),1e-10);
        reject(() -> path.at(4));
        reject(() -> path.at(55));
        reject(() -> path.heated(30,.02,-1));
        Files.writeString(dir.resolve("lots.csv"),stocks,StandardOpenOption.CREATE_NEW);
        Files.writeString(dir.resolve("partition.csv"),alternatives,StandardOpenOption.CREATE_NEW);
        System.out.println("PASS intact lots, 13 refusals, initial_J="+start+" supplied_J="+input+
                           " stored_J="+end+" residual_J="+(end-start-input));
    }
}
