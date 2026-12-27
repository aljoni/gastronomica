package org.gastronomica.cli;

import java.io.*;
import java.nio.file.*;
import org.gastronomica.Kitchen;

/** Thin headless client for trusted local versioned research snapshots. */
final class KitchenFiles {
    private KitchenFiles() {}
    static void run(String[] args, PrintStream out) throws IOException {
        boolean peek=args.length==3 && args[1].equals("inspect");
        if(!peek && !(args.length==5 && args[1].equals("continue")))
            throw new IllegalArgumentException("--kitchen inspect INPUT.gki or --kitchen continue INPUT.gki END_TICK NEW.gki");
        Path source=Path.of(args[2]);
        if(Files.size(source)>64L*1024*1024) throw new IllegalArgumentException("Oversize state");
        try {
            var k=Kitchen.restore(Files.readAllBytes(source));
            if(!peek) {
                var end=Long.parseLong(args[3]);
                if(end-k.tick()>10_000_000L) throw new IllegalArgumentException("Continue in shorter intervals");
                k.advanceTo(end);
                Files.write(Path.of(args[4]),k.save(),StandardOpenOption.CREATE_NEW);
            }
            var a=k.account();
            out.println("tick,hz,operations,pending,stored_kg,stored_J,mass_error_kg,energy_error_J");
            out.println(k.tick()+","+k.hz()+","+k.history().size()+","+k.pending().size()+","+
                    a.storedKg()+","+a.storedJ()+","+a.massErrorKg()+","+a.energyErrorJ());
            if(out.checkError()) throw new IOException("Failed to write kitchen status");
        } catch(IllegalStateException ex) {
            throw new IllegalArgumentException("Kitchen rejected step: "+ex.getMessage(),ex);
        }
    }
}
