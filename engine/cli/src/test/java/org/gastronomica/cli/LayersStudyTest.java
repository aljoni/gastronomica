package org.gastronomica.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.*;
import java.nio.file.*;
import java.util.List;
import org.gastronomica.Ingredients;
import org.gastronomica.Mixture;
import static org.junit.jupiter.api.Assertions.*;

class LayersStudyTest {
    @TempDir Path directory;
    private static void invoke(String...args) throws IOException {
        LayersStudy.run(args,System.out);
    }

    @Test void commandAndSafetyGuards() throws Exception {
        var info=new ByteArrayOutputStream();
        assertEquals(0,Main.run(new String[]{"--layers","list"},InputStream.nullInputStream(),
                new PrintStream(info),System.err));
        assertTrue(info.toString().contains("mobility="));
        for (String setting:List.of("oven=NaN","grid=1.25","wait=-1","bake=31","dt=0","eggG=0","nonsense=1"))
            assertThrows(IllegalArgumentException.class,()->invoke("--layers","run",directory.resolve("x").toString(),setting));
        assertThrows(IllegalArgumentException.class,()->invoke("--layers","run","unused","wait=0","wait=2"));
        assertFalse(Files.exists(directory.resolve("x")));
        assertThrows(FileAlreadyExistsException.class,()->invoke("--layers","prepare",directory.toString()));
    }
    @Test void ribbonCarriesTheActualInletAcrossAdditionAndRolling() {
        var stock=Ingredients.builtIn();
        double flour=stock.get("flour").specificHeatJPerKgK()*.300*22;
        for (double eggG:new double[]{130,170}) {
            var run=Ribbon.run(eggG,1.1,.8,1.5,1);
            double total=flour+stock.get("egg").specificHeatJPerKgK()*eggG*.001*12;
            assertEquals(flour,run.series().get(14).inputJ());
            assertEquals(total,run.series().get(15).inputJ());
            assertEquals(total,run.inputJ());
            for (var sample:run.series()) {
                assertEquals(sample.second()<15?flour:total,sample.inputJ());
                assertEquals(sample.inputJ(),sample.food().unfrozenEnthalpyJ(),1e-8);
            }
        }
    }

    @Test void fullAndRestartedStudyShareActualPreparationAndCheckAllOutputs() throws Exception {
        var batch=directory.resolve("prep");
        var combined=directory.resolve("combined");
        var resumed=directory.resolve("from-file");
        var replay=directory.resolve("replay");
        invoke("--layers","prepare",batch.toString(),"bake=10","rest=10","flourG=57");
        invoke("--layers","bake",batch.toString(),resumed.toString());
        invoke("--layers","run",combined.toString(),"bake=10","rest=10","flourG=57");
        invoke("--layers","replay",resumed.toString(),replay.toString());
        for(String file:LayersStudy.inventory(false)) {
            assertEquals(-1,Files.mismatch(combined.resolve(file),resumed.resolve(file)),file);
            assertEquals(-1,Files.mismatch(combined.resolve(file),replay.resolve(file)),file);
        }
        var white=Mixture.restore(Files.readAllBytes(batch.resolve("white.gmst"))).observe();
        assertEquals(.607,white.ledger().inputKg(),1e-12);
        // Preserve both historical exposure columns, even the uninterpretable flour diagnostic.
        for (String id:List.of("ragu","white")) {
            var rows=Files.readAllLines(batch.resolve(id+".csv"));
            int col=List.of(rows.getFirst().split(",")).indexOf("softening");
            assertTrue(Double.parseDouble(rows.getLast().split(",")[col])>0);
        }
        var entries=Files.readAllLines(resumed.resolve("transfer.csv")).stream().skip(1)
                .map(x->x.split(",")).filter(f->f[1].equals("white")).toList();
        assertEquals(5,entries.size());
        for(var e:entries) {
            assertEquals(white.massKg()/5,Double.parseDouble(e[4]),1e-12);
            assertEquals(white.temperatureC(),Double.parseDouble(e[5]),1e-10);
            assertEquals(white.texture().gelatinized(),Double.parseDouble(e[10]),1e-12);
        }
        Files.writeString(batch.resolve("white.gmst"),"x",StandardOpenOption.APPEND);
        var bad=directory.resolve("bad");
        assertThrows(IOException.class,()->invoke("--layers","bake",batch.toString(),bad.toString()));
        Files.writeString(resumed.resolve("cool.csv"),"x",StandardOpenOption.APPEND);
        assertThrows(IOException.class,()->invoke("--layers","replay",resumed.toString(),bad.toString()));
        assertFalse(Files.exists(bad));
    }

    @Test void warmSaucesAreNotResetAndCoolingIsLocal() throws Exception {
        var prep=directory.resolve("prepare");
        invoke("--layers","prepare",prep.toString());
        var p=LayersStudy.defaults();
        var atOnce=LayersStudy.assemble(prep,Files.createDirectory(directory.resolve("a")),p);
        p.put("wait",900.);
        var later=LayersStudy.assemble(prep,Files.createDirectory(directory.resolve("b")),p);
        assertEquals(0,atOnce.coolingJ(),1e-7);
        assertTrue(later.coolingJ()<0);
        for(int i=0;i<21;i++){
            var a=atOnce.layers().get(i);
            var b=later.layers().get(i);
            if(a.id().equals("ragu")||a.id().equals("white")){
                assertTrue(b.load().observe().temperatureC()<a.load().observe().temperatureC());
                assertEquals(a.load().observe().massKg(),b.load().observe().massKg(),1e-12);
            }else assertArrayEquals(a.load().save(),b.load().save());
        }
    }
}
