package org.gastronomica.research;

import org.gastronomica.*;
import java.nio.file.Path;
import java.util.Arrays;
import static java.lang.Math.*;

/** Instrument unchanged XIX operators at coupling boundaries. No feedback. */
public final class PackingSweep {
    private PackingSweep() {}
    static void run(String name, Path folder, int n,int hz) throws Exception {
        var journal=Hob.Record.open(folder.resolve(name+".pan"));
        var p=journal.p;
        var plan=new Hob.Plan(p.kind(),p.rings(),n,hz,p.initial(),p.sample(),p.ml(),p.a(),p.b(),p.c(),
                p.contact(),p.latent(),p.rate(),p.stages());
        var s=new Hob.State(plan);
        boolean original=n==p.n() && hz==p.steps();
        double dt=1./hz, local=-1, global=-1, positive=0, first=-1, peak=-1, matrix=0, maxJ=0;
        double tGlobal=0, minJ=10, maxPhase=0, fraction=0, wPeak=0, maxBalance=0;
        int worst=-1, total=0;
        try {
            for(int k=1;k<=plan.end()*hz;k++){
                var drive=plan.at(s.tick);
                var exchange=s.rig.floorStep(dt,s.patchMap.read(s.pan.base()),IslandRig.ACCESS*p.rate());
                s.pan.exchange(dt,drive.watts(),drive.ring(),22,s.patchMap.watts(exchange,dt));
                for(double t:s.pan.base())Hob.need(t>=10&&t<=55,"floor range");
                if(k%hz==0){
                    s.tick++;
                    s.audit();
                    if(original) Hob.need(Arrays.equals(s.bytes(),journal.states.get(s.tick)),"journal mismatch");
                }
                var b=s.rig.body();
                double[] v=b.volume(), w=b.withdrawal(), f=b.phase();
                double sum=0,excess=0, alone=0, time=k*dt;
                for(int i=0;i<v.length;i++){
                    double j=v[i]*v.length/8e-6;
                    double d=1-.2*w[i]-j;
                    minJ=min(minJ,j);
                    maxJ=max(maxJ,j);
                    if(d>local){local=d;peak=time;worst=i;fraction=f[i];wPeak=w[i];}
                    if(.8-j>1e-10&&first<0)first=time;
                    sum+=d;
                    excess+=max(0,d);
                    alone+=max(0,.8-j);
                    maxPhase=max(maxPhase,f[i]);
                }
                if(sum/v.length>global){global=sum/v.length;tGlobal=time;}
                positive=max(positive,8*excess/v.length);
                matrix=max(matrix,8*alone/v.length);
                maxBalance=max(maxBalance,abs(s.residual()));
                total++;
            }
        }catch(IllegalArgumentException ex){
            if(original)throw ex;
            System.err.println(name+" "+n+" "+hz+" stopped at "+total*dt+" s after "+ex);
            System.out.println(name+","+n+","+hz+",refused,"+total*dt);
            return;
        }
        System.out.println(name+","+n+","+hz+","+(original?"exact":"sweep")+","+total*dt+","+first+","+local+","+peak+
            ","+worst+","+fraction+","+wPeak+","+global+","+tGlobal+","+positive+","+matrix+","+minJ+","+maxJ+
            ","+maxPhase+","+s.filmMl()+","+s.height()*1000+","+s.rig.body().contact()*1e6+","+maxBalance);
    }
    public static void main(String[] args)throws Exception {
        System.out.println("trial,n,hz,status,end_s,first_matrix_s,max_cell_d,cell_peak_s,cell_id,f_at_peak,w_at_peak,max_global_d,global_peak_s,max_excess_ml,max_matrix_alone_excess_ml,min_J,max_J,max_f,end_film_ml,end_height_mm,end_contact_mm2,max_residual_J");
        for(String spec:Arrays.copyOfRange(args,1,args.length)){
            String[] x=spec.split("/");
            run(x[0],Path.of(args[0]),Integer.parseInt(x[1]),Integer.parseInt(x[2]));
        }
    }
}
