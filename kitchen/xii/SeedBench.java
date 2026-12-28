import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.SeededChamber;
import org.gastronomica.FilmChamber;
import org.gastronomica.MistChamber;
import static org.gastronomica.SeededChamber.*;
import static org.gastronomica.WetChamber.ATM;
import static org.gastronomica.WetChamber.ZERO;
import static java.lang.StrictMath.*;

/** Clamped limits, exact parameter symmetries and separate-process checkpoint tests. */
public final class SeedBench {
    static void require(boolean ok,String msg){SeedStudy.require(ok,msg);}
    static void row(PrintWriter f,Object... values){SeedStudy.row(f,values);}
    static SeededChamber bare(){
        var x=SeedStudy.spec("fixed_common");
        var c=x.chamber();var f=c.film();
        var disabled=new FilmChamber.Film(f.surfaceJK(),f.wallJK(),0,0,0,0,0);
        return new SeededChamber(new FilmChamber(c.body(),disabled,c.state(),c.interfaceK()),x.cloud(),x.waterKg(),x.dropK());
    }
    static void limits(Path dir)throws IOException{
        try(var out=ConnectedStudy.writer(dir,"controls","case,step,pressure_Pa,original_Pa,temperature_K,"
                +"original_K,mist_kg,original_kg")){
            var x=bare();var c=x.chamber();
            var original=new MistChamber(c.body(),c.film(),c.state(),c.interfaceK(),
                    new MistChamber.Suspension(x.activeM2(),x.cloud().speedMs(),0),x.waterKg());
            var none=SeedStudy.spec("no_seed");
            var dry=none.chamber();
            var a=SeedStudy.spec("closed");var twin=SeedStudy.spec("twin");
            var area=SeedStudy.spec("cloud_area");var speed=SeedStudy.spec("cloud_speed");
            var film=SeedStudy.spec("surface_area");var transfer=SeedStudy.spec("surface_speed");
            for(int j=1;j<=2000;j++){
                x=x.step(5e-6,0,Order.CLOUD_FIRST).next();
                original=original.step(5e-6,0).next();
                none=none.step(5e-6,0,Order.CLOUD_FIRST).next();dry=dry.step(5e-6,0).next();
                require(dry.equals(none.chamber()),"No-seed limit");
                require(abs(x.chamber().pressurePa()-original.pressurePa())<1e-5,"Shared temperature control");
                require(abs(x.waterKg()-original.mistKg())<1e-15,"Shared inventory control");
                a=a.step(5e-6,0,Order.CLOUD_FIRST).next();twin=twin.step(5e-6,0,Order.CLOUD_FIRST).next();
                area=area.step(5e-6,0,Order.CLOUD_FIRST).next();speed=speed.step(5e-6,0,Order.CLOUD_FIRST).next();
                film=film.step(5e-6,0,Order.CLOUD_FIRST).next();transfer=transfer.step(5e-6,0,Order.CLOUD_FIRST).next();
                require(a.chamber().equals(twin.chamber())&&a.waterKg()==twin.waterKg()&&a.dropK()==twin.dropK()
                        &&twin.radiusM()==2*a.radiusM(),"Scaled count symmetry");
                require(area.chamber().equals(speed.chamber())&&area.waterKg()==speed.waterKg()&&area.dropK()==speed.dropK(),"Drop product");
                require(film.chamber().state().equals(transfer.chamber().state())&&film.waterKg()==transfer.waterKg()
                        &&film.dropK()==transfer.dropK()&&film.chamber().interfaceK()==transfer.chamber().interfaceK(),"Film product");
                if(j==1||j==200||j==2000){
                    row(out,"common_limit",j,x.chamber().pressurePa(),original.pressurePa(),x.dropK(),
                            original.state().fluidK(),x.waterKg(),original.mistKg());
                    row(out,"surface_limit",j,dry.pressurePa(),none.chamber().pressurePa(),dry.state().fluidK(),
                            none.chamber().state().fluidK(),0,none.waterKg());
                    row(out,"radius_twin",j,a.chamber().pressurePa(),twin.chamber().pressurePa(),a.dropK(),twin.dropK(),
                            a.waterKg(),twin.waterKg());
                }
            }
            if(out.checkError())throw new IOException("Controls truncated");
        }
        try(var out=ConnectedStudy.writer(dir,"exchange","dt_s,gas0_K,drop0_K,vapor0_kg,water0_kg,air_kg,volume_m3,"
                +"conductance_WK,active_m2,speed_ms,gas_K,drop_K,transfer_kg,phase_J,heat_J")){
            for(String name:List.of("closed","fast","insulated","cool_seed","small_seed","release","hot")){
                var a=SeedStudy.spec(name);
                for(double dt:new double[]{1e-7,2.5e-6,4e-5}){
                    var e=a.exchange(dt);var b=e.next();var c=a.chamber();var s=c.state();
                    row(out,dt,s.fluidK(),a.dropK(),s.vaporKg(),a.waterKg(),s.airKg(),c.volumeM3(),
                            e.conductanceWK(),e.areaM2(),a.cloud().speedMs(),b.chamber().state().fluidK(),
                            b.dropK(),e.phaseKg(),e.phaseJ(),e.heatJ());
                }
            }
            if(out.checkError())throw new IOException("Samples truncated");
        }
        var x=SeedStudy.spec("closed");var snapshot=x.save();
        try{
            x.step(1,-1e6,Order.CLOUD_FIRST);
            throw new AssertionError("Invalid step accepted");
        }catch(IllegalStateException ex){
            require(Arrays.equals(snapshot,x.save()),"Mutated on rejection");
            Files.writeString(dir.resolve("rejection.txt"),"One second at -1 MW. No mutation.\n"+ex.getMessage()+"\n",StandardOpenOption.CREATE_NEW);
        }
    }
    static SeedStudy.Run follow(String name,int steps,double factor){
        var trial=SeedStudy.build(name,"film_speed",factor);
        var r=new SeedStudy.Run(trial,.01/steps,Order.CLOUD_FIRST);
        for(int i=0;i<steps/10;i++)r.advance();
        return r;
    }
    /** Deliberately underdetermined synthetic inverse problem. Never use physical observations. */
    static void alias(Path dir)throws IOException{
        try(var out=ConnectedStudy.writer(dir,"alias","model,steps,film_multiplier,ms,gauge_Pa,gas_C,"
                +"film_C,drop_C,drop_mg,film_mg,air_in_mg,vapor_out_mg")){
            for(int n:new int[]{4000,16000}){
                var target=follow("leak",n,1).pm;
                double lo=0,hi=1;
                require(follow("leak_film",n,lo).pm>target&&follow("leak_film",n,hi).pm<target,"Missing synthetic bracket");
                for(int k=0;k<36;k++){
                    double q=.5*(lo+hi);
                    if(follow("leak_film",n,q).pm>target)lo=q;else hi=q;
                }
                for(String name:List.of("leak","leak_film")){
                    double multiplier=name.equals("leak")?1:.5*(lo+hi);
                    var r=new SeedStudy.Run(SeedStudy.build(name,"film_speed",multiplier),.01/n,Order.CLOUD_FIRST);
                    for(int j=1;j<=n;j++){
                        r.advance();
                        if(j==n/10)require(abs(r.pm-target)<1e-5,"Synthetic inverse mismatch");
                        if(j==n/200||j==n/100||j==n/40||j==n/20||j==n/10||j==n/5||j==n/2||j==n){
                            var x=r.x;var y=x.chamber();var s=y.state();
                            row(out,name,n,multiplier,1e3*j*r.dt,y.pressurePa()-ATM,s.fluidK()-ZERO,y.interfaceK()-ZERO,
                                    x.dropK()-ZERO,1e6*x.waterKg(),1e6*s.liquidKg(),1e6*r.in,1e6*r.vout);
                        }
                    }
                }
            }
            if(out.checkError())throw new IOException("Synthetic inverse truncated");
        }
    }

    public static void main(String[] args)throws Exception{
        Path dir=Path.of(args[1]),tmp=Path.of(args[2]);
        boolean create=args[0].equals("create");
        if(create){limits(dir);alias(dir);}
        try(var out=ConnectedStudy.writer(dir,create?"direct":"restarted","case,order,step,gauge_Pa,gas_C,film_C,"
                +"drop_C,drop_kg,vapor_kg,liquid_kg,base_m,gap_m,broken,energy_J")){
            for(String name:List.of("closed","common","insulated","leak","release","wide","held","strong"))
                for(Order order:Order.values()){
                    int split=200;
                    String id=name+"_"+order;
                    var mid=tmp.resolve("mid-"+id);var end=tmp.resolve("end-"+id);
                    var x=create?SeedStudy.spec(name):SeededChamber.restore(Files.readAllBytes(mid));
                    if(!create)require(Arrays.equals(x.save(),Files.readAllBytes(mid)),"Altered snapshot");
                    for(int j=create?0:split;j<4000;j++){
                        if(j==split&&create)Files.write(mid,x.save(),StandardOpenOption.CREATE_NEW);
                        x=x.step(2.5e-6,0,order).next();
                        if(j==split||j==3999){
                            var c=x.chamber();var s=c.state();
                            row(out,name,order,j+1,c.pressurePa()-ATM,s.fluidK()-ZERO,c.interfaceK()-ZERO,
                                    x.dropK()-ZERO,x.waterKg(),s.vaporKg(),s.liquidKg(),s.baseM(),s.gapM(),s.broken(),x.energyJ());
                        }
                    }
                    if(create)Files.write(end,x.save(),StandardOpenOption.CREATE_NEW);
                    else require(Arrays.equals(x.save(),Files.readAllBytes(end)),"Reproduction mismatch");
                }
            if(out.checkError())throw new IOException("Restart log truncated");
        }
    }
}
