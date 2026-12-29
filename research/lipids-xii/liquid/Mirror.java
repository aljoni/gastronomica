package org.gastronomica.research;

import org.gastronomica.FreeLiquid;
import java.util.Locale;

/** Diagnose reflection failure separately from admissibility of each input. */
public final class Mirror {
    private Mirror(){}
    public static void main(String[] args) {
        int n=Integer.parseInt(args[0]),sub=Integer.parseInt(args[1]);
        double nu=.0001,dx=.03/n,cap=Math.min(.20*dx/Math.sqrt(9.81*.06),.12*dx*dx/nu);
        double ratio=.005/(sub-.25)/cap;
        var l=new FreeLiquid(n,true,nu,.4,ratio);
        System.out.println("s,steps,mean_y_offset_m,max_pair_distance_m,max_pair_speed_diff_m_s,misregistered_pairs,heat_J,centre_x_mm,centre_z_mm,marked_ratio");
        for(int f=1;f<=36;f++){
            l.advance(.18*f/36-.18*(f-1)/36,0);
            double[] x=l.xyz(),v=l.velocity();
            double error=0,dv=0;
            int count=0;
            for(int k=0;k<4*n;k++)for(int j=0;j<n;j++)for(int i=0;i<2*n;i++){
                int a=3*((k*2*n+j)*2*n+i),b=3*((k*2*n+2*n-1-j)*2*n+i);
                double ex=x[a]-x[b], ey=x[a+1]+x[b+1]-.06, ez=x[a+2]-x[b+2];
                error=Math.max(error,Math.sqrt(ex*ex+ey*ey+ez*ez));
                ex=v[a]-v[b];ey=v[a+1]+v[b+1];ez=v[a+2]-v[b+2];
                dv=Math.max(dv,Math.sqrt(ex*ex+ey*ey+ez*ez));
                if((int)(x[a]/dx)!=(int)(x[b]/dx) || (int)(x[a+1]/dx)+(int)(x[b+1]/dx)!=2*n-1 ||
                        (int)(x[a+2]/dx)!=(int)(x[b+2]/dx))count++;
            }
            var r=l.ledger();
            System.out.printf(Locale.ROOT,"%.3f,%d,%.10g,%.10g,%.10g,%d,%.10g,%.10g,%.10g,%.10g%n",
                    l.time(),r.steps(),r.centreY()-.03,error,dv,count,l.heat(),r.centreX()*1000,r.centreZ()*1000,r.activeCells()*24./x.length);
        }
    }
}
