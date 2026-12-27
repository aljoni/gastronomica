import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.*;
import static org.gastronomica.AxialAssembly.*;
import static java.lang.StrictMath.*;

/** Resolve detachment independently from emergence above the cooking vessel. */
public final class LoadPath {
    static final double P0=101325;
    static final double RIM=ExpansionStudy.CUP.rimM();
    // A material index is independent of which piece happens to be highest.
    static boolean[] path(AxialAssembly x){
        var pieces=x.pieces();boolean[] seen=new boolean[pieces.size()];
        for(int i=0;i<pieces.size();i++)seen[i]=i==0 || pieces.get(i-1).ring()!=pieces.get(i).ring();
        for(int pass=0;pass<seen.length;pass++)
            for(var b:x.bonds())if(!b.broken())seen[b.left()]=seen[b.right()]=seen[b.left()]||seen[b.right()];
        return seen;
    }
    static void record(PrintWriter out,String test,AxialAssembly x,Report start,int index){
        var p=x.pieces();var b=x.bonds();var pockets=x.pockets();
        boolean[] connected=new boolean[p.size()],root=new boolean[p.size()];
        double[] side=new double[p.size()];
        int grounded=0,ports=0;
        for(int i=0;i<p.size();i++){
            var y=p.get(i);
            connected[i]=y.lowM()+y.displacementM()<=1e-10;
            root[i]=y.baseN()>1e-8;
            if(root[i])grounded++;
        }
        for(int pass=0;pass<p.size();pass++){
            for(var e:b) if(!e.broken()){
                connected[e.left()]=connected[e.right()]=connected[e.left()]||connected[e.right()];
                root[e.left()]=root[e.right()]=root[e.left()]||root[e.right()];
            }
            for(var c:pockets)if(c.contactN()>1e-8 && root[c.lower()])root[c.upper()]=true;
        }
        for(var e:b){
            side[e.left()]+=x.forceN(e);side[e.right()]-=x.forceN(e);
        }
        for(var port:x.ports())if(AxialAssembly.open(p,pockets.get(port.a()),pockets.get(port.b()),port.sealM()))ports++;
        double top=0,above=0,lost=0,noPath=0,grav=0,extension=0;
        int high=-1;
        for(int i=0;i<p.size();i++) {
            var y=p.get(i);double h=y.highM()+y.displacementM();
            if(h>top){top=h;high=i;}
            if(!connected[i])lost+=y.massKg();
            if(!root[i])noPath+=y.massKg();
            grav+=G*y.massKg()*y.displacementM();
            above+=y.massKg()*min(1,max(0,h-RIM)/(y.highM()-y.lowM()));
        }
        var leader=p.get(high);
        int center=0;double lift=0,aperture=0,totalArea=0;
        var attached=path(x);
        for(int k=0;k<p.size();k++){
            var y=p.get(k);
            if(y.ring()==0 && y.massKg()>p.get(center).massKg())center=k;
        }
        for(var c:pockets){
            var upper=p.get(c.upper());var lower=p.get(c.lower());
            aperture+=c.areaM2()*(upper.displacementM()-lower.displacementM());
            if(c.lower()==0 || lower.ring()!=p.get(c.lower()-1).ring()) {
                totalArea+=c.areaM2();lift+=c.areaM2()*lower.displacementM();
            }
        }
        double peakP=0,lowestT=5000,force=0,volume=0;
        for(var c:pockets){
            double gauge=x.pressurePa(c)-P0;
            if(c.lower()==high)force-=gauge*c.areaM2();
            if(c.upper()==high)force+=gauge*c.areaM2();
            peakP=max(peakP,gauge);lowestT=min(lowestT,c.tempC());
            volume+=c.deadM3()+max(0,p.get(c.upper()).lowM()+p.get(c.upper()).displacementM()
                -p.get(c.lower()).highM()-p.get(c.lower()).displacementM())*c.areaM2();
        }
        for(var e:b)if(!e.broken())extension=max(extension,abs(x.forceN(e))/e.stiffnessNm());
        var z=x.report();
        double delta=z.gasEnergyJ()-start.gasEnergyJ();
        if(!(abs(z.energyJ()+delta+z.lossJ()+z.quadratureJ()+z.ambientJ()-z.enthalpyJ()-z.bathJ())<1e-7 &&
                abs(z.inAirKg()-z.airKg()+start.airKg())<1e-13 && abs(z.inVaporKg()-z.vaporKg()+start.vaporKg())<1e-13 &&
                abs(z.externalNs()-z.momentumNs())<1e-9))throw new AssertionError("Unbalanced release");
        ConnectedStudy.row(out,test,index,x.seconds(),high,top,top-RIM,leader.displacementM(),leader.velocityMs(),
                connected[high]?1:0,root[high]?1:0,grounded,lost,noPath,above,force,side[high],extension,z.broken(),
                ports,peakP,lowestT,volume,z.trafficKg(),z.inAirKg(),z.inVaporKg(),z.kineticJ(),grav,z.energyJ()-grav-z.kineticJ(),
                z.pressureWorkJ(),z.ambientJ(),z.bathJ(),delta,z.enthalpyJ(),z.lossJ(),z.quadratureJ(),z.peakEndPa(),
                center,attached[center]?1:0,p.get(center).displacementM(),p.get(center).velocityMs(),totalArea,lift,aperture);
    }
    public static void main(String[] args)throws Exception {
        var p=Path.of(args[0]);var study=new ReleaseStudy(p.resolve("alternatives"));
        var recipe=ConnectedStudy.recipe("closed");var oven=ExpansionStudy.oven(recipe.oven());
        var a=ConnectedStudy.body("closed",SeparationStudy.tin(recipe,oven));oven.place("cup",false);
        for(int j=0;j<4800;j++){
            a.step(.25,ExpansionStudy.ambient(oven.read(),false));oven.advance(2);
        }
        try(var w=ReleaseStudy.writer(p,"paths","variant,step,s,leader,top_m,above_rim_m,lift_m,speed_ms,bonded_to_floor_touching,possible_reaction_path,base_reactions,unbonded_from_floor_kg,no_reaction_path_kg,above_rim_proxy_kg,leader_pressure_N,leader_shear_N,max_intact_slip_m,broken,links,positive_gauge_Pa,coldest_gas_C,volume_m3,traffic_kg,air_in_kg,vapor_in_kg,kinetic_J,gravity_J,elastic_J,gauge_J,ambient_J,bath_J,gas_delta_J,enthalpy_J,loss_J,quadrature_J,load_error_Pa,central_id,central_to_base_bond,central_lift_m,central_velocity_ms,projected_m2,base_sweep_m3,gap_sweep_m3")){
            for(String test:"nominal exposed vent stiff zero isolated insulated partial unbonded dt40 dt20 dt5 dt2p5".split(" ")){
                boolean iso=test.equals("insulated");
                var law=ReleaseStudy.LAWS.get(iso?"isolated":test);
                var boundary=new AxialAssembly.Boundary(test.equals("exposed"),RIM,a.cavityLaw().sealM(),4096,iso);
                var x=AxialAssembly.from(a,law);var initial=x.report();
                boolean render=List.of("nominal","vent","exposed","stiff","zero").contains(test);
                if(test.equals("nominal"))study.emit(test,4,test,a,x,initial,0,true);
                int n=(int)round(.01/law.dtS());
                int breaks=-1,links=-1;boolean above=false;
                for(int i=0;i<=n;i++){
                    if(i>0)x.advance(law.dtS(),boundary);
                    int count=x.report().broken(),num=0;boolean over=false;
                    var pieces=x.pieces();var cells=x.pockets();
                    for(var q:pieces)if(q.highM()+q.displacementM()>RIM)over=true;
                    for(var e:x.ports())if(AxialAssembly.open(pieces,cells.get(e.a()),cells.get(e.b()),e.sealM()))num++;
                    if(count!=breaks || num!=links || over!=above || i%(max(1,n/100))==0 || i==n)
                        record(w,test,x,initial,i);
                    breaks=count;links=num;above=over;
                }
                study.emit(test,4,test,a,x,initial,10,render);
            }
            if(w.checkError())throw new IOException("Load path output");
        }
        for(var w:List.of(study.sections,study.chambers,study.bridges,study.runs,study.limits)){
            w.close();if(w.checkError())throw new IOException("Output truncated");
        }
    }
}
