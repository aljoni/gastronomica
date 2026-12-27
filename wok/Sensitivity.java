package org.gastronomica;

import static java.lang.StrictMath.*;
import java.util.List;

/** Matched refinement and full-rate coating stability checks. No renderer inputs. */
public final class Sensitivity {
    private Sensitivity(){}
    public static void main(String[] args){
        System.out.println("run,thermalHz,foodC,onS,lostG,turns,denatured,airS,contactJ,lastMaxDepthStepMm,peakMassErrorG,peakThermalErrorJ");
        for(int steps:List.of(1,2)){
            // The coating recurrence uses pitch and initial charge only.
            // Independently sample every step, including the intermediate
            // 120 Hz state missing from the 60 Hz film output.
            var s=new HeatedShell(.18,.095,.0015,12,24,true,22);
            int hz=steps*60;
            s.coat(.012);
            double[] last=new double[s.n];
            double error=0;
            for(int i=86*hz;i<270*hz;i++){
                if(i>=269*hz)System.arraycopy(s.depth,0,last,0,s.n);
                double t=i>=96*hz?((i-96*hz)%(6*hz)+1)/(double)hz:0;
                s.step(1./hz,0,t<=1?BowlMotion.toss(t).pitch():0);
                if(i>=269*hz)for(int k=0;k<s.n;k++)error=max(error,abs(s.depth[k]-last[k])*1000);
            }
            if(!(error<.01))throw new IllegalStateException("Late pool oscillation");
            for(String name:List.of("still","stir","only","toss")){
                var e=new WokExperiment(true,true,22,12,24,6,steps,.25);
                double mass=0,heat=0;
                for(int i=0;i<270*60;i++){
                    if(i==86*60)e.addOil(12);
                    if(i==90*60)e.insert();
                    e.advance(i<86*60?1650:950,Trial.action(name,i));
                    var f=e.snapshot().stats();
                    mass=max(mass,abs(f.get("residualG")));
                    heat=max(heat,abs(f.get("residualJ")));
                }
                var row=new StringBuilder(name).append(",").append(hz);
                var f=e.snapshot().stats();
                for(String k:List.of("foodC","onS","lostG","turns","denatured","airS","contactJ"))row.append(",").append(f.get(k));
                boolean rocked=name.equals("toss")||name.equals("only");
                if(rocked)for(int k=0;k<s.n;k++)if(abs(s.depth[k]-e.shell.depth[k])>1e-8)
                    throw new IllegalStateException("Inconsistent independent oil solution");
                System.out.println(row.append(",").append(rocked?Double.toString(error):"").append(",").append(mass).append(",").append(heat));
            }
        }
    }
}
