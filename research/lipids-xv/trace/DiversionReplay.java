package org.gastronomica.research;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import static java.lang.Math.*;
import static org.gastronomica.research.Section.check;

/**
 * Independent, isothermal, entirely liquid finite volumes with no-flux masks.
 * The incoming mass time series is common to all arms. Source and heat physics
 * are deliberately absent. SI throughout, except for outputs and mask coordinates.
 */
public final class DiversionReplay {
    private enum Mask {
        // Half-open rectangles in units of 5 mm from the SW corner (20,-10) mm.
        OPEN(0,0,0,0), OFFSET(4,6,2,4), MIRROR(4,6,4,6), CENTRE(4,6,3,5),
        NARROW(4,6,3,4), WIDE(4,6,2,6), WALL(4,6,0,8), NEAR(3,5,2,4);
        final int west, east, south, north;
        Mask(int x0, int x1, int y0, int y1) {
            west = x0; east = x1; south = y0; north = y1;
        }
        boolean excludes(int x, int y, int m) {
            return 8*x >= west*m && 8*x < east*m && 8*y >= south*m && 8*y < north*m;
        }
    }
    private static final double AX = 9.81 * StrictMath.sin(StrictMath.toRadians(3));
    private static final double AZ = StrictMath.sqrt(9.81 * 9.81 - AX * AX), RHO = 900, MU = 1;
    private final int m;
    private final double pitch, line;
    private final double[] kg, depth, change;
    private final boolean[] blocked;
    private final Section section;
    private long steps;
    private final double cap;
    private double admitted, work, loss, across;

    private DiversionReplay(int m, Mask mask, double cap) {
        this.m = m;
        section = new Section(m);
        pitch = .04 / m;
        line = RHO * pitch * pitch;
        this.cap = cap;
        kg = new double[m*m];
        depth = new double[m*m];
        change = new double[m*m];
        blocked = new boolean[m*m];
        for (int i = 0; i < kg.length; i++) blocked[i] = mask.excludes(i % m, i / m, m);
    }

    private void supply(double mass) {
        admitted += mass;
        double amount = mass / (m / 2);
        for (int y = m / 4; y < 3 * m / 4; y++) {
            int i = y * m;
            check(!blocked[i]);
            work += amount * (AZ * (kg[i] + .5 * amount) / line - AX * (.020 + .5*pitch));
            kg[i] += amount;
        }
    }

    private double face(int i, int j, double downhill, double scale) {
        double jump = depth[i] - depth[j], head = AZ * jump + downhill;
        if (head == 0) return 0;
        int a = head > 0 ? i : j, b = head > 0 ? j : i;
        double h = depth[a];
        if (h == 0) return 0;
        double d = min(h, depth[b]), mobility = .25 * (h + d) * (h*h + d*d);
        // Head includes tilt. Use full downhill donor mobility if also falling in depth.
        double transport = abs(head) * mobility;
        if (head > 0 && jump > 0) transport += downhill * (h*h*h - mobility);
        if (cap > 0 && h > cap) transport *= (cap / h) * (cap / h);
        double amount = scale * transport;
        if (amount < Double.MIN_NORMAL) return 0;
        check(amount <= .201 * kg[a]);
        change[a] -= amount;
        change[b] += amount;
        if (downhill > 0 && j % m == 3 * m / 4) across += head > 0 ? amount : -amount;
        return amount * abs(head);
    }

    private void advance(double left) {
        while (left > 0) {
            double peak = 0;
            for (int i = 0; i < kg.length; i++) {
                depth[i] = kg[i] / line;
                peak = max(peak, depth[i]);
            }
            double rate = RHO * peak * peak * (AZ * peak + 3 * AX * pitch) / (3 * MU * pitch * pitch);
            double dt = rate == 0 ? left : min(left, .2 / rate);
            check(left - dt < left);
            double scale = RHO * RHO * dt / (3 * MU), drop = 0;
            Arrays.fill(change, 0);
            for (int i = 0; i < kg.length; i++) if (!blocked[i]) {
                if (i % m != m - 1 && !blocked[i+1]) drop += face(i, i+1, AX*pitch, scale);
                if (i + m < kg.length && !blocked[i+m]) drop += face(i, i+m, 0, scale);
            }
            for (int i = 0; i < kg.length; i++) {
                double dm = change[i];
                drop -= .5 * AZ * dm * dm / line;
                kg[i] += dm;
                check(kg[i] >= 0 && kg[i] <= .01 * line && (!blocked[i] || kg[i] == 0));
            }
            check(drop >= 0);
            loss += drop;
            steps++;
            left -= dt;
        }
    }

    private double residual() {
        double u = 0;
        for (int i = 0; i < kg.length; i++)
            u += kg[i] * (.5 * AZ * kg[i] / line - AX * (.020 + (i % m + .5)*pitch));
        return u + loss - work;
    }

    private static double[] run(int m, double split, Mask shape, double[] feed, double cap) {
        var trial = new DiversionReplay(m, shape, cap);
        long start = System.nanoTime();
        int count = (int)(4 / split);
        String name = shape.name().toLowerCase(Locale.ROOT);
        double peakResidual = 0, sectionError = 0;
        double[] at1200 = null;
        for (int t = 4; t <= 1800; t += 4) {
            double mass = t <= 1200 ? feed[t/4 - 1] : 0;
            for (int k = 0; k < count; k++) {
                if (mass > 0) trial.supply(mass / count);
                trial.advance(split);
            }
            double past = trial.section.sample(cap > 0 ? "cap" : "replay", name, split, t,
                    trial.steps, trial.kg, trial.admitted);
            peakResidual = max(peakResidual, abs(trial.residual()));
            sectionError = max(sectionError, abs(trial.across - past * 1e-6));
            if (shape == Mask.WALL) check(past == 0);
            if (t == 1200) at1200 = trial.kg.clone();
        }
        check(peakResidual < 1e-14 && sectionError < 1e-14);
        if (split == .03125) check(trial.steps == 57600);
        System.err.printf(Locale.ROOT,
            "replay n=%d split=%s %s cap_m=%s steps=%d maxResidual_J=%.5g maxSectionError_kg=%.5g elapsed_s=%.3f%n",
            m, split, name, cap, trial.steps, peakResidual, sectionError, (System.nanoTime() - start) * 1e-9);
        return at1200;
    }

    private static void mirror(double[] a, double[] b, int n) {
        double l1 = 0;
        for (int i = 0; i < a.length; i++) l1 += abs(a[i] - b[(n - 1 - i/n)*n + i%n]);
        check(l1 < 1e-14);
        System.err.printf(Locale.ROOT, "mirror n=%d L1_kg=%.5g%n", n, l1);
    }

    private static double[] read(Path path) throws IOException {
        var lines = Files.readAllLines(path);
        check(lines.size() == 301 && lines.getFirst().equals("t_s,increment_kg"));
        double[] feed = new double[300];
        for (int k = 0; k < 300; k++) {
            var cols = lines.get(k+1).split(",");
            check(cols.length == 2 && Integer.parseInt(cols[0]) == 4 * (k+1));
            feed[k] = Double.parseDouble(cols[1]);
            check(feed[k] >= 0 && feed[k] < 1e-5);
        }
        check(abs(Arrays.stream(feed).sum() - .0002557676342682426) < 1e-14);
        return feed;
    }

    public static void main(String[] args) throws IOException {
        double[] feed = read(Path.of(args[0]));
        System.out.println(Section.HEADER);
        for (int n : new int[]{32, 64, 96}) {
            run(n, .25, Mask.OPEN, feed, 0);
            var offset = run(n, .25, Mask.OFFSET, feed, 0);
            run(n, .25, Mask.CENTRE, feed, 0);
            for (Mask mask : new Mask[]{Mask.OPEN, Mask.OFFSET}) run(n, .03125, mask, feed, 0);
            if (n == 96) {
                run(n, .25, Mask.WIDE, feed, 0);
                for (Mask mask : new Mask[]{Mask.OPEN, Mask.OFFSET}) run(n, .25, mask, feed, .00034);
            }
            if (n <= 64) {
                mirror(offset, run(n, .25, Mask.MIRROR, feed, 0), n);
                for (Mask mask : new Mask[]{Mask.NARROW, Mask.WIDE, Mask.NEAR, Mask.WALL})
                    run(n, .25, mask, feed, 0);
                for (Mask mask : new Mask[]{Mask.OPEN, Mask.OFFSET}) {
                    run(n, .125, mask, feed, 0);
                    run(n, .25, mask, feed, .00034);
                }
            }
        }
        if (System.out.checkError()) throw new IOException("Table write failed");
    }
}
