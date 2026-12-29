package org.gastronomica.research;

import org.gastronomica.FreeLiquid;
import java.util.Locale;

/** Can the discrete interface settle at the static inclined plane? */
public final class Balance {
    private Balance(){}
    public static void main(String[] args) {
        int n=Integer.parseInt(args[0]);
        var l=new FreeLiquid(n,false);
        double x=l.width(),depth=.03,m=Math.tan(Math.toRadians(8));
        double equilibrium=x/2+m*x*x/(12*depth);
        System.out.println("n,s,centre_mm,ideal_mm,kinetic_J,max_speed_m_s,raw_above_plane_mm,marker_volume_above_percent,thermal_error_J");
        for(int i=1;i<=200;i++){
            l.advance(i*.01-(i-1)*.01,8);
            if(i%25!=0)continue;
            var r=l.ledger();
            var pos=l.xyz();var v=l.velocity();
            double max=0,above=0;int count=0;
            for(int j=0;j<v.length;j+=3){
                double speed=Math.sqrt(v[j]*v[j]+v[j+1]*v[j+1]+v[j+2]*v[j+2]);
                max=Math.max(max,speed);
                double error=pos[j+2]-(depth+m*(pos[j]-x/2));
                if(error>0)count++;
                above=Math.max(above,error);
            }
            System.out.printf(Locale.ROOT,"%d,%.2f,%.10g,%.10g,%.10g,%.10g,%.10g,%.10g,%.10g%n",
                    n,l.time(),r.centreX()*1000,equilibrium*1000,r.kinetic(),max,above*1000,count*300./pos.length,l.residual());
        }
    }
}
