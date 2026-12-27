package org.gastronomica;

import java.util.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.CellularSlab.*;
import static org.gastronomica.PoreBalance.*;
import static org.gastronomica.Checks.range;

/** Material annuli in a round, fixed-bore cup. The coupled control volume
 * owns the whole inventory. No ring is a separate physical preparation. */
public final class AnnularBody {
    public static final int MAGIC=0x47524131;
    public record Coupling(int rings,double shearPa,double viscosityPas,double radialScale,double bridgeM,double dampingS,boolean quadratic,boolean exposed) {
        public Coupling(int n,double k,double eta,double scale,double bridge,double damping) {
            this(n,k,eta,scale,bridge,damping,false,false);
        }
        public Coupling(int n,double k,double eta,double scale,double bridge) {
            this(n,k,eta,scale,bridge,0);
        }
        public Coupling {
            range("rings",rings,1,32);
            range("shape stiffness",shearPa,0,1e6);
            range("shape viscosity",viscosityPas,0,1e8);
            range("radial transport",radialScale,0,10);
            range("bridge length",bridgeM,0,.01);
            range("aperture damping time",dampingS,0,1000);
        }
    }
    public record Traffic(double heatJ,double liquidKg,double airKg,double vaporKg,double shapeLossJ,
                          double maxCorrectionK) {}
    record Frame(Vessel cup,Coupling law,double kg,double joules,double volume,double workPa,
                 double shapeJ,Traffic traffic,Balance balance,byte[][] states) {}
    private final Vessel cup;
    private final Coupling law;
    private final double kg,joules,volume;
    private CellularSlab[] rings;
    static final int PORTS=0x47524132;
    record Connected(Frame body,CavitySystem.Snapshot state) {}
    private CavitySystem ports;
    private double load,shape;
    public AnnularBody(Mixture food,Vessel tin,double tinC,int layers,double phi,Network network,
                       Transport transport,MoistureMaterial sorption,Cavities.Law fracture,Coupling coupling,
                       CavitySystem.Law law) {
        this(food,tin,tinC,layers,phi,network,transport,sorption,fracture,coupling);
        if(coupling.exposed()) throw new IllegalArgumentException("Two slit outlets are ambiguous");
        ports=new CavitySystem(law,rings,kg,tin.areaM2());
    }
    public CavitySystem.Law cavityLaw() {return ports==null?null:ports.law();}
    private CavitySystem system() {
        if(ports==null) throw new IllegalStateException("No cavity system");
        return ports;
    }
    public CavitySystem.Stats communication() {return system().stats();}
    public List<CavitySystem.Face> faces() {return system().faces(rings);}
    public List<CavitySystem.Link> links() {return system().links();}
    public double couplingJ() {return system().coupling();}
    private Traffic traffic=new Traffic(0,0,0,0,0,0);
    private static double fraction(int i,int n) { return (2.*i+1)/(n*n); }
    private static Vessel checkCup(Vessel cup) {
        if(abs(2*sqrt(PI*cup.areaM2())-cup.perimeterM())>1.e-10)
            throw new IllegalArgumentException("Requires a circular vessel");
        return cup;
    }
    private Vessel section(int i,double a) {
        int n=law.rings;
        if(n==1) return cup;
        double f=fraction(i,n);
        return new Vessel(a,i==n-1?cup.perimeterM():0,cup.rimM(),cup.capacityJK()*f,
                cup.baseWM2K(),cup.sideWM2K(),cup.outsideM2()*f,cup.emissivity());
    }
    public AnnularBody(Mixture food,Vessel tin,double tinC,int layers,double phi,Network network,
                       Transport transport,MoistureMaterial sorption,Cavities.Law fracture,Coupling coupling) {
        cup=checkCup(tin); law=coupling;
        int n=law.rings;
        rings=new CellularSlab[n];
        double k=0,j=0,v=0;
        for(int i=0;i<n;i++) {
            double f=fraction(i,n);
            var portion=n==1?food:food.copy().split(f);
            var s=rings[i]=new CellularSlab(portion,section(i,f*cup.areaM2()),tinC,layers,phi,
                    network,transport,sorption,fracture);
            k+=s.totals().initialKg(); j+=s.totals().initialJ();
            for(Cell c:s.cells) v+=c.volume();
        }
        kg=k; joules=j; volume=v;
    }
    private AnnularBody(AnnularBody b) {
        cup=b.cup; law=b.law; kg=b.kg; joules=b.joules; volume=b.volume;
        ports=b.ports==null?null:b.ports.branch();
        traffic=b.traffic; load=b.load; shape=b.shape;
        rings=new CellularSlab[b.rings.length];
        for(int i=0;i<rings.length;i++) rings[i]=b.rings[i].branch();
    }
    public AnnularBody branch() { return new AnnularBody(this); }
    public double seconds() { return rings[0].read().seconds(); }
    public double shapeJ() { return shape; }
    public double wallLoadPa() { return load; }
    public Traffic traffic() { return traffic; }
    public double[] radiiM() {
        double[] r=new double[rings.length+1];
        double area=0;
        for(int i=0;i<rings.length;i++) r[i+1]=sqrt((area+=rings[i].tin.areaM2())/PI);
        return r;
    }
    public double[] areasM2() { return Arrays.stream(rings).mapToDouble(s->s.tin.areaM2()).toArray(); }
    // A coupled branch may debit only the material carried by this cell.
    double condensedCapacityJK(int ring,int cell) { return rings[ring].cells[cell].b.heatCapacity(); }
    /** The component balances have internal exchange baselines. Use totals for external transfers. */
    public List<Reading> read() { return Arrays.stream(rings).map(CellularSlab::read).toList(); }
    public List<Cavities.History> history() { return Arrays.stream(rings).map(CellularSlab::history).toList(); }
    public List<List<Cavities.Section>> geometry() {
        var mesh=new RingExchange.Mesh(rings,radiiM());
        List<List<Cavities.Section>> out=new ArrayList<>();
        for(int i=0;i<rings.length;i++) {
            var g=mesh.shape[i];
            for(int l=0;l<g.length;l++) {
                var a=g[l];
                g[l]=new Cavities.Section(a.gapLowM(),a.gapHighM(),a.broken(),a.detached(),
                        a.contactM2(),a.freeM2()+mesh.ledge[i][l],a.voidFraction(),a.fractureJ());
            }
            out.add(List.of(g));
        }
        return List.copyOf(out);
    }
    public Balance totals() {
        if(rings.length==1) return rings[0].totals();
        double m=0,j=shape,q=0,out=0,in=0,w=0,diss=traffic.shapeLossJ,elastic=0,
                a=0,b=0,c=0,d=0,e=0,f=0,g=0,h=0,t=0,u=0,v=0;
        for(var ring:rings) {
            var s=ring.totals();
            m+=s.storedKg(); j+=s.storageJ(); q+=s.heatJ(); out+=s.outJ(); in+=s.inJ();
            w+=s.atmosphereJ(); diss+=s.dissipationJ(); elastic+=s.springJ();
            a+=s.outAirKg(); b+=s.outVaporKg(); c+=s.inAirKg(); d+=s.inVaporKg();
            e+=s.evaporatedKg(); f+=s.condensedKg(); g+=s.surfaceOutKg(); h+=s.surfaceInKg();
            t+=s.tinToFoodJ(); u+=s.freeHeatJ(); v+=s.endpointDefectJ();
        }
        if(ports!=null) j+=ports.stats().faceJ()+ports.stats().gravityJ();
        return new Balance(kg,joules,m,j,q,out,in,w,diss,elastic,a,b,c,d,e,f,g,h,t,u,v);
    }

    /** Constrained backward Euler projection of area ratios towards free
     * isotropic dilation, with one area multiplier for the fixed bore. */
    static double[] project(double[] a,double[] free,double k,double drag) {
        int n=a.length;
        double mean=0;
        for(int i=0;i<n;i++) mean+=fraction(i,n)*free[i];
        double[] next=new double[n];
        for(int i=0;i<n;i++) {
            next[i]=k==0?a[i]:a[i]+k/(k+drag)*(1+free[i]-mean-a[i]);
            if(!(next[i]>0)) throw new IllegalStateException("Annulus exhausted");
        }
        return next;
    }
    // The positive stationary point of the constrained log-barrier potential.
    // With k>0, the multiplier is bracketed by the reactions at the old areas.
    static double positive(double a,double q,double k,double drag,double lambda) {
        double b=k/q+lambda-drag*a;
        if(drag==0) return b<=0?Double.POSITIVE_INFINITY:k/b;
        double root=sqrt(b*b+4*drag*k);
        return b<0?(root-b)/(2*drag):2*k/(root+b);
    }
    static double multiplier(double[] a,double[] q,double k,double drag) {
        double lo=Double.POSITIVE_INFINITY,hi=-lo;
        for(int i=0;i<a.length;i++) {
            double r=k*(1/a[i]-1/q[i]);
            lo=min(lo,r); hi=max(hi,r);
        }
        for(int step=0;step<64 && nextUp(lo)<hi;step++) {
            double mid=.5*(lo+hi),area=0;
            for(int i=0;i<a.length;i++)
                area+=fraction(i,a.length)*positive(a[i],q[i],k,drag,mid);
            if(area>1) lo=mid; else hi=mid;
        }
        return hi;
    }
    private double[] natural() {
        int n=rings.length;
        double[] free=new double[n];
        for(int i=0;i<n;i++) {
            double v=0;
            for(var c:rings[i].cells) v+=c.volume();
            free[i]=pow(v/(volume*fraction(i,n)),2./3);
        }
        return free;
    }
    private double energy(double[] free) {
        double e=0;
        for(int i=0;i<rings.length;i++) {
            double f=fraction(i,rings.length);
            double a=rings[i].tin.areaM2()/(cup.areaM2()*f);
            double residual=a-free[i];
            if(law.quadratic) e+=.5*law.shearPa*volume*f*residual*residual;
            else {
                double y=residual/free[i];
                e+=law.shearPa*volume*f*max(0,y-log1p(y));
            }
        }
        return e;
    }
    private void deform(double dt,RingExchange meter,double refund) {
        int n=rings.length;
        double[] free=natural(),a=areasM2();
        double mean=0,cap=0,metal=0;
        for(int i=0;i<n;i++) {
            double f=fraction(i,n);
            a[i]/=cup.areaM2()*f;
            mean+=f*free[i]; metal+=rings[i].metal()*f;
            for(var c:rings[i].cells) cap+=c.heatCapacity();
        }
        load=law.shearPa*(mean-1);
        double[] u;
        if(law.quadratic || law.shearPa==0) u=project(a,free,law.shearPa,law.viscosityPas/dt);
        else {
            load=multiplier(a,free,law.shearPa,law.viscosityPas/dt);
            u=new double[n];
            for(int i=0;i<n;i++) u[i]=positive(a[i],free[i],law.shearPa,law.viscosityPas/dt,load);
        }
        double used=0;
        for(int i=0;i<n;i++) {
            double f=fraction(i,n);
            double area=i==n-1?cup.areaM2()-used:cup.areaM2()*f*u[i];
            if(!(area>0)) throw new IllegalStateException("Nonpositive area");
            rings[i].tin=section(i,area); used+=area;
            rings[i].metal(metal);
            meter.loss+=volume*f*law.viscosityPas/dt*(u[i]-a[i])*(u[i]-a[i]);
        }
        double next=energy(free);
        // Closed operator split. Pay the change in stored distortion energy
        // from sensible heat at fixed water, void inventory and geometry.
        double correction=(shape-next+refund)/cap;
        if(!(abs(correction)<.05)) throw new IllegalStateException("Excess shape temperature correction");
        meter.correction=max(meter.correction,abs(correction));
        if(correction!=0) for(var s:rings) for(var c:s.cells) {
            double after=c.b.temperatureC+correction;
            if(!(after>=.01 && after<=275)) throw new IllegalStateException("Thermal correction domain");
            s.receive(0,c.heatCapacity()*correction);
            c.p*=(after+K0)/(c.b.temperatureC+K0);
            c.b.temperatureC=c.b.surfaceC=after;
        }
        shape=next;
    }
    public void step(double dt,Forcing forcing) {
        range("annular timestep",dt,1.e-5,1);
        var candidate=branch();
        candidate.advance(dt,forcing);
        var b=candidate.totals();
        if(!(abs(b.massErrorKg())<1e-10 && abs(b.energyErrorJ())<1e-5))
            throw new IllegalStateException("Body balance");
        ports=candidate.ports;
        rings=candidate.rings; traffic=candidate.traffic; shape=candidate.shape; load=candidate.load;
    }
    private void advance(double dt,Forcing forcing) {
        if(rings.length==1) {
            var visible=law.exposed?new RingExchange.Mesh(rings,radiiM()).exposed[0]:null;
            rings[0].advance(dt,forcing,law,null,visible);
            return;
        }
        var meter=new RingExchange(traffic);
        var mesh=new RingExchange.Mesh(rings,radiiM());
        if(ports!=null) ports.exchange(rings,mesh.r,forcing.air(),dt/2);
        meter.transmit(mesh,rings,law.radialScale*dt);
        var pairs=ports==null?null:ports.prepare(rings,dt);
        for(int i=0;i<rings.length;i++) {
            // Rack conductance is extensive, in W/K for the whole vessel.
            var local=new Forcing(forcing.air(),forcing.rackC(),forcing.rackWK()*fraction(i,rings.length));
            rings[i].advance(dt,local,law,mesh.ledge[i],law.exposed?mesh.exposed[i]:null,pairs==null?null:pairs[i]);
        }
        deform(dt,meter,ports==null?0:ports.settle(rings,pairs));
        if(ports!=null) {
            ports.update(rings);
            ports.exchange(rings,radiiM(),forcing.air(),dt/2);
            ports.update(rings);
        }
        traffic=meter.total();
    }
    public byte[] save() {
        var f=new Frame(cup,law,kg,joules,volume,load,shape,traffic,totals(),
                Arrays.stream(rings).map(CellularSlab::save).toArray(byte[][]::new));
        return ports==null?KitchenWire.encode(f,MAGIC):KitchenWire.encode(new Connected(f,ports.save()),PORTS);
    }
    private AnnularBody(Frame f,CavitySystem.Snapshot state) {
        cup=checkCup(f.cup); law=f.law; kg=f.kg; joules=f.joules; volume=f.volume;
        load=f.workPa; shape=f.shapeJ; traffic=f.traffic;
        if(!(kg>0 && volume>0 && shape>=0 && f.states.length==law.rings && traffic.heatJ>=0
                && traffic.airKg>=0 && traffic.vaporKg>=0 && traffic.liquidKg>=0
                && traffic.shapeLossJ>=0 && traffic.maxCorrectionK>=0 && traffic.maxCorrectionK<.05))
            throw new IllegalArgumentException("Invalid body ledger");
        rings=Arrays.stream(f.states).map(CellularSlab::restore).toArray(CellularSlab[]::new);
        double sum=0;
        var first=rings[0];
        for(int i=0;i<rings.length;i++) {
            var s=rings[i];
            sum+=s.tin.areaM2();
            if(!section(i,s.tin.areaM2()).equals(s.tin) || s.cells.length!=first.cells.length ||
                    s.read().seconds()!=first.read().seconds() || s.metal()!=first.metal() ||
                    s.cavities==null || !s.cavities.law().equals(first.cavities.law()) ||
                    !s.compatible(first))
                throw new IllegalArgumentException("Ring mismatch");
        }
        if(law.rings==1 && (load!=0 || shape!=0 || !traffic.equals(new Traffic(0,0,0,0,0,0))))
            throw new IllegalArgumentException("Spurious radial history");
        if(seconds()==0) {
            double original=0;
            for(var s:rings) for(var c:s.cells) original+=c.volume();
            if(volume!=original || shape!=0 || !traffic.equals(new Traffic(0,0,0,0,0,0)))
                throw new IllegalArgumentException("Corrupt admission");
        }
        double reaction=0;
        if(seconds()>0 && law.rings>1) {
            double[] ref=natural();
            for(int i=0;i<rings.length;i++) {
                double w=fraction(i,rings.length),a=rings[i].tin.areaM2()/(cup.areaM2()*w);
                reaction+=law.shearPa*w*(law.quadratic?ref[i]-1:1/a-1/ref[i]);
            }
        }
        if(!(abs(load-reaction)<1e-7*max(1,abs(reaction))))
            throw new IllegalArgumentException("Area reaction");
        if(state!=null) {
            if(law.exposed) throw new IllegalArgumentException("Conflicting outlets");
            ports=CavitySystem.restore(state,rings,kg,cup.areaM2());
        }
        if(abs(sum-cup.areaM2())>1e-14 || (law.rings>1 && abs(shape-energy(natural()))>1e-12)
                || !f.balance.equals(totals()) || kg!=f.balance.initialKg() || joules!=f.balance.initialJ())
            throw new IllegalArgumentException("Body geometry or balance");
        SlabWire.meters(f.balance);
    }
    public static AnnularBody restore(byte[] data) {
        AnnularBody body;
        if(data.length>=4 && java.nio.ByteBuffer.wrap(data).getInt()==PORTS) {
            var frame=KitchenWire.decode(data,Connected.class,PORTS);
            body=new AnnularBody(frame.body,frame.state);
        } else body=new AnnularBody(KitchenWire.decode(data,Frame.class,MAGIC),null);
        if(!Arrays.equals(data,body.save())) throw new IllegalArgumentException("Noncanonical body");
        return body;
    }
}
