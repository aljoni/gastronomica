import org.gastronomica.*;

/** Optional bounds sweep, including combinations outside the Lab demonstration fixture. */
public final class Sweep {
    public static void main(String[] args) {
        int n = 0;
        for (double hydration : new double[]{.4, .55, .85, 1.2})
            for (double initial : new double[]{0, 26, 40})
                for (int proof : new int[]{0, 1800, 10800}) {
                    var base = WheatDough.proofed(.3, hydration, initial, proof);
                    for (double depth : new double[]{.01, .045, .09})
                        for (double t : new double[]{100, 260}) {
                            var body = WheatDough.slab(base, depth, 24);
                            Oven.at(t).advance(3600, body);
                            var restored = PorousFood.restore(body.save());
                            if (!body.observe().equals(restored.observe()))
                                throw new IllegalStateException("Restart mismatch at case " + n);
                            var b = Oven.cool(22, 900, restored).observe().balance();
                            if (!(Math.abs(b.residualJ()) < 1e-5 && Math.abs(b.residualKg()) < 1e-9))
                                throw new IllegalStateException("Balance error at case " + n);
                            n++;
                        }
                }
        System.out.println(n + " baking and cooling cases passed with checkpoint and ledger checks");
    }
}
