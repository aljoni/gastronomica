import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.SeededChamber;
import org.gastronomica.FilmChamber;
import org.gastronomica.FilmChamber.*;
import org.gastronomica.WetChamber.Port;
import static java.lang.StrictMath.*;
import static org.gastronomica.SeededChamber.*;
import static org.gastronomica.WetChamber.ATM;
import static org.gastronomica.WetChamber.ZERO;

/** Phase XII. Each arm starts independently. No inverse tuning to an experiment. */
public final class SeedStudy implements AutoCloseable {
    static final double GRAVITY=9.80665, SEED=2e-7, RADIUS=2e-6;
    static final double REFERENCE=2*ChamberStudy.START.area();
    static final double SPEED=REFERENCE/(3*SEED/(1000*RADIUS));
    static final List<String> ARMS=List.of(
            "share45","share45_common","closed","fixed","common","fixed_common","frozen","film_only","drop_only","insulated",
            "no_seed","small_seed","large_seed","more_sites","fewer_sites","slow","fast","cool_seed",
            "slow_heat","fast_heat","surface_area","surface_speed","cloud_area","cloud_speed","twin","fast_common",
            "leak","leak_small","leak_large","leak_frozen","leak_cloud","leak_film","leak_common",
            "release","hot","no_slit","wide","strong","held","threshold","moving_common");
    static final List<String> PARAMS=List.of("film_access","film_speed","drop_access","drop_speed",
            "radius","conductivity","leak","capacity");
    static void require(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static void row(PrintWriter f,Object... values){ConnectedStudy.row(f,values);}
    final Path root;
    final List<PrintWriter> outputs=new ArrayList<>();
    final PrintWriter trace,summary,limits,events,inputs,sensitivity;
    PrintWriter make(String file,String header)throws IOException{
        var f=ConnectedStudy.writer(root,file,header);outputs.add(f);return f;
    }
    SeedStudy(Path path)throws IOException{
        root=path;
        trace=make("trace","case,ms,gauge_Pa,force_gauge_Pa,gas_C,film_C,drop_C,backing_C,vapor_mg,film_mg,drop_mg,"
                +"air_mg,vapor_out_mg,air_out_mg,air_in_mg,volume_ml,radius_um,geometric_mm2,active_mm2,"
                +"conductance_WK,film_heat_J,drop_heat_J,film_latent_J,drop_latent_J,film_phase_J,drop_phase_J,"
                +"backing_heat_J,gas_J,film_J,drop_J,backing_J,enthalpy_J,ambient_J,work_J,kinetic_J,gravity_J,"
                +"elastic_J,damping_J,fracture_J,impact_J,base_mm,gap_gain_mm,upper_mm,lower_ms,upper_ms,"
                +"thrust_N,floor_N,contact_N,tie_N,lower_fixture_N,upper_fixture_N,floor_Ns,lower_fixture_Ns,"
                +"upper_fixture_Ns,internal_Ns,damage_mask,port_mm2,speed_m3s,energy_error_J,impulse_error_Ns,"
                +"drop_condensed_mg,drop_evaporated_mg,film_condensed_mg,film_evaporated_mg");
        summary=make("summary","case,setting,order,dt_us,steps,gauge_1ms_Pa,gas_1ms_C,drop_1ms_C,film_1ms_C,"
                +"liquid_1ms_mg,cloud_1ms_mg,gauge_end_Pa,base_mm,gap_gain_mm,upper_mm,first_ms,second_ms,"
                +"vapor_out_mg,air_in_mg,peak_lag_K,peak_drop_mg,work_J,kinetic_J,floor_Ns,peak_split_Pa,"
                +"max_energy_J,max_node_J,max_water_kg,max_air_kg,max_impulse_Ns,peak_cloud_to_gas");
        inputs=make("inputs","case,support,area,thermal,seed_mg,initial_radius_um,effective_count,initial_drop_C,"
                +"access,speed_ms,conductivity_WmK,pressure_mm2,film_mm2,film_speed_ms,film_JK,backing_JK,"
                +"gas_WK,wall_WK,port_mm2,width_mm,limit_1_N,limit_2_N,lower_kg,upper_kg,dead_m3,rest_m");
        events=make("failures","case,step,ms,tie,prior_N,demand_N,limit_N,loss_J");
        limits=make("limits","case,dt_us,completed_steps,last_gauge_Pa,max_energy_J,max_node_J,max_water_kg,max_air_kg,max_impulse_Ns,reason");
        sensitivity=make("perturbations","parameter,factor,relative_increment,dt_us,ms,gauge_Pa,gas_C,film_C,"
                +"drop_C,drop_mg,film_mg,air_in_mg,vapor_out_mg,film_active_mm2,drop_active_mm2,radius_um");
    }
    @Override public void close()throws IOException{
        for(var f:outputs){f.close();if(f.checkError())throw new IOException("Output truncated");}
    }

    static SeededChamber build(String arm,String change,double factor){
        require(ARMS.contains(arm),"Unknown arm");
        String key=switch(arm){
            case "release","moving_common"->"cold_face";
            case "hot"->"nominal";
            case "no_slit"->"wet_sealed";
            case "wide"->"wet_fast";
            case "strong"->"strong";
            case "held"->"wet_held";
            case "threshold"->"threshold_9960";
            default->"probe_insulated";
        };
        var p=FilmStudy.spec(key);
        var g=p.body();var f=p.film();
        double fi=.5,fs=1,di=.5,ds=SPEED,r=RADIUS,k=.03,seed=SEED,capacity=f.surfaceJK();
        double port=arm.startsWith("leak")?3e-6:0;
        double td=p.state().fluidK();
        switch(arm){
            case "share45","share45_common"->{di=.45;fi=.55;}
            case "frozen","leak_frozen"->{fs=0;ds=0;}
            case "film_only","leak_film"->ds=0;
            case "drop_only","leak_cloud"->fs=0;
            case "insulated"->k=0;
            case "small_seed"->seed/=8;
            case "large_seed"->seed*=8;
            case "no_seed"->{ds=0;k=0;}
            case "more_sites"->r/=2;
            case "fewer_sites"->r*=2;
            case "slow"->ds/=8;
            case "fast","fast_common"->ds*=8;
            case "cool_seed"->td-=20;
            case "slow_heat"->k/=8;
            case "fast_heat"->k*=8;
            case "surface_area"->fi/=8;
            case "surface_speed"->fs/=8;
            case "cloud_area"->di/=8;
            case "cloud_speed"->ds/=8;
            case "twin"->{r*=2;ds*=2;k*=4;}
            case "leak_small"->port/=4;
            case "leak_large"->port*=4;
        }
        switch(change){
            case "film_access"->fi*=factor;
            case "film_speed"->fs*=factor;
            case "drop_access"->di*=factor;
            case "drop_speed"->ds*=factor;
            case "radius"->r*=factor;
            case "conductivity"->k*=factor;
            case "leak"->port*=factor;
            case "capacity"->capacity*=factor;
            case "none"->{}
            default->throw new IllegalArgumentException("Unknown perturbation");
        }
        var guide=new Guides(g.areaM2(),g.deadM3(),g.restM(),g.lowerKg(),g.upperKg(),g.support(),
                g.first(),g.second(),new Port(port,g.port().widthM(),0,0,.001),g.outsideK());
        var film=new Film(capacity,f.wallJK(),f.gasWK(),f.backingWK(),REFERENCE*fi,fs,fs);
        double ti=switch(arm){
            case "strong","threshold"->p.state().fluidK()-20;
            default->p.interfaceK();
        };
        var c=new FilmChamber(guide,film,p.state(),ti);
        var cloud=new Cloud(seed,r,1000,di,ds,k,
                arm.startsWith("fixed")?Area.FIXED:Area.GROWING,
                arm.endsWith("common")?Coupling.COMMON:Coupling.DISTINCT);
        return new SeededChamber(c,cloud,arm.equals("no_seed")?0:seed,td);
    }
    static SeededChamber spec(String name){return build(name,"none",1);}
    static final class Run {
        final SeededChamber start;
        final Guides d;
        final double dt;
        final Order order;
        SeededChamber x;
        SeededChamber.Step z;
        int i;
        double in,out,vout,heat,back,phase,latent,dropHeat,dropPhase,dropLatent,ambient,work,enthalpy,impact,damping,fracture;
        double lower,upper,internal,floor,err,impulse,maxEnergy,maxNode,maxWater,maxAir,maxImpulse,maxSplit;
        double peakLag,peakDrop,peakLoading,pm=Double.NaN,tg,td,ti,film,drop,dc,de,fc,fe;
        final double[] when={-1,-1};
        Run(SeededChamber initial,double dt,Order order){
            start=x=initial;d=x.chamber().body();this.dt=dt;this.order=order;
            extrema();
        }
        void extrema(){
            var s=x.chamber().state();
            peakLag=max(peakLag,abs(x.dropK()-s.fluidK()));
            peakDrop=max(peakDrop,x.waterKg());
            peakLoading=max(peakLoading,x.waterKg()/(s.vaporKg()+s.airKg()));
        }
        void advance(){
            var old=x.chamber().state();
            z=x.step(dt,0,order);
            var m=z.mechanics();var e=z.exchange();
            x=z.next();i++;
            var y=x.chamber();var b=y.state();var initial=start.chamber();var a=initial.state();
            for(int j=0;j<2;j++)if(((b.broken()^old.broken())&(1<<j))!=0)when[j]=1000*dt*i;
            in+=m.airInKg();out+=m.airOutKg();vout+=m.vaporOutKg();
            heat+=m.heatJ();back+=m.backingHeatJ();phase+=m.phaseJ();latent+=m.latentJ();
            dropHeat+=e.heatJ();dropPhase+=e.phaseJ();dropLatent+=e.latentJ();
            dc+=max(0,-e.phaseKg());de+=max(0,e.phaseKg());
            fc+=max(0,-m.phaseKg());fe+=max(0,m.phaseKg());
            ambient+=m.ambientJ();work+=m.gaugeWorkJ();enthalpy+=m.enthalpyJ();
            impact+=m.impactJ();damping+=m.implicitJ();fracture+=m.fractureJ();
            lower+=m.lowerFixtureN()*dt;upper+=m.upperFixtureN()*dt;floor+=m.floorN()*dt;
            internal+=((m.appliedPa()-ATM)*d.areaM2()+m.contactN()-m.tieN())*dt;
            err=x.energyJ()-start.energyJ()+ambient-enthalpy+impact+damping+fracture;
            impulse=y.momentumNs()-initial.momentumNs()+(d.lowerKg()+d.upperKg())*GRAVITY*i*dt-floor-lower-upper;
            maxImpulse=max(maxImpulse,abs(impulse));
            maxImpulse=max(maxImpulse,abs(d.lowerKg()*(b.lowerMs()-a.lowerMs()+GRAVITY*i*dt)-floor-lower+internal));
            maxImpulse=max(maxImpulse,abs(d.upperKg()*(b.upperMs()-a.upperMs()+GRAVITY*i*dt)-upper-internal));
            maxEnergy=max(maxEnergy,abs(err));
            maxNode=max(maxNode,abs(y.gasJ()-initial.gasJ()+work+ambient-enthalpy-heat-phase-dropHeat-dropPhase));
            maxNode=max(maxNode,abs(y.interfaceJ()+y.liquidJ()-initial.interfaceJ()-initial.liquidJ()+heat+phase-back));
            maxNode=max(maxNode,abs(y.wallJ()-initial.wallJ()+back));
            maxNode=max(maxNode,abs(x.suspendedJ()-start.suspendedJ()+dropPhase+dropHeat));
            maxWater=max(maxWater,abs(b.vaporKg()+b.liquidKg()+x.waterKg()+vout-a.vaporKg()-a.liquidKg()-start.waterKg()));
            maxAir=max(maxAir,abs(b.airKg()+out-in-a.airKg()));
            maxSplit=max(maxSplit,abs(z.pressureChangePa()));
            require(maxEnergy<1e-7&&maxNode<1e-7&&maxWater<1e-15&&maxAir<1e-15&&maxImpulse<1e-10,
                    "Unbalanced step "+i);
            if(order==Order.CLOUD_FIRST)require(maxSplit<1e-7,"Pressure mismatch");
            if(abs(i*dt-.001)<1e-11){
                pm=y.pressurePa()-ATM;tg=b.fluidK()-ZERO;td=x.dropK()-ZERO;
                ti=y.interfaceK()-ZERO;film=b.liquidKg();drop=x.waterKg();
            }
            extrema();
        }
        void write(String name,PrintWriter f){
            var y=x.chamber();var s=y.state();var a=start.chamber().state();
            var m=z==null?null:z.mechanics();
            double db=s.baseM()-a.baseM(),dg=s.gapM()-a.gapM();
            double pp=(m==null?y.pressurePa():m.appliedPa())-ATM;
            row(f,name,dt*i*1e3,y.pressurePa()-ATM,pp,s.fluidK()-ZERO,y.interfaceK()-ZERO,x.dropK()-ZERO,
                    s.wallK()-ZERO,s.vaporKg()*1e6,s.liquidKg()*1e6,x.waterKg()*1e6,s.airKg()*1e6,vout*1e6,
                    out*1e6,in*1e6,y.volumeM3()*1e6,x.radiusM()*1e6,x.geometricM2()*1e6,x.activeM2()*1e6,
                    x.conductanceWK(),heat,dropHeat,latent,dropLatent,phase,dropPhase,back,y.gasJ(),
                    y.liquidJ()+y.interfaceJ(),x.suspendedJ(),y.wallJ(),enthalpy,ambient,work,y.kineticJ(),
                    y.gravityJ(),y.elasticJ(),damping,fracture,impact,db*1e3,dg*1e3,(db+dg)*1e3,s.lowerMs(),
                    s.upperMs(),pp*d.areaM2(),m==null?0:m.floorN(),m==null?0:m.contactN(),m==null?0:m.tieN(),
                    m==null?0:m.lowerFixtureN(),m==null?0:m.upperFixtureN(),floor,lower,upper,internal,s.broken(),
                    m==null?d.port().fixedM2()*1e6:m.portM2()*1e6,m==null?0:m.portRateM3s(),err,impulse,
                    1e6*dc,1e6*de,1e6*fc,1e6*fe);
        }
        void finish(String name,String arm,PrintWriter f){
            var y=x.chamber();var s=y.state();var a=start.chamber().state();
            double db=s.baseM()-a.baseM(),dg=s.gapM()-a.gapM();
            row(f,name,arm,order,dt*1e6,i,pm,tg,td,ti,film*1e6,drop*1e6,y.pressurePa()-ATM,
                    1e3*db,1e3*dg,1e3*(db+dg),when[0],when[1],1e6*vout,1e6*in,peakLag,
                    1e6*peakDrop,work,y.kineticJ(),floor,maxSplit,maxEnergy,maxNode,maxWater,maxAir,maxImpulse,peakLoading);
        }
    }

    void integrate(String label,String arm,int n,Order order,boolean detailed){
        var start=spec(arm);
        var r=new Run(start,.01/n,order);
        if(detailed){
            var c=start.cloud();var g=r.d;var f=start.chamber().film();
            row(inputs,label,g.support(),c.area(),c.thermal(),start.waterKg()*1e6,c.radiusM()*1e6,
                    start.waterKg()==0?0:c.count(),start.dropK()-ZERO,c.activeFraction(),c.speedMs(),c.conductivityWmK(),
                    g.areaM2()*1e6,f.activeM2()*1e6,f.condenseMs(),f.surfaceJK(),f.wallJK(),f.gasWK(),f.backingWK(),
                    g.port().fixedM2()*1e6,g.port().widthM()*1e3,g.first().limitN(),g.second().limitN(),g.lowerKg(),g.upperKg(),g.deadM3(),g.restM());
            r.write(label,trace);
        }
        for(int i=1;i<=n;i++){
            var before=r.x.chamber().state();
            try{r.advance();}
            catch(IllegalStateException ex){row(limits,label,r.dt*1e6,r.i,r.x.chamber().pressurePa()-ATM,r.maxEnergy,r.maxNode,r.maxWater,r.maxAir,r.maxImpulse,ex.getMessage());return;}
            var after=r.x.chamber().state();
            for(int j=0;j<2;j++)if(((before.broken()^after.broken())&(1<<j))!=0){
                var tie=j==0?r.d.first():r.d.second();
                double slip=after.gapM()-r.d.restM();
                row(events,label,i,r.dt*i*1e3,j,tie.stiffnessNm()*(before.gapM()-r.d.restM()),
                        tie.stiffnessNm()*slip,tie.limitN(),.5*tie.stiffnessNm()*slip*slip);
            }
            if(detailed&&i%(n/200)==0)r.write(label,trace);
        }
        r.finish(label,arm,summary);
    }

    // Logarithmic sensitivities from matched central fractional perturbations.
    void perturb(int n,double epsilon,String parameter,int direction){
        double factor=1+direction*epsilon;
        var r=new Run(build("leak",parameter,factor),.01/n,Order.CLOUD_FIRST);
        for(int j=1;j<=n;j++){
            r.advance();
            if(j==n/200||j==n/100||j==n/40||j==n/20||j==n/10||j==n/5||j==n/2||j==n){
                var x=r.x;var y=x.chamber();var s=y.state();
                row(sensitivity,parameter,factor,epsilon,r.dt*1e6,j*r.dt*1e3,y.pressurePa()-ATM,s.fluidK()-ZERO,
                        y.interfaceK()-ZERO,x.dropK()-ZERO,x.waterKg()*1e6,s.liquidKg()*1e6,
                        r.in*1e6,r.vout*1e6,y.film().activeM2()*1e6,x.activeM2()*1e6,x.radiusM()*1e6);
            }
        }
    }
    public static void main(String[] args)throws Exception{
        try(var study=new SeedStudy(Path.of(args[0]))){
            for(String name:ARMS)study.integrate(name,name,4000,Order.CLOUD_FIRST,true);
            for(String arm:List.of("closed","common","leak","release","threshold","leak_frozen","share45","share45_common")){
                for(Order o:Order.values())for(int n:new int[]{250,500,1000,2000,4000,8000,16000,32000,64000}){
                    if(n==4000&&o==Order.CLOUD_FIRST)continue;
                    String id=arm+"_"+o+"_"+n;
                    study.integrate(id,arm,n,o,n==4000);
                }
            }
            for(int n:new int[]{2000,16000,64000}){
                study.perturb(n,0,"none",0);
                for(double epsilon:new double[]{.015625,.00390625,.0009765625})
                    for(String parameter:PARAMS)for(int direction:new int[]{-1,1})
                        study.perturb(n,epsilon,parameter,direction);
            }
        }
    }
}
