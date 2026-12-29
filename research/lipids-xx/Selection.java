package org.gastronomica.research;

import org.gastronomica.PhaseCell;
import java.util.ArrayList;
import static java.lang.Math.abs;

/** Aliasing test. Hold temperature and total draw fixed. Change only donor identity. */
public final class Selection {
    private Selection(){}
    public static void main(String[] args) {
        System.out.println("policy,bands,T_C,remaining_g,draw_g,draw_J,liquid_g,heat_rejected_from_25_J,volume_ml");
        for(int n:new int[]{4,40,400})for(String policy:new String[]{"low","mixed","high"}){
            var b=new ArrayList<PhaseCell.Band>();
            double[] take=new double[n+1];
            b.add(new PhaseCell.Band("matrix",1000,0,null,.00576,0));
            for(int j=0;j<n;j++){
                double m=.00144/n;
                boolean wet=j<n/2;
                b.add(new PhaseCell.Band("band"+j,1000,75000,20+10*(j+.5)/n,wet?0:m,wet?m:0));
                if(wet)take[j+1]=policy.equals("mixed")?m/2:(policy.equals("low")==(j<n/4)?m:0);
            }
            var start=new PhaseCell(15,45,25,b);
            var draw=start.remove(take);
            var kept=draw.next();
            Study.require(abs(start.energyJ()-kept.energyJ()-draw.packet().energyJ())<1e-9,"Transfer");
            Study.require(abs(kept.massKg()-.00684)<1e-12 && abs(kept.liquidKg()-.00036)<1e-12,"Initial identity");
            for(double temp:new double[]{25,22.5,20,15}){
                var exchange=kept.hold(temp,1,PhaseCell.Path.REVERSIBLE,new PhaseCell.Rates(0,0,0));
                var cell=exchange.next();
                double expected=temp==25?.00036:temp!=22.5?0:switch(policy){
                    case "low" -> 0;
                    case "mixed" -> .00018;
                    default -> .00036;
                };
                double rejected=.00684*1000*(25-temp)+75000*(.00036-expected);
                Study.require(abs(cell.liquidKg()-expected)<1e-12 && abs(rejected+exchange.heatJ())<1e-8,"Heat");
                System.out.println(policy+","+n+","+temp+","+cell.massKg()*1000+","+draw.packet().massKg()*1000+
                    ","+draw.packet().energyJ()+","+cell.liquidKg()*1000+","+-exchange.heatJ()+","+
                    1e6*((cell.massKg()-cell.liquidKg())/900+cell.liquidKg()/810));
            }
        }
    }
}
