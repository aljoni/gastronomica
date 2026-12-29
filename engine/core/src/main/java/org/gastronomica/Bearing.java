package org.gastronomica;

import static java.lang.Math.*;
import static org.gastronomica.Bridge.*;

/** One translating degree of freedom, flooded disk. SI except temperatures in Celsius.
 * Normal stresses are gauge values. This operator never creates or primes an interface. */
public final class Bearing {
    private Bearing(){}
    private static void need(boolean b,String msg){if(!b)throw new IllegalArgumentException(msg);}
    private static boolean between(double x,double a,double b){return a<=x&&x<=b;}
    public enum Ports { ALL, CORE, RIM }
    public enum Gate { OPEN, CLOSED, THERMAL }
    public enum Mode { FREE, STAGE }
    public record Rig(int n,int rings,double stop,double initial,double start,double pressure,
                      double storage,double wall, Ports ports,double spring,double capacity,
                      double latent,double resistance,double bypass,Curve curve) {
        public Rig {
            need(n>=1&&rings>=2&&rings%2==0&&((long)n+rings)*512<Runtime.getRuntime().maxMemory()/2,
                "Check memory, layers and even ring count");
            need(between(stop,20e-6,initial)&&initial<=400e-6,"Need a real, primed 20–400 µm gap above or on stops");
            need(between(storage,1e-12,1e-8)&&between(pressure,0,500)&&between(wall,0,2e-6)
                 &&ports!=null&&between(spring,0,5000),"Check storage, pressure, wall and spring");
            need(between(capacity,.05,100)&&between(latent,0,100)&&between(resistance,0,.01)
                 &&between(bypass,0,2),"Check thermal storage and resistances");
            curve.mu(start);
        }
        public double charge(){return storage*pressure;}
        public double volume(){return charge()+AREA*initial;}
        double stored(double z,double p){return .5*(spring*z*z+storage*p*p);}
    }
    public record Drive(double load,double counter,double bath,Gate gate,Mode mode,double speed){
        public Drive {
            need(between(load,0,.5)&&between(counter,0,load)&&between(bath,0,80)
                &&mode!=null&&gate!=null&&between(speed,-.0001,.0001)&&(mode==Mode.STAGE||speed==0),
                "Check load and counterforce (N), bath (°C), valve and stage velocity (m/s)");
        }
        public double net(){return load-counter;}
    }
    public static double fraction(double t){return t<=40?0:t>=55?1:(t-40)/15;}
    public record State(double time,double gap,double lid,double[] t,double pressure,double out,
                        double outJ,double heatJ,double workJ,double actuatorJ,double wallJ,
                        double filmJ,double liftAt,double stopAt,double top,double peakAt,
                        double fluxDefect,double forceDefect) {
        public State {t=t.clone();}
        public double[] t(){return t.clone();}
        public double at(int i){return t[i];}
        public double mean(){double sum=0;for(double a:t)sum+=a;return sum/t.length;}
        public double remaining(Rig r){return r.storage*pressure;}
        public double volumeError(Rig r){return remaining(r)+AREA*gap+out-r.volume();}
        public double workError(Rig r){
            return r.stored(gap-r.stop,pressure)-r.stored(r.initial-r.stop,r.pressure)
                   +wallJ+filmJ-workJ-actuatorJ;
        }
        public double residual(Rig r){
            return r.capacity*(lid-r.start)+r.latent*(fraction(lid)-fraction(r.start))
                  +CV*(AREA*gap*mean()+remaining(r)*lid-r.volume()*r.start)+outJ-heatJ-wallJ-filmJ;
        }
    }
    public static State prime(Rig r){
        double[] temp=new double[r.n];java.util.Arrays.fill(temp,r.start);
        return new State(0,r.initial,r.start,temp,r.pressure,0,0,0,0,0,0,0,-1,-1,r.initial,0,0,0);
    }
    public static void validate(Rig r,State s){
        need(s.t.length==r.n&&between(s.gap,r.stop,s.top)&&s.top<=.0005&&between(s.pressure,0,r.pressure)
            &&s.out>=0&&s.wallJ>=0&&s.filmJ>=0&&between(s.time,0,Double.MAX_VALUE)
            &&between(s.liftAt,-1,s.time)&&between(s.stopAt,-1,s.time)&&between(s.peakAt,0,s.time),
            "Unsupported geometry, empty charge or negative inventory");
        need(abs(s.volumeError(r))<3e-17&&abs(s.workError(r))<5e-17&&abs(s.residual(r))<1e-8,
             "Balance failed. Check conditioning, physical inputs and integration interval.");
        need(between(s.fluxDefect,0,1e-17)&&between(s.forceDefect,0,1e-9),"Flux or force defect");
        r.curve.mu(s.lid);for(double v:s.t)r.curve.mu(v);
    }

    public record Field(double[] p,double[] w,double[] edge,double force,double rail,double actuator,
                        double speed,double flow,double outlet,double wallLoss,double filmLoss,
                        double baseFlux,Profile depth,double peakShear,double gate,double margin,double back,
                        double fluxError,double forceError){}
    // Two unit solutions of the symmetric pressure problem. p = u P - y dh/dt.
    private static final class Operator {
        final Profile depth;
        final double[] u,y,g,feed;
        final double gate;
        double b,drag,leak;
        Operator(Rig r,State s,Drive d){
            int n=r.rings;
            u=new double[n];y=new double[n];g=new double[n];feed=new double[n];
            depth=profile(s.t,r.curve);
            gate=switch(d.gate){case CLOSED->0;case OPEN->1;case THERMAL->fraction(s.lid);};
            double k=2*PI*pow(s.gap,3)*depth.m();
            double[] upper=new double[n];
            for(int i=0;i<n;i++){
                boolean on=r.ports==Ports.ALL||(r.ports==Ports.CORE)==(i<n/2);
                double a=area(i,n),lo=i==0?0:g[i-1];
                g[i]=k*(i+1)*(i==n-1?2:1);
                feed[i]=on?a*r.wall*gate:0;
                double den=feed[i]+lo+g[i]-(i==0?0:lo*upper[i-1]);
                upper[i]=g[i]/den;
                u[i]=(feed[i]+(i==0?0:lo*u[i-1]))/den;
                y[i]=(a+(i==0?0:lo*y[i-1]))/den;
            }
            for(int i=n-1;i>=0;i--){
                if(i+1<n){u[i]+=upper[i]*u[i+1];y[i]+=upper[i]*y[i+1];}
                b+=area(i,n)*u[i];drag+=area(i,n)*y[i];leak+=feed[i]*(1-u[i]);
            }
            need(leak>=0&&drag>0,"Unresolved hydraulic operator");
        }
        double velocity(Rig r,State s,Drive d,double dt){
            if(d.mode==Mode.STAGE)return d.speed;
            double delta=dt/(2*r.storage),factor=1+delta*leak;
            double v=(b*s.pressure/factor-d.net()-r.spring*(s.gap-r.stop))/
                     (drag+delta*b*b/factor+r.spring*dt/2);
            return s.gap==r.stop&&v<0?0:v;
        }
        Field field(Rig r,State s,Drive d,double dt,double v){
            double delta=dt/(2*r.storage),pm=(s.pressure-delta*b*v)/(1+delta*leak);
            int n=r.rings;
            double[] p=new double[n],w=new double[n],q=new double[n];
            double back=0,force=0,source=0,wallLoss=0,filmLoss=0,shear=0,defect=0,vel=0;
            for(int i=0;i<n;i++){
                p[i]=u[i]*pm-y[i]*v;
                w[i]=feed[i]*(pm-p[i]);
                need(p[i]>=0,"Tension or starvation. Primed model cannot open this fast.");
                if(w[i]<0)back-=w[i];
                source+=w[i];force+=area(i,n)*p[i];wallLoss+=w[i]*(pm-p[i]);
            }
            for(int i=0;i<n;i++){
                double drop=p[i]-(i+1<n?p[i+1]:0);
                q[i]=g[i]*drop;filmLoss+=q[i]*drop;
                defect=max(defect,abs(q[i]-(i==0?0:q[i-1])-w[i]+area(i,n)*v));
                shear=max(shear,abs(drop)*s.gap*depth.maxShearFactor()*n/R*(i==n-1?2:1));
                vel=max(vel,abs(q[i])*n/(2*PI*(i+1)*R*s.gap));
            }
            need(RHO*vel*s.gap/min(r.curve.a(),min(r.curve.b(),r.curve.c()))<.1,"Beyond creeping-flow screen");
            need(source>=0,"Net recharge outside storage model");
            double load=d.net()+r.spring*(s.gap-r.stop+v*dt/2);
            double clamp=d.mode==Mode.STAGE?load-force:0;
            double rail=d.mode==Mode.FREE&&s.gap==r.stop&&v==0?max(0,load-force):0;
            double base=(d.bath-s.t[0])/(r.resistance+s.gap/(2*r.n*K));
            return new Field(p,w,q,force,rail,clamp,v,source,q[n-1],wallLoss,filmLoss,
                base,depth,shear,gate,b*s.pressure-d.net()-r.spring*(s.gap-r.stop),back,defect,abs(force+rail+clamp-load));
        }
    }
    private static double area(int i,int n){return AREA*(2*i+1)/n/n;}
    public static Field inspect(Rig r,State s,Drive d){
        validate(r,s);r.curve.mu(d.bath);
        Operator op=new Operator(r,s,d);
        return op.field(r,s,d,0,op.velocity(r,s,d,0));
    }
    // Advect sensible heat on a moving depth grid. Velocity relative to each face
    // follows from the cumulative radial export and volume change below the face.
    private static State move(Rig r,State s,Drive d,double dt,double h,Field f){
        int n=r.n;
        double[] t=new double[n],upper=new double[n];
        double next=s.pressure-dt*f.flow/r.storage;
        need(next>=0&&dt*f.back<=next*r.storage,"Step overdrew the source. Reduce timestep.");
        double old=AREA*s.gap/n,now=AREA*h/n,bottom=0,export=0;
        double returned=CV*f.back*dt*(s.t[n-1]-s.lid);
        for(int i=0;i<n;i++){
            double radial=dt*f.outlet*f.depth.flux()[i];
            double top=i+1==n?-dt*f.flow:bottom-radial-(now-old);
            need(max(-bottom,0)+max(top,0)+(i+1==n?dt*f.back:0)+radial<=old,"Excess layer export. Reduce timestep.");
            double in=bottom*((bottom>0&&i>0?s.t[i-1]:s.t[i])-d.bath);
            double up=top*((top<0?(i+1==n?s.lid:s.t[i+1]):s.t[i])-d.bath);
            export+=CV*radial*s.t[i];
            t[i]=((old-radial)*(s.t[i]-d.bath)+in-up)*CV+dt*f.filmLoss*f.depth.loss()[i];
            if(i+1==n)t[i]-=returned;
            bottom=top;
        }
        double lower=AREA*dt/(r.resistance+h/(2*n*K)),base=lower,g=K*AREA*dt*n/h;
        for(int i=0;i<n;i++){
            double up=i==n-1?2*g:g;
            double den=now*CV+lower+up-(i==0?0:lower*upper[i-1]);
            t[i]=(t[i]+lower*(i==0?0:t[i-1]))/den;
            upper[i]=up/den;lower=up;
        }
        double pad=h==r.stop&&s.gap==r.stop?dt*r.bypass:0;
        double cap=r.capacity+CV*r.storage*next;
        double c=cap+pad+lower*(1-upper[n-1]);
        double e=returned+cap*(s.lid-d.bath)+r.latent*fraction(s.lid)+dt*f.wallLoss+lower*t[n-1];
        double low=40-d.bath,high=55-d.bath;
        double lid=e<=low*c?e/c:e>=high*c+r.latent?(e-r.latent)/c:(e+low*r.latent/15)/(c+r.latent/15);
        for(int i=n-1;i>=0;i--)t[i]+=upper[i]*(i==n-1?lid:t[i+1]);
        for(int i=0;i<n;i++)t[i]+=d.bath;
        lid+=d.bath;
        double time=s.time+dt;
        State result=new State(time,h,lid,t,next,s.out+dt*f.outlet,s.outJ+export,
            s.heatJ+base*(d.bath-t[0])+pad*(d.bath-lid),s.workJ-d.net()*(h-s.gap),
            s.actuatorJ+f.actuator*(h-s.gap),s.wallJ+dt*f.wallLoss,s.filmJ+dt*f.filmLoss,
            s.liftAt<0&&s.gap==r.stop&&h>r.stop?s.time:s.liftAt,
            s.stopAt<0&&s.gap>r.stop&&h==r.stop?time:s.stopAt,max(s.top,h),h>s.top?time:s.peakAt,
            max(s.fluxDefect,f.fluxError),max(s.forceDefect,f.forceError));
        validate(r,result);return result;
    }
    public static State advance(Rig r,State s,Drive d,double dt){
        return advancePart(r,s,d,dt,0);
    }
    private static State advancePart(Rig r,State s,Drive d,double dt,int splits){
        need(between(dt,1e-10,.1),"Check time interval");validate(r,s);r.curve.mu(d.bath);
        double remaining=dt;
        for(int part=0;remaining>0;part++){
            need(part<3,"Unresolved stop event");
            Operator op=new Operator(r,s,d);
            double step=remaining,v=op.velocity(r,s,d,step),h=s.gap+v*step;
            // A full step can miss an entire excursion, despite perfect work balance.
            if(s.gap==r.stop&&op.velocity(r,s,d,0)>0&&v==0){
                need(step>=2e-10&&splits<10,"Unresolved lift. Refine timestep or characterise stop contact.");
                State half=advancePart(r,s,d,step/2,splits+1);
                return advancePart(r,half,d,step/2,splits+1);
            }
            if(h<r.stop){
                need(d.mode==Mode.FREE&&s.gap>r.stop,"Stage attempted penetration");
                double lo=0,hi=step;
                for(int j=0;j<75;j++){
                    double mid=(lo+hi)/2;
                    if(s.gap-r.stop+mid*op.velocity(r,s,d,mid)>0)lo=mid;else hi=mid;
                }
                step=hi;v=(r.stop-s.gap)/step;h=r.stop;
            }
            s=move(r,s,d,step,h,op.field(r,s,d,step,v));
            remaining-=step;
        }
        return s;
    }
}
