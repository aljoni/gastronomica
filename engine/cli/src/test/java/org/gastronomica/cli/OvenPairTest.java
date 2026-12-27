package org.gastronomica.cli;

import org.gastronomica.KitchenOven;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.*;
import java.nio.file.*;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;

class OvenPairTest {
    @TempDir Path directory;
    private int run(String... args) {
        var sink = new PrintStream(OutputStream.nullOutputStream());
        return Main.run(args,InputStream.nullInputStream(),sink,sink);
    }

    @Test void pairPreservesExistingFilesAndRejectsInvalidSettings() {
        var dir = directory.resolve("fresh");
        for (String bad : new String[]{"0","-2","invalid","33"})
            assertEquals(2,run("--kitchen","pair",dir.toString(),bad));
        assertEquals(2,run("--kitchen","pair",dir.toString(),"4","16","NaN"));
        assertFalse(Files.exists(dir));
        assertEquals(1,run("--kitchen","pair",directory.toString()));
    }

    @Test void restartFromInterventionExactlyRecoversBothFinalStates() throws IOException {
        var dest = directory.resolve("run");
        assertEquals(0,run("--kitchen","pair",dest.toString(),"2","8"));
        var fork = Files.readAllBytes(dest.resolve("fork.gko"));
        for (var branch : new String[]{"closed","opened"}) {
            var oven = KitchenOven.restore(fork);
            assertEquals(480, oven.holder("cup").profile().seconds());
            oven.door(branch.equals("opened"));
            oven.advance(40);
            oven.door(false);
            oven.advance(1400);
            var expected = Files.readAllBytes(dest.resolve(branch+".gko"));
            assertArrayEquals(expected,oven.save());
            assertTrue(Math.abs(oven.read().residualJ())<1e-5);
            assertTrue(Math.abs(oven.read().residualKg())<1e-11);
            var history = Files.readAllLines(dest.resolve(branch+".csv"));
            assertEquals(1202,history.size());
            for (int t=0;t<=1200;t++) {
                var r = history.get(t+1).split(",");
                assertEquals(t,Double.parseDouble(r[1]));
                assertEquals(branch.equals("opened") && t>=480 && t<500 ? 1:0,Double.parseDouble(r[2]));
            }
        }
        assertFalse(Arrays.equals(Files.readAllBytes(dest.resolve("closed.gko")),
                Files.readAllBytes(dest.resolve("opened.gko"))));
    }
}
