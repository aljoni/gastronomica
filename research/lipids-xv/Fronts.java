package org.gastronomica.research;
import org.gastronomica.*;
import java.util.Locale;
import static java.lang.Math.*;

/** Resolve onset at each split. No rendered pixel determines a detector. */
public final class Fronts {
    public static void main(String[] args){
        System.out.println("n,m,gradient,split_s,first_s,sites,first_east_ng,first_north_ng,first_west_ng,first_south_ng,ring1_s,ring10_s,final_ring1,final_ring10,film_mg,footprint_mm2,depth_mm,quarter_L1,thin_lock_s");
        for(int m:new int[]{18,24,30,48,60,96})experiment(4,m,0,.25);
        for(int n:new int[]{2,3,5,6})experiment(n,30,0,.25);
        for(double dt:new double[]{.5,.125,.0625})experiment(4,30,0,dt);
        for(double g:new double[]{.001,.8,-.8})experiment(4,30,g,.25);
    }
    private static void experiment(int n,int m,double gradient,double dt){
        var r=new IslandRig(n,m,true,true,false,1,false);
        double ring1=-1,ring10=-1,maxDiff=0,thin=0,depth=0;
        int sites=0;
        double[] side=new double[4];
        for(int t=0;t<(int)(480/dt);t++){
            r.advance(dt,t*dt<240?55:15,0,0,IslandRig.Gate.OPEN,IslandRig.ACCESS,0,dt,1,gradient,false);
            var f=r.film();
            if(f.mass()==0)continue;
            if(r.time()==r.firstRelease()){
                for(int k=0;k<4;k++)side[k]=r.sideKg(k)*1e12;
                for(int k=0;k<m*m;k++)if(r.rate(k)>0)sites++;
            }
            if(ring1<0&&IslandStudies.ring(f,1e-6)==1)ring1=r.time();
            if(ring10<0&&IslandStudies.ring(f,1e-5)==1)ring10=r.time();
            if(t*dt%2==0 || (t+1)*dt==480){
                double err=0;
                for(int k=0;k<m*m;k++){
                    int i=k%m,j=k/m;
                    err+=abs(f.mass(k)-f.mass(m-1-j+i*m));
                }
                maxDiff=max(maxDiff,err/f.mass());
            }
            if(f.pinned()){
                double peak=0;
                for(int k=0;k<m*m;k++){
                    int i=k%m,j=k/m;
                    double x=abs(i+.5-m*.5)-.5,y=abs(j+.5-m*.5)-.5;
                    if(max(x,y)==f.ring() && min(x,y)<m/6.-f.low()/f.dx())peak=max(peak,f.thicknessSolid(k));
                }
                if(peak<1e-6)thin+=dt;
            }
        }
        var f=r.film();
        for(int i=0;i<m*m;i++)depth=max(depth,f.height(i));
        System.out.printf(Locale.ROOT,"%d,%d,%g,%g,%.5f,%d,%.8g,%.8g,%.8g,%.8g,%.5f,%.5f,%d,%d,%.9g,%.9g,%.8g,%.6g,%.5f%n",
                n,m,gradient,dt,r.firstRelease(),sites,side[0],side[1],side[2],side[3],ring1,ring10,
                IslandStudies.ring(f,1e-6),IslandStudies.ring(f,1e-5),f.mass()*1e6,r.body().contact()*1e6,depth*1e3,maxDiff,thin);
    }
}
