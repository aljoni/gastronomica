import java.nio.file.*;
import java.io.*;
import java.util.*;
import org.gastronomica.*;
import org.gastronomica.CellularSlab.*;
import static java.lang.StrictMath.*;

/** Protocol only. Boundary schedules and experimental comparisons are outside Core. */
public final class SeparationStudy {
    static final Vessel CUP=ExpansionStudy.CUP;
    static final double AREA=CUP.areaM2();
    static final String ARMS="closed opened repeat low_gas high_gas wetter colder cooler cool_tin stiffer softer "
            +"weak_wall strong_wall weak_matrix strong_matrix no_separation locked_wall edge_sealed "
            +"plane_only high_flow low_flow higher_diffusion two_zones eight_zones "
            +"fine_time fine_space coarse_time coarse_space plain_150 plain_200 plain_240 popover_240";
    record Case(String arm,int hz,int n,int oven,boolean pulse,double flour,double egg,String fluid,
                double liquid,double temp,double porosity,Network law,Cavities.Law mechanics) {}
    static Case settings(String name) {
        var s=ExpansionStudy.settings(name);
        var k=s.law();
        var network=new Network(k.nativePa(),k.settingPa(),k.liquidPas(),k.slopePerK(),k.setPas(),0,0);
        double perm=switch(name){case "high_flow"->1e-13; case "low_flow"->1e-18;
            case "free_diffusion"->1e-13; default->1e-16;};
        double diff=switch(name){case "higher_diffusion"->1e-6; case "free_diffusion"->2.5e-5; default->1e-8;};
        double wall=switch(name){case "weak_wall"->.005; case "strong_wall"->.5; case "locked_wall"->1e6; default->.05;};
        double split=switch(name){case "weak_matrix"->.092; case "strong_matrix"->2.5; case "no_separation"->1e6; default->.25;};
        int zones=switch(name){case "two_zones"->2; case "eight_zones"->8; default->4;};
        var law=new Cavities.Law(perm,diff,split,wall,name.equals("edge_sealed")?0:50,zones,
                name.equals("plane_only"),name.equals("fixed_channels"),name.equals("instant_rewet"));
        return new Case(name,s.hz(),s.n(),s.oven(),s.pulse(),s.flour(),s.egg(),s.fluid(),s.liquid(),s.temp(),s.porosity(),network,law);
    }
    static double tin(Case c,KitchenOven oven) {
        return c.arm.equals("cool_tin")?20:oven.holder("cup").tinC();
    }
    static Mixture prepare(Case c) { return ExpansionStudy.prepare(ExpansionStudy.settings(c.arm)); }
    static void row(PrintWriter w,Object... data) { ExpansionStudy.row(w,data); }
    private static PrintWriter csv(Path dest,String name,String fields) throws IOException {
        var out=new PrintWriter(Files.newBufferedWriter(dest.resolve(name+".csv"),StandardOpenOption.CREATE_NEW));
        row(out,fields);
        return out;
    }
    static void output(Case c,CellularSlab slab,Forcing f,boolean door,PrintWriter traces,PrintWriter fields) {
        var r=slab.read();
        var layers=r.layers();
        var geometry=slab.geometry();
        var history=slab.history();
        double gap=0,contact=0,free=0,voids=0,largest=0;
        double depth=layers.getLast().highM();
        int t=(int)r.seconds();
        double gas=0, pv=0,peak=0,mean=0,liq=0,vap=0,air=0,gel=0,agg=0,hold=0,starch=0,protein=0,mass=0;
        int index=0;
        for(var l:layers) {
            var d=geometry.get(index);
            double width=d.gapHighM()-d.gapLowM();
            gap+=width*AREA; contact+=d.contactM2(); free+=d.freeM2();
            voids=max(voids,d.voidFraction()); largest=max(largest,width);
            double w=l.waterKg(),m=l.dryKg()+w;
            if(t%20==0) row(fields,c.arm,t,index,l.lowM(),l.highM(),l.c(),w,l.vaporKg(),l.airKg(),
                    l.gasM3(),l.pressurePa(),l.activity(),w/m,l.gelatinized(),l.coagulated(),l.support(),
                    l.stiffnessPa(),l.viscosityPas(),l.dryKg(),l.denatured(),l.stressPa(),l.elasticJ(),
                    l.conductivityWMK(),l.enthalpyJ(),l.proteinKg(),l.starchKg(),
                    d.gapLowM(),d.gapHighM(),d.broken()?1:0,d.detached()?1:0,d.contactM2(),
                    d.freeM2(),d.voidFraction(),d.fractureJ());
            index++;
            mass+=m;
            gas+=l.gasM3(); pv+=l.pressurePa()*l.gasM3(); peak=max(peak,l.pressurePa());
            mean+=l.c()*m; liq+=w; vap+=l.vaporKg(); air+=l.airKg();
            gel+=l.gelatinized()*l.starchKg(); agg+=l.coagulated()*l.proteinKg(); hold+=l.support();
            starch+=l.starchKg(); protein+=l.proteinKg();
        }
        var b=r.balance();
        row(traces,c.arm,t,f.air().airC(),r.tinC(),f.air().radiantC(),door?1:0,depth,depth*AREA,
                gas,mean/mass,ExpansionStudy.mid(layers,depth),layers.getLast().c(),b.storedKg(),liq,vap,air,pv/gas,peak,
                gel/starch,agg/protein,hold/c.n,b.outAirKg(),b.outVaporKg(),b.inAirKg(),b.inVaporKg(),
                b.evaporatedKg(),b.condensedKg(),b.heatJ(),b.outJ(),b.inJ(),b.atmosphereJ(),b.springJ(),
                b.dissipationJ(),b.storageJ(),b.energyErrorJ(),b.massErrorKg(),b.surfaceOutKg(),b.surfaceInKg(),
                b.tinToFoodJ(),b.freeHeatJ(),f.rackC(),f.air().vaporPa(),b.endpointDefectJ(),gap,contact,free,
                history.brokenBands(),history.detachedBands(),history.interfaceJ(),history.throughAirKg(),
                history.throughVaporKg(),voids,largest);
    }
    static void trial(Case c,PrintWriter setups,PrintWriter traces,PrintWriter fields) {
        var src=prepare(c);
        var initial=src.observe();
        var oven=ExpansionStudy.oven(c.oven);
        double tin=tin(c,oven);
        oven.place("cup",false);
        var body=new CellularSlab(src,CUP,tin,c.n,c.porosity,c.law,Transport.defaults(),MoistureMaterial.defaults(),c.mechanics);
        var law=c.law; var m=c.mechanics;
        row(setups,c.arm,c.hz,c.n,c.oven,c.pulse?1:0,c.flour,c.egg,c.fluid,c.liquid,c.temp,c.porosity,
                law.nativePa(),law.settingPa(),law.liquidPas(),law.slopePerK(),law.setPas(),law.reliefPerS(),
                law.exchangePerS(),initial.massKg(),initial.kg(Component.WATER),BatterColumn.condensedM3(initial),
                initial.volumeM3(),initial.unfrozenEnthalpyJ(),tin,AREA,m.permeabilityM2(),m.diffusivityM2s(),
                m.separationJm2(),m.adhesionJm2(),m.openPerS(),m.bands(),m.planeVentOnly()?1:0,m.fixedChannels()?1:0,m.instantRewet()?1:0);
        for(int i=0;i<=1500*c.hz;i++) {
            boolean door=c.pulse && i>=480*c.hz && i<500*c.hz;
            oven.door(door);
            var f=ExpansionStudy.ambient(oven.read(),i>=1200*c.hz);
            if(i%(100*c.hz)==0) {
                byte[] wire=body.save();
                var restored=CellularSlab.restore(wire);
                if(!body.read().equals(restored.read()) || !body.geometry().equals(restored.geometry()) ||
                        !body.history().equals(restored.history()) || !Arrays.equals(wire,restored.save()))
                    throw new IllegalStateException("Inexact material restart");
                body=restored;
            }
            if(i%(5*c.hz)==0) output(c,body,f,door,traces,fields);
            if(i==1500*c.hz) break;
            if(i==480*c.hz) body=body.branch();
            try {
                body.step(1./c.hz,f);
                if(i<1200*c.hz) oven.advance(8/c.hz);
            } catch(RuntimeException ex) {
                throw new IllegalStateException(c.arm+" step "+i+" at "+(double)i/c.hz+" s",ex);
            }
        }
        System.out.println("Recorded "+c.arm);
    }
    public static void main(String[] args) throws IOException {
        var dest=Path.of(args[0]);Files.createDirectories(dest);
        try(var setups=csv(dest,"inputs","arm,hz,cells,oven_C,pulse,flour_kg,egg_kg,fluid,fluid_kg,initial_C,gas_fraction,native_Pa,set_Pa,liquid_Pas,slope_Kinv,set_Pas,relief_sinv,exchange_sinv,batch_kg,initial_water_kg,condensed_m3,catalogue_m3,initial_H_J,tin_C,area_m2,permeability_m2,diffusivity_m2_s,separation_Jm2,adhesion_Jm2,open_sinv,bands,plane_only,fixed_channels,instant_rewet");
            var traces=csv(dest,"traces","arm,s,air_C,tin_C,wall_C,door,depth_m,total_m3,gas_m3,mean_C,centre_C,top_C,mass_kg,liquid_kg,vapor_kg,air_kg,pressure_Pa,peak_Pa,gelatinized,coagulated,support,vent_air_kg,vent_vapor_kg,in_air_kg,in_vapor_kg,evap_kg,condensed_kg,heat_J,out_J,in_J,work_J,spring_J,dissipation_J,storage_J,residual_J,residual_kg,surface_out_kg,surface_in_kg,tin_to_food_J,free_heat_J,rack_C,vapor_Pa,endpoint_defect_J,gap_m3,contact_m2,free_m2,broken_bands,detached_bands,interface_J,through_air_kg,through_vapor_kg,peak_void,largest_gap_m");
            var fields=csv(dest,"fields","arm,s,cell,low_m,high_m,temp_C,liquid_kg,vapor_kg,air_kg,gas_m3,pressure_Pa,activity,moisture,gelatinized,coagulated,support,stiffness_Pa,viscosity_Pas,dry_kg,denatured,stress_Pa,elastic_J,conductivity_WmK,enthalpy_J,protein_kg,starch_kg,gap_low_m,gap_high_m,broken,detached,contact_m2,free_m2,void,fracture_J")) {
            for(String name:ARMS.split(" ")) trial(settings(name),setups,traces,fields);
            if(setups.checkError()||traces.checkError()||fields.checkError()) throw new IOException("Evidence write failure");
        }
    }
}
