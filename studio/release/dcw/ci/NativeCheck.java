package org.gastronomica.studio;

import java.awt.GraphicsEnvironment;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;

/** Integration-only helpers. Compile against the installed jars, never into the application. */
public final class NativeCheck {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    // Reference hashes of the six original 0.1.7 showcase captures.
    // Rebuild the fixtures from the public Full logs, never from personal kitchens.
    private static void checkpoint(Session s, String name, String expected) throws Exception {
        Path path = Path.of("Capture", name + ".gstudio");
        Files.createDirectories(path.getParent());
        s.save(path);
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path));
        String actual = HexFormat.of().formatHex(digest);
        check(actual.equals(expected), name + " checkpoint differs: " + actual);
        System.out.println("PASS captured bytes " + actual + "  " + name);
    }

    private static void fixtures(Path projects) throws Exception {
        System.out.println("Packaged JVM " + Runtime.version() + " / " + System.getProperty("os.name")
                + " / " + System.getProperty("os.arch"));
        check(Runtime.version().feature() == 21, "Unexpected JRE");
        check(!NativeView.READY, "Requires the software path");
        var fork = Session.replay(Path.of("studio/examples/Fork.tsv"));
        var cream = Session.replay(Path.of("studio/examples/Cream.tsv"));
        var control = Session.replay(Path.of("studio/examples/Control.tsv"));
        var run = new ReplayTimeline(cream);
        checkpoint(fork, "Admission/Fork", "fb0147978d3dda457aeab657ef43ed879607da202054718b4745a5f4678fb068");
        checkpoint(run.at(51), "Admission/Dosed", "a4451660fac9acb55480b42f9be28750f87619a69e64edc7e35534f138eb0cf5");
        checkpoint(run.at(52), "Return/Swept", "5a1df8659f271885aba3ad93d77cb48e27f2237f8052553713a9fd2c40396373");
        checkpoint(cream, "Return/Cream", "75a646dfd00a61ef3fa2a579f99a9b1d886ebb8ac2f19edf352f574d659e2b36");
        checkpoint(new ReplayTimeline(control).at(52), "Control/Swept",
                "73c68362b8e527b27b3dcf80f6f667b8e1f85d2b2afbef1aea8dd7dcfed49147");
        checkpoint(control, "Control/Control", "eab2dc2bdfacfa1a9fe6e894395bc6d6191fcf71d4adfe4a23044bcf453246b2");

        Path binary = projects.resolve("Kitchen.gstudio");
        var text = Session.replay(projects.resolve("Kitchen.tsv"));
        var original = Session.load(binary);
        check(!original.extended() && original.seconds() == 82, "Unexpected Compose recording");
        original.reference().check(text);
        var film = new ReplayTimeline(original);
        var score = ScoreRun.compute(Score.imported(text), null);
        for (int t = 0; t <= 82; t++) film.at(t).reference().check(score.at(t));
        Path copy = Path.of("Compose-roundtrip.gstudio");
        score.at(82).save(copy);
        check(Files.mismatch(copy, binary) == -1, "Full project bytes changed");
        System.out.println("PASS Kitchen Full binary, TSV and replay to score at 83 ticks " + score.digest());
    }

    // This is the packaged public GUI entry point. Await actual reconstruction
    // and a visible live window. No automation of the OS or other windows.
    private static void desktop(String[] args) throws Exception {
        check(!GraphicsEnvironment.isHeadless() && !NativeView.READY, "No software desktop");
        System.out.println("Desktop " + GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds());
        Studio.main(args);
        long limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(90);
        while (System.nanoTime() < limit) {
            var query = new FutureTask<>(() -> {
                if (Arrangement.windows.isEmpty()) return false;
                var w = Arrangement.windows.iterator().next();
                check(!w.conflict, w.status.getText());
                if (!w.frame.isShowing() || w.restoring || w.waiting || w.stateA == null) return false;
                check(w.play.isEnabled() && w.monitor.isShowing(), "Inactive monitor or transport");
                check(w.a.digest().equals("497d8c78f5a3773f58744e5e09debc162f51795f899530eb05db977666bfd723"),
                        "Unexpected A");
                check(w.b.digest().equals("524638025f723dc163dbeae3608854941259779a9981f19f69655a347ac2f831"),
                        "Unexpected B");
                System.out.println("PASS Studio.main " + args[0] + " visible A and B reconstructed");
                w.shutdown();
                return true;
            });
            SwingUtilities.invokeAndWait(query);
            if (query.get()) return;
            Thread.sleep(50);
        }
        throw new AssertionError("GUI startup timeout");
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("fixtures")) {
            fixtures(Path.of(args[1]));
            return;
        }
        Thread.setDefaultUncaughtExceptionHandler((thread, ex) -> {
            ex.printStackTrace();
            System.exit(1);
        });
        desktop(args);
        System.exit(0);
    }
}
