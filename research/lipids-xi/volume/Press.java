package org.gastronomica.research;

import java.util.*;
import org.gastronomica.*;
import static org.gastronomica.research.Column.*;

/** One way coupling hypothesis. The donor is clamped, the receiver is porous.
 * All released mass belongs to the same fusion channel with a fixed latent datum. */
public final class Press {
    private Press(){}
    public static final double CHARGE=.00026, LATENT=40000, PLATE=42, SOURCE_K=.065;
    public static final MeltSpectrum SPECTRUM=new MeltSpectrum(List.of(
            new LipidHeating.Knot(30,1,0),new LipidHeating.Knot(42,.15,.85*LATENT)),
            OIL.cp(),MeltSpectrum.Cooling.REJECT);
    public record Result(int second,double donorC,double donorSolid,double donorLiquid,
                         double released,double underHalf,double oilFromBaseJ,double donorHeatJ,
                         double pumpJ,double lossJ,double massError,double energyError,double oilMeanC){}
    public static final String HEADER="s,source_C,solid_kg,retained_kg,delivered_kg,below_half_kg,base_J,source_J,work_J,dissipation_J,residual_kg,residual_J,mean_oil_C";
    public interface Observe {void record(Result r,PoreVolume v);}
    public static void compute(int n,int rate,double pressure,double access,double contact,Observe output){
        if(n<8||n%8!=0||rate<1||rate>Integer.MAX_VALUE/32||!(pressure>=0&&pressure<=120&&access>=0&&access<=1))
            throw new IllegalArgumentException("Protocol");
        int N=Math.multiplyExact(Math.multiplyExact(n,n),n);
        if(160L*N>Runtime.getRuntime().maxMemory())throw new IllegalArgumentException("Mesh needs more memory");
        double[] empty=new double[N],t=new double[N];Arrays.fill(t,32);
        var m=new PoreVolume.Medium(OIL,PHI,2e-9,120,8e5,.16,contact,48);
        var g=angle(0,0);
        var v=new PoreVolume(m,n,L,g,empty,empty,t);
        int width=n/4,offset=(n-width)/2;
        // Square, equal parallel ports on top face. Check valves only. Source at same height.
        int[] cells=new int[width*width];
        for(int i=0;i<cells.length;i++)cells[i]=(n-1)*n*n+(offset+i/width)*n+offset+i%width;
        double[] fractions=new double[cells.length];
        var source=SPECTRUM.start(CHARGE,30);
        double u=-g.z()*(L-v.pitch()/2),initial=v.audit().sensibleJ()+u*CHARGE;
        double input=0;
        for(int j=0;j<=32*rate;j++){
            if(j!=0){
                double heat=SOURCE_K*(PLATE-source.temperatureC())/rate;
                source=source.supply(heat);input+=heat;
                double sum=0;
                for(int k=0;k<cells.length;k++){
                    double dp=pressure-m.stiffnessPa()*v.fraction(cells[k]);
                    // One-way pressure law, access in 1/s specified at 120 Pa.
                    fractions[k]=dp>0?dp:0;
                    sum+=fractions[k];
                }
                if(sum>0 && access>0 && source.liquidKg()>0){
                    var draw=source.draw(0,access*sum/(120.0*rate*cells.length));
                    for(int k=0;k<cells.length;k++)if(fractions[k]>0)
                        v.admit(cells[k],true,draw.kg()*fractions[k]/sum,source.temperatureC(),pressure);
                    source=draw.residual();
                }
                v.advance(j/(double)rate,1,.8);
            }
            if(j%rate!=0)continue;
            var r=v.audit();
            double mass=source.kg()+r.aKg()-CHARGE;
            double energy=source.enthalpyJ()+u*source.kg()+r.aKg()*LATENT+r.sensibleJ()+r.potentialJ()
                         -initial-input-r.bathJ()-r.pumpJ();
            if(!(Math.abs(mass)<1e-14&&Math.abs(energy)<1e-8&&r.bKg()==0))
                throw new IllegalStateException("Combined accounting");
            double low=0,mean=0;
            for(int i=0;i<N;i++){
                double kg=v.fullKg()*v.fraction(i);
                if(i<N/2)low+=kg;
                mean+=kg*v.temperature(i);
            }
            output.record(new Result(j/rate,source.temperatureC(),source.crystallineKg(),source.liquidKg(),
                    r.aKg(),low,r.bathJ(),input,r.pumpJ(),r.heatingJ(),mass,energy,r.aKg()>0?mean/r.aKg():Double.NaN),v);
        }
    }
    public static void main(String[] args){
        if(args.length!=5)throw new IllegalArgumentException("mesh stepsPerSecond pressurePa accessPerSecond H");
        System.out.println(HEADER);
        compute(Integer.parseInt(args[0]),Integer.parseInt(args[1]),Double.parseDouble(args[2]),
                Double.parseDouble(args[3]),Double.parseDouble(args[4]),(r,v)->System.out.println(line(r)));
        if(System.out.checkError())throw new IllegalStateException("Output interrupted");
    }
    public static String line(Result r){
        return r.second+","+r.donorC+","+r.donorSolid+","+r.donorLiquid+","+r.released+","+
                r.underHalf+","+r.oilFromBaseJ+","+r.donorHeatJ+","+r.pumpJ+","+r.lossJ+","+r.massError+","+
                r.energyError+","+(Double.isFinite(r.oilMeanC)?r.oilMeanC:"");
    }
}
