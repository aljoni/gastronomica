package org.gastronomica;

import java.util.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.PoreBalance.*;
import static org.gastronomica.MoistureLaw.*;

/**
 * Axial release with finite material heat stores and open-system gas energy. Each rigid piece has its own inertia.
 * Housing and pressure contacts are unilateral. No connection to ground is
 * implied by an elevated initial height. SI throughout except temperatures in C.
 */
public final class ThermoAssembly {
    static final int MAGIC=0x54484131;
    public static final double G=9.80665;
    /** The modulus, strength and area fraction parameterise annular projection.
     * Explicit fixtures instead specify each bond and pressure area directly. */
    public record Law(double dtS,double modulusPa,double strengthPa,double areaFraction,
                      double exchangePerS,double ventPerS,double heatWm2K) {
        public Law {
            Checks.range("substep",dtS,1e-8,.01);
            Checks.range("modulus",modulusPa,0,1e9);
            Checks.range("strength",strengthPa,0,1e9);
            Checks.range("pressure area",areaFraction,0,1);
            Checks.range("exchange",exchangePerS,0,1e7);
            Checks.range("gas heat transfer",heatWm2K,0,1e7);
            Checks.range("vent",ventPerS,0,1e7);
        }
    }
    public record Piece(int ring,double lowM,double highM,double massKg,double setting,
                        double displacementM,double velocityMs,double baseN) {}
    /** areaM2 is the piston area, faceM2 the total area exchanging heat with the material.
     * Damage, leak and exposed describe the most recent frozen-geometry exchange. */
    public record Pocket(int lower,int upper,int cell,double areaM2,double deadM3,double tempC,
                         double airKg,double vaporKg,double contactN,double wallC,
                         double capacityJK,double faceM2,double damage,double leak,double exposed) {
        public Pocket(int lower,int upper,int cell,double areaM2,double deadM3,double tempC,
                      double airKg,double vaporKg,double contactN,double wallC,
                      double capacityJK,double faceM2,double damage,double leak) {
            this(lower,upper,cell,areaM2,deadM3,tempC,airKg,vaporKg,contactN,wallC,capacityJK,faceM2,damage,leak,0);
        }
    }
    /** left=-1 means an explicitly mounted test coupon. Positive force pulls left upward. */
    public record Bond(int left,int right,boolean shear,double radiusM,double areaM2,
                       double stiffnessNm,double strengthPa,boolean broken) {}
    public record Port(int a,int b,double sealM) {}
    /** Instantaneous inventories, cumulative signed transfers into the assembly
     * and nonnegative loss meters. The two impulse scales estimate omitted gas
     * co-motion and are excluded from the axial momentum equation. */
    public record Report(double massKg,double gasKg,double transferKg,double kineticJ,double energyJ,
                         double pressureWorkJ,double lossJ,int broken,double fractureJ,double impactJ,
                         double implicitJ,double airKg,double vaporKg,double inAirKg,double inVaporKg,
                         double gasEnergyJ,double heatJ,double enthalpyJ,double ambientJ,double quadratureJ,
                         double momentumNs,double externalNs,double worstBalanceN,double peakSplitPa,
                         double peakEndPa,double trafficKg,int sweeps,double maxStressPa,
                         double wallJ,double supportNs,double flowImpulseScaleNs,double gasImpulseScaleNs,
                         double escapedAirKg,double escapedVaporKg,double intakeAirKg) {}
    record Frame(Law law,Piece[] pieces,Pocket[] pockets,Bond[] bonds,Port[] ports,double seconds,
                 double gauge,double loss,double fracture,double impact,double implicit,double airIn,
                 double vapIn,double heat,double enthalpy,double ambient,double quad,double impulse,
                 double residual,double split,double mismatch,double traffic,int sweeps,double stress,
                 double support,double flowScale,double escapedAir,double intakeAir) {}
    private Frame state;
    private ThermoAssembly(Frame s) {
        if(s.pieces.length==0 || s.seconds<0) throw new IllegalArgumentException("Empty release");
        if(!(s.loss==s.implicit+s.impact+s.fracture && s.fracture>=0 && s.impact>=0 && s.implicit>=0 &&
                s.vapIn<=0 && s.residual>=0 && s.split>=0 && s.mismatch>=0 && s.traffic>=0 && s.sweeps>=0 &&
                s.stress>=0 && s.support>=0 && s.flowScale>=0 && s.escapedAir>=0 && s.intakeAir>=0))
            throw new IllegalArgumentException("Bad assembly ledgers");
        for(var p:s.pieces) if(!(p.highM>p.lowM && p.massKg>0 && p.lowM+p.displacementM>=-1e-11))
            throw new IllegalArgumentException("Bad segment");
        for(var c:s.pockets) if(!(c.lower>=0 && c.upper==c.lower+1 && c.upper<s.pieces.length &&
                c.deadM3>0 && c.areaM2>=0 && c.tempC> -K0 && c.airKg>=0 && c.vaporKg>=0 &&
                c.airKg+c.vaporKg>0 && c.capacityJK>0 && c.faceM2>=0 && c.wallC> -K0 &&
                c.damage>=0 && c.damage<=1 && c.leak>=0 && c.leak<=1 && c.exposed>=0 && c.exposed<=1 &&
                gap(s.pieces,c)>=-1e-11)) throw new IllegalArgumentException("Bad gap");
        for(var b:s.bonds) if(!(b.left>=-1 && b.left<b.right && b.right<s.pieces.length && b.areaM2>0
                && b.stiffnessNm>0 && b.strengthPa>0)) throw new IllegalArgumentException("Bad bond");
        for(var e:s.ports) if(!(e.a>=0 && e.b>e.a && e.b<s.pockets.length && e.sealM>=0))
            throw new IllegalArgumentException("Bad port");
        int[] faces=new int[s.pieces.length];
        for(var c:s.pockets){
            if(s.pieces[c.lower].ring!=s.pieces[c.upper].ring || ++faces[c.upper]!=1 || c.contactN<0)
                throw new IllegalArgumentException("Invalid or duplicate opposing surface");
        }
        for(int i=0;i<s.pieces.length;i++){
            var p=s.pieces[i];int previous=i==0?-1:s.pieces[i-1].ring;
            if(p.ring<0 || p.ring<previous || (p.ring==previous)!=(faces[i]==1) ||
                    p.baseN<0 || p.setting<0 || p.setting>1.000000000001)
                throw new IllegalArgumentException("Unpaired or unordered solid");
        }
        Set<Long> pairs=new HashSet<>();
        for(var e:s.ports) if(!pairs.add(((long)e.a<<32)+e.b))throw new IllegalArgumentException("Duplicate port");
        state=s;
    }
    public static ThermoAssembly create(Law law,List<Piece> pieces,List<Pocket> pockets,List<Bond> bonds,List<Port> ports) {
        var a=new ThermoAssembly(new Frame(Objects.requireNonNull(law),pieces.toArray(Piece[]::new),
                pockets.toArray(Pocket[]::new),bonds.toArray(Bond[]::new),ports.toArray(Port[]::new),0,0,0,0,
                0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0));
        a.save(); // reject nonfinite input
        return a;
    }
    public double seconds(){return state.seconds;}
    public Law law(){return state.law;}
    public List<Piece> pieces(){return List.of(state.pieces);}
    public List<Bond> bonds(){return List.of(state.bonds);}
    public List<Pocket> pockets(){return List.of(state.pockets);}
    public List<Port> ports(){return List.of(state.ports);}
    public byte[] save(){return KitchenWire.encode(state,MAGIC);}
    public static ThermoAssembly restore(byte[] bytes){return new ThermoAssembly(KitchenWire.decode(bytes,Frame.class,MAGIC));}
    public ThermoAssembly branch(){return new ThermoAssembly(state);} // frames are never edited in place
    static double top(Piece p){return p.highM+p.displacementM;}
    static double bottom(Piece p){return p.lowM+p.displacementM;}
    private static double gap(Piece[] p,Pocket c){return bottom(p[c.upper])-top(p[c.lower]);}
    private static double volume(Piece[] p,Pocket c){return c.deadM3+c.areaM2*max(0,gap(p,c));}
    private static double gas(Pocket c){return (c.airKg*RA+c.vaporKg*RV)*(c.tempC+K0);}
    public double pressurePa(Pocket c){return gas(c)/volume(state.pieces,c);}
    static double relative(Piece[] p,Bond b) {
        return p[b.right].displacementM-(b.left<0?0:p[b.left].displacementM);
    }
    public double forceN(Bond b){return b.broken?0:b.stiffnessNm*relative(state.pieces,b);}
    public Report report(){
        var s=state;
        double wall=0,scale=0,mass=0,air=0,vapor=0,u=0,k=0,pot=0,impulse=0; int broken=0;
        for(var p:s.pieces) {
            mass+=p.massKg;impulse+=p.massKg*p.velocityMs;
            k+=.5*p.massKg*p.velocityMs*p.velocityMs;pot+=G*p.massKg*p.displacementM;
        }
        for(var c:s.pockets) {
            wall+=c.wallC*c.capacityJK;
            scale+=(c.airKg+c.vaporKg)*speed(s.pieces,c);
            air+=c.airKg;vapor+=c.vaporKg;u+=gasEnergy(c.tempC,c.airKg,c.vaporKg);
        }
        for(var b:s.bonds) {
            if(b.broken) broken++;
            else pot+=.5*forceN(b)*relative(s.pieces,b);
        }
        return new Report(mass,air+vapor,s.airIn+s.vapIn,k,k+pot,s.gauge,s.loss,broken,s.fracture,s.impact,
            s.implicit,air,vapor,s.airIn,s.vapIn,u,s.heat,s.enthalpy,s.ambient,s.quad,impulse,s.impulse,
            s.residual,s.split,s.mismatch,s.traffic,s.sweeps,s.stress,wall,s.support,s.flowScale,scale,
            s.escapedAir,-s.vapIn,s.intakeAir);
    }

    /** Use the same split, passive pores, initial conditions and geometry as the isothermal control. */
    public static ThermoAssembly from(AnnularBody a,Law law) {
        Objects.requireNonNull(a.cavityLaw(),"Connected annular source required");
        var reference=AxialAssembly.from(a,new AxialAssembly.Law(law.dtS,law.modulusPa,law.strengthPa,
                law.areaFraction,law.exchangePerS,law.ventPerS));
        var pieces=reference.pieces().stream().map(p->new Piece(p.ring(),p.lowM(),p.highM(),p.massKg(),p.setting(),
                p.displacementM(),p.velocityMs(),p.baseN())).toList();
        var area=a.areasM2();
        var chambers=reference.pockets().stream().map(c->{
            int ring=pieces.get(c.lower()).ring;
            return new Pocket(c.lower(),c.upper(),c.cell(),c.areaM2(),c.deadM3(),c.tempC(),
                    c.airKg(),c.vaporKg(),0,c.tempC(),a.condensedCapacityJK(ring,c.cell()),2*area[ring],0,0,0);
        }).toList();
        var bonds=reference.bonds().stream().map(b->new Bond(b.left(),b.right(),b.shear(),b.radiusM(),
                b.areaM2(),b.stiffnessNm(),b.strengthPa(),b.broken())).toList();
        var ports=reference.ports().stream().map(e->new Port(e.a(),e.b(),e.sealM())).toList();
        return create(law,pieces,chambers,bonds,ports);
    }

    /** A dry ambient reservoir. Exposure and failure only affect finite vent conductance. */
    public record Boundary(boolean exposedOnly,double rimM,double thresholdM,int maxSweeps,
                           double ambientC,boolean damageEnabled) {
        public Boundary(boolean exposedOnly,double rimM,double thresholdM,int maxSweeps,double ambientC){
            this(exposedOnly,rimM,thresholdM,maxSweeps,ambientC,true);
        }
        public Boundary {
            Checks.range("rim",rimM,0,10);
            Checks.range("seal",thresholdM,0,1);
            Checks.range("ambient",ambientC,-200,1000);
            if(maxSweeps<1 || maxSweeps>8192)throw new IllegalArgumentException("Sweep budget");
        }
    }
    /** Unrestricted port locations with finite conductance and dry air at 20 C. */
    public void advance(double seconds){advance(seconds,new Boundary(false,0,0,4096,20));}
    /** Commit only after every requested substep succeeds. The caller supplies
     * the external boundary again after a restart. */
    public void advance(double seconds,Boundary boundary){
        Objects.requireNonNull(boundary);
        Checks.range("duration",seconds,0,1);
        int n=(int)ceil(seconds/law().dtS);
        if(n>200000) throw new IllegalArgumentException("Substep budget exceeded");
        var next=state;
        for(int i=0;i<n;i++) next=step(next,seconds/n,boundary);
        state=next;
    }

    public static boolean open(List<Piece> p,Pocket a,Pocket b,double seal) {
        return min(bottom(p.get(a.upper)),bottom(p.get(b.upper)))-max(top(p.get(a.lower)),top(p.get(b.lower)))>seal;
    }

    private static double exposure(Piece[] p,Pocket c,Boundary boundary) {
        double g=gap(p,c);
        if(g<=boundary.thresholdM)return 0;
        int i=p[c.lower].ring;
        double left=Double.POSITIVE_INFINITY,right=Double.POSITIVE_INFINITY;
        for(var body:p){
            if(body.ring==i-1)left=top(body);
            if(body.ring==i+1)right=top(body);
        }
        if(i==p[p.length-1].ring)right=boundary.rimM;
        double free=max(min(left,right),top(p[c.lower]));
        return max(0,bottom(p[c.upper])-free-boundary.thresholdM)/g;
    }

    // Hypothesised through-path on one flank. An isolated buried break cannot vent
    // through a remaining intact ligament above it on that interface.
    private static boolean failedFlank(Piece[] p,Pocket c,Bond[] bonds) {
        int ring=p[c.upper].ring;
        int broken=0,intact=0;
        for(var b:bonds) {
            if(!b.shear || b.left<0)continue;
            int side=0;
            if(b.left>=c.upper && p[b.left].ring==ring && p[b.right].ring==ring+1)side=1;
            if(b.right>=c.upper && p[b.right].ring==ring && p[b.left].ring==ring-1)side=2;
            if(b.broken)broken|=side;else intact|=side;
        }
        return (broken & ~intact)!=0;
    }
    private static double speed(Piece[] p,Pocket c) {
        return max(abs(p[c.lower].velocityMs),abs(p[c.upper].velocityMs));
    }
    private static double cv(Pocket c){return c.airKg*(CA-RA)+c.vaporKg*(1735-RV);}
    private static double r(Pocket c){return c.airKg*RA+c.vaporKg*RV;}
    private static double exponent(Pocket c){return r(c)/cv(c);}
    private static Pocket fluid(Pocket c,double a,double v,double t) {
        if(!(a>=0 && v>=0 && a+v>0 && t> -K0 && Double.isFinite(t+a+v)))
            throw new IllegalStateException("Gas state outside domain");
        return new Pocket(c.lower,c.upper,c.cell,c.areaM2,c.deadM3,t,a,v,0,
                c.wallC,c.capacityJK,c.faceM2,c.damage,c.leak,c.exposed);
    }

    // Blowdown at fixed volume. q is the fractional pressure drop, f the
    // mass fraction released, and q*Cv*T the absolute-temperature energy flux.
    private static double fraction(double q,double gamma){return -expm1(log1p(-q)/gamma);}
    private static Pocket discharge(Pocket x,double f,double q) {
        double a=exponent(x);
        return fluid(x,x.airKg-f*x.airKg,x.vaporKg-f*x.vaporKg,
                x.tempC+(x.tempC+K0)*expm1(log1p(-q)*a/(1+a)));
    }

    // Relax one pressure contrast, allowing unlike mixtures on either side.
    // The donor's integrated outflow enthalpy is the receiver's energy gain.
    private static double exchange(Pocket[] c,int i,int j,double vi,double vj,double decay) {
        var x=c[i];var y=c[j];
        double px=gas(x)/vi,py=gas(y)/vj;
        if(px<py)return exchange(c,j,i,vj,vi,decay);
        double drop=(px-py)*decay;
        if(drop==0)return 0;
        double rx=r(x),ry=r(y),cx=cv(x),cy=cv(y),tx=x.tempC+K0,ty=y.tempC+K0;
        double gamma=1+rx/cx;
        double lo=0,hi=1,q=drop/(px*(1+vi/vj));
        for(int it=0;it<64;it++){
            double f=fraction(q,gamma),cap=cy+f*cx;
            double k=(ry+f*rx)/cap;
            double gasJ=cy*ty+q*cx*tx;
            double err=px*q+(k*gasJ/vj-py)-drop;
            if(abs(err)<=1e-13*px){
                c[i]=discharge(x,f,q);
                c[j]=fluid(y,y.airKg+f*x.airKg,y.vaporKg+f*x.vaporKg,
                        y.tempC+cx*(q*tx-f*ty)/cap);
                return f*(x.airKg+x.vaporKg);
            }
            if(err>0)hi=q;else lo=q;
            double df=(1-f)/(gamma*(1-q));
            double derivative=px+(k*cx*tx+df*(rx-k*cx)*gasJ/cap)/vj;
            double trial=q-err/derivative;
            q=trial>lo && trial<hi?trial:.5*(lo+hi);
        }
        throw new IllegalStateException("Gas transfer iteration limit");
    }

    // Positive root for mass admitted to an arbitrary mixture at fixed volume.
    // The receiving gas stores the full enthalpy of incoming dry air.
    private static double admit(Pocket x,double volume,double rise,double ambientC) {
        double t=x.tempC+K0,h=CA*(ambientC+K0),c=cv(x),d=CA-RA;
        double a=RA*h,b=RA*c*t+r(x)*h-(gas(x)+rise*volume)*d,m=rise*volume*c;
        double disc=sqrt(b*b+4*a*m);
        return b>=0?2*m/(disc+b):(disc-b)/(2*a);
    }

    // Solve F = A [p(V0/(D+A(g*+HF)))^gamma − p0] or a compressed stop.
    // The derivative of the residual is at least one. Bracket the open root
    // between zero absolute pressure (or the stop) and closed-gap pressure.
    private record Piston(double area,double dead,double initial,double pressure,double gamma,double nose) {
        static Piston forGas(Piece[] p,Pocket c) {
            double v=volume(p,c),pressure=gas(c)/v,gamma=1+exponent(c);
            return new Piston(c.areaM2,c.deadM3,v,pressure,gamma,pressure*pow(v/c.deadM3,gamma));
        }
        double force(double free,double h) {
            double stop=-free/h;
            if(area==0)return max(0,stop);
            if(stop>=area*(nose-ATM))return stop;
            double lo=max(stop,-area*ATM),hi=area*(nose-ATM);
            double f=clamp(area*(pressure-ATM),lo,hi);
            for(int i=0;i<64;i++) {
                double vol=dead+area*max(0,free+h*f);
                double p=pressure*pow(initial/vol,gamma);
                double err=f-area*(p-ATM);
                if(abs(err)<=1.e-12)return f;
                if(err>0)hi=f;else lo=f;
                double trial=f-err/(1+gamma*h*area*area*p/vol);
                if(abs(f-trial)<1.e-13 || nextUp(lo)>=hi)return f;
                f=trial>lo && trial<hi?trial:.5*(lo+hi);
            }
            throw new IllegalStateException("Piston iteration limit");
        }
    }

    // Conservative split at fixed geometry, followed by an insulated stroke.
    private static Frame step(Frame s,double dt,Boundary boundary) {
        var law=s.law;var p=s.pieces;var c=s.pockets.clone();var b=s.bonds.clone();
        var list=Arrays.asList(p);
        double traffic=s.traffic,airIn=s.airIn,vapIn=s.vapIn,enthalpy=s.enthalpy;
        double escaped=s.escapedAir,intake=s.intakeAir,scale=s.flowScale;
        double decay=-expm1(-law.exchangePerS*dt);
        for(var e:s.ports) {
            int i=e.a,j=e.b;
            if(decay==0 || !open(list,c[i],c[j],e.sealM))continue;
            traffic+=exchange(c,i,j,volume(p,c[i]),volume(p,c[j]),decay);
        }
        double split=s.split,heat=s.heat;
        var pistons=new Piston[c.length];
        for(int k=0;k<c.length;k++){
            var x=c[k];
            double v=volume(p,x),pc=gas(x)/v;
            double exposed=exposure(p,x,boundary),damage=failedFlank(p,x,b)?1:0;
            double gap=gap(p,x);
            double path=gap>boundary.thresholdM && boundary.damageEnabled?
                    damage*(gap-boundary.thresholdM)/gap:0;
            double leak=boundary.exposedOnly?max(path,exposed):1;
            double change=(ATM-pc)*(-expm1(-law.ventPerS*leak*dt));
            if(change<0) {
                double q=-change/pc,gamma=1+exponent(x),f=fraction(q,gamma);
                double da=f*x.airKg,dv=f*x.vaporKg;
                // The exported enthalpy uses the mass-weighted discharge temperature.
                double mean=(x.tempC+K0)*(q/f)/gamma-K0;
                enthalpy-=da*CA*mean+dv*vaporH(mean);
                airIn-=da;vapIn-=dv;escaped+=da;scale+=(da+dv)*speed(p,x);
                x=discharge(x,f,q);
            } else if(change>0) {
                double da=admit(x,v,change,boundary.ambientC);
                double d=CA-RA;
                double temp=x.tempC+da*(CA*(boundary.ambientC+K0)-d*(x.tempC+K0))/(cv(x)+da*d);
                enthalpy+=da*CA*boundary.ambientC;
                airIn+=da;intake+=da;scale+=da*speed(p,x);
                x=fluid(x,x.airKg+da,x.vaporKg,temp);
            }
            // Exact fixed-volume exchange of sensible heat between two finite capacities.
            double cg=cv(x),cw=x.capacityJK,inverse=1/cg+1/cw;
            double dq=(x.wallC-x.tempC)*(-expm1(-law.heatWm2K*x.faceM2*dt*inverse))/inverse;
            heat+=dq;
            c[k]=new Pocket(x.lower,x.upper,x.cell,x.areaM2,x.deadM3,x.tempC+dq/cg,x.airKg,x.vaporKg,
                    0,x.wallC-dq/cw,cw,x.faceM2,damage,leak,exposed);
            pistons[k]=Piston.forGas(p,c[k]);
            split=max(split,abs(pistons[k].pressure-gas(s.pockets[k])/v));
        }
        // Block Gauss-Seidel on backward Euler momentum. Solve each unilateral
        // piston to scalar tolerance with all other reactions held. No penalty at the stop.
        int n=p.length;
        double[] v=new double[n],floor=new double[n],force=new double[c.length],stop=new double[c.length],spring=new double[b.length];
        for(int i=0;i<n;i++) v[i]=p[i].velocityMs-G*dt;
        int it=0;
        for(;;) {
            if(++it>boundary.maxSweeps) throw new IllegalStateException("Axial iteration limit");
            double err=0;
            for(int k=0;k<b.length;k++) {
                var z=b[k];if(z.broken)continue;
                int i=z.left,j=z.right;
                double a=i<0?0:dt/p[i].massKg,d=dt/p[j].massKg;
                double f=z.stiffnessNm*(relative(p,z)+dt*(v[j]-(i<0?0:v[i])+(a+d)*spring[k]))/
                        (1+dt*z.stiffnessNm*(a+d));
                double change=f-spring[k];spring[k]=f;
                if(i>=0)v[i]+=a*change;
                v[j]-=d*change;err=max(err,abs(change));
            }
            for(int k=c.length-1;k>=0;k--){
                var z=c[k];int i=z.lower,j=z.upper;
                double a=dt/p[i].massKg,d=dt/p[j].massKg,h=dt*(a+d);
                double free=gap(p,z)+dt*(v[j]-v[i])-h*force[k];
                double f=pistons[k].force(free,h);
                stop[k]=max(0,-free/h-z.areaM2*(pistons[k].nose-ATM));
                double change=f-force[k];force[k]=f;
                v[i]-=change*a;v[j]+=change*d;err=max(err,abs(change));
            }
            for(int i=0;i<n;i++) if(i==0 || p[i-1].ring!=p[i].ring){
                double d=dt/p[i].massKg;
                double f=max(0,floor[i]-(bottom(p[i])/dt+v[i])/d);
                v[i]+=d*(f-floor[i]);err=max(err,abs(f-floor[i]));floor[i]=f;
            }
            if(err<=1.e-10)break;
        }
        double support=s.support,impulse=s.impulse,implicit=s.implicit,impact=s.impact,fracture=s.fracture;
        double gauge=s.gauge,ambient=s.ambient,quad=s.quad;
        double mismatch=s.mismatch,stress=s.stress,res=s.residual;
        var next=p.clone();double[] balance=new double[n];
        for(int i=0;i<n;i++){
            var z=p[i];
            double dv=v[i]-z.velocityMs,external=floor[i]-G*z.massKg;
            implicit+=.5*z.massKg*dv*dv;impulse+=dt*external;support+=dt*floor[i];
            impact+=floor[i]*max(0,bottom(z));balance[i]=external-z.massKg*dv/dt;
            next[i]=new Piece(z.ring,z.lowM,z.highM,z.massKg,z.setting,z.displacementM+dt*v[i],v[i],floor[i]);
            if(!(bottom(next[i])>=-1e-11)) throw new IllegalStateException("Floor penetration");
        }
        for(int k=0;k<c.length;k++) {
            var z=c[k];
            double before=volume(p,z),after=volume(next,z);
            double temperature=z.tempC+(z.tempC+K0)*expm1(exponent(z)*log1p((before-after)/after));
            if(!(temperature> -K0 && Double.isFinite(temperature+z.wallC)))
                throw new IllegalStateException("Thermal state outside domain");
            double reaction=stop[k];
            var moved=c[k]=new Pocket(z.lower,z.upper,z.cell,z.areaM2,z.deadM3,temperature,z.airKg,z.vaporKg,
                    reaction,z.wallC,z.capacityJK,z.faceM2,z.damage,z.leak,z.exposed);
            double press=gas(moved)/after,f=z.areaM2*(press-ATM);
            if(gap(next,z)<-1e-11 || reaction>1e-7 && gap(next,z)>1e-11)
                throw new IllegalStateException("Contact residual");
            impact+=reaction*max(0,gap(p,z));
            balance[z.lower]-=force[k];balance[z.upper]+=force[k];
            if(z.areaM2>0) mismatch=max(mismatch,abs(force[k]-reaction-f)/z.areaM2);
            double work=cv(z)*(z.tempC-temperature);
            gauge+=(press-ATM)*(after-before);ambient+=ATM*(after-before);
            quad+=work-press*(after-before);
        }
        for(int k=0;k<b.length;k++) {
            var z=b[k];if(z.broken)continue;
            if(z.left>=0)balance[z.left]+=spring[k];else impulse-=spring[k]*dt;
            balance[z.right]-=spring[k];
            double delta=relative(next,z),dx=delta-relative(p,z);
            implicit+=.5*z.stiffnessNm*dx*dx;
            double demand=z.stiffnessNm*(z.shear?abs(delta):max(0,delta))/z.areaM2;
            stress=max(demand,stress);
            if(demand>z.strengthPa) {
                fracture+=.5*z.stiffnessNm*delta*delta;
                b[k]=new Bond(z.left,z.right,z.shear,z.radiusM,z.areaM2,z.stiffnessNm,z.strengthPa,true);
            }
        }
        for(double r:balance)res=max(res,abs(r));
        if(!Double.isFinite(heat+gauge+stress+res+implicit+enthalpy+quad+scale+support+split+mismatch) || res>1e-6)
            throw new IllegalStateException("Axial residual");
        return new Frame(law,next,c,b,s.ports,s.seconds+dt,gauge,implicit+impact+fracture,fracture,impact,
                implicit,airIn,vapIn,heat,enthalpy,ambient,quad,impulse,res,split,mismatch,traffic,
                max(it,s.sweeps),stress,support,scale,escaped,intake);
    }
}
