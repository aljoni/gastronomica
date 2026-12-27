import java.io.*;
import java.nio.file.*;
import org.gastronomica.CompliantChamber;
import static java.lang.StrictMath.*;

/** Manufactured pressure-driven expansion with independently known turning points. */
public final class RadialBench {
    static final double GAMMA=1006/(1006-287.05),TARGET=1.1;
    // Unit axial stiffness and twice that radial stiffness. Pick launch pressure
    // from the analytic turning point without fitting any trajectory.
    static final double RATIO=(GAMMA-1)*(pow(TARGET,3)-1+1.5*pow(TARGET-1,2))/
            (1-pow(TARGET,3*(1-GAMMA)));

    static double fixedTurn() {
        double lo=1,hi=2;
        for(int i=0;i<60;i++){
            double z=(lo+hi)/2;
            double work=RATIO*(1-pow(z,1-GAMMA))/(GAMMA-1)-(z-1);
            if(work>.5*(z-1)*(z-1))lo=z;else hi=z;
        }
        return .5*(lo+hi);
    }
    static CompliantChamber.State turn(CompliantChamber model,double step) {
        var s=model.start();
        for(int i=0;i<100000;i++) {
            var next=model.step(s,step);
            if(next.axialSpeed()<=0) {
                double lo=0,hi=step;
                for(int k=0;k<50;k++) {
                    double dt=.5*(lo+hi);
                    if(model.step(s,dt).axialSpeed()>0)lo=dt;else hi=dt;
                }
                return model.step(s,.5*(lo+hi));
            }
            s=next;
        }
        throw new AssertionError("No axial turning point");
    }
    public static void main(String[] args)throws IOException {
        try(var out=ConnectedStudy.writer(Path.of(args[0]),"radial",
                "case,dt,gamma,pressure_ratio,axial_k,radial_k,radial_inertia,fixed,turn_time,radius,height,volume,"
                +"area,pressure,radial_v,axial_v,kinetic,elastic,available,radial_work,axial_work,frozen_work,"
                +"energy_error,work_error,exact_height,height_error")) {
            for(String variant:new String[]{"fixed","compliant","stiffer"}) {
                boolean fixed=variant.equals("fixed"),stiff=variant.equals("stiffer");
                var model=new CompliantChamber(RATIO,GAMMA,1,stiff?4:2,2,fixed);
                double target=fixed?fixedTurn():TARGET;
                double prior=Double.POSITIVE_INFINITY;
                for(int n:new int[]{16,32,64,128,256,512,1024}) {
                    double dt=1./n;
                    var s=turn(model,dt);
                    double w=model.available(s);
                    double energy=model.kinetic(s)+model.elastic(s)-w;
                    double work=s.radialWork()+s.axialWork()-w;
                    double error=abs(s.height()-target);
                    if(!(abs(s.axialSpeed())<1e-12 && abs(energy)<.1*dt*dt && abs(work)<.1*dt*dt
                            && (stiff || error<.5*prior) && (fixed?s.radius()==1 && s.radialWork()==0:
                            s.radius()>1 && (stiff || abs(s.radialWork()-2*s.axialWork())<1e-12))))
                        throw new AssertionError("Cylinder oracle "+variant+" "+n+" "+energy+" "+work+" "+error);
                    prior=error;
                    ConnectedStudy.row(out,variant,dt,GAMMA,RATIO,model.axialStiffness(),model.radialStiffness(),
                            model.radialInertia(),fixed?1:0,s.time(),s.radius(),s.height(),s.volume(),s.radius()*s.radius(),
                            model.forces(s).gauge()+1,s.radialSpeed(),s.axialSpeed(),model.kinetic(s),model.elastic(s),w,
                            s.radialWork(),s.axialWork(),s.frozenAreaWork(),energy,work,stiff?"":target,stiff?"":error);
                }
            }
            if(out.checkError())throw new IOException("Truncated cylinder file");
        }
    }
}
