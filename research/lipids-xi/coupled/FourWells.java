package org.gastronomica.research;

import java.util.Arrays;
import java.util.StringJoiner;
import org.gastronomica.MeltSpectrum;
import org.gastronomica.PoreVolume;
import static org.gastronomica.research.Column.*;
import static org.gastronomica.research.Press.*;

/**
 * Four clamped feed wells on a vented scaffold. A common prescribed supply
 * pressure acts through independent one-way lines. All mass and energy units
 * are SI. A and B tag two regions of the same synthetic liquid.
 */
public final class FourWells {
    private FourWells() {}
    public static final String VERSION="four-wells/1";
    private static final double STIFFNESS=120, START=30, EACH=CHARGE/4, K=SOURCE_K/4;
    private static final int[][] EDGES={{0,1},{0,2},{1,3},{2,3}};

    public record Plan(int n,int rate,double contrast,double bridge,double pressure,double access) {
        public Plan {
            if(n<8 || n%8!=0 || rate<1 || rate>=(Integer.MAX_VALUE/END)
              || !(Math.abs(contrast)<=1 && bridge>=0 && Double.isFinite(bridge)
                && pressure>=0 && pressure<=STIFFNESS && access>=0 && access<=1))
                throw new IllegalArgumentException("Protocol");
            // Lower bound on thermal capacity over the heating segment, even after draining.
            double minC=EACH*(.15*OIL.cp()+.85*LATENT/(PLATE-START));
            if((1+Math.abs(contrast)+2*bridge)*K>rate*minC)
                throw new IllegalArgumentException("Thermal row bound");
        }
        double contact(int j) {return K*(1+contrast*((2*j-3)/3.));}
        int size() {return Math.multiplyExact(n,Math.multiplyExact(n,n));}
    }

    public record Row(int s,double donorHeat,double exchanged,double delivered,double underHalf,
                      double a,double aInLowY,double bInHighY,double oilMeanC,double solid,double retained,double donorJ,
                      double pump,double dissipated,double bath,double storage,double thermal,double zM,
                      double massError,double energyError,double labelError,double wellError,
                      double maxOccupancy,double maxBackpressure,double resisted,long steps,
                      double[] temp,double[] removed) {
        public String csv() {
            StringJoiner line=new StringJoiner(",");
            line.add(Integer.toString(s));
            for(double x:new double[]{donorHeat,exchanged,delivered,underHalf,a,aInLowY,bInHighY,
                    oilMeanC,solid,retained,donorJ,pump,dissipated,bath,storage,thermal,zM,
                    massError,energyError,labelError,wellError,maxOccupancy,maxBackpressure,resisted})
                line.add(Double.isNaN(x)?"":Double.toString(x));
            line.add(Long.toString(steps));
            for(double t:temp)line.add(Double.toString(t));
            for(double m:removed)line.add(Double.toString(m));
            return line.toString();
        }
    }
    public static final String HEADER="s,source_J,exchange_abs_J,admitted_kg,below_half_kg,A_kg,A_low_y_kg,B_high_y_kg,"
            +"oil_mean_C,solid_kg,retained_kg,donor_J,pump_J,dissipation_J,base_J,potential_J,thermal_J,"
            +"centre_z_m,mass_error_kg,energy_error_J,label_error_kg,well_error_J,max_occupancy,max_backpressure_Pa,"
            +"resisted_kg,steps,T0_C,T1_C,T2_C,T3_C,out0_kg,out1_kg,out2_kg,out3_kg";

    @FunctionalInterface public interface Observe { void sample(Row row); }

    private static final class Apparatus {
        final Plan plan;
        final PoreVolume v;
        final MeltSpectrum.State[] wells=new MeltSpectrum.State[4];
        final int[][] ports;
        final double[] drop,localInput=new double[4],exported=new double[4],q=new double[4];
        final double elevation, initial;
        double input, exchanges, maxBack, resisted;
        Apparatus(Plan p) {
            plan=p;
            int n=p.n,N=p.size(),w=n/8;
            double[] empty=new double[N],temp=new double[N];
            Arrays.fill(temp,32);
            var m=medium(48,1,STIFFNESS);
            var g=angle(0,0);
            v=new PoreVolume(m,n,L,g,empty,empty,temp);
            elevation=-g.z()*(L-v.pitch()/2);
            initial=v.audit().sensibleJ()+elevation*CHARGE;
            ports=new int[4][w*w];
            drop=new double[w*w];
            for(int j=0;j<4;j++) {
                wells[j]=SPECTRUM.start(EACH,START);
                int x0=3*w+(j%2)*w,y0=3*w+(j/2)*w;
                for(int k=0;k<w*w;k++)ports[j][k]=(n-1)*n*n+(y0+k/w)*n+x0+k%w;
            }
        }

        // replayJ = -1 selects real contact. Otherwise replace plate and lateral heat
        // by an ideal external meter that gives each well a quarter of this increment.
        double step(int tick,double replayJ) {
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            double plate=0;
            for(int j=0;j<4;j++) {
                q[j]=replayJ<0?plan.contact(j)*(PLATE-wells[j].temperatureC())/plan.rate:replayJ/4;
                plate+=q[j];
            }
            if(replayJ<0)for(var edge:EDGES) {
                int i=edge[0],j=edge[1];
                double across=K*plan.bridge*(wells[i].temperatureC()-wells[j].temperatureC())/plan.rate;
                q[i]-=across;
                q[j]+=across;
                exchanges+=Math.abs(across);
            }
            for(int j=0;j<4;j++) {
                if(!(q[j]>=0))throw new IllegalArgumentException("Donor cooling outside model");
                localInput[j]+=q[j];
                wells[j]=wells[j].supply(q[j]);
            }
            input+=plate;
            for(int j=0;j<4;j++)release(j);
            v.advance(tick/(double)plan.rate,1,.8);
            return plate;
        }

        void release(int j) {
            double sum=0;
            for(int k=0;k<drop.length;k++) {
                double p=STIFFNESS*v.fraction(ports[j][k]);
                maxBack=Math.max(maxBack,p);
                drop[k]=Math.max(0,plan.pressure-p);
                // Rate deficit at fixed old inventory, never a separate mass pool.
                resisted+=wells[j].liquidKg()*plan.access*Math.min(plan.pressure,p)
                        /(STIFFNESS*plan.rate*drop.length);
                sum+=drop[k];
            }
            if(sum==0 || plan.access==0 || wells[j].liquidKg()==0)return;
            double fraction=plan.access*sum/(STIFFNESS*plan.rate*drop.length);
            var draw=wells[j].draw(0,fraction);
            for(int k=0;k<drop.length;k++)if(drop[k]>0)
                v.admit(ports[j][k],j>=2,draw.kg()*drop[k]/sum,
                        wells[j].temperatureC(),plan.pressure);
            exported[j]+=draw.enthalpyJ();
            wells[j]=draw.residual();
        }

        Row measure(int second) {
            var r=v.audit();
            double mass=0,liquid=0,solid=0,H=0,sourceError=0;
            double[] t=new double[4],out=new double[4];
            for(int j=0;j<4;j++) {
                var w=wells[j];
                t[j]=w.temperatureC();
                out[j]=w.removedKg(1);
                mass+=w.kg();
                liquid+=w.liquidKg();
                solid+=w.crystallineKg();
                H+=w.enthalpyJ();
                sourceError=Math.max(sourceError,Math.abs(w.enthalpyJ()+exported[j]-localInput[j]));
                if(!(Math.abs(w.liquidKg()+w.crystallineKg()+out[j]-EACH)<1e-16
                        && w.liquidKg()>=0 && w.crystallineKg()>=0))
                    throw new IllegalStateException("Well inventory");
            }
            double received=r.aKg()+r.bKg();
            double labelError=Math.max(Math.abs(r.aKg()-out[2]-out[3]),Math.abs(r.bKg()-out[0]-out[1]));
            double massError=mass+received-CHARGE;
            double energyError=H+mass*elevation+r.sensibleJ()+r.potentialJ()+LATENT*received
                    -initial-input-r.bathJ()-r.pumpJ();
            if(!(labelError<1e-14 && Math.abs(massError)<1e-14 && Math.abs(energyError)<1e-8
                    && sourceError<1e-10 && Math.abs(r.pumpJ()-plan.pressure*received/OIL.rho())<1e-14
                    && r.heatingJ()>=0))
                throw new IllegalStateException("Coupling ledger");
            double low=0,mean=0,cross=0,reverse=0,peak=0;
            int n=plan.n,N=plan.size();
            for(int i=0;i<N;i++){
                double kg=v.fullKg()*v.fraction(i);
                peak=Math.max(peak,v.fraction(i));
                if(i<N/2)low+=kg;
                if(i/n%n<n/2)cross+=v.fullKg()*v.originA(i);
                else reverse+=v.fullKg()*v.originB(i);
                mean+=kg*v.temperature(i);
            }
            return new Row(second,input,exchanges,received,low,r.aKg(),cross,reverse,
                    received==0?Double.NaN:mean/received,solid,liquid,H,r.pumpJ(),r.heatingJ(),
                    r.bathJ(),r.potentialJ(),r.sensibleJ(),received==0?Double.NaN:r.zM(),
                    massError,energyError,labelError,sourceError,peak,maxBack,resisted,r.steps(),t,out);
        }
    }

    /** Optional second output simultaneously runs a fresh receiver with matched source heat. */
    public static void compute(Plan plan, Observe nativeOutput, Observe matchedOutput) {
        long estimate=(matchedOutput==null?160L:320L)*plan.size();
        if(estimate>Runtime.getRuntime().maxMemory())throw new IllegalArgumentException("Mesh needs more memory");
        var a=new Apparatus(plan);
        var b=matchedOutput==null?null:new Apparatus(plan);
        nativeOutput.sample(a.measure(0));
        if(b!=null)matchedOutput.sample(b.measure(0));
        for(int j=1;j<=END*plan.rate;j++) {
            double heat=a.step(j,-1);
            if(b!=null)b.step(j,heat);
            if(j%plan.rate==0) {
                int s=j/plan.rate;
                nativeOutput.sample(a.measure(s));
                if(b!=null)matchedOutput.sample(b.measure(s));
            }
        }
    }

    private static void emit(String arm,Row row) {
        System.out.println(arm+","+row.csv());
        if(System.out.checkError())throw new IllegalStateException("Output interrupted");
    }
    public static void main(String[] args) {
        if(args.length!=6)throw new IllegalArgumentException("n stepsPerSecond contrast bridge pressurePa accessPerSecond");
        Plan plan=new Plan(Integer.parseInt(args[0]),Integer.parseInt(args[1]),Double.parseDouble(args[2]),
                Double.parseDouble(args[3]),Double.parseDouble(args[4]),Double.parseDouble(args[5]));
        System.out.println("feed,"+HEADER);
        compute(plan,r->emit("contact",r),r->emit("matched",r));
    }
}
