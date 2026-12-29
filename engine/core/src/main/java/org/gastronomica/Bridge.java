package org.gastronomica;

import static java.lang.Math.*;

/** Finite, vented, circular liquid bridge. All lengths in metres. No material labels. */
public final class Bridge {
    private Bridge(){}
    public static final double R=.010, AREA=PI*R*R, RHO=900, CV=RHO*2000, K=.15;
    private static void check(boolean ok,String why){if(!ok)throw new IllegalArgumentException(why);}
    private static boolean within(double x,double lo,double hi){return lo<=x&&x<=hi;}

    /** Dynamic viscosity in Pa s, log-linear interpolation at 35, 50 and 65 °C.
     * A single constant is also usable in the wider synthetic test window. */
    public record Curve(double a,double b,double c) {
        public Curve {
            for(double x:new double[]{a,b,c})check(within(x,.005,.3),"Viscosity outside 5–300 mPa s");
        }
        public double mu(double t){
            if(a==b&&a==c){
                check(within(t,0,80),"Synthetic thermal test domain 0–80 °C");
                return a;
            }
            check(within(t,35,65),"Three-point curve restricted to 35–65 °C");
            return t<50?a*pow(b/a,(t-35)/15):b*pow(c/b,(t-50)/15);
        }
    }
    public record Drive(double load,double bath){
        public Drive {check(within(load,0,.1)&&within(bath,0,80),"Check downward force (N) and bath (°C)");}
    }
    public record Rig(int n,double stop,double initial,double volume,double start,
                      double resistance,double capacity,Curve curve){
        public Rig {
            check(n>=1&&n<=1000000,"Choose a storable depth grid");
            check(within(stop,20e-6,initial)&&initial<=500e-6,"Check clearance and stops (20–500 µm)");
            check(within(volume,0,AREA*initial),"Negative charge or overflow at start");
            if(volume==0)check(initial==stop,"A dry raised plate has no quasi-static balance");
            else check(sqrt(volume/(PI*initial))>=20*initial,"Bridge too narrow for slender approximation");
            check(within(resistance,0,.01)&&within(capacity,.01,1000),"Check base resistance and plate heat capacity");
            curve.mu(start);
        }
        public double volumeAt(double gap){return min(volume,AREA*gap);}
        public double area(double gap){return min(AREA,volume/gap);}
    }
    public record State(double time,double gap,double lid,double[] t,double outJ,double heatJ,
                        double workJ,double edgeAt,double stopAt) {
        public State {t=t.clone();}
        public double[] t(){return t.clone();}
        public double at(int i){return t[i];}
        public double mean(){double sum=0;for(double v:t)sum+=v;return sum/t.length;}
        public double residual(Rig r){
            return r.capacity*(lid-r.start)+CV*(r.volumeAt(gap)*mean()-r.volume*r.start)+outJ-workJ-heatJ;
        }
    }
    public static State prime(Rig r){
        double[] cells=new double[r.n];
        java.util.Arrays.fill(cells,r.start);
        return new State(0,r.initial,r.start,cells,0,0,0,r.volume==AREA*r.initial?0:-1,r.initial==r.stop?0:-1);
    }
    public static void validate(Rig r,State s){
        check(s.t.length==r.n&&within(s.gap,r.stop,r.initial)&&s.time>=0&&Double.isFinite(s.time),"Invalid state geometry");
        check(within(s.edgeAt,-1,s.time)&&within(s.stopAt,-1,s.time)
              &&s.outJ>=0&&s.workJ>=0&&Double.isFinite(s.residual(r)),"Invalid event or energy state");
        check(abs(s.residual(r))<1e-8,"Energy residual reaches 1e-8 J. Inspect conditioning or duration.");
        r.curve.mu(s.lid);
        for(double v:s.t)r.curve.mu(v);
    }

    /** Mobility divided by h³. Layer fractions for radial transport and dissipation. */
    public record Profile(double m,double neutral,double[] flux,double[] loss,double maxShearFactor){}
    public static Profile profile(double[] temp,Curve law){
        int n=temp.length;
        double d=1./n,w=0,y=0;
        double[] q=new double[n],power=new double[n];
        for(int i=0;i<n;i++){
            double f=d/law.mu(temp[i]);
            y+=(i+.5)*d*f;w+=f;
        }
        y/=w;
        double u=0,m=0,maxS=0,sum=0;
        for(int i=0;i<n;i++){
            double b=y-i*d,mu=law.mu(temp[i]);
            maxS=max(maxS,max(abs(b),abs(b-d))/mu);
            power[i]=d*((b-d/2)*(b-d/2)+d*d/12)/mu;
            m+=power[i];
            q[i]=d*(u+d*(b/2-d/6)/mu);
            check(q[i]>0,"Unresolved layer flow");
            sum+=q[i];
            u+=d*(b-d/2)/mu;
        }
        check(m>0&&abs(sum-m)<1e-9*m,"Mobility integration mismatch");
        for(int i=0;i<n;i++){q[i]/=m;power[i]/=m;}
        return new Profile(m,y,q,power,maxS);
    }
    public record Field(double radius,double force,double rail,double speed,double peak,
                        double shear,double baseFlux,Profile depth){
        public double pressure(double radialFraction){
            check(within(radialFraction,0,1),"Outside wetted radius");
            return peak*(1-radialFraction*radialFraction);
        }
    }
    public static Field inspect(Rig r,State s,Drive d){
        validate(r,s); r.curve.mu(d.bath);
        double h=s.gap,A=r.area(h),a=sqrt(A/PI),F=h>r.stop?d.load:0;
        Profile p=profile(s.t,r.curve);
        double speed=A==0?0:8*PI*F*h*h*h*p.m/(A*A);
        double floor=min(r.curve.a,min(r.curve.b,r.curve.c));
        check(RHO*speed*h/floor<.05,"Outside low-inertia screen. Reduce load or increase wetted area.");
        double peak=A==0?0:2*F/A;
        return new Field(a,F,d.load-F,speed,peak,a==0?0:2*peak/a*h*p.maxShearFactor,
            A==0?0:(d.bath-s.t[0])/(r.resistance+h/(2*K*r.n)),p);
    }

    /** Implicit finite volumes on a frozen interval. Includes a lumped moving lid. */
    public static double conduct(double[] t,double lid,double bath,double area,double h,
                                 double resistance,double capacity,double dt){
        if(area==0)return lid;
        int n=t.length;
        double[] upper=new double[n];
        double g=K*dt*area*n/h,liquid=CV*area*h/n;
        double lower=area*dt/(resistance+h/(2*K*n));
        // Shift the tridiagonal solve to zero bath temperature for exact uniform rest.
        for(int i=0;i<n;i++){
            double up=i==n-1?2*g:g;
            double den=liquid+lower+up-(i==0?0:lower*upper[i-1]);
            t[i]=(liquid*(t[i]-bath)+lower*(i==0?0:t[i-1]))/den;
            upper[i]=up/den;lower=up;
        }
        double end=(capacity*(lid-bath)+lower*t[n-1])/(capacity+lower*(1-upper[n-1]));
        for(int i=n-1;i>=0;i--)t[i]+=upper[i]*(i==n-1?end:t[i+1]);
        for(int i=0;i<n;i++)t[i]+=bath;
        return end+bath;
    }
    public static State advance(Rig r,State s,Drive drive,double dt){
        check(within(dt,1e-10,1),"Check step in seconds");
        double remaining=dt;
        for(int part=0;remaining>0;part++){
            check(part<4,"Event split failure");
            Field f=inspect(r,s,drive);
            Profile p=f.depth;
            double h=s.gap,limit=r.volume/AREA;
            boolean filling=h>limit&&s.edgeAt<0;
            double target=filling?max(limit,r.stop):r.stop;
            int exponent=filling?4:2;
            double z=exponent*f.speed/h;
            double event=z==0?Double.POSITIVE_INFINITY:expm1(exponent*log1p((h-target)/target))/z;
            boolean hit=event<=remaining;
            double step=hit?event:remaining;
            double next=hit?target:h*exp(-log1p(z*step)/exponent);
            check(step>0&&next>=target&&next<=h,"Reduce step or check event resolution");
            double stamp=s.time+step;
            double edge=hit&&filling&&target==limit?stamp:s.edgeAt;
            double stop=hit&&target==r.stop?stamp:s.stopAt;
            if(r.volume==0)return new State(stamp,h,s.lid,s.t,0,0,0,-1,0);
            int n=r.n;
            double v=r.volumeAt(h),nv=r.volumeAt(next),work=drive.load*(h-next);
            double swept=filling?v*log1p((h-next)/next):v-nv;
            double[] t=new double[n],moved=new double[n],out=new double[n];
            double outJ=0,total=0;
            for(int i=0;i<n;i++){
                double escaped=(v-nv)*p.flux[i];
                outJ+=escaped*CV*s.t[i];
                out[i]+=escaped;
                moved[i]-=escaped*s.t[i];
                total+=p.flux[i];
                if(i==n-1)break;
                double transfer=swept*((i+1.)/n-total);
                // Interior vertical convection, with an opposite return at the expanding rim.
                for(int j=0;j<(filling?2:1);j++){
                    int from=transfer>0?i:i+1,to=transfer>0?i+1:i;
                    double volume=abs(transfer);
                    out[from]+=volume;
                    moved[from]-=volume*s.t[from];
                    moved[to]+=volume*s.t[from];
                    transfer=-transfer;
                }
            }
            for(int i=0;i<n;i++){
                check(out[i]<=v/n,"Layer turnover exceeds inventory. Increase substeps.");
                t[i]=s.t[i]+(moved[i]+(v-nv)*s.t[i]/n+work*p.loss[i]/CV)/(nv/n);
            }
            double A=r.area(next);
            double lid=conduct(t,s.lid,drive.bath,A,next,r.resistance,r.capacity,step);
            double input=step*A*(drive.bath-t[0])/(r.resistance+next/(2*K*n));
            s=new State(stamp,next,lid,t,s.outJ+outJ,s.heatJ+input,s.workJ+work,edge,stop);
            remaining-=step;
        }
        validate(r,s);
        return s;
    }
}
