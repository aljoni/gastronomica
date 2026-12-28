import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.MistChamber;
import org.gastronomica.FilmChamber.Guides;
import org.gastronomica.FilmChamber.Film;
import static java.lang.StrictMath.*;
import static org.gastronomica.MistChamber.*;
import static org.gastronomica.WetChamber.ATM;
import static org.gastronomica.WetChamber.ZERO;
import static org.gastronomica.WetChamber.saturationPa;

/** One independent pocket. The thermal and structural clocks of the parent are left untouched. */
public final class MistStudy implements AutoCloseable {
    static final double G=9.80665;
    static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void row(PrintWriter f,Object... fields){ConnectedStudy.row(f,fields);}
    private final List<PrintWriter> files=new ArrayList<>();
    private final PrintWriter trace,summary,events,limits;
    private final Path dest;
    private PrintWriter create(String name,String header)throws IOException{
        var f=ConnectedStudy.writer(dest,name,header);files.add(f);return f;
    }
    MistStudy(Path path)throws IOException{
        dest=path;
        trace=create("trace",ChamberStudy.FIELDS+",interface_C,active_m2,interface_J,liquid_J,backing_heat_J,"
                +"phase_J,latent_J,surface_ratio,lower_fixture_N,upper_fixture_N,thrust_N,base_lift_m,gap_gain_m,"
                +"lid_rise_m,port_rate_m3s,lower_fixture_Ns,upper_fixture_Ns,internal_Ns,"
                +"mist_kg,mist_out_kg,mist_condensed_kg,mist_evaporated_kg,mist_latent_J,mist_J,mist_active_m2,"
                +"mist_out_J,mist_phase_J");
        summary=create("summary","case,dt_s,steps,support,initial_interface_C,surface_JK,wall_JK,gas_WK,backing_WK,"
                +"active_m2,condense_ms,evaporate_ms,lower_kg,upper_kg,area_m2,port_width_m,permeability_m2,"
                +"limit1_N,limit2_N,first_ms,second_ms,min_gauge_Pa,max_gauge_Pa,max_base_m,peak_tension_m,"
                +"base_m,gap_m,gauge_Pa,liquid_kg,condensed_kg,evaporated_kg,kinetic_J,gauge_work_J,heat_J,"
                +"implicit_J,peak_step_Pa,peak_split_Pa,max_error_J,max_water_kg,max_air_kg,max_error_Ns,max_trials,"
                +"base_lift_m,gap_gain_m,lid_rise_m,initial_gap_m,initial_base_m,interface_C,gas_C,wall_C,"
                +"peak_delta_K,backing_heat_J,latent_J,floor_Ns,lower_fixture_Ns,upper_fixture_Ns,max_node_J,"
                +"gauge_1ms_Pa,peak_surface_ratio,peak_gas_ratio,mist_kg,mist_out_kg,mist_condensed_kg,mist_evaporated_kg,"
                +"mist_latent_J,mist_active_m2,mist_speed_ms,mist_carry,mist_out_J,liquid_1ms_kg,mist_1ms_kg,"
                +"peak_mist_kg,peak_film_kg");
        events=create("failures","case,dt_s,step,ms,tie,prior_N,demand_N,limit_N,fracture_J");
        limits=create("limits","case,dt_s,completed_steps,reason");
    }
    @Override public void close()throws IOException{
        for(var f:files){f.close();if(f.checkError())throw new IOException("Output truncated");}
    }

    static final List<String> ARMS=List.of(
            "probe_frozen","probe_surface","probe_mist","probe_both","probe_fast","probe_slow",
            "probe_cool","probe_hot","probe_patch","probe_rates","probe_equal",
            "nominal","both","retained","slow","fast","bare_mist","sealed","open","partial","held",
            "strong","clearance","small_wall","thin","thick","porous","conducting",
            "cold_surface","cold_both","cold_mist","cold_half","cold_thick","cold_retained",
            "cycle_surface","cycle_both","cycle_mist");
    static boolean cycle(String name){return name.startsWith("cycle");}
    static double period(String name){return cycle(name)?1.2:.01;}
    static double power(String name,int i,int n){return cycle(name)?(i<n*5/12?-350:350):0;}
    static MistChamber spec(String name){
        String parent=switch(name){
            case "probe_cool"->"probe_isolated_cool";
            case "probe_hot"->"probe_isolated_hot";
            case "open"->"fast";
            case "held"->"base_held";
            case "thin"->"thin_skin";
            case "thick"->"thick_skin";
            case "cold_thick"->"wet_thick";
            case "conducting"->"high_gas_heat";
            case "clearance","sealed","strong","small_wall","porous","partial"->name;
            default->name.startsWith("probe")||name.startsWith("split_")?"probe_insulated":
                    cycle(name)?"cold_hot":name.startsWith("cold_")?"cold_face":
                    name.startsWith("threshold_")?name:"nominal";
        };
        var original=FilmStudy.spec(parent);
        var f=original.film();
        double area=f.activeM2();
        double film=area,mist=area,speed=1,carry=1;
        switch(name){
            case "nominal","probe_surface","cold_surface","cycle_surface"->mist=0;
            case "probe_mist","cold_mist","cycle_mist","bare_mist"->film=0;
            case "probe_frozen"->{film=0;mist=0;}
            case "probe_patch"->mist*=.125;
            case "probe_rates"->speed=.125;
            case "probe_fast","fast"->speed=8;
            case "probe_slow","slow"->speed=.01;
            case "probe_equal","cold_half"->{film*=.5;mist*=.5;}
            case "retained","cold_retained"->carry=0;
            default->{
                if(name.startsWith("split_")){
                    mist*=Integer.parseInt(name.substring(6))*.01;
                    film=area-mist;
                }else if(!ARMS.contains(name)&&!name.startsWith("threshold_"))
                    throw new IllegalArgumentException("Unknown arm");
            }
        }
        return new MistChamber(original.body(),new Film(f.surfaceJK(),f.wallJK(),f.gasWK(),f.backingWK(),
                film,f.condenseMs(),f.evaporateMs()),original.state(),original.interfaceK(),
                new Suspension(mist,speed,carry),0);
    }

    static final class Run {
        final MistChamber start;
        final Guides d;
        final double dt;
        MistChamber x;
        Step z;
        double drift,outHeat,cloudCond,cloudEvap,cloudLatent,cloudPhase,filmPeak,mistPeak,film1,mist1;
        double heat,back,phase,latent,work,in,out,vout,cond,evap,err,split,external,enthalpy,ambient,damping,
                fracture,impact,floor,lower,upper,internal,momentum,maxAir,maxWater,maxNs,maxJ,maxStep,maxSplit,
                maxNode,maxBase,stretch,low,high,diff,pm=Double.NaN,gasRatio,faceRatio;
        int trials,i;
        double[] when={-1,-1};
        Run(MistChamber initial,double dt){
            start=x=initial;d=x.body();this.dt=dt;
            low=high=x.pressurePa()-ATM;extrema();
        }
        void extrema(){
            var b=x.state();
            filmPeak=max(filmPeak,b.liquidKg());
            mistPeak=max(mistPeak,x.mistKg());
            diff=max(diff,abs(b.fluidK()-x.interfaceK()));
            maxBase=max(maxBase,b.baseM());stretch=max(stretch,b.gapM()-d.restM());
            high=max(high,x.pressurePa()-ATM);low=min(low,x.pressurePa()-ATM);
            gasRatio=max(gasRatio,x.vaporPa()/saturationPa(b.fluidK()));
            faceRatio=max(faceRatio,x.vaporPa()/saturationPa(x.interfaceK()));
        }
        void advance(double power){
            var a=x.state();
            z=x.step(dt,power);i++;
            var y=z.next();var b=y.state();
            for(int j=0;j<2;j++)if(((b.broken()^a.broken())&(1<<j))!=0)when[j]=1000*dt*i;
            drift+=z.mistOutKg();outHeat+=z.mistOutJ();
            cloudCond+=max(0,-z.mistPhaseKg());cloudEvap+=max(0,z.mistPhaseKg());
            cloudLatent+=z.mistLatentJ();
            cloudPhase+=z.mistLatentJ()+z.mistPhaseKg()*4180*(b.fluidK()-ZERO);
            cond+=max(0,-z.phaseKg());evap+=max(0,z.phaseKg());
            heat+=z.heatJ();back+=z.backingHeatJ();phase+=z.phaseJ();latent+=z.latentJ();work+=z.gaugeWorkJ();
            in+=z.airInKg();out+=z.airOutKg();vout+=z.vaporOutKg();external+=dt*power;enthalpy+=z.enthalpyJ();
            ambient+=z.ambientJ();damping+=z.implicitJ();fracture+=z.fractureJ();impact+=z.impactJ();
            floor+=dt*z.floorN();lower+=dt*z.lowerFixtureN();upper+=dt*z.upperFixtureN();
            internal+=dt*((z.appliedPa()-ATM)*d.areaM2()+z.contactN()-z.tieN());
            err=y.energyJ()-start.energyJ()-external-enthalpy+ambient+damping+fracture+impact;
            split=abs(y.pressurePa()-z.appliedPa());
            momentum=y.momentumNs()-start.momentumNs()+(d.lowerKg()+d.upperKg())*G*dt*i-floor-lower-upper;
            maxAir=max(maxAir,abs(b.airKg()+out-in-start.state().airKg()));
            maxWater=max(maxWater,abs(b.vaporKg()+b.liquidKg()+vout+y.mistKg()+drift-start.mistKg()-start.state().vaporKg()-start.state().liquidKg()));
            maxNs=max(maxNs,abs(momentum));maxJ=max(maxJ,abs(err));
            maxNs=max(maxNs,abs(d.lowerKg()*(b.lowerMs()-start.state().lowerMs()+dt*i*G)-floor-lower+internal));
            maxNs=max(maxNs,abs(d.upperKg()*(b.upperMs()-start.state().upperMs()+dt*i*G)-upper-internal));
            maxNode=max(maxNode,abs(y.gasJ()+y.mistJ()-start.gasJ()-start.mistJ()-enthalpy+work+ambient-heat-phase));
            maxNode=max(maxNode,abs(y.interfaceJ()+y.liquidJ()-start.interfaceJ()-start.liquidJ()+heat+phase-back));
            maxNode=max(maxNode,abs(y.wallJ()-start.wallJ()-external+back));
            maxStep=max(maxStep,abs(y.pressurePa()-x.pressurePa()));maxSplit=max(maxSplit,split);
            if(abs(dt*i-.001)<1e-10){pm=y.pressurePa()-ATM;film1=b.liquidKg();mist1=y.mistKg();}
            trials=max(trials,z.pressureTrials());
            require(maxJ<1e-7&&maxNode<1e-7&&maxAir<1e-15&&maxWater<1e-15&&maxNs<1e-10&&maxSplit<1e-7,
                    "Unbalanced step "+i);
            x=y;extrema();
        }
        void write(String name,PrintWriter f){
            var t=x.state();
            double dh=t.gapM()-start.state().gapM(),db=t.baseM()-start.state().baseM();
            row(f,name,dt*1000*i,x.pressurePa(),x.pressurePa()-ATM,t.fluidK()-ZERO,t.wallK()-ZERO,t.airKg(),
                    t.vaporKg(),t.liquidKg(),x.volumeM3(),t.baseM(),t.gapM(),d.areaM2(),z==null?0:z.portM2(),
                    Integer.bitCount(t.broken()),heat,work,in,out,vout,cond,evap,err,split,z==null?0:z.floorN(),
                    z==null?0:z.contactN(),z==null?0:z.tieN(),t.lowerMs(),t.upperMs(),
                    x.vaporPa()/saturationPa(t.fluidK()),x.kineticJ(),external,enthalpy,ambient,damping,fracture,
                    impact,x.elasticJ(),x.gasJ(),x.wallJ(),x.gravityJ(),momentum,floor,lower+upper,t.broken(),
                    x.interfaceK()-ZERO,x.film().activeM2(),x.interfaceJ(),x.liquidJ(),back,phase,latent,
                    x.vaporPa()/saturationPa(x.interfaceK()),z==null?0:z.lowerFixtureN(),z==null?0:z.upperFixtureN(),
                    d.areaM2()*((z==null?x.pressurePa():z.appliedPa())-ATM),db,dh,db+dh,z==null?0:z.portRateM3s(),
                    lower,upper,internal,x.mistKg(),drift,cloudCond,cloudEvap,cloudLatent,x.mistJ(),
                    x.suspension().areaM2(),outHeat,cloudPhase);
        }
        void finish(String name,PrintWriter out){
            var f=x.film();var t=x.state();
            double dh=t.gapM()-start.state().gapM(),db=t.baseM()-start.state().baseM();
            row(out,name,dt,i,d.support(),start.interfaceK()-ZERO,f.surfaceJK(),f.wallJK(),f.gasWK(),f.backingWK(),
                    f.activeM2(),f.condenseMs(),f.evaporateMs(),d.lowerKg(),d.upperKg(),d.areaM2(),d.port().widthM(),
                    d.port().permeabilityM2(),d.first().limitN(),d.second().limitN(),when[0],when[1],low,high,
                    maxBase,stretch,t.baseM(),t.gapM(),x.pressurePa()-ATM,t.liquidKg(),cond,evap,x.kineticJ(),work,
                    heat,damping,maxStep,maxSplit,maxJ,maxWater,maxAir,maxNs,trials,db,dh,db+dh,start.state().gapM(),
                    start.state().baseM(),x.interfaceK()-ZERO,t.fluidK()-ZERO,t.wallK()-ZERO,diff,back,latent,floor,
                    lower,upper,maxNode,pm,faceRatio,gasRatio,x.mistKg(),drift,cloudCond,cloudEvap,cloudLatent,
                    x.suspension().areaM2(),x.suspension().speedMs(),x.suspension().carry(),outHeat,film1,mist1,
                    mistPeak,filmPeak);
        }
    }
    void simulate(String name,int n,boolean detail){
        var r=new Run(spec(name),period(name)/n);
        if(detail)r.write(name,trace);
        for(int i=0;i<n;i++){
            var before=r.x.state();
            try{r.advance(power(name,i,n));}
            catch(IllegalStateException ex){
                row(limits,name,r.dt,r.i,ex.getMessage());System.out.println(name+" "+r.i+" "+ex);return;
            }
            var after=r.x.state();
            for(int j=0;j<2;j++)if(((after.broken()^before.broken())&(1<<j))!=0){
                var tie=j==0?r.d.first():r.d.second();
                double prior=before.gapM()-r.d.restM(),slip=after.gapM()-r.d.restM();
                row(events,name,r.dt,r.i,1000*r.i*r.dt,j,tie.stiffnessNm()*prior,tie.stiffnessNm()*slip,
                        tie.limitN(),.5*tie.stiffnessNm()*slip*slip);
            }
            if(detail&&r.i%(n/200)==0)r.write(name,trace);
            if(i==n/2)require(r.x.equals(MistChamber.restore(r.x.save())),"Checkpoint");
        }
        r.finish(name,summary);
    }
    public static void main(String[] args)throws Exception{
        try(var study=new MistStudy(Path.of(args[0]))){
            for(String name:ARMS)study.simulate(name,cycle(name)?12000:2000,true);
            for(int n:new int[]{250,500,1000,4000,8000,16000,32000}){
                for(String name:List.of("both","sealed","open","cold_both","probe_both","strong"))
                    study.simulate(name,n,false);
            }
            for(int k=0;k<=100;k+=5)study.simulate("split_"+k,2000,false);
            for(int n:new int[]{500,1000,2000,4000,8000,16000,32000,64000,128000})
                study.simulate("threshold_9960",n,false);
            for(int n:new int[]{500,4000,16000,32000}){
                study.simulate("split_45",n,false);study.simulate("split_50",n,false);
            }
        }
    }
}
