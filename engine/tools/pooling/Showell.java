import java.util.List;
import java.util.Locale;
import org.gastronomica.*;

/** Exploratory reconstruction using the same columns as LiquidStudy. */
public final class Showell {
    private static final Boundary DRY = Boundary.contact(177,310);
    private static final Boundary AIR = Boundary.air(25,10,.9,.008,1200);
    private static final Boundary COOL = Boundary.air(22,8,.9,.006,1200);
    private static PorousFood slab(Ingredient m, double area, double mm, MoistureMaterial material) {
        var grid = Geometry.slab(mm*.001, area, 40);
        var load = new Mixture().add(m, m.densityKgM3()*grid.volumeM3(), 8);
        return PorousFood.uniform(load, grid, Transport.defaults(), material).deform(Deformation.isotropic(.5));
    }

    private static void run(double depth,boolean render) {
        var lean=slab(LiquidStudy.LEAN,.00495,depth,MoistureMaterial.muscle());
        var fat=slab(LiquidStudy.RICH,.00405,depth,MoistureMaterial.defaults());
        double initial=lean.observe().massKg()+fat.observe().massKg();
        double water=lean.observe().waterKg()+fat.observe().waterKg();
        double lipid=lean.observe().massKg()*.147+fat.observe().massKg()*.843;
        double r=render?PanPool.DEFAULT_DRAIN_RATE:0;
        var patches=List.of(new PanPool.Patch(lean,DRY,AIR,0,r),new PanPool.Patch(fat,DRY,AIR,0,r));
        var pan=PanPool.empty(177);
        for (int sec:new int[]{180,420,660,4260}) {
            if (sec==4260) {
                lean.advance(3600,COOL,COOL,true,true);
                fat.advance(3600,COOL,COOL,true,true);
            } else {
                pan=pan.advance(sec==180?180:240,22,true,sec==420,patches);
            }
            double mass=lean.observe().massKg()+fat.observe().massKg();
            double lost=water-lean.observe().waterKg()-fat.observe().waterKg();
            System.out.printf(Locale.ROOT,"scenario,%.1f,%b,%d,%.6f,%.6f,%.6f,%.6f%n",
                    depth,render,sec,100*mass/initial,100*lost/initial,100*pan.lipidKg()/initial,100*pan.lipidKg()/lipid);
        }
    }

    public static void main(String[] args) {
        System.out.println("source,depthMm,enabled,s,yieldPercent,waterLossPercentRawMass,fatLossPercentRawMass,fatLossPercentRawFat");
        for (double depth:new double[]{2,4,6}) {
            run(depth,false);
            run(depth,true);
        }
    }
}
