package org.gastronomica.research;

import java.util.Locale;
import static java.lang.Math.*;

/** Diagnostics on the XIV square. Stations fixed in space for all grids and masks. */
final class Section {
    static final String HEADER = "study,mask,n,split_s,t_s,film_steps,total_mg,mean_x_mm,peak_um,"
            + "front1_mm,front10_mm,front100_mm,area1_mm2,approach_mg,box_mg,yMinus_mg,yPlus_mg,"
            + "past45_mg,past50_mg,past55_mg,downMinus_mg,downMiddle_mg,downPlus_mg,downMaxLine_um,"
            + "firstPointOne_s,firstOne_s,massResidual_kg";

    private final int m;
    private final double pitch;
    private double firstSmall = -1, firstOne = -1;

    Section(int m) {
        if (m < 8 || m % 8 != 0) throw new IllegalArgumentException("Masks need multiples of eight");
        this.m = m;
        pitch = 40. / m;
    }

    static void check(boolean value) {
        if (!value) throw new AssertionError("Diversion test failed");
    }

    static boolean report(int t) {
        return switch (t) {
            case 480, 720, 900, 960, 1020, 1080, 1140, 1200, 1320, 1440, 1560, 1800 -> true;
            default -> false;
        };
    }

    /** m, s, kg. The first-passage clock samples every four seconds. */
    double sample(String study, String mask, double split, int t, long steps, double[] kg, double injected) {
        double total = 0, moment = 0, peak = 0, f1 = 0, f10 = 0, f100 = 0, a1 = 0, p45 = 0, p55 = 0;
        double approach = 0, line = 0;
        double[] gate = new double[3], beyond = new double[3];
        for (int i = 0; i < kg.length; i++) {
            int x = i % m, y = i / m;
            double w = kg[i], h = w * 1e12 / (900 * pitch * pitch), edge = (x + 1) * pitch;
            check(w >= 0 && h <= 10000);
            total += w;
            moment += w * (20 + (x + .5) * pitch);
            peak = max(peak, h);
            if (h >= 1) {
                f1 = max(f1, edge);
                a1 += pitch * pitch;
            }
            if (h >= 10) f10 = max(f10, edge);
            if (h >= 100) f100 = max(f100, edge);
            int strip = y < m / 4 ? 0 : y < m / 2 ? 1 : 2;
            if (x >= 3 * m / 8 && x < m / 2) approach += w;
            if (x >= m / 2 && x < 3 * m / 4) gate[strip] += w;
            if (x >= 5 * m / 8) p45 += w;
            if (x >= 3 * m / 4) beyond[strip] += w;
            if (x >= 7 * m / 8) p55 += w;
            if (x == 3 * m / 4 - 1) line = max(line, h);
        }
        double p50 = beyond[0] + beyond[1] + beyond[2];
        check(abs(total - injected) < 1e-14);
        if (firstSmall < 0 && p50 >= 1e-7) firstSmall = t;
        if (firstOne < 0 && p50 >= 1e-6) firstOne = t;
        if (report(t)) {
            System.out.printf(Locale.ROOT, "%s,%s,%d,%s,%d,%d", study, mask, m, split, t, steps);
            var row = new StringBuilder();
            for (double v : new double[]{total * 1e6, moment / total, peak, f1, f10, f100, a1,
                    approach * 1e6, gate[1] * 1e6, gate[0] * 1e6, gate[2] * 1e6, p45 * 1e6, p50 * 1e6,
                    p55 * 1e6, beyond[0] * 1e6, beyond[1] * 1e6, beyond[2] * 1e6, line, firstSmall, firstOne,
                    total - injected}) {
                row.append(String.format(Locale.ROOT, ",%.10g", v));
            }
            System.out.println(row);
        }
        return p50 * 1e6;
    }
}
