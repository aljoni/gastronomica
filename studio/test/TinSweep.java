package org.gastronomica.studio;

import org.gastronomica.*;
import java.util.Locale;
import static java.lang.Math.*;

/** Diagnostic only. Refine time and space separately at fixed physical age. */
public final class TinSweep {
    private static double height(CellularSlab.Reading r){return r.layers().getLast().highM()*1e3;}
    private static double delta(CellularSlab.Reading r, CellularSlab.Reading s){
        if(s==null)return Double.NaN;
        double length=0, integral=0;
        for(var a:r.layers())for(var b:s.layers()){
            double overlap=max(0,min(a.highM(),b.highM())-max(a.lowM(),b.lowM()));
            integral+=overlap*abs(a.c()-b.c());length+=overlap;
        }
        if(abs(1e3*length-min(height(r),height(s)))>1e-9)throw new AssertionError("Overlap");
        return integral/length;
    }
    private static CellularSlab.Reading trial(int eggs,int cells,int hz){
        var mix=new Mixture();
        if(eggs==0)mix.add(Ingredients.builtIn().get("flour"),.01,30);
        mix.add(Ingredients.builtIn().get("water"),eggs==0?.02:.015,30);
        if(eggs>0)mix.add(Ingredients.builtIn().get("egg"),.015,30);
        double r=.032;
        var vessel=new CellularSlab.Vessel(PI*r*r,2*PI*r,.03,21,100,25,.008,.85);
        var slab=new CellularSlab(mix,vessel,30,cells,.035,new CellularSlab.Network(20,15000,5,.016,1500,50,.01),
                Transport.defaults(),MoistureMaterial.defaults());
        var forcing=SpatialTin.climate(200).boundary();
        for(int i=0;i<hz*840;i++)slab.step(1.0/hz,forcing);
        var result=slab.read();
        if(!(abs(result.balance().massErrorKg())<1e-10 && abs(result.balance().energyErrorJ())<1e-5))
            throw new AssertionError("Balance failed");
        return result;
    }
    public static void main(String[] args){
        System.out.println("egg_g,cells,hz,mm,stored_g,base_C,top_C,base_liquid_fraction,base_height_mm,base_pore_fraction,spatial_delta_K,temporal_delta_K,mass_residual_kg,energy_residual_J,status");
        for(int eggs:new int[]{0,15}){
            var across=new CellularSlab.Reading[4];
            for(int cells:new int[]{12,18,24,36,48,72}){
                CellularSlab.Reading prev=null;
                for(int j=0;j<4;j++){
                    int hz=4<<j;
                    try {
                        var r=trial(eggs,cells,hz);
                        System.out.printf(Locale.ROOT,"%d,%d,%d,%.6f,%.6f,%.5f,%.5f,%.7f,%.6f,%.6f,%.6f,%.6f,%.4g,%.4g,complete%n",eggs,cells,hz,height(r),r.balance().storedKg()*1e3,r.layers().getFirst().c(),r.layers().getLast().c(),
                                r.layers().getFirst().waterKg()/(r.layers().getFirst().waterKg()+r.layers().getFirst().dryKg()),
                                r.layers().getFirst().highM()*1000,r.layers().getFirst().gasM3()/(PI*.032*.032*r.layers().getFirst().highM()),delta(r,across[j]),delta(r,prev),r.balance().massErrorKg(),r.balance().energyErrorJ());
                        across[j]=prev=r;
                    }catch(RuntimeException error){
                        System.out.printf("%d,%d,%d,,,,,,,,,,,,%s%n",eggs,cells,hz,error.toString().replace(',',' '));
                        across[j]=prev=null;
                    }
                }
            }
        }
    }
}
