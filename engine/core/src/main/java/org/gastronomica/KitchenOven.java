package org.gastronomica;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.zip.CRC32;

import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.range;
import static org.gastronomica.MoistureLaw.*;

/**
 * Experimental single-cavity session. One integer clock advances all registered
 * tins, including those cooling outside. Every mounted slab has one owner.
 * External imports count once. No recipe, display timing or file paths in Core.
 * The dry air inventory is effective, not a rigid-volume pressure solution.
 */
public final class KitchenOven {
    public record Design(int hz, double roomC, double roomPa, double dryKg, double wallJK, double rackJK,
                         double watts, double bandK, double wallAirWK, double wallRackWK, double rackAirWK,
                         double shellWK, double closedPerS, double openPerS, double apertureM2) {
        public Design {
            range("steps/s", hz, 1, 1024);
            range("room C", roomC, 5, 40);
            range("room water Pa", roomPa, 0, Thermal.saturationPa(roomC));
            range("dry air kg", dryKg, .01, 1);
            range("wall J/K", wallJK, 100, 1e6);
            range("rack J/K", rackJK, 10, 1e5);
            range("power W", watts, 0, 1e4);
            range("half band K", bandK, 0, 20);
            for (double g : new double[]{wallAirWK, wallRackWK, rackAirWK, shellWK})
                range("conductance W/K", g, 0, 500);
            range("ventilation /s", closedPerS, 0, 10);
            range("open ventilation /s", openPerS, closedPerS, 10);
            range("effective opening m2", apertureM2, 0, 1);
        }
    }

    /** Exposed area of tin excluding its food contact patch. */
    public record Tin(double capacityJK, double exposedM2, double rackWK, double contactWM2K) {
        public Tin {
            range("tin J/K", capacityJK, 1, 1e5);
            range("area m2", exposedM2, 0, 1);
            range("rack contact W/K", rackWK, 0, 100);
            range("food contact W/(m2 K)", contactWM2K, 0, 2000);
        }
    }

    public record Reading(long tick, double seconds, double airC, double wallC, double rackC,
                          double vaporPa, double vaporKg, boolean open, boolean heating,
                          double targetC, double electricJ, double ventJ, double ventKg,
                          double shellJ, double conversionJ, double gasKg, double gasJ,
                          double airJ, double residualJ, double residualKg) {}
    public record Holder(Tin tin, double tinC, boolean inside, String sample, MoistureProfile profile) {}

    private static final double CP = 1006, RATIO = .621945;
    private static final int MAGIC = 0x474b4f31; // GKO1, local research checkpoint
    private final Design d;
    private final double roomVapor;
    private World w;

    private static final class Slot {
        final Tin tin;
        double t;
        boolean inside;
        String name;
        PorousFood body;
        Slot(Tin tin, double t, boolean inside) {
            this.tin = Objects.requireNonNull(tin);
            this.t = range("tin C", t, 0, 280);
            this.inside = inside;
        }
        Slot copy() {
            var s = new Slot(tin, t, inside);
            s.name = name;
            if (body != null) s.body = body.copy();
            return s;
        }
    }

    private static final class World {
        final Map<String, Slot> slots = new TreeMap<>();
        long tick;
        boolean open, on;
        double target, air, wall, rack, vapor, electric, vent, ventKg, shell;
        double inputJ, inputKg, conversion, gasKg, gasJ;
        World copy() {
            var b = new World();
            slots.forEach((id,s) -> b.slots.put(id, s.copy()));
            b.tick = tick; b.open = open; b.on = on;
            b.target = target; b.air = air; b.wall = wall; b.rack = rack; b.vapor = vapor;
            b.electric = electric; b.vent = vent; b.ventKg = ventKg; b.shell = shell;
            b.inputJ = inputJ; b.inputKg = inputKg; b.conversion = conversion;
            b.gasKg = gasKg; b.gasJ = gasJ;
            return b;
        }
    }

    public KitchenOven(Design design) {
        d = Objects.requireNonNull(design);
        roomVapor = RATIO * d.dryKg * d.roomPa / (ATM - d.roomPa);
        w = new World();
        w.wall = w.air = w.rack = d.roomC;
        w.vapor = w.inputKg = roomVapor;
        w.inputJ = airJ(w) + d.roomC * (d.wallJK + d.rackJK);
    }

    public Design design() { return d; }
    public KitchenOven copy() {
        var o = new KitchenOven(d);
        o.w = w.copy();
        return o;
    }

    /** Target zero disables heating. Hysteresis sampled on integer seconds and target changes. */
    public void target(double c) {
        w.target = range("target C", c, 0, 240);
        control(w);
    }
    private void control(World x) {
        if (x.target == 0 || x.air >= x.target + d.bandK || d.watts == 0) x.on = false;
        else if (x.air <= x.target - d.bandK) x.on = true;
    }
    public void door(boolean open) { w.open = open; }
    private static String key(String s) {
        if (s == null || !s.matches("[A-Za-z0-9_-]{1,48}")) throw new IllegalArgumentException("Invalid ID");
        return s;
    }
    private Slot slot(String id) {
        var s = w.slots.get(id);
        if (s == null) throw new IllegalArgumentException("Unknown tin");
        return s;
    }
    public Set<String> locations() { return Collections.unmodifiableSet(new TreeSet<>(w.slots.keySet())); }
    public void register(String id, Tin tin, double initialC, boolean inside) {
        if (w.slots.size() >= 32 || w.slots.putIfAbsent(key(id), new Slot(tin, initialC, inside)) != null)
            throw new IllegalArgumentException("Duplicate or too many tins");
        w.inputJ += tin.capacityJK * initialC;
    }
    public void place(String id, boolean inside) { slot(id).inside = inside; }

    /** Imports an independent exterior inventory. Internal movement must use transfer. */
    public void admit(String id, String name, PorousFood external) {
        Slot s = slot(id);
        key(name);
        if (s.body != null || w.slots.values().stream().anyMatch(q -> name.equals(q.name)))
            throw new IllegalArgumentException("Occupied tin or duplicate sample");
        if (external.geometry().kind() != Geometry.Kind.SLAB || external.deformation().areaExponent() != 0)
            throw new IllegalArgumentException("Requires a slab with fixed footprint");
        PorousFood b = PorousFood.restore(external.save());
        var p = b.observe();
        s.name = name;
        s.body = b;
        w.inputJ += p.balance().storedJ();
        w.inputKg += p.massKg();
    }

    /** Move the complete slab without projecting it. Both holders retain their own energy. */
    public void transfer(String from, String to) {
        Slot a = slot(from), b = slot(to);
        if (a.body == null || b.body != null) throw new IllegalArgumentException("Empty origin or full destination");
        b.body = a.body; b.name = a.name;
        a.body = null; a.name = null;
    }
    public Holder holder(String id) {
        Slot s = slot(id);
        return new Holder(s.tin, s.t, s.inside, s.name, s.body == null ? null : s.body.observe());
    }

    private double airJ(World x) { return d.dryKg * CP * x.air + x.vapor * vaporH(x.air); }
    private double pressure(World x) { return ATM * x.vapor / (RATIO * d.dryKg + x.vapor); }
    public Reading read() {
        double heat = airJ(w) + w.wall * d.wallJK + w.rack * d.rackJK;
        double kg = w.vapor;
        for (var s : w.slots.values()) {
            heat += s.tin.capacityJK * s.t;
            if (s.body != null) {
                var p = s.body.observe();
                heat += p.balance().storedJ();
                kg += p.massKg();
            }
        }
        return new Reading(w.tick, (double)w.tick / d.hz, w.air, w.wall, w.rack, pressure(w), w.vapor,
            w.open, w.on, w.target, w.electric, w.vent, w.ventKg, w.shell, w.conversion, w.gasKg, w.gasJ,
            airJ(w), w.inputJ + w.electric + w.conversion - w.vent - w.shell - w.gasJ - heat,
            w.inputKg - w.ventKg - w.gasKg - kg);
    }

    /** Advance transactionally. Reading or partitioning the same tick sequence cannot change it. */
    public void advance(int ticks) {
        range("tick count", ticks, 0, 10_000_000);
        if (ticks == 0) return;
        var b = w.copy();
        for (int i = 0; i < ticks; i++) step(b);
        w = b;
    }

    // Exact replacement of a fraction of the well-mixed inventory at fixed dry mass.
    private void ventilate(World x, double fraction) {
        double j = airJ(x);
        double flow = fraction * (j - d.dryKg * CP * d.roomC - roomVapor * vaporH(d.roomC));
        double kg = fraction * (x.vapor - roomVapor);
        x.vent += flow;
        x.ventKg += kg;
        setAir(x, j - flow, x.vapor - kg);
    }
    private void setAir(World x, double j, double kg) {
        x.vapor = range("vapour kg", kg, 0, d.dryKg);
        x.air = range("air C", (j - kg * vaporH(0)) / (d.dryKg * CP + kg * (vaporH(1) - vaporH(0))), 0, 280);
        if (x.air < 100 && pressure(x) > Thermal.saturationPa(x.air) + .01)
            throw new IllegalArgumentException("Cavity condensation not modelled");
    }
    private static double radiation(double a, double b) {
        double l = a + 273.15, r = b + 273.15;
        return 5.670374419e-8 * (l + r) * (l*l + r*r);
    }
    private static void passive(double dt, double g, double capacity) {
        if (dt * g > .5 * capacity)
            throw new IllegalArgumentException("Thermal coupling too stiff. Increase tick frequency");
    }

    // Split the accepted heat between the parallel air and wall paths at the
    // common surface. Their ratio changes at each internal food step, even
    // though the reservoirs and footprint stay fixed during this oven tick.
    private static final class UpperHeat implements PorousSolver.UpperFlux {
        private final Boundary face;
        private final double area;
        double radiantJ, peakRad;

        UpperHeat(Boundary face, double area) {
            this.face = face;
            this.area = area;
        }

        @Override public void accepted(double dt, double startC, double heatJ) {
            double rad = ThermalProbe.radiation(face, startC);
            double hc = face.convectionWPerM2K();
            radiantJ += rad / (hc + rad) * (heatJ + hc * area * dt * (face.radiantC() - face.airC()));
            peakRad = max(peakRad, rad);
        }
    }

    private void step(World x) {
        double dt = 1.0 / d.hz;
        double fraction = -expm1(-.5 * dt * (x.open ? d.openPerS : d.closedPerS));
        ventilate(x, fraction);
        double energy = x.on ? d.watts * dt : 0;
        double escape = d.shellWK + (x.open ? d.apertureM2 * radiation(x.wall,d.roomC) : 0);
        double loss = escape * (x.wall - d.roomC) * dt;
        double wa = d.wallAirWK * (x.wall - x.air) * dt;
        double wr = d.wallRackWK * (x.wall - x.rack) * dt;
        double ra = d.rackAirWK * (x.rack - x.air) * dt;
        double wall = energy - loss - wa - wr, rack = wr - ra, air = wa + ra, vapor = 0;
        double ga = d.wallAirWK + d.rackAirWK, gw = d.wallAirWK + d.wallRackWK + escape;
        double gr = d.wallRackWK + d.rackAirWK;
        x.electric += energy;
        x.shell += loss;
        var top = new Boundary(x.air, 12, x.wall, .9, .012, pressure(x), 0);
        var room = new Boundary(d.roomC, 8, d.roomC, .9, .006, d.roomPa, 0);

        // Common old reservoir temperatures. Never advance the environment per dish.
        for (Slot s : x.slots.values()) {
            Tin tin = s.tin;
            Boundary face = s.inside ? top : room;
            double gate = s.inside ? tin.rackWK : 0;
            double h = face.convectionWPerM2K() * tin.exposedM2;
            double r = .85 * radiation(face.radiantC(), s.t) * tin.exposedM2;
            double qa = dt * h * (face.airC() - s.t);
            double qw = dt * r * (face.radiantC() - s.t);
            double qr = dt * gate * (x.rack - s.t);
            double qt = qa + qw + qr;
            double gt = h + r + gate;
            if (s.body != null) {
                PorousFood body = s.body;
                double area = body.geometry().scale();
                gt += area * tin.contactWM2K;
                var old = body.totals.copy();
                var upper = new UpperHeat(face, area);
                body.advanceReportingUpper(dt, Boundary.contact(s.t, tin.contactWM2K), face, upper);
                var now = body.totals;
                qt -= now.lowHeat - old.lowHeat;
                double q = now.highHeat - old.highHeat;
                qw += upper.radiantJ;
                qa += q - upper.radiantJ;
                h += face.convectionWPerM2K() * area;
                r += upper.peakRad * area;
                double dm = (now.evaporated - old.evaporated) - (now.condensed - old.condensed);
                double j = now.vaporJ - old.vaporJ;
                if (s.inside) { vapor += dm; air += j; }
                else { x.ventKg += dm; x.vent += j; }
                x.conversion += now.conversion - old.conversion;
                x.gasKg += now.gasKg - old.gasKg;
                x.gasJ += now.gasJ - old.gasJ;
            }
            passive(dt, gt, tin.capacityJK);
            s.t = range("tin C", s.t + qt / tin.capacityJK, 0, 280);
            if (s.inside) {
                air -= qa; wall -= qw; rack -= qr;
                ga += h; gw += r; gr += gate;
            } else x.shell -= qa + qw;
        }
        passive(dt, ga, d.dryKg * CP);
        passive(dt, gw, d.wallJK);
        passive(dt, gr, d.rackJK);
        x.wall = range("wall C", x.wall + wall / d.wallJK, 0, 280);
        x.rack = range("rack C", x.rack + rack / d.rackJK, 0, 280);
        setAir(x, airJ(x) + air, x.vapor + vapor);
        ventilate(x, fraction);
        if (++x.tick % d.hz == 0) control(x);
    }

    private static int crc(byte[] data, int n) {
        var c = new CRC32();
        c.update(data,0,n);
        return (int)c.getValue();
    }

    /** All current inventories, controller, clocks and accounts. Future actions belong to the caller. */
    public byte[] save() {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeInt(MAGIC);
            out.writeInt(d.hz);
            for (double a : new double[]{d.roomC,d.roomPa,d.dryKg,d.wallJK,d.rackJK,d.watts,d.bandK,
                    d.wallAirWK,d.wallRackWK,d.rackAirWK,d.shellWK,d.closedPerS,d.openPerS,d.apertureM2})
                out.writeDouble(a);
            out.writeLong(w.tick);
            out.writeBoolean(w.open);
            out.writeBoolean(w.on);
            for (double a : new double[]{w.target,w.air,w.wall,w.rack,w.vapor,w.electric,w.vent,w.ventKg,
                    w.shell,w.inputJ,w.inputKg,w.conversion,w.gasKg,w.gasJ}) out.writeDouble(a);
            out.writeInt(w.slots.size());
            for (var entry : w.slots.entrySet()) {
                out.writeUTF(entry.getKey());
                Slot s = entry.getValue();
                out.writeDouble(s.tin.capacityJK);
                out.writeDouble(s.tin.exposedM2);
                out.writeDouble(s.tin.rackWK);
                out.writeDouble(s.tin.contactWM2K);
                out.writeDouble(s.t);
                out.writeBoolean(s.inside);
                out.writeBoolean(s.body != null);
                if (s.body != null) {
                    out.writeUTF(s.name);
                    byte[] raw = s.body.save();
                    out.writeInt(raw.length);
                    out.write(raw);
                }
            }
            out.writeInt(crc(bytes.toByteArray(), bytes.size()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /** Trusted local checkpoints only. CRC detects corruption, not malicious modification. */
    public static KitchenOven restore(byte[] data) {
        int n = data.length - 4;
        if (n < 8 || n > 64_000_000 || crc(data,n) != ByteBuffer.wrap(data,n,4).getInt())
            throw new IllegalArgumentException("Invalid oven checkpoint");
        try (var in = new DataInputStream(new ByteArrayInputStream(data,0,n))) {
            if (in.readInt() != MAGIC) throw new IllegalArgumentException("Unknown oven version");
            var oven = new KitchenOven(new Design(in.readInt(),in.readDouble(),in.readDouble(),in.readDouble(),
                    in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),
                    in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble()));
            var x = oven.w;
            x.tick = in.readLong();
            range("tick", x.tick, 0, 1e15);
            x.open = in.readBoolean();
            x.on = in.readBoolean();
            x.target = range("target",in.readDouble(),0,240);
            x.air = range("air",in.readDouble(),0,280);
            x.wall = range("wall",in.readDouble(),0,280);
            x.rack = range("rack",in.readDouble(),0,280);
            x.vapor = range("vapour kg",in.readDouble(),0,oven.d.dryKg);
            x.electric = range("electric",in.readDouble(),0,1e21);
            x.vent = in.readDouble();
            x.ventKg = in.readDouble();
            x.shell = in.readDouble();
            double j = in.readDouble(), kg = in.readDouble();
            x.conversion = in.readDouble();
            x.gasKg = in.readDouble();
            x.gasJ = in.readDouble();
            int count = in.readInt();
            range("tins",count,0,32);
            for (int i = 0; i < count; i++) {
                String id = in.readUTF();
                var tin = new Tin(in.readDouble(),in.readDouble(),in.readDouble(),in.readDouble());
                oven.register(id,tin,in.readDouble(),in.readBoolean());
                if (in.readBoolean()) {
                    String name = in.readUTF();
                    int size = in.readInt();
                    range("slab bytes",size,1,in.available());
                    oven.admit(id,name,PorousFood.restore(in.readNBytes(size)));
                }
            }
            x.inputJ = j;
            x.inputKg = kg;
            var result = oven.read();
            range("mass balance",abs(result.residualKg),0,1e-9 * max(1,kg));
            range("heat balance",abs(result.residualJ),0,1e-7 * max(1,abs(j)+x.electric));
            if (in.available() != 0 || !Arrays.equals(data,oven.save()))
                throw new IllegalArgumentException("Non-canonical oven checkpoint");
            return oven;
        } catch (IOException e) {
            throw new IllegalArgumentException("Truncated oven checkpoint",e);
        }
    }
}
