import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.FilmChamber;
import org.gastronomica.WetChamber;
import static java.lang.StrictMath.*;
import static org.gastronomica.FilmChamber.*;
import static org.gastronomica.WetChamber.ATM;
import static org.gastronomica.WetChamber.RA;
import static org.gastronomica.WetChamber.ZERO;

/** Closed thermal modes, Phase IX limiting comparison, rejection and independent restart. */
public final class FilmBench {
    static void references(Path dir)throws IOException{
        FilmChamber start=FilmStudy.spec("probe");
        try(var out=ConnectedStudy.writer(dir,"bench","steps,gas_K,exact_gas_K,interface_K,exact_interface_K,"
                +"wall_K,exact_wall_K,max_error_K,isentrope_error_Pa")){
            for(int n:new int[]{25,50,100,200,400,800,1600}){
                double c=.02;
                var x=new FilmChamber(start.body(),new Film(c,c,1,1,0,0,0),new WetChamber.State(
                        c/(1006-RA),0,0,360,360,0,start.state().gapM(),0,0,0),330);
                var b=FilmStudy.spec("nominal").body();
                var none=new WetChamber.Tie(0,0);
                var piston=new FilmChamber(new Guides(b.areaM2(),b.deadM3(),b.restM(),.01,.01,FilmChamber.Support.FLOOR,
                        none,none,new WetChamber.Port(0,0,0,0,.001),300),new Film(c,c,0,0,0,0,0),
                        new WetChamber.State(150000*(b.deadM3()+b.areaM2()*b.restM())/(RA*370),
                                0,0,370,320,0,b.restM(),0,0,0),330);
                double firstVolume=piston.volumeM3();
                for(int i=0;i<n;i++){
                    x=x.step(.01/n,0).next();piston=piston.step(.001/n,0).next();
                }
                double amp=10*exp(-3*.01/c),tg=350+amp,ti=350-2*amp;
                double err=max(abs(x.interfaceK()-ti),max(abs(x.state().wallK()-tg),abs(x.state().fluidK()-tg)));
                double ref=150000*pow(firstVolume/piston.volumeM3(),1006/(1006-RA));
                FilmStudy.row(out,n,x.state().fluidK(),tg,x.interfaceK(),ti,x.state().wallK(),tg,
                        err,abs(piston.pressurePa()-ref));
            }
            if(out.checkError())throw new IOException("Truncated thermal benchmark");
        }
        try(var out=ConnectedStudy.writer(dir,"bridge","case,surface_JK,gas_WK,gas_C,interface_C,liquid_kg,gauge_Pa,steps,status")){
            for(String name:List.of("unchanged","isolated","flash")){
                WetChamber x=ChamberStudy.spec(ChamberStudy.SNAP,name,1000);
                for(int i=0;i<200;i++)x=x.step(.000005,0).next();
                FilmStudy.row(out,"ix_"+name,0,0,x.state().fluidK()-ZERO,x.state().fluidK()-ZERO,x.state().liquidKg(),x.pressurePa()-ATM,200,"ok");
            }
            for(double power:new double[]{0,.1,1,10,100,1000,10000,100000}){
                for(double capacity:new double[]{.05,.0001,.000001,1e-8}){
                    var x=new FilmChamber(start.body(),new Film(capacity,1,power,0,start.film().activeM2(),1,1),
                            start.state(),start.interfaceK());
                    int n=0;
                    String status="ok";
                    try{for(;n<200;n++)x=x.step(.000005,0).next();}
                    catch(IllegalStateException ex){status=ex.getMessage();}
                    FilmStudy.row(out,"x",capacity,power,x.state().fluidK()-ZERO,x.interfaceK()-ZERO,
                            x.state().liquidKg(),x.pressurePa()-ATM,n,status);
                }
            }
            if(out.checkError())throw new IOException("Truncated comparison");
        }
        var shock=FilmStudy.spec("cold_hot");
        var before=shock.save();
        try{
            shock.step(1,-350);
            throw new AssertionError("Unsupported cooling accepted");
        }catch(IllegalStateException ex){
            FilmStudy.require(Arrays.equals(before,shock.save()),"Mutated on rejection");
            Files.writeString(dir.resolve("rejection.txt"),"One second at -350 W. No mutation.\n"+ex.getMessage()+"\n",
                    StandardOpenOption.CREATE_NEW);
        }
    }

    public static void main(String[] args)throws Exception{
        Path dir=Path.of(args[1]),tmp=Path.of(args[2]);
        boolean create=args[0].equals("create");
        if(create)references(dir);
        try(var out=ConnectedStudy.writer(dir,create?"direct":"restarted","case,step,gas_C,interface_C,air_kg,"
                +"vapor_kg,liquid_kg,pressure_Pa,base_m,gap_m,mask")){
            for(String name:List.of("nominal","cold_face","probe","fast","wet_held","wet_thick","cold_hot")){
                int n=FilmStudy.cycle(name)?12000:2000,split=FilmStudy.cycle(name)?5000:100;
                var checkpoint=tmp.resolve("checkpoint-"+name);var end=tmp.resolve("terminal-"+name);
                var x=create?FilmStudy.spec(name):FilmChamber.restore(Files.readAllBytes(checkpoint));
                for(int i=create?0:split;i<n;i++){
                    if(i==split)Files.write(tmp.resolve(create?"checkpoint-"+name:"copy-"+name),x.save(),StandardOpenOption.CREATE_NEW);
                    x=x.step(FilmStudy.period(name)/n,FilmStudy.power(name,i,n)).next();
                    if(i==split||i+1==n){
                        var s=x.state();
                        FilmStudy.row(out,name,i+1,s.fluidK()-ZERO,x.interfaceK()-ZERO,s.airKg(),s.vaporKg(),
                                s.liquidKg(),x.pressurePa(),s.baseM(),s.gapM(),s.broken());
                    }
                }
                if(create)Files.write(end,x.save(),StandardOpenOption.CREATE_NEW);
                else{
                    FilmStudy.require(Arrays.equals(Files.readAllBytes(checkpoint),Files.readAllBytes(tmp.resolve("copy-"+name))),
                            "Restore changed state");
                    FilmStudy.require(Arrays.equals(Files.readAllBytes(end),x.save()),"Continuation changed state");
                }
            }
            if(out.checkError())throw new IOException("Truncated restart log");
        }
    }
}
