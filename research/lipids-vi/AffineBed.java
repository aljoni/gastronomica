import java.util.*;
import org.gastronomica.AffineSupport;

/** Reuse V inventories, constitutive gates, transport, summaries and balance checks.
 * Material coordinates follow the skeleton. The only additional mechanical DOF
 * is the determinant of diag(sqrt(J),sqrt(J),1) with a laterally confining stop.
 */
final class AffineBed {
    final Coupled c;
    final String name;
    final double B=100000, drive, support;
    final double[] relaxed;
    final boolean fixed;
    double J=1, spring, applied, creepLoss, maxForceError, minGap=1;
    int intervention=-1, percent=100;
    AffineBed(String name,int r,double dt){
        this(name,new Coupled(parent(name),r,dt));
    }
    static String parent(String name){
        return switch(name){
            case "moving","fixed","braced","hard","weak","excess","kinematic","noMetric","noHydraulicMetric" -> "fast";
            case "ramp","fixedRamp","rampWeak" -> "slow";
            case "restricted" -> "blocked";
            case "cap","base","seam","early","tight","axial","tracer","lowcontact","sealed","locked","linear" -> name;
            case "fixedCap" -> "cap";
            case "fixedBase" -> "base";
            default -> throw new IllegalArgumentException("unknown design");
        };
    }
    AffineBed(String name,Coupled c){
        if(!parent(name).equals(c.id))throw new IllegalArgumentException("inconsistent carrier");
        this.c=c;
        this.name=name;
        fixed=name.startsWith("fixed");
        drive=switch(name){
            case "hard" -> .04;
            case "weak","rampWeak" -> .0125;
            case "excess" -> .15;
            case "kinematic" -> 0;
            default -> .025;
        };
        support=name.equals("braced")?3*B:0;
        relaxed=new double[c.n];
        System.arraycopy(c.v0,0,relaxed,0,c.n);
        minGap=voidFraction();
        if(c.n!=768*c.r*c.r*c.r)throw new IllegalArgumentException("shape");
    }
    void branch(int start,int opening){
        if(!name.equals("moving") || intervention!=-1 || start!=c.time() || start%300!=0
                || start<0 || start>=9000 || !(opening==0||opening==10||opening==50||opening==100))
            throw new IllegalArgumentException("unsupported intervention");
        intervention=start;percent=opening;
    }
    double density(){
        double m=0;
        for(int i=0;i<c.n;i++)m+=c.dry[i]+(c.ret[0][i]+c.mob[0][i])*1000+(c.ret[1][i]+c.mob[1][i])*900;
        return m/(c.n*c.vol*J);
    }
    double poreEnergy(){
        double q=0;
        for(int i=0;i<c.N;i++)q+=c.stores[i].energy(c.total[i],c.neutral[i]);
        return q;
    }
    double voidFraction(){
        double min=1;
        for(int i=0;i<c.n;i++)min=Math.min(min,1-(c.total[i]+c.dry[i]/1350)/(c.vol*J));
        return min;
    }
    double meanAlpha(){
        double a=0;
        for(int i=0;i<c.n;i++)a+=c.alpha[i];
        return a/c.n;
    }
    double stressFree(){return -drive*meanAlpha();}
    double springAt(double free){return c.n*c.vol*AffineSupport.potential(J-1,free,B,support);}
    void balance(){
        c.balance(); // c.workJ is input net of energy still in the additional spring
        if(!(Math.abs(spring-springAt(stressFree()))<1e-11 && Math.abs(applied-c.workJ-spring)<1e-11
              && Math.abs(poreEnergy()+spring+c.lossJ-applied)<1e-9 && voidFraction()>=0))
            throw new ArithmeticException("mechanical/volume closure");
    }
    // In-plane conductance unchanged for square cells of fixed depth. Vertical area scales with J.
    void heat(){
        if(J==1||name.equals("noMetric")){c.heatStep();return;}
        double a=AffineSupport.stretch(J),h=c.dx,air=c.air(),qPlate=3*(air-c.plate),qAir=qPlate,gPlate=3;
        Arrays.fill(c.heat,0);
        for(int e=0;e<c.inner;e++){
            int i=c.u[e],j=c.v[e];
            double q=(c.t[j]-c.t[i])*c.conduct[e]*(j-i==c.nx*c.ny?J:1);
            c.heat[i]+=q;c.heat[j]-=q;
        }
        for(int i=0;i<c.n;i++){
            int x=i%c.nx,y=i/c.nx%c.ny,z=i/(c.nx*c.ny);
            int sides=(x==0||x==c.nx-1?1:0)+(y==0||y==c.ny-1?1:0);
            boolean bottom=z==0 && c.time()<Coupled.REST;
            double ca=sides*a*h*h/(.5*a*h/c.k[i]+1./14);
            if(z==c.nz-1||z==0&&!bottom)ca+=J*h*h/(.5*h/c.k[i]+1./14);
            double bc=(c.id.equals("lowcontact")?15:60)*(1-.5*c.alpha[i]);
            double ch=bottom?J*h*h/(.5*h/c.k[i]+1/bc):0;
            double q=ca*(air-c.t[i]);c.heat[i]+=q;qAir+=q;
            q=ch*(c.plate-c.t[i]);c.heat[i]+=q;qPlate-=q;gPlate+=ch;
            double f=c.dt*(ca+ch+6*h*.45)/c.cp[i];
            if(!(f<=1))throw new IllegalArgumentException("thermal step");
            c.peakThermal=Math.max(c.peakThermal,f);
        }
        for(int i=c.n;i<c.N;i++){
            double g=c.cp[i]/300,q=g*(c.plate-c.t[i]);c.heat[i]=q;qPlate-=q;gPlate+=g;
        }
        if(!(c.dt*gPlate<=1200 && c.dt<=300))throw new IllegalArgumentException("plate");
        c.plate+=c.dt*qPlate/1200;c.ambientJ+=qAir*c.dt;
        for(int i=0;i<c.N;i++)if(c.cp[i]>0)c.t[i]+=c.dt*c.heat[i]/c.cp[i];
    }
    void step(){
        if(c.time()>=Coupled.END)throw new IllegalArgumentException("end");
        heat();
        // V's evolve updates the neutral volume at J=1 and the pore actuator ledger.
        double old=c.workJ;
        c.evolve();
        double free=stressFree(),nextSpring=springAt(free);
        for(int i=0;i<c.n;i++){
            relaxed[i]=c.neutral[i];
            if(J!=1){
                c.neutral[i]+=(J-1)*c.vol;
                c.workJ+=c.stores[i].energy(c.total[i],c.neutral[i])-c.stores[i].energy(c.total[i],relaxed[i]);
            }
        }
        applied+=c.workJ-old+(nextSpring-spring);
        spring=nextSpring;
        c.refresh();
        if(!name.equals("noHydraulicMetric"))for(int e=0;e<c.gate.length;e++)
            if(c.u[e]<c.n && (c.v[e]>=c.n||c.v[e]-c.u[e]==c.nx*c.ny))c.gate[e]*=J;
        if(intervention>=0)c.gate[c.gate.length-2]=percent*.01;
        transport();
        // Operator split: no cell may borrow accommodation from the next mechanical step.
        if(!(voidFraction()>=0))throw new ArithmeticException("unavailable compressed volume before relaxation");
        // Relaxation at fixed constituent stocks and fixed exposure, no heat credit.
        double previous=J;
        if(!fixed){
            var eq=AffineSupport.solve(c.n,c.stores,c.vol,c.total,relaxed,free,B,support);
            maxForceError=Math.max(maxForceError,eq.residual());
            J=eq.determinant();
            double released=spring-eq.springJ();
            for(int i=0;i<c.n;i++){
                double ref=relaxed[i]+(J-1)*c.vol;
                released+=c.stores[i].energy(c.total[i],c.neutral[i])-c.stores[i].energy(c.total[i],ref);
                c.neutral[i]=ref;
                c.peakP=Math.max(c.peakP,c.pressure(i));
            }
            if(!(released>=-1e-13 && previous>0))throw new ArithmeticException("nonpassive relaxation "+released);
            // Retain even signed roundoff in the residual ledger.
            c.lossJ+=released;creepLoss+=released;
            c.workJ+=spring-eq.springJ();spring=eq.springJ();
        }
        minGap=Math.min(minGap,voidFraction());
        if(!(minGap>=0))throw new ArithmeticException("inversion or overfill");
        c.tick++;
        if(c.firstMatch<0 && c.centre()>=70)c.firstMatch=c.time();
    }
    // Same simultaneous donor, origin and thermal update as Coupled.advance.
    private void transport(){
        c.network.solve(c.dt,c.total,c.neutral,c.mob[0],c.mob[1],c.gate,!(c.id.equals("linear")||c.id.equals("linearOilClosed")||c.id.equals("linearWaterClosed")));
        c.lossJ+=c.network.loss();c.peakRow=Math.max(c.peakRow,c.network.factor());
        Arrays.fill(c.heat,0);
        for(int s=0;s<2;s++){
            Arrays.fill(c.delta[s],0);Arrays.fill(c.dtag[s],0);
            for(int j=0;j<c.u.length;j++){
                double x=s==0?c.network.first(j):c.network.second(j);
                if(x==0)continue;
                int from=x>0?c.u[j]:c.v[j],to=x>0?c.v[j]:c.u[j];
                double amount=Math.abs(x),q=amount*Coupled.RHO[s]*Coupled.HEAT[s]*c.t[from];
                double trace=amount*(c.tag[s][from]/c.mob[s][from]);
                c.delta[s][from]-=amount;c.dtag[s][from]-=trace;c.heat[from]-=q;
                if(to<0){
                    c.cup[s][from-c.n]+=amount;c.cupTag[s][from-c.n]+=trace;c.sinkJ+=q;
                }else{
                    c.delta[s][to]+=amount;c.dtag[s][to]+=trace;c.heat[to]+=q;
                    if(from>=c.n&&to>=c.n)c.wellExchange+=x*Coupled.RHO[s];
                }
            }
            for(int i=0;i<c.N;i++){
                c.mob[s][i]+=c.delta[s][i];c.tag[s][i]+=c.dtag[s][i];c.last[s][i]=-c.delta[s][i]*Coupled.RHO[s]*1e6/c.dt;
                if(!(c.ret[s][i]>=0 && c.mob[s][i]>=0 && c.tag[s][i]>=0 && c.tag[s][i]<=c.mob[s][i]+1e-19))
                    throw new ArithmeticException("inventory "+i);
            }
        }
        for(int i=0;i<c.N;i++)c.heat[i]+=c.t[i]*c.cp[i];
        c.refresh();
        for(int i=0;i<c.N;i++){
            if(c.cp[i]>0)c.t[i]=c.heat[i]/c.cp[i];
            if(!(c.t[i]>=55-1e-8&&c.t[i]<=90+1e-8))throw new ArithmeticException("temperature");
        }
    }
}
