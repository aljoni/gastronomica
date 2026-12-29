package org.gastronomica.research;
import org.gastronomica.*;
import java.util.*;
import java.nio.file.*;
import java.io.*;

public final class Histories {
    static final String HEADER="arm,t_s,steps,height_mm,volume_ml,footprint_mm2,cm_z_mm,min_C,max_C,mean_C,peak_stress_Pa,mean_p,peak_p,mean_mu_Pa,retained_g,crystal_g,mobile_g,receiver_g,lower_origin_g,upper_origin_g,max_depth_mm,mean_travel_mm,heat_solid_J,heat_tray_J,thermal_J,elastic_J,stored_gravity_change_J,plastic_heating_J,load_work_J,bath_loss_J,pipe_loss_J,tray_loss_J,total_error_J,mass_error_kg,heat_removed_J,film_J,solid_steps_dt_max_s,film_steps,record_bytes";
    static double sum(double[] data){return Arrays.stream(data).sum();}
    static String line(String name,MemoryRig r){
        var s=r.body();var t=r.film();
        var T=Arrays.stream(s.temperature()).summaryStatistics();
        var p=Arrays.stream(s.plastic()).summaryStatistics();
        double peak=0,x=0,mu=0;
        for(int i=0;i<t.nx()*t.nz();i++){
            peak=Math.max(peak,t.height(i));
            x+=t.mass(i)*t.dx()*(.5+i%t.nx());
        }
        int n=s.resolution(),count=n*n*n;
        for(int i=0;i<count;i++)mu+=s.stiffness(i)/count;
        StringBuilder result=new StringBuilder(name);
        for(double v:new double[]{s.time(),s.steps(),s.height()*1e3,sum(s.volume())*1e6,s.contact()*1e6,
                s.centreHeight()*1e3,T.getMin(),T.getMax(),T.getAverage(),Arrays.stream(s.stress()).max().orElseThrow(),
                p.getAverage(),p.getMax(),mu,s.mass()*1e3,s.activeKg()*(count-sum(s.phase()))*1e3,
                s.activeKg()*sum(s.liquid())*1e3,t.mass()*1e3,t.origin0()*1e3,t.origin1()*1e3,peak*1e3,t.mass()==0?Double.NaN:x/t.mass()*1e3,
                s.heat(),t.heat(),s.thermal(),s.elastic(),s.gravityChange()+t.gravity()-MemoryRig.G*MemoryRig.DROP*t.mass(),
                s.plasticHeat(),s.work(),s.dragLoss(),r.linkLoss(),t.dissipation(),r.residual(),r.massError(),s.exportedHeat(),t.enthalpy(),s.maximumStep(),t.steps(),r.checkpoint().length})
            result.append(',').append(v);
        return result.toString();
    }
    static void trial(String name,int n,int m,double factor,double ds,double access,boolean plastic,boolean area,int duration,Path dest)throws IOException{
        long start=System.nanoTime();
        var r=new MemoryRig(n,plastic,area,factor,m);
        try(var out=Files.newBufferedWriter(dest.resolve(name+".csv"),StandardOpenOption.CREATE_NEW)){
            out.write(HEADER+"\n"+line(name,r)+"\n");
            for(int i=0;i<duration;i++){
                double c=switch(name){
                    case "A"->15;
                    case "B"->55;
                    case "D"->i<180||i>=420?55:15;
                    case "E"->i%240<120?55:15;
                    default->i<180?55:15;
                };
                double load=name.equals("F")&&i>=60&&i<120?40:0;
                r.advance(1,c,load,access,ds);
                if(i%10==9||i+1==duration)out.write(line(name,r)+"\n");
                if(i==119)r=MemoryRig.restore(r.checkpoint());
            }
        }
        System.out.printf(Locale.ROOT,"%s %d %d %.3g %.3g %ds simulated %.4fs wall%n",name,n,m,factor,ds,duration,(System.nanoTime()-start)*1e-9);
    }
    public static void main(String[] a)throws Exception{
        Path dest=Path.of(a[0]);Files.createDirectories(dest);
        double g=MemoryRig.ACCESS;
        switch(a[1]){
            case "series"->{
                for(String label:List.of("A","B","C","D","E","F","XII","Drain","Fixed","Half","Twice")){
                    double k=switch(label){case "Half"->g/2;case "Twice"->2*g;case "Drain","Fixed"->g;default->0;};
                    trial(label,4,16,1,.25,k,!label.equals("XII"),!label.equals("Fixed"),720,dest);
                }
            }
            case "long"->{
                for(String label:List.of("Cold","Memory","Reversible","Outlet"))
                    trial(label.equals("Cold")?"A":label,4,16,1,.25,label.equals("Outlet")?g:0,!label.equals("Reversible"),true,3000,dest);
            }
            case "mesh"->{
                for(int n:new int[]{2,3,4,5,6,8})trial("n"+n,n,16,1,.25,g,true,true,300,dest);
            }
            case "time"->{
                for(int d:new int[]{1,2,4,8,16})trial("split"+d,4,16,1,1./d,g,true,true,300,dest);
                for(int d:new int[]{2,4,8})trial("time"+d,4,16,1./d,.25,g,true,true,300,dest);
            }
            case "tray"->{
                for(int m:new int[]{8,16,32,64})trial("tray"+m,4,m,1,.25,g,true,true,300,dest);
            }
            default->trial(a[1],Integer.parseInt(a[2]),16,1,.25,g,true,true,Integer.parseInt(a[3]),dest);
        }
    }
}
