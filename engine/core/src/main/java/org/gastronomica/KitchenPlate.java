package org.gastronomica;

import java.util.*;
import static org.gastronomica.Kitchen.*;
import static org.gastronomica.Checks.range;

/**
 * One plate through empty, attached, separated and oil-coupled regimes.
 * Old strips continue exchanging with their rack after a new load starts.
 */
final class KitchenPlate {
    private PanPool pan; // When oil is live this is the frozen handoff reference only.
    private final int hz;
    private final double room;
    private final Map<String,StripAssembly> strips=new TreeMap<>();
    private Coating admission;
    private OilPan oil;
    private boolean resting;

    KitchenPlate(KitchenPlate p) {
        hz=p.hz; room=p.room; pan=p.pan;
        strips.putAll(p.strips); // strip steps and PanPool updates return new objects
        admission=p.admission; resting=p.resting; oil=p.oil==null?null:p.oil.copy();
    }
    KitchenPlate(Plate p) {
        room=range("room",p.roomC(),0,60);
        hz=(int)range("plate Hz",p.hz(),1,1000);
        pan=PanPool.empty(p.initialC()).finite(p.capacityJK(),p.powerW(),p.lossWK()).setpoint(p.targetC());
    }
    private String attached() {
        for(var e:strips.entrySet()) if(e.getValue().pool().isPresent()) return e.getKey();
        return null;
    }
    private void emptyContact() {
        if(attached()!=null || oil!=null) throw new IllegalArgumentException("Plate occupied or in dedicated oil assay");
    }
    private static StripAssembly.Environment control(StripAssembly body,double target,boolean turned) {
        var e=body.environment();
        return new StripAssembly.Environment(target,e.h(),e.air(),true,turned);
    }
    void target(double c) {
        if(oil!=null) throw new IllegalArgumentException("Oil assay has fixed settings");
        String id=attached();
        if(id==null) pan=pan.setpoint(c);
        else {
            var body=strips.get(id);
            replace(id,body.change(control(body,c,body.environment().turned())));
        }
    }
    private void replace(String id,StripAssembly body) {
        strips.put(id,body);
        pan=body.pool().orElseThrow();
    }
    void turn() {
        var id=attached();
        if(id==null) throw new IllegalArgumentException("Requires an attached strip");
        var body=strips.get(id);
        replace(id,body.change(control(body,pan.targetC(),!body.environment().turned())));
    }
    void lift(Boundary rack) {
        String id=attached();
        if(id==null) throw new IllegalArgumentException("Requires an attached strip");
        var detached=strips.get(id).detach(rack);
        strips.put(id,detached.specimen()); pan=detached.pan();
    }
    void liftCoating() {
        if(oil==null || resting) throw new IllegalArgumentException("No attached oil assay");
        oil.lift(); resting=true;
    }
    void mount(Mount m,Totals ledger) {
        emptyContact();
        var body=StripAssembly.restore(m.strip().bytes());
        if(body.seconds()!=0 || body.pool().isPresent()) throw new IllegalArgumentException("External unbound fresh strip required");
        for(var p:profiles(body)) ledger.arrive(p.massKg(),p.balance().storedJ());
        replace(m.load(),body.attach(pan));
    }
    private OilPan charge(Coating c) {
        return new OilPan(pan,Arrays.stream(c.columns()).map(p->PorousFood.restore(p.bytes())).toList(),
                c.model(),room,c.exposed(),c.rack());
    }
    void coat(Coating c,Totals ledger) {
        emptyContact();
        var next=charge(c);
        for(int i=0;i<c.columns().length;i++) {
            var p=next.region(i).host();
            ledger.arrive(p.massKg(),p.balance().storedJ());
        }
        admission=c; oil=next;
    }
    private static List<MoistureProfile> profiles(StripAssembly s) {
        var list=new ArrayList<MoistureProfile>();
        for(int i=0;i<s.size();i++) for(int j=0;j<s.lanes(i);j++) list.add(s.profile(i,j));
        return list;
    }
    void advance(int clockHz) {
        double dt=1.0/hz;
        String on=attached();
        // Keep the integer subcycle count. ceil(1/(1/49.0)) would take 50 steps.
        for(int i=0;i<hz/clockHz;i++) {
            if(on!=null) replace(on,strips.get(on).advance(dt,dt,room));
            else if(oil==null) pan=pan.advance(dt,room,false,false,List.of());
            else oil.advance(dt,resting);
            for(var e:strips.entrySet()) if(!e.getKey().equals(on))
                e.setValue(e.getValue().advance(dt,dt,room));
        }
    }

    void count(Totals t) {
        List<MoistureProfile> all=new ArrayList<>();
        for(var s:strips.values()) all.addAll(profiles(s));
        var f=PanBalance.of(pan,room,all); // inputJ is not used. Imports use actual plate temperature.
        t.store(f.storedKg(),f.storedJ());
        t.dump(f.exportedKg(),f.exportedJ());
        double conversion=0;
        for(var p:all) conversion+=p.balance().conversionJ();
        t.drive(pan.suppliedJ(),f.netHeatJ()-conversion-pan.suppliedJ(),conversion);
        if(oil!=null) {
            var q=oil.read();
            // The reference metal and receiver were transferred once.
            t.store(q.storedKg()-pan.massKg(),q.storageJ()-pan.enthalpyJ()-pan.capacityJPerK()*pan.panC());
            t.dump(q.outKg(),q.vaporJ()+q.gasJ());
            t.drive(q.electricityJ(),-q.roomJ(),q.conversionJ());
            if(!(Math.abs(q.lipidResidualKg())<1e-11 && Math.abs(q.residualJ())<1e-5
                    && Math.abs(q.residualKg())<1e-10)) throw new IllegalStateException("Oil ledger");
        }
    }
    PlateView view() {
        double kg=0,water=0,j=0;
        for(var s:strips.values()) for(var p:profiles(s)) {
            kg+=p.massKg(); water+=p.waterKg(); j+=p.balance().storedJ();
        }
        var q=oil==null?null:oil.read();
        return new PlateView(q==null?pan.seconds():q.seconds(),q==null?pan.panC():q.plateC(),
                q==null?pan.lipidKg():q.panKg(),q==null?pan.waterKg():0,q==null?pan.enthalpyJ():q.panKg()*Component.FAT.cp()*q.oilC(),kg,water,j,
                Optional.ofNullable(attached()),Optional.ofNullable(admission).map(Coating::load),resting,
                Optional.ofNullable(q));
    }
    OilPan.Region region(int i) {
        if(oil==null) throw new IllegalStateException("No coated load");
        return oil.region(i);
    }
    StripAssembly strip(String id) { return Objects.requireNonNull(strips.get(id)); }

    record Body(String id,byte[] state) {}
    record Frame(String id,int hz,double room,byte[] pan,Body[] strips,Coating[] entry,OilPan.Frame[] oil) {}
    Frame frame(String id) {
        var food=strips.entrySet().stream().map(e->new Body(e.getKey(),e.getValue().save())).toArray(Body[]::new);
        // An attached strip already serialises its pan.
        return new Frame(id,hz,room,attached()==null?pan.save():new byte[0],food,
                oil==null?new Coating[0]:new Coating[]{admission},
                oil==null?new OilPan.Frame[0]:new OilPan.Frame[]{oil.frame()});
    }
    KitchenPlate(Frame f) {
        room=range("room",f.room,0,60); hz=(int)range("plate Hz",f.hz,1,1000);
        pan=f.pan.length==0?null:PanPool.restore(f.pan);
        for(var entry:f.strips) {
            var body=StripAssembly.restore(entry.state);
            if(strips.put(entry.id,body)!=null) throw new IllegalArgumentException("Duplicate strip");
            if(body.pool().isPresent()) {
                if(pan!=null) throw new IllegalArgumentException("Duplicate plate");
                pan=body.pool().orElseThrow();
            }
        }
        if(pan==null || f.oil.length>1 || f.entry.length!=f.oil.length)
            throw new IllegalArgumentException("Invalid plate ownership");
        if(f.oil.length>0) {
            emptyContact(); admission=f.entry[0]; oil=charge(admission);
            oil.restoreFrame(f.oil[0]); resting=f.oil[0].resting();
        }
    }
}
