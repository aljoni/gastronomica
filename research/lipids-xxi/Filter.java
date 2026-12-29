package org.gastronomica;

import static java.lang.Math.*;
import static org.gastronomica.ConfinedBed.*;

final class Filter {
    private Filter() {}
    static ConfinedBed slab(int n,double scale) {
        var m=new Material(.35,.65,0,0,1000,900,2000,75000,22,30,.4,scale*50000,2e-12/scale,
                false,Double.POSITIVE_INFINITY,0,0);
        return new ConfinedBed(m,n,.006,.0004,15);
    }
    public static void main(String[] args){
        System.out.println("n,U,peak_m_s,dp_Pa,dm_kg,base_Pa,top_Pa,hold_base_Pa,hold_top_Pa,hold_dm_kg");
        for(int n=16;n<=128;n*=2){
            var a=slab(n,1);
            var b=slab(n,2);
            var drive=new Drive(15,0,4000,true,0,3e9);
            var second=new Drive(15,0,4000,true,0,6e9);
            double peak=0;
            for(int j=0;j<36*2048;j++){
                a.step(1./2048,drive);
                b.step(1./2048,second);
                peak=max(peak,a.layer(0).faceM3s()/.0004);
            }
            var t=a.totals();
            double dp=0;
            for(int i=0;i<n;i++)dp=max(dp,abs(a.layer(i).pressurePa()-b.layer(i).pressurePa()));
            double dm=abs(t.collectedKg()/2-b.totals().collectedKg());
            double lo=a.layer(0).pressurePa(),hi=a.layer(n-1).pressurePa();
            var hold=new Drive(15,0,4000,false,0);
            for(int j=0;j<36*2048;j++)a.step(1./2048,hold);
            System.out.println(n+","+(1-t.heightM()/.006)/.08+","+peak+","+dp+","+dm+","+lo+","+hi+","+
                a.layer(0).pressurePa()+","+a.layer(n-1).pressurePa()+","+(a.totals().collectedKg()-t.collectedKg()));
        }
    }
}
