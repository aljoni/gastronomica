import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.AnnularBody;
import org.gastronomica.ThermoAssembly;
import static org.gastronomica.ThermoAssembly.*;
import static java.lang.StrictMath.*;

/** Branch from the same thermal controls as VII. Release time never enters the bake. */
public final class SealStudy implements AutoCloseable {
    static final double RIM=ExpansionStudy.CUP.rimM(), A=ConnectedStudy.A;
    final List<PrintWriter> files=new ArrayList<>();
    final PrintWriter runs,trace,geometry,pockets,bridges,fractures,limits,legacy;
    final Path dest;
    PrintWriter open(String name,String header)throws IOException {
        var w=ConnectedStudy.writer(dest,name,header);files.add(w);return w;
    }
    SealStudy(Path dir)throws IOException {
        dest=dir;
        legacy=open("vii","variant,dt_s,first_break_s,first_cross_s,top_m,mean_m,base_m,broken,kinetic_J,work_J,heat_J,"
                +"fracture_J,implicit_J,impact_J,quadrature_J,impulse_Ns,air_kg,vapor_kg,in_air_kg,in_vapor_kg");
        fractures=open("fractures","variant,dt_s,id,left,right,step,time_s,broken,prior_Pa,last_Pa,limit_Pa,peak_Pa,peak_s,slip_m,fracture_J");
        geometry=open("geometry","variant,ms,id,ring,inner_m,outer_m,low_m,high_m,shift_m,v_ms,m_kg,base_N");
        pockets=open("pockets","variant,ms,id,lower,upper,cell,area_m2,dead_m3,face_m2,capacity_JK,wall_C,gas_C,air_kg,vapor_kg,"
                +"pressure_Pa,contact_N,damage,exposed,gate");
        bridges=open("bridges","variant,ms,id,left,right,stiffness_Nm,area_m2,force_N,broken");
        limits=open("limits","arm,s,rings,cells,hz,variant,dt_s,budget,step,reason");
        trace=open("trace","variant,step,time_s,mean_m,base_m,gap_change_m,top_m,broken,damage,exposed,gate,"
                +"gauge_max_Pa,coldest_C,escaped_kg,intake_kg,heat_J,work_J,kinetic_J,impulse_Ns,base_N");
        runs=open("runs","arm,s,rings,cells,hz,variant,dt_s,h_Wm2K,exchange_sinv,vent_sinv,threshold_m,geometric_gate,allow_damage,"
                +"modulus_Pa,strength_Pa,fraction,ambient_C,before_m,mean_m,base_m,gap_change_m,top_m,core_gap_m,core_path,"
                +"bodies,bonds,broken,slits,damage,exposed,gate,first_break_s,first_cross_s,first_gate_s,first_damage_s,first_loss_s,"
                +"peak_gauge_Pa,min_gas_C,wall_drop_K,mass_kg,start_air_kg,start_vapor_kg,air_kg,vapor_kg,"
                +"in_air_kg,in_vapor_kg,escaped_air_kg,escaped_vapor_kg,intake_kg,traffic_kg,"
                +"kinetic_J,mechanical_J,work_J,heat_J,wall_delta_J,gas_delta_J,enthalpy_J,ambient_J,quadrature_J,"
                +"fracture_J,impact_J,implicit_J,external_Ns,momentum_Ns,support_Ns,flow_scale_Ns,gas_scale_Ns,"
                +"balance_N,split_Pa,load_error_Pa,sweeps");
    }
    @Override public void close()throws IOException {
        for(var w:files){w.close();if(w.checkError())throw new IOException("Truncated file");}
    }
    static void row(PrintWriter w,Object... fields){ConnectedStudy.row(w,fields);}
    record Test(String name,double h,double exchange,double vent,boolean gated,boolean damage,
                double modulus,double strength,double fraction,double threshold) {}
    // All coefficients are assumptions. The extremes test limits and sensitivity.
    static final List<Test> TESTS=List.of(
        new Test("coupled",100,500,5000,true,true,15000,1000,1,.0001),
        new Test("sealed",100,500,0,true,true,15000,1000,1,.0001),
        new Test("exposure",100,500,5000,true,false,15000,1000,1,.0001),
        new Test("vented",100,500,5000,false,false,15000,1000,1,.0001),
        new Test("no_heat",0,500,5000,true,true,15000,1000,1,.0001),
        new Test("high_heat",1000,500,5000,true,true,15000,1000,1,.0001),
        new Test("adiabatic",0,0,0,true,true,15000,1000,1,.0001),
        new Test("slow_vent",100,500,500,true,true,15000,1000,1,.0001),
        new Test("fast_vent",100,500,50000,true,true,15000,1000,1,.0001),
        new Test("no_ports",100,0,5000,true,true,15000,1000,1,.0001),
        new Test("wide_seal",100,500,5000,true,true,15000,1000,1,.0005),
        new Test("zero_seal",100,500,5000,true,true,15000,1000,1,0),
        new Test("strong",100,500,5000,true,true,15000,300000,1,.0001),
        new Test("weak",100,500,5000,true,true,15000,100,1,.0001),
        new Test("stiffer",100,500,5000,true,true,300000,1000,1,.0001),
        new Test("partial",100,500,5000,true,true,15000,1000,.25,.0001),
        new Test("zero",100,500,5000,true,true,15000,1000,0,.0001));
    record Profile(double mean,double base,double gap,double top,int damage,int exposed,int gate,
                   double peak,double coldest,double baseN) {}
    static Profile profile(ThermoAssembly x,double[] area){
        var pieces=x.pieces();double mean=0,base=0,gap=0,top=0,peak=0,cold=Double.POSITIVE_INFINITY,force=0;
        for(int i=0;i<pieces.size();i++){
            var p=pieces.get(i);double h=p.highM()+p.displacementM();
            if(i+1==pieces.size()||pieces.get(i+1).ring()!=p.ring())mean+=h*area[p.ring()];
            if(p.lowM()==0)base+=p.displacementM()*area[p.ring()];
            top=max(top,h);force+=p.baseN();
        }
        int damaged=0,exposed=0,gate=0;
        for(var c:x.pockets()){
            var low=pieces.get(c.lower());var high=pieces.get(c.upper());
            gap+=(high.displacementM()-low.displacementM())*area[low.ring()];
            if(c.damage()>0)damaged++;
            if(c.exposed()>0)exposed++;
            if(c.leak()>0)gate++;
            peak=max(peak,x.pressurePa(c)-101325);
            cold=min(cold,c.tempC());
        }
        return new Profile(mean/A,base/A,gap/A,top,damaged,exposed,gate,peak,cold,force);
    }
    static int corePath(ThermoAssembly x){
        var ps=x.pieces();var seen=new boolean[ps.size()];seen[0]=true;
        int centre=0;
        for(int j=0;j<ps.size();j++){
            if(ps.get(j).ring()==0 && ps.get(j).massKg()>ps.get(centre).massKg())centre=j;
            for(var b:x.bonds())if(!b.broken())seen[b.left()]=seen[b.right()]=seen[b.left()]||seen[b.right()];
        }
        return seen[centre]?1:0;
    }
    void snapshot(String variant,int ms,ThermoAssembly x,double[] r){
        int id=0;
        for(var p:x.pieces()){
            int i=p.ring();
            row(geometry,variant,ms,id++,i,r[i],r[i+1],p.lowM(),p.highM(),p.displacementM(),p.velocityMs(),p.massKg(),p.baseN());
        }
        id=0;
        for(var c:x.pockets())row(pockets,variant,ms,id++,c.lower(),c.upper(),c.cell(),c.areaM2(),c.deadM3(),c.faceM2(),
                c.capacityJK(),c.wallC(),c.tempC(),c.airKg(),c.vaporKg(),x.pressurePa(c),c.contactN(),c.damage(),c.exposed(),c.leak());
        id=0;
        for(var b:x.bonds())row(bridges,variant,ms,id++,b.left(),b.right(),b.stiffnessNm(),b.areaM2(),x.forceN(b),b.broken()?1:0);
    }
    record Grid(String arm,int rings,int cells,int hz){
        boolean central(){return rings==4&&cells==16&&hz==4;}
        boolean matched(double t){return central()&&arm.equals("closed")&&t==1200;}
    }
    void release(Grid grid,AnnularBody a,double air,Test test,int steps) {
        final double dt=.01/steps,time=a.seconds();
        var law=new Law(dt,test.modulus,test.strength,test.fraction,test.exchange,test.vent,test.h);
        var x=ThermoAssembly.from(a,law);
        var boundary=new Boundary(test.gated,RIM,test.threshold,4096,air,test.damage);
        var start=x.report();var initial=x.pockets();var area=a.areasM2();
        var name=test.name;
        boolean inspect=grid.matched(time),detail=inspect&&steps==1000;
        var log=inspect?new FractureLog(fractures,name,dt,x.bonds().size()):null;
        double first=-1,over=-1,gate=-1,damage=-1,loss=-1,peak=0,cold=Double.POSITIVE_INFINITY,drop=0;
        var p=profile(x,area);
        var z=start;
        boolean probe=time==1500;
        var reduced=new Boundary(test.gated,RIM,test.threshold,512,air,test.damage);
        for(int i=0;i<=steps;i++){
            if(i>0){
                var original=probe?x.branch():null;
                try {x.advance(dt,probe?reduced:boundary);}
                catch(IllegalStateException ex){
                    if(!probe)throw ex;
                    if(!Arrays.equals(original.save(),x.save()))throw new AssertionError("Partial advance");
                    row(limits,grid.arm,time,grid.rings,grid.cells,grid.hz,name,dt,512,i,ex.getMessage());
                    probe=false;x.advance(dt,boundary);
                }
                z=x.report();p=profile(x,area);
                if(inspect){
                    int index=0;var solids=x.pieces();
                    for(var b:x.bonds())log.sample(index++,i,i==steps,b.left(),b.right(),b.stiffnessNm(),b.areaM2(),
                        b.strengthPa(),b.broken(),solids.get(b.right()).displacementM()-solids.get(b.left()).displacementM());
                    if(log.failed!=z.broken())throw new AssertionError("Broken count");
                }
            }
            if(first<0&&z.broken()>0)first=i*dt;
            if(over<0&&p.top>RIM)over=i*dt;
            if(gate<0&&p.gate>0)gate=i*dt;
            if(damage<0&&p.damage>0)damage=i*dt;
            if(loss<0&&z.escapedAirKg()+z.escapedVaporKg()>0)loss=i*dt;
            peak=max(peak,p.peak);cold=min(cold,p.coldest);
            int j=0;
            for(var c:x.pockets())drop=max(drop,initial.get(j++).wallC()-c.wallC());
            if(detail){
                if(i==0||i==100||i==500||i==1000)snapshot(name,i/100,x,a.radiiM());
                row(trace,name,i,i*dt,p.mean,p.base,p.gap,p.top,z.broken(),p.damage,p.exposed,p.gate,p.peak,
                    Double.isFinite(p.coldest)?p.coldest:"",z.escapedAirKg()+z.escapedVaporKg(),z.intakeAirKg(),
                    z.heatJ(),z.pressureWorkJ(),z.kineticJ(),z.externalNs(),p.baseN);
            }
        }
        if(abs(x.seconds()-.01)>1e-12)throw new AssertionError("Clock");
        row(runs,grid.arm,time,grid.rings,grid.cells,grid.hz,name,dt,test.h,test.exchange,test.vent,test.threshold,
            test.gated?1:0,test.damage?1:0,test.modulus,test.strength,test.fraction,air,ConnectedStudy.depth(a),
            p.mean,p.base,p.gap,p.top,x.pieces().getFirst().displacementM(),corePath(x),x.pieces().size(),x.bonds().size(),
            z.broken(),x.pockets().size(),p.damage,p.exposed,p.gate,first,over,gate,damage,loss,peak,Double.isFinite(cold)?cold:"",
            drop,z.massKg(),start.airKg(),start.vaporKg(),z.airKg(),z.vaporKg(),z.inAirKg(),z.inVaporKg(),z.escapedAirKg(),
            z.escapedVaporKg(),z.intakeAirKg(),z.trafficKg(),z.kineticJ(),z.energyJ()-start.energyJ(),z.pressureWorkJ(),
            z.heatJ(),z.wallJ()-start.wallJ(),z.gasEnergyJ()-start.gasEnergyJ(),z.enthalpyJ(),z.ambientJ(),z.quadratureJ(),
            z.fractureJ(),z.impactJ(),z.implicitJ(),z.externalNs(),z.momentumNs(),z.supportNs(),z.flowImpulseScaleNs(),
            z.gasImpulseScaleNs(),z.worstBalanceN(),z.peakSplitPa(),z.peakEndPa(),z.sweeps());
    }
    void trial(Grid grid){
        var recipe=ConnectedStudy.recipe(grid.arm);var oven=ExpansionStudy.oven(recipe.oven());
        var body=ConnectedStudy.body(grid.arm,SeparationStudy.tin(recipe,oven),grid.rings,grid.cells);
        int hz=grid.hz;oven.place("cup",false);
        for(int i=0;i<=1500*hz;i++){
            double t=i/(double)hz;
            oven.door(grid.arm.equals("opened")&&t>=480&&t<500);
            var forcing=ExpansionStudy.ambient(oven.read(),t>=1200);
            if(t==480||t==500||t==600||t==1200||t==1500||grid.central()&&(t==0||t==120||t==160.5||t==165.75||t==555||t==577)){
                var frozen=body.save();
                if(grid.matched(t))LegacyProbe.all(body,legacy,geometry,fractures);
                for(var test:TESTS){
                    if(!grid.matched(t)&&test!=TESTS.getFirst())continue;
                    boolean refine=grid.matched(t)&&test==TESTS.getFirst();
                    for(int steps:refine?LegacyProbe.STEPS:new int[]{1000})
                        release(grid,body,forcing.air().airC(),test,steps);
                }
                if(!Arrays.equals(frozen,body.save()))throw new AssertionError("Changed thermal control");
            }
            if(t==1500)break;
            body.step(1./hz,forcing);
            if(t<1200)oven.advance(8/hz);
        }
        files.forEach(PrintWriter::flush);System.out.println(grid);
    }
    public static void main(String[] args)throws Exception{
        try(var study=new SealStudy(Path.of(args[0]))){
            for(int[] mesh:new int[][]{{4,16,4},{2,16,4},{8,16,4},{4,8,4},{4,32,4},{4,16,2},{4,16,8}})
                for(String arm:List.of("closed","opened"))study.trial(new Grid(arm,mesh[0],mesh[1],mesh[2]));
        }
    }
}
