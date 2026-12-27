import java.nio.file.*;
import java.io.*;
import java.util.List;
import org.gastronomica.AxialAssembly;
import static org.gastronomica.AxialAssembly.*;
import static java.lang.StrictMath.*;

public final class MechanicsBench {
    static final double M=.02,A=.0001,V=1e-6,P=101325;
    static Piece body(int ring,double z,double shift) {return new Piece(ring,z,z+.01,M,1,shift,0,0);}
    static Pocket air(int lower,double area,double pressure) {
        return new Pocket(lower,lower+1,0,area,V,20,pressure*(V+.01*area)/(287.05*293.15),0,0);
    }
    static void check(PrintWriter w,String test,String unit,double dt,double value,double expected,double tolerance) {
        double error=abs(value-expected);
        if(!(error<=tolerance))throw new AssertionError(test+" "+error);
        ConnectedStudy.row(w,test,unit,dt,value,expected,error,tolerance);
    }
    public static void main(String[] args)throws Exception {
        try(var w=ConnectedStudy.writer(Path.of(args[0]),"bench","test,unit,dt_s,measured,target,abs_error,tolerance")){
            for(double h:new double[]{.0002,.0001,.00005,.000025}){
                var law=new Law(h,0,0,1,0,0);
                var free=AxialAssembly.create(law,List.of(body(0,.005,0)),List.of(),List.of(),List.of());
                free.advance(.01);
                check(w,"fall","m",h,free.pieces().getFirst().displacementM(),-G*.01*.01/2,G*.01*h/2+1e-13);
                free.advance(.04);
                check(w,"floor","N",h,free.pieces().getFirst().baseN(),M*G,1e-10);
                check(w,"settlement","J",h,free.report().lossJ(),M*G*.005,1e-10);
                var mount=new Bond(-1,0,false,0,A,200,10000,false);
                var held=AxialAssembly.create(law,List.of(body(0,.03,-M*G/200)),List.of(),List.of(mount),List.of());
                held.advance(.01);
                check(w,"support","N",h,-held.forceN(mount),M*G,1e-11);
                // A real stop and an isothermal piston under a known weight.
                var still=AxialAssembly.create(law,List.of(body(0,0,0),body(0,.02,0)),
                        List.of(air(0,A,P+M*G/A)),List.of(),List.of());
                still.advance(.01);
                check(w,"piston","m",h,still.pieces().getLast().displacementM(),0,1e-11);
                check(w,"resultant","N",h,still.pieces().getFirst().baseN(),2*M*G,1e-9);
                // Exact decay of two dry reservoirs held at the same temperature.
                var pair=AxialAssembly.create(new Law(h,0,0,0,100,0),
                        List.of(body(0,0,0),body(0,.02,0),body(1,0,0),body(1,.02,0)),
                        List.of(air(0,0,P+5000),air(2,0,P-5000)),List.of(),List.of(new Port(0,1,0)));
                var start=pair.report();pair.advance(.01);
                check(w,"equalisation","Pa",h,pair.pressurePa(pair.pockets().get(0))-pair.pressurePa(pair.pockets().get(1)),
                        10000/exp(1),1e-6);
                check(w,"air","kg",h,pair.report().gasKg(),start.gasKg(),1e-16);
                // At a known 0.01 m extension the left side takes +2 N. Gravity cancels in relative motion.
                for(boolean shear:List.of(false,true))for(int sign:List.of(-1,1)) {
                    var bond=new Bond(0,1,shear,.01,A,200,3e4,false);
                    var test=AxialAssembly.create(law,List.of(body(0,.06,0),body(1,.06,sign*.01)),
                            List.of(),List.of(bond),List.of());
                    test.advance(h);
                    check(w,(shear?"shear":"normal")+(sign>0?"_positive":"_negative"),"N",h,test.forceN(bond),
                            2*sign/(1+2*200*h*h/M),1e-11);
                    check(w,"pair_impulse","Ns",h,test.report().momentumNs(),-2*M*G*h,1e-12);
                }
                // Same air load on two pressure vessels differing only in tensile limit.
                for(double strength:new double[]{1,100000}){
                    var tie=new Bond(0,1,false,0,A,500,strength,false);
                    var cell=AxialAssembly.create(law,List.of(body(0,0,0),body(0,.02,0)),
                            List.of(air(0,A,P+2e4)),List.of(tie),List.of());
                    cell.advance(.01);
                    check(w,"rupture_"+(int)strength,"count",h,cell.report().broken(),strength==1?1:0,0);
                    check(w,"budget","J",h,cell.report().energyJ()+cell.report().lossJ(),cell.report().pressureWorkJ(),1e-9);
                }
            }
            if(w.checkError())throw new IOException("Benchmark write failed");
        }
    }
}
