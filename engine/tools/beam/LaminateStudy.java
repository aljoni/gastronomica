import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.gastronomica.*;
import static org.gastronomica.Component.*;
import static org.gastronomica.StripMechanics.*;

/** Symmetric heating, progressively different mechanical properties.
 * Run from tools/beam as described in docs/strip-mechanics.md. */
public final class LaminateStudy {
    static final Material ACTIVE = new Material(1e5,1e5,0,.02,0,0);
    static final Material PASSIVE = Material.isotropic(1e5);
    static final Material ROTATED = new Material(1e5,1e5,0,.02,0,StrictMath.PI/2);
    static final double G = 9.80665;
    static final int CELLS = 32;
    static final double LENGTH = .1;

    private record Case(String name, Assignment assignment, boolean turned, double gravity) {}

    public static void main(String[] args) throws IOException {
        Locale.setDefault(Locale.ROOT);
        var matrix = new Ingredient("matrix_x", Map.of(WATER,.74, PROTEIN,.24, MINERALS,.02),
                0,0,0,7,.04,.001,1000,0,0,1,65);
        var body = PorousFood.uniform(new Mixture().add(matrix,.012,20), Geometry.slab(.004,.003,CELLS),
                Transport.defaults(), MoistureMaterial.defaults());
        Boundary hot = Boundary.contact(90,500);
        Assignment activeHigh = (j,k) -> k<CELLS/2 ? PASSIVE : ACTIVE;
        var examples = List.of(
                new Case("high",activeHigh,false,G),
                new Case("high_free",activeHigh,false,0),
                new Case("inverted",activeHigh,true,G),
                new Case("inverted_free",activeHigh,true,0),
                new Case("low",(j,k) -> k<CELLS/2 ? ACTIVE : PASSIVE,false,G),
                new Case("rotated",(j,k) -> k<CELLS/2 ? PASSIVE : ROTATED,false,G),
                new Case("uniform",(j,k) -> ACTIVE,false,G),
                new Case("sandwich_free",(j,k) -> (k<CELLS/4 || k>=3*CELLS/4) ? ACTIVE : PASSIVE,false,0),
                new Case("sandwich",(j,k) -> (k<CELLS/4 || k>=3*CELLS/4) ? ACTIVE : PASSIVE,false,G));
        try (var result = new PrintWriter(Files.newBufferedWriter(Path.of("laminate.csv")));
             var points = new PrintWriter(Files.newBufferedWriter(Path.of("profiles.csv")))) {
            result.println("case,seconds,mean_C,gravity_m_s2,turned,length_mm,strain,natural_per_m,"+
                    "realised_per_m,lift_max_mm,contact_fraction,reaction_N,limited,residual_kg,residual_J");
            points.println("case,seconds,node,x_mm,lift_mm");
            for (int t : new int[]{0,5,10,15,20,25,30,40,60,90,120,180,300}) {
                body.advance(t-body.observe().seconds(),hot,hot);
                var reading = body.observe();
                for (Case c : examples) {
                    var input = laminate(LENGTH,List.of(body),c.assignment);
                    var shape = solve(LENGTH,List.of(input),c.turned,c.gravity,128,CLEARANCE_M);
                    Station s = shape.stations().getFirst();
                    double max = shape.points().stream().mapToDouble(Node::liftM).max().orElseThrow();
                    result.printf("%s,%d,%.6f,%.6f,%s,%.6f,%.8f,%.7f,%.7f,%.7f,%.8f,%.8f,%s,%.4e,%.4e%n",
                            c.name,t,reading.meanC(),c.gravity,c.turned,1000*s.lengthM(),s.strain(),
                            s.naturalPerM(),s.curvaturePerM(),1000*max,s.contact(),s.reactionN(),
                            shape.limited(),reading.balance().residualKg(),reading.balance().residualJ());
                    if (t==300 || c.name.equals("high_free")) {
                        for (int i=0; i<shape.points().size(); i++) {
                            Node p = shape.points().get(i);
                            points.printf("%s,%d,%d,%.8f,%.8f%n",c.name,t,i,p.xM()*1000,p.liftM()*1000);
                        }
                    }
                }
            }
        }
        try (var result = new PrintWriter(Files.newBufferedWriter(Path.of("convergence.csv")))) {
            result.println("intervals,mid_arch_mm,error_mm,free_end_lift_mm,geometric_contact");
            for (int n : new int[]{4,8,16,32,64,128,256}) {
                double length=.1, curvature=-8, ei=.001, total=.01, g=9.81;
                var s = new Section(0,curvature,ei,.004,.006,total);
                var a = solve(length,List.of(s),false,g,n,0);
                double exact = -curvature*length*length/8-5*total*g*length*length*length/(384*ei);
                var f = solve(.15,List.of(new Section(0,15,3e-5,.004,.009,.036)),false,g,n,0);
                double y = a.stations().getFirst().liftM();
                result.printf("%d,%.10f,%.10f,%.10f,%.9f%n",n,1000*y,1000*(y-exact),
                        1000*f.points().getFirst().liftM(),f.stations().getFirst().contact());
            }
        }
    }
}
