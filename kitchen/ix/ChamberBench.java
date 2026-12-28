import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.gastronomica.WetChamber;
import static java.lang.StrictMath.*;
import static org.gastronomica.WetChamber.*;

/** Closed-form references, contact challenge and checkpoint continuation in a second JVM. */
public final class ChamberBench {
    private static final double A=.001,B=1e-5,M=.01,G=9.80665;
    private static final Tie NONE=new Tie(0,0);
    private static final Port CLOSED=new Port(0,0,0,0,.001);
    private static WetChamber dry(double m,double t,double wall,double h,double gap,double speed,boolean fixed){
        return new WetChamber(new Law(A,B,gap,M,M,fixed,NONE,NONE,CLOSED,.002,1,h,320,Phase.FROZEN,0),
                new State(m,0,0,t,wall,0,gap,0,speed,0));
    }
    private static void sample(PrintWriter out,String name,int n,double answer,double expected){
        ChamberStudy.row(out,name,n,answer,expected,abs(answer-expected));
    }
    private static void convergence(Path dir)throws IOException{
        try(var out=ConnectedStudy.writer(dir,"bench","test,steps,computed,reference,error")){
            for(int n:new int[]{25,50,100,200,400,800,1600}){
                double m=1e-5,c=m*(1006-RA),te=(310*c+370)/(c+1),duration=.05;
                var pair=dry(m,310,370,100,0,0,true);
                var piston=dry(150000*2*B/(RA*370),370,315,0,.01,0,false);
                for(int i=0;i<n;i++){
                    pair=pair.step(duration/n,0).next();
                    piston=piston.step(.001/n,0).next();
                }
                double exact=te+(310-te)*exp(-duration*100*.002*(1/c+1));
                sample(out,"finite_wall_K",n,pair.state().fluidK(),exact);
                sample(out,"isentropic_Pa",n,piston.pressurePa(),150000*pow(2*B/piston.volumeM3(),1006/(1006-RA)));
            }
            var x=ChamberStudy.spec(ChamberStudy.SNAP,"cold_hot",1000);
            var before=x.save();
            try{
                x.step(1,-350);
                throw new AssertionError("Overcooling accepted");
            }catch(IllegalArgumentException|IllegalStateException ex){
                if(!Arrays.equals(before,x.save()))throw new AssertionError("Overcooling partly committed");
                Files.writeString(dir.resolve("rejection.txt"),"One second at -350 W outside liquid model. No state change.\n"
                        +ex.getClass().getSimpleName()+" "+ex.getMessage()+"\n",StandardOpenOption.CREATE_NEW);
            }
            if(out.checkError())throw new IOException("Truncated benchmarks");
        }
        try(var out=ConnectedStudy.writer(dir,"impact","gas_kg,step,pressure_Pa,gap_m,lid_ms,floor_N,contact_N,error_J")){
            for(double m:new double[]{9e-6,1.2e-5}){
                var x=dry(m,350,350,0,.00001,-2,false);
                for(int i=1;i<=4;i++){
                    var z=x.step(.00001,0);
                    var y=z.next();
                    ChamberStudy.row(out,m,i,y.pressurePa(),y.state().gapM(),y.state().upperMs(),z.floorN(),z.contactN(),
                            y.energyJ()-x.energyJ()+z.ambientJ()+z.implicitJ()+z.impactJ());
                    x=y;
                }
            }
            if(out.checkError())throw new IOException("Truncated impacts");
        }
    }
    public static void main(String[] args)throws Exception{
        Path dir=Path.of(args[1]),tmp=Path.of(args[2]);
        boolean create=args[0].equals("create");
        String name=create?"direct":"restarted";
        if(create)convergence(dir);
        try(var out=ConnectedStudy.writer(dir,name,"case,step,air_kg,vapor_kg,liquid_kg,pressure_Pa,mask,base_m,gap_m")){
            for(String mode:List.of("finite","fast","frozen","sealed","equilibrium","cold_hot")){
                boolean cycle=mode.equals("cold_hot");
                var x=ChamberStudy.spec(cycle?ChamberStudy.SNAP:ChamberStudy.START,mode,1000);
                var checkpoint=tmp.resolve("checkpoint-"+mode);
                int n=cycle?12000:2000,split=cycle?5000:100;
                if(!create)x=WetChamber.restore(Files.readAllBytes(checkpoint));
                for(int i=create?0:split;i<n;i++){
                    if(create&&i==split)Files.write(checkpoint,x.save(),StandardOpenOption.CREATE_NEW);
                    x=x.step((cycle?1.2:.01)/n,cycle?(i<5000?-350:350):0).next();
                    if(i==split||i+1==n){
                        var s=x.state();
                        ChamberStudy.row(out,mode,i+1,s.airKg(),s.vaporKg(),s.liquidKg(),x.pressurePa(),s.broken(),s.baseM(),s.gapM());
                    }
                }
                var last=tmp.resolve("terminal-"+mode);
                if(create)Files.write(last,x.save(),StandardOpenOption.CREATE_NEW);
                else ChamberStudy.check(Arrays.equals(Files.readAllBytes(last),x.save()),"New process differs "+mode);
            }
            if(out.checkError())throw new IOException("Truncated continuation");
        }
        if(!create&&Files.mismatch(dir.resolve("direct.csv"),dir.resolve("restarted.csv"))!=-1)
            throw new AssertionError("Continuation observations");
    }
}
