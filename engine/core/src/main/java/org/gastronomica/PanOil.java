package org.gastronomica;

import java.util.Arrays;
import java.util.concurrent.CancellationException;

/**
 * One-way thermal probe for an unconstrained Newtonian film on a shallow floor.
 * SI except temperatures in Celsius and tilt in degrees. Positive tilt lowers +x.
 * Gravity and no-slip lubrication only. No surface or contact-line properties,
 * resolved inertia, heat storage, evaporation or internal material labels.
 * Thread-confined. The caller prescribes temperature, orientation and duration.
 */
public final class PanOil {
    public static final String VERSION = "pan-oil/1";
    public static final double RHO = Bridge.RHO, G = 9.80665, R = .1;
    private final int n, count;
    private final double dx, area, maxBedStep;
    private final Bridge.Curve curve;
    private final double[] x, bed, h, u, delta, mu, head;
    private final boolean[] inside;
    private long steps;
    private double loss;

    private static void check(boolean test,String message) {
        if (!test) throw new IllegalArgumentException(message);
    }

    /** edgeRiseM=0 gives the flat disk. The optional shallow upturn starts at 80 mm radius. */
    public PanOil(int n, double[] viscosityPaS35_50_65, double edgeRiseM) {
        check(n>=8 && (long)n*n<=Integer.MAX_VALUE && (long)n*n*80<Runtime.getRuntime().maxMemory()/2,
              "Film needs at least 8 by 8 cells and room for the arrays");
        check(viscosityPaS35_50_65.length==3,"Three dynamic viscosities required");
        curve=new Bridge.Curve(viscosityPaS35_50_65[0],viscosityPaS35_50_65[1],viscosityPaS35_50_65[2]);
        check(edgeRiseM>=0 && edgeRiseM<=.0006,"Shallow edge rise must be 0 to 0.6 mm");
        this.n=n; count=n*n; dx=2*R/n; area=dx*dx;
        x=new double[n];
        inside=new boolean[count]; bed=new double[count]; h=new double[count]; u=new double[count];
        mu=new double[count]; delta=new double[count]; head=new double[count];
        for(int j=0;j<n;j++) x[j]=(j+.5-n*.5)*dx;
        for(int i=0;i<count;i++) {
            double r=Math.hypot(x[i%n],x[i/n]);
            inside[i]=r<=R;
            double s=Math.max(0,(r-.08)/.02);
            if(inside[i]) bed[i]=s*s*edgeRiseM;
        }
        maxBedStep=2*edgeRiseM/.02*dx;
    }
    public double bed(int i){return bed[i];}
    public boolean inside(int i){return inside[i];}
    public double[] depth(){return h.clone();}
    public double volume(){return area*sum(h);}
    public long steps(){return steps;}
    /** Gravitational energy dissipated, exported to the imposed thermal environment in this limit. */
    public double loss(){return loss;}
    public double viscosity(double tempC) {
        check(tempC>=35 && tempC<=65,"Film only qualified from 35 to 65 °C");
        return curve.mu(tempC);
    }
    private static double sum(double[] a) {
        double s=0, c=0;
        for(double v:a){double y=v-c,t=s+y;c=(t-s)-y;s=t;}
        return s;
    }

    /** Replace the initial field with a sampled paraboloid normalised by volume. */
    public void seed(double volumeM3,double radiusM,double xM,double yM) {
        check(volumeM3>0 && Double.isFinite(volumeM3) && radiusM>=dx &&
              Math.hypot(xM,yM)+radiusM<=R, "Place a positive deposit of radius >= one cell inside the floor");
        for(int i=0;i<count;i++) {
            double a=(x[i%n]-xM)/radiusM, b=(x[i/n]-yM)/radiusM;
            u[i]=inside[i]?Math.max(0,1-a*a-b*b):0;
        }
        double scale=volumeM3/(area*sum(u));
        check(scale>=Double.MIN_NORMAL,"Unrepresentable volume");
        for(int i=0;i<count;i++) u[i]*=scale;
        restore(u);
    }

    /** Depth is the dynamic state. Restore accumulated diagnostics separately if continuing their history. */
    public void restore(double[] depthM) {restore(depthM,0,0);}
    public void restore(double[] depthM,double lostJ,long substeps) {
        check(depthM.length==count && lostJ>=0 && Double.isFinite(lostJ) && substeps>=0,"Invalid film checkpoint");
        for(int i=0;i<count;i++)
            check(depthM[i]>=0 && depthM[i]<=.003 && (inside[i] || depthM[i]==0),"Invalid depth or fluid beyond floor");
        System.arraycopy(depthM,0,h,0,count);
        steps=substeps; loss=lostJ;
    }

    private static double angle(double degrees) {
        check(Math.abs(degrees)<=5,"Use quasi-static orientations within ±5 degrees");
        return Math.toRadians(degrees);
    }

    /** Rotate around the y axis at the floor centre. Difference at fixed h gives external work. */
    public double potential(double tiltDegrees) {
        double a=angle(tiltDegrees), s=Math.sin(a), c=Math.cos(a), e=0;
        for(int i=0;i<count;i++) e+=h[i]*(c*(bed[i]+.5*h[i])-s*x[i%n]);
        return e*RHO*G*area;
    }

    /**
     * Face transfer in metres of column height over the step.
     * Central quartic diffusion on a level bed, limited to the donor's cubic mobility
     * when a thinner column stands higher. Viscosity is evaluated on the donating side.
     */
    private double edge(int i,int j,double factor) {
        double d=head[i]-head[j];
        int up=d>0?i:j;
        double a=u[up];
        if(a==0 || d==0) return 0;
        double b=u[up==i?j:i];
        double mobility=a<b?a*a*a:.25*(a+b)*(a*a+b*b);
        double flux=factor*d*mobility/mu[up];
        delta[i]-=flux;
        delta[j]+=flux;
        return d*flux;
    }

    /** Frozen local temperatures per call, explicit conservative subcycling. Any failure leaves h unchanged. */
    public void advance(double[] tempC,double seconds,double tiltDegrees) {
        check(tempC.length==count && seconds>0 && Double.isFinite(seconds),"Check film temperatures and duration");
        double a=angle(tiltDegrees), s=Math.sin(a), c=Math.cos(a);
        double db=c*maxBedStep+Math.abs(s)*dx;
        double remaining=seconds, dissipated=loss;
        long nstep=steps;
        System.arraycopy(h,0,u,0,count);
        Arrays.fill(mu,0);
        while(remaining>0) {
            if(Thread.currentThread().isInterrupted()) throw new CancellationException("Film cancelled");
            double rate=0;
            for(int i=0;i<count;i++) {
                double v=u[i];
                head[i]=c*(bed[i]+v)-s*x[i%n];
                if(v>0) {
                    if(mu[i]==0) mu[i]=viscosity(tempC[i]);
                    rate=Math.max(rate,v*v*(c*v+db)/mu[i]);
                }
            }
            double coeff=RHO*G/(3*area);
            double dt=rate==0?remaining:Math.min(remaining,.16/(coeff*rate));
            check(dt>0 && remaining-dt<remaining,"Film timestep below representable time");
            Arrays.fill(delta,0);
            double drop=0;
            for(int i=0;i<count;i++) if(inside[i]) {
                if(i%n<n-1 && inside[i+1]) drop+=edge(i,i+1,dt*coeff);
                if(i+n<count && inside[i+n]) drop+=edge(i,i+n,dt*coeff);
            }
            double correction=0;
            for(int i=0;i<count;i++) {
                double d=delta[i];
                correction+=d*d;
                u[i]+=d;
                check(u[i]>=0 && u[i]<=.003,"Invalid inventory or >3 mm depth. Review thin-film assumptions.");
                if(u[i]>0 && mu[i]==0) mu[i]=viscosity(tempC[i]);
            }
            double lossStep=drop-.5*c*correction;
            check(lossStep>=0,"Potential energy increased at fixed orientation");
            dissipated+=lossStep*RHO*G*area;
            remaining-=dt;
            nstep=Math.incrementExact(nstep);
        }
        check(Double.isFinite(dissipated) && area*Math.abs(sum(u)-sum(h))<=3e-17,"Film volume or work failure");
        System.arraycopy(u,0,h,0,count);
        steps=nstep;
        loss=dissipated;
    }
}
