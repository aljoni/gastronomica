package org.gastronomica;

import java.util.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.PoreBalance.*;
import static org.gastronomica.MoistureLaw.*;

/**
 * Short isothermal axial release test. Each rigid piece has its own inertia.
 * Housing and pressure contacts are unilateral. No connection to ground is
 * implied by an elevated initial height. SI throughout except temperatures in C.
 */
public final class AxialAssembly {
    static final int MAGIC=0x41584c31;
    public static final double G=9.80665;
    public record Law(double dtS,double modulusPa,double strengthPa,double areaFraction,
                      double exchangePerS,double ventPerS) {
        public Law {
            Checks.range("substep",dtS,1e-8,.01);
            Checks.range("modulus",modulusPa,0,1e9);
            Checks.range("strength",strengthPa,0,1e9);
            Checks.range("pressure area",areaFraction,0,1);
            Checks.range("exchange",exchangePerS,0,1e7);
            Checks.range("vent",ventPerS,0,1e7);
        }
    }
    public record Piece(int ring,double lowM,double highM,double massKg,double setting,
                        double displacementM,double velocityMs,double baseN) {}
    public record Pocket(int lower,int upper,int cell,double areaM2,double deadM3,double tempC,
                         double airKg,double vaporKg,double contactN) {}
    /** left=-1 means an explicitly mounted test coupon. Positive force pulls left upward. */
    public record Bond(int left,int right,boolean shear,double radiusM,double areaM2,
                       double stiffnessNm,double strengthPa,boolean broken) {}
    public record Port(int a,int b,double sealM) {}
    public record Report(double massKg,double gasKg,double transferKg,double kineticJ,double energyJ,
                         double pressureWorkJ,double lossJ,int broken,double fractureJ,double impactJ,
                         double implicitJ,double airKg,double vaporKg,double inAirKg,double inVaporKg,
                         double gasEnergyJ,double bathJ,double enthalpyJ,double ambientJ,double quadratureJ,
                         double momentumNs,double externalNs,double worstBalanceN,double peakSplitPa,
                         double peakEndPa,double trafficKg,int sweeps,double maxStressPa) {}
    record Frame(Law law,Piece[] pieces,Pocket[] pockets,Bond[] bonds,Port[] ports,double seconds,
                 double gauge,double loss,double fracture,double impact,double implicit,double airIn,
                 double vapIn,double bath,double enthalpy,double ambient,double quad,double impulse,
                 double residual,double split,double mismatch,double traffic,int sweeps,double stress) {}
    private Frame state;
    private AxialAssembly(Frame s) {
        if(s.pieces.length==0 || s.seconds<0) throw new IllegalArgumentException("Empty release");
        for(var p:s.pieces) if(!(p.highM>p.lowM && p.massKg>0 && p.lowM+p.displacementM>=-1e-11))
            throw new IllegalArgumentException("Bad segment");
        for(var c:s.pockets) if(!(c.lower>=0 && c.upper==c.lower+1 && c.upper<s.pieces.length &&
                c.deadM3>0 && c.areaM2>=0 && c.tempC> -K0 && c.airKg>=0 && c.vaporKg>=0 &&
                c.airKg+c.vaporKg>0 && gap(s.pieces,c)>=-1e-11)) throw new IllegalArgumentException("Bad gap");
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
    public static AxialAssembly create(Law law,List<Piece> pieces,List<Pocket> pockets,List<Bond> bonds,List<Port> ports) {
        var a=new AxialAssembly(new Frame(Objects.requireNonNull(law),pieces.toArray(Piece[]::new),
                pockets.toArray(Pocket[]::new),bonds.toArray(Bond[]::new),ports.toArray(Port[]::new),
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
    public static AxialAssembly restore(byte[] bytes){return new AxialAssembly(KitchenWire.decode(bytes,Frame.class,MAGIC));}
    public AxialAssembly branch(){return new AxialAssembly(state);} // frames are never edited in place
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
        double mass=0,air=0,vapor=0,u=0,k=0,pot=0,impulse=0; int broken=0;
        for(var p:s.pieces) {
            mass+=p.massKg;impulse+=p.massKg*p.velocityMs;
            k+=.5*p.massKg*p.velocityMs*p.velocityMs;pot+=G*p.massKg*p.displacementM;
        }
        for(var c:s.pockets) {
            air+=c.airKg;vapor+=c.vaporKg;u+=gasEnergy(c.tempC,c.airKg,c.vaporKg);
        }
        for(var b:s.bonds) {
            if(b.broken) broken++;
            else pot+=.5*forceN(b)*relative(s.pieces,b);
        }
        return new Report(mass,air+vapor,s.airIn+s.vapIn,k,k+pot,s.gauge,s.loss,broken,s.fracture,s.impact,
            s.implicit,air,vapor,s.airIn,s.vapIn,u,s.bath,s.enthalpy,s.ambient,s.quad,impulse,s.impulse,
            s.residual,s.split,s.mismatch,s.traffic,s.sweeps,s.stress);
    }

    /** Split at every positive slit. A split cell contributes half its condensed mass to each side. */
    public static AxialAssembly from(AnnularBody a,Law law) {
        var rings=a.read();var geom=a.geometry();var r=a.radiiM();var area=a.areasM2();
        var pieces=new ArrayList<Piece>();var chambers=new ArrayList<Pocket>();
        var links=new ArrayList<Port>();var bonds=new ArrayList<Bond>();
        for(int i=0;i<rings.size();i++) {
            var layers=rings.get(i).layers();
            double low=0,mass=0,setting=0;
            for(int j=0;j<layers.size();j++) {
                var l=layers.get(j);var g=geom.get(i).get(j);
                double dm=l.dryKg()+l.waterKg(),h=g.gapHighM()-g.gapLowM();
                if(h>0) {
                    double m=mass+.5*dm;
                    int id=pieces.size();
                    pieces.add(new Piece(i,low,g.gapLowM(),m,(setting+.5*dm*l.support())/m,0,0,0));
                    double load=area[i]*law.areaFraction;
                    chambers.add(new Pocket(id,id+1,j,load,l.gasM3()-load*h,l.c(),l.airKg(),l.vaporKg(),0));
                    low=g.gapHighM();mass=-.5*dm;setting=mass*l.support();
                }
                mass+=dm;setting+=dm*l.support();
            }
            pieces.add(new Piece(i,low,layers.getLast().highM(),mass,setting/mass,0,0,0));
        }
        // Neighbouring overlapping wet intervals can be treated as bonded in a declared limiting arm.
        for(int i=0;i<pieces.size();i++) for(int j=i+1;j<pieces.size();j++) {
            var x=pieces.get(i);var y=pieces.get(j);int k=y.ring;
            if(k!=x.ring+1) continue;
            double surface=2*PI*r[k]*(min(x.highM,y.highM)-max(x.lowM,y.lowM));
            double modulus=law.modulusPa*min(x.setting,y.setting);
            if(surface>0 && modulus>0 && law.strengthPa>0)
                bonds.add(new Bond(i,j,true,r[k],surface,modulus*surface/(.5*(r[k+1]-r[k-1])),law.strengthPa,false));
        }
        if(a.cavityLaw().throatM()>0) for(int i=0;i<chambers.size();i++) for(int j=i+1;j<chambers.size();j++)
            if(pieces.get(chambers.get(i).lower).ring+1==pieces.get(chambers.get(j).lower).ring)
                links.add(new Port(i,j,a.cavityLaw().sealM()));
        return create(law,pieces,chambers,bonds,links);
    }

    private static Pocket add(Pocket c,double a,double v,double reaction) {
        return new Pocket(c.lower,c.upper,c.cell,c.areaM2,c.deadM3,c.tempC,c.airKg+a,c.vaporKg+v,reaction);
    }
    public static boolean open(List<Piece> p,Pocket a,Pocket b,double seal) {
        return min(bottom(p.get(a.upper)),bottom(p.get(b.upper)))-max(top(p.get(a.lower)),top(p.get(b.lower)))>seal;
    }

    /** Boundary of a single externally directed interval. All ports or newly exposed slots only. */
    public record Boundary(boolean exposedOnly,double rimM,double thresholdM,int maxSweeps,boolean insulated) {
        public Boundary(boolean exposedOnly,double rimM,double thresholdM,int maxSweeps){
            this(exposedOnly,rimM,thresholdM,maxSweeps,false);
        }
        public Boundary {
            Checks.range("rim",rimM,0,10);Checks.range("seal",thresholdM,0,1);
            if(maxSweeps<1 || maxSweeps>8192)throw new IllegalArgumentException("Sweep budget");
        }
    }
    private static boolean exposed(Piece[] p,Pocket c,Boundary boundary){
        int i=p[c.lower].ring;
        double left=0,right=0;
        for(var body:p){
            if(body.ring==i-1)left=max(left,top(body));
            if(body.ring==i+1)right=max(right,top(body));
        }
        if(i==p[p.length-1].ring)right=boundary.rimM;
        double level=i==0?right:min(left,right);
        return bottom(p[c.upper])-max(level,top(p[c.lower]))>boundary.thresholdM;
    }
    public void advance(double seconds){advance(seconds,new Boundary(false,0,0,4096));}
    public void advance(double seconds,Boundary boundary){
        Objects.requireNonNull(boundary);
        if(boundary.insulated && (law().ventPerS!=0 || law().exchangePerS!=0))
            throw new IllegalArgumentException("Insulated probes require isolated gas");
        Checks.range("duration",seconds,0,1);
        int n=(int)ceil(seconds/law().dtS);
        if(n>200000) throw new IllegalArgumentException("Substep budget exceeded");
        var next=state;
        for(int i=0;i<n;i++) next=step(next,seconds/n,boundary);
        state=next;
    }


    private static double exponent(Pocket c) {
        return (c.airKg*RA+c.vaporKg*RV)/(c.airKg*(CA-RA)+c.vaporKg*(1735-RV));
    }
    // Monotone intersection of a falling isentrope and inertial compliance.
    private static double insulatedForce(Pocket c,double v0,double free,double h) {
        double a=c.areaM2,cap=gas(c),gamma=1+exponent(c);
        double lo=0,hi=max(max(free,0),max(0,(v0-c.deadM3)/a));
        hi=max(hi,free+h*a*(cap/v0-ATM));
        if(hi<=0) return -free/h;
        for(int i=0;i<64;i++) {
            double gap=(lo+hi)*.5;
            double force=a*(cap/v0*pow(v0/(c.deadM3+a*gap),gamma)-ATM);
            if(gap<free+h*force)lo=gap;else hi=gap;
        }
        return ((lo+hi)*.5-free)/h;
    }

    // Frozen-volume exponential pressure exchange, then implicit gas/solid contact.
    // Massless gas momentum approximation. Each gas element has a prescribed heat bath.
    private static Frame step(Frame s,double dt,Boundary boundary) {
        var law=s.law; var p=s.pieces;var c=s.pockets.clone();var b=s.bonds.clone();
        var list=Arrays.asList(p);
        double traffic=s.traffic,airIn=s.airIn,vapIn=s.vapIn,enthalpy=s.enthalpy;
        for(var e:s.ports) {
            int i=e.a,j=e.b;
            if(!open(list,c[i],c[j],e.sealM)) continue;
            double pa=gas(c[i])/volume(p,c[i]),pb=gas(c[j])/volume(p,c[j]);
            if(pa<pb){int k=i;i=j;j=k;}
            var x=c[i];var y=c[j];
            double amount=abs(pa-pb)*(-expm1(-law.exchangePerS*dt))/
                    ((x.tempC+K0)/volume(p,x)+(y.tempC+K0)/volume(p,y));
            double fraction=amount/(x.airKg*RA+x.vaporKg*RV);
            double da=x.airKg*fraction,dv=x.vaporKg*fraction;
            traffic+=da+dv;
            c[i]=add(x,-da,-dv,0);c[j]=add(y,da,dv,0);
        }
        double split=s.split;
        for(int k=0;k<c.length;k++){
            var x=c[k];
            double pc=gas(x)/volume(p,x);
            double q=boundary.exposedOnly && !exposed(p,x,boundary)?0:(ATM-pc)*(-expm1(-law.ventPerS*dt))*volume(p,x)/(x.tempC+K0);
            // Hypothetical independent vents to dry air at each port's bath temperature.
            double da=q<0?x.airKg*q/(x.airKg*RA+x.vaporKg*RV):q/RA;
            double dv=q<0?x.vaporKg*q/(x.airKg*RA+x.vaporKg*RV):0;
            airIn+=da;vapIn+=dv;enthalpy+=da*CA*x.tempC+dv*vaporH(x.tempC);
            var z=c[k]=add(x,da,dv,0);
            split=max(split,abs(gas(z)/volume(p,z)-gas(s.pockets[k])/volume(p,s.pockets[k])));
        }
        // Block Gauss-Seidel on backward Euler momentum. Solve each unilateral
        // piston exactly with all other reactions held. No penalty at the stop.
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
                double area=z.areaM2,mol=gas(z),x=z.deadM3+area*(free-h*area*ATM);
                double disc=sqrt(x*x+4*h*area*area*mol);
                double vol=x>=0?.5*(x+disc):2*h*area*area*mol/(disc-x);
                double f=area==0?max(0,-free/h):
                        boundary.insulated?insulatedForce(z,volume(p,z),free,h):vol<=z.deadM3?-free/h:area*(mol/vol-ATM);
                // Store the stop multiplier from the local constrained solve itself.
                // Keep subsequent pressure reconstruction independent of that force.
                double nose=boundary.insulated?mol/volume(p,z)*pow(volume(p,z)/z.deadM3,1+exponent(z)):mol/z.deadM3;
                stop[k]=max(0,-free/h-area*(nose-ATM));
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
        double impulse=s.impulse,implicit=s.implicit,impact=s.impact,fracture=s.fracture;
        double gauge=s.gauge,ambient=s.ambient,quad=s.quad,bath=s.bath-(enthalpy-s.enthalpy);
        double mismatch=s.mismatch,stress=s.stress,res=s.residual;
        var next=p.clone();double[] balance=new double[n];
        for(int i=0;i<n;i++){
            var z=p[i];
            double dv=v[i]-z.velocityMs,external=floor[i]-G*z.massKg;
            implicit+=.5*z.massKg*dv*dv;impulse+=dt*external;
            impact+=floor[i]*max(0,bottom(z));balance[i]=external-z.massKg*dv/dt;
            next[i]=new Piece(z.ring,z.lowM,z.highM,z.massKg,z.setting,z.displacementM+dt*v[i],v[i],floor[i]);
            if(!(bottom(next[i])>=-1e-11)) throw new IllegalStateException("Floor penetration");
        }
        for(int k=0;k<c.length;k++) {
            var z=c[k];var old=s.pockets[k];
            double before=volume(p,z),after=volume(next,z),press=gas(z)/after;
            if(boundary.insulated){
                double t=(z.tempC+K0)*pow(before/after,exponent(z))-K0;
                z=new Pocket(z.lower,z.upper,z.cell,z.areaM2,z.deadM3,t,z.airKg,z.vaporKg,0);
                press=gas(z)/after;
            }
            double f=z.areaM2*(press-ATM),reaction=stop[k];
            if(gap(next,z)<-1e-11 || reaction>1e-7 && gap(next,z)>1e-11)
                throw new IllegalStateException("Contact residual");
            impact+=reaction*max(0,gap(p,z));
            balance[z.lower]-=force[k];balance[z.upper]+=force[k];
            if(z.areaM2>0) mismatch=max(mismatch,abs(force[k]-reaction-f)/z.areaM2);
            double work=boundary.insulated?gasEnergy(old.tempC,old.airKg,old.vaporKg)-gasEnergy(z.tempC,z.airKg,z.vaporKg)
                    :gas(z)*log1p((after-before)/before);
            gauge+=(press-ATM)*(after-before);ambient+=ATM*(after-before);
            quad+=work-press*(after-before);
            bath+=gasEnergy(z.tempC,z.airKg,z.vaporKg)-gasEnergy(old.tempC,old.airKg,old.vaporKg)+work;
            c[k]=add(z,0,0,reaction);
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
        if(!Double.isFinite(bath+gauge+stress+res+implicit) || res>1e-6)
            throw new IllegalStateException("Axial residual");
        return new Frame(law,next,c,b,s.ports,s.seconds+dt,gauge,implicit+impact+fracture,fracture,impact,
                implicit,airIn,vapIn,bath,enthalpy,ambient,quad,impulse,res,split,mismatch,traffic,
                max(it,s.sweeps),stress);
    }
}
