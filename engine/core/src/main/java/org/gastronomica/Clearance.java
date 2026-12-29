package org.gastronomica;

import static java.lang.Math.*;

/**
 * Fully flooded, laterally sealed Reynolds strip. The plunger translates normally
 * between parallel guides. A stationary tapered recess is optional. Gauge Pa, SI,
 * temperatures in degrees C. Every pressure port must remain connected to liquid.
 */
public final class Clearance {
    private Clearance() {}
    public static final double L=.020, W=.020, AREA=L*W, RAILS=2*.002*L;
    public static final double RHO=900, CP=2000, K=.15, CAP=12, MASS=.0072, G=9.81;
    public static final double SPRING=350, FEED=20;

    public record Rig(int n, double stop, double taper, double mu, double slope) {
        public Rig {
            require(n>=2 && n<=Integer.MAX_VALUE/64,"Invalid axial count");
            require(stop>=30e-6 && stop<=250e-6 && taper>=0 && taper<=150e-6,"Check gap and taper in m");
            require(mu>=.01 && mu<=.1 && slope>=0 && slope<=.03,"Viscosity outside assay");
        }
        public double dx(){return L/n;}
        public double h(int i,double z){return stop+z+taper*(i+.5)/n;}
    }
    /** null speed requests the force-controlled guide. Positive speed opens the slit. */
    public record Drive(double left,double right,double angle,double belt,double load,double bath,Double speed) {
        public Drive {
            require(inHead(left)&&inHead(right)&&abs(angle)<=30&&abs(belt)<=.02,"Check head, angle or wall speed");
            require(load>=0 && load<=.5 && bath>=10 && bath<=60,"Check added load and bath");
            require(speed==null || abs(speed)<=.0001,"Check normal speed");
        }
        private static boolean inHead(double p){return p>=0&&p<=1500;}
        public double down(){return MASS*G*cos(toRadians(angle))+load;}
    }

    /** Three origin masses in kg and relative sensible energy in J per slice. */
    public record Slice(double seed,double west,double east,double energy) {
        public double kg(){return seed+west+east;}
        public double temp(){return energy/(kg()*CP);}
        double part(int j){return switch(j){case 0->seed;case 1->west;case 2->east;default->throw new IllegalArgumentException();};}
    }
    public record Budget(double incoming,double expelled,double advected,double heating,
                         double ports,double gravity,double shear,double normal,double loss,
                         double seedNet,double westNet,double eastNet) {}
    public record State(double time,double lift,double top,Slice[] cells,Budget sums) {
        public State {cells=cells.clone();}
        @Override public Slice[] cells(){return cells.clone();}
        public Slice at(int i){return cells[i];}
        public double total(int j){
            double r=0;
            for(Slice c:cells)r+=j==3?c.energy:c.part(j);
            return r;
        }
        public double thermal(){return CAP*top+total(3);}
        public double spring(){return .5*SPRING*lift*lift;}
        public double kg(){return total(0)+total(1)+total(2);}
    }
    /** Snapshot rates at the declared left endpoint. For an advancing substep the
     * spring force is evaluated at the mean displacement. Arrays belong to the caller. */
    public record Field(double speed,double force,double reaction,double actuator,
                        double[] pressure,double[] flux,double[] dissipation,
                        double portW,double gravityW,double shearW,double lossW) {}

    public static State prime(Rig r,double lift) {
        Slice[] a=new Slice[r.n];
        for(int i=0;i<r.n;i++){
            double m=RHO*W*r.dx()*r.h(i,lift);
            a[i]=new Slice(m,0,0,m*CP*FEED);
        }
        State s=new State(0,lift,FEED,a,new Budget(0,0,0,0,0,0,0,0,0,0,0,0));
        validate(r,s);
        return s;
    }
    static void require(boolean b,String reason){if(!b)throw new IllegalArgumentException(reason);}
    public static void validate(Rig r,State s){
        Budget b=s.sums;
        require(b!=null && b.incoming>=0 && b.expelled>=0 && b.loss>=0
            && Double.isFinite(b.incoming+b.expelled+b.loss+b.advected+b.heating+b.ports+
                b.gravity+b.shear+b.normal+b.seedNet+b.westNet+b.eastNet),"Invalid cumulative ledger");
        require(s.cells.length==r.n && s.lift>=0 && r.stop+r.taper+s.lift<=.0005,"Guide outside 0–500 µm envelope");
        require(s.time>=0 && Double.isFinite(s.time) && s.top>=9 && s.top<=61,"Invalid time or body temperature");
        for(int i=0;i<r.n;i++){
            Slice a=s.cells[i];
            require(a.seed>=0 && a.west>=0 && a.east>=0 && a.temp()>=9 && a.temp()<=61,"Invalid slice "+i);
            double m=W*r.dx()*r.h(i,s.lift)*RHO;
            require(abs(m-a.kg())<=2e-10*m,"Local filling mismatch at "+i);
        }
    }
    public static Field inspect(Rig r,State s,Drive d){validate(r,s);return solve(r,s,d,0);}

    private static Field solve(Rig r,State s,Drive d,double dt){
        int n=r.n;
        double dx=r.dx(), body=RHO*G*sin(toRadians(d.angle));
        double[] resistance=new double[n+1], depth=new double[n+1];
        double sum=0, moment=0, head=d.left-d.right+body*L;
        for(int i=0;i<=n;i++){
            double h=r.stop+s.lift+r.taper*i/n;
            depth[i]=h;
            double t=(s.at(max(i-1,0)).temp()+s.at(min(i,n-1)).temp())*.5;
            double mu=r.mu*exp(-r.slope*(t-FEED));
            double rr=12*mu*(i==0||i==n?.5:1)*dx/(h*h*h);
            resistance[i]=rr;
            sum+=rr;
            moment+=rr*i*dx;
            head+=rr*d.belt*h*.5;
        }
        // q(x) = steady + (centre-x)*v by continuity. One pressure recurrence
        // for the static load and one for the incremental squeeze resistance.
        double steady=head/sum, centre=moment/sum, p=d.left, dp=0, f0=0, c=0;
        for(int i=0;i<n;i++){
            p+=body*dx*(i==0?.5:1)-resistance[i]*(steady-.5*d.belt*depth[i]);
            dp-=resistance[i]*(centre-i*dx);
            f0+=p*dx*W;
            c-=dp*dx*W;
        }
        require(c>0,"Degenerate squeeze resistance");
        require(d.speed!=null || .5*dt*SPRING<=c,"Reduce timestep for nonoscillatory spring response");
        double excess=f0-d.down()-SPRING*s.lift;
        double v=d.speed!=null?d.speed:excess/(c+.5*dt*SPRING);
        double reaction=0;
        require(s.lift>0 || d.speed==null || v>=0,"Requested closing at stop");
        if(s.lift==0 && v<0 && d.speed==null){
            reaction=-excess;
            v=0;
        }
        double[] q=new double[n+1], pressure=new double[n], heat=new double[n];
        double power=0, slopeW=0, loss=0, force=0;
        p=d.left;
        for(int i=0;i<=n;i++){
            double h=depth[i], rr=resistance[i], len=dx*(i==0||i==n?.5:1);
            q[i]=steady+(centre-i*dx)*v;
            double slip=q[i]-.5*d.belt*h;
            double drag=rr*h*h/12;
            p+=body*len-rr*slip;
            require(p>=-5000 && p<=10000,"Outside flooded gauge pressure assay, Pa "+p);
            require(abs(q[i])/h<=.05,"Mean speed over 50 mm/s");
            if(i<n){pressure[i]=p;force+=p*dx*W;}
            slopeW+=W*body*len*q[i];
            power+=W*d.belt*(drag*d.belt-.5*h*rr*slip);
            double watts=W*(rr*slip*slip+drag*d.belt*d.belt);
            loss+=watts;
            if(i>0)heat[i-1]+=watts*(i==n?1:.5);
            if(i<n)heat[i]+=watts*(i==0?1:.5);
        }
        double ports=W*(d.left*q[0]-d.right*q[n]);
        double error=force+reaction-d.down()-SPRING*(s.lift+.5*dt*v);
        require(abs(p-d.right)<1e-7,"Port pressure mismatch");
        require(d.speed!=null||abs(error)<1e-10,"Unbalanced normal force");
        require(abs(power+ports+slopeW-force*v-loss)<1e-12,"Hydraulic work mismatch");
        return new Field(v,force,reaction,d.speed==null?0:-error,pressure,q,heat,ports,slopeW,power,loss);
    }
    /** Constant drive for dt. Split at a unilateral stop, never continue through it. */
    public static State advance(Rig r,State s,Drive d,double dt){
        validate(r,s);
        require(dt>0 && Double.isFinite(s.time+dt) && s.time+dt>s.time,"Positive finite interval required");
        Field f=solve(r,s,d,dt);
        double z=s.lift+f.speed*dt;
        if(z>=0)return step(r,s,d,dt,z,f);
        require(d.speed==null && s.lift>0,"Prescribed interpenetration");
        // v(t)=v(0)/(1+k t/(2 C)). Solve z+t v(t)=0 exactly.
        double v0=solve(r,s,d,0).speed;
        double hit=-s.lift/(v0+s.lift*(v0/f.speed-1)/dt);
        require(hit>0 && hit<=dt,"Invalid stop time");
        Field sliding=solve(r,s,d,hit);
        require(abs(s.lift+sliding.speed*hit)<1e-16,"Stop root residual");
        State mid=step(r,s,d,hit,0,sliding);
        return hit==dt?mid:advance(r,mid,d,dt-hit);
    }
    private static State step(Rig r,State s,Drive d,double dt,double z,Field f){
        int n=r.n;
        double[] out=new double[4],in=new double[4],den=new double[n],rhs=new double[n],g=new double[n];
        double netIn=0,netOut=0,a=0,b=0;
        Slice[] next=new Slice[n];
        // Donor fluxes are single-valued. Split the actual donor inventory before
        // adding receipts so a cell cannot pass a new arrival straight through.
        double[][] left=new double[n+2][4],right=new double[n+2][4];
        for(int i=0;i<=n;i++){
            boolean forward=f.flux[i]>=0;
            int donor=forward?i-1:i;
            double dm=abs(f.flux[i])*RHO*W*dt;
            double[] flow=forward?right[i]:left[i+1];
            if(donor<0||donor==n){
                flow[donor<0?1:2]=dm;
                flow[3]=dm*CP*FEED;
                netIn+=dm;
                for(int j=0;j<4;j++)in[j]+=flow[j];
            }else{
                Slice old=s.at(donor);
                for(int j=0;j<3;j++)flow[j]=dm*(old.part(j)/old.kg());
                flow[3]=dm*CP*old.temp();
                if(i==0||i==n){
                    netOut+=dm;
                    for(int j=0;j<4;j++)out[j]+=flow[j];
                }
            }
        }
        for(int i=0;i<n;i++){
            Slice old=s.at(i);
            double frac=(max(0,-f.flux[i])+max(0,f.flux[i+1]))*W*RHO*dt/old.kg();
            require(frac<=.8,"Outgoing CFL exceeds 0.8, reduce the timestep");
            double[] m=new double[4];
            for(int j=0;j<4;j++){
                double was=j==3?old.energy:old.part(j);
                m[j]=was-left[i+1][j]-right[i+1][j]+right[i][j]+left[i+2][j];
            }
            next[i]=new Slice(m[0],m[1],m[2],m[3]);
            // Backward Euler two half-gap resistances, eliminate the common lid.
            g[i]=dt*2*K*W*r.dx()/r.h(i,z);
            den[i]=CP*next[i].kg()+2*g[i];
            rhs[i]=m[3]+g[i]*d.bath+dt*f.dissipation[i];
            a+=g[i]*(1-g[i]/den[i]);
            b+=g[i]*(rhs[i]-s.top*(den[i]-g[i]))/den[i];
        }
        double top=s.top+b/(CAP+a), heating=0;
        for(int i=0;i<n;i++){
            double t=(rhs[i]+g[i]*top)/den[i];
            Slice x=next[i];
            next[i]=new Slice(x.seed,x.west,x.east,x.kg()*CP*t);
            heating+=g[i]*(d.bath-t);
        }
        Budget o=s.sums;
        double normal=(f.actuator-d.down())*dt*f.speed;
        Budget u=new Budget(o.incoming+netIn,o.expelled+netOut,o.advected+in[3]-out[3],o.heating+heating,
            o.ports+dt*f.portW,o.gravity+dt*f.gravityW,o.shear+dt*f.shearW,o.normal+normal,o.loss+dt*f.lossW,
            o.seedNet+in[0]-out[0],o.westNet+in[1]-out[1],o.eastNet+in[2]-out[2]);
        State result=new State(s.time+dt,z,top,next,u);
        validate(r,result);
        require(abs(result.thermal()-s.thermal()-in[3]+out[3]-heating-dt*f.lossW)<1e-9,"Thermal discrepancy");
        require(abs(result.spring()-s.spring()-normal-dt*f.force*f.speed)<1e-12,"Mechanical discrepancy");
        return result;
    }
}
