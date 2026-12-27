import org.gastronomica.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Carry-over control on released Core 0.10.0. Each arm owns three finite plates. */
public final class Carry {
    static final double ROOM = 22, TARGET = 180;
    static final Boundary AIR = Boundary.air(ROOM, 10, .9, .008, 1200);
    static final Boundary DRY = Boundary.contact(ROOM, 310); // replaced by actual plate temperature
    static final Ingredient PROBE = new Ingredient("probe",
        Map.of(Component.WATER, .8, Component.STARCH, .2),
        0, 0, 0, 7, 0, .001, 1000, 0, 0, 0, 80);

    static void require(boolean ok, String why) {
        if (!ok) throw new IllegalStateException(why);
    }

    static PorousFood slab(Ingredient ingredient, int cells, boolean first) {
        Mixture m = new Mixture().add(ingredient, .040, 8);
        return PorousFood.uniform(m, Geometry.slab(.004, .010, cells), Transport.defaults(),
            first ? MoistureMaterial.muscle() : MoistureMaterial.defaults());
    }

    static PanPool tick(PanPool pan, PorousFood food, double dt, double drain) {
        return pan.advance(dt, ROOM, food != null, false, food == null ? List.of() :
            List.of(new PanPool.Patch(food, DRY, AIR, 0, drain)));
    }

    // A column participates exactly once, even after removal. Check each plate separately
    // so opposite errors in different plates cannot cancel.
    static final class Audit {
        double maxKg, maxJ;

        void check(PanPool[] pans, double t, boolean charged, MoistureProfile first,
                   MoistureProfile probe, int use) {
            var charge = pans[0].medium();
            require((charge != null) == charged, "charge");
            if (charged) require(charge.seconds() == t - 180, "charge clock");
            if (first != null) {
                require(first.seconds() == t - 225, "first clock");
                double lipid = first.cells().stream().mapToDouble(c -> c.food().kg(Component.FAT)).sum();
                double input = .040 * Ingredients.builtIn().get("beef").fraction(Component.FAT);
                require(Math.abs(lipid + pans[0].lipidKg() - input) < 1e-12, "lipid inventory");
            }
            if (probe != null) {
                require(probe.seconds() == t - 375, "probe clock");
                require(probe.cells().stream().allMatch(c -> c.food().kg(Component.FAT) == 0), "fat uptake");
            }
            for (int p = 0; p < pans.length; p++) {
                require(pans[p].seconds() == t, "plate clock");
                var history = new ArrayList<MoistureProfile>();
                if (p == 0 && first != null) history.add(first);
                if (p == use && probe != null) history.add(probe);
                PanBalance ledger = PanBalance.of(pans[p], ROOM, history);
                double kg = .040 * history.size() + (p == 0 && charged ? .015 : 0);
                require(Math.abs(ledger.inputKg() - kg) < 1e-12, "initial mass");
                maxKg = Math.max(maxKg, Math.abs(ledger.residualKg()));
                maxJ = Math.max(maxJ, Math.abs(ledger.residualJ()));
            }
            require(maxKg < 1e-11 && maxJ < 1e-5, "balance");
        }
    }

    static void run(double dt, int cells, boolean charge) {
        PanPool hot = PanPool.empty(ROOM).finite(700, 900, 2.5).setpoint(TARGET);
        PanPool cold = hot.setpoint(ROOM);
        PanPool[] pans = {hot, hot, cold};
        PorousFood first = null;
        var common = new Audit();
        for (int i = 0; i < 375 / dt; i++) {
            double t = i * dt;
            if (t == 180 && charge) pans[0] = pans[0].add(CookingMedium.butter(.015, 4));
            if (t == 225) first = slab(Ingredients.builtIn().get("beef"), cells, true);
            pans[0] = tick(pans[0], t >= 225 && t < 345 ? first : null, dt, PanPool.DEFAULT_DRAIN_RATE);
            if (t >= 345) first.advance(dt, AIR, AIR);
            for (int p = 1; p < 3; p++) pans[p] = tick(pans[p], null, dt, 0);
            common.check(pans, t + dt, charge && t >= 180, first == null ? null : first.observe(), null, -1);
        }
        require(pans[0].panC() == pans[1].panC() && pans[2].panC() == ROOM, "unmatched plates");
        require(pans[0].lipidKg() > 0, "empty lipid receiver");
        pans[2] = pans[2].setpoint(TARGET);
        var probe = slab(PROBE, cells, false);
        byte[] rested = null;
        for (int use = 0; use < 3; use++) {
            var branch = Arrays.stream(pans).map(p -> PanPool.restore(p.save())).toArray(PanPool[]::new);
            var a = PorousFood.restore(first.save());
            var b = PorousFood.restore(probe.save());
            var audit = new Audit();
            audit.maxKg = common.maxKg;
            audit.maxJ = common.maxJ;
            for (int i = 0; i <= 60 / dt; i++) {
                if (i > 0) {
                    a.advance(dt, AIR, AIR);
                    for (int p = 0; p < 3; p++) branch[p] = tick(branch[p], p == use ? b : null, dt, 0);
                }
                audit.check(branch, 375 + i * dt, charge, a.observe(), b.observe(), use);
            }
            if (use == 0) rested = a.save();
            else require(Arrays.equals(rested, a.save()), "cooling diverged");
            var y = b.observe();
            System.out.printf(Locale.ROOT,
                "%.3f,%d,%s,%.4f,%.6f,%.6f,%.6f,%.4f,%.4f,%.6f,%.6f,%.3g,%.3g%n",
                dt, cells, List.of("retained","hot_dry","cold_dry").get(use), pans[use].panC(),
                charge ? 1000*pans[0].medium().massKg() : 0, 1000*pans[0].lipidKg(), 1000*pans[0].waterKg(),
                branch[use].panC(), y.balance().lowHeatJ(), y.meanC(), 1000*y.massKg(), audit.maxKg, audit.maxJ);
        }
    }

    public static void main(String[] args) {
        System.out.println("dt_s,cells,receiving_plate,start_C,A_charge_g,A_lipid_g,A_water_g," +
            "end_C,probe_contact_J,probe_mean_C,probe_g,max_abs_kg,max_abs_J");
        for (boolean charge : new boolean[]{true, false}) {
            for (double dt : new double[]{1, .5, .25, .125}) run(dt, 16, charge);
            run(.125, 32, charge);
            run(.125, 64, charge);
        }
    }
}
