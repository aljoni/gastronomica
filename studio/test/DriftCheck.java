package org.gastronomica.studio;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Observe an accumulated residual in a nearly steady cold sheet. No safety overrides. */
public final class DriftCheck {
    private static void sample(Session s) {
        var r = s.bed();
        var a = s.account();
        System.out.printf(Locale.ROOT, "%d\t%.14g\t%.14g\t%.14g\t%.14g%n",
                r.seconds(), r.massKg(), r.temperatureC(), a.massErrorKg(), a.energyErrorJ());
    }

    private static boolean attempt(Session s, int step) {
        try {
            s.advance(step);
            return true;
        } catch (IllegalStateException error) {
            if (!error.getMessage().startsWith("Kitchen conservation failure")) throw error;
            System.out.printf(Locale.ROOT, "# rejected %d + %d s  %s%n", s.panAge(), step, error.getMessage());
            return false;
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Supply a new directory for the probe");
        Path dir = Files.createDirectory(Path.of(args[0]));
        var s = new Session();
        s.extend();
        s.add(3, "egg", 100, 20);
        s.projectPan();
        System.out.println("s\tkg\tmean_C\tmass_error_kg\tenergy_error_J");
        sample(s);
        for (int i = 0; i < 72; i++) {
            var frame = s.bed();
            var account = s.account();
            var log = s.log();
            if (!attempt(s, 300)) {
                if (!frame.equals(s.bed()) || !account.equals(s.account()) || !log.equals(s.log()))
                    throw new AssertionError("Failed interval changed the committed kitchen");
                for (int j = 0; j < 300; j++) {
                    if (attempt(s, 1)) continue;
                    sample(s);
                    var last = dir.resolve("last-valid.gstudio");
                    var retried = dir.resolve("retried.gstudio");
                    s.save(last);
                    var r = Session.load(last);
                    if (attempt(r, 1)) throw new AssertionError("Limit did not survive restoration");
                    r.save(retried);
                    if (Files.mismatch(last, retried) != -1)
                        throw new AssertionError("Restored failed step was not atomic");
                    System.out.println("# solver limit reproduced, previous state remains recoverable");
                    return;
                }
                throw new AssertionError("Stop depends on grouping");
            }
            s.verify();
            sample(s);
        }
        s.verify();
        System.out.println("# no conservation stop in 21600 s");
    }
}
