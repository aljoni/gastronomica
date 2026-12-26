import java.lang.management.ManagementFactory;
import java.util.*;

/** Common driver compiled independently against Lab 0.2/Core 0.5 and Lab 0.3/Core 0.6. */
public final class BaconTime {
    record Trial(String mode, int cells) {}
    interface Initializer {
        Experiment start(Experiment.Sample s, Experiment.Exposure e, String mode);
    }

    static Experiment reference(Experiment.Sample s, Experiment.Exposure e, String mode) {
        return new Experiment(s, e, s.project(), 0, 0);
    }

    static void run(String core, List<String> modes, Initializer init) {
        var clock = ManagementFactory.getThreadMXBean();
        if (!clock.isCurrentThreadCpuTimeSupported()) throw new UnsupportedOperationException("Need JVM thread CPU clock");
        if (!clock.isThreadCpuTimeEnabled()) clock.setThreadCpuTimeEnabled(true);
        var order = new ArrayList<Trial>();
        for (int n : new int[]{16,40,96}) for (String mode : modes) order.add(new Trial(mode,n));
        var rng = new Random(19383);
        var endpoints = new HashMap<Trial, Double>();
        for (int rep=-2; rep<=5; rep++) {
            Collections.shuffle(order,rng);
            for (Trial t : order) {
                var s = new Experiment.Sample("bacon",19383,4,8,t.cells(),!t.mode().equals("fixed"));
                var e = new Experiment.Exposure(170,22,310,true,false);
                Experiment x = init.start(s,e,t.mode());
                long startCpu = clock.getCurrentThreadCpuTime();
                long startWall = System.nanoTime();
                for (int i=1; i<=480; i++) {
                    x = x.step(1);
                    if (i%120==0 && i<480) {
                        x = x.change(new Experiment.Exposure(170,22,310,true,!x.exposure().turned()));
                    }
                }
                long wall = System.nanoTime()-startWall;
                long cpu = clock.getCurrentThreadCpuTime()-startCpu;
                double g=0;
                for (var c : x.columns()) g += 1000*c.profile.massKg();
                if (cpu<=0 || wall<=0 || !(g>0) || x.seconds()!=480 || !x.exposure().turned())
                    throw new AssertionError("Timing, state or history failure");
                endpoints.putIfAbsent(t,g);
                if (g!=endpoints.get(t)) throw new AssertionError("Nonrepeatable mass");
                if (rep>0) System.out.printf(Locale.ROOT,"%s,%s,%d,%d,%d,%.9f,%.6f,%.6f%n",
                        core,t.mode(),t.cells(),x.columns().size(),rep,g,cpu/1e6,wall/1e6);
            }
        }
    }

    public static void main(String[] args) {
        run("0.5.0",List.of("moving"),BaconTime::reference);
    }
}
