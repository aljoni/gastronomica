import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.Ingredient;
import org.gastronomica.Ingredients;
import org.gastronomica.Component;
import org.gastronomica.HeatingLayer;
import org.gastronomica.LipidHeating;
import org.gastronomica.HeatingLayer.*;
import org.gastronomica.LipidHeating.Knot;

/** Headless notebook v1. Invoke via run.sh with a new output directory. */
public final class LayerStudy {
    private static final Ingredient BUTTER = Ingredients.builtIn().get("butter");
    private static final Map<String,LipidHeating> LAWS = new LinkedHashMap<>();
    private static final Boundary INSULATED = new Boundary(10,0);

    private static void curves() throws IOException {
        var lines = Files.readAllLines(Path.of("paths.csv"));
        if (!lines.remove(0).equals("C,pNMR,DSC")) throw new IOException("Curve schema");
        for (String kind : List.of("dsc","alt","nmr","zero")) {
            double scale = switch(kind) {case "alt" -> 77440; case "zero" -> 0; default -> 61960;};
            var points = new ArrayList<Knot>();
            int index = kind.equals("nmr") ? 1 : 2;
            double base = number(lines.getFirst().split(","),index);
            for (String line : lines) {
                String[] f = line.split(",");
                points.add(new Knot(number(f,0),number(f,1),scale*(base-number(f,index))));
            }
            LAWS.put(kind,new LipidHeating(BUTTER,"AMF-2024/"+kind+"/1",points));
        }
    }

    private static double number(String[] fields,int i) { return Double.parseDouble(fields[i]); }

    private static int exact(double interval,double dt) {
        if (!(interval > 0) || !(dt > 0)) throw new IllegalArgumentException("Invalid interval");
        return java.math.BigDecimal.valueOf(interval).divide(java.math.BigDecimal.valueOf(dt)).intValueExact();
    }

    private static BufferedWriter csv(Path out,String name,String header) throws IOException {
        var w = Files.newBufferedWriter(out.resolve(name+".csv"),StandardOpenOption.CREATE_NEW);
        w.write(header+"\n");
        return w;
    }

    private static void line(Writer w,Object... values) throws IOException {
        for (int i=0; i<values.length; i++) {
            if (i!=0) w.write(",");
            w.write(values[i].toString());
        }
        w.write("\n");
    }

    private static void uniform(Path out) throws IOException {
        try (var w = csv(out,"ramp","path,t_s,T_C,solid_g,liquid_g,sensible_J,transition_J,total_J,inverse_error_K")) {
            for (var e : LAWS.entrySet()) {
                var law = e.getValue();
                for (int i=0; i<=300; i++) {
                    double c = 10+i/12.0; // prescribed 5 K/min
                    var p = law.at(c);
                    double q = .020*p.enthalpyJPerKg();
                    double err = law.heated(10,.020,q).temperatureC()-c;
                    if (Math.abs(err)>1e-12) throw new AssertionError("Inversion");
                    double g = 20*BUTTER.fraction(Component.FAT);
                    line(w,e.getKey(),i,c,g*p.solidFraction(),g*p.liquidFraction(),
                            .02*p.sensibleJPerKg(),.02*p.transitionJPerKg(),q,err);
                }
            }
        }
    }

    private static void comparisons(Path out) throws IOException {
        var cases = Files.readAllLines(Path.of("cases.csv"));
        if (!cases.remove(0).equals("id,path,mass_g,depth_mm,n,dt_s,initial_C,plate_C,h_plate,top_C,h_top,k_W_mK,duration_s,sample_s"))
            throw new IOException("Trial schema");
        Set<String> ids = new HashSet<>();
        try (var h = csv(out,"history","id,step,time_s,plate_face_C,first_C,mean_C,last_C,top_face_C,solid_g,liquid_g,plate_J,top_J,sensible_J,transition_J,residual_J,maxRate_K_s");
             var p = csv(out,"profiles","id,step,i,T_C,sfc,h_J_kg")) {
            for (String row : cases) {
                String[] f = row.split(",",-1);
                String id = f[0];
                if (f.length!=14 || !id.matches("[a-z][a-z0-9-]*") || !ids.add(id))
                    throw new IllegalArgumentException(row);
                int n = Integer.parseInt(f[4]);
                double dt = number(f,5);
                var layer = new HeatingLayer(Objects.requireNonNull(LAWS.get(f[1])),new Setup(
                    number(f,2)/1000,number(f,3)/1000,number(f,11),n,dt,number(f,6),
                    new Boundary(number(f,7),number(f,8)),new Boundary(number(f,9),number(f,10))));
                int samples = exact(number(f,12),number(f,13));
                int steps = exact(number(f,13),dt);
                var s = layer.initial();
                // Zero at admission. Subsequent records give the greatest per-cell
                // average over that sampling interval, never an instantaneous rate.
                double maxRate = 0;
                for (int j=0; j<=samples; j++) {
                    var t = s.totals();
                    if (Math.abs(t.residualJ()) > 1e-7 || t.liquidFatKg()<0 || t.solidFatKg()<0 ||
                            Math.abs(t.liquidFatKg()+t.solidFatKg()-layer.massKg(Component.FAT)) > 1e-15)
                        throw new AssertionError(id+" ledger at "+s.step());
                    line(h,id,s.step(),s.timeS(),s.plateFaceC(),s.cell(0).temperatureC(),t.meanC(),
                         s.cell(n-1).temperatureC(),s.topFaceC(),1000*t.solidFatKg(),1000*t.liquidFatKg(),
                         t.plateJ(),t.topJ(),t.sensibleJ(),t.transitionJ(),t.residualJ(),maxRate);
                    for (int i=0; i<n; i++) line(p,id,s.step(),i,s.cell(i).temperatureC(),
                            s.cell(i).solidFraction(),s.specificEnthalpy(i));
                    if (j == samples) break;
                    var previous = s;
                    s = previous.advance(steps);
                    maxRate = 0;
                    for (int i=0;i<n;i++) maxRate = Math.max(maxRate,
                            (s.cell(i).temperatureC()-previous.cell(i).temperatureC())/(steps*dt));
                }
                var direct = layer.initial().advance(Math.multiplyExact(samples,steps));
                if (!direct.totals().equals(s.totals())) throw new AssertionError(id+" partition");
                for (int i=0;i<n;i++) if (direct.specificEnthalpy(i)!=s.specificEnthalpy(i))
                    throw new AssertionError(id+" replay cell "+i);
            }
        }
    }

    private static void refinement(Path out) throws IOException {
        try (var w = csv(out,"refine","path,n,dt_s,time_s,mean_C,plate_face_C,top_face_C,solid_g,residual_J")) {
            for (String path : List.of("zero","dsc")) {
                for (int n : new int[]{4,8,16,32,64,128}) {
                    for (double dt : n==32 ? new double[]{.4,.2,.1,.05,.025,.0125,.005} : new double[]{.005}) {
                        var cfg = new Setup(.02,.01,.23,n,dt,10,new Boundary(34,200),INSULATED);
                        var layer = new HeatingLayer(LAWS.get(path),cfg);
                        var s = layer.initial();
                        for (int seconds : new int[]{60,180,300}) {
                            s = s.advance(exact(seconds-s.timeS(),dt));
                            var t = s.totals();
                            line(w,path,n,dt,s.timeS(),t.meanC(),s.plateFaceC(),s.topFaceC(),
                                    1000*t.solidFatKg(),t.residualJ());
                        }
                    }
                }
            }
        }
    }

    private static void challenges(Path out) throws IOException {
        try (var w = csv(out,"limits","id,n,dt_s,initial_C,plate_C,h_plate,h_top,top_C,last_step,last_s,last_face_C,last_first_C,residual_J,reason")) {
            for (String id : List.of("hot","cold","cooling","unstable")) {
                for (int n : id.equals("hot") ? new int[]{8,32,64,128,256,512} : new int[]{32}) {
                    double[] steps = id.equals("hot") ? new double[]{.0001,.00005,.000025} :
                            new double[]{id.equals("unstable")?1:.01};
                    for (double dt : steps) {
                        var plate = new Boundary(id.equals("hot")?90:34,200);
                        var top = id.equals("cooling") ? new Boundary(20,10) : INSULATED;
                        double initial = id.equals("cold")?4:30;
                        State s = null;
                        try {
                            var layer = new HeatingLayer(LAWS.get("dsc"),
                                    new Setup(.02,.01,.23,n,dt,initial,plate,top));
                            s = layer.initial();
                            while (s.timeS() < 1) s = s.advance(1);
                            throw new AssertionError("Missing expected stop "+id);
                        } catch (IllegalArgumentException | IllegalStateException e) {
                            line(w,id,n,dt,initial,plate.reservoirC(),plate.conductanceWPerM2K(),
                                 top.conductanceWPerM2K(),top.reservoirC(),s==null?"":s.step(),
                                 s==null?"":s.timeS(),s==null?"":s.plateFaceC(),
                                 s==null?"":s.cell(0).temperatureC(),s==null?"":s.totals().residualJ(),
                                 e.getMessage().replace(',', '/'));
                        }
                    }
                }
            }
        }
    }

    public static void main(String[] args) throws IOException {
        Path out = Files.createDirectory(Path.of(args[0]));
        curves();
        Files.copy(Path.of("cases.csv"),out.resolve("cases.csv"));
        Files.copy(Path.of("paths.csv"),out.resolve("paths.csv"));
        uniform(out);
        comparisons(out);
        refinement(out);
        challenges(out);
    }
}
