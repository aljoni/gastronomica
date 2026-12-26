import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.gastronomica.*;
import static org.gastronomica.Component.*;

/** Two flat 1-D columns. The separated receiving pan has zero initial load. */
public final class LiquidStudy {
    static final Ingredient LEAN = new Ingredient("lane_a",
        Map.of(WATER,.620,PROTEIN,.180,FAT,.147,SALT,.027,GLUCOSE,.009,MINERALS,.017),
        0,0,0,5.8,.05,.02,1050,.7,35,.9,60);
    static final Ingredient RICH = new Ingredient("lane_b",
        Map.of(WATER,.103,PROTEIN,.029,FAT,.843,SALT,.013,GLUCOSE,.003,MINERALS,.009),
        0,0,0,5.8,.01,.01,940,.3,35,.8,60);
    private static final Boundary DRY = Boundary.contact(170,310);
    private static final Boundary AIR = Boundary.air(25,10,.9,.008,1200);

    private static PorousFood slab(Ingredient m, double area, int n, MoistureMaterial material) {
        var grid = Geometry.slab(.004, area, n);
        var load = new Mixture().add(m, m.densityKgM3()*grid.volumeM3(), 8);
        return PorousFood.uniform(load, grid, Transport.defaults(), material).deform(Deformation.isotropic(.5));
    }

    private static void run(String name, int count, int subdivisions, double rate,
                            boolean finite, boolean add, boolean paired) {
        var lean = slab(LEAN,.00495,count,MoistureMaterial.muscle());
        var fat = slab(RICH,.00405,count,MoistureMaterial.defaults());
        var list = List.of(new PanPool.Patch(lean,DRY,AIR,0,rate),new PanPool.Patch(fat,DRY,AIR,0,rate));
        var pool = PanPool.empty(170);
        if (finite) pool = pool.finite(700,500,2.5);
        double inlet = 0;
        for (int sec=0; sec<=480; sec++) {
            if (add && sec==60) pool = pool.add(CookingMedium.butter(.015,4));
            if (sec%5==0 || sec==1 || sec==61) {
                var a=lean.observe(); var b=fat.observe();
                var charge=pool.medium();
                double volume = a.geometry().volumeM3()+b.geometry().volumeM3();
                var x=a.balance(); var y=b.balance();
                double mass=a.massKg()+b.massKg();
                double residualKg = x.initialKg()+y.initialKg()+x.condensedKg()+y.condensedKg()
                    - x.evaporatedKg()-y.evaporatedKg()-x.dripKg()-y.dripKg()+pool.dripKg()
                    - mass-pool.massKg()-pool.evaporatedKg();
                double residualJ = x.initialJ()+y.initialJ()+x.conversionJ()+y.conversionJ()
                    + inlet - x.vaporJ()-y.vaporJ()-x.dripJ()-y.dripJ()+pool.dripJ()
                    - x.storedJ()-y.storedJ()+pool.suppliedJ()-pool.lossJ()
                    - pool.capacityJPerK()*(pool.panC()-170)+pool.airJ()-pool.vaporJ()-pool.enthalpyJ();
                if (charge!=null) {
                    residualKg+=charge.initialKg()-charge.massKg()-charge.evaporatedKg();
                    residualJ+=charge.initialJ()+charge.airJ()-charge.enthalpyJ()-charge.vaporJ();
                }
                if (Math.abs(residualKg)>1e-11 || Math.abs(residualJ)>1e-5)
                    throw new AssertionError("Combined balance "+residualKg+" kg "+residualJ+" J");
                System.out.printf(Locale.ROOT,"%s,%d,%d,%d,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g%n",
                    name,count,subdivisions,sec,mass*1e3,volume*1e6,pool.panC(),a.meanC(),b.meanC(),
                    pool.lipidKg()*1e3,pool.dripKg()*1e3,pool.waterKg()*1e3,pool.evaporatedKg()*1e3,
                    pool.toFoodJ(),pool.suppliedJ(),charge==null?0:charge.toFoodJ(),residualKg,residualJ);
            }
            boolean turned=(sec/120)%2==1;
            if (sec==480) break;
            double startAir=lean.traffic(!turned).heatJ()+fat.traffic(!turned).heatJ();
            for (int j=0;j<subdivisions;j++) {
                double dt=1./subdivisions;
                if (paired) pool=pool.advance(dt,22,true,turned,list);
                else {
                    for (var p:list) p.food().advance(dt,turned?AIR:DRY,turned?DRY:AIR,true,true);
                }
            }
            inlet+=lean.traffic(!turned).heatJ()+fat.traffic(!turned).heatJ()-startAir;
            if (!paired) inlet=lean.observe().balance().lowHeatJ()+fat.observe().balance().lowHeatJ()
                +lean.observe().balance().highHeatJ()+fat.observe().balance().highHeatJ();
        }
    }
    public static void main(String[] args) {
        System.out.println("case,cells,stepsPerSecond,s,massG,volumeMl,plateC,meanLeanC,meanFatC,renderedG,waterReceivedG,remainingWaterG,poolVaporG,receiverToFoodJ,suppliedJ,butterToFoodJ,residualKg,residualJ");
        run("open",40,1,0,false,false,false);
        run("water",40,1,0,false,false,true);
        double rate=PanPool.DEFAULT_DRAIN_RATE;
        run("collected",40,1,rate,false,false,true);
        run("lower",40,1,rate*.1,false,false,true);
        run("higher",40,1,rate*5,false,false,true);
        run("coarse",16,1,rate,false,false,true);
        run("fine",96,1,rate,false,false,true);
        run("half",40,2,rate,false,false,true);
        run("quarter",40,4,rate,false,false,true);
        run("finite",40,1,rate,true,false,true);
        run("added",40,1,rate,true,true,true);
    }
}
