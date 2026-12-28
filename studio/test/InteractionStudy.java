package org.gastronomica.studio;

import org.gastronomica.Component;
import java.util.Locale;

/** Controlled counterfactuals. These are neither a user's missing event log nor a calibration. */
public final class InteractionStudy {
    private static void row(String arm,Session s) {
        var f=s.film();
        var a=s.account();
        var o=s.at(s.panStation());
        var r=s.bed();
        if(Math.abs(a.massErrorKg())>=1e-9 || Math.abs(a.energyErrorJ())>=1e-4)
            throw new AssertionError(a);
        if(Math.abs(o.kg(Component.FAT)-.01)>1e-12) throw new AssertionError("matrix fat");
        System.out.printf(Locale.ROOT,"%s,%d,%d,%d,%.9f,%.9f,%.9f,%.9f,%.9f,%d,%d,%.9f,%.9f,%s,%s,%.12g,%.12g%n",
            arm,(long)s.seconds(),s.panAge(),s.target(3),1000*o.massKg(),o.temperatureC(),o.moisture(),
            o.texture().coagulated(),r.travelM()*1000,r.formed(),r.broken(),1000*o.kg(Component.FAT),
            f==null?0:1000*f.massKg(),f==null?"":f.temperatureC(),f==null?"":f.toFoodJ(),
            a.massErrorKg(),a.energyErrorJ());
    }
    public static void main(String[] args){
        System.out.println("arm,time_s,spatial_s,pan_C,matrix_g,mean_C,moisture,coagulation,travel_mm,formed,broken,matrix_fat_g,film_g,film_C,film_to_matrix_J,mass_error_kg,energy_error_J");
        for(int g:new int[]{0,5,10,25})for(int op:new int[]{0,6,110}){
            var s=new Session();
            s.add(2,"egg",100,20);
            s.stir(2,true);s.advance(10);s.stir(2,false);
            if(g>0){s.add(3,"oil",g,20);s.layer();}
            else{s.move(2,3);s.projectPan();}
            s.heat(3,145);
            String arm="oil"+g+"-stroke"+op;
            row(arm,s);
            for(int i=0;i<210;i++){
                if(i==150)s.heat(3,20);
                if(i==op && op>0)s.stroke(-83,10,83,-6);else s.advance(1);
                if(i%5==4||i==op)row(arm,s);
            }
            s.verify();
        }
        // Six plausible histories with different waiting and switching times.
        // No inverse inference from screenshots. Same matrix and heat solver.
        for(int delay:new int[]{0,48})for(int change:new int[]{194,438,856}){
            var s=new Session();
            s.add(3,"egg",100,20);
            s.advance(delay);
            s.projectPan();s.heat(3,120);s.extend();
            for(int t:new int[]{50,194,438,856,948,1200}){
                s.advance(t-(int)s.seconds());
                row("delay"+delay+"-switch"+change,s);
                if(t==change)s.heat(3,220);
            }
            s.verify();
        }
    }
}
