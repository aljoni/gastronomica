import org.gastronomica.*;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/** A finite pan, an independently introduced charge and a previously prepared strip. */
public class EmptyPan {
    private static final double ROOM = 22;
    private static final Boundary AIR = Boundary.air(ROOM,10,.9,.008,1200);

    private static void report(String action, PanPool plate, StripAssembly body) {
        var columns = body == null ? List.<MoistureProfile>of()
                : IntStream.range(0,body.size()).mapToObj(i -> body.profile(i,0)).toList();
        var b = PanBalance.of(plate,ROOM,columns);
        var butter = plate.medium();
        System.out.printf(Locale.ROOT,"%s,%.0f,%.4f,%.0f,%.4f,%.0f,%.4f,%.4f,%.3g,%.3g%n",
                action,plate.seconds(),plate.panC(),butter==null?0:butter.seconds(),
                butter==null?0:butter.massKg()*1000,body==null?0:body.seconds(),
                columns.stream().mapToDouble(MoistureProfile::massKg).sum()*1000,
                plate.massKg()*1000,b.residualKg(),b.residualJ());
        if (Math.abs(b.residualKg())>1e-10 || Math.abs(b.residualJ())>1e-5)
            throw new IllegalStateException("Unbalanced experiment");
    }

    public static void main(String[] args) {
        System.out.println("event,pan_s,pan_C,charge_s,charge_g,strip_s,strip_g,receiver_g,residual_kg,residual_J");
        var plate = PanPool.empty(ROOM).finite(700,900,2.5).setpoint(180);
        report("empty",plate,null);
        plate = plate.advance(180,ROOM,false,false,List.of());
        report("preheated",plate,null);
        plate = plate.add(CookingMedium.butter(.015,4)).advance(45,ROOM,false,false,List.of());
        report("charged",plate,null);

        var mix = new Mixture().add(Ingredients.builtIn().get("beef"),.004,8);
        var slab = PorousFood.uniform(mix,Geometry.slab(.004,.001,16),
                Transport.defaults(),MoistureMaterial.muscle()).deform(Deformation.isotropic(.5));
        var lane = new StripAssembly.Lane(slab,StripMechanics.Material.fibrous(0),PanPool.DEFAULT_DRAIN_RATE);
        var specimen = StripAssembly.start(1,.15,9.81,true,Collections.nCopies(7,List.of(lane)),null,
                new StripAssembly.Environment(ROOM,310,AIR,false,false));
        var loaded = specimen.attach(plate).advance(120,1,ROOM);
        var separate = loaded.detach(AIR);
        report("removed",separate.pan(),separate.specimen());

        plate = separate.pan().setpoint(ROOM).advance(60,ROOM,false,false,List.of());
        report("cooling",plate,separate.specimen().advance(60,1));
    }
}
