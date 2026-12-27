import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.*;
import static java.lang.StrictMath.*;

/** Prescribed operators and experimental hypotheses only. */
public final class SpatialStudy {
    static final String MAIN="closed opened repeat column column_door wet_contact permanent no_drag fixed_area "
            +"exposed exposed_door no_radial low_gas high_gas colder wetter cooler cool_tin softer stiffer weak_wall strong_wall "
            +"strong_matrix high_flow low_flow higher_diffusion plain_150 plain_200 plain_240 popover_240";
    static final double A=ExpansionStudy.CUP.areaM2();
    static AnnularBody body(String arm,double tinC) {
        return body(arm,tinC,arm.startsWith("column")?1:4,16);
    }
    static AnnularBody.Coupling coupling(String arm,int n) {
        boolean legacy=arm.startsWith("column");
        boolean kinematic=arm.equals("fixed_area");
        return new AnnularBody.Coupling(n,kinematic?0:500,10000,arm.equals("no_radial")?0:1,
                legacy||arm.equals("permanent")||arm.equals("wet_contact")?0:1.e-4,
                legacy||arm.equals("no_drag")?0:1,arm.startsWith("quadratic"),arm.startsWith("exposed"));
    }
    static SeparationStudy.Case recipe(String arm) {
        return SeparationStudy.settings(arm.equals("wet_contact")?"instant_rewet":(arm.equals("column_door")||arm.equals("quadratic_door")||arm.equals("exposed_door"))?"opened":arm);
    }
    static AnnularBody body(String arm,double tinC,int n,int m) {
        var c=recipe(arm);
        return new AnnularBody(SeparationStudy.prepare(c),ExpansionStudy.CUP,tinC,m,c.porosity(),c.law(),
                Transport.defaults(),MoistureMaterial.defaults(),c.mechanics(),coupling(arm,n));
    }
    static PrintWriter writer(Path dest,String file,String header) throws IOException {
        var w=new PrintWriter(Files.newBufferedWriter(dest.resolve(file+".csv"),StandardOpenOption.CREATE_NEW));
        w.print(header+"\n");
        return w;
    }
    static void row(PrintWriter w,Object... fields) { ExpansionStudy.row(w,fields); }
    static String INPUTS="arm,rings,cells,hz,bands,oven_C,initial_C,gas_fraction,area_m2,flour_kg,egg_kg,fluid,fluid_kg,tin_C,set_Pa,permeability_m2,diffusivity_m2_s,separation_Jm2,adhesion_Jm2,open_sinv,shear_Pa,viscosity_Pas,radial_scale,bridge_m,damping_s";
    static String TRACES="arm,s,air_C,tin_C,door,depth_m,axis_m,rim_m,mass_kg,liquid_kg,vapor_kg,air_kg,gas_m3,gap_m3,contact_m2,free_m2,peak_Pa,mean_C,support,broken,detached,max_move_m,interface_J,shape_J,radial_heat_J,radial_liquid_kg,radial_air_kg,radial_vapor_kg,heat_J,out_J,in_J,work_J,storage_J,residual_J,residual_kg,peak_dispersed,largest_gap_m,wall_load_Pa";
    static String FIELDS="arm,s,ring,cell,inner_m,outer_m,low_m,high_m,gap_low_m,gap_high_m,temp_C,moisture,pressure_Pa,stress_Pa,support,gelatinized,coagulated,broken,detached,contact_m2,free_m2,gas_m3,dry_kg,liquid_kg,air_kg,vapor_kg,conductivity_WmK,dispersed,elastic_J,enthalpy_J,fracture_J,protein_kg,stiffness_Pa";
    static void output(PrintWriter traces,PrintWriter fields,String arm,AnnularBody a,double temp,boolean door) {
        var readings=a.read();
        var geo=a.geometry();
        var h=a.history();
        var r=a.radiiM(); var area=a.areasM2();
        int t=(int)a.seconds(),n=area.length;
        double vol=0,move=0,contact=0,free=0,liquid=0,vap=0,air=0,gas=0,pressure=0,peak=0,widest=0;
        double mean=0,mass=0,gap=0,set=0,dry=0,cost=0;
        int broken=0,detached=0;
        double[] heights=new double[n];
        for(int i=0;i<n;i++) {
            var layers=readings.get(i).layers();
            cost+=h.get(i).interfaceJ(); broken+=h.get(i).brokenBands(); detached+=h.get(i).detachedBands();
            heights[i]=layers.getLast().highM();
            vol+=heights[i]*area[i];
            move=max(move,abs(r[i]-.032*i/n));
            for(int j=0;j<layers.size();j++) {
                var l=layers.get(j);
                var g=geo.get(i).get(j);
                double opening=g.gapHighM()-g.gapLowM(),m=l.waterKg()+l.dryKg();
                double dispersed=(l.gasM3()/area[i]-opening)/(l.highM()-l.lowM()-opening);
                liquid+=l.waterKg(); air+=l.airKg(); vap+=l.vaporKg(); gas+=l.gasM3();
                mean+=m*l.c(); mass+=m; set+=l.dryKg()*l.support(); dry+=l.dryKg();
                pressure=max(pressure,l.pressurePa());peak=max(peak,dispersed);widest=max(widest,opening);
                gap+=area[i]*opening; contact+=g.contactM2(); free+=g.freeM2();
                if(t%20==0) row(fields,arm,t,i,j,r[i],r[i+1],l.lowM(),l.highM(),g.gapLowM(),g.gapHighM(),
                        l.c(),l.waterKg()/m,l.pressurePa(),l.stressPa(),l.support(),l.gelatinized(),l.coagulated(),
                        g.broken()?1:0,g.detached()?1:0,g.contactM2(),g.freeM2(),l.gasM3(),l.dryKg(),l.waterKg(),
                        l.airKg(),l.vaporKg(),l.conductivityWMK(),dispersed,l.elasticJ(),l.enthalpyJ(),g.fractureJ(),l.proteinKg(),l.stiffnessPa());
            }
        }
        var f=a.traffic(); var b=a.totals();
        row(traces,arm,t,temp,readings.getFirst().tinC(),door?1:0,vol/A,heights[0],heights[n-1],
                b.storedKg(),liquid,vap,air,gas,gap,contact,free,pressure,mean/mass,set/dry,broken,detached,move,
                cost,a.shapeJ(),f.heatJ(),f.liquidKg(),f.airKg(),f.vaporKg(),b.heatJ(),b.outJ(),b.inJ(),b.atmosphereJ(),
                b.storageJ(),b.energyErrorJ(),b.massErrorKg(),peak,widest,a.wallLoadPa(),
                b.inAirKg(),b.inVaporKg(),b.outAirKg(),b.outVaporKg(),b.evaporatedKg(),b.condensedKg(),
                b.dissipationJ(),b.endpointDefectJ(),f.shapeLossJ(),f.maxCorrectionK());
    }
    static void trial(String arm,PrintWriter inputs,PrintWriter traces,PrintWriter fields) {
        var c=recipe(arm);
        var oven=ExpansionStudy.oven(c.oven());
        double tin=SeparationStudy.tin(c,oven);
        oven.place("cup",false);
        var a=body(arm,tin);
        var u=coupling(arm,a.areasM2().length);var f=c.mechanics();
        row(inputs,arm,u.rings(),16,4,f.bands(),c.oven(),c.temp(),c.porosity(),A,c.flour(),c.egg(),c.fluid(),
                c.liquid(),tin,c.law().settingPa(),f.permeabilityM2(),f.diffusivityM2s(),f.separationJm2(),f.adhesionJm2(),
                f.openPerS(),u.shearPa(),u.viscosityPas(),u.radialScale(),u.bridgeM(),u.dampingS(),f.instantRewet()?1:0,u.exposed()?1:0);
        for(int i=0;i<=6000;i++) {
            boolean door=c.pulse() && i>=1920 && i<2000;
            oven.door(door);
            var boundary=ExpansionStudy.ambient(oven.read(),i>=4800);
            if(i%1200==0) {
                var x=AnnularBody.restore(a.save());
                if(!x.read().equals(a.read()) || !x.geometry().equals(a.geometry()) || !x.totals().equals(a.totals()))
                    throw new IllegalStateException("Restore mismatch");
                a=x;
            }
            if(i%20==0) output(traces,fields,arm,a,boundary.air().airC(),door);
            if(i==6000) break;
            try { a.step(.25,boundary); }
            catch(RuntimeException e) { throw new IllegalStateException(arm+" at "+i*.25,e); }
            if(i<4800) oven.advance(2);
        }
        System.out.println("Recorded "+arm);
    }
    public static void main(String[] args) throws IOException {
        var dest=Path.of(args[0]); Files.createDirectories(dest);
        try(var w=writer(dest,"inputs",INPUTS+",instant_rewet,exposed");
            var t=writer(dest,"traces",TRACES+",in_air_kg,in_vapor_kg,out_air_kg,out_vapor_kg,evap_kg,condensed_kg,dissipation_J,defect_J,shape_loss_J,max_correction_K");
            var f=writer(dest,"fields",FIELDS)) {
            for(String name:MAIN.split(" ")) trial(name,w,t,f);
            if(w.checkError()||t.checkError()||f.checkError()) throw new IOException("Recording failure");
        }
    }
}
