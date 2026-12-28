import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.Component;
import org.gastronomica.Ingredient;
import org.gastronomica.Ingredients;
import org.gastronomica.HeatingLayer;
import org.gastronomica.HeatingLayer.Boundary;
import org.gastronomica.LipidExtraction;
import org.gastronomica.LipidHeating;
import org.gastronomica.LipidHeating.Knot;
import org.gastronomica.oil.OilTransfer.Layer;
import org.gastronomica.oil.OilTransfer.Oil;

/** Pinned, separate heating and extraction assays. See Design.md. */
public final class ReleaseStudy {
    static final Ingredient BUTTER = Ingredients.builtIn().get("butter");
    static final Boundary INSULATED = new Boundary(30,0);
    static final String HEADER = "id,path,mass_g,depth_mm,n,dt_s,initial_C,plate_C,h_plate,k_W_mK";
    static final String DRAIN = "id,dt_s,start_C,plate_C,hA_W_K,access_s_inv,pressure_Pa,receiver_W_kg_K,permeability_m2";
    static final LipidExtraction.Outlet OUTLET = new LipidExtraction.Outlet(
            new Oil(900,.020),new Layer(.002,.25,2e-13),.04,0);

    static LipidHeating path(String id) {
        Ingredient material = BUTTER;
        if (id.equals("transfer40")) {
            material = new Ingredient("conductivity-lot",Map.of(Component.FAT,.8359,
                    Component.WATER,.1511, Component.PROTEIN,.0118,Component.MINERALS,.0012),
                    0,0,0,4.52,0,.005,942.3,0,30,0,75);
        }
        List<Knot> values = new ArrayList<>();
        if (id.equals("scan43")) {
            // New datum at 30 C. A different isolated-fat scan, not a splice.
            double[] t = {30,35,40,43,90};
            double[] s = {.0271,.0023,0,0,0};
            double[] d = {.808,.949,.999,1,1};
            for (int i=0;i<t.length;i++) values.add(new Knot(t[i],s[i],61960*(d[i]-d[0])));
        } else {
            if (!Set.of("tail40","tail43","transfer40","original").contains(id))
                throw new IllegalArgumentException(id);
            values.add(new Knot(10,.424,0));
            values.add(new Knot(20,.1389,61960*(.4907-.1487)));
            values.add(new Knot(30,.0271,61960*(.4907-.011)));
            values.add(new Knot(35,.0023,61960*(.4907-.0001)));
            if (!id.equals("original")) {
                values.add(new Knot(id.equals("tail43")?43:40,0,61960*.4907));
                values.add(new Knot(90,0,61960*.4907));
            }
        }
        return new LipidHeating(material,"lipids-II/"+id+"/1",values);
    }

    static BufferedWriter writer(Path dir,String file,String header) throws IOException {
        var w=Files.newBufferedWriter(dir.resolve(file+".csv"),StandardOpenOption.CREATE_NEW);
        w.write(header+"\n");
        return w;
    }
    static void row(Writer w,Object... values) throws IOException {
        for (int i=0;i<values.length;i++) {
            if (i>0) w.write(',');
            w.write(values[i].toString());
        }
        w.write('\n');
    }
    static double v(String[] f,int i) { return Double.parseDouble(f[i]); }
    static int samples(double dt) {
        if (!(dt>0)) throw new IllegalArgumentException("step");
        return java.math.BigDecimal.valueOf(5).divide(java.math.BigDecimal.valueOf(dt)).intValueExact();
    }
    static List<String> read(String name,String expected) throws IOException {
        var rows = Files.readAllLines(Path.of(name+"-inputs.csv"));
        if (!rows.remove(0).equals(expected)) throw new IOException("Invalid schema");
        Set<String> ids = new HashSet<>();
        for (String r : rows) {
            var f=r.split(",",-1);
            if (f.length!=expected.split(",").length || !f[0].matches("[a-z][a-z0-9-]*") || !ids.add(f[0]))
                throw new IOException("Invalid experiment row");
        }
        return rows;
    }

    static void thermal(Path out) throws IOException {
        try (var h=writer(out,"thermal",HEADER+",time_s,plate_face_C,mean_C,top_face_C,solid_g,liquid_g,heat_J,residual_J,hotPath_g");
             var p=writer(out,"cells","id,time_s,i,T_C,sfc,h_J_kg")) {
            for (var r : read("thermal",HEADER)) {
                var f=r.split(",");
                int n=Integer.parseInt(f[4]);
                var layer=new HeatingLayer(path(f[1]),new HeatingLayer.Setup(v(f,2)/1000,v(f,3)/1000,
                    v(f,9),n,v(f,5),v(f,6),new Boundary(v(f,7),v(f,8)),INSULATED));
                var s=layer.initial();
                for (int j=0;j<=60;j++) {
                    if (j>0) s=s.advance(samples(v(f,5)));
                    int hot=0;
                    for (int i=0;i<n;i++) {
                        var point=s.cell(i);
                        if (point.temperatureC()>35) hot++;
                        row(p,f[0],s.timeS(),i,point.temperatureC(),point.solidFraction(),s.specificEnthalpy(i));
                    }
                    var t=s.totals();
                    row(h,r,s.timeS(),s.plateFaceC(),t.meanC(),s.topFaceC(),1000*t.solidFatKg(),
                        1000*t.liquidFatKg(),t.plateJ(),t.residualJ(),hot*v(f,2)/n);
                }
            }
        }
    }
    static void extraction(Path out) throws IOException {
        try (var ledger=writer(out,"ledger","id,time_s,active_m2,donor_delta_J,donor_residual_J,receiver_residual_J,valve_J,resistor_J,work_residual_J");
             var w=writer(out,"extraction","id,time_s,dt_s,mass_g,fat_g,start_C,plate_C,hA_W_K,access_s_inv,pressure_Pa,rate_s_inv,T_C,pool_C,solid_g,trapped_g,mobile_g,collected_g,plate_J,carried_J,tray_J,receiver_J,pump_J,residual_J,residual_kg")) {
            for (String r : read("extraction",DRAIN)) {
                var f=r.split(",");
                var outlet=new LipidExtraction.Outlet(OUTLET.oil(),new Layer(.002,.25,v(f,8)),.04,0);
                var rig=new LipidExtraction.Fixture(.02,v(f,2),v(f,3),v(f,4),v(f,7),v(f,1),outlet);
                var model=new LipidExtraction(path("tail40"),rig);
                var drive=new LipidExtraction.Drive(v(f,5),v(f,6));
                var s=model.initial();
                for (int j=0;j<=60;j++) {
                    if (j>0) s=s.advance(drive,samples(rig.dtS()));
                    row(w,f[0],s.timeS(),rig.dtS(),20,16.22,rig.initialC(),rig.plateC(),rig.contactWPerK(),
                        drive.accessPerS(),drive.pressurePa(),outlet.ratePerS(drive.pressurePa()),
                        s.temperatureC(),s.collectedKg()==0?"":s.receiverC(),s.solidKg()*1000,s.trappedKg()*1000,
                        s.mobileKg()*1000,s.collectedKg()*1000,s.plateJ(),s.carriedJ(),s.trayJ(),s.receiverJ(),
                        s.pumpJ(),s.thermalResidualJ(),s.massResidualKg());
                    row(ledger,f[0],s.timeS(),s.activeAreaM2(),s.specimenDeltaJ(),s.donorResidualJ(),
                        s.receiverResidualJ(),s.valveJ(),s.resistanceJ(),s.workResidualJ());
                    if (Math.abs(s.donorResidualJ())>1e-7 || Math.abs(s.receiverResidualJ())>1e-7
                            || Math.abs(s.massResidualKg())>1e-13 || Math.abs(s.workResidualJ())>1e-12) throw new AssertionError("Pump ledger");
                }
                var direct=model.initial().advance(drive,60*samples(rig.dtS()));
                if (direct.temperatureC()!=s.temperatureC() || direct.collectedKg()!=s.collectedKg()
                        || direct.thermalResidualJ()!=s.thermalResidualJ()) throw new AssertionError("replay");
            }
        }
    }

    public static void main(String[] args) throws Exception {
        Path out = Path.of(args[0]);
        thermal(out);
        extraction(out);
    }
}
