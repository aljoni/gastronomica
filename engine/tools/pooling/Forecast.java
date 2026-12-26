import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.gastronomica.*;
import static org.gastronomica.Component.*;

/** Frozen lipid-release extrapolation to a homogeneous pan-fried patty. */
public final class Forecast {
    public static void main(String[] args) {
        System.out.println("depthMm,initialFatPercent,fatLostPercent,massRetainedPercent,centreC");
        var dry = Boundary.contact(175,310);
        var air = Boundary.air(25,10,.9,.008,1200);
        for (int depth=4; depth<=30; depth++) for (int percent=5; percent<=40; percent+=1) {
            double f = percent/100., lean = 1-f;
            var formulation = new Ingredient("test",
                    Map.of(WATER,.75*lean,PROTEIN,.23*lean,MINERALS,.01*lean,OTHER,.01*lean,FAT,f),
                    0,0,0,5.6,.05,.002,1000,0,40,.9,60);
            var grid = Geometry.slab(.001*depth,.008,16);
            double mass = 1000*grid.volumeM3();
            var food = PorousFood.uniform(new Mixture().add(formulation,mass,8),grid,
                    Transport.defaults(),MoistureMaterial.muscle()).deform(Deformation.isotropic(.5));
            var patches = List.of(new PanPool.Patch(food,dry,air,0,PanPool.DEFAULT_DRAIN_RATE));
            var pan = PanPool.empty(175).advance(210,22,true,false,patches)
                    .advance(210,22,true,true,patches);
            var p = food.observe();
            System.out.printf(Locale.ROOT,"%d,%d,%.10g,%.10g,%.10g%n",depth,percent,
                    100*pan.lipidKg()/(mass*f),100*p.massKg()/mass,
                    ThermalProbe.atM(p,.5*p.geometry().lengthM(),air,pan.contact(dry,0,p.geometry().scale())));
        }
    }
}
