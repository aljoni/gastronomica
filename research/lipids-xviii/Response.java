package org.gastronomica.research;

import static java.lang.Math.*;
import static org.gastronomica.research.LiftRun.*;
import static org.gastronomica.Bearing.*;

/** Matched-region convergence, targeted near-threshold refusal and height-dependent thermal pathways. */
public final class Response {
    static void sample(String name,String text,int n,int r,int sub){
        Plan p=parse(text.replace("24 48",n+" "+r).replace(" 20\n"," "+sub+"\n"));
        long start=System.nanoTime();
        Journal j;
        try{ j=run(p,null,0,p.last(),k->{}); }
        catch(IllegalArgumentException e){
            if(!name.equals("Unresolved")||!e.getMessage().startsWith("Unresolved lift"))throw e;
            System.err.println(name+" n="+n+" "+e.getMessage());
            return;
        }
        System.err.println(name+","+n+","+r+","+sub+","+(System.nanoTime()-start)*1e-9);
        State s=j.s(j.end());
        Rig a=p.rig();
        double heatErr=0,workErr=0,volErr=0,back=0,rise=0;
        int transitions=0;
        for(int i=0;i<=j.end();i++){
            State x=j.s(i);
            if(i>0&&x.gap()>a.stop()&&j.s(i-1).gap()==a.stop())transitions++;
            heatErr=max(heatErr,abs(x.residual(a)));
            workErr=max(workErr,abs(x.workError(a)));
            volErr=max(volErr,abs(x.volumeError(a)));
            back=max(back,j.field(i).back());
            rise=max(rise,x.gap()-a.stop());
        }
        System.out.println(name+","+n+","+r+","+sub+","+s.liftAt()+","+s.peakAt()+","+(s.top()-a.stop())*1e6+","+s.stopAt()+","+s.out()*1e9+","+
            j.s(60).lid()+","+j.s(60).heatJ()+","+j.s(60).pressure()+","+j.field(60).p()[0]+","+
            (j.s(1).at(n/8)+j.s(1).at(n/8-1))*.5+","+j.field(1).baseFlux()+","+j.s(60).remaining(a)*1e9+","+
            back*1e9+","+heatErr+","+workErr+","+volErr+","+transitions+","+rise*1e6);
    }
    public static void main(String[] args){
        System.out.println("case,layers,rings,sub,lift_s,peak_s,rise_um,stop_s,out_uL,lid3_C,heat3_J,source3_Pa,centreRing3_Pa,T_at_eighth_005_C,base005_Wm2,remain3_uL,peak_back_uLs,heat_error_J,work_error_J,volume_error_m3,observed_excursions,sampled_rise_um");
        String edge=PULSE.replace("8e-5","82e-6").replace(" 100 "," 95 ").replace("1.28e-7","1.024e-7").replace("0.095","0.0925");
        for(int a:new int[]{1,2,4}){
            int n=a*24,r=a*48,sub=a*20;
            sample("Heat",PULSE,n,r,sub);
            sample("Cool",PULSE.replace("480 0.1 0.095 60","480 0.1 0.095 36"),n,r,sub);
            sample("Clamp",PULSE.replace("FREE","STAGE"),n,r,sub);
            sample("Cycle",PULSE.replace("480","150 0.1 0.095 36 THERMAL FREE 0\n480"),n,r,sub);
            sample("Weak",PULSE.replace("0.095","0.091"),n,r,sub);
            sample("Unresolved",edge,n,r,sub);
            sample("NoBypass",edge.replace(" 0.15 "," 0 "),n,r,sub);
        }
        for(int n:new int[]{8,16,32,64,128,256})sample("Depth",PULSE,n,48,40);
        // Rigid external stage. Same film temperature at t=0. Closing consumes work.
        sample("Squeeze",PULSE.replace("8e-5 8e-5","8e-5 1.2e-4").replace("THERMAL FREE 0","CLOSED STAGE 0")
               .replace("60 0.1 0.095 60 CLOSED STAGE 0","60 0.1 0.095 60 CLOSED STAGE -1e-5"),48,96,40);
    }
}
