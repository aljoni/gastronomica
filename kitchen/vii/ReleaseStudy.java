import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.*;
import static org.gastronomica.AxialAssembly.*;
import static java.lang.StrictMath.*;

/** Independent releases. The thermal control is never advanced by the release clock. */
public final class ReleaseStudy {
    final PrintWriter sections, chambers, bridges, runs, limits;
    static final String KEY="arm,s,ms,";
    static final String CASE="nominal";
    static PrintWriter writer(Path p,String file,String header)throws IOException{return ConnectedStudy.writer(p,file,header);}
    static void row(PrintWriter w,Object... fields){ConnectedStudy.row(w,fields);}
    ReleaseStudy(Path p)throws IOException {
        Files.createDirectories(p);
        sections=writer(p,"sections",KEY+"ring,cell,half,body,inner_m,outer_m,low_m,high_m,temp_C,moisture,support,displacement_m,velocity_ms,base_N,pressure_N,shear_N,weight_N");
        chambers=writer(p,"chambers",KEY+"ring,cell,lower,upper,low_m,high_m,pressure_Pa,area_m2,thrust_N,contact_N,air_kg,vapor_kg");
        bridges=writer(p,"bridges",KEY+"left,right,radius_m,area_m2,shear_Pa,force_N,broken");
        limits=writer(p,"limits","arm,s,rings,cells,hz,variant,failed_by_ms,reason");
        runs=writer(p,"runs",KEY+"rings,cells,hz,variant,dt_s,G_Pa,limit_Pa,fraction,exchange_sinv,vent_sinv,"
            +"before_m,depth_m,axis_m,rim_m,dry_kg,water_kg,mean_C,setting,source_side_m2,active_m3,links,"
            +"bodies,pressurised_m2,lowest_thrust_N,roof_weight_N,bridge_N,bridge_capacity_N,base_N,max_motion_m,"
            +"max_speed_ms,bonds,broken,max_demand_Pa,active_air_kg,active_vapor_kg,air_in_kg,vapor_in_kg,moved_kg,"
            +"kinetic_J,mechanical_J,pressure_J,heat_J,gas_delta_J,flow_J,atmosphere_J,quadrature_J,fracture_J,contact_J,"
            +"implicit_J,impulse_Ns,momentum_Ns,momentum_error_Ns,balance_N,energy_error_J,air_error_kg,vapor_error_kg,"
            +"split_Pa,load_record_Pa,iterations");
    }
    static final Map<String,Law> LAWS=new LinkedHashMap<>();
    static {
        LAWS.put(CASE,new Law(1e-5,15000,1000,1,500,0));
        LAWS.put("unbonded",new Law(1e-5,0,0,1,500,0));
        LAWS.put("strong",new Law(1e-5,15000,300000,1,500,0));
        LAWS.put("stiff",new Law(1e-5,300000,300000,1,500,0));
        LAWS.put("soft",new Law(1e-5,1000,1000,1,500,0));
        LAWS.put("weak",new Law(1e-5,15000,100,1,500,0));
        LAWS.put("isolated",new Law(1e-5,15000,1000,1,0,0));
        LAWS.put("fast",new Law(1e-5,15000,1000,1,5000,0));
        LAWS.put("vent",new Law(1e-5,15000,1000,1,500,5000));
        LAWS.put("exposed",new Law(1e-5,15000,1000,1,500,5000));
        LAWS.put("partial",new Law(1e-5,15000,1000,.25,500,0));
        LAWS.put("zero",new Law(1e-5,15000,1000,0,500,0));
        LAWS.put("dt40",new Law(4e-5,15000,1000,1,500,0));
        LAWS.put("dt20",new Law(2e-5,15000,1000,1,500,0));
        LAWS.put("dt5",new Law(5e-6,15000,1000,1,500,0));
        LAWS.put("dt2p5",new Law(2.5e-6,15000,1000,1,500,0));
    }
    static double top(Piece p){return p.highM()+p.displacementM();}
    static double bottom(Piece p){return p.lowM()+p.displacementM();}
    void emit(String arm,int hz,String variant,AnnularBody a,AxialAssembly x,Report start,int ms,boolean detail){
        double t=a.seconds();var r=a.radiiM();var area=a.areasM2();var geo=a.geometry();
        var rings=a.read();var ps=x.pieces();var cs=x.pockets();var law=x.law();var z=x.report();
        int n=rings.size(),m=rings.getFirst().layers().size(),links=0;
        double[] pressure=new double[ps.size()],shear=pressure.clone(),tops=new double[n];
        boolean[] roof=new boolean[ps.size()];
        double base=0,displacement=0,speed=0,loaded=0,gas=0,weight=0,cross=0,capacity=0,active=0;
        for(int k=0;k<ps.size();k++) {
            var p=ps.get(k);base+=p.baseN();tops[p.ring()]=top(p);
            displacement=max(displacement,abs(p.displacementM()));speed=max(speed,abs(p.velocityMs()));
            roof[k]=k>0 && ps.get(k-1).ring()==p.ring();
            if(roof[k]) weight+=G*p.massKg();
        }
        for(var c:cs){
            int i=c.lower(),j=c.upper();double h=top(ps.get(i)),u=bottom(ps.get(j));
            double pr=x.pressurePa(c),f=(pr-101325)*c.areaM2();
            pressure[i]-=f;pressure[j]+=f;
            if(!roof[i]) {gas+=f;loaded+=c.areaM2();}
            active+=max(0,u-h)*c.areaM2();
            if(detail)row(chambers,arm,t,ms,ps.get(i).ring(),c.cell(),i,j,h,u,pr,c.areaM2(),f,c.contactN(),c.airKg(),c.vaporKg());
        }
        for(var e:x.ports())if(AxialAssembly.open(ps,cs.get(e.a()),cs.get(e.b()),e.sealM()))links++;
        for(var b:x.bonds()){
            double f=x.forceN(b);
            shear[b.left()]+=f; shear[b.right()]-=f;
            if(roof[b.left()]!=roof[b.right()]){
                cross+=roof[b.left()]?f:-f;
                if(!b.broken())capacity+=b.areaM2()*b.strengthPa();
            }
            if(detail)row(bridges,arm,t,ms,b.left(),b.right(),b.radiusM(),b.areaM2(),f/b.areaM2(),f,b.broken()?1:0);
        }
        int id=0;double depth=0,water=0,dry=0,contact=0,temperature=0,setting=0;
        for(int i=0;i<n;i++){
            depth+=area[i]*tops[i];
            for(int j=0;j<m;j++){
                var l=rings.get(i).layers().get(j);var g=geo.get(i).get(j);
                double dm=l.dryKg()+l.waterKg();
                water+=l.waterKg();dry+=l.dryKg();contact+=g.contactM2();
                temperature+=l.c()*dm;setting+=l.support()*dm;
                if(detail)for(int half=0;half<2;half++){
                    if(half==1 && g.gapHighM()>g.gapLowM()) id++;
                    var p=ps.get(id);double dz=p.displacementM();
                    row(sections,arm,t,ms,i,j,half,id,r[i],r[i+1],(half==0?l.lowM():g.gapHighM())+dz,
                        (half==0?g.gapLowM():l.highM())+dz,l.c(),l.waterKg()/dm,l.support(),dz,p.velocityMs(),
                        p.baseN(),pressure[id],shear[id],G*p.massKg());
                }
            }
            id++;
        }
        double du=z.gasEnergyJ()-start.gasEnergyJ(),de=z.energyJ()-start.energyJ();
        double error=de+du+z.lossJ()+z.ambientJ()+z.quadratureJ()-z.bathJ()-z.enthalpyJ();
        double ma=z.airKg()-z.inAirKg()-start.airKg(),mv=z.vaporKg()-z.inVaporKg()-start.vaporKg();
        double mom=z.momentumNs()-z.externalNs();
        if(!(abs(error)<1e-7 && abs(mom)<1e-9 && abs(ma)+abs(mv)<1e-13 && abs(dry+water-z.massKg())<1e-12))
            throw new AssertionError("Release ledger "+error+" "+mom+" "+ma+" "+mv);
        row(runs,arm,t,ms,n,m,hz,variant,law.dtS(),law.modulusPa(),law.strengthPa(),law.areaFraction(),
            law.exchangePerS(),law.ventPerS(),ConnectedStudy.depth(a),depth/ConnectedStudy.A,tops[0],tops[n-1],
            dry,water,temperature/z.massKg(),setting/z.massKg(),contact,active,links,ps.size(),loaded,gas,weight,cross,capacity,
            base,displacement,speed,x.bonds().size(),z.broken(),z.maxStressPa(),z.airKg(),z.vaporKg(),z.inAirKg(),
            z.inVaporKg(),z.trafficKg(),z.kineticJ(),de,z.pressureWorkJ(),z.bathJ(),du,z.enthalpyJ(),z.ambientJ(),
            z.quadratureJ(),z.fractureJ(),z.impactJ(),z.implicitJ(),z.externalNs(),z.momentumNs(),mom,z.worstBalanceN(),
            error,ma,mv,z.peakSplitPa(),z.peakEndPa(),z.sweeps());
    }
    void trial(String arm,int n,int m,int hz) {
        boolean full=n==4 && m==16 && hz==4;
        var recipe=ConnectedStudy.recipe(arm);var oven=ExpansionStudy.oven(recipe.oven());
        var a=ConnectedStudy.body(arm,SeparationStudy.tin(recipe,oven),n,m);
        oven.place("cup",false);
        for(int i=0;i<=1500*hz;i++){
            double t=i/(double)hz;
            boolean main=t==480||t==500||t==600||t==1200||t==1500;
            if(main || full && (t==0||t==120||t==160.5||t==165.75||t==555||t==577)){
                byte[] before=a.save();
                for(var entry:LAWS.entrySet()){
                    String v=entry.getKey();
                    if(!v.equals(CASE) && (!full||!main))continue;
                    var x=AxialAssembly.from(a,entry.getValue());var z=x.report();
                    int last=0;
                    var boundary=new AxialAssembly.Boundary(v.equals("exposed"),ExpansionStudy.CUP.rimM(),a.cavityLaw().sealM(),4096);
                    for(int ms:new int[]{0,1,5,10}){
                        if(t==1500 && (v.equals("zero")||v.equals(CASE))){
                            var audit=x.branch();
                            try {audit.advance((ms-last)*.001,new AxialAssembly.Boundary(false,0,0,512));}
                            catch(IllegalStateException ex){
                                if(!Arrays.equals(x.save(),audit.save()))throw new AssertionError("Partial update");
                                row(limits,arm,t,n,m,hz,v+"_512",ms,ex.getMessage());
                            }
                        }
                        try { x.advance((ms-last)*.001,boundary); }
                        catch(IllegalStateException ex){
                            row(limits,arm,t,n,m,hz,v,ms,ex.getMessage());
                            if(full && v.equals(CASE))throw ex;
                            break;
                        }
                        emit(arm,hz,v,a,x,z,ms,full && v.equals(CASE));
                        last=ms;
                    }
                }
                if(!Arrays.equals(a.save(),before))throw new AssertionError("Changed control");
            }
            if(i==1500*hz)break;
            oven.door(arm.equals("opened") && i>=480*hz && i<500*hz);
            a.step(1./hz,ExpansionStudy.ambient(oven.read(),i>=1200*hz));
            if(i<1200*hz)oven.advance(8/hz);
        }
        runs.flush();sections.flush();chambers.flush();bridges.flush();
        System.out.println(arm+" "+n+" "+m+" "+hz);
    }
    public static void main(String[] args)throws Exception {
        var study=new ReleaseStudy(Path.of(args[0]));
        for(int[] g:new int[][]{{4,16,4},{2,16,4},{8,16,4},{4,8,4},{4,32,4},{4,16,2},{4,16,8}})
            for(String a:List.of("closed","opened"))study.trial(a,g[0],g[1],g[2]);
        for(var w:List.of(study.sections,study.chambers,study.bridges,study.runs,study.limits)){
            w.close();if(w.checkError())throw new IOException("Truncated file");
        }
    }
}
