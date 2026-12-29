package org.gastronomica;

import java.util.Arrays;
import java.util.concurrent.CancellationException;
import static org.gastronomica.Checks.range;

/**
 * A closed Cartesian volume with a stationary, vented scaffold. One liquid with
 * two origin labels. Local thermal equilibrium with the scaffold. The mobility
 * and retention pressure are synthetic, not a free-surface closure.
 * All quantities in SI except Celsius. Mutable, thread-confined.
 */
public final class PoreVolume {
    public static final String VERSION="vented-volume/1";
    /** Bulk properties of the control volume, including the empty scaffold's
     * volumetric heat capacity and effective conductivity. */
    public record Medium(TiltingFilm.Fluid liquid, double voidFraction, double permeability,
                         double stiffnessPa, double bulkCapacity, double conduction,
                         double contact, double bathC) {
        public Medium {
            range("porosity",voidFraction,1e-6,1);
            range("permeability",permeability,0,1);
            range("storage",stiffnessPa,0,1e9);
            range("capacity",bulkCapacity,1,1e10);
            range("conductivity",conduction,0,1e5);
            range("contact",contact,0,1e7);
            range("bath",bathC,liquid.lowC(),liquid.highC());
            if(conduction==0 && contact!=0)throw new IllegalArgumentException("Isolated matrix needs zero contact");
        }
    }
    /** Body acceleration in vessel coordinates. */
    public record Gravity(double x,double y,double z) {
        public Gravity {
            range("acceleration",Math.hypot(Math.hypot(x,y),z),0,1000);
        }
    }
    public record Budget(double second,long steps,double aKg,double bKg,double sensibleJ,
                         double potentialJ,double workJ,double bathJ,double heatingJ,
                         double inletJ,double pumpJ,double errorJ,double contactM2,double xM,double yM,double zM) {}
    private final int n,N,plane;
    private final Medium model;
    private final double d,cell,pore,fullKg,liquidCapacity,matrix,link,basal,storage,conduct;
    private Gravity g;
    private double[] a,b,e;
    private final double[] t,s,mu,out,inA,inB,flowHeat,loss;
    private double current,work,heat,diss,initial,totalA,totalB,admitted,pump;
    private long steps;

    /** Initial a and b arrays are fractions of local pore volume. X fastest.
     * The origin is the low corner. Zero oil is admissible everywhere. */
    public PoreVolume(Medium m,int n,double length,Gravity gravity,double[] a,double[] b,double[] temp) {
        if(n<2)throw new IllegalArgumentException("Need neighbour cells");
        this.n=n;plane=Math.multiplyExact(n,n);N=Math.multiplyExact(plane,n);
        if(a.length!=N||b.length!=N||temp.length!=N)throw new IllegalArgumentException("Input shape");
        model=m;this.g=java.util.Objects.requireNonNull(gravity);
        d=range("length",length,1e-6,100)/n;
        cell=d*d*d;pore=cell*m.voidFraction;fullKg=pore*m.liquid.rho();
        liquidCapacity=fullKg*m.liquid.cp();matrix=m.bulkCapacity*cell;
        link=m.conduction*d;
        basal=m.contact==0?0:d*d/(1/m.contact+d/(2*m.conduction));
        storage=m.stiffnessPa;conduct=m.permeability/(m.voidFraction*d*d);
        this.a=a.clone();this.b=b.clone();e=new double[N];
        t=new double[N];mu=new double[N];s=new double[N];out=new double[N];
        inA=new double[N];inB=new double[N];flowHeat=new double[N];loss=new double[N];
        for(int i=0;i<N;i++){
            check(a[i],b[i],temp[i]);
            e[i]=(matrix+liquidCapacity*(a[i]+b[i]))*(temp[i]-m.liquid.lowC());
        }
        var r=measure();
        totalA=r.aKg;totalB=r.bKg;initial=r.sensibleJ+r.potentialJ;
    }
    private void check(double x,double y,double temp){
        if(!(x>=0 && y>=0 && x+y<=1))throw new IllegalArgumentException("Outside pore capacity");
        range("temperature",temp,model.liquid.lowC(),model.liquid.highC());
    }
    public int size(){return n;}
    public double pitch(){return d;}
    public double fullKg(){return fullKg;}
    public double originA(int i){return a[i];}
    public double originB(int i){return b[i];}
    public double fraction(int i){return a[i]+b[i];}
    private double decode(double energy,double occupancy){
        double cap=matrix+liquidCapacity*occupancy;
        double lo=model.liquid.lowC(),hi=model.liquid.highC();
        // Preserve the exact encoded endpoint even if the division would round up.
        double upper=cap*(hi-lo);
        if(!(energy>=0 && energy<=upper))throw new IllegalArgumentException("Energy outside temperature interval");
        return energy==upper?hi:lo+energy/cap;
    }
    public double temperature(int i){return decode(e[i],fraction(i));}
    public double second(){return current;}
    public Gravity gravity(){return g;}
    public Medium medium(){return model;}
    /** A fork retains the original energy datum and the exact state. */
    public PoreVolume fork(){
        for(int i=0;i<N;i++)t[i]=temperature(i);
        var v=new PoreVolume(model,n,d*n,g,a,b,t);
        System.arraycopy(e,0,v.e,0,N);
        v.initial=initial;v.totalA=totalA;v.totalB=totalB;v.work=work;
        v.admitted=admitted;v.pump=pump;v.heat=heat;v.diss=diss;v.steps=steps;v.current=current;
        return v;
    }
    /** Tilt is an instantaneous change in potential. No impulse is modelled. */
    public void tilt(Gravity next){
        var r=measure();
        double dw=(g.x-next.x)*r.xM+(g.y-next.y)*r.yM+(g.z-next.z)*r.zM;
        work+=dw*(r.aKg+r.bKg);
        g=next;
    }
    // Compensated sums keep global diagnostics useful under refinement.
    private static final class Sum {
        double v,c;
        void add(double x){double y=x-c,w=v+y;c=(w-v)-y;v=w;}
    }
    private Budget measure(){
        var aa=new Sum();var bb=new Sum();var u=new Sum();var h=new Sum();
        var x=new Sum();var y=new Sum();var z=new Sum();var q=new Sum();
        for(int i=0;i<N;i++){
            double v=fraction(i),m=fullKg*v;
            aa.add(fullKg*a[i]);bb.add(fullKg*b[i]);u.add(e[i]);
            x.add(m*d*(i%n+.5));y.add(m*d*(i/n%n+.5));z.add(m*d*(i/plane+.5));
            h.add(.5*pore*storage*v*v);
            if(i<plane)q.add(v*d*d);
        }
        double pot=h.v-g.x*x.v-g.y*y.v-g.z*z.v;
        double kg=aa.v+bb.v,f=kg>0?1/kg:0;
        return new Budget(current,steps,aa.v,bb.v,u.v,pot,work,heat,diss,
                admitted,pump,(pot+u.v)-initial-work-heat-admitted-pump,q.v,x.v*f,y.v*f,z.v*f);
    }
    /** Audit both labels and combined energy. Heating from dissipation is internal. */
    public Budget audit(){
        var v=measure();
        if(!(Math.abs(v.aKg-totalA)<=1e-11*Math.max(1e-6,totalA)
          && Math.abs(v.bKg-totalB)<=1e-11*Math.max(1e-6,totalB)
          && Math.abs(v.errorJ)<=1e-10*(1+Math.abs(initial)+Math.abs(work)+Math.abs(heat)+Math.abs(admitted)+pump)))
            throw new IllegalStateException("Conservation failure "+v);
        return v;
    }
    // Accumulate fluxes from a single old state. Rate returned is an upper
    // bound per face for donor depletion AND receiver void consumption.
    private double pair(int i,int j,double drive){
        double delta=storage*(s[i]-s[j])+drive;
        double k=2*conduct/(mu[i]+mu[j]);
        double r=k*Math.abs(delta);
        int l=delta>0?i:j,h=delta>0?j:i;
        double f=r*(1-s[h]);
        out[l]+=f;
        inA[h]+=a[l]*f;inB[h]+=b[l]*f;
        double q=f*s[l];
        double power=.5*pore*q*Math.abs(delta);
        loss[i]+=power;loss[j]+=power;
        double exchange=link*(t[i]-t[j])+Math.copySign(q,delta)*liquidCapacity*(t[l]-model.liquid.lowC());
        flowHeat[i]-=exchange;flowHeat[j]+=exchange;
        return r;
    }
    /** Admit compatible liquid at the cell centre with its gravitational potential.
     * Pressure work supplies incremental storage energy and dissipates the remainder
     * locally. The caller must retain any constant reference enthalpy per kg such
     * as the latent offset of a single liquid population. Reject pressure overshoot. */
    public void admit(int i,boolean first,double kg,double temp,double pressurePa){
        if(i<0||i>=N)throw new IllegalArgumentException("Cell");
        range("incoming temperature",temp,model.liquid.lowC(),model.liquid.highC());
        range("supply pressure",pressurePa,0,1e12);
        double old=fraction(i),ds=kg/fullKg;
        if(!(kg>0&&old+ds>old&&old+ds<=1&&pressurePa>=storage*(old+ds)))
            throw new IllegalArgumentException("Invalid increment, capacity or backpressure");
        double volume=kg/model.liquid.rho();
        double pWork=volume*pressurePa;
        double q=volume*(pressurePa-storage*(old+.5*ds));
        double thermal=kg*model.liquid.cp()*(temp-model.liquid.lowC());
        double grav=-kg*d*((i%n+.5)*g.x+(i/n%n+.5)*g.y+(i/plane+.5)*g.z);
        double aa=a[i]+(first?ds:0),bb=b[i]+(first?0:ds);
        double next=e[i]+thermal+q;
        check(aa,bb,decode(next,aa+bb));
        if(first)totalA+=kg;else totalB+=kg;
        a[i]=aa;b[i]=bb;e[i]=next;pump+=pWork;admitted+=thermal+grav;diss+=q;
    }
    /** Signed superficial volumetric flux in m/s at a positive-axis cell face. */
    public double flux(int i,int axis){
        if(i<0||i>=N||axis<0||axis>2)throw new IllegalArgumentException("Cell or axis");
        int stride=axis==0?1:axis==1?n:plane;
        if((i/stride)%n==n-1)return 0;
        int j=i+stride;
        double dv=(axis==0?g.x:axis==1?g.y:g.z)*model.liquid.rho()*d;
        double dp=storage*(fraction(i)-fraction(j))+dv;
        double mobility=dp>0?fraction(i)*(1-fraction(j)):fraction(j)*(1-fraction(i));
        return 2*model.permeability*dp*mobility/(d*(model.liquid.viscosity(temperature(i))+model.liquid.viscosity(temperature(j))));
    }
    /** Integrate to an exact event boundary. No partial step becomes visible on refusal. */
    public void advance(double target,double limit,double safety){
        range("time",target,current,1e9);range("step",limit,1e-12,1e9);range("safety",safety,1e-6,.95);
        while(current<target){
            if(Thread.currentThread().isInterrupted())throw new CancellationException();
            double minMu=Double.POSITIVE_INFINITY;
            for(int i=0;i<N;i++){
                s[i]=a[i]+b[i];t[i]=temperature(i);
                mu[i]=model.liquid.viscosity(t[i]);minMu=Math.min(minMu,mu[i]);
            }
            Arrays.fill(out,0);Arrays.fill(inA,0);Arrays.fill(inB,0);
            Arrays.fill(flowHeat,0);Arrays.fill(loss,0);
            double max=0,rhod=model.liquid.rho()*d;
            for(int i=0;i<N;i++){
                if(i%n!=n-1)max=Math.max(max,pair(i,i+1,rhod*g.x));
                if(i/n%n!=n-1)max=Math.max(max,pair(i,i+n,rhod*g.y));
                if(i<N-plane)max=Math.max(max,pair(i,i+plane,rhod*g.z));
            }
            double rate=Math.max(6*max+(6*link+basal)/matrix,6*storage*conduct/minMu);
            double dt=Math.min(target-current,Math.min(limit,safety/rate));
            double end=dt==target-current?target:current+dt;
            // Integrate exactly the interval represented by the public clock, never more than the bound.
            if(end-current>dt)end=Math.nextDown(end);
            dt=end-current;
            if(!(end>current && dt*rate<=safety*(1+1e-14)))throw new IllegalStateException("Unresolved clock or stability limit");
            double wall=0,friction=0;
            for(int i=0;i<N;i++){
                double f=dt*out[i];
                double da=inA[i]-out[i]*a[i],db=inB[i]-out[i]*b[i];
                double aa=a[i]*(1-f)+dt*inA[i],bb=b[i]*(1-f)+dt*inB[i];
                double ds=dt*(da+db);
                double q=dt*loss[i]-.5*pore*storage*ds*ds;
                if(!(q>=0))throw new IllegalStateException("Negative dissipation");
                double w=i<plane?basal*s[i]*(model.bathC-t[i])*dt:0;
                double ee=e[i]+dt*flowHeat[i]+w+q;
                check(aa,bb,decode(ee,aa+bb));
                // Reuse scratch now that all old-state fluxes have been assembled.
                inA[i]=aa;inB[i]=bb;flowHeat[i]=ee;
                wall+=w;friction+=q;
            }
            System.arraycopy(inA,0,a,0,N);System.arraycopy(inB,0,b,0,N);
            System.arraycopy(flowHeat,0,e,0,N);
            heat+=wall;diss+=friction;steps++;current=end;
        }
    }
}
