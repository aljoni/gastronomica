package org.gastronomica.research;

import java.util.Arrays;
import java.util.SplittableRandom;
import static java.lang.Math.*;
import static org.gastronomica.research.Mixture.require;

/** Independent discrete references and a counterexample to a single ordered stream. */
public final class OrderChecks {
    private static void expectRefusal(Runnable trial) {
        try { trial.run(); }
        catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Invalid transfer accepted");
    }

    private static long[] repeated(int n, int value) {
        long[] a = new long[n];
        Arrays.fill(a,value);
        return a;
    }

    // One of four ticks is A. Its position cannot be inferred from the bin mass.
    private static void missingPosition() {
        var strip = new Ordered(repeated(4,4));
        var bins = new long[]{0,4,8,12,16};
        var means = new double[][]{{.25,0,0,0},{.75,1,1,1}};
        expectRefusal(() -> strip.advance(new long[]{3,-1,0,-2},new long[]{1,5,5,5}));
        expectRefusal(() -> strip.advance(new long[4],new long[]{5,3,4,4}));
        expectRefusal(() -> strip.observe(bins,new double[][]{{Double.NaN,1,1,1}},1));
        strip.advance(repeated(4,2),repeated(4,4));
        var unknown = strip.observe(bins,means,1);
        require(Arrays.equals(unknown.mean()[0],new double[]{.5,.5,0,0}));
        require(Arrays.equals(unknown.lower()[0],new double[4]));
        require(Arrays.equals(unknown.upper()[0],new double[]{1,1,0,0}));
        double[][] detailed = {{1,0,0,0,0},{0,1,1,1,1}};
        require(strip.observe(new long[]{0,1,4,8,12,16},detailed,1).mean()[0][0] == 1);
        detailed = new double[][]{{0,1,0,0,0},{1,0,1,1,1}};
        require(strip.observe(new long[]{0,3,4,8,12,16},detailed,1).mean()[0][1] == 1);
    }

    // Compare face cuts with explicit transfer of indivisible, ordered, randomly labelled ticks.
    private static void testDeque() {
        var random = new SplittableRandom(1711);
        int n = 17, ticks = 10;
        var stream = new Ordered(repeated(n,ticks));
        var edges = new long[n*ticks+1];
        var labels = new double[5][n*ticks];
        var bins = new long[n+1];
        var means = new double[5][n];
        int[][] queue = new int[n][ticks];
        for (int i = 0; i < n*ticks; i++) {
            int k = random.nextInt(5);
            queue[i/ticks][i%ticks] = k;
            labels[k][i] = 1;
            means[k][i/ticks] += 1.0/ticks;
            edges[i+1] = i+1;
            bins[i/ticks+1] = (i/ticks+1)*ticks;
        }
        long[] q = new long[n], width = new long[n];
        for (int t = 0; t < 2000; t++) {
            for (int i = 0; i < n; i++) {
                int j = (i+1)%n;
                q[i] = random.nextInt(-((queue[j].length-1)/2),1+(queue[i].length-1)/2);
            }
            int[][] result = new int[n][];
            for (int i = 0; i < n; i++) {
                int l = (i+n-1)%n, r = (i+1)%n;
                int[] m = queue[i];
                int start = (int)max(0,-q[l]), end = m.length-(int)max(0,q[i]);
                int a = (int)max(0,q[l]), b = (int)max(0,-q[i]);
                int[] dst = new int[a+end-start+b];
                System.arraycopy(queue[l],queue[l].length-a,dst,0,a);
                System.arraycopy(m,start,dst,a,end-start);
                System.arraycopy(queue[r],0,dst,dst.length-b,b);
                result[i] = dst;
                width[i] = dst.length;
            }
            queue = result;
            stream.advance(q,width);
            var projected = stream.observe(edges,labels,1);
            var bounds = stream.observe(bins,means,1);
            for (int i = 0; i < n; i++) {
                int[] histogram = new int[5];
                for (int k : queue[i]) histogram[k]++;
                for (int k = 0; k < 5; k++) {
                    require(projected.mean()[k][i] == histogram[k]);
                    require(bounds.lower()[k][i] <= histogram[k]+1e-12);
                    require(bounds.upper()[k][i] >= histogram[k]-1e-12);
                }
            }
        }
    }

    // Two independent lanes. One quarter of the carrier pauses on leg two.
    // Compare with a single lane given identical net carrier flux at every step.
    private static void partialHold() {
        int n = 256;
        var mobile = new Ordered(repeated(n,3));
        var delayed = new Ordered(repeated(n,1));
        var common = new Ordered(repeated(n,4));
        for (int leg = 0; leg < 4; leg++) {
            int a = leg < 2 ? 3 : -3;
            int b = leg == 1 ? 0 : leg < 2 ? 1 : -1;
            for (int t = 0; t < n/4; t++) {
                mobile.advance(repeated(n,a),repeated(n,3));
                delayed.advance(repeated(n,b),repeated(n,1));
                common.advance(repeated(n,a+b),repeated(n,4));
            }
        }
        double[][] mix = {{1,0},{0,1}};
        double[][] m = mobile.observe(new long[]{0,6,3*n},mix,1).mean();
        double[][] d = delayed.observe(new long[]{0,2,n},mix,1).mean();
        double[][] u = common.observe(new long[]{0,8,4*n},mix,1).mean();
        double l1 = 0, massA = 0, mixed = 0;
        for (int i = 0; i < n; i++) {
            double expected = i < 2 ? 3 : (i >= 192 && i < 194 ? 1 : 0);
            require(m[0][i]+d[0][i] == expected && m[1][i]+d[1][i] == 4-expected);
            require(u[0][i] == (i >= 240 && i < 242 ? 4 : 0));
            require(u[0][i]+u[1][i] == 4);
            l1 += abs(expected-u[0][i]);
            massA += expected;
            mixed += expected*(1-expected/4);
        }
        require(massA == 8 && l1/massA == 2 && mixed/massA == .375);
        System.out.println("Two lanes. Single-stream error 16/1024 carrier, 200% of A. "
            + "Projected intermingling 37.5% of A. No diffusion.");
    }

    public static void main(String[] args) {
        require(args.length == 0);
        missingPosition();
        testDeque();
        partialHold();
    }
}
