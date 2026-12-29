package org.gastronomica.research;
import org.gastronomica.*;
import java.util.Arrays;
import static java.lang.Math.*;

/** SI in Core. Units in machine-readable column headers. */
public final class IslandStudies {
    private IslandStudies(){}
    public static final String HEADER="arm,t_s,steps,height_mm,volume_ml,footprint_mm2,cm_z_mm,min_C,max_C,mean_C,peak_stress_Pa,mean_p,peak_p,mean_mu_Pa,retained_g,crystal_g,mobile_g,receiver_g,lower_origin_g,upper_origin_g,max_depth_mm,cm_x_mm,body_in_J,film_in_J,body_thermal_J,elastic_J,gravity_change_J,plastic_heating_J,load_work_J,drag_loss_J,link_loss_J,film_loss_J,total_error_J,mass_error_kg,heat_removed_J,film_J,dt_limit_s,film_steps,record_bytes,plate_C,plate_J,heater_J,air_J,compensation_J,tilt_work_J,ax_m_s2,ay_m_s2,film_mobile_g,film_frozen_g,cm_y_mm,lower_x_mm,upper_x_mm,area1_mm2,area10_mm2,extent1_mm,extent10_mm,mean_density_kg_m3,lower_error_kg,upper_error_kg,underflows,east_mg,north_mg,west_mg,south_mg,first_s,perimeter_mm,wall_work_J,swept_mg,locked_s,min_plate_C,max_plate_C,ring1,ring10";
    private static double sum(double[] data){return Arrays.stream(data).sum();}
    static double centre(double moment,double mass){return mass==0?Double.NaN:moment/mass*1e3;}
    public static String line(String name,IslandRig r){
        var s=r.body();var t=r.film();
        var T=Arrays.stream(s.temperature()).summaryStatistics();
        var p=Arrays.stream(s.plastic()).summaryStatistics();
        double peak=0,x=0,y=0,a=0,b=0,mu=0;
        double f1=0,f10=0,h1=0,h10=0,low=100,high=0;
        int m=t.nx(),n=s.resolution(),count=n*n*n;
        for(int i=0;i<m*m;i++){
            peak=max(peak,t.height(i));
            x+=t.mass(i)*t.centroidX(i); y+=t.mass(i)*t.centroidY(i);
            a+=t.origin0(i)*t.centroidX(i); b+=t.origin1(i)*t.centroidX(i);
            double extent=max(abs(t.x(i)-.010),abs(t.y(i)-.010))+t.dx()*.5;
            low=min(low,r.plate(i));high=max(high,r.plate(i));
            if(t.height(i)>=1e-6){h1+=t.access(i);f1=max(f1,extent);}
            if(t.height(i)>=1e-5){h10+=t.access(i);f10=max(f10,extent);}
        }
        for(int i=0;i<count;i++)mu+=s.stiffness(i)/count;
        double volume=sum(s.volume()),area=t.dx()*t.dx()*1e6;
        StringBuilder result=new StringBuilder(name);
        for(double v:new double[]{s.time(),s.steps(),s.height()*1e3,volume*1e6,s.contact()*1e6,
                s.centreHeight()*1e3,T.getMin(),T.getMax(),T.getAverage(),Arrays.stream(s.stress()).max().orElseThrow(),
                p.getAverage(),p.getMax(),mu,s.mass()*1e3,s.activeKg()*(count-sum(s.phase()))*1e3,
                s.activeKg()*sum(s.liquid())*1e3,t.mass()*1e3,t.origin0()*1e3,t.origin1()*1e3,peak*1e3,centre(x,t.mass()),
                s.heat(),t.heat(),s.thermal(),s.elastic(),s.gravityChange()+t.gravity(),
                s.plasticHeat(),s.work(),s.dragLoss(),r.linkLoss(),t.dissipation(),r.residual(),r.massError(),s.exportedHeat(),
                t.enthalpy(),s.maximumStep(),t.steps(),r.checkpoint().length,r.plateC(),r.plateJ(),r.heaterJ(),r.airJ(),
                r.compensationJ(),r.tiltWork(),t.ax(),t.ay(),t.liquidMass()*1e3,(t.mass()-t.liquidMass())*1e3,
                centre(y,t.mass()),centre(a,t.origin0()),centre(b,t.origin1()),area*h1,area*h10,
                f1*1e3,f10*1e3,s.mass()/volume,r.originError(0),r.originError(1),t.underflows(),
                r.sideKg(0)*1e6,r.sideKg(1)*1e6,r.sideKg(2)*1e6,r.sideKg(3)*1e6,r.firstRelease(),
                (t.high()-t.low())*4000,t.wallWork(),t.sweptKg()*1e6,r.pinnedSeconds(),low,high,
                ring(t,1e-6),ring(t,1e-5)})
            result.append(',').append(v);
        return result.toString();
    }

    // Separator test. Permit even diagonal connections for the dry complement.
    static int ring(IslandFilm t,double threshold){
        int m=t.nx(),n=m*m;
        boolean[] seen=new boolean[n];
        int[] q=new int[n];int last=1;
        q[0]=n/2+m/2;seen[q[0]]=true;
        for(int p=0;p<last;p++){
            int i=q[p];
            if(i%m==0||i%m==m-1||i<m||i>=n-m)return 0;
            for(int j=-1;j<=1;j++)for(int k=-1;k<=1;k++){
                int v=i+j*m+k;
                if(!seen[v]&&t.height(v)<threshold){seen[v]=true;q[last++]=v;}
            }
        }
        return 1;
    }
}
