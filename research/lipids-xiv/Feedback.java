package org.gastronomica.research;

import org.gastronomica.*;
import java.util.*;
import java.nio.file.Path;

/** Paired changes at identical discretisation. Computation independent of presentation. */
public final class Feedback {
    public static void main(String[] args)throws Exception{
        Locale.setDefault(Locale.ROOT);
        var run=PanRun.load(Path.of(args[0]));
        if(run.p.trial()!=PanRun.Trial.OBSTACLE)throw new IllegalArgumentException();
        for(int j=0;j<2;j++){
            var f=run.state(run.last(),j).f;
            double past=0,inside=0,minus=0,plus=0;
            for(int k=0;k<f.nx()*f.nx();k++){
                if(f.x(k)>.05)past+=f.mass(k);
                else if(f.x(k)>.04){
                    if(f.y(k)<0)minus+=f.mass(k);
                    else if(f.y(k)>.01)plus+=f.mass(k);
                    else inside+=f.mass(k);
                }
            }
            if(j==1 && inside!=0)throw new AssertionError("penetration");
            System.out.printf("arm %d in obstacle box, y− bypass, y+ bypass, past x=50 mm (mg): %.9g %.9g %.9g %.9g%n",
                j,inside*1e6,minus*1e6,plus*1e6,past*1e6);
        }
        System.out.println("m,split_s,peak_abs_delta_plate_K,peak_abs_delta_mean_K,terminal_delta_mean_K,terminal_delta_release_mg,delta_contact_mm2,terminal_compensation_J");
        for(int m:new int[]{12,24,48,96}){
            for(double split:new double[]{.25,.125,.0625}){
                var a=new PanRig(4,m,true,true,false,1,false);
                var b=new PanRig(4,m,true,true,false,1,true);
                double peak=0,mean=0,delta=0;
                for(int i=0;i<150;i++){
                    double bath=i<90?55:15;
                    for(var r:new PanRig[]{a,b})r.advance(2,bath,9.81*StrictMath.sin(StrictMath.toRadians(3)),0,PanRig.Gate.OPEN,PanRig.ACCESS,0,split);
                    peak=Math.max(peak,Math.abs(a.plateC()-b.plateC()));
                    delta=Arrays.stream(a.body().temperature()).average().orElseThrow()-Arrays.stream(b.body().temperature()).average().orElseThrow();
                    mean=Math.max(mean,Math.abs(delta));
                }
                System.out.printf("%d,%.5g,%.9g,%.9g,%.9g,%.9g,%.9g,%.9g%n",m,split,peak,mean,delta,
                    1e6*(a.film().mass()-b.film().mass()),1e6*(a.body().contact()-b.body().contact()),b.compensationJ());
            }
        }
    }
}
