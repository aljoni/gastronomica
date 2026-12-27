import java.io.*;
import java.util.List;
import java.nio.file.Path;
import org.gastronomica.ThermoAssembly;
import static org.gastronomica.ThermoAssembly.*;
import static java.lang.StrictMath.*;

/** Closed-form limits with no adjustable parameter fitted to the release. */
public final class CouplingBench {
    static final double P=101325,R=287.05,CP=1006,CV=CP-R,GAMMA=CP/CV,K=273.15;
    static final double A=.0001,V=1e-6,M=.02,C=.003,T=60,ROOM=20,DURATION=.01;
    static final Boundary ALL=new Boundary(false,.03,0,4096,ROOM);
    static final Boundary COVER=new Boundary(true,.03,0,4096,ROOM);
    static Piece piece(int ring,double z){return new Piece(ring,z,z+.01,M,1,0,0,0);}
    static Pocket dry(int id,double pressure,double area,double wall){
        return new Pocket(id,id+1,0,area,V,T,pressure*(V+.01*area)/(R*(T+K)),0,0,wall,C,2*A,0,0);
    }
    static ThermoAssembly one(Law law,double pressure,double area,double wall){
        return ThermoAssembly.create(law,List.of(piece(0,0),piece(0,.02)),List.of(dry(0,pressure,area,wall)),List.of(),List.of());
    }
    static void check(PrintWriter w,String test,String unit,double dt,double y,double goal,double tolerance){
        if(!(abs(y-goal)<=tolerance))throw new AssertionError(test+" "+y+" expected "+goal);
        ConnectedStudy.row(w,test,unit,dt,y,goal,abs(y-goal),tolerance);
    }
    static void trial(PrintWriter w,double dt){
        var heat=one(new Law(dt,0,0,0,0,0,200),P,0,100);
        double capacity=CV*heat.pockets().getFirst().airKg();
        double q=40*(-expm1(-DURATION*200*2*A*(1/C+1/capacity)))/(1/C+1/capacity);
        var start=heat.report();
        heat.advance(DURATION,ALL);
        var face=heat.pockets().getFirst();
        check(w,"gas_warming","C",dt,face.tempC(),T+q/capacity,1e-8);
        check(w,"wall_cooling","C",dt,face.wallC(),100-q/C,1e-8);
        check(w,"finite_heat","J",dt,heat.report().heatJ(),q,1e-10);
        check(w,"wall_loss","J",dt,start.wallJ()-heat.report().wallJ(),q,1e-10);

        var vent=new Law(dt,0,0,0,0,100,0);
        for(int sign:new int[]{-1,1}){
            double p=P+sign*5000,after=P+sign*5000/exp(1);
            var gas=one(vent,p,0,T);
            double mass=gas.report().airKg();
            gas.advance(DURATION,ALL);
            var c=gas.pockets().getFirst();
            check(w,sign>0?"blowdown":"refill","Pa",dt,gas.pressurePa(c),after,1e-5);
            if(sign>0){
                check(w,"isentropic_temp","C",dt,c.tempC(),(T+K)*pow(after/p,R/CP)-K,1e-8);
                check(w,"isentropic_mass","kg",dt,c.airKg(),mass*pow(after/p,1/GAMMA),1e-16);
            } else {
                double dm=(after-p)*V/(GAMMA*R*(ROOM+K));
                check(w,"air_gain","kg",dt,c.airKg()-mass,dm,1e-16);
                check(w,"air_enthalpy","J",dt,gas.report().enthalpyJ(),CP*ROOM*dm,1e-10);
            }
            var blocked=one(vent,p,0,T);blocked.advance(DURATION,COVER);
            check(w,"covered_"+sign,"Pa",dt,blocked.pressurePa(blocked.pockets().getFirst()),p,1e-6);
        }
        var pair=ThermoAssembly.create(new Law(dt,0,0,0,100,0,0),
                List.of(piece(0,0),piece(0,.02),piece(1,0),piece(1,.02)),
                List.of(dry(0,P+5000,0,T),dry(2,P-5000,0,T)),List.of(),List.of(new Port(0,1,0)));
        var before=pair.report();pair.advance(DURATION,ALL);
        check(w,"paired_decay","Pa",dt,pair.pressurePa(pair.pockets().get(0))-pair.pressurePa(pair.pockets().get(1)),10000/exp(1),1e-5);
        check(w,"paired_mass","kg",dt,pair.report().airKg(),before.airKg(),1e-16);
        check(w,"paired_energy","J",dt,pair.report().gasEnergyJ(),before.gasEnergyJ(),1e-10);

        // A 10 mm opening ends 5 mm above the rim. A 1 mm threshold leaves 4 mm.
        var partial=one(vent,P+5000,0,T);
        partial.advance(dt,new Boundary(true,.015,.001,4096,ROOM));
        check(w,"exposed_fraction","fraction",dt,partial.pockets().getFirst().leak(),.4,1e-12);
        check(w,"exposed_outflow","Pa",dt,partial.pressurePa(partial.pockets().getFirst()),P+5000*exp(-40*dt),1e-6);
        // With the slit covered, an already failed flank is the only possible route.
        for(boolean allowed:List.of(false,true)){
            var broken=new Bond(1,2,true,.01,A,200,1000,true);
            var side=ThermoAssembly.create(vent,List.of(piece(0,0),piece(0,.02),piece(1,.02)),
                List.of(dry(0,P+5000,0,T)),List.of(broken),List.of());
            side.advance(dt,new Boundary(true,.03,.001,4096,ROOM,allowed));
            check(w,allowed?"ruptured_flank":"blocked_flank","Pa",dt,side.pressurePa(side.pockets().getFirst()),
                P+5000*exp(allowed?-90*dt:0),1e-6);
        }
        var law=new Law(dt,0,0,1,0,0,0);
        var balance=one(law,P+M*G/A,A,T);
        balance.advance(DURATION,ALL);
        check(w,"piston_equilibrium","m",dt,balance.pieces().getLast().displacementM(),0,1e-11);
        check(w,"supported_weight","N",dt,balance.pieces().getFirst().baseN(),2*M*G,1e-8);
        var piston=one(law,P+2e4,A,T);
        var initial=piston.report();piston.advance(DURATION,ALL);
        double v0=V+A*.01,v1=v0+A*(piston.pieces().getLast().displacementM()-piston.pieces().getFirst().displacementM());
        double finalP=(P+2e4)*pow(v0/v1,GAMMA);
        double net=((P+2e4)*v0-finalP*v1)/(GAMMA-1)-P*(v1-v0);
        var z=piston.report();
        check(w,"adiabatic_pressure","Pa",dt,piston.pressurePa(piston.pockets().getFirst()),finalP,1e-5);
        check(w,"adiabatic_work","J",dt,z.pressureWorkJ()+z.quadratureJ(),net,1e-9);
        check(w,"adiabatic_energy","J",dt,z.gasEnergyJ()-initial.gasEnergyJ()+z.ambientJ(),-net,1e-9);
        check(w,"solid_work","J",dt,z.energyJ()+z.lossJ(),z.pressureWorkJ(),1e-9);
        check(w,"external_impulse","Ns",dt,z.momentumNs(),z.supportNs()-2*M*G*DURATION,1e-10);
    }
    public static void main(String[] args)throws Exception {
        try(var w=ConnectedStudy.writer(Path.of(args[0]),"bench","test,unit,dt_s,measured,target,abs_error,tolerance")){
            for(double h:new double[]{.0002,.0001,.00005,.000025})trial(w,h);
            if(w.checkError())throw new IOException("Benchmark recording");
        }
    }
}
