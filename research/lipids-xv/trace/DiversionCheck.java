package org.gastronomica.research;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.gastronomica.PanFilm;
import org.gastronomica.PanRig;
import static java.lang.Math.*;
import static org.gastronomica.research.Section.check;

/** Original PAN-1 OBSTACLE 3 300 1200 299 55 15 32, plus matched mesh controls. */
public final class DiversionCheck {
    static final double AX = 9.81 * StrictMath.sin(StrictMath.toRadians(3));

    private static void pair(int m, double split, Path feed) throws Exception {
        for (boolean blocked : new boolean[]{false, true}) {
            long start = System.nanoTime();
            var rig = new PanRig(3, m, true, true, blocked, 1, false);
            var s = new Section(m);
            double[] kg = new double[m * m];
            double past = 0, previous = 0, frozen = 0;
            var rows = new StringBuilder("t_s,increment_kg\n");
            for (int t = 4; t <= 1200; t += 4) {
                rig.advance(4, t <= 1196 ? 55 : 15, AX, 0, PanRig.Gate.OPEN, PanRig.ACCESS, 0, split);
                rig.audit();
                var f = rig.film();
                for (int i = 0; i < kg.length; i++) {
                    kg[i] = f.mass(i);
                    check(!f.blocked(i) || kg[i] == 0);
                }
                double total = rig.body().exportedKg();
                check(total >= previous);
                frozen = max(frozen, f.mass() - f.liquidMass());
                rows.append(t).append(',').append(total - previous).append('\n');
                previous = total;
                past = s.sample("coupled", blocked ? "offset" : "open", split, t, f.steps(), kg, total);
            }
            if (feed != null) {
                check(abs(past - (blocked ? 6.59036258 : 3.50645825)) < 1e-6);
                if (!blocked) Files.writeString(feed, rows, StandardOpenOption.CREATE_NEW);
            }
            System.err.printf(java.util.Locale.ROOT,
                "coupled n=%d split=%s offset=%b steps=%d maxSampledFrozen_kg=%.6g past50_mg=%.8g elapsed_s=%.3f%n",
                m, split, blocked, rig.film().steps(), frozen, past, (System.nanoTime() - start) * 1e-9);
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1 || !PanFilm.VERSION.equals("pan-film/2"))
            throw new IllegalArgumentException("Supply new path for baseline feed CSV. Requires pan-film/2");
        System.out.println(Section.HEADER);
        pair(32, .25, Path.of(args[0]));
        pair(32, .125, null);
        pair(64, .25, null);
        pair(96, .25, null);
        if (System.out.checkError()) throw new java.io.IOException("Table write failed");
    }
}
