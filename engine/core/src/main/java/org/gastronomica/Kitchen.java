package org.gastronomica;

import java.util.*;
import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.range;
import static org.gastronomica.Component.*;

/**
 * A single writer advances a set of independently integrated systems at fixed
 * communication ticks. Commands at a tick execute in submission order after
 * the preceding interval. All imports cross the system boundary explicitly.
 * No recipe names, graphics clock, file paths or host callbacks.
 */
public final class Kitchen {
    public sealed interface Task {}
    /** Static input or history, never a live owner. An import books new material. */
    public record Packet(byte[] bytes) {
        public Packet { bytes=bytes.clone(); }
        @Override public byte[] bytes() { return bytes.clone(); }
        @Override public boolean equals(Object o) { return o instanceof Packet p && Arrays.equals(bytes,p.bytes); }
        @Override public int hashCode() { return Arrays.hashCode(bytes); }
    }
    /** A prescribed external boundary, shared by independently exposed owners. */
    public record Zone(String id,Environment boundary,Action action,double intensity) implements Task {
        public Zone {
            Objects.requireNonNull(boundary); Objects.requireNonNull(action);
            range("motion",intensity,0,action==Action.REST?0:1);
        }
    }
    public record Import(String id,String zone,Packet batch) implements Task {}
    public record Move(String id,String zone) implements Task {}
    public record Divide(String id,String portion,double fraction) implements Task {}
    public record Blend(String first,String second,String result,String zone) implements Task {}
    public record Export(String id) implements Task {}
    public record Bath(String id,Immersion.Solid solid,Immersion.Law law,Immersion.Liquid liquid,
                       int coatCells,double reservoirC,double conductanceWK,int hz) implements Task {}
    public record Drive(String bath,double reservoirC,double conductanceWK) implements Task {
        public Drive { range("reservoir",reservoirC,0,100); range("coupling",conductanceWK,0,1e5); }
    }
    public record Pour(String id,String bath,double acidKg,Immersion.Projection projection) implements Task {}
    public record Contact(String liquid,String ice,String result,double conductanceWK) implements Task {}
    /** Includes configured tins, specimens, control and prehistory at the instant of admission. */
    public record Oven(String id,Packet checkpoint) implements Task {}
    public record Door(String oven,boolean open) implements Task {}
    public record Place(String oven,String tin,boolean inside) implements Task {}
    public record Shift(String oven,String from,String to) implements Task {}
    public record Target(String appliance,double celsius) implements Task {}
    public record Plate(String id,double initialC,double capacityJK,double powerW,double lossWK,
                        double roomC,double targetC,int hz) implements Task {}
    public record Mount(String plate,String load,Packet strip) implements Task {}
    public record Turn(String plate) implements Task {}
    public record Unload(String plate,Boundary rack) implements Task {}
    public record Coating(String plate,String load,Packet[] columns,OilPan.Model model,
                          Boundary exposed,Boundary rack) implements Task {
        public Coating { columns=columns.clone(); }
        @Override public Packet[] columns() { return columns.clone(); }
        @Override public boolean equals(Object x) {
            return x instanceof Coating c && plate.equals(c.plate) && load.equals(c.load) &&
                    Arrays.equals(columns,c.columns) && model.equals(c.model) && exposed.equals(c.exposed)
                    && rack.equals(c.rack);
        }
        @Override public int hashCode() {
            return Objects.hash(plate,load,Arrays.hashCode(columns),model,exposed,rack);
        }
    }
    public record Lift(String plate) implements Task {}

    /** A deformable preparation and its finite vessel move together. */
    public sealed interface Climate {}
    public record Exposure(CellularSlab.Forcing boundary) implements Climate {
        public Exposure { Objects.requireNonNull(boundary); }
    }
    /** Samples the named oven as a one-way imposed climate. No second charge
     * against its heat or humidity ledger. See kitchen/iv/Checkpoint.md. */
    public record Follow(String oven,double hWM2K,double emissivity,double transferMS,double rackWK)
            implements Climate {
        public Follow {
            Objects.requireNonNull(oven);
            range("convective transfer",hWM2K,0,1e6);
            range("emissivity",emissivity,0,1);
            range("film speed",transferMS,0,1);
            range("rack contact",rackWK,0,500);
        }
        CellularSlab.Forcing forcing(KitchenOven.Reading r) {
            var air=new Boundary(r.airC(),hWM2K,r.wallC(),emissivity,transferMS,r.vaporPa(),0);
            return new CellularSlab.Forcing(air,r.rackC(),rackWK);
        }
    }
    public record Deform(String id,Packet checkpoint,int hz,Climate climate) implements Task {}
    public record Expose(String id,Climate climate) implements Task {}
    /** One-way switch from a communicating thermal body to a sealed mechanical probe.
     * The kitchen retains its ID and source. No second admission or cooling clock. */
    public record Release(String id,AxialAssembly.Law law) implements Task {
        public Release {
            Objects.requireNonNull(law);
            if(law.ventPerS()!=0) throw new IllegalArgumentException("Release needs a sealed inventory");
        }
    }
    /** During a short probe the archived thermal fields are held fixed. */
    public record Isothermal() implements Climate {}
    /** Only changes relative to the initial mechanical projection enter the kitchen.
     * Gas work is internal. Mechanical and quadrature losses are explicit sinks. */
    public record ReleaseBalance(CellularSlab.Balance source,double seconds,AxialAssembly.Report report,
                                 AxialAssembly.Report initial) {
        public double massErrorKg() {
            return (report.massKg()-initial.massKg())+(report.gasKg()-initial.gasKg());
        }
        public double changeJ() {
            return (report.energyJ()-initial.energyJ())+(report.gasEnergyJ()-initial.gasEnergyJ());
        }
        public double storedKg() { return source.storedKg()+massErrorKg(); }
        public double storageJ() { return source.storageJ()+changeJ(); }
        public double boundaryJ() {
            return report.bathJ()+report.enthalpyJ()-report.ambientJ()-report.quadratureJ()-report.lossJ();
        }
        public double energyErrorJ() { return boundaryJ()-changeJ(); }
    }


    public record Event(long tick,long order,Task operation) {}
    public record Source(String id,String zone,Packet checkpoint) {
        public Observation observation() { return Mixture.restore(checkpoint.bytes()).observe(); }
    }
    public record Receipt(Event event,List<Source> before,List<Source> after,double admittedKg,double admittedJ,
                          double removedKg,double removedJ) {
        public Receipt { before=List.copyOf(before); after=List.copyOf(after); }
    }
    public record PlateView(double seconds,double plateC,double panFatKg,double panWaterKg,double receiverJ,
                            double stripsKg,double stripsWaterKg,double stripsJ,Optional<String> attached,
                            Optional<String> coated,boolean lifted,Optional<OilPan.Balance> oil) {}
    public record Account(double inputKg,double inputJ,double storedKg,double storedJ,double electricJ,
                          double boundaryJ,double conversionJ,double exportedKg,double exportedJ) {
        public double massErrorKg() { return inputKg-exportedKg-storedKg; }
        public double energyErrorJ() { return inputJ+electricJ+boundaryJ+conversionJ-exportedJ-storedJ; }
        void verify() {
            if(!(abs(massErrorKg())<1e-9 && abs(energyErrorJ())<1e-4))
                throw new IllegalStateException("Kitchen conservation failure "+massErrorKg()+" kg "+energyErrorJ()+" J");
        }
    }
    static final class Totals {
        double kg,j,electric,heat,conversion,outKg,outJ,inKg,inJ;
        void arrive(double mass,double energy) { inKg+=mass; inJ+=energy; }
        void store(double mass,double energy) { kg+=mass; j+=energy; }
        void dump(double mass,double energy) { outKg+=mass; outJ+=energy; }
        void drive(double work,double thermal,double reaction) { electric+=work; heat+=thermal; conversion+=reaction; }
        Account book(double mass,double energy) {
            return new Account(inKg,inJ,mass,energy,electric,heat,conversion,outKg,outJ);
        }
        void interval(Totals start,Totals end) {
            arrive(end.inKg-start.inKg,end.inJ-start.inJ);
            dump(end.outKg-start.outKg,end.outJ-start.outJ);
            drive(end.electric-start.electric,end.heat-start.heat,end.conversion-start.conversion);
        }
    }
    record Load(String zone,Mixture material) {}
    record Vessel(int hz,Drive drive,Immersion contents) {}
    record LiquidState(int hz,Drive drive,Immersion.Frame frame) {}
    record Pair(String id,PhaseExchange state) {}
    // Keep the scheduler independent of geometry. A packet contains exactly
    // one occupied vessel. Its own version selects a closed set of solvers.
    private sealed interface Occupant {
        byte[] save();
        Occupant branch();
        void count(Totals t);
        static Occupant restore(byte[] data) {
            if(data.length<4) throw new IllegalArgumentException("Truncated vessel");
            return switch(java.nio.ByteBuffer.wrap(data).getInt()) {
                case AGK1 -> Probe.restore(data);
                case SlabWire.MAGIC -> new Column(CellularSlab.restore(data));
                case AnnularBody.MAGIC,AnnularBody.PORTS -> new Rings(AnnularBody.restore(data));
                default -> throw new IllegalArgumentException("Unsupported deformable vessel");
            };
        }
    }
    private sealed interface Thermal extends Occupant {
        void step(double dt,CellularSlab.Forcing forcing);
        CellularSlab.Balance totals();
        default void count(Totals t) {
            var b=totals();
            t.store(b.storedKg(),b.storageJ());
            t.arrive(b.inAirKg()+b.inVaporKg(),b.inJ());
            t.dump(b.outAirKg()+b.outVaporKg(),b.outJ());
            t.drive(0,b.heatJ()-b.atmosphereJ(),0);
        }
    }
    private static final int AGK1=0x41474b31;
    record Fixture(Packet origin,Packet motion) {}
    private record Probe(Packet origin,CellularSlab.Balance source,AxialAssembly.Report initial,
                         AxialAssembly motion) implements Occupant {
        static Probe start(AnnularBody body,AxialAssembly.Law law) {
            var packet=new Packet(body.save());
            if(java.nio.ByteBuffer.wrap(packet.bytes()).getInt()!=AnnularBody.PORTS)
                throw new IllegalArgumentException("Release requires a GRA2 frame");
            var solver=AxialAssembly.from(body,law);
            return new Probe(packet,body.totals(),solver.report(),solver);
        }
        public Probe branch() { return new Probe(origin,source,initial,motion.branch()); }
        public byte[] save() {
            return KitchenWire.encode(new Fixture(origin,new Packet(motion.save())),AGK1);
        }
        static Probe restore(byte[] data) {
            var frame=KitchenWire.decode(data,Fixture.class,AGK1);
            var current=AxialAssembly.restore(frame.motion.bytes());
            if(current.law().ventPerS()!=0) throw new IllegalArgumentException("Unsealed release");
            // Re-evaluate the zero of energy only. Never initialise live motion from thermal geometry.
            var ref=start(AnnularBody.restore(frame.origin.bytes()),current.law());
            checkDomain(ref.motion,current);
            var result=new Probe(ref.origin,ref.source,ref.initial,current);
            if(!Arrays.equals(result.save(),data)) throw new IllegalArgumentException("Noncanonical probe");
            result.balance();
            return result;
        }
        // A valid nested CRC alone does not bind the live fixture to its material.
        private static void checkDomain(AxialAssembly start,AxialAssembly now) {
            var a=start.pieces(); var b=now.pieces();
            var c=start.pockets(); var d=now.pockets();
            var e=start.bonds(); var f=now.bonds();
            if(!start.ports().equals(now.ports()) || a.size()!=b.size() || c.size()!=d.size() || e.size()!=f.size())
                throw new IllegalArgumentException("Release topology mismatch");
            for(int i=0;i<a.size();i++) {
                var x=a.get(i); var y=b.get(i);
                if(x.ring()!=y.ring() || x.massKg()!=y.massKg() || x.setting()!=y.setting()
                        || x.lowM()!=y.lowM() || x.highM()!=y.highM())
                    throw new IllegalArgumentException("Release material mismatch");
            }
            for(int i=0;i<c.size();i++) {
                var x=c.get(i); var y=d.get(i);
                if(x.lower()!=y.lower() || x.upper()!=y.upper() || x.cell()!=y.cell()
                        || x.areaM2()!=y.areaM2() || x.deadM3()!=y.deadM3() || x.tempC()!=y.tempC())
                    throw new IllegalArgumentException("Release pocket mismatch");
            }
            for(int i=0;i<e.size();i++) {
                var x=e.get(i); var y=f.get(i);
                if(x.left()!=y.left() || x.right()!=y.right() || x.shear()!=y.shear()
                        || x.radiusM()!=y.radiusM() || x.areaM2()!=y.areaM2()
                        || x.stiffnessNm()!=y.stiffnessNm() || x.strengthPa()!=y.strengthPa())
                    throw new IllegalArgumentException("Release bond mismatch");
            }
        }
        ReleaseBalance balance() {
            var r=motion.report();
            var b=new ReleaseBalance(source,motion.seconds(),r,initial);
            if(!(abs(r.massKg()-initial.massKg())<1e-12 && abs(r.airKg()-initial.airKg())<1e-12
                    && abs(r.vaporKg()-initial.vaporKg())<1e-12 && r.inAirKg()==0 && r.inVaporKg()==0
                    && abs(b.energyErrorJ())<1e-6))
                throw new IllegalArgumentException("Unbalanced release");
            return b;
        }
        public void count(Totals t) {
            var b=balance();
            t.store(b.storedKg(),b.storageJ());
            t.drive(0,b.boundaryJ(),0);
        }
    }
    private record Column(CellularSlab slab) implements Thermal {
        public byte[] save() { return slab.save(); }
        public Column branch() { return new Column(slab.branch()); }
        public void step(double dt,CellularSlab.Forcing f) { slab.step(dt,f); }
        public CellularSlab.Balance totals() { return slab.totals(); }
    }
    private record Rings(AnnularBody material) implements Thermal {
        public byte[] save() { return material.save(); }
        public Rings branch() { return new Rings(material.branch()); }
        public void step(double dt,CellularSlab.Forcing f) { material.step(dt,f); }
        public CellularSlab.Balance totals() { return material.totals(); }
    }
    private record Body(Occupant occupied,int hz,Climate climate) {}
    record Extended(Image kitchen,Deform[] bodies) {}
    private static final int GKI2=0x474b4932;
    record Entry(Event event,Source[] before,Source[] after,double admittedKg,double admittedJ,
                 double removedKg,double removedJ) {}
    record Image(int hz,long tick,long sequence,Account account,String[] allocated,Zone[] zones,
                 Source[] batches,LiquidState[] baths,Oven[] ovens,KitchenPlate.Frame[] plates,
                 Pair[] pairs,Event[] pending,Entry[] history) {}
    private static final Comparator<Event> ORDER=Comparator.comparingLong(Event::tick).thenComparingLong(Event::order);
    private static final long END=1_000_000_000L;
    private static final class World {
        final SortedSet<String> allocated=new TreeSet<>();
        final SortedMap<String,Zone> zones=new TreeMap<>();
        final SortedMap<String,Body> bodies=new TreeMap<>();
        final SortedMap<String,Load> batches=new TreeMap<>();
        final SortedMap<String,Vessel> baths=new TreeMap<>();
        final SortedMap<String,KitchenOven> ovens=new TreeMap<>();
        final SortedMap<String,KitchenPlate> plates=new TreeMap<>();
        final SortedMap<String,PhaseExchange> pairs=new TreeMap<>();
        final NavigableSet<Event> pending=new TreeSet<>(ORDER);
        final List<Entry> history=new ArrayList<>();
        final Totals ledger=new Totals();
        long tick,sequence;
        World() {}
        World(World other) {
            tick=other.tick; sequence=other.sequence;
            allocated.addAll(other.allocated); zones.putAll(other.zones);
            pending.addAll(other.pending); history.addAll(other.history);
            pairs.putAll(other.pairs);
            ledger.arrive(other.ledger.inKg,other.ledger.inJ);
            ledger.dump(other.ledger.outKg,other.ledger.outJ);
            ledger.drive(other.ledger.electric,other.ledger.heat,other.ledger.conversion);
            other.batches.forEach((k,l)->batches.put(k,new Load(l.zone,l.material.copy())));
            other.baths.forEach((k,b)->baths.put(k,new Vessel(b.hz,b.drive,Immersion.resume(b.contents.frame()))));
            other.ovens.forEach((k,o)->ovens.put(k,o.copy()));
            other.plates.forEach((k,p)->plates.put(k,new KitchenPlate(p)));
            other.bodies.forEach((k,b)->bodies.put(k,new Body(b.occupied.branch(),b.hz,b.climate)));
        }
        void reserve(String id) {
            if(!id.matches("[A-Za-z0-9_-]{1,48}") || !allocated.add(id))
                throw new IllegalArgumentException("Duplicate or invalid identity "+id);
        }
        Source source(String id) {
            var a=get(batches,id);
            return new Source(id,a.zone,new Packet(a.material.save()));
        }
        void put(String id,String zone,Mixture m) {
            get(zones,zone); reserve(id);
            var o=m.observe();
            if(!o.modelMemory().isEmpty() || o.activeYeastKg()>0 ||
                    o.kg(CO2)>0 || o.kg(ETHANOL)>0)
                throw new IllegalArgumentException("Unsupported empty, fermenting, volatile or extended bulk state");
            batches.put(id,new Load(zone,m));
        }
    }

    private final int hz;
    private World w=new World();
    public Kitchen(int ticksPerSecond) { hz=(int)range("clock Hz",ticksPerSecond,1,128); }
    public int hz() { return hz; }
    public long tick() { return w.tick; }
    public double seconds() { return (double)w.tick/hz; }
    public List<Event> pending() { return List.copyOf(w.pending); }
    public List<Receipt> history() {
        return w.history.stream().map(h->new Receipt(h.event,List.of(h.before),List.of(h.after),
                h.admittedKg,h.admittedJ,h.removedKg,h.removedJ)).toList();
    }
    public Set<String> batches() { return Collections.unmodifiableSet(new TreeSet<>(w.batches.keySet())); }
    public Observation batch(String id) { return get(w.batches,id).material.observe(); }
    public String location(String id) { return get(w.batches,id).zone; }
    public Set<String> bodies() { return Collections.unmodifiableSet(new TreeSet<>(w.bodies.keySet())); }
    /** Single-column measurement. A spatial vessel has no unique column profile. */
    public CellularSlab.Reading body(String id) {
        if(get(w.bodies,id).occupied instanceof Column c) return c.slab.read();
        throw new IllegalArgumentException("Body has no single column reading");
    }
    public boolean isAnnular(String id) { return get(w.bodies,id).occupied instanceof Rings; }
    public List<CellularSlab.Reading> rings(String id) {
        if(get(w.bodies,id).occupied instanceof Rings r) return List.copyOf(r.material.read());
        throw new IllegalArgumentException("Body has no active thermal rings");
    }
    public CellularSlab.Balance bodyBalance(String id) {
        if(get(w.bodies,id).occupied instanceof Thermal t) return t.totals();
        throw new IllegalArgumentException("Use releaseBalance for a structural test");
    }
    private Probe probe(String id) {
        if(get(w.bodies,id).occupied instanceof Probe p) return p;
        throw new IllegalArgumentException("Not a structural test");
    }
    public boolean isReleased(String id) { return get(w.bodies,id).occupied instanceof Probe; }
    public byte[] releaseSource(String id) { return probe(id).origin.bytes(); }
    public byte[] releaseFrame(String id) { return probe(id).motion.save(); }
    public ReleaseBalance releaseBalance(String id) { return probe(id).balance(); }
    public byte[] bodyFrame(String id) { return get(w.bodies,id).occupied.save(); }
    public Climate climate(String id) { return get(w.bodies,id).climate; }
    public Immersion.Reading bath(String id) { return get(w.baths,id).contents.read(); }
    public PhaseExchange.Reading contact(String id) { return get(w.pairs,id).read(); }
    public KitchenOven.Reading oven(String id) { return get(w.ovens,id).read(); }
    public KitchenOven.Holder tin(String id,String tin) { return get(w.ovens,id).holder(tin); }
    public PlateView plate(String id) { return get(w.plates,id).view(); }
    public OilPan.Region region(String id,int zone) { return get(w.plates,id).region(zone); }
    public MoistureProfile strip(String id,String load,int station,int lane) {
        return get(w.plates,id).strip(load).profile(station,lane);
    }
    private static <T> T get(Map<String,T> map,String id) {
        var value=map.get(id);
        if(value==null) throw new IllegalArgumentException("No such live owner or location "+id);
        return value;
    }
    private int frequency(int frequency) {
        if(frequency<hz || frequency>1024 || frequency%hz!=0)
            throw new IllegalArgumentException("Local frequency must be an integer multiple of the clock");
        return frequency;
    }
    private static double energy(Observation b) {
        return b.temperatureC()*b.heatCapacityJPerK()-org.gastronomica.Thermal.FUSION*b.iceKg();
    }
    private static void cavity(KitchenOven o,Totals t) {
        var r=o.read(); var d=o.design();
        double j=r.airJ()+d.wallJK()*r.wallC()+d.rackJK()*r.rackC(),kg=r.vaporKg();
        for(String key:o.locations()) {
            var s=o.holder(key);
            j+=s.tin().capacityJK()*s.tinC();
            if(s.profile()!=null) {
                j+=s.profile().balance().storedJ(); kg+=s.profile().massKg();
            }
        }
        t.store(kg,j);
        t.drive(r.electricJ(),-r.shellJ(),r.conversionJ());
        t.dump(r.ventKg()+r.gasKg(),r.ventJ()+r.gasJ());
        if(!(abs(r.residualKg())<1e-9 && abs(r.residualJ())<1e-4)) throw new IllegalStateException("Oven budget");
    }
    private Totals totals() {
        var sum=new Totals();
        for(var l:w.batches.values()) {
            var p=l.material.observe(); var b=p.ledger();
            sum.store(p.massKg(),energy(p)); sum.dump(b.evaporatedKg(),b.vaporEnthalpyJ());
            sum.drive(0,b.heatJ(),0);
        }
        for(var a:w.baths.values()) {
            var b=a.contents.read();
            if(!(b.maxSpeciesErrorKg()<1e-10 && abs(b.massErrorKg())<1e-10 && abs(b.energyErrorJ())<1e-4))
                throw new IllegalStateException("Bath budget");
            sum.store(b.storedKg(),b.storedJ()); sum.drive(0,b.externalJ(),0);
        }
        for(var o:w.ovens.values()) cavity(o,sum);
        for(var body:w.bodies.values()) body.occupied.count(sum);
        for(var plate:w.plates.values()) plate.count(sum);
        for(var pair:w.pairs.values()) {
            var p=pair.read();
            sum.store(p.liquidKg()+p.iceKg(),p.enthalpyJ());
        }
        return sum;
    }
    public Account account() {
        var current=totals();
        return w.ledger.book(current.kg,current.j);
    }

    /** At the material step's endpoint the legacy hydrolysis and conversion
     * pools can have different cp. Book their independently calculated change.
     * Yeast, escaping gas and external extensions are excluded at admission. */
    private void stepBulk(Load l) {
        var z=get(w.zones,l.zone);
        var m=l.material;
        int n=(int)ceil(1.0/hz/m.parameters().maxStepSeconds());
        double dt=1.0/hz/n;
        for(int i=0;i<n;i++) {
            var a=m.observe();
            if(a.massKg()==0) continue; // terminal owner retains its depletion time and ledger
            var b=m.advance(dt,z.boundary,z.action,z.intensity).observe();
            if(a.liquidFatKg()!=b.liquidFatKg())
                throw new IllegalArgumentException("No bulk lipid fusion enthalpy in this zone");
            if(b.iceKg()!=0 && b.kg(WATER)!=b.massKg())
                throw new IllegalArgumentException("No freezing curve for this solution");
            double hydrolysis=(a.kg(STARCH)-b.kg(STARCH))/9;
            double sugar=a.kg(SUCROSE)-b.kg(SUCROSE);
            w.ledger.conversion+=b.temperatureC()*(hydrolysis*(GLUCOSE.cp()-WATER.cp())
                    + sugar*(CARAMEL.cp()-SUCROSE.cp()));
        }
    }
    private Body place(Occupant occupied,int steps,Climate climate) {
        frequency(steps);
        if((occupied instanceof Probe)!=(climate instanceof Isothermal))
            throw new IllegalArgumentException("Structural probes require an isothermal hold");
        if(Objects.requireNonNull(climate) instanceof Follow f &&
                get(w.ovens,f.oven).design().hz()%steps!=0)
            throw new IllegalArgumentException("Body frequency must divide the oven frequency");
        return new Body(occupied,steps,climate);
    }
    private Body admit(Deform entry) {
        var body=place(Occupant.restore(entry.checkpoint.bytes()),entry.hz,entry.climate);
        w.reserve(entry.id);
        w.bodies.put(entry.id,body);
        return body;
    }
    private void advanceClimate(String name,KitchenOven oven) {
        int local=oven.design().hz();
        var following=w.bodies.values().stream()
                .filter(b->b.climate instanceof Follow f && f.oven.equals(name)).toList();
        if(following.isEmpty()) { oven.advance(local/hz); return; }
        for(int step=0;step<local/hz;step++) {
            var air=oven.read();
            for(var body:following) if(step%(local/body.hz)==0)
                ((Thermal)body.occupied).step(1./body.hz,((Follow)body.climate).forcing(air));
            oven.advance(1);
        }
    }
    private Totals interval(Totals start) {
        for(var a:w.batches.values()) stepBulk(a);
        for(var b:w.baths.values()) for(int i=0;i<b.hz/hz;i++)
            b.contents.advance(1.0/b.hz,b.drive.reservoirC,b.drive.conductanceWK);
        w.ovens.forEach(this::advanceClimate);
        for(var body:w.bodies.values()) {
            if(body.climate instanceof Exposure e)
                for(int j=0;j<body.hz/hz;j++) ((Thermal)body.occupied).step(1./body.hz,e.boundary);
            else if(body.occupied instanceof Probe p)
                for(int j=0;j<body.hz/hz;j++) p.motion.advance(1./body.hz);
        }
        for(var p:w.plates.values()) p.advance(hz);
        w.pairs.replaceAll((id,p)->p.advance(1.0/hz));
        var end=totals();
        w.ledger.interval(start,end);
        w.ledger.book(end.kg,end.j).verify();
        w.tick++;
        return end;
    }
    private static void distinct(String a,String b) {
        if(a.equals(b)) throw new IllegalArgumentException("Duplicate donor");
    }
    private static void bulkBlend(Observation b) {
        if(b.kg(FAT)>0 && (b.kg(FAT)>=b.kg(WATER) || b.kg(FAT)>b.liquidFatKg()))
            throw new IllegalArgumentException("Separate lipid melting or dispersion unsupported");
    }
    private void execute(Event event) {
        var in=new ArrayList<Source>();
        var out=new ArrayList<Source>();
        var book=w.ledger;
        double mass=book.inKg,energyIn=book.inJ,lost=book.outKg,removed=book.outJ;
        switch(event.operation) {
            case Zone z -> {
                if(!w.zones.containsKey(z.id)) w.reserve(z.id);
                else w.batches.forEach((k,v)->{if(v.zone.equals(z.id)) in.add(w.source(k));});
                w.zones.put(z.id,z);
            }
            case Import x -> {
                var m=Mixture.restore(x.batch.bytes());
                if(m.observe().iceKg()!=0 && m.observe().kg(WATER)!=m.observe().massKg())
                    throw new IllegalArgumentException("No freezing curve for this solution");
                if(m.observe().massKg()<=0) throw new IllegalArgumentException("Empty import");
                w.put(x.id,x.zone,m);
                var b=m.observe();
                book.arrive(b.massKg(),energy(b));
                out.add(w.source(x.id));
            }
            case Move x -> {
                in.add(w.source(x.id)); get(w.zones,x.zone);
                w.batches.put(x.id,new Load(x.zone,get(w.batches,x.id).material));
                out.add(w.source(x.id));
            }
            case Divide x -> {
                var a=get(w.batches,x.id); in.add(w.source(x.id));
                w.put(x.portion,a.zone,a.material.split(x.fraction));
                out.add(w.source(x.id)); out.add(w.source(x.portion));
            }
            case Blend x -> {
                distinct(x.first,x.second);
                var a=get(w.batches,x.first); var b=get(w.batches,x.second);
                if(a.material.observe().massKg()==0 || b.material.observe().massKg()==0)
                    throw new IllegalArgumentException("Exhausted donor");
                var left=a.material.observe(); var right=b.material.observe();
                if((left.iceKg()>0 || right.iceKg()>0) &&
                        (left.kg(WATER)!=left.massKg() || right.kg(WATER)!=right.massKg()))
                    throw new IllegalArgumentException("No freezing curve for this blend");
                bulkBlend(left); bulkBlend(right);
                in.add(w.source(x.first)); in.add(w.source(x.second));
                var next=a.material.remove().combine(b.material.remove()).resume();
                bulkBlend(next.observe());
                // Reject flash evaporation here. No instantaneous outlet on this link.
                if(abs(next.observe().massKg()-in.get(0).observation().massKg()-in.get(1).observation().massKg())>1e-13)
                    throw new IllegalArgumentException("Blend requires a flash outlet");
                w.batches.remove(x.first); w.batches.remove(x.second);
                w.put(x.result,x.zone,next);
                out.add(w.source(x.result));
            }
            case Export x -> {
                var a=batch(x.id); in.add(w.source(x.id));
                book.dump(a.massKg(),energy(a));
                w.batches.remove(x.id);
            }
            case Bath x -> {
                w.reserve(x.id);
                var b=new Immersion(x.solid,x.law,x.liquid,x.coatCells);
                var d=new Drive(x.id,x.reservoirC,x.conductanceWK);
                w.baths.put(x.id,new Vessel(frequency(x.hz),d,b));
                var q=b.read(); book.arrive(q.inputKg(),q.inputJ());
            }
            case Drive d -> {
                var b=get(w.baths,d.bath);
                w.baths.put(d.bath,new Vessel(b.hz,d,b.contents));
            }
            case Pour x -> {
                var a=batch(x.id); var b=get(w.baths,x.bath).contents;
                // The outer transaction owns both inventories and the donor record.
                var value=Immersion.Liquid.from(a,x.acidKg,x.projection);
                in.add(w.source(x.id));
                b.add(value);
                w.batches.remove(x.id);
            }
            case Contact x -> {
                distinct(x.liquid,x.ice);
                var pair=PhaseExchange.start(batch(x.liquid),batch(x.ice),x.conductanceWK);
                in.add(w.source(x.liquid)); in.add(w.source(x.ice));
                w.reserve(x.result);
                w.pairs.put(x.result,pair);
                w.batches.remove(x.liquid); w.batches.remove(x.ice);
            }
            case Oven x -> {
                w.reserve(x.id);
                var o=KitchenOven.restore(x.checkpoint.bytes());
                frequency(o.design().hz());
                var t=new Totals(); cavity(o,t);
                book.arrive(t.kg,t.j); w.ovens.put(x.id,o);
            }
            case Target x -> {
                if(w.ovens.containsKey(x.appliance)) w.ovens.get(x.appliance).target(x.celsius);
                else get(w.plates,x.appliance).target(x.celsius);
            }
            case Door x -> get(w.ovens,x.oven).door(x.open);
            case Place x -> get(w.ovens,x.oven).place(x.tin,x.inside);
            case Shift x -> get(w.ovens,x.oven).transfer(x.from,x.to);
            case Plate x -> {
                w.reserve(x.id); frequency(x.hz);
                w.plates.put(x.id,new KitchenPlate(x));
                book.arrive(0,x.capacityJK*x.initialC);
            }
            case Mount x -> {
                w.reserve(x.load); get(w.plates,x.plate).mount(x,book);
            }
            case Turn x -> get(w.plates,x.plate).turn();
            case Unload x -> get(w.plates,x.plate).lift(x.rack);
            case Coating x -> {
                w.reserve(x.load); get(w.plates,x.plate).coat(x,book);
            }
            case Lift x -> get(w.plates,x.plate).liftCoating();
            case Deform x -> {
                var stock=new Totals();
                admit(x).occupied.count(stock);
                book.arrive(stock.kg,stock.j);
            }
            case Release x -> {
                var old=get(w.bodies,x.id);
                if(!(old.occupied instanceof Rings r)) throw new IllegalArgumentException("Release requires rings");
                var released=Probe.start(r.material,x.law);
                w.bodies.put(x.id,place(released,hz,new Isothermal()));
            }
            case Expose x -> {
                var old=get(w.bodies,x.id);
                w.bodies.put(x.id,place(old.occupied,old.hz,x.climate));
            }
        }
        account().verify();
        w.history.add(new Entry(event,in.toArray(Source[]::new),out.toArray(Source[]::new),
                book.inKg-mass,book.inJ-energyIn,book.outKg-lost,book.outJ-removed));
    }

    /** Add an immutable future command. The returned sequence number breaks ties. */
    public long schedule(long tick,Task operation) {
        if(tick<w.tick || tick>END || w.sequence==Long.MAX_VALUE ||
                w.history.size()+w.pending.size()>=8192) throw new IllegalArgumentException("Time or event limit");
        var e=new Event(tick,w.sequence,Objects.requireNonNull(operation));
        KitchenWire.encode(e); // check encodability before mutation
        w.pending.add(e);
        try { save(); }
        catch(RuntimeException failure) { w.pending.remove(e); throw failure; }
        return w.sequence++;
    }
    public void cancel(long order) {
        if(!w.pending.removeIf(e->e.order==order)) throw new IllegalArgumentException("No pending operation");
    }
    /** Advance transactionally, inclusive of commands at the requested tick. */
    public void advanceTo(long tick) { transact(tick); }
    /** Flush same-tick pending commands, then apply the supplied batch atomically. */
    public void apply(Task... operations) { transact(w.tick,operations); }
    private void transact(long tick,Task... append) {
        if(tick<w.tick || tick>END) throw new IllegalArgumentException("Invalid time");
        World before=w;
        w=new World(before);
        try {
            for(var op:append) schedule(w.tick,op);
            Totals last=null;
            while(true) {
                while(!w.pending.isEmpty() && w.pending.first().tick==w.tick) {
                    execute(w.pending.pollFirst()); last=null;
                }
                if(w.tick==tick) break;
                last=interval(last==null?totals():last);
            }
            if(w.history.size()!=before.history.size()) save(); // reject oversized committed states
        } catch(RuntimeException failure) {
            w=before;
            throw failure;
        }
    }

    private Image image() {
        return new Image(hz,w.tick,w.sequence,account(),w.allocated.toArray(String[]::new),
                w.zones.values().toArray(Zone[]::new),
                w.batches.keySet().stream().map(w::source).toArray(Source[]::new),
                w.baths.values().stream().map(b->new LiquidState(b.hz,b.drive,b.contents.frame())).toArray(LiquidState[]::new),
                w.ovens.entrySet().stream().map(e->new Oven(e.getKey(),new Packet(e.getValue().save()))).toArray(Oven[]::new),
                w.plates.entrySet().stream().map(e->e.getValue().frame(e.getKey())).toArray(KitchenPlate.Frame[]::new),
                w.pairs.entrySet().stream().map(e->new Pair(e.getKey(),e.getValue())).toArray(Pair[]::new),
                w.pending.toArray(Event[]::new),w.history.toArray(Entry[]::new));
    }
    private Deform[] loaded() {
        return w.bodies.entrySet().stream().map(e->{
            var b=e.getValue();
            return new Deform(e.getKey(),new Packet(b.occupied.save()),b.hz,b.climate);
        }).toArray(Deform[]::new);
    }
    public byte[] save() {
        var base=image();
        // A pending deformable operation must be versioned even before its first admission.
        if(w.bodies.isEmpty() && w.pending.stream().noneMatch(e->
                e.operation instanceof Deform || e.operation instanceof Expose || e.operation instanceof Release))
            return KitchenWire.encode(base);
        return KitchenWire.encode(new Extended(base,loaded()),GKI2);
    }
    /** Computational branch, with entirely independent inventory accounts. */
    public Kitchen branch() { return unpack(image(),loaded()); }
    /** Continue directly from active states. Does not execute past events. */
    public static Kitchen restore(byte[] checkpoint) {
        Kitchen restored;
        if(checkpoint.length>=4 && java.nio.ByteBuffer.wrap(checkpoint).getInt()==GKI2) {
            var ext=KitchenWire.decode(checkpoint,Extended.class,GKI2);
            restored=unpack(ext.kitchen,ext.bodies);
        } else restored=unpack(KitchenWire.decode(checkpoint,Image.class),new Deform[0]);
        if(!Arrays.equals(checkpoint,restored.save())) throw new IllegalArgumentException("Noncanonical kitchen");
        return restored;
    }
    private static Kitchen unpack(Image f,Deform[] bodies) {
        var k=new Kitchen(f.hz); var v=k.w;
        if(f.tick<0 || f.tick>END || f.sequence<0) throw new IllegalArgumentException("Invalid clock");
        v.tick=f.tick; v.sequence=f.sequence;
        var a=f.account;
        v.ledger.arrive(a.inputKg,a.inputJ);
        v.ledger.drive(a.electricJ,a.boundaryJ,a.conversionJ);
        v.ledger.dump(a.exportedKg,a.exportedJ);
        for(var z:f.zones) { v.reserve(z.id); v.zones.put(z.id,z); }
        for(var b:f.batches) v.put(b.id,b.zone,Mixture.restore(b.checkpoint.bytes()));
        for(var b:f.baths) {
            var name=b.drive.bath;
            v.reserve(name); v.baths.put(name,new Vessel(k.frequency(b.hz),b.drive,Immersion.resume(b.frame)));
        }
        for(var o:f.ovens) {
            var body=KitchenOven.restore(o.checkpoint.bytes());
            k.frequency(body.design().hz()); v.reserve(o.id); v.ovens.put(o.id,body);
        }
        for(var p:f.plates) {
            k.frequency(p.hz()); v.reserve(p.id());
            for(var s:p.strips()) v.reserve(s.id());
            for(var c:p.entry()) v.reserve(c.load());
            v.plates.put(p.id(),new KitchenPlate(p));
        }
        for(var p:f.pairs) { v.reserve(p.id); v.pairs.put(p.id,p.state); }
        for(var current:bodies) k.admit(current);
        var reserved=new TreeSet<>(List.of(f.allocated));
        if(!reserved.containsAll(v.allocated)) throw new IllegalArgumentException("Ownership index");
        v.allocated.addAll(reserved);
        var ids=new HashSet<Long>();
        Event previous=null;
        for(var x:f.history) {
            var e=x.event;
            if(e.order<0 || e.order>=f.sequence || e.tick<0 || e.tick>v.tick || !ids.add(e.order)
                    || (previous!=null && ORDER.compare(previous,e)>=0)) throw new IllegalArgumentException("History order");
            v.history.add(x); previous=e;
        }
        for(var e:f.pending) {
            if(e.order<0 || e.order>=f.sequence || !ids.add(e.order) || e.tick<v.tick || e.tick>END)
                throw new IllegalArgumentException("Agenda order");
            v.pending.add(e);
        }
        k.account().verify();
        if(!a.equals(k.account())) throw new IllegalArgumentException("Ledger mismatch");
        return k;
    }
}
