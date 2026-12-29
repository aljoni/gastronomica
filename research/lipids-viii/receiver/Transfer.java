import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import org.gastronomica.ConfinedColumn;
import org.gastronomica.ConfinedColumn.Law;
import org.gastronomica.ConfinedColumn.Receiver;
import static java.lang.StrictMath.*;

/** Carry a synthetic, independently calibrated rig over to the VII wet column. */
public final class Transfer {
    private Transfer() {}
    static final double A=1e-4, H=.004;
    static final String HEADER="case,n,dt_s,t_s,load_kPa,short_um,water_uL,baseCell_kPa,surface_kPa,"
        +"chamber_kPa,storedChange_uL,bathNet_uL,midQ_uL_s,pistonQ_uL_s,bathQ_uL_s,"
        +"midOut_uL,midBack_uL,pistonOut_uL,pistonBack_uL,bathOut_uL,bathBack_uL,"
        +"opposed_s,opposedBack_uL,work_uJ,storedEnergy_uJ,drag_uJ,stepLoss_uJ,maxErr_uL,maxErr_uJ";
    static final double END=720;
    static double load(double t) {
        if(t<=360) return t<20?375*t:t<=160?7500:t<180?7500-230*(t-160):2900;
        return t<390?2900+2800*((t-360)/30):t<=480?5700:t<510?5700-2800*((t-480)/30):2900;
    }
    static class Gross {
        double out,back;
        void add(double flow,double dt) {
            if(flow>0) out+=dt*flow;
            else back-=dt*flow;
        }
    }
    static final Blank.Rig WRONG=Blank.response(Blank.BASE).join(Blank.response(Blank.CHANGED)).first();
    // The first 360 s duplicate the VII base forcing. From 360 s on the
    // unchanged apparatus sees a second, slower and shallower excursion.
    static double solve(String name, Blank.Rig rig, double mobilityScale, int n,double dt,
                        double stop,PrintWriter out,boolean mixed) {
        boolean direct=name.equals("immediate");
        var receiver=direct?new Receiver(0,0,0):new Receiver(rig.C()*1e-12,30e-9,rig.R()*1e12);
        double g=(name.equals("sealed")||direct)?0:rig.G()*1e-12;
        var law=new Law(.941,4e4,7,9.78e-12*mobilityScale,18.72);
        var layers=new Law[n];
        Arrays.fill(layers,law);
        var material=new ConfinedColumn(H,A,layers,receiver,true);
        var state=material.start();
        Gross mid=new Gross(), piston=new Gross(), bath=new Gross();
        double opposed=0, counter=0, maxV=0, maxW=0;
        for(int step=1;state.seconds()<stop;step++) {
            double t=step*dt;
            var next=mixed ? material.advanceMixed(state,dt,load(t),g) :
                    material.advance(state,dt,load(t),g);
            state=next.state();
            var q=next.rate();
            mid.add(q[n/2],dt);
            piston.add(q[n],dt);
            bath.add(next.drain(),dt);
            if(q[n]*next.drain()<0) {
                opposed+=dt;
                if(q[n]<0) counter-=dt*q[n];
            }
            double storage=receiver.compliance()*state.pressure();
            double net=piston.out-piston.back;
            double stroke=0,lower=0;
            for(int i=0;i<n;i++) {
                double du=state.at(i)*H/n;
                stroke+=du;
                if(i<n/2) lower+=du;
            }
            double joule=material.energy(state);
            maxV=max(maxV,abs(material.residual(state)));
            maxV=max(maxV,abs(stroke*A-net));
            maxV=max(maxV,abs(storage+state.bath()-net));
            maxV=max(maxV,abs(lower*A-(mid.out-mid.back)));
            maxV=max(maxV,abs(bath.out-bath.back-state.bath()));
            maxW=max(maxW,abs(state.work()-joule-state.drag()-state.integrationLoss()));
            Blank.check(maxV<1e-15 && maxW<1e-11,"balance failure at "+t);
            if(out!=null && t%5==0) {
                double base=state.load()-law.stress(state.at(0));
                double face=state.pressure()+receiver.inletResistance()*q[n];
                double water=A*(H*law.porosity()-stroke);
                out.println(name+","+n+","+dt+","+t+","+state.load()/1e3+","+stroke*1e6+","+
                        water*1e9+","+base/1e3+","+face/1e3+","+state.pressure()/1e3+","+storage*1e9+","+
                        state.bath()*1e9+","+q[n/2]*1e9+","+q[n]*1e9+","+next.drain()*1e9+","+
                        mid.out*1e9+","+mid.back*1e9+","+piston.out*1e9+","+piston.back*1e9+","+
                        bath.out*1e9+","+bath.back*1e9+","+opposed+","+counter*1e9+","+
                        state.work()*1e6+","+joule*1e6+","+state.drag()*1e6+","+state.integrationLoss()*1e6+","+
                        maxV*1e9+","+maxW*1e6);
            }
        }
        return state.bath()*1e9;
    }
    static double anchor(Blank.Rig rig,double factor) {
        return solve("fit",rig,factor,32,.25,160,null,false);
    }
    static double recover(Blank.Rig rig,double target) {
        double lo=.1,hi=10;
        Blank.check(anchor(rig,lo)<target && target<anchor(rig,hi),"no bracket for anchor");
        for(int i=0;i<44;i++) {
            double tmp=(lo+hi)/2;
            if(anchor(rig,tmp)<target) lo=tmp;
            else hi=tmp;
        }
        double fit=(lo+hi)/2;
        Blank.check(abs(anchor(rig,fit)-target)<1e-9,"anchor fit failed");
        return fit;
    }
    static void run(Path root) throws IOException {
        double target=anchor(Blank.BASE,1);
        double fit=recover(Blank.ALIAS,target);
        double wrongFit=recover(WRONG,target);
        Blank.unchanged(target,34.608732247263704);
        System.out.printf(Locale.ROOT,"Fit to %.9f uL in bath at 160 s. Apparent mobility ratios %.9f and %.9f.%n",
                target,fit,wrongFit);
        try(var out=Blank.file(root.resolve("plug.csv"))) {
            out.println(HEADER);
            solve("reference",Blank.BASE,1,32,.25,END,out,false);
            solve("identified",Blank.CLEAN.first(),1,32,.25,END,out,false);
            solve("alias",Blank.ALIAS,1,32,.25,END,out,false);
            solve("wrongSharedC",WRONG,1,32,.25,END,out,false);
            solve("aliasFit",Blank.ALIAS,fit,32,.25,END,out,false);
            solve("wrongSharedCFit",WRONG,wrongFit,32,.25,END,out,false);
            solve("sealed",Blank.BASE,1,32,.25,END,out,false);
            solve("immediate",Blank.BASE,1,32,.25,END,out,false);
            Blank.verify(out);
        }
        try(var out=Blank.file(root.resolve("recovery.csv"))) {
            out.println("case,mobility_ratio,bath160_uL,train_error_uL");
            for(int i=0;i<2;i++) {
                double ratio=i==0?fit:wrongFit;
                double bath=anchor(i==0?Blank.ALIAS:WRONG,ratio);
                out.println((i==0?"aliasFit":"wrongSharedCFit")+","+ratio+","+bath+","+(bath-target));
            }
            Blank.verify(out);
        }
        try(var out=Blank.file(root.resolve("grid.csv"))) {
            out.println(HEADER);
            for(int n:new int[]{16,32,64,128}) {
                solve("refine",Blank.BASE,1,n,.0625,END,out,true);
            }
            for(double dt:new double[]{.5,.25,.125}) {
                solve("refine",Blank.BASE,1,64,dt,END,out,true);
            }
            solve("mixed",Blank.BASE,1,32,.25,END,out,true);
            Blank.verify(out);
        }
    }
    public static void main(String[] args) throws IOException {
        var root=Files.createDirectory(Path.of(args[0]));
        if(args.length==1) {
            Blank.run(root);
            run(root);
        } else if(args.length==4) {
            var rig=new Blank.Rig(Double.parseDouble(args[1]),Double.parseDouble(args[2]),
                                  Double.parseDouble(args[3]));
            try(var out=Blank.file(root.resolve("custom.csv"))) {
                out.println(HEADER);
                solve("custom",rig,1,32,.25,END,out,false);
                Blank.verify(out);
            }
        } else throw new IllegalArgumentException("OUT [R C G]");
    }
}
