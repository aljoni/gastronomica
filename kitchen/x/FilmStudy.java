import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.FilmChamber;
import org.gastronomica.WetChamber.Port;
import static java.lang.StrictMath.*;
import static org.gastronomica.FilmChamber.*;
import static org.gastronomica.FilmChamber.Support.*;
import static org.gastronomica.WetChamber.ATM;
import static org.gastronomica.WetChamber.ZERO;
import static org.gastronomica.WetChamber.saturationPa;

/** One independent pocket. The thermal and structural clocks of the parent are left untouched. */
public final class FilmStudy implements AutoCloseable {
    static final double G=9.80665;
    static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void row(PrintWriter f,Object... fields){ConnectedStudy.row(f,fields);}
    private final List<PrintWriter> files=new ArrayList<>();
    private final PrintWriter trace,summary,events,limits;
    private final Path dest;
    private PrintWriter create(String name,String header)throws IOException{
        var f=ConnectedStudy.writer(dest,name,header);files.add(f);return f;
    }
    FilmStudy(Path path)throws IOException{
        dest=path;
        trace=create("trace",ChamberStudy.FIELDS+",interface_C,active_m2,interface_J,liquid_J,backing_heat_J,"
                +"phase_J,latent_J,surface_ratio,lower_fixture_N,upper_fixture_N,thrust_N,base_lift_m,gap_gain_m,"
                +"lid_rise_m,port_rate_m3s,lower_fixture_Ns,upper_fixture_Ns,internal_Ns");
        summary=create("summary","case,dt_s,steps,support,initial_interface_C,surface_JK,wall_JK,gas_WK,backing_WK,"
                +"active_m2,condense_ms,evaporate_ms,lower_kg,upper_kg,area_m2,port_width_m,permeability_m2,"
                +"limit1_N,limit2_N,first_ms,second_ms,min_gauge_Pa,max_gauge_Pa,max_base_m,peak_tension_m,"
                +"base_m,gap_m,gauge_Pa,liquid_kg,condensed_kg,evaporated_kg,kinetic_J,gauge_work_J,heat_J,"
                +"implicit_J,peak_step_Pa,peak_split_Pa,max_error_J,max_water_kg,max_air_kg,max_error_Ns,max_trials,"
                +"base_lift_m,gap_gain_m,lid_rise_m,initial_gap_m,initial_base_m,interface_C,gas_C,wall_C,"
                +"peak_delta_K,backing_heat_J,latent_J,floor_Ns,lower_fixture_Ns,upper_fixture_Ns,max_node_J,"
                +"gauge_1ms_Pa,peak_surface_ratio,peak_gas_ratio");
        events=create("failures","case,dt_s,step,ms,tie,prior_N,demand_N,limit_N,fracture_J");
        limits=create("limits","case,dt_s,completed_steps,reason");
    }
    @Override public void close()throws IOException{
        for(var f:files){f.close();if(f.checkError())throw new IOException("Output truncated");}
    }

    static final List<String> ARMS=List.of("nominal","sealed","fast","partial","base_held","clamped","clearance",
            "strong","frozen","cold_face","thin_skin","thick_skin","small_wall","isolated_wall","high_gas_heat",
            "small_patch","slow_both","slow_condensation","slow_evaporation","porous","open_matrix",
            "probe","probe_cool","probe_hot","probe_thin","probe_small","probe_frozen","probe_insulated",
            "cold_hot","cold_hot_small","cold_hot_slow","cold_hot_light",
            "wet_small","wet_slow","wet_slow_cond","wet_slow_evap","wet_sealed","wet_fast","wet_matrix",
            "wet_held","wet_partial","wet_frozen","wet_matched","wet_thin","wet_thick","wet_light","wet_isolated",
            "probe_tight","probe_isolated_cool","probe_isolated_hot");

    static boolean cycle(String name){return name.startsWith("cold_hot");}
    static double period(String name){return cycle(name)?1.2:.01;}
    static double power(String name,int i,int n){return cycle(name)?(i<n*5/12?-350:350):0;}

    static FilmChamber spec(String name){
        boolean probe=name.startsWith("probe"),cycle=cycle(name);
        var launch=probe||cycle?ChamberStudy.SNAP:ChamberStudy.START;
        double strength=name.equals("strong")?30000:name.startsWith("threshold_")?Double.parseDouble(name.substring(10)):1000;
        var captured=ChamberStudy.spec(launch,"finite",strength);
        var d=captured.law();var s=captured.state();
        FilmChamber.Support mode=probe||cycle||name.equals("clamped")?CLAMPED:(name.equals("base_held")||name.equals("wet_held"))?BASE_HELD:FLOOR;
        double width=switch(name){case "sealed","wet_sealed"->0;case "fast","wet_fast"->.12;default->mode==CLAMPED?0:.02;};
        double permeability=switch(name){case "porous"->1e-15;case "open_matrix","wet_matrix"->1e-12;default->0;};
        double area=(name.equals("partial")||name.equals("wet_partial"))?.25*d.areaM2():d.areaM2();
        var body=new Guides(area,d.deadM3()+(d.areaM2()-area)*s.gapM(),d.restM(),
                d.lowerKg(),d.upperKg(),mode,d.first(),d.second(),new Port(0,width,d.areaM2(),permeability,.001),d.outsideK());
        double ci=switch(name){case "thin_skin","probe_thin","wet_thin"->.005;case "thick_skin","wet_thick"->.5;case "probe_tight"->.000001;default->.05;};
        double cw=(d.wallJK()-.05)*switch(name){case "small_wall","wet_light"->.01;case "cold_hot_light"->.8;default->1;};
        double hg=switch(name){case "high_gas_heat"->10000;case "probe_tight"->10000/d.faceM2();case "probe_insulated","probe_isolated_cool","probe_isolated_hot"->0;default->cycle?1000:100;};
        double hb=switch(name){case "isolated_wall","probe_insulated","probe_isolated_cool","probe_isolated_hot","probe_tight","wet_isolated"->0;default->5000;};
        double active=d.faceM2()*switch(name){
            case "frozen","probe_frozen","wet_frozen"->0;
            case "small_patch","probe_small","wet_small","cold_hot_small"->.125;
            default->1;
        };
        double cond=switch(name){case "slow_condensation","wet_slow","wet_slow_cond","slow_both","cold_hot_slow"->.125;default->1;};
        double evap=switch(name){case "slow_evaporation","wet_slow","wet_slow_evap","slow_both","cold_hot_slow"->.125;default->1;};
        var film=new Film(ci,cw,d.faceM2()*hg,d.faceM2()*hb,active,cond,evap);
        double ti=switch(name){
            case "probe_hot","probe_isolated_hot"->s.wallK();
            case "probe_cool","probe_isolated_cool"->ZERO+60;
            case "cold_face"->s.fluidK()-20;
            default->name.startsWith("wet_")?s.fluidK()-20:s.fluidK();
        };
        double wall=s.wallK()+(name.equals("wet_matched")?ci*20/cw:0);
        var init=new org.gastronomica.WetChamber.State(s.airKg(),s.vaporKg(),0,s.fluidK(),wall,
                name.equals("clearance")?.001:0,s.gapM(),0,0,0);
        return new FilmChamber(body,film,init,ti);
    }

    static final class Run {
        final FilmChamber start;
        final Guides d;
        final double dt;
        FilmChamber x;
        Step z;
        double heat,back,phase,latent,work,in,out,vout,cond,evap,err,split,external,enthalpy,ambient,damping,
                fracture,impact,floor,lower,upper,internal,momentum,maxAir,maxWater,maxNs,maxJ,maxStep,maxSplit,
                maxNode,maxBase,stretch,low,high,diff,pm=Double.NaN,gasRatio,faceRatio;
        int trials,i;
        double[] when={-1,-1};
        Run(FilmChamber initial,double dt){
            start=x=initial;d=x.body();this.dt=dt;
            low=high=x.pressurePa()-ATM;extrema();
        }
        void extrema(){
            var b=x.state();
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
            maxWater=max(maxWater,abs(b.vaporKg()+b.liquidKg()+vout-start.state().vaporKg()-start.state().liquidKg()));
            maxNs=max(maxNs,abs(momentum));maxJ=max(maxJ,abs(err));
            maxNs=max(maxNs,abs(d.lowerKg()*(b.lowerMs()-start.state().lowerMs()+dt*i*G)-floor-lower+internal));
            maxNs=max(maxNs,abs(d.upperKg()*(b.upperMs()-start.state().upperMs()+dt*i*G)-upper-internal));
            maxNode=max(maxNode,abs(y.gasJ()-start.gasJ()-enthalpy+work+ambient-heat-phase));
            maxNode=max(maxNode,abs(y.interfaceJ()+y.liquidJ()-start.interfaceJ()-start.liquidJ()+heat+phase-back));
            maxNode=max(maxNode,abs(y.wallJ()-start.wallJ()-external+back));
            maxStep=max(maxStep,abs(y.pressurePa()-x.pressurePa()));maxSplit=max(maxSplit,split);
            if(abs(dt*i-.001)<1e-10)pm=y.pressurePa()-ATM;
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
                    lower,upper,internal);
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
                    lower,upper,maxNode,pm,faceRatio,gasRatio);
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
            if(i==n/2)require(r.x.equals(FilmChamber.restore(r.x.save())),"Checkpoint");
        }
        r.finish(name,summary);
    }
    public static void main(String[] args)throws Exception{
        try(var study=new FilmStudy(Path.of(args[0]))){
            for(String name:ARMS)study.simulate(name,cycle(name)?12000:2000,true);
            for(int n:new int[]{250,500,1000,2000,4000,8000,16000,32000}){
                for(int stress:new int[]{8450,8550,8650,8700,8750})study.simulate("threshold_"+stress,n,false);
                if(n!=2000)for(String name:List.of("nominal","strong","fast","probe","cold_face","probe_insulated"))
                    study.simulate(name,n,false);
            }
            for(int n:new int[]{64000,128000}){
                for(String name:List.of("strong","nominal","cold_face","threshold_8650","threshold_8700","threshold_8750"))
                    study.simulate(name,n,false);
            }
            for(int n:new int[]{256000,512000,1024000,2048000}){
                for(String name:List.of("strong","threshold_8700"))study.simulate(name,n,false);
            }
        }
    }
}
