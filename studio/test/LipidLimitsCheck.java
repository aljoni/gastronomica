package org.gastronomica.studio;

import java.nio.file.*;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.*;
import static org.gastronomica.studio.LipidProject.*;

/** Maximum selectable grid, a fresh-process low-memory refusal, and competing writers. */
public final class LipidLimitsCheck {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        var dest=Files.createDirectory(Path.of(args[0]));
        var f=new Fixture(35,24,140,3,4);
        var largest=new LipidProject(f,example().a(),new Programme(10,35,10,240,60));
        if(args.length==2 && args[1].equals("low")) {
            try{largest.calculate(null,t->{});throw new AssertionError("Expected heap refusal");}
            catch(IllegalArgumentException e){check(e.getMessage().contains("heap headroom"));}
            check(new LipidProject(new Fixture(10,8,70,1,2),example().a(),example().b()).calculate(null,t->{}).b().frames().size()==61);
            System.out.println("PASS largest grid refused in small heap, then smallest completed");
            return;
        }
        long t=System.nanoTime();
        var pair=largest.calculate(null,v->{});
        double elapsed=(System.nanoTime()-t)*1e-9;
        double worstMass=0,worstHeat=0;
        for (var arm:List.of(pair.a(),pair.b())) for(var frame:arm.frames()){
            var l=frame.ledger();
            check(l.solidKg()>=0 && l.liquidKg()>=0 && l.removedKg()>=0 && l.bathInJ()>=0 && l.bathOutJ()>=0);
            check(Math.abs(l.bathInJ()-l.bathOutJ()-l.bathJ())<1e-7);
            worstMass=Math.max(worstMass,Math.abs(l.massErrorKg()));
            worstHeat=Math.max(worstHeat,Math.abs(l.heatErrorJ()));
        }
        check(pair.b().resumedAt()==0);
        check(pair.b().frame(23).ledger().removedKg()==0 && pair.b().frame(24).ledger().removedKg()>0);
        System.out.printf(Locale.ROOT,"PASS %,d cells, two 600 s runs, 0.25 s step, coldest and warmest baths, draw coincident with switch. %.4f s. Worst %.3g kg %.3g J.%n",
                f.cells(),elapsed,worstMass,worstHeat);

        var small=example().calculate(null,v->{});
        Path file=dest.resolve("Concurrent.lipid");
        try(var workers=Executors.newFixedThreadPool(2)){
            var gate=new CountDownLatch(1);
            Callable<Boolean> write=()->{
                gate.await();
                try{LipidFile.save(file,small,36,12);return true;}
                catch(FileAlreadyExistsException expected){return false;}
            };
            var a=workers.submit(write);var b=workers.submit(write);gate.countDown();
            check(a.get()!=b.get());
        }
        check(LipidFile.read(file,v->{}).cell()==12);
        try(var files=Files.list(dest)){check(files.count()==1);}
        System.out.println("PASS concurrent no-clobber save and readback");
    }
}
