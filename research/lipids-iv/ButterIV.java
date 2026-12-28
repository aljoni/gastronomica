import java.nio.file.Path;
import org.gastronomica.CompactionContact;
import org.gastronomica.CompactionContact.Press;
import org.gastronomica.CompactionContact.Thermal;

/** An independently heated, pressure-driven contact assay. */
public final class ButterIV {
    private static final double SLOPE=StrictMath.log(2)/30;
    private static final double MOBILITY=5e-8;

    private record Plan(String id,double step,double bath,double transfer,boolean fixed,
                        double drain,double plastic,double slope,double yield) {
        CompactionContact model() {
            return new CompactionContact(ReleaseStudy.path("tail40"),
                    new Thermal(.020,.001,30,bath,1200,transfer,fixed),
                    new Press(1000,1e5,yield,drain,plastic,slope,.15,900,.02),step);
        }
    }

    private static Plan nominal(double step) {
        return new Plan("moving-"+step,step,90,10,false,1e-7,MOBILITY,SLOPE,500);
    }

    public static void main(String[] args) throws Exception {
        var plans=new Plan[]{
                nominal(1),nominal(.5),nominal(.25),nominal(.125),nominal(.0625),
                new Plan("fixed-UA",.125,90,10,true,1e-7,MOBILITY,SLOPE,500),
                new Plan("cold",.125,30,10,false,1e-7,MOBILITY,SLOPE,500),
                new Plan("sealed",.125,90,10,false,0,MOBILITY,SLOPE,500),
                new Plan("elastic-cold",.125,30,10,false,1e-7,0,0,500),
                new Plan("elastic",.125,90,10,false,1e-7,0,0,500),
                new Plan("uniform-fluidity",.125,90,10,false,1e-7,MOBILITY,0,500),
                new Plan("no-yield",.125,90,10,false,1e-7,MOBILITY,SLOPE,1000),
                new Plan("half-inactive",.125,90,5,false,1e-7,MOBILITY,SLOPE,500),
                new Plan("full-resistance",.125,90,1/(.1+.1),false,1e-7,MOBILITY,SLOPE,500),
                new Plan("partial-block",.125,90,10,false,5e-8,MOBILITY,SLOPE,500),
                new Plan("sub-limit",.125,35,10,false,1e-7,MOBILITY,SLOPE,500)};
        try (var f=ReleaseStudy.writer(Path.of(args[0]),"butter-iv",
                "id,dt_s,initial_plate_C,h_W_m2K,fixed_UA,drain_per_Pa_s,plastic_per_Pa_s,slope_K_inv,yield_Pa,"
                +"t_s,pad_C,plate_C,contact_m2,G_W_K,strain,plastic_strain,pressure_Pa,crystal_kg,trapped_kg,"
                +"connected_kg,caught_kg,pad_delta_J,carried_J,load_J,elastic_J,hydraulic_J,plastic_J,"
                +"lipid_residual_kg,heat_residual_J,work_residual_J")) {
            for (var p:plans) {
                var model=p.model();
                var s=model.initial();
                int steps=(int)(15/p.step);
                for(int t=0;t<=300;t+=15) {
                    if (t>0) s=s.advance(steps);
                    if (s.timeS()!=t || Math.abs(s.lipidResidualKg())>1e-14 || Math.abs(s.workResidualJ())>1e-14
                            || Math.abs(s.heatResidualJ())>1e-7 || s.trappedKg()<0)
                        throw new AssertionError(p.id+" at "+t);
                    ReleaseStudy.row(f,p.id,p.step,p.bath,p.transfer,p.fixed,p.drain,p.plastic,p.slope,p.yield,
                            t,s.temperatureC(),s.plateC(),s.areaM2(),s.conductanceWPerK(),s.strain(),s.plasticStrain(),
                            s.pressurePa(),s.crystalKg(),s.trappedKg(),s.connectedKg(),s.exportedKg(),s.padDeltaJ(),
                            s.carriedJ(),s.loadJ(),s.elasticJ(),s.hydraulicJ(),s.slipJ(),s.lipidResidualKg(),
                            s.heatResidualJ(),s.workResidualJ());
                }
                var repeat=model.initial().advance(20*steps);
                if (s.exportedKg()!=repeat.exportedKg() || s.temperatureC()!=repeat.temperatureC())
                    throw new AssertionError("History dependence on recording mode");
            }
        }
    }
}
