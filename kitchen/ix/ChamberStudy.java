import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.WetChamber;
import org.gastronomica.ThermoAssembly;
import static java.lang.StrictMath.*;
import static org.gastronomica.WetChamber.*;
import static org.gastronomica.WetChamber.Phase.*;

/** A single instrumented chamber. No modified geometry ever returns to the oven trajectory. */
public final class ChamberStudy implements AutoCloseable {
    private static final double G=9.80665;
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static final String FIELDS="case,ms,pressure_Pa,gauge_Pa,gas_C,wall_C,air_kg,vapor_kg,liquid_kg,volume_m3,"
            +"base_m,gap_m,area_m2,port_m2,failed,heat_J,gauge_work_J,air_in_kg,air_out_kg,vapor_out_kg,"
            +"condensed_kg,evaporated_kg,energy_error_J,split_Pa,floor_N,contact_N,tie_N,base_ms,upper_ms,"
            +"saturation,kinetic_J,external_J,enthalpy_J,ambient_J,implicit_J,fracture_J,impact_J,elastic_J,"
            +"fluid_J,wall_J,gravity_J,momentum_error_Ns,floor_Ns,fixture_Ns,mask";
    final List<PrintWriter> files=new ArrayList<>();
    final Path root;
    final PrintWriter trace,summary,events,doors,limits,fast;
    PrintWriter make(String name,String header)throws IOException{
        var f=ConnectedStudy.writer(root,name,header);files.add(f);return f;
    }
    static void row(PrintWriter f,Object... fields){ConnectedStudy.row(f,fields);}
    ChamberStudy(Path path)throws IOException{
        root=path;
        trace=make("trace",FIELDS);
        summary=make("summary","case,dt_s,steps,phase,transfer_ms,face_m2,h_Wm2K,wall_JK,"
                +"lower_kg,upper_kg,area_m2,port_width_m,permeability_m2,limit1_N,limit2_N,"
                +"first_ms,second_ms,min_gauge_Pa,max_gauge_Pa,max_base_m,peak_tension_m,"
                +"base_m,gap_m,gauge_Pa,liquid_kg,condensed_kg,evaporated_kg,kinetic_J,gauge_work_J,heat_J,"
                +"implicit_J,peak_step_Pa,peak_split_Pa,max_error_J,max_water_kg,max_air_kg,max_error_Ns,max_trials");
        events=make("failures","case,dt_s,step,ms,tie,prior_N,demand_N,limit_N,fracture_J");
        doors=make("doors","arm,age_s,rings,cells,hz,depth_mm,ring,pocket,area_m2,start_gauge_Pa,start_gap_m,"
                +"end_gauge_Pa,gap_change_m,base_m,lid_rise_m,liquid_kg,failed,status");
        limits=make("limits","case,dt_s,completed_steps,reason");
        fast=make("timing","dt_s,ordering,ms,gauge_Pa,peak_substep_Pa,peak_eos_error_Pa,peak_step_Pa,peak_load_flow_gap_Pa,base_m,gap_m,work_J,kinetic_J,escaped_kg");
    }
    @Override public void close()throws IOException{
        for(var f:files){f.close();if(f.checkError())throw new IOException("Output truncated");}
    }

    // From VIII coupled, 4 rings x 16 depth x 4 Hz, removal. Check these against a fresh projection.
    record Launch(double area,double gap,double dead,double capacity,double ml,double mu,
                  double air,double vapor,double temp,double wall) {}
    static final Launch START=new Launch(.0011316327127362344,.011601907847244249-.004223311359061866,
            8.928096985983252E-6,2.263455694636782,3.508090875680727E-4,.007719033234526939,
            1.4412039763593207E-7,1.4111773095502135E-5,110.71863522727023,110.71863522727023);
    static final double SNAP_A=2.435064566263085E-7,SNAP_V=1.2133218370850835E-5,SNAP_T=73.77687888295165;
    static final double SNAP_VOLUME=(RA*SNAP_A+RV*SNAP_V)*(SNAP_T+ZERO)/99416.67605027558;
    static final Launch SNAP=new Launch(START.area,(SNAP_VOLUME-START.dead)/START.area,START.dead,
            START.capacity,START.ml,START.mu,SNAP_A,SNAP_V,SNAP_T,110.71692985107607);

    static WetChamber spec(Launch x,String mode,double limit){
        boolean fixed=List.of("isolated","flash","cold_hot","unchanged").contains(mode);
        Phase phase=switch(mode){
            case "frozen","unchanged" -> FROZEN;
            case "equilibrium","flash" -> EQUILIBRIUM;
            default -> FINITE;
        };
        double rate=switch(mode){case "sluggish"->.01;case "rapid"->100;default->1;};
        double h=switch(mode){case "insulated","isolated","unchanged","flash"->0;case "high_heat","cold_hot"->1000;default->100;};
        double width=switch(mode){case "sealed"->0;case "fast"->.12;default->.02;};
        double k=switch(mode){case "porous"->1e-15;case "open_matrix"->1e-12;default->0;};
        var port=new Port(0,fixed?0:width,x.area,k,.001);
        double area=x.area*(mode.equals("partial")?.25:1);
        double a=x.area*.03,b=x.area*.05;
        var law=new Law(area,x.dead+(x.area-area)*x.gap,x.gap,x.ml,x.mu,fixed,
                new Tie(a*15000/.010,a*limit),new Tie(b*15000/.015,b*limit),port,
                2*x.area,x.capacity,h,ZERO+20,phase,rate);
        return new WetChamber(law,new State(x.air,x.vapor,0,x.temp+ZERO,x.wall+ZERO,0,x.gap,0,0,0));
    }

    static final class Run {
        final WetChamber start;
        final Law d;
        WetChamber x;
        Step z;
        final double dt;
        double heat,work,in,out,vout,cond,evap,err,split,external,enthalpy,ambient,damping,fracture,
                impact,impulse,fixture,momentum,maxAir,maxWater,maxNs,maxJ,maxStep,maxSplit,maxBase,stretch,low,high;
        int trials,i;
        double[] when={-1,-1};
        Run(WetChamber start,double dt){
            x=start;this.start=start;d=x.law();this.dt=dt;high=low=x.pressurePa()-ATM;
        }
        void advance(double power){
            var a=x.state();
            z=x.step(dt,power);i++;
            var y=z.next();var b=y.state();
            for(int j=0;j<2;j++)if(((b.broken()^a.broken())&(1<<j))!=0)when[j]=1000*dt*i;
            double dl=b.liquidKg()-a.liquidKg();
            cond+=max(0,dl);evap+=max(0,-dl);
            heat+=z.heatJ();work+=z.gaugeWorkJ();in+=z.airInKg();out+=z.airOutKg();vout+=z.vaporOutKg();
            external+=dt*power;enthalpy+=z.enthalpyJ();ambient+=z.ambientJ();
            damping+=z.implicitJ();fracture+=z.fractureJ();impact+=z.impactJ();impulse+=dt*z.floorN();
            fixture+=z.fixtureNs();
            err=y.energyJ()-start.energyJ()-external-enthalpy+ambient+damping+fracture+impact;
            split=abs(y.pressurePa()-z.appliedPa());
            momentum=y.momentumNs()-start.momentumNs()+(d.lowerKg()+d.upperKg())*G*dt*i-impulse-fixture;
            maxAir=max(maxAir,abs(b.airKg()+out-in-start.state().airKg()));
            maxWater=max(maxWater,abs(b.vaporKg()+b.liquidKg()+vout-start.state().vaporKg()-start.state().liquidKg()));
            maxNs=max(maxNs,abs(momentum));maxJ=max(maxJ,abs(err));
            maxStep=max(maxStep,abs(y.pressurePa()-x.pressurePa()));maxSplit=max(maxSplit,split);
            maxBase=max(maxBase,b.baseM());stretch=max(stretch,b.gapM()-d.restM());
            high=max(high,y.pressurePa()-ATM);low=min(low,y.pressurePa()-ATM);trials=max(trials,z.pressureTrials());
            check(maxJ<1e-7&&maxAir<1e-15&&maxWater<1e-15&&maxNs<1e-10&&maxSplit<1e-7,"Unbalanced step "+i);
            x=y;
        }
        void write(String name,PrintWriter f){
            var t=x.state();
            row(f,name,dt*1000*i,x.pressurePa(),x.pressurePa()-ATM,t.fluidK()-ZERO,t.wallK()-ZERO,t.airKg(),
                    t.vaporKg(),t.liquidKg(),x.volumeM3(),t.baseM(),t.gapM(),d.areaM2(),z==null?0:z.portM2(),
                    Integer.bitCount(t.broken()),heat,work,in,out,vout,cond,evap,err,split,z==null?0:z.floorN(),
                    z==null?0:z.contactN(),z==null?0:z.tieN(),t.lowerMs(),t.upperMs(),
                    t.vaporKg()*RV*t.fluidK()/x.volumeM3()/saturationPa(t.fluidK()),x.kineticJ(),external,
                    enthalpy,ambient,damping,fracture,impact,x.elasticJ(),x.fluidJ(),x.wallJ(),x.gravityJ(),momentum,
                    impulse,fixture,t.broken());
        }
        void finish(String name,PrintWriter f){
            row(f,name,dt,i,d.phase(),d.transferMs(),d.faceM2(),d.hWm2K(),d.wallJK(),d.lowerKg(),d.upperKg(),
                    d.areaM2(),d.port().widthM(),d.port().permeabilityM2(),d.first().limitN(),d.second().limitN(),
                    when[0],when[1],low,high,maxBase,stretch,x.state().baseM(),x.state().gapM(),x.pressurePa()-ATM,
                    x.state().liquidKg(),cond,evap,x.kineticJ(),work,heat,damping,maxStep,maxSplit,maxJ,maxWater,maxAir,maxNs,trials);
        }
    }
    void mainArm(String mode,int steps,double capacity,boolean detail){
        boolean cycle=mode.equals("cold_hot");
        var r=new Run(spec(List.of("isolated","flash","cold_hot","unchanged").contains(mode)?SNAP:START,
                mode,capacity),(cycle?1.2:.01)/steps);
        if(detail)r.write(mode,trace);
        for(int i=0;i<steps;i++){
            var before=r.x.state();
            try{r.advance(cycle?(i<steps*5/12?-350:350):0);}
            catch(IllegalStateException ex){
                row(limits,mode,r.dt,r.i,ex.getMessage());System.out.println(mode+" "+r.i+" "+ex);return;
            }
            var after=r.x.state();
            if(after.broken()!=before.broken())for(int j=0;j<2;j++)if((before.broken()&(1<<j))!=(after.broken()&(1<<j))){
                var tie=j==0?r.d.first():r.d.second();
                double prior=before.gapM()-r.d.restM(),slip=after.gapM()-r.d.restM();
                row(events,mode,r.dt,r.i,1000*r.i*r.dt,j,tie.stiffnessNm()*prior,tie.stiffnessNm()*slip,
                        tie.limitN(),.5*tie.stiffnessNm()*slip*slip);
            }
            if(detail&&r.i%(steps/200)==0)r.write(mode,trace);
            if(i==steps/2)check(r.x.equals(WetChamber.restore(r.x.save())),"Checkpoint");
        }
        r.finish(mode,summary);
    }
    void arms(){
        for(String m:List.of("frozen","finite","equilibrium","sealed","fast","partial","insulated","high_heat",
                "sluggish","rapid","porous","open_matrix","strong","isolated","flash","unchanged","cold_hot")){
            mainArm(m,m.equals("cold_hot")?12000:2000,m.equals("strong")?30000:1000,true);
        }
        for(int n:new int[]{250,500,1000,4000,8000,16000,32000}){
            for(String m:List.of("finite","fast","equilibrium","frozen"))mainArm(m,n,1000,false);
        }
    }
    static Launch launch(ThermoAssembly x,ThermoAssembly.Pocket c){
        var low=x.pieces().get(c.lower());var high=x.pieces().get(c.upper());
        return new Launch(c.areaM2(),high.lowM()-low.highM(),c.deadM3(),c.capacityJK(),low.massKg(),high.massKg(),
                c.airKg(),c.vaporKg(),c.tempC(),c.wallC());
    }

    void grids(String arm,int rings,int cells,int hz){
        var recipe=ConnectedStudy.recipe(arm);
        var oven=ExpansionStudy.oven(recipe.oven());
        var body=ConnectedStudy.body(arm,SeparationStudy.tin(recipe,oven),rings,cells);oven.place("cup",false);
        for(int index=0;index<=1200*hz;index++){
            double t=index/(double)hz;
            oven.door(arm.equals("opened")&&t>=480&&t<500);
            var forcing=ExpansionStudy.ambient(oven.read(),t>=1200);
            if(t==500||t==600||t==1200){
                var held=body.save();
                var assembly=ThermoAssembly.from(body,new ThermoAssembly.Law(1e-5,15000,1000,1,500,5000,100));
                var radii=body.radiiM();
                int j=0;while(j<rings&&radii[j+1]<=.022)j++;
                int id=-1;
                for(int ip=0;ip<assembly.pockets().size();ip++){
                    var p=assembly.pockets().get(ip);var b=assembly.pieces().get(p.lower());
                    if(b.ring()==j&&b.lowM()==0){id=ip;break;}
                }
                double depth=1000*ConnectedStudy.depth(body);
                if(id<0)row(doors,arm,t,rings,cells,hz,depth,j,-1,"","","","","","","","","","absent");
                else{
                    var init=launch(assembly,assembly.pockets().get(id));
                    if(arm.equals("closed")&&rings==4&&cells==16&&hz==4&&t==1200){
                        check(init.equals(START)&&id==6,"Launch provenance");
                        var boundary=new ThermoAssembly.Boundary(true,.03,.0001,4096,20,true);
                        for(int n=0;n<100;n++)assembly.advance(1e-5,boundary);
                        var snapshot=assembly.pockets().get(id);
                        check(snapshot.airKg()==SNAP_A&&snapshot.vaporKg()==SNAP_V&&snapshot.tempC()==SNAP_T&&
                            snapshot.wallC()==SNAP.wall&&assembly.pressurePa(snapshot)==99416.67605027558,"Isolated challenge source");
                    }
                    var r=new Run(spec(init,"finite",1000),.01/2000);
                    String status="ok";
                    try{while(r.i<2000)r.advance(0);}
                    catch(IllegalStateException ex){
                        row(limits,arm+"_"+t+"_"+rings+"_"+cells+"_"+hz,r.dt,r.i,ex.getMessage());status="limit";
                    }
                    var b=r.x.state();
                    row(doors,arm,t,rings,cells,hz,depth,j,id,init.area,r.start.pressurePa()-ATM,init.gap,
                            r.x.pressurePa()-ATM,b.gapM()-init.gap,b.baseM(),b.gapM()-init.gap+b.baseM(),
                            b.liquidKg(),Integer.bitCount(b.broken()),status);
                }
                check(Arrays.equals(held,body.save()),"Changed parent");
            }
            if(t==1200)break;
            body.step(1./hz,forcing);oven.advance(8/hz);
        }
        System.out.println(arm+" "+rings+" x "+cells+" at "+hz+" Hz");
    }

    // Same fixed port and discharge law for both orderings. One subflow vents at fixed
    // volume while the other subflow advances a closed chamber with the original velocities.
    static Law timed(boolean held,boolean vent){
        var d=spec(START,"frozen",0).law();
        Tie zero=new Tie(0,0);
        return new Law(d.areaM2(),d.deadM3(),d.restM(),d.lowerKg(),d.upperKg(),held,zero,zero,
                new Port(vent?.0006:0,0,0,0,.001),d.faceM2(),d.wallJK(),0,d.outsideK(),FROZEN,0);
    }
    void timing(int n,boolean split){
        var x=new WetChamber(timed(false,true),spec(START,"frozen",0).state());
        double dt=.001/n,peak=0,work=0,out=0,eos=0,total=0,diff=0;
        var held=timed(true,true);var sealed=timed(false,false);
        for(int i=1;i<=n;i++){
            double prior=x.pressurePa(),flowPressure=0;
            if(split){
                var a=x.state();
                var fixed=new WetChamber(held,new State(a.airKg(),a.vaporKg(),0,a.fluidK(),a.wallK(),a.baseM(),a.gapM(),0,0,0));
                var gas=fixed.step(dt,0);flowPressure=gas.appliedPa();
                var b=gas.next().state();
                peak=max(peak,abs(gas.next().pressurePa()-prior));
                out+=gas.airOutKg()+gas.vaporOutKg();
                x=new WetChamber(sealed,new State(b.airKg(),b.vaporKg(),0,b.fluidK(),b.wallK(),b.baseM(),b.gapM(),
                        a.lowerMs(),a.upperMs(),0));
            }
            Step z=x.step(dt,0);x=z.next();
            work+=z.gaugeWorkJ();out+=z.airOutKg()+z.vaporOutKg();
            if(split)diff=max(diff,abs(z.appliedPa()-flowPressure));
            eos=max(eos,abs(x.pressurePa()-z.appliedPa())); total=max(total,abs(x.pressurePa()-prior));
            if(i==n||i==n/10)row(fast,dt,split?"gas-first":"coupled",i*dt*1000,x.pressurePa()-ATM,
                    peak,eos,total,diff,x.state().baseM(),x.state().gapM(),work,x.kineticJ(),out);
        }
    }

    void experiments(){
        for(int n:new int[]{250,500,1000,2000,4000,8000,16000,32000}){
            for(int stress:new int[]{9900,9950,10000})mainArm("threshold_"+stress,n,stress,false);
        }
        for(int n:new int[]{50,100,200,400,800,1600,3200,6400}){
            timing(n,false);timing(n,true);
        }
        for(int[] grid:new int[][]{{4,16,4},{2,16,4},{8,16,4},{4,8,4},{4,32,4},{4,16,2},{4,16,8}})
            for(String arm:List.of("closed","opened"))grids(arm,grid[0],grid[1],grid[2]);
    }
    public static void main(String[] args)throws Exception{
        try(var study=new ChamberStudy(Path.of(args[0]))){
            study.arms();study.experiments();
        }
    }
}
