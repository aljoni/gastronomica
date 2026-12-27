package org.gastronomica;

import java.util.*;
import org.gastronomica.oil.OilTransfer;
import org.gastronomica.oil.OilTransfer.*;

import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.range;
import static org.gastronomica.Component.*;

/**
 * Finite metal, liquid lipid and multiple deforming slabs. Import only a dry
 * plate, a pure liquid oil charge, or a water-free rendered receiver. This
 * session succeeds the original pan. Prior loads remain external to its books.
 * A separate surface and pore phase keeps incoming oil distinct from tissue fat.
 */
public final class OilPan {
    /** Fluid properties represent a chosen mobile regime. A zero permeability
     * disables ingress. Zero pit depth disables retention on withdrawal. */
    public record Model(Oil oil, Meniscus pore, Texture texture, double kM2, double depthM,
                        double nominalM, double dryH, double conductivity, double panH,
                        double opposingPa, boolean uptakeInContact) {
        public Model {
            Objects.requireNonNull(oil); Objects.requireNonNull(pore); Objects.requireNonNull(texture);
            range("permeability", kM2, 0, 1e-8);
            range("maximum invasion layer m",depthM,1e-6,.05);
            range("nominal depth m",nominalM,1e-6,.01);
            range("dry contact",dryH,0,2000);
            range("oil conductivity",conductivity,.01,2);
            range("oil-metal film",panH,0,2000);
            range("outward pressure",opposingPa,-1e6,1e6);
        }
    }
    public record Region(MoistureProfile host, double surfaceKg, double absorbedKg, double availableM3,
                         double coatingC, double grossInKg, double expelledKg) {
        public double totalKg() { return host.massKg()+surfaceKg+absorbedKg; }
    }
    public record Balance(double seconds, double plateC, double oilC, double wetFraction,
                          double panKg, double surfaceKg, double absorbedKg, double electricityJ,
                          double roomJ, double storageJ, double initialJ, double vaporJ, double gasJ,
                          double conversionJ, double initialKg, double storedKg, double outKg,
                          double residualJ, double residualKg, double lipidResidualKg) {}
    private static final double AREA=.040, CP=FAT.cp();
    private final Model m;
    private final double capacity, target, power, loss, room, initialOil, startKg, startJ;
    private final Boundary air, rack;
    private final double origin;
    private State s;

    private static final class Zone {
        final PorousFood food;
        final MoistureProfile start;
        double film, internal, space, in, out;
        Zone(PorousFood food,MoistureProfile start) { this.food=food; this.start=start; }
        Zone copy() {
            var z=new Zone(food.copy(),start);
            z.film=film; z.internal=internal; z.space=space; z.in=in; z.out=out;
            return z;
        }
        double temp() { return food.cells[0].temperatureC; }
    }
    private static final class State {
        final List<Zone> zones = new ArrayList<>();
        double plate, oil, pan, powerJ, roomJ, elapsed, wet;
        boolean resting;
        State copy() {
            var b=new State();
            b.plate=plate; b.oil=oil; b.pan=pan; b.powerJ=powerJ; b.roomJ=roomJ;
            b.elapsed=elapsed; b.resting=resting; b.wet=wet;
            for (var z:zones) b.zones.add(z.copy());
            return b;
        }
    }

    public OilPan(PanPool source, List<PorousFood> slabs, Model model, double roomC,
                  Boundary exposed, Boundary cooling) {
        m=Objects.requireNonNull(model);
        room=range("room",roomC,0,60);
        air=Objects.requireNonNull(exposed); rack=Objects.requireNonNull(cooling);
        var b=source.medium();
        if (source.capacityJPerK()==0 || source.waterKg()!=0 || slabs.isEmpty()
                || (b!=null && (source.lipidKg()!=0 || b.fatKg()!=b.initialKg() ||
                b.liquidFatKg()!=b.fatKg() || b.charge().fusionJPerKg()!=0 ||
                abs(b.enthalpyJ()-b.fatKg()*CP*b.temperatureC())>1e-8)))
            throw new IllegalArgumentException("Finite plate with at most one pure liquid lipid required");
        origin=source.seconds();
        target=source.targetC(); power=source.powerW(); loss=source.lossWPerK();
        capacity=source.capacityJPerK();
        initialOil=b==null?source.lipidKg():b.fatKg();
        s=new State();
        s.plate=source.panC(); s.pan=initialOil;
        s.oil=initialOil==0?s.plate:b==null?source.temperatureC():b.temperatureC();
        s.wet=coverage(s.pan);
        double kg=initialOil, j=capacity*s.plate+CP*initialOil*s.oil, area=0;
        var distinct=Collections.newSetFromMap(new IdentityHashMap<PorousFood,Boolean>());
        for (var f:slabs) {
            if (!distinct.add(f) || f.geometry().kind()!=Geometry.Kind.SLAB || f.observe().seconds()!=0)
                throw new IllegalArgumentException("Use distinct freshly projected slabs");
            var p=f.observe();
            s.zones.add(new Zone(f.copy(),p));
            area+=p.geometry().scale();
            kg+=p.massKg(); j+=p.balance().storedJ();
        }
        range("area",area,0,AREA+8*ulp(AREA));
        startKg=kg; startJ=j;
    }

    private double coverage(double kg) { return min(1,kg/(m.oil.densityKgM3()*m.nominalM*AREA)); }

    public Region region(int i) {
        Zone z=s.zones.get(i);
        return new Region(z.food.observe(),z.film,z.internal,z.space,z.temp(),z.in,z.out);
    }

    public Balance read() {
        double stored=capacity*s.plate+CP*s.pan*s.oil, mass=s.pan, film=0, inside=0;
        double out=0, vapor=0, gas=0, conversion=0, ambient=s.roomJ;
        for (Zone z:s.zones) {
            var p=z.food.observe();
            var b=p.balance();
            mass+=p.massKg()+z.film+z.internal;
            stored+=b.storedJ()+CP*(z.film+z.internal)*z.temp();
            film+=z.film; inside+=z.internal;
            vapor+=b.vaporJ(); gas+=b.gasJ(); conversion+=b.conversionJ();
            out+=b.evaporatedKg()-b.condensedKg()+b.ventedCo2Kg();
            ambient-=b.highHeatJ();
        }
        return new Balance(origin+s.elapsed,s.plate,s.oil,s.wet,s.pan,film,inside,s.powerJ,ambient,
            stored,startJ,vapor,gas,conversion,startKg,mass,out,
            startJ+s.powerJ-ambient+conversion-vapor-gas-stored,startKg-out-mass,
            initialOil-s.pan-film-inside);
    }

    /** Commit the contact products and their energy together. After removal,
     * continue both the unloaded plate (power off) and every resting slab. */
    public void advance(double seconds, boolean rest) {
        range("step",seconds,1e-6,1);
        if (s.resting && !rest) throw new IllegalStateException("Re-entry not supported in this assay");
        var x=s.copy();
        if (rest && !x.resting) lift(x);
        tick(x,seconds,rest);
        s=x;
    }

    /** Separate at the current instant. The reported wetted fraction thereafter
     * describes the detached footprint at lift, not remaining pan coverage. */
    public void lift() {
        if (s.resting) throw new IllegalStateException("Already removed");
        var x=s.copy();
        lift(x);
        s=x;
    }

    private void lift(State x) {
        double depth=m.texture.retainedM(m.oil);
        double kg=0;
        for (Zone z:x.zones) {
            double local=x.pan*z.food.geometry().scale()/AREA;
            double pick=min(max(0,x.pan-kg),min(local,m.oil.densityKgM3()*depth*coverage(x.pan)*z.food.geometry().scale()));
            equilibrate(z,z.internal*z.temp(),pick,x.oil);
            z.film=pick;
            kg+=pick;
        }
        x.pan=range("remaining oil",max(0,x.pan-kg),0,initialOil+8*ulp(initialOil));
        x.resting=true;
    }

    // Equilibrate an owned, compositionally distinct lipid phase with the contact
    // storage cell. Its opposite heat entry is in the host's link ledger.
    private static void equilibrate(Zone z,double oldKgC,double extraKg,double inletC) {
        var f=z.food;
        var b=f.cells[0];
        double c=b.heatCapacity(), t=b.temperatureC;
        double attached=z.internal+z.film+extraKg;
        if (attached==0) return;
        double next=(c*t+CP*(oldKgC+extraKg*inletC))/(c+CP*attached);
        f.totals.link+=c*(next-t);
        b.surfaceC=b.temperatureC=range("contact C",next,0,280);
        f.peaks[0]=max(f.peaks[0],next);
    }

    // Gross storage opened by local water depletion minus volume contraction.
    // The first wet obstruction terminates the path. Exclude pre-existing voids.
    private void invade(Zone z,double wet,double dt,double sourceKg,boolean rest,double oilC) {
        var p=z.food.observe();
        double space=0, length=0;
        for (int i=0; i<p.cells().size() && length<m.depthM; i++) {
            var a=z.start.cells().get(i); var b=p.cells().get(i);
            double loss=(a.food().kg(WATER)-b.food().kg(WATER))/997;
            double free=min(b.volumeM3()*b.porosity(),loss+min(0,b.volumeM3()-a.volumeM3()));
            if (free<=0) break;
            double width=p.geometry().widthM(i), use=min(m.depthM-length,width);
            space+=free*(use/width);
            length+=use;
        }
        double area=wet*p.geometry().scale();
        z.space=space*wet;
        double next=0;
        if (length>0 && (rest || m.uptakeInContact)) {
            double retention=rest?max(0,m.texture.mouth().suctionPa()):0;
            double pressure=m.pore.suctionPa()-retention-(rest?0:m.opposingPa);
            double phi=space/(length*p.geometry().scale());
            double ceiling=phi*m.pore.radiusM()*m.pore.radiusM()/8;
            next=OilTransfer.poreKg(m.oil,pressure,min(m.kM2,ceiling),area,length,
                    min(z.space,area*length),z.internal,sourceKg,dt);
        }
        double dm=next-z.internal;
        if (dm>0) {
            if (!rest) equilibrate(z,z.internal*z.temp(),dm,oilC);
            z.in+=dm;
        } else z.out-=dm;
        if (rest) z.film=max(0,z.film-dm);
        z.internal=next;
    }

    private void tick(State x,double dt,boolean rest) {
        double wet=rest?x.wet:coverage(x.pan);
        double oilArea=coverage(x.pan)*AREA;
        double thickness=oilArea==0?0:x.pan/(m.oil.densityKgM3()*oilArea);
        double oilH=wet*m.dryH/(1+m.dryH*thickness/(2*m.conductivity));
        double directH=(1-wet)*m.dryH, h=directH+oilH;
        double faceC=h==0?x.plate:(directH*x.plate+oilH*x.oil)/h;
        var low=rest?rack:Boundary.contact(faceC,h);
        double direct=0, through=0, taken=0, returned=0, returnedKgC=0,area=0;
        for (var z:x.zones) {
            var f=z.food;
            area+=f.geometry().scale();
            double previous=z.internal, held=(previous+z.film)*z.temp();
            var before=f.traffic(false);
            f.advance(dt,low,rest?rack:air);
            var after=f.traffic(false);
            double q=after.heatJ()-before.heatJ();
            if (rest) x.roomJ-=q;
            else {
                double path=h==0?0:oilH*(q/h+(x.oil-faceC)*(after.areaSecondsM2()-before.areaSecondsM2()));
                through+=path; direct+=q-path;
            }
            equilibrate(z,held,0,x.oil);
            invade(z,wet,dt,rest?z.film:x.pan*f.geometry().scale()/AREA,rest,x.oil);
            if (!rest) {
                double dm=z.internal-previous;
                taken+=max(0,dm);
                returned+=max(0,-dm);
                returnedKgC+=max(0,-dm)*z.temp();
            }
        }
        range("area",area,0,AREA+8*ulp(AREA));
        double g=m.panH*oilArea, a=10*max(0,oilArea-(rest?0:wet*area));
        if (x.pan>0 && dt*(g+a+oilH*(rest?0:area))> .6*CP*x.pan)
            throw new IllegalArgumentException("Refine oil step");
        double qPan=dt*g*(x.plate-x.oil);
        double qRoom=dt*a*(x.oil-room);
        double oilJ=CP*(x.pan*x.oil+returnedKgC)+qPan-qRoom-through;
        // Withdrawn mass carried its start-of-tick enthalpy. The residual film
        // accepts the remaining flux. Reject exhaustion before it can overshoot.
        x.pan=range("remaining fat",x.pan-taken+returned,0,initialOil+1e-12);
        double remaining=oilJ-CP*taken*x.oil;
        if (x.pan>0) x.oil=range("oil C",remaining/(CP*x.pan),0,280);
        else if (abs(remaining)>1e-10) throw new IllegalArgumentException("Empty film still carrying heat");
        double demand=qPan+direct;
        double drive=rest?0:clamp(capacity*(target-x.plate)+demand+dt*loss*(target-room),0,power*dt);
        x.plate=range("pan C",(x.plate*capacity+drive-demand+dt*loss*room)/(capacity+dt*loss),0,280);
        x.roomJ+=qRoom+dt*loss*(x.plate-room);
        x.powerJ+=drive;
        x.elapsed+=dt;
        x.wet=rest?wet:coverage(x.pan);
    }

    private OilPan(OilPan a) {
        m=a.m; room=a.room; air=a.air; rack=a.rack; origin=a.origin; target=a.target;
        power=a.power; loss=a.loss; capacity=a.capacity; initialOil=a.initialOil;
        startKg=a.startKg; startJ=a.startJ; s=a.s.copy();
    }
    OilPan copy() { return new OilPan(this); }

    // Restore on the immutable admission configuration, including the original
    // reference cells used to compute local water displacement.
    record Part(byte[] column,double film,double internal,double space,double in,double out) {}
    record Frame(double plate,double oil,double pan,double powerJ,double roomJ,double elapsed,
                 double wet,boolean resting,Part[] parts) {}
    Frame frame() {
        return new Frame(s.plate,s.oil,s.pan,s.powerJ,s.roomJ,s.elapsed,s.wet,s.resting,s.zones.stream()
                .map(z->new Part(z.food.save(),z.film,z.internal,z.space,z.in,z.out)).toArray(Part[]::new));
    }
    void restoreFrame(Frame frame) {
        var x=new State();
        if(frame.parts.length!=s.zones.size()) throw new IllegalArgumentException("Region count");
        for(int i=0;i<frame.parts.length;i++) {
            Part p=frame.parts[i];
            Zone z=new Zone(PorousFood.restore(p.column),s.zones.get(i).start);
            if(z.start.cells().size()!=z.food.geometry().cells() || p.film<0 || p.internal<0 || p.space<0 ||
                    p.in<0 || p.out<0 || abs(p.in-p.out-p.internal)>1e-12)
                throw new IllegalArgumentException("Invalid lipid state");
            z.film=p.film; z.internal=p.internal; z.space=p.space; z.in=p.in; z.out=p.out;
            x.zones.add(z);
        }
        x.plate=range("plate",frame.plate,0,280); x.oil=range("oil",frame.oil,0,280);
        x.pan=range("pan",frame.pan,0,initialOil+1e-12);
        x.powerJ=frame.powerJ; x.roomJ=frame.roomJ;
        x.elapsed=range("elapsed",frame.elapsed,0,1e12);
        x.wet=range("coverage",frame.wet,0,1);
        x.resting=frame.resting;
        s=x;
        var q=read();
        if(!(abs(q.lipidResidualKg)<1e-11 && abs(q.residualJ)<1e-5 && abs(q.residualKg)<1e-10))
            throw new IllegalArgumentException("Invalid oil budget");
    }
}
