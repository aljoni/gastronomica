package org.gastronomica.studio;

import java.util.Arrays;
import java.util.Locale;
import org.gastronomica.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;

/** Matched user inputs. Stdout is a CSV with bed age measured from spreading. */
public final class BedCheck {
    private static final Ingredients MATERIAL = Ingredients.builtIn();
    private static final String HEADER =
        "case,age_s,support,strokes,mean_C,min_C,max_C,mass_g,water_g,coagulated,gelatinized,"
        + "massMeanPath_mm,turned,links,torn,components,lastMeanContact_cm2,lastPeakLift_mm,lastEngaged,"
        + "stored_J,heat_J,conversion_J,netExport_J,waterError_kg,massError_kg,energyError_J";

    private static void require(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }

    private static PanSheet.Stroke tool(int index) {
        double a = index*2.399963229728653, x = .070*cos(a), z = .070*sin(a);
        return new PanSheet.Stroke(-x,-z,x,z);
    }

    private static void check(PanSheet s, String name, Observation input, int age, int strokes, boolean board, boolean emit) {
        var r = s.read();
        var m = s.observe();
        var a = s.account();
        double lo = POS, hi = -POS, mass=0, water=0, protein=0, fat=0, starch=0, volume=0;
        require(r.seconds()==age && abs(m.seconds()-input.seconds()-age)<1e-8, "Time history");
        for (var p : r.parcels()) {
            double depth = 0;
            require(p.gap()==0 && Double.isFinite(p.x()+p.z()+p.angle()), "Motion");
            for (var cell : p.cells()) {
                lo = min(lo,cell.temperatureC());
                hi = max(hi,cell.temperatureC());
                depth += cell.thickness();
                mass += cell.massKg();
                water += cell.massKg()*cell.moisture();
                protein += cell.massKg()*cell.protein();
                fat += cell.massKg()*cell.fat();
                starch += cell.massKg()*cell.starch();
                require(cell.thickness()>0 && cell.massKg()>0, "Nonpositive column");
                for (double x : new double[]{cell.moisture(),cell.protein(),cell.fat(),cell.brown(),
                        cell.coagulated(),cell.starch(),cell.gelatinized()})
                    require(x>=0 && x<=1, "Fraction");
            }
            require(abs(depth-p.depth())<1e-12, "Depth");
            volume += p.pitch()*p.pitch()*sqrt(3)*depth/2;
        }
        require(abs(mass-a.storedKg())<1e-12 && abs(water-m.kg(WATER))<1e-12 &&
                abs(protein-m.kg(PROTEIN))<1e-12 && abs(fat-m.kg(FAT))<1e-12 &&
                abs(starch-m.kg(STARCH))<1e-12 && abs(volume-m.volumeM3())<1e-12, "Cells vs summary");
        require(abs(input.kg(PROTEIN)-protein)<1e-12 && abs(input.kg(FAT)-fat)<1e-12, "Protein/fat");
        // In this chemistry model one ninth of hydrolysed starch draws down liquid water.
        double waterError = input.kg(WATER) - water - (input.kg(STARCH)-starch)/9 - a.exportedKg();
        require(abs(waterError)<1e-10 && abs(a.massErrorKg())<1e-10 && abs(a.energyErrorJ())<1e-5, "Balance");
        require(abs(m.ledger().residualKg(mass))<1e-10 && m.ledger().drainedKg()==input.ledger().drainedKg(),
                "Internal transfers counted as drainage");
        require(lo<=hi && lo>=0 && hi<=280 && r.groups()>=1 && r.groups()<=PanSheet.PARCELS, "Range");
        if (emit) System.out.printf(Locale.ROOT,
            "%s,%d,%s,%d,%.6f,%.6f,%.6f,%.6f,%.6f,%.8f,%.8f,%.6f,%d,%d,%d,%d,%.6f,%.6f,%d,"
            + "%.8f,%.8f,%.8f,%.8f,%.9g,%.9g,%.9g%n",
            name,age,board ? "board":"pan",strokes,r.temperatureC(),lo,hi,mass*1000,water*1000,
            r.coagulated(),r.gelatinized(),r.travelM()*1000,r.turns(),r.formed(),r.broken(),r.groups(),
            r.meanContactM2()*1e4,r.maxGapM()*1000,r.bladeEngaged(),a.storedJ(),a.boundaryJ(),
            a.conversionJ(),a.exportedJ(),waterError,a.massErrorKg(),a.energyErrorJ());
    }
    private static final double POS = Double.POSITIVE_INFINITY;
    private static void experiment(String name, Mixture initial, int first, int count) {
        var s = PanSheet.spread(initial.save());
        int strokes = 0;
        var input = initial.observe();
        check(s,name,input,0,0,false,true);
        PanSheet restored = null;
        for (int t=0; t<210; t++) {
            PanSheet.Stroke tool = null;
            if (strokes<count && t==first+strokes*8) tool = tool(strokes++);
            if (t==109) restored = PanSheet.restore(s.save());
            s.advance(125,t>=180,tool);
            if (restored!=null) restored.advance(125,t>=180,tool);
            check(s,name,input,t+1,strokes,t>=180,tool!=null || (t+1)%30==0);
        }
        require(strokes==count && Arrays.equals(s.save(),restored.save()), "Restart or action count");
    }
    public static void main(String[] args) {
        System.out.println(HEADER);
        boolean quiet = Arrays.equals(args,new String[]{"--quiet"});
        if (args.length>0) {
            if (!quiet && !Arrays.equals(args,new String[]{"--limits"}))
                throw new IllegalArgumentException("Use --quiet, --limits or no arguments");
            for (int c : new int[]{20,125,220,0}) for (int g : new int[]{80,40,150}) {
                var m = new Mixture().add(MATERIAL.get("egg"),g*.001,20);
                var input = m.observe();
                var s = PanSheet.spread(m.save());
                for (int t=1; t<=PanSheet.LIMIT; t++) {
                    s.advance(c,false,null);
                    if (t%100==0) check(s,g+"g-"+c+"C",input,t,0,false,true);
                }
                byte[] before = s.save();
                try {
                    s.advance(c,false,null);
                    throw new AssertionError("Accepted a step beyond horizon");
                } catch (IllegalStateException expected) {
                    require(Arrays.equals(s.save(),before),"Limit changed bed");
                }
                if (quiet) return;
            }
            return;
        }
        var m = new Mixture().add(MATERIAL.get("egg"),.080,20)
            .advance(6,Environment.insulated(),Action.STIR,.75);
        experiment("still",m,0,0);
        experiment("early",m,8,6);
        experiment("late",m,104,6);
        experiment("regular",m,8,22);
        var slurry = new Mixture().add(MATERIAL.get("water"),.060,20).add(MATERIAL.get("flour"),.020,20)
            .advance(6,Environment.insulated(),Action.STIR,.75);
        experiment("slurry",slurry,8,22);
    }
}
