import java.io.DataInputStream;
import java.io.IOException;
import java.util.*;
import org.gastronomica.*;

/** Lab assembly presets. The scientific step and material histories live in Core. */
record StripTrial(String mode, StripAssembly body) {
    static final int COUNT = 11;
    static final Set<String> MODES = Set.of("oneway","dry","coupled","finite");

    static StripAssembly.Environment control(Experiment.Exposure e) {
        return new StripAssembly.Environment(e.panC(),e.h(),e.face(!e.turned()),e.onPan(),e.turned());
    }

    static Experiment start(Experiment.Sample s, Experiment.Exposure e, String mode, int n) {
        return start(s,e,mode,n,0,.20);
    }

    // Analytic bin averages keep the reference lean area exactly 55% at any axial resolution.
    static double lean(int i,int n,double contrast) {
        double a=2*StrictMath.PI*i/n, b=2*StrictMath.PI*(i+1)/n;
        return .55 + contrast*((StrictMath.sin(2*b)-StrictMath.sin(2*a))/2
                + .5*(StrictMath.cos(a)-StrictMath.cos(b)))/(b-a);
    }

    static Experiment start(Experiment.Sample s, Experiment.Exposure e, String mode, int n,
                            double angle, double contrast) {
        if (!MODES.contains(mode) || !s.moving() || s.rim() || s.food().equals("egg"))
            throw new IllegalArgumentException("Use a single moving tissue assembly");
        boolean pair = s.food().equals("bacon");
        List<List<StripAssembly.Lane>> rows = new ArrayList<>();
        var fibre=StripMechanics.Material.fibrous(angle);
        var matrix=StripMechanics.Material.soft();
        for (int i=0; i<n; i++) {
            if (pair) {
                double f=lean(i,n,contrast);
                var a=s.slab("Lean",Experiment.LEAN,s.thicknessMm(),.009*f/n,MoistureMaterial.muscle());
                var b=s.slab("Fat",Experiment.FAT_TISSUE,s.thicknessMm(),.009*(1-f)/n,MoistureMaterial.defaults());
                rows.add(List.of(new StripAssembly.Lane(a.copy(),fibre,PanPool.DEFAULT_DRAIN_RATE),
                        new StripAssembly.Lane(b.copy(),matrix,PanPool.DEFAULT_DRAIN_RATE)));
            } else rows.add(List.of(new StripAssembly.Lane(s.steak("Beef",1./n).copy(),fibre,PanPool.DEFAULT_DRAIN_RATE)));
        }
        var bath=switch(mode) {
            case "finite" -> PanPool.empty(e.panC()).finite(700,500,2.5);
            case "coupled" -> PanPool.empty(e.panC());
            default -> null;
        };
        var state=StripAssembly.start(1,pair?.152:.130,9.80665,!mode.equals("oneway"),rows,bath,control(e));
        return new StripTrial(mode,state).publish(s,e,null,null,false);
    }

    static Experiment insert(Experiment.Sample s, Experiment.Exposure e, PanPool pan) {
        var specimen = start(s,e,"dry",COUNT).strip().body();
        return new StripTrial("finite",specimen.attach(pan)).publish(s,e,null,null,true);
    }

    private Experiment publish(Experiment.Sample s, Experiment.Exposure e, StripAssembly before,
                               double[] rates, boolean independent) {
        var cols = new ArrayList<Experiment.Column>();
        double vapor=0,drip=0;
        for (int j=0; j<body.size(); j++) for (int k=0; k<body.lanes(j); k++) {
            int p=cols.size()*2;
            var old=before==null ? null : before.profile(j,k).balance();
            var col = new Experiment.Column(body.lanes(j)==1 ? "Beef" : k==0 ? "Lean":"Fat",
                    body.copyColumn(j,k),old,rates==null?0:rates[p],rates==null?0:rates[p+1]);
            cols.add(col);
            vapor += col.vaporRate; drip += col.dripRate;
        }
        return new Experiment(s,e,cols,vapor,drip,body.pool().map(PanPool::medium).orElse(null),this,
                independent ? body.pool().orElseThrow() : null);
    }

    Experiment step(Experiment x,int ticks,double substep) {
        double room = x.independent() ? x.exposure().ambientC() : body.environment().air().airC();
        var prior=ticks==1 ? body : body.advance(ticks-1,substep,room);
        return new StripTrial(mode,prior.advance(1,substep,room))
                .publish(x.sample(),x.exposure(),prior,null,x.independent());
    }

    Experiment change(Experiment x, Experiment.Exposure next) {
        var changed = body.change(control(next));
        return new Experiment(x.sample(),next,x.columns(),x.evaporationGPS(),x.dripGPS(),x.medium(),
                new StripTrial(mode,changed),x.independent() ? changed.pool().orElseThrow() : null);
    }

    Experiment add(Experiment x, CookingMedium charge) {
        if (body.pool().isEmpty()) throw new IllegalArgumentException("Select a pool mode before adding butter");
        var changed = body.add(charge);
        return new Experiment(x.sample(),x.exposure(),x.columns(),x.evaporationGPS(),x.dripGPS(),charge,
                new StripTrial(mode,changed),x.independent() ? changed.pool().orElseThrow() : null);
    }

    static Experiment read(Experiment.Sample sample,Experiment.Exposure e,DataInputStream in,
                           double vapor,double drip,boolean independent) throws IOException {
        String mode=in.readUTF();
        if (independent && !mode.equals("finite")) throw new IllegalArgumentException("Expected an independent plate");
        int bytes=in.readInt();
        if (bytes<16 || bytes>in.available()) throw new IllegalArgumentException("Invalid strip size");
        var body=StripAssembly.restore(in.readNBytes(bytes));
        var expected=start(sample,e,mode,COUNT).strip().body();
        if (body.piece()!=expected.piece() || body.referenceM()!=expected.referenceM()
                || body.size()!=COUNT || !body.environment().equals(control(e))
                || body.feedback()!=expected.feedback() || body.seconds()!=Math.rint(body.seconds())
                || body.pool().isPresent()!=expected.pool().isPresent()
                || (!independent && body.pool().isPresent() && body.pool().get().seconds()!=body.seconds())
                || body.pool().map(PanPool::capacityJPerK).orElse(0.)!=expected.pool().map(PanPool::capacityJPerK).orElse(0.).doubleValue())
            throw new IllegalArgumentException("Inconsistent strip header");
        var rates=new double[COUNT*expected.lanes(0)*2];
        int p=0;
        for (int j=0;j<COUNT;j++) {
            if (body.lanes(j)!=expected.lanes(j)) throw new IllegalArgumentException("Unexpected lane count");
            for (int k=0;k<body.lanes(j);k++) {
                var a=body.copyColumn(j,k); var b=expected.copyColumn(j,k);
                if (!a.referenceGeometry().equals(b.referenceGeometry()) || !a.deformation().equals(b.deformation())
                        || !a.transport().equals(b.transport()) || !a.parameters().equals(b.parameters())
                        || !body.material(j,k).equals(expected.material(j,k)) || body.drainRatePerS(j,k)!=expected.drainRatePerS(j,k)
                        || a.observe().balance().initialKg()!=b.observe().balance().initialKg()
                        || a.observe().balance().initialJ()!=b.observe().balance().initialJ())
                    throw new IllegalArgumentException("Unexpected strip projection");
                rates[p++]=in.readDouble(); rates[p++]=in.readDouble();
            }
        }
        var x=new StripTrial(mode,body).publish(sample,e,null,rates,independent);
        if (in.available()!=0 || x.evaporationGPS()!=vapor || x.dripGPS()!=drip)
            throw new IllegalArgumentException("Invalid strip history");
        return x;
    }
}
