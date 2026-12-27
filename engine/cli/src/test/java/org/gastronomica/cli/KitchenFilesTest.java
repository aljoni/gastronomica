package org.gastronomica.cli;

import java.io.*;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.gastronomica.*;
import static org.junit.jupiter.api.Assertions.*;

class KitchenFilesTest {
    @TempDir Path folder;
    private int run(String... args) {
        var sink=new PrintStream(OutputStream.nullOutputStream());
        return Main.run(args,InputStream.nullInputStream(),sink,sink);
    }
    @Test void checkpointContinuesAndNeverOverwrites() throws IOException {
        Kitchen k=new Kitchen(2);
        k.schedule(5,new Kitchen.Zone("bench",Environment.insulated(),Action.REST,0));
        k.advanceTo(2);
        var p=folder.resolve("in.gki"); var q=folder.resolve("next.gki");
        byte[] a=k.save(); Files.write(p,a);
        assertEquals(0,run("--kitchen","inspect",p.toString()));
        assertEquals(0,run("--kitchen","continue",p.toString(),"6",q.toString()));
        k.advanceTo(6);
        assertArrayEquals(k.save(),Files.readAllBytes(q));
        assertEquals(1,run("--kitchen","continue",q.toString(),"8",p.toString()));
        assertArrayEquals(a,Files.readAllBytes(p));
    }
    @Test void corruptedInputAndRewindingLeaveNoOutput() throws IOException {
        var k=new Kitchen(1); k.advanceTo(200);
        Path p=folder.resolve("in"), q=folder.resolve("out");
        var raw=k.save(); Files.write(p,raw);
        assertEquals(2,run("--kitchen","continue",p.toString(),"1",q.toString()));
        raw[15]^=1; Files.write(p,raw);
        assertEquals(2,run("--kitchen","continue",p.toString(),"201",q.toString()));
        assertFalse(Files.exists(q));
    }
}
