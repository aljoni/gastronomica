package org.gastronomica;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.zip.CRC32;

import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.range;

/**
 * A single bonded strip with equal reference-length stations and one or more
 * side-by-side through-thickness columns per station. Reference order and
 * material face A persist across turns. Each returned state owns its solver
 * buffers privately. See docs/strip.md for the explicit contact split.
 */
public final class StripAssembly {
    /** Input borrowed only at construction. Drain rate is inverse seconds. */
    public record Lane(PorousFood food, StripMechanics.Material material, double drainRatePerS) {
        public Lane {
            Objects.requireNonNull(food);
            Objects.requireNonNull(material);
            range("drain rate", drainRatePerS, 0, 1);
            if (food.geometry().kind() != Geometry.Kind.SLAB) throw new IllegalArgumentException("Expected slab");
        }
        private Lane copy() { return new Lane(food.copy(), material, drainRatePerS); }
    }

    /** Plate setpoint, contact coefficient, air boundary, support state and contact orientation. */
    public record Environment(double targetC, double h, Boundary air, boolean onPan, boolean turned) {
        public Environment {
            range("plate °C", targetC, 0, 280);
            range("contact coefficient", h, 0, 10000);
            Objects.requireNonNull(air);
            range("air °C", air.airC(), 0, 100);
        }
    }

    /** Station signal over the last accepted substep. Flux is signed into the food. */
    public record Transfer(double fluxWm2, double conductance, double wet, double areaM2) {}

    private final int piece;
    private final double referenceM, gravity, area;
    private final boolean feedback;
    private final List<List<Lane>> rows;
    private final PanPool pool;
    private final Environment env;
    private final StripMechanics.Shape shape;
    private final List<Transfer> last;

    private StripAssembly(int id, double length, double g, boolean coupled, List<List<Lane>> columns,
                          PanPool bath, Environment e, List<Transfer> flux) {
        if (id < 0 || columns.isEmpty() || columns.size() > 64)
            throw new IllegalArgumentException("Nonnegative piece ID and 1–64 stations required");
        piece = id;
        referenceM = range("length m", length, .001, 2);
        gravity = range("normal gravity", g, 0, 100);
        feedback = coupled;
        rows = columns;
        env = Objects.requireNonNull(e);
        pool = bath;
        if (pool != null && !feedback) throw new IllegalArgumentException("Pool requires coupled contact");
        var sections = new ArrayList<StripMechanics.Section>();
        double sum = 0, t = -1;
        for (var row : rows) {
            if (row.isEmpty() || row.size() > 8) throw new IllegalArgumentException("1–8 lanes per station");
            for (var lane : row) {
                double clock = lane.food.totals.seconds;
                if (t < 0) t = clock;
                if (clock != t) throw new IllegalArgumentException("Column clocks differ");
                sum += lane.food.geometry().scale();
            }
            sections.add(StripMechanics.section(referenceM / rows.size(),
                    row.stream().map(Lane::food).toList(), row.stream().map(Lane::material).toList()));
        }
        area = sum;
        shape = StripMechanics.solve(referenceM, sections, env.turned(), gravity);
        last = flux == null ? Collections.nCopies(rows.size(), new Transfer(0,0,0,0)) : List.copyOf(flux);
    }

    /** Copies every column. Use null for the pool to obtain the dry, exporting boundary. */
    public static StripAssembly start(int id, double lengthM, double gravity, boolean feedback,
                                      List<List<Lane>> stations, PanPool pool, Environment env) {
        var body = new StripAssembly(id, lengthM, gravity, feedback,
                stations.stream().map(row -> row.stream().map(Lane::copy).toList()).toList(),
                pool == null ? null : pool.setpoint(env.targetC), env, null);
        if (body.separateClocks()) throw new IllegalArgumentException("Pan clock differs. Use attach for an existing pan");
        return body;
    }

    private boolean separateClocks() { return pool != null && abs(seconds() - pool.seconds()) > 1e-7; }

    /**
     * Place a previously prepared, unbound strip on an existing pan. The pan keeps its
     * setpoint, contents, clock and heater history. The strip retains its own material
     * age, orientation, air boundary, contact coefficient and previous flux observation.
     * As with advance, use the returned state in place of the inputs in this timeline.
     */
    public StripAssembly attach(PanPool pan) {
        if (pool != null) throw new IllegalStateException("Detach the current pan first");
        var e = new Environment(pan.targetC(), env.h, env.air, true, env.turned);
        return new StripAssembly(piece, referenceM, gravity, feedback, rows, pan, e, last);
    }

    /** Independent snapshots returned on removal. Neither advances the other after separation. */
    public record Detached(StripAssembly specimen, PanPool pan) {}

    /** Remove from the plate, retaining released liquids in the pan. Both specimen faces see air. */
    public Detached detach(Boundary air) {
        if (pool == null) throw new IllegalStateException("No pan attached");
        var e = new Environment(env.targetC, env.h, air, false, env.turned);
        var specimen = new StripAssembly(piece, referenceM, gravity, feedback, rows, null, e, last);
        return new Detached(specimen, pool);
    }

    public int piece() { return piece; }
    public int size() { return rows.size(); }
    public int lanes(int station) { return rows.get(station).size(); }
    public double seconds() { return rows.getFirst().getFirst().food.totals.seconds; }
    public double referenceM() { return referenceM; }
    public double areaM2() { return area; }
    public boolean feedback() { return feedback; }
    public Environment environment() { return env; }
    public StripMechanics.Shape shape() { return shape; }
    public Transfer transfer(int station) { return last.get(station); }
    /** Absent for the exporting boundary. */
    public Optional<PanPool> pool() { return Optional.ofNullable(pool); }
    public MoistureProfile profile(int station, int lane) { return rows.get(station).get(lane).food.observe(); }
    /** A detached copy suitable for an independent experiment. */
    public PorousFood copyColumn(int station, int lane) { return rows.get(station).get(lane).food.copy(); }
    public StripMechanics.Material material(int station, int lane) { return rows.get(station).get(lane).material; }
    public double drainRatePerS(int station, int lane) { return rows.get(station).get(lane).drainRatePerS; }

    /** Current area fraction within the support tolerance. Independent of the feedback switch. */
    public double supported() {
        double a = 0;
        for (int j=0; j<size(); j++) for (var lane : rows.get(j))
            a += lane.food.geometry().scale() * shape.stations().get(j).contact();
        return min(1, a / area);
    }

    /** Equilibrate immediately on inversion, leaving material histories and previous flux intact. */
    public StripAssembly change(Environment e) {
        if (env.equals(e)) return this;
        return new StripAssembly(piece, referenceM, gravity, feedback, rows,
                pool == null ? null : pool.setpoint(e.targetC), e, last);
    }

    /** Add a separately accounted charge to an enabled medium. */
    public StripAssembly add(CookingMedium charge) {
        if (pool == null) throw new IllegalStateException("No pool");
        return new StripAssembly(piece, referenceM, gravity, feedback, rows, pool.add(charge), env, last);
    }

    // Plate and gap paths share a single face. Apply the half-cell resistance once in PorousSolver.
    private Boundary dry(int j, PorousFood food) {
        if (!env.onPan) return env.air;
        var station = shape.stations().get(j);
        double plate = pool == null ? env.targetC : pool.panC();
        double f = feedback ? station.contact() : 1;
        if (f >= 1) return Boundary.contact(plate, env.h);
        // Conditional open height from the mean over the entire station.
        double gap = station.gapM() / (1-f);
        double tc = food.cells[env.turned ? food.cells.length-1 : 0].temperatureC;
        double a = plate + 273.15, b = tc + 273.15;
        double radiative = .8 * 5.670374419e-8 * (a+b) * (a*a+b*b);
        double gas = .030 / max(gap,1e-9) + radiative;
        double openH = gas * env.h / (gas+env.h);
        double h = f*env.h + (1-f)*openH;
        double vent = (1-f) * env.air.transferMPerS();
        return new Boundary(plate,h,0,0,vent,env.air.vaporPa(),0);
    }

    /** Effective face for an instantaneous probe, including the current orientation. */
    public Boundary face(int j, int k, boolean high) {
        var food = rows.get(j).get(k).food;
        if (!env.onPan || env.turned != high) return env.air;
        var d = dry(j,food);
        return pool == null ? d : pool.contact(d, shape.stations().get(j).gapM(), area);
    }

    /** Advance with a fresh mechanics/contact solve after every substep (maximum one second). */
    public StripAssembly advance(double seconds, double maxStep) {
        return advance(seconds, maxStep, env.air.airC());
    }

    /**
     * Couple the plate and films to room air at a separately supplied temperature
     * in °C. The air boundary on the specimen can represent a warmer local plume.
     */
    public StripAssembly advance(double seconds, double maxStep, double roomC) {
        range("room °C", roomC, 0, 100);
        range("seconds", seconds, 0, 1e6);
        range("coupling step s", maxStep, .001, 1);
        if (seconds == 0) return this;
        int n = (int) ceil(seconds/maxStep);
        if (n > 1_000_000) throw new IllegalArgumentException("Too many coupling steps");
        StripAssembly result = this;
        for (int i=0; i<n; i++) result = result.step(seconds/n,roomC);
        return result;
    }

    private StripAssembly step(double dt, double roomC) {
        List<List<Lane>> next = new ArrayList<>();
        var patches = new ArrayList<PanPool.Patch>();
        double[] weightedH = new double[size()];
        double[] previousArea = new double[size()];
        for (int j=0; j<size(); j++) {
            var row = rows.get(j).stream().map(Lane::copy).toList();
            next.add(row);
            for (Lane l : row) {
                var food = l.food;
                var down = dry(j,food);
                double a = food.geometry().scale();
                weightedH[j] += down.convectionWPerM2K()*a;
                previousArea[j] += a;
                if (pool != null) {
                    patches.add(new PanPool.Patch(food,down,env.air,shape.stations().get(j).gapM(),l.drainRatePerS));
                } else {
                    food.advance(dt,env.turned ? env.air : down,env.turned ? down : env.air,true,true);
                }
            }
        }
        var changed = pool == null ? null : pool.advance(dt,roomC,env.onPan,env.turned,patches);
        var flux = new ArrayList<Transfer>();
        for (int j=0; j<size(); j++) {
            double heat = 0, areaTime = 0;
            for (int k=0; k<lanes(j); k++) {
                var p = rows.get(j).get(k).food.traffic(env.turned);
                var q = next.get(j).get(k).food.traffic(env.turned);
                heat += q.heatJ() - p.heatJ();
                areaTime += q.areaSecondsM2() - p.areaSecondsM2();
            }
            double wet = pool != null && env.onPan ? pool.wetFraction(shape.stations().get(j).gapM(),area) : 0;
            flux.add(new Transfer(areaTime>0 ? heat/areaTime : 0, weightedH[j]/previousArea[j],wet,previousArea[j]));
        }
        return new StripAssembly(piece,referenceM,gravity,feedback,List.copyOf(next),changed,env,flux);
    }

    /** GSTR v1 for aligned clocks, v2 for independent pan and material ages. Encodes all material histories and settings, with CRC32 for accidental corruption. */
    public byte[] save() {
        var sink = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(sink)) {
            out.writeInt(0x47535452); out.writeInt(separateClocks() ? 2 : 1); out.writeInt(piece);
            out.writeDouble(referenceM); out.writeDouble(gravity); out.writeBoolean(feedback);
            out.writeDouble(env.targetC); out.writeDouble(env.h);
            var f = env.air;
            for (double x : new double[]{f.airC(),f.convectionWPerM2K(),f.radiantC(),f.emissivity(),
                    f.transferMPerS(),f.vaporPa(),f.fluxWPerM2()}) out.writeDouble(x);
            out.writeBoolean(env.onPan); out.writeBoolean(env.turned);
            var bath = pool == null ? new byte[0] : pool.save();
            out.writeInt(bath.length); out.write(bath);
            out.writeInt(size());
            for (int j=0; j<size(); j++) {
                var s = last.get(j);
                out.writeDouble(s.fluxWm2); out.writeDouble(s.conductance);
                out.writeDouble(s.wet); out.writeDouble(s.areaM2);
                out.writeInt(lanes(j));
                for (var lane : rows.get(j)) {
                    lane.material.write(out); out.writeDouble(lane.drainRatePerS);
                    byte[] data = lane.food.save();
                    out.writeInt(data.length); out.write(data);
                }
            }
            var crc = new CRC32(); crc.update(sink.toByteArray());
            out.writeInt((int)crc.getValue());
            return sink.toByteArray();
        } catch (IOException ex) { throw new UncheckedIOException(ex); }
    }

    private static boolean flag(DataInput in) throws IOException {
        int x = in.readUnsignedByte();
        if (x>1) throw new IllegalArgumentException("Invalid GSTR flag");
        return x==1;
    }

    /** Restore without referencing any ingredient catalogue, mesh or host. */
    public static StripAssembly restore(byte[] data) {
        if (data.length < 16 || data.length > 256_000_000) throw new IllegalArgumentException("Invalid GSTR size");
        var crc = new CRC32(); crc.update(data,0,data.length-4);
        if ((int)crc.getValue()!=ByteBuffer.wrap(data).getInt(data.length-4))
            throw new IllegalArgumentException("GSTR checksum failed");
        try (var in = new DataInputStream(new ByteArrayInputStream(data,0,data.length-4))) {
            int magic = in.readInt(), version = in.readInt();
            if (magic!=0x47535452 || (version!=1 && version!=2)) throw new IllegalArgumentException("Unsupported GSTR");
            int id=in.readInt(); double length=in.readDouble(), g=in.readDouble();
            boolean coupled=flag(in);
            var e = new Environment(in.readDouble(),in.readDouble(),new Boundary(in.readDouble(),in.readDouble(),
                    in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble()),flag(in),flag(in));
            int nb = in.readInt();
            if (nb < 0 || nb > 65536 || nb > in.available()) throw new IllegalArgumentException("Pool length");
            var bath = nb==0 ? null : PanPool.restore(in.readNBytes(nb));
            int n=in.readInt();
            range("stations",n,1,64);
            var rows = new ArrayList<List<Lane>>();
            var transfers = new ArrayList<Transfer>();
            for (int j=0; j<n; j++) {
                transfers.add(new Transfer(range("flux",in.readDouble(),-1e10,1e10),
                        range("dry h",in.readDouble(),0,1e6), range("wet",in.readDouble(),0,1),
                        range("area",in.readDouble(),0,1000)));
                int count=in.readInt(); range("lanes",count,1,8);
                var row=new ArrayList<Lane>();
                for (int k=0; k<count; k++) {
                    var m=StripMechanics.Material.read(in);
                    double rate=in.readDouble(); int bytes=in.readInt();
                    if (bytes<12 || bytes>500_000 || bytes>in.available()) throw new IllegalArgumentException("Column length");
                    row.add(new Lane(PorousFood.restore(in.readNBytes(bytes)),m,rate));
                }
                rows.add(List.copyOf(row));
            }
            if (in.available()!=0) throw new IllegalArgumentException("Trailing GSTR data");
            var body = new StripAssembly(id,length,g,coupled,List.copyOf(rows),bath,e,transfers);
            if (body.separateClocks() != (version == 2) || (bath != null && bath.targetC() != e.targetC))
                throw new IllegalArgumentException("Inconsistent pan clocks or setpoint");
            return body;
        } catch (IOException ex) { throw new IllegalArgumentException("Truncated GSTR",ex); }
    }
}
