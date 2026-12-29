package org.gastronomica.research;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import static org.gastronomica.research.Column.*;
import static org.gastronomica.research.Press.*;
import static org.gastronomica.research.FourWells.*;

/** Verification and compact headless study for the four-well fixture. */
public final class FourWellsCheck {
    private FourWellsCheck(){}
    private static void check(boolean ok,String why) {
        if(!ok)throw new AssertionError(why);
    }
    private static void near(double x,double y,double eps,String why) {
        check(Math.abs(x-y)<=eps,why+"  "+x+" vs "+y);
    }
    private static void refuses(Runnable run,String message) {
        try {run.run();} catch(IllegalArgumentException e) {
            if(!e.getMessage().contains(message))throw e;
            return;
        }
        throw new AssertionError("Expected refusal "+message);
    }
    private static FourWells.Plan plan(int n,int hz,double contrast,double beta) {
        return new FourWells.Plan(n,hz,contrast,beta,90,.22);
    }

    private static final class Run {
        final FourWells.Plan p;
        final List<Row> nativeRows=new ArrayList<>(),matchedRows=new ArrayList<>();
        double mass,energy,label,donor;
        Run(FourWells.Plan p) {
            this.p=p;
            FourWells.compute(p,nativeRows::add,matchedRows::add);
            check(nativeRows.size()==END+1 && matchedRows.size()==END+1,"clock");
            for(int i=0;i<=END;i++) {
                Row a=nativeRows.get(i),b=matchedRows.get(i);
                near(a.donorHeat(),b.donorHeat(),0,"matched heat");
                near(b.exchanged(),0,0,"replay lateral");
                for(Row t:List.of(a,b)) {
                    check(t.s()==i && t.maxOccupancy()<=1 && t.resisted()>=0 && t.pump()>=0
                         && t.dissipated()>=0 && t.aInLowY()<=t.a()+1e-16
                         && t.bInHighY()<=t.delivered()-t.a()+1e-16 && t.underHalf()<=t.delivered()+1e-16,
                          "bounds");
                    near(t.solid()+t.retained()+t.delivered(),CHARGE,1e-14,"mass");
                    mass=Math.max(mass,Math.abs(t.massError()));
                    energy=Math.max(energy,Math.abs(t.energyError()));
                    label=Math.max(label,t.labelError());
                    donor=Math.max(donor,t.wellError());
                    for(int j=0;j<4;j++) {
                        double produced=CHARGE/4*.85*(t.temp()[j]-30)/12;
                        check(t.removed()[j]<=produced+1e-16 && t.removed()[j]>=0,"selective draw");
                    }
                }
                if(i>0)check(a.delivered()>=nativeRows.get(i-1).delivered()-1e-16,"reverse transfer");
            }
        }
        Row end() {return nativeRows.getLast();}
        Row matched() {return matchedRows.getLast();}
        String line() {
            Row a=end(),b=matched();
            return String.format(Locale.ROOT,
                "%d,%d,%s,%s,%s,%s,%.9f,%.9f,%.9f,%.9f,%.9f,%.9f,%.9f,%.9f,%.9f,%.9f,%.9f,%.9f,"
                +"%.9f,%.9f,%.9f,%.9f,%.9f,%.9f,%.9f,%.9f,%.9f,%.9f,%d,%.3g,%.3g,%.3g,%.3g",
                p.n(),p.rate(),p.contrast(),p.bridge(),p.pressure(),p.access(),
                a.donorHeat(),a.exchanged(),a.delivered()*1e6,b.delivered()*1e6,
                a.underHalf()*1e6,b.underHalf()*1e6,a.a()*1e6,b.a()*1e6,
                a.aInLowY()*1e6,b.aInLowY()*1e6,a.bInHighY()*1e6,a.maxBackpressure(),
                a.resisted()*1e6,a.solid()*1e6,a.retained()*1e6,a.temp()[0],a.temp()[1],a.temp()[2],a.temp()[3],
                a.bath(),a.pump()*1e6,a.dissipated()*1e6,a.steps(),mass,energy,label,donor);
        }
    }

    // Exact terminal solution for all four closed wells at zero bridge.
    private static double closed(int hz) {
        var p=new FourWells.Plan(8,hz,.75,0,0,.22);
        Run v=new Run(p);
        double C=CHARGE/4*(OIL.cp()+.85*LATENT/12);
        double err=0;
        for(Row r:v.nativeRows) {
            near(r.delivered(),0,0,"closed");
            for(int j=0;j<4;j++) {
                double z=p.contact(j)/C;
                near(r.temp()[j],42-12*StrictMath.pow(1-z/hz,r.s()*hz),1e-10,"explicit heating");
                err=Math.max(err,Math.abs(r.temp()[j]-(42-12*StrictMath.exp(-z*r.s()))));
            }
        }
        return err;
    }

    // As independently derived from initial temperatures, melting slope and zero backpressure.
    private static void onePulse() {
        var p=plan(8,8,.75,0);
        double m0=CHARGE/4, total=0;
        for(int j=0;j<4;j++) {
            double h=p.contact(j)*12/p.rate();
            double dT=h/(m0*(OIL.cp()+.85*LATENT/12));
            total+=m0*.85*dT/12*p.pressure()/120*p.access()/p.rate();
        }
        // A second formulation using a single aggregate heat pulse.
        double independent=SOURCE_K*.85/(OIL.cp()+.85*LATENT/12)*p.pressure()/120*p.access()/(p.rate()*p.rate());
        near(total,independent,1e-19,"first pulse reference");
        // For one step per second, the public first row is also the first Euler pulse.
        Run v=new Run(plan(8,1,.75,0));
        near(v.nativeRows.get(1).delivered(),total*p.rate()*p.rate(),1e-17,"first admission");
        near(v.nativeRows.get(1).resisted(),0,0,"zero initial pressure");
    }

    private static void regression() {
        Run eq=new Run(plan(8,8,0,1));
        Press.compute(8,8,90,.22,120,(r,v)->{
            Row t=eq.nativeRows.get(r.second());
            near(t.delivered(),r.released(),1e-15,"uniform Press mass");
            near(t.underHalf(),r.underHalf(),1e-15,"uniform Press lower");
            near(t.a(),t.delivered()/2,1e-15,"uniform labels");
            near(t.temp()[0],r.donorC(),1e-10,"uniform Press temperature");
            near(t.donorHeat(),r.donorHeatJ(),1e-10,"uniform Press heat");
            near(t.exchanged(),0,1e-12,"zero gradient");
            near(t.delivered(),eq.matchedRows.get(r.second()).delivered(),1e-15,"uniform replay");
        });
        Run plus=new Run(plan(8,8,.75,1));
        Run minus=new Run(plan(8,8,-.75,1));
        for(int j=0;j<=END;j++) {
            Row a=plus.nativeRows.get(j), b=minus.nativeRows.get(j);
            near(a.delivered(),b.delivered(),1e-15,"reflection");
            near(a.a(),b.delivered()-b.a(),1e-15,"labels");
            near(a.aInLowY(),b.bInHighY(),1e-15,"cross-plane");
            for(int k=0;k<4;k++)near(a.temp()[k],b.temp()[3-k],1e-10,"spatial symmetry");
        }
        Run sealed=new Run(new FourWells.Plan(8,8,.75,1,90,0));
        near(sealed.end().delivered(),0,0,"no access");
        near(sealed.end().donorJ(),sealed.end().donorHeat(),1e-10,"closed lateral heat");
        check(sealed.end().exchanged()>1,"missing lateral conduction");
        Run sharp=new Run(plan(8,8,1,0));
        near(sharp.end().temp()[0],30,0,"unheated well");
        near(sharp.end().removed()[0],0,0,"no local production");
        check(sharp.end().delivered()>0,"hot wells");
        double e1=closed(1),e8=closed(8),e64=closed(64);
        check(e1>7*e8 && e8>7*e64 && e64<.004,"first order convergence");
        System.err.printf(Locale.ROOT,"Closed maximum errors in K %.8g %.8g %.8g%n",e1,e8,e64);
        onePulse();
        refuses(()->plan(9,1,0,0),"Protocol");
        refuses(()->plan(8,1,1.1,0),"Protocol");
        refuses(()->plan(8,1,0,10),"Thermal row");
        refuses(()->new FourWells.Plan(16,1,0,1,125,.1),"Protocol");
        List<Row> accepted=new ArrayList<>();
        refuses(()->FourWells.compute(new FourWells.Plan(24,1,.75,0,9,1),accepted::add,null),"backpressure");
        check(accepted.getLast().s()==2,"coarse press prefix");
        Run resolved=new Run(new FourWells.Plan(24,4,.75,0,9,1));
        check(resolved.end().delivered()>0,"smaller step");
    }
    private static List<String> study() {
        List<String> lines=new ArrayList<>();
        lines.add("n,rate,contrast,bridge,pressure_Pa,access_per_s,source_J,exchange_abs_J,"
                +"admitted_mg,replay_mg,below_mg,replay_below_mg,A_mg,replay_A_mg,A_low_y_mg,replay_A_low_y_mg,"
                +"B_high_y_mg,back_Pa,resisted_mg,solid_mg,retained_mg,T0_C,T1_C,T2_C,T3_C,base_J,pump_uJ,"
                +"dissipation_uJ,steps,max_kg,max_J,max_label_kg,max_well_J");
        for(double contrast:new double[]{0,.75})for(double beta:new double[]{0,.1,1})
            lines.add(new Run(plan(16,32,contrast,beta)).line());
        for(int n:new int[]{8,24,32})for(double beta:new double[]{0,1})
            lines.add(new Run(plan(n,32,.75,beta)).line());
        for(int r:new int[]{1,2,4,8,16,64,128})for(double beta:new double[]{0,1})
            lines.add(new Run(plan(16,r,.75,beta)).line());
        for(double pressure:new double[]{9,45,120})
            lines.add(new Run(new FourWells.Plan(16,32,.75,0,pressure,.22)).line());
        for(int r:new int[]{4,32})
            lines.add(new Run(new FourWells.Plan(24,r,.75,0,9,1)).line());
        return lines;
    }
    public static void main(String[] args) throws IOException {
        regression();
        System.err.println("PASS Press reduction, mirrored labels, no access, first pulse, closed solution and refusal");
        if(args.length==0)return;
        if(args.length==1 && args[0].equals("--study")) {
            for(String line:study())System.out.println(line);
            if(System.out.checkError())throw new IOException("Failed output");
            return;
        }
        if(args.length!=2 || !args[0].equals("--check"))
            throw new IllegalArgumentException("No args, --study or --check reference.csv");
        List<String> expected=Files.readAllLines(Path.of(args[1])),computed=study();
        check(expected.size()==computed.size() && expected.getFirst().equals(computed.getFirst()),"reference shape");
        for(int i=1;i<computed.size();i++) {
            String[] a=computed.get(i).split(","),b=expected.get(i).split(",");
            check(a.length==b.length && a.length==33,"reference width");
            for(int j=0;j<a.length;j++) {
                double ref=Double.parseDouble(b[j]);
                double eps=j<6 || j==28?0:j>=29?(j==29||j==31?1e-14:1e-10):1e-8+1e-9*Math.abs(ref);
                near(Double.parseDouble(a[j]),ref,eps,"reference row "+i+" field "+j);
            }
        }
        System.err.println("PASS "+(computed.size()-1)+" paired cases");
    }
}
