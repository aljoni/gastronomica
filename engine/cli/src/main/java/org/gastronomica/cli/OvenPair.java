package org.gastronomica.cli;

import org.gastronomica.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Door-disturbance research protocol. No material or device integration in this client. */
public final class OvenPair {
    private OvenPair() {}

    public static void run(String[] args, PrintStream log) throws IOException {
        if (args.length < 3 || args.length > 7 || !args[1].equals("pair"))
            throw new IllegalArgumentException("--kitchen pair NEW_DIR [hz cells openPerS preheatS]");
        int hz = args.length > 3 ? Integer.parseInt(args[3]) : 4;
        int cells = args.length > 4 ? Integer.parseInt(args[4]) : 16;
        double rate = args.length > 5 ? Double.parseDouble(args[5]) : .30;
        int preheat = args.length > 6 ? Integer.parseInt(args[6]) : 1800;
        if (hz < 1 || hz > 32 || cells < 4 || cells > 128 || preheat < 600 || preheat > 3600)
            throw new IllegalArgumentException("Use 1–32 Hz, 4–128 cells, 600–3600 s preheat");
        var design = new KitchenOven.Design(hz,20,1200,.052,10500,480,2400,4,12,5,2,3,.015,rate,.05);
        var oven = new KitchenOven(design);
        var tin = new KitchenOven.Tin(21,.008,.14,100);
        oven.register("cup",tin,20,true);
        oven.target(210);
        Path dir = Files.createDirectory(Path.of(args[2]));
        var stock = Ingredients.builtIn();
        var blend = new Mixture().add(stock.get("flour"),.010,20).add(stock.get("egg"),.014,20)
                .add(stock.get("milk"),.016,20).advance(60, Environment.insulated(),Action.STIR,.8).rest(540);
        var p = blend.observe();
        double area = StrictMath.PI * .032 * .032;
        var b = PorousFood.uniform(blend,Geometry.slab(p.volumeM3()/area,area,cells),
                Transport.defaults(),MoistureMaterial.defaults()).aerate();
        var meta = "gko-pair-1\n" + design + "\n" + tin + "\npreheatS=" + preheat + "\ncells=" + cells
            + "\nareaM2=" + area + "\nsetC=210\nloadingS=10\nextraDoorS=[480,500)\nstopS=1200\n"
            + "flourG=10\neggG=14\nmilkG=16\ninitialC=20\nstirS=60\nintensity=0.8\nrestS=540\n"
            + "mixtureKg=" + p.massKg() + "\nmixtureJ=" + p.unfrozenEnthalpyJ() + "\ninitialHydration="
            + p.texture().hydration() + "\ninitialCo2Kg=" + p.kg(Component.CO2) + "\n";
        Files.writeString(dir.resolve("protocol.txt"),meta);
        Files.write(dir.resolve("batch.gast"),blend.save());
        try (var warm = writer(dir,"preheat.csv")) {
            warm.write("seconds,open,heater,airC,wallC,rackC,tinC,electricJ,ventJ,shellJ,residualJ\n");
            for (int s = 0; s <= preheat+10; s++) {
                oven.door(s >= preheat && s < preheat+10);
                var r = oven.read();
                row(warm,r.seconds(),r.open()?1:0,r.heating()?1:0,r.airC(),r.wallC(),r.rackC(),
                    oven.holder("cup").tinC(),r.electricJ(),r.ventJ(),r.shellJ(),r.residualJ());
                if (s < preheat+10) oven.advance(hz);
            }
        }
        oven.admit("cup","sample",b);
        byte[] initial = oven.save();
        Files.write(dir.resolve("loaded.gko"),initial);
        byte[] fork = trace(dir,"closed",oven,false,null);
        trace(dir,"opened",KitchenOven.restore(initial),true,fork);
        log.println("Common checkpoint verified. Thermal control only. Steam lift and collapse unresolved.");
    }

    private static BufferedWriter writer(Path dir,String file) throws IOException {
        return Files.newBufferedWriter(dir.resolve(file),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
    }
    private static void row(Writer out, double... values) throws IOException {
        for (int i = 0; i < values.length; i++) {
            if (!Double.isFinite(values[i])) throw new IllegalStateException("Invalid observation");
            if (i > 0) out.write(',');
            out.write(Double.toString(values[i]));
        }
        out.write('\n');
    }

    private static byte[] trace(Path dir,String name,KitchenOven oven,boolean pulse,byte[] fork) throws IOException {
        var d = oven.design();
        try (var a = writer(dir,name+".csv"); var budget = writer(dir,name+"-budget.csv");
             var cells = writer(dir,name+"-field.csv")) {
            a.write("seconds,bakeS,door,heater,airC,wallC,rackC,tinC,vaporPa,meanC,centreC,topC,massG,waterG,depthMm,electricJ,ventJ,residualJ,residualKg\n");
            budget.write("bakeS,dryKg,vaporKg,foodJ,wallJ,rackJ,tinJ,airJ,conversionJ,shellJ,ventKg,gasKg,gasJ\n");
            cells.write("bakeS,cell,centreM,volumeM3,temperatureC,massKg,waterKg,gelatinized,coagulated,co2Kg,porosity\n");
            for (int t=0; t<=1200; t++) {
                if (t==480) {
                    if (!pulse) {
                        fork = oven.save();
                        Files.write(dir.resolve("fork.gko"),fork);
                    } else {
                        if (!Arrays.equals(fork,oven.save())) throw new IOException("Pre-intervention states differ");
                        oven = KitchenOven.restore(fork);
                    }
                }
                if (pulse && (t==480 || t==500)) oven.door(t==480);
                var r = oven.read();
                var h = oven.holder("cup");
                var p = h.profile();
                var top = p.cells().getLast().food();
                var g = p.geometry();
                double centre = ThermalProbe.atM(p,g.lengthM()/2,Boundary.insulated(),Boundary.insulated());
                row(a,r.seconds(),t,r.open()?1:0,r.heating()?1:0,r.airC(),r.wallC(),r.rackC(),h.tinC(),r.vaporPa(),
                    p.meanC(),centre,top.temperatureC(),1000*p.massKg(),1000*p.waterKg(),1000*g.lengthM(),
                    r.electricJ(),r.ventJ(),r.residualJ(),r.residualKg());
                row(budget,t,d.dryKg(),r.vaporKg(),p.balance().storedJ(),d.wallJK()*r.wallC(),d.rackJK()*r.rackC(),
                    h.tin().capacityJK()*h.tinC(),r.airJ(),r.conversionJ(),r.shellJ(),r.ventKg(),r.gasKg(),r.gasJ());
                if (t%10==0) for (int i=0; i<g.cells(); i++) {
                    var c = p.cells().get(i);
                    var f = c.food();
                    row(cells,t,i,c.centerM(),c.volumeM3(),f.temperatureC(),f.massKg(),f.kg(Component.WATER),
                            f.texture().gelatinized(),f.texture().coagulated(),f.kg(Component.CO2),c.porosity());
                }
                if (t < 1200) oven.advance(d.hz());
            }
            Files.write(dir.resolve(name+".gko"),oven.save());
        }
        return fork;
    }
}
