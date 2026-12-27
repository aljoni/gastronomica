import org.gastronomica.*;
import java.nio.file.*;
import java.util.*;
import static org.gastronomica.Component.*;

/**
 * Challenge the volume closure independently of the clipped porosity field.
 * Supply the reference folder from --kitchen pair. No rate is fitted here.
 */
public class Occupancy {
    static double condensed(Observation f) {
        double w = f.kg(WATER), p = f.kg(PROTEIN), l = f.kg(FAT);
        return w/997 + p/1330 + l/925 + (f.massKg()-w-p-l-f.kg(CO2))/1550;
    }

    static void trial(Path pair, String geometry, double volume, boolean pulse) throws Exception {
        var batch = Mixture.restore(Files.readAllBytes(pair.resolve("batch.gast")));
        var hot = KitchenOven.restore(Files.readAllBytes(pair.resolve("loaded.gko")));
        var old = hot.holder("cup");
        var d = hot.design();
        var p = old.profile();
        double area = p.geometry().scale();
        // Re-run the entire preheat, with the same clock and loading event.
        var o = new KitchenOven(d);
        o.register("cup",old.tin(),d.roomC(),true);
        o.target(hot.read().targetC());
        o.advance(Math.toIntExact(hot.read().tick())-10*d.hz());
        o.door(true);
        o.advance(10*d.hz());
        o.door(false);
        var g = Geometry.slab(volume/area,area,p.geometry().cells());
        o.admit("cup","sample",PorousFood.uniform(batch,g,p.transport(),MoistureMaterial.defaults()).aerate());
        boolean reference = geometry.equals("catalogue");
        if (reference && !Arrays.equals(hot.save(),o.save())) throw new AssertionError("preheat");
        int first = -1, count = 0, worstS = -1, worstCell = -1;
        double peak = -1, start = 0, atDoor = 0, maxJ = 0, maxKg = 0;
        for (int t=0; t<=1200; t++) {
            if (pulse && (t==480 || t==500)) o.door(t==480);
            var now = o.holder("cup").profile();
            for (int i=0; i<g.cells(); i++) {
                var c = now.cells().get(i);
                double excess = condensed(c.food())/c.volumeM3()-1;
                if (Math.abs(Math.max(0,-excess)-c.porosity())>1e-12)
                    throw new AssertionError("porosity mismatch");
                if (excess>1e-10) {
                    if (first==-1) first = t;
                    count++;
                }
                if (t==0 && i==0) start = excess;
                if (excess>peak) {peak=excess; worstS=t; worstCell=i;}
            }
            if (t==500) atDoor = now.meanC();
            maxJ = Math.max(maxJ, Math.abs(o.read().residualJ()));
            maxKg = Math.max(maxKg, Math.abs(o.read().residualKg()));
            if (t<1200) o.advance(d.hz());
        }
        String branch = pulse?"opened":"closed";
        if (reference && !Arrays.equals(o.save(), Files.readAllBytes(pair.resolve(branch+".gko"))))
            throw new AssertionError("final state");
        var end = o.holder("cup").profile();
        if (!(maxJ<1e-4 && maxKg<1e-10)) throw new AssertionError("balance");
        System.out.printf(Locale.ROOT,"%d,%d,%s,%s,%.9f,%.9f,%.9f,%d,%d,%d,%d,%d,%.8f,%.8f,%.8f,%.4g,%.4g%n",
            d.hz(),g.cells(),geometry,branch,volume*1e6,100*start,100*peak,first,worstS,worstCell,count,
            g.cells()*1201,atDoor,1000*end.massKg(),end.meanC(),maxJ,maxKg);
    }

    public static void main(String[] args) throws Exception {
        System.out.println("hz,cells,geometry,branch,startMl,startExcessPercent,maxExcessPercent,firstExcessS,"
            +"worstS,worstCell,overfilledSamples,samples,mean500C,mass1200G,mean1200C,maxJ,maxKg");
        for (String arg : args) {
            var pair = Path.of(arg);
            var mix = Mixture.restore(Files.readAllBytes(pair.resolve("batch.gast"))).observe();
            for (boolean pulse : new boolean[]{false,true}) {
                trial(pair,"catalogue",mix.volumeM3(),pulse);
                trial(pair,"constituents",condensed(mix),pulse);
                trial(pair,"nominal_1g_per_mL",mix.massKg()/1000,pulse);
            }
        }
    }
}
