package org.gastronomica;

import org.gastronomica.oil.OilTransfer.Oil;
import java.util.Objects;
import static org.gastronomica.Checks.range;

/**
 * One-dimensional, depth-averaged Newtonian film in a level channel.
 * Prescribed viscosity, no slip and no inertia, capillarity or evaporation.
 * Passive heat advection and vertical exchange only. The bath also removes
 * the gravitational energy dissipated by flow. No wetting-front prediction.
 */
public final class GravityCurrent {
    public static final String VERSION = "gravity-current/1";
    private static final double G = 9.80665;
    private final Oil oil;
    private final double dx, width, cp, plateC, conductance, diffusivity, massScale;

    public GravityCurrent(Oil oil, double cellM, double widthM, double cpJPerKgK,
                          double plateC, double conductanceWPerM2K) {
        this.oil = Objects.requireNonNull(oil);
        dx = range("cell m",cellM,1e-7,1);
        width = range("width m",widthM,1e-6,100);
        cp = range("capacity J/kg/K",cpJPerKgK,1,1e5);
        this.plateC = range("plate C",plateC,0,100);
        conductance = range("conductance",conductanceWPerM2K,0,1e6);
        diffusivity = oil.densityKgM3()*G/(12*oil.viscosityPaS());
        massScale = dx*width*oil.densityKgM3();
    }

    public State initial(double[] depthM, double[] temperatureC) {
        if (depthM.length < 2 || depthM.length != temperatureC.length)
            throw new IllegalArgumentException("Mismatched or short profiles");
        double[] h = depthM.clone(), t = temperatureC.clone();
        for (int i=0;i<h.length;i++) {
            range("initial depth",h[i],0,.1);
            range("temperature C",t[i],0,100);
        }
        return new State(h,t,0,0,0);
    }

    /** Zero-flux ends. Geometry and sensible energy are returned per full channel. */
    public final class State {
        private final double[] h,t;
        private final double time,heat,dissipation;

        private State(double[] h,double[] t,double time,double heat,double dissipation) {
            this.h=h;
            this.t=t;
            this.time=time;
            this.heat=heat;
            this.dissipation=dissipation;
        }

        public double timeS() { return time; }
        public int cells() { return h.length; }
        public double depthM(int i) { return h[i]; }
        public double temperatureC(int i) {
            if (h[i]==0) throw new IllegalStateException("No liquid in cell");
            return t[i];
        }
        public double heatJ() { return heat; }
        public double dissipationJ() { return dissipation; }
        public double massKg() {
            double sum=0;
            for (double z:h) sum+=z;
            return sum*massScale;
        }
        /** Sensible energy relative to 0 degrees C. */
        public double energyJ() {
            double sum=0;
            for (int i=0;i<h.length;i++) sum+=h[i]*t[i];
            return massScale*cp*sum;
        }
        public double potentialJ() {
            double sum=0;
            for (double z:h) sum+=z*z;
            return .5*massScale*G*sum;
        }
        public double maxStepS() {
            double z=0;
            for (double d:h) z=Math.max(d,z);
            return dx*dx/(8*diffusivity*z*z*z);
        }

        public State advance(double dt, int count) {
            range("dt s",dt,1e-12,1e6);
            if (dt>maxStepS() || count<0) throw new IllegalArgumentException("Unstable film step or negative count");
            if (count==0) return this;
            int n=h.length;
            double[] depth=h.clone(), temp=t.clone(), next=new double[n], after=new double[n];
            double[] flux=new double[n+1];
            double multiplier=diffusivity*dt/(dx*dx);
            double q=heat, loss=dissipation, clock=time;
            for (int j=0;j<count;j++) {
                double work=0;
                for (int i=1;i<n;i++) {
                    double l=depth[i-1], r=depth[i];
                    // Flux integrated over dt per cell length, signed to the right.
                    flux[i]=multiplier*(l-r)*(l+r)*(l*l+r*r);
                    work+=flux[i]*(l-r);
                }
                for (int i=0;i<n;i++) {
                    double delta=flux[i]-flux[i+1];
                    next[i]=depth[i]+delta;
                    work-=.5*delta*delta;
                    if (!(next[i]>=0)) throw new ArithmeticException("Negative film depth");
                    if (next[i]==0) { after[i]=0; continue; }
                    // Only incoming liquid changes the local mean temperature.
                    double mixed=temp[i];
                    if (depth[i]==0) {
                        // A dry site has no temperature. Combine only actual donors.
                        mixed=flux[i]>0 ? temp[i-1] : temp[i+1];
                        if (flux[i]>0 && flux[i+1]<0)
                            mixed+=(-flux[i+1]/next[i])*(temp[i+1]-mixed);
                    } else {
                        if (flux[i]>0) mixed+=flux[i]/next[i]*(temp[i-1]-temp[i]);
                        if (flux[i+1]<0) mixed-=flux[i+1]/next[i]*(temp[i+1]-temp[i]);
                    }
                    double rate=conductance==0?0:conductance*dt/(oil.densityKgM3()*cp*next[i]);
                    double rise=(plateC-mixed)*-StrictMath.expm1(-rate);
                    after[i]=mixed+rise;
                    q+=massScale*next[i]*cp*rise;
                    if (!Double.isFinite(after[i])) throw new ArithmeticException("Nonfinite film energy");
                }
                if (!(work>=0)) throw new ArithmeticException("Invalid gravity work");
                loss+=massScale*G*work;
                double[] swap=depth; depth=next; next=swap;
                swap=temp; temp=after; after=swap;
                if (clock+dt==clock) throw new ArithmeticException("Unresolved film time");
                clock+=dt;
            }
            return new State(depth,temp,clock,q,loss);
        }
    }
}
