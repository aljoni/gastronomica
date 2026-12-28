package org.gastronomica;

import java.io.*;
import java.util.*;
import java.util.zip.CRC32;

import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;

/**
 * Interactive, single-owner moving bed. Distances in metres, time in seconds,
 * temperatures in Celsius and masses in kg. Motion is kinematic. See studio/Bed.md.
 */
public final class PanSheet {
    public static final double RADIUS = .106;
    public static final int PARCELS = 37, LAYERS = 4, HEAT_HZ = 10, TOOL_HZ = 100, LIMIT = 900;
    private static final int MAGIC = 0x47505331; // GPS1
    private static final int SNAPSHOT = 0x47505332; // GPS2
    private static final double FOOTPRINT = .017;

    /** Leading-edge centre. Constant heading, 0.9 s sweep then 0.1 s clearance. */
    public record Stroke(double x0, double z0, double x1, double z1) {
        public Stroke {
            Checks.range("start radius m", hypot(x0,z0), 0, .100000000001);
            Checks.range("finish radius m", hypot(x1,z1), 0, .100000000001);
            Checks.range("sweep length m", hypot(x1-x0,z1-z0), .005-1e-12, .200000000002);
        }
    }
    /** Moisture, protein, fat and starch are mass fractions. Brown is a product-based index. */
    public record Cell(double thickness, double massKg, double temperatureC, double moisture,
                       double coagulated, double gelatinized, double brown, double protein, double fat, double starch) {}
    /** Cells are in bottom-to-top order. Pitch is flat-to-flat hex width. */
    public record Parcel(int id, double x, double z, double gap, double pitch, double depth,
                         double angle, int group, boolean flipped, List<Cell> cells,
                         long attachedMask, long rupturedMask, double thermalGel) {
        /** Direct blade-network history, distinct from connected-component membership.
         * Bits are parcel ids in this fixed 37-element projection. */
        public boolean attachedTo(int id) { return (attachedMask & bit(id)) != 0; }
        public boolean tornFrom(int id) { return (rupturedMask & bit(id)) != 0; }
        private static long bit(int id) {
            if(id<0 || id>=PARCELS)throw new IndexOutOfBoundsException(id);
            return 1L<<id;
        }
        public Parcel(int id,double x,double z,double gap,double pitch,double depth,double angle,
                      int group,boolean flipped,List<Cell> cells) {
            this(id,x,z,gap,pitch,depth,angle,group,flipped,cells,0,0,0);
        }
        public Parcel { cells = List.copyOf(cells); }
    }
    public record Reading(int seconds, List<Parcel> parcels, double massKg, double temperatureC,
                          double moisture, double coagulated, double gelatinized, double contactM2,
                          double travelM, int turns, int formed, int broken, int groups,
                          double meanContactM2, double maxGapM, int bladeEngaged) {
        public Reading { parcels = List.copyOf(parcels); }
    }
    private record Interval(double panC, boolean onBoard, Stroke stroke) {}
    private final byte[] source;
    private final List<Interval> history;
    private int seconds;
    private boolean currentOnly;
    private static final int LAYERED = 0x47505333;
    private byte[] mediumSource;

    /** Admit two separately owned packets. The film has its own thermal ledger.
     * No interphase mass transfer, blending, breakdown or resolved film velocity. */
    public static PanSheet overLiquid(byte[] matrix,byte[] charge) {
        var source=charge.clone();
        var f=Mixture.restore(source).observe();
        double kg=f.massKg();
        if (kg<.005-1e-12 || kg>.025+1e-12 || f.kg(FAT)!=kg || f.liquidFatKg()!=kg ||
                f.temperatureC()<0 || f.temperatureC()>100)
            throw new IllegalArgumentException("Pan needs 5–25 g pure liquid fat at 0–100 °C. Separate melting is unsupported.");
        var sheet=spread(matrix);
        var c=new CookingMedium.Charge(kg,f.temperatureC(),kg,0,0,0,f.heatCapacityJPerK(),
                kg/f.volumeM3(),f.ph(),-20,-10,0,.040,.0005,250);
        sheet.mediumSource=source;
        sheet.bed.pool=sheet.bed.pool.add(CookingMedium.start(c));
        sheet.account().verify();
        return sheet;
    }

    /** Null for a dry plate. observe() and read() describe the matrix alone. */
    public CookingMedium medium() { return bed.pool.medium(); }
    private final Observation.Ledger previous;
    private MovingBed bed;
    private double meanContactM2, maxGapM;
    private int bladeEngaged;

    private PanSheet(byte[] source, List<Interval> history, MovingBed bed) {
        this.source = source;
        this.history = history;
        this.bed = bed;
        previous = Mixture.restore(source).observe().ledger();
        meanContactM2 = bed.contact;
    }
    private static MovingBed.Law law(boolean board) {
        return new MovingBed.Law(RADIUS,.20,false,true,0,board ? 25 : 310,20,1.0/TOOL_HZ);
    }

    /** Project a homogeneous mixture at its specific volume. The host retires its source owner. */
    public static PanSheet spread(byte[] mixtureCheckpoint) {
        byte[] original = mixtureCheckpoint.clone();
        Mixture m = Mixture.restore(original);
        Observation a = m.observe();
        Checks.range("wet matrix mass g", a.massKg()*1000, 40-1e-9, 150+1e-9);
        Checks.range("material temperature", a.temperatureC(), 0, 100);
        if (a.iceKg()!=0 || a.activeYeastKg()!=0 || a.kg(CO2)!=0 ||
                a.moisture()<.20 || (a.kg(PROTEIN)+a.kg(STARCH))/a.massKg()<.01)
            throw new IllegalArgumentException("Spread requires ≥20% water and ≥1% protein + starch, without ice, yeast or gas");
        if (m.parameters().maxStepSeconds()<1.0/HEAT_HZ)
            throw new IllegalArgumentException("Source requires a shorter step");
        double area = FOOTPRINT/PARCELS, pitch = sqrt(2*area/sqrt(3));
        Geometry g = Geometry.slab(a.volumeM3()/FOOTPRINT, area, LAYERS);
        var parcels = new MovingBed.Parcel[PARCELS];
        int id = 0;
        for (int j=-3; j<=3; j++) for (int i=-3; i<=3; i++) {
            if (i*i+i*j+j*j>9) continue;
            Mixture part = id==PARCELS-1 ? m : m.split(1.0/(PARCELS-id));
            var food = PorousFood.uniform(part,g,Transport.defaults(),MoistureMaterial.defaults())
                                 .deform(Deformation.isotropic(.5));
            parcels[id] = new MovingBed.Parcel(id,(i+j*.5)*pitch,sqrt(3)*j*.5*pitch,food);
            id++;
        }
        var result = new PanSheet(original,new ArrayList<>(),new MovingBed(parcels,law(false),20));
        result.account().verify();
        return result;
    }
    public PanSheet branch() {
        return copy(currentOnly);
    }

    /** Branch with identical physical state, omitting the interval replay tape from now on. */
    public PanSheet currentOnly() {
        if (mediumSource!=null) throw new IllegalStateException("Use currentWithReservoir for a separate film.");
        return copy(true);
    }

    /** Explicit bounded snapshot including a separate liquid reservoir, if present. */
    public PanSheet currentWithReservoir() { return copy(true); }
    private static final int WET_SNAPSHOT=0x47505334; // GPS4

    private PanSheet copy(boolean compact) {
        var other = new PanSheet(source,compact ? List.of() : new ArrayList<>(history),new MovingBed(bed,bed.law));
        other.mediumSource=mediumSource;
        other.seconds = seconds;
        other.currentOnly = compact;
        other.meanContactM2 = meanContactM2;
        other.maxGapM = maxGapM;
        other.bladeEngaged = bladeEngaged;
        return other;
    }

    private static MovingBed.Blade pose(Stroke s, int step) {
        if (s==null) return new MovingBed.Blade(0,0,1,0,.14,.064,.038);
        double dx = s.x1-s.x0, dz = s.z1-s.z0, length = hypot(dx,dz), u = min(1,step/90.);
        return new MovingBed.Blade(s.x0+u*dx,s.z0+u*dz,dx/length,dz/length,
                                   step<=90 ? 0 : .014*(step-90),.064,.038);
    }
    /** Advance exactly one second or leave this sheet unchanged. Null tool means undisturbed. */
    public void advance(double panC, boolean onBoard, Stroke stroke) {
        if (!currentOnly && history.size()>=LIMIT) throw new IllegalStateException("Full spatial recording reached 900 seconds");
        if (seconds==Integer.MAX_VALUE) throw new IllegalStateException("Spatial clock exhausted");
        if (onBoard && mediumSource!=null)
            throw new IllegalArgumentException("Cannot transport a film with the sheet");
        if (onBoard && stroke!=null) throw new IllegalArgumentException("Scrape only on the pan");
        Checks.range("pan °C", panC, 0, onBoard ? 350 : 220);
        var trial = new MovingBed(bed,law(onBoard));
        trial.pool = trial.pool.setpoint(onBoard ? 20 : panC);
        var last = pose(stroke,0);
        double contact = 0, peak = 0;
        var engaged = new BitSet(PARCELS);
        for (int i=1; i<=TOOL_HZ; i++) {
            var next = pose(stroke,i);
            trial.move(last,next,1.0/TOOL_HZ);
            last = next;
            if (stroke!=null) for (var p : trial.p) {
                if (p.carried) engaged.set(p.id);
                peak = max(peak,p.gap);
            }
            if (i%(TOOL_HZ/HEAT_HZ)==0) {
                trial.heat(1.0/HEAT_HZ);
                contact += trial.contact;
            }
        }
        for (var p : trial.p) {
            p.food.validate();
            if (p.carried || p.gap!=0) throw new IllegalStateException("Incomplete tool release");
        }
        account(trial).verify();
        if (!currentOnly) history.add(new Interval(panC,onBoard,stroke));
        seconds++;
        bed = trial;
        meanContactM2 = contact/HEAT_HZ;
        maxGapM = peak;
        bladeEngaged = engaged.cardinality();
    }

    /** Sensible heat and transport ledger since projection. No mechanical work model. */
    public Kitchen.Account account() { return account(bed); }
    private static Kitchen.Account account(MovingBed b) {
        double m0=0,h0=0,m=0,h=0,heat=0,conversion=0,lost=0,out=0;
        if (b.pool.massKg()!=0 || b.pool.dripKg()!=0)
            throw new IllegalStateException("A separate receiver inventory is unsupported");
        for (var p : b.p) {
            var a = p.food.totals;
            m0 += a.initialKg;
            h0 += a.initialJ;
            m += p.mass;
            for (Batch c : p.food.cells) h += c.temperatureC*c.heatCapacity();
            heat += a.lowHeat+a.highHeat+a.edge;
            conversion += a.conversion;
            lost += a.evaporated-a.condensed+a.drip+a.gasKg;
            out += a.vaporJ+a.dripJ+a.gasJ;
        }
        var f=b.pool.medium();
        if (f!=null) {
            if(f.waterKg()!=0 || f.dripKg()!=0 || f.evaporatedKg()!=0)
                throw new IllegalStateException("Unexpected film exchange");
            m0+=f.initialKg();
            h0+=f.charge().dryCapacityJPerK()*f.initialTemperatureC();
            m+=f.massKg();
            h+=f.enthalpyJ();
            // The food ledger already includes the heat it took from the film.
            heat+=f.panJ()+f.airJ()-f.toFoodJ();
        }
        return new Kitchen.Account(m0,h0,m,h,0,heat,conversion,lost,out);
    }

    /** Homogeneous summary of the still-separate cells. Extensive species and
     * enthalpy are summed. Intensive structure and activity are diagnostics. */
    public Observation observe() {
        Batch sum = new Batch();
        double heat=0, volume=0, liquid=0, surface=0, area=0;
        for (var p : bed.p) {
            volume += p.food.grid.volumeM3();
            area += p.area();
            surface += p.area()*p.layer(LAYERS-1).temperatureC;
            for (Batch b : p.food.cells) {
                heat += b.heatCapacity()*b.temperatureC;
                liquid += b.liquidFatKg();
                // Combine at a cold reference to avoid a second pure-water
                // boiling calculation in a hot, partly dehydrated column.
                var part = b.copy();
                part.temperatureC = part.surfaceC = 0;
                sum.combine(part,false);
            }
        }
        sum.temperatureC = heat/sum.heatCapacity();
        // Cancel the paired per-cell migration receipts and outlets. Model
        // permeability and fat drainage are zero for this projection.
        sum.inputKg -= sum.drainedKg - previous.drainedKg();
        sum.drainedKg = previous.drainedKg();
        var a = sum.observe(List.of());
        return new Observation(a.seconds(),a.massKg(),a.compositionKg(),a.temperatureC(),surface/area,
                a.iceKg(),liquid,volume,a.heatCapacityJPerK(),a.particleSizeM(),a.ph(),a.waterActivity(),
                a.activeYeastKg(),a.texture(),a.sensory(),a.traits(),a.ledger(),a.modelMemory());
    }
    public Reading read() {
        var a = observe();
        double travel = 0;
        int turns = 0, groups = 0;
        var parcels = new ArrayList<Parcel>(PARCELS);
        for (var p : bed.p) {
            var cells = new ArrayList<Cell>(LAYERS);
            for (int i=0; i<LAYERS; i++) {
                var b = p.layer(i);
                double m = b.massKg();
                cells.add(new Cell(p.food.grid.widthM(p.index(i)),m,b.temperatureC,b.kg(WATER)/m,
                    b.coagulated,b.gelatinized,-expm1(-(250*b.kg(MAILLARD)+35*b.kg(CARAMEL))/m),
                    b.kg(PROTEIN)/m,b.kg(FAT)/m,b.kg(STARCH)/m));
            }
            long intact=0, torn=0;
            for (int i=0;i<bed.p.length;i++) {
                byte state=bed.bond[min(p.id,i)][max(p.id,i)];
                if(state==1) intact |= 1L<<i;
                if(state==2) torn |= 1L<<i;
            }
            parcels.add(new Parcel(p.id,p.x,p.z,p.gap,p.pitch,p.depth(),p.angle,bed.parent[p.id],p.flipped,cells,intact,torn,p.gel));
            travel += p.mass*p.travel;
            turns += p.turns;
            if (bed.parent[p.id]==p.id) groups++;
        }
        return new Reading(seconds,parcels,a.massKg(),a.temperatureC(),a.moisture(),
            a.texture().coagulated(),a.texture().gelatinized(),bed.contact,travel/a.massKg(),
            turns,bed.formed,bed.broken,groups,meanContactM2,maxGapM,bladeEngaged);
    }

    /** GPS1 includes the entire input history. GPS2 retains current physical state
     * and admission source, without replay verification from admission. */
    public byte[] save() {
        try {
            var data = new ByteArrayOutputStream();
            var ar = new DataOutputStream(data);
            ar.writeInt(currentOnly ? (mediumSource==null?SNAPSHOT:WET_SNAPSHOT) : mediumSource==null ? MAGIC : LAYERED);
            if(mediumSource!=null) {
                ar.writeInt(mediumSource.length);
                ar.write(mediumSource);
            }
            ar.writeInt(source.length);
            ar.write(source);
            ar.writeInt(seconds);
            for (Interval i : history) {
                ar.writeDouble(i.panC);
                ar.writeBoolean(i.onBoard);
                ar.writeBoolean(i.stroke!=null);
                if (i.stroke!=null) {
                    ar.writeDouble(i.stroke.x0); ar.writeDouble(i.stroke.z0);
                    ar.writeDouble(i.stroke.x1); ar.writeDouble(i.stroke.z1);
                }
            }
            ar.writeDouble(meanContactM2); ar.writeDouble(maxGapM); ar.writeInt(bladeEngaged);
            byte[] pool = bed.pool.save();
            if (currentOnly) {
                ar.writeBoolean(bed.law.equals(law(true)));
                ar.writeInt(pool.length);
            }
            ar.write(pool);
            ar.writeInt(bed.formed); ar.writeInt(bed.broken);
            ar.writeDouble(bed.contact); ar.writeDouble(bed.exposed);
            ar.writeDouble(bed.exchangedJ); ar.writeDouble(bed.maxCourant);
            for (var p : bed.p) {
                ar.write(bed.bond[p.id]);
                for (double v : new double[]{p.x,p.z,p.gap,p.angle,p.travel,p.speed,p.ride,p.slip})
                    ar.writeDouble(v);
                ar.writeInt(p.turns); ar.writeBoolean(p.flipped); ar.writeBoolean(p.carried);
                byte[] cells = p.food.save();
                ar.writeInt(cells.length);
                ar.write(cells);
            }
            var crc = new CRC32();
            crc.update(data.toByteArray());
            ar.writeInt((int)crc.getValue());
            return data.toByteArray();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    private static byte[] block(DataInputStream in,int limit) throws IOException {
        int n=in.readInt();
        if(n<=0 || n>limit || n>in.available()) throw new IOException("Invalid snapshot section");
        return in.readNBytes(n);
    }

    // Bound lengths before allocation. The old projection provides reference constants
    // and original positions only. No active material is reconstructed from food names.
    private void readEndpoint(DataInputStream in,int age) throws IOException {
        currentOnly=true;
        seconds=age;
        meanContactM2=Checks.range("interval contact",in.readDouble(),0,.04);
        maxGapM=Checks.range("peak lift",in.readDouble(),0,.01);
        bladeEngaged=(int)Checks.range("touched count",in.readInt(),0,PARCELS);
        var original=bed.pool.medium();
        boolean board=in.readBoolean();
        bed=new MovingBed(bed,law(board));
        bed.pool=PanPool.restore(block(in,2048));
        var film=bed.pool.medium();
        if ((original==null)!=(film==null) || film!=null && (board || !original.charge().equals(film.charge())
                || abs(film.seconds()-bed.pool.seconds())>1e-7 || film.massKg()!=original.massKg()))
            throw new IllegalArgumentException("Unmatched film input, clock or support");
        if (bed.pool.capacityJPerK()!=0 ||
                abs(bed.pool.seconds()-seconds)>1e-8+seconds*2e-10)
            throw new IllegalArgumentException("Unexpected reservoir or clock");
        bed.formed=in.readInt(); bed.broken=in.readInt();
        bed.contact=Checks.range("bed contact",in.readDouble(),0,.04);
        bed.exposed=Checks.range("exposure",in.readDouble(),0,1);
        bed.exchangedJ=Checks.range("exchanged energy",in.readDouble(),0,1e24);
        bed.maxCourant=Checks.range("Courant",in.readDouble(),0,nextDown(.45));
        int formed=0,broken=0;
        for (int i=0;i<PARCELS;i++) {
            in.readFully(bed.bond[i]);
            for (int j=0;j<PARCELS;j++) {
                byte b=bed.bond[i][j];
                if (b<0 || b>2 || (j<=i && b!=0)) throw new IllegalArgumentException("Invalid support graph");
                if (b>0) formed++;
                if (b==2) broken++;
            }
            var origin=bed.p[i];
            double x=in.readDouble(), z=in.readDouble(), gap=in.readDouble();
            Checks.range("radial position",hypot(x,z),0,RADIUS);
            double angle=Checks.range("orientation",in.readDouble(),-1e12,1e12);
            double travel=Checks.range("travel",in.readDouble(),0,1e12);
            double speed=in.readDouble(), ride=Checks.range("ride",in.readDouble(),0,age+1.);
            double slip=in.readDouble();
            int turns=in.readInt();
            boolean flipped=in.readBoolean(),carried=in.readBoolean();
            if (gap!=0 || carried || slip!=0 || speed!=travel || turns<0 ||
                    turns>age*100L || flipped!=(turns%2!=0))
                throw new IllegalArgumentException("Incomplete or invalid blade state");
            var food=PorousFood.restore(block(in,400000));
            var f=origin.food;
            if (!food.referenceGrid.equals(f.referenceGrid) || !food.transport.equals(f.transport)
                    || !food.deformation.equals(f.deformation) || !food.materials.equals(f.materials)
                    || !food.parameters.equals(f.parameters) || !Arrays.equals(food.initialWater,f.initialWater)
                    || food.totals.initialKg!=f.totals.initialKg || food.totals.initialJ!=f.totals.initialJ
                    || food.totals.seconds!=bed.pool.seconds() || food.aerated() || !food.completeDose)
                throw new IllegalArgumentException("Column incompatible with projection");
            var p=new MovingBed.Parcel(i,origin.x0,origin.z0,food);
            p.x=x; p.z=z; p.gap=gap; p.angle=angle; p.travel=travel; p.speed=speed;
            p.ride=ride; p.slip=slip; p.turns=turns; p.flipped=flipped;
            bed.p[i]=p;
        }
        if (bed.formed!=formed || bed.broken!=broken)
            throw new IllegalArgumentException("Inconsistent junction counts");
        bed.nearby();
        bed.groups();
        account().verify();
    }

    public static PanSheet restore(byte[] data) { return restore(data,false); }

    /** Only bounded current-state input accepted. Never replays an interval sequence. */
    public static PanSheet restoreCurrent(byte[] data) { return restore(data,true); }

    private static PanSheet restore(byte[] data,boolean requireCurrent) {
        if (data.length<16 || data.length>1_000_000) throw new IllegalArgumentException("Bad sheet length");
        var crc = new CRC32();
        crc.update(data,0,data.length-4);
        if ((int)crc.getValue()!=java.nio.ByteBuffer.wrap(data).getInt(data.length-4))
            throw new IllegalArgumentException("Bad sheet checksum");
        try {
            var in = new DataInputStream(new ByteArrayInputStream(data));
            int version=in.readInt();
            if (version!=SNAPSHOT && version!=WET_SNAPSHOT && (requireCurrent || (version!=MAGIC && version!=LAYERED)))
                throw new IllegalArgumentException("Bad sheet version");
            byte[] film=version==LAYERED || version==WET_SNAPSHOT ? block(in,100000) : null;
            int length = in.readInt();
            if (length<0 || length>data.length-12) throw new IllegalArgumentException("Bad sheet input");
            byte[] matrix=in.readNBytes(length);
            var result = film==null ? spread(matrix) : overLiquid(matrix,film);
            int n = in.readInt();
            if (version==SNAPSHOT || version==WET_SNAPSHOT) {
                if (n<0) throw new IllegalArgumentException("Negative sheet time");
                result.readEndpoint(in,n);
                if (!Arrays.equals(data,result.save())) throw new IllegalArgumentException("Noncanonical sheet snapshot");
                return result;
            }
            if (n<0 || n>LIMIT) throw new IllegalArgumentException("Bad sheet time");
            for (int i=0; i<n; i++) {
                double c = in.readDouble();
                boolean board = in.readBoolean();
                Stroke s = !in.readBoolean() ? null :
                    new Stroke(in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble());
                result.advance(c,board,s);
            }
            if (!Arrays.equals(data,result.save())) throw new IllegalArgumentException("Sheet replay mismatch");
            return result;
        } catch (IOException e) { throw new IllegalArgumentException("Truncated sheet",e); }
    }
}
