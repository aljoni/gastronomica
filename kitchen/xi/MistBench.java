import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.MistChamber;
import static org.gastronomica.WetChamber.ZERO;


/** Inherited limiting paths, rejection and independent restart. */
public final class MistBench {
    static void references(Path dir)throws IOException{
        // One inherited chamber with suspended condensation at gas temperature
        // should approach the Phase IX common-temperature solution. No mist
        // should recover the Phase X surface-only trajectories exactly.
        try(var out=ConnectedStudy.writer(dir,"controls","case,step,reference_Pa,candidate_Pa,gas_difference_K,"
                +"liquid_difference_kg,gap_difference_m,base_difference_m")){
            for(String name:List.of("probe_frozen","probe_mist")){
                var wet=ChamberStudy.spec(ChamberStudy.SNAP,name.equals("probe_mist")?"isolated":"unchanged",1000);
                var x=MistStudy.spec(name);
                for(int i=1;i<=2000;i++){
                    x=x.step(5e-6,0).next();wet=wet.step(5e-6,0).next();
                    if(i==1||i==200||i==2000){
                        MistStudy.row(out,name,i,wet.pressurePa(),x.pressurePa(),
                                x.state().fluidK()-wet.state().fluidK(),x.mistKg()-wet.state().liquidKg(),
                                x.state().gapM()-wet.state().gapM(),x.state().baseM()-wet.state().baseM());
                    }
                }
            }
            for(String name:List.of("nominal","probe_surface","cold_surface","cycle_surface")){
                var y=FilmStudy.spec(switch(name){
                    case "probe_surface"->"probe_insulated";
                    case "cold_surface"->"cold_face";
                    case "cycle_surface"->"cold_hot";
                    default->"nominal";
                });
                var x=MistStudy.spec(name);
                int steps=MistStudy.cycle(name)?12000:2000;
                double dt=MistStudy.period(name)/steps;
                for(int i=1;i<=steps;i++){
                    double power=MistStudy.power(name,i-1,steps);
                    x=x.step(dt,power).next();y=y.step(dt,power).next();
                    MistStudy.require(x.state().equals(y.state())&&x.interfaceK()==y.interfaceK()&&
                            x.mistKg()==0,"Surface-only control changed");
                    if(i==1||i==200||i==steps){
                        MistStudy.row(out,name,i,y.pressurePa(),x.pressurePa(),
                                x.state().fluidK()-y.state().fluidK(),x.state().liquidKg()-y.state().liquidKg(),
                                x.state().gapM()-y.state().gapM(),x.state().baseM()-y.state().baseM());
                    }
                }
            }
            if(out.checkError())throw new IOException("Truncated control comparison");
        }
        var shock=MistStudy.spec("cycle_both");
        var before=shock.save();
        try{
            shock.step(1,-350);
            throw new AssertionError("Unsupported cooling accepted");
        }catch(IllegalStateException ex){
            MistStudy.require(Arrays.equals(before,shock.save()),"Mutated on rejection");
            Files.writeString(dir.resolve("rejection.txt"),"One second at -350 W. No mutation.\n"+ex.getMessage()+"\n",
                    StandardOpenOption.CREATE_NEW);
        }
    }

    public static void main(String[] args)throws Exception{
        Path dir=Path.of(args[1]),tmp=Path.of(args[2]);
        boolean create=args[0].equals("create");
        if(create)references(dir);
        try(var out=ConnectedStudy.writer(dir,create?"direct":"restarted","case,step,gas_C,interface_C,air_kg,"
                +"vapor_kg,liquid_kg,pressure_Pa,base_m,gap_m,mask,mist_kg")){
            for(String name:List.of("nominal","probe_both","probe_mist","both","cold_both","open","held","strong","cycle_both")){
                int n=MistStudy.cycle(name)?12000:2000,split=MistStudy.cycle(name)?5000:100;
                var checkpoint=tmp.resolve("checkpoint-"+name);var end=tmp.resolve("terminal-"+name);
                var x=create?MistStudy.spec(name):MistChamber.restore(Files.readAllBytes(checkpoint));
                for(int i=create?0:split;i<n;i++){
                    if(i==split)Files.write(tmp.resolve(create?"checkpoint-"+name:"copy-"+name),x.save(),StandardOpenOption.CREATE_NEW);
                    x=x.step(MistStudy.period(name)/n,MistStudy.power(name,i,n)).next();
                    if(i==split||i+1==n){
                        var s=x.state();
                        MistStudy.row(out,name,i+1,s.fluidK()-ZERO,x.interfaceK()-ZERO,s.airKg(),s.vaporKg(),
                                s.liquidKg(),x.pressurePa(),s.baseM(),s.gapM(),s.broken(),x.mistKg());
                    }
                }
                if(create)Files.write(end,x.save(),StandardOpenOption.CREATE_NEW);
                else{
                    MistStudy.require(Arrays.equals(Files.readAllBytes(checkpoint),Files.readAllBytes(tmp.resolve("copy-"+name))),
                            "Restore changed state");
                    MistStudy.require(Arrays.equals(Files.readAllBytes(end),x.save()),"Continuation changed state");
                }
            }
            if(out.checkError())throw new IOException("Truncated restart log");
        }
    }
}
