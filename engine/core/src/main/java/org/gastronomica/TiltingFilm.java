package org.gastronomica;

import static org.gastronomica.Checks.range;

/**
 * One-dimensional, continuously wetted, capped strip. No dry front or
 * capillarity. Two conservative labels of ONE liquid, depth mixed, with
 * a finite isothermal support. SI except °C and commanded degrees.
 * Mutable single writer. Cancellation between steps leaves a valid prefix.
 */
public final class TiltingFilm {
    public static final String VERSION = "tilting-film/1";
    private static final double G = 9.80665;

    /** Fixed density, sensible heat and conductivity. Two-point viscosity law. */
    public record Fluid(double rho, double cp, double k, double lowC, double highC,
                        double lowPaS, double highPaS) {
        public Fluid {
            range("density",rho,100,5000);
            range("heat capacity",cp,10,10000);
            range("conductivity",k,0,10);
            range("low C",lowC,-100,200);
            range("high C",highC,lowC+1e-6,250);
            range("low viscosity",lowPaS,1e-6,1000);
            range("high viscosity",highPaS,1e-6,1000);
        }

        /** Linear in inverse absolute temperature for log viscosity. */
        public double viscosity(double t) {
            range("liquid temperature",t,lowC,highC);
            double f=(t-lowC)/(highC-lowC)*(highC+273.15)/(t+273.15);
            return lowPaS*StrictMath.exp(f*StrictMath.log(highPaS/lowPaS));
        }
    }

    public record Budget(double timeS, long steps, double leftOriginKg, double rightOriginKg,
                         double liquidJ, double plateC, double potentialJ, double workJ,
                         double dissipatedJ, double residualJ) {}

    private final Fluid f;
    private final double dx,width,kgPerM,plateCapacity,contact,initial;
    private final int n;
    private final double[] a,b,t,m,h,mu,q,conduct,out,da,db,heat;
    private double plate,sin,cos=1,work,diss,time;
    private long steps;

    /** First half of strip is tagged A. Contact is in W/m²/K. */
    public TiltingFilm(Fluid fluid, double length, double width, double[] depths,
                       double[] temperatures, double plateC, double plateJK, double contact) {
        f=fluid;
        n=depths.length;
        if(n<2 || n%2!=0 || n!=temperatures.length) throw new IllegalArgumentException("even paired grid");
        dx=range("length",length,1e-5,10)/n;
        this.width=range("width",width,1e-5,10);
        kgPerM=f.rho*width*dx;
        plateCapacity=range("support capacity",plateJK,1e-5,1e7);
        this.contact=range("contact",contact,0,1e6)*width*dx;
        plate=range("support temperature",plateC,f.lowC,f.highC);
        a=new double[n]; b=new double[n]; t=temperatures.clone();
        m=new double[n]; h=new double[n]; mu=new double[n];
        q=new double[n]; conduct=new double[n]; out=new double[n];
        da=new double[n]; db=new double[n]; heat=new double[n];
        for(int i=0;i<n;i++) {
            (i<n/2?a:b)[i]=kgPerM*range("initial depth",depths[i],1e-9,.1);
            f.viscosity(t[i]);
        }
        initial=energy();
    }

    public int cells(){ return n; }
    public double depth(int i){return (a[i]+b[i])/kgPerM;}
    public double temperature(int i){return t[i];}
    public double originA(int i){return a[i];}
    public double originB(int i){return b[i];}
    private double x(int i){return (i+.5-n*.5)*dx;}
    private double potential(){
        double u=0;
        for(int i=0;i<n;i++) u+=(a[i]+b[i])*(cos*.5*depth(i)+sin*x(i));
        return G*u;
    }
    private double sensible(){
        double e=0;
        for(int i=0;i<n;i++) e+=(a[i]+b[i])*t[i];
        return e*f.cp;
    }
    private double energy(){return potential()+sensible()+plate*plateCapacity;}

    public Budget budget(){
        double u=0,v=0;
        for(int i=0;i<n;i++){u+=a[i];v+=b[i];}
        return new Budget(time,steps,u,v,sensible(),plate,potential(),work,diss,energy()-initial-work);
    }

    /** Rotate about the midpoint holding volumes fixed. Right end positive uphill. */
    public void tilt(double degrees) {
        double angle=StrictMath.toRadians(range("inclination",degrees,-5,5));
        double old=potential();
        sin=StrictMath.sin(angle); cos=StrictMath.cos(angle);
        work+=potential()-old;
    }

    /** Signed mass flux at the face to the right of i, kg/s. */
    public double flux(int i) {
        if(i<0 || i>=n) throw new IndexOutOfBoundsException(i);
        if(i==n-1) return 0;
        return kgPerM*diffusion(depth(i),depth(i+1),f.viscosity(t[i]),f.viscosity(t[i+1]))
                *drop(i)/(dx*dx);
    }

    private double drop(int i){return cos*(depth(i)-depth(i+1))-sin*dx;}
    private double diffusion(double l,double r,double ml,double mr){
        return f.rho*G*(l+r)*(l*l+r*r)/(6*(ml+mr));
    }

    /** Advance exactly to an event time, reducing the step by transport and thermal row bounds. */
    public void advanceTo(double until,double maxStep,double safety) {
        range("target seconds",until,time,1e10);
        range("step seconds",maxStep,Double.MIN_NORMAL,1e10);
        range("step safety",safety,Double.MIN_NORMAL,.95);
        while(time<until){
            if(Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
            double fastest=n*contact/plateCapacity;
            for(int i=0;i<n;i++){
                m[i]=a[i]+b[i]; h[i]=m[i]/kgPerM; mu[i]=f.viscosity(t[i]);
                out[i]=da[i]=db[i]=heat[i]=0;
            }
            for(int i=0;i<n-1;i++){
                double k=diffusion(h[i],h[i+1],mu[i],mu[i+1])/(dx*dx);
                fastest=Math.max(fastest,2*cos*k);
                q[i]=kgPerM*k*drop(i);
                out[q[i]>0?i:i+1]+=Math.abs(q[i]);
                conduct[i]=f.k*width*.5*(h[i]+h[i+1])/dx;
            }
            for(int i=0;i<n;i++)
                fastest=Math.max(fastest,(out[i]+(contact+conduct[i]+(i>0?conduct[i-1]:0))/f.cp)/m[i]);
            double dt=Math.min(until-time,Math.min(maxStep,safety/fastest));
            if(!(time+dt>time)) throw new ArithmeticException("unresolved step");
            double loss=0,exchange=0;
            for(int i=0;i<n-1;i++){
                int from=q[i]>0?i:i+1, to=2*i+1-from;
                double fraction=Math.abs(q[i])*dt/m[from];
                double u=fraction*a[from],v=fraction*b[from];
                da[from]-=u; db[from]-=v; da[to]+=u; db[to]+=v;
                heat[to]+=(u+v)*f.cp*(t[from]-t[to]);
                double conduction=dt*conduct[i]*(t[i+1]-t[i]);
                heat[i]+=conduction; heat[i+1]-=conduction;
                loss+=G*Math.abs(drop(i))*(u+v);
            }
            // Discrete potential is quadratic. Return the exact decrease to the support.
            for(int i=0;i<n;i++){
                double dm=da[i]+db[i];
                loss-=.5*G*cos*dm*dm/kgPerM;
                double transfer=dt*contact*(plate-t[i]);
                exchange+=transfer;
                double next=t[i]+(heat[i]+transfer)/(f.cp*(m[i]+dm));
                if(!(a[i]+da[i]>=0 && b[i]+db[i]>=0 && (m[i]+dm)/kgPerM>=1e-9
                        && next>=f.lowC && next<=f.highC)) throw new ArithmeticException("outside wet liquid domain");
                heat[i]=next;
            }
            double support=plate+(loss-exchange)/plateCapacity;
            if(!(loss>=0 && support>=f.lowC && support<=f.highC))
                throw new ArithmeticException("support temperature or dissipation outside domain");
            for(int i=0;i<n;i++){a[i]+=da[i]; b[i]+=db[i]; t[i]=heat[i];}
            plate=support; diss+=loss; steps++;
            time=dt==until-time?until:time+dt;
        }
    }
}
