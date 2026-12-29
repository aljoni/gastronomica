package org.gastronomica.studio;

import static org.gastronomica.studio.LipidProject.*;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.CancellationException;

/** Run against the unmodified Lipids VIII ArrayTrial outputs, including every field cell. */
public final class LipidDeskCheck {
    private static void check(boolean yes){if(!yes)throw new AssertionError();}
    private static void equal(double a,double b) {
        if (Double.doubleToLongBits(a)!=Double.doubleToLongBits(b)) throw new AssertionError(a+" != "+b);
    }
    static void oracle(Path dir,Run run) throws Exception {
        var ledger=Files.readAllLines(dir.resolve("ledger.csv"));
        check(ledger.size()==LAST+2);
        int n=0;
        try(var in=new DataInputStream(new BufferedInputStream(Files.newInputStream(dir.resolve("field.f64"))))) {
            double channel=0;
            for(int k=0;k<=LAST;k++) {
                var f=run.frame(k);
                var l=f.ledger();
                channel=Math.max(channel,l.worstChannelErrorKg());
                double[] sample={k*SAMPLE,l.meanC(),l.minC(),l.maxC(),l.solidKg(),l.liquidKg(),l.removedKg(),
                        l.sensibleJ(),l.excessJ(),l.removedJ(),l.bathJ(),l.massErrorKg(),l.heatErrorJ(),channel,l.maxCfl()};
                var reference=ledger.get(k+1).split(",");
                check(reference.length==sample.length);
                for(int j=0;j<sample.length;j++)equal(sample[j],Double.parseDouble(reference[j]));
                for(int i=0;i<f.setup().cells();i++){
                    var s=f.state(i);
                    equal(s.temperatureC(),in.readDouble());
                    equal(s.peakC(),in.readDouble());
                    equal(s.crystallineKg(),in.readDouble());
                    equal(s.liquidKg(),in.readDouble());
                    equal(s.enthalpyJ(),in.readDouble());
                    n++;
                }
            }
            check(in.read()==-1);
        }
        System.out.println("PASS "+dir.getFileName()+", exact "+(LAST+1)+" x 15 ledger and "+n+" x 5 field doubles. "+LipidFile.digest(run));
    }

    @FunctionalInterface interface Try {void attempt() throws Exception;}
    private static void reject(Try block) throws Exception {
        try {block.attempt();throw new AssertionError("Should refuse");}
        catch(IllegalArgumentException|IOException expected) {}
    }

    public static void main(String[] args)throws Exception{
        var dest=Files.createDirectory(Path.of(args[0]));
        var start=System.nanoTime();
        var input=example();
        var pair=input.calculate(null,t->{});
        System.out.printf(Locale.ROOT,"Pair 24x16x8, dt=.5, A=600 s B=430 s + shared prefix, %.3f s wall%n",(System.nanoTime()-start)/1e9);
        check(pair.b().resumedAt()==170 && pair.a().frame(17)==pair.b().frame(17));
        equal(pair.a().frame(60).ledger().removedKg(),0);
        var gentle=new LipidProject(input.fixture(),input.a(),new Programme(34,11,22,180,45));
        var alt=gentle.calculate(pair,t->{});
        check(alt.b().resumedAt()==360 && alt.b().frame(36)==pair.b().frame(36));
        if(args.length==2) {
            Path root=Path.of(args[1]);
            oracle(root.resolve("parent"),pair.a());
            oracle(root.resolve("draw"),pair.b());
            oracle(root.resolve("gentle"),alt.b());
        }
        int probe=7+24*(7+16*2);
        for(var p:List.of(pair,alt)){
            var file=dest.resolve(p==pair?"Withdrawal.lipid":"Gentle.lipid");
            LipidFile.save(file,p,36,probe);
            var check=LipidFile.read(file,t->{});
            check(check.data().input().equals(p.input()) && check.cell()==probe && check.record()==36);
            reject(()->LipidFile.save(file,p,36,probe));
            var bytes=Files.readAllBytes(file);
            bytes[bytes.length-45]^=1;
            var bad=dest.resolve("Mismatch-"+file.getFileName());
            Files.write(bad,bytes);
            reject(()->LipidFile.read(bad,t->{}));
            var altered=DcwFile.hash(Arrays.copyOf(bytes,bytes.length-32));
            System.arraycopy(altered,0,bytes,bytes.length-32,32);
            Files.write(bad,bytes);
            reject(()->LipidFile.read(bad,t->{})); // internally consistent bytes but incorrect history
        }
        LipidFile.export(dest.resolve("probe.csv"),pair,36,probe,false);
        LipidFile.export(dest.resolve("volume.csv"),pair,36,probe,true);
        for(String file:List.of("probe.csv","volume.csv")){
            var rows=Files.readAllLines(dest.resolve(file));
            check(rows.size()==1+2*(file.startsWith("probe")?LAST+1:3072));
            for(String row:rows)check(row.split(",").length==rows.getFirst().split(",").length);
        }

        var coarse=new Fixture(17,8,70,1,4);
        var alternate=new LipidProject(coarse,input.a(),new Programme(34,11,34,190,45));
        var changed=alternate.calculate(pair,t->{});
        check(changed.a().resumedAt()==0 && changed.b().resumedAt()==180);
        var same=new LipidProject(coarse,alternate.b(),alternate.b()).calculate(null,t->{});
        check(LipidFile.digest(same.b()).equals(LipidFile.digest(changed.b())));
        var earlier=new Programme(31,13,30,130,35);
        var fork=new LipidProject(coarse,input.a(),earlier).calculate(changed,t->{});
        check(fork.b().resumedAt()==0);
        var later=new Programme(34,13,30,130,35);
        var recalc=new LipidProject(coarse,input.a(),later).calculate(changed,t->{});
        check(recalc.b().resumedAt()==120);
        var tolerance=new LipidProject(coarse,new Programme(10,10,10,130,0),new Programme(35,35,35,290,60));
        tolerance.calculate(null,t->{});
        try {
            input.calculate(null,t->{if(t==20)Thread.currentThread().interrupt();});
            throw new AssertionError("Cancellation not observed");
        } catch(CancellationException expected){check(Thread.interrupted());}
        reject(()->new Fixture(9,16,140,2,2));reject(()->new Fixture(10,16,140,0,2));
        reject(()->new Programme(36,11,34,180,45));reject(()->new Programme(30,11,34,125,45));
        reject(()->new Programme(35,11,34,180,61));reject(()->LipidFile.save(dest.resolve("X.dcw"),pair,0,0));
        System.out.println("PASS prefix invalidation, selected timing, exact reload, corrupt files, no overwrite, exports, limits and cancellation.");
    }
}
