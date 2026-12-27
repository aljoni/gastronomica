package org.gastronomica;

import java.nio.ByteBuffer;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.zip.CRC32;

import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.range;
import static org.gastronomica.Component.FAT;
import static org.gastronomica.Component.WATER;

/**
 * Shared, well-mixed receiver for tissue liquid, with a prescribed or finite plate and
 * an optional independent fat-rich charge. All inventory and energy getters except
 * plateResidualJ exclude the separate charge unless explicitly indicated. Temperatures
 * are in °C, other units SI. Returned pool states are immutable. See docs/pool.md.
 */
public final class PanPool {
    /** Reference drainage rate in s⁻¹ at a 2 mm length scale. Provisional sensitivity case. */
    public static final double DEFAULT_DRAIN_RATE = .00025;
    private static final double PAN_AREA = .040, DEPTH = .0005, WET_H = 250;
    private static final int MAGIC = 0x47504f4c; // GPOL
    private static final int SIZE = 16 + 22 * Double.BYTES;
    private final State s;

    /**
     * An owned slab and its current spatial forcing. Down and up follow the laboratory
     * direction, regardless of which material face contacts the support. While on the
     * plate, down supplies a dry conductance and optional vapour film. Its temperature
     * is replaced by the actual plate temperature. A zero rate closes the lipid outlet.
     */
    public record Patch(PorousFood food, Boundary down, Boundary up, double gapM, double drainRatePerS) {
        public Patch {
            if (food.geometry().kind() != Geometry.Kind.SLAB)
                throw new IllegalArgumentException("Pooled exchange requires slabs");
            Objects.requireNonNull(down);
            Objects.requireNonNull(up);
            range("gap m", gapM, 0, 2);
            range("drainage rate per s", drainRatePerS, 0, 1);
        }
    }

    private PanPool(State state) { s = state; }

    /** Empty receiver, prescribed plate. A dry empty node has no physical temperature. */
    public static PanPool empty(double panC) {
        var st = new State();
        st.pan = st.target = st.origin = range("pan °C", panC, 0, 280);
        return new PanPool(st);
    }

    /** Configure one uniform finite plate before advancing, with power-limited thermostat. */
    public PanPool finite(double heatCapacityJPerK, double powerW, double lossWPerK) {
        if (s.time != 0) throw new IllegalStateException("Configure plate before advancing");
        State t = s.copy();
        t.capacity = range("plate J/K", heatCapacityJPerK, 50, 1e6);
        t.power = range("heater W", powerW, 0, 20000);
        t.loss = range("plate loss W/K", lossWPerK, 0, 200);
        return new PanPool(t);
    }

    /** Change a target. Only a prescribed reservoir changes instantly. */
    public PanPool setpoint(double panC) {
        State t = s.copy();
        t.target = range("setpoint °C", panC, 0, 280);
        if (s.capacity == 0) t.pan = t.origin = panC;
        return new PanPool(t);
    }

    /** Add a separate, fresh fat-rich charge with its own GMED mass and energy balance. */
    public PanPool add(CookingMedium charge) {
        if (s.bath != null || charge.seconds() != 0 || !CookingMedium.start(charge.charge()).equals(charge)
                || charge.charge().panAreaM2() != PAN_AREA)
            throw new IllegalArgumentException("Expected one new charge for a 0.040 m² plate");
        State t = s.copy();
        t.bath = charge;
        return new PanPool(t);
    }

    public double seconds() { return s.time; }
    public double targetC() { return s.target; }
    public double panC() { return s.pan; }
    public double powerW() { return s.power; }
    /** Zero denotes a prescribed temperature reservoir. */
    public double capacityJPerK() { return s.capacity; }
    public double lossWPerK() { return s.loss; }
    /** Net energy supplied to plate, including the ideal controller in prescribed mode. */
    public double suppliedJ() { return s.input; }
    /** Net plate-to-air heat loss, independent of film-to-air heat. */
    public double lossJ() { return s.leak; }
    /** Added charge, or null if absent. */
    public CookingMedium medium() { return s.bath; }
    /** Remaining water in the receiver. */
    public double waterKg() { return s.w; }
    /** Rendered lipid present in the receiver, also cumulative received lipid. */
    public double lipidKg() { return s.f; }
    public double massKg() { return s.w + s.f; }
    public double temperatureC() { return s.t; }
    /** Collected water only. The other face drains outside this domain. */
    public double dripKg() { return s.drip; }
    public double dripJ() { return s.dripJ; }
    public double lipidJ() { return s.fatJ; }
    public double evaporatedKg() { return s.evap; }
    public double vaporKgPerS() { return s.rate; }
    public double vaporJ() { return s.vapor; }
    /** Plate to tissue receiver. */
    public double panJ() { return s.plate; }
    /** Air to tissue receiver. */
    public double airJ() { return s.air; }
    /** Receiver to food. */
    public double toFoodJ() { return s.food; }
    /** Direct plate to food, including any dry gap path. */
    public double directJ() { return s.direct; }
    public double enthalpyJ() { return s.energy(); }
    public double residualKg() { return s.drip - s.evap - s.w; }
    public double residualJ() { return s.dripJ + s.fatJ + s.plate + s.air - s.food - s.vapor - s.energy(); }
    public double plateResidualJ() {
        return s.input - s.leak - s.direct - s.plate - s.bathPan() - s.capacity * (s.pan - s.origin);
    }
    public double volumeM3() { return s.volume(); }
    public double depthM() { return s.depth(); }
    public double areaM2() { return s.area(); }

    /** Exudate coverage estimate assuming random overlap and sub-patch gaps. */
    public double wetFraction(double gapM) {
        return s.wet(range("gap m", gapM, 0, 2));
    }

    /** Combined fraction, giving the exudate priority over a separately added film. */
    public double wetFraction(double gapM, double areaM2) {
        double part = wetFraction(gapM);
        return part + (1 - part) * s.bathWet(gapM, range("total footprint m²", areaM2, 0, PAN_AREA));
    }

    /** Reconstruct instantaneous contact for a probe. Area is the total footprint of all food. */
    public Boundary contact(Boundary dry, double gapM, double areaM2) {
        return s.path(dry, range("gap m", gapM, 0, 2), range("total footprint m²", areaM2, 0, PAN_AREA)).boundary;
    }

    /**
     * Advance all supplied columns and return the new receiver. On failure none of the
     * supplied columns change. Submit each column once. The same inverted orientation
     * applies to each patch. Pass an empty list to heat an unloaded pan.
     */
    public PanPool advance(double seconds, double ambientC, boolean onPan, boolean turned, List<Patch> patches) {
        range("seconds", seconds, 0, min(1e6, 1e12 - s.time));
        range("ambient °C", ambientC, 0, 100);
        var source = List.copyOf(patches);
        var seen = new IdentityHashMap<PorousFood,Boolean>();
        var working = new Patch[source.size()];
        double step = 1;
        for (int j = 0; j < working.length; j++) {
            Patch p = source.get(j);
            if (seen.put(p.food, Boolean.TRUE) != null) throw new IllegalArgumentException("Duplicate patch");
            working[j] = new Patch(p.food.copy(), p.down, p.up, p.gapM, p.drainRatePerS);
            step = min(step, p.food.parameters.maxStepSeconds());
        }
        if (seconds == 0) return this;
        int n = (int) ceil(seconds / step);
        if (n < 1 || n > 10_000_000 || s.time + seconds == s.time)
            throw new IllegalArgumentException("Invalid pool step count");
        State next = s.copy();
        for (int i = 0; i < n; i++) next.step(seconds / n, ambientC, onPan, turned, working);
        next.time = s.time + seconds;
        next.rate = (next.evap - s.evap) / seconds;
        var result = new PanPool(next);
        result.validate();
        for (Patch p : working) p.food.validate();
        for (int j = 0; j < working.length; j++) source.get(j).food.adopt(working[j].food);
        return result;
    }

    // Research branch only. The assembly exclusively owns the columns and supplies
    // conservative lateral powers at the beginning of a short split step. A failed
    // trial must be discarded, unlike the public transactional advance.
    PanPool movingStep(double seconds, double room, Patch[] patches, boolean[] reversed,
                       double[][] linkW, double[] zero) {
        State next = s.copy();
        next.step(seconds, room, true, false, patches, reversed, linkW, zero);
        next.time += seconds;
        next.rate = (next.evap - s.evap) / seconds;
        var result = new PanPool(next);
        result.validate();
        return result;
    }

    // A single shared surface temperature across contact paths. Subtracting the mean
    // reconciles each component with heat actually delivered by the finite-volume step.
    private record Path(Boundary boundary, double wetH, double bathH) {
        double heat(double h, double c, double net, double areaTime) {
            if (h == 0) return 0;
            return net * (h / boundary.convectionWPerM2K()) + h * (c - boundary.airC()) * areaTime;
        }
    }

    private static final class State implements Cloneable {
        double time, pan, target, origin, capacity, power, loss, input, leak;
        double w, f, t, drip, dripJ, fatJ, evap, vapor, plate, air, food, direct, rate;
        CookingMedium bath;

        State copy() {
            try { return (State) super.clone(); }
            catch (CloneNotSupportedException e) { throw new AssertionError(e); }
        }

        double bathPan() { return bath == null ? 0 : bath.panJ(); }
        double energy() { return t * (f * FAT.cp() + w * WATER.cp()); }
        double volume() { return w / 1000 + f / 925; }
        double area() { return min(PAN_AREA, volume() / DEPTH); }
        double depth() { return volume() == 0 ? 0 : max(DEPTH, volume() / PAN_AREA); }
        double wet(double gap) { return area() == 0 ? 0 : area() / PAN_AREA * max(0, 1 - gap / depth()); }
        double bathWet(double gap, double footprint) {
            if (bath == null || bath.filmAreaM2() == 0) return 0;
            return bath.coverage(footprint) * max(0, 1 - gap * bath.filmAreaM2() / bath.filmVolumeM3());
        }

        Path path(Boundary dry, double gap, double footprint) {
            if (dry.emissivity() != 0 || dry.fluxWPerM2() != 0)
                throw new IllegalArgumentException("Supply effective contact h without separate flux or radiation");
            double h = dry.convectionWPerM2K();
            if (h == 0) return new Path(new Boundary(pan, 0, 0, 0, dry.transferMPerS(), dry.vaporPa(), 0), 0, 0);
            double cover = wet(gap);
            double other = (1 - cover) * bathWet(gap, footprint);
            double remaining = max(0, 1 - cover - other);
            double wetH = cover * WET_H / (1 + WET_H * depth() / (.17 * 2));
            double bathH = other == 0 ? 0 : other * WET_H
                    / (1 + WET_H * bath.filmVolumeM3() / (bath.filmAreaM2() * .17 * 2));
            double total = remaining * h + wetH + bathH;
            double effective = pan + (wetH * (t - pan) + (bathH == 0 ? 0 : bathH * (bath.temperatureC() - pan))) / total;
            return new Path(new Boundary(clamp(effective, 0, 280), total, 0, 0,
                    dry.transferMPerS() * remaining, dry.vaporPa(), 0), wetH, bathH);
        }

        void step(double dt, double room, boolean onPan, boolean turned, Patch[] patches) {
            step(dt, room, onPan, turned, patches, null, null, null);
        }

        void step(double dt, double room, boolean onPan, boolean defaultTurn, Patch[] patches,
                  boolean[] reversed, double[][] links, double[] zero) {
            double footprint = 0, demand = 0, covered = 0;
            if (onPan) for (Patch patch : patches) {
                double a = patch.food.grid.scale();
                footprint += a;
                covered += a * wet(patch.gapM);
                demand += a * patch.down.convectionWPerM2K();
            }
            range("total footprint m²", footprint, 0, PAN_AREA);
            if (dt < 1e-7) throw new IllegalArgumentException("Reduce plate coupling stiffness");
            if (capacity > 0 && dt * (demand + WET_H * area()
                    + (bath == null ? 0 : bath.charge().panH() * bath.areaM2())) > .4 * capacity) {
                step(dt / 2, room, onPan, defaultTurn, patches, reversed, links, zero);
                step(dt / 2, room, onPan, defaultTurn, patches, reversed, links, zero);
                return;
            }
            double before = plate + bathPan();
            heat(dt, room, covered);
            if (bath != null) bath = bath.advance(dt, pan, room, footprint);
            double qPool = 0, qCharge = 0, qDirect = 0;
            double water = 0, fat = 0, sensibleWater = 0, sensibleFat = 0;
            for (int index = 0; index < patches.length; index++) {
                Patch patch = patches[index];
                boolean turned = reversed == null ? defaultTurn : reversed[index];
                var column = patch.food;
                Path flux = onPan ? path(patch.down, patch.gapM, footprint) : new Path(patch.down, 0, 0);
                Boundary low = turned ? patch.up : flux.boundary;
                Boundary high = turned ? flux.boundary : patch.up;
                var a = column.traffic(turned);
                double oldFat = column.lipidKg(), oldJ = column.lipidJ();
                var solver = new PorousSolver(column, low, high, true, true)
                        .draining(onPan ? patch.drainRatePerS : 0, turned);
                if (links != null) solver.forces(links[index], zero);
                solver.step(dt);
                column.totals.seconds += dt;
                for (Batch b : column.cells) b.seconds += dt;
                if (!onPan) continue;
                var b = column.traffic(turned);
                double net = b.heatJ() - a.heatJ();
                double areaTime = b.areaSecondsM2() - a.areaSecondsM2();
                double poolPart = flux.heat(flux.wetH, t, net, areaTime);
                double chargePart = bath == null ? 0 : flux.heat(flux.bathH, bath.temperatureC(), net, areaTime);
                qPool += poolPart;
                qCharge += chargePart;
                qDirect += net - poolPart - chargePart;
                water += b.dripKg() - a.dripKg();
                sensibleWater += b.dripJ() - a.dripJ();
                fat += column.lipidKg() - oldFat;
                sensibleFat += column.lipidJ() - oldJ;
            }
            if (bath != null) bath = bath.exchange(qCharge, 0, 0);
            double stored = energy() - qPool + sensibleWater + sensibleFat;
            w += water;
            f += fat;
            drip += water;
            dripJ += sensibleWater;
            fatJ += sensibleFat;
            food += qPool;
            direct += qDirect;
            var state = Thermal.equilibrium(w, f * FAT.cp(), stored);
            accept(state);
            double removal = qDirect + (plate + bathPan() - before);
            if (capacity == 0) {
                input += removal;
            } else {
                double requested = capacity * (target - pan) + removal + dt * loss * (target - room);
                double drive = clamp(requested, 0, power * dt);
                pan += (drive - removal - dt * loss * (pan - room)) / (capacity + dt * loss);
                leak += dt * loss * (pan - room);
                input += drive;
            }
        }

        // Backward Euler on both films adds G dt to the capacity used to locate
        // phase boundaries. Endpoint fluxes therefore use the same temperature.
        void heat(double dt, double room, double covered) {
            if (w + f == 0) return;
            double free = max(0, area() - covered);
            double gp = dt * WET_H * area();
            double ga = dt * 10 * free;
            var state = Thermal.equilibrium(w, f * FAT.cp() + gp + ga, energy() + gp * pan + ga * room);
            plate += gp * (pan - state.temperatureC());
            air += ga * (room - state.temperatureC());
            accept(state);
            if (w > 0 && free > 0) {
                var env = new Environment(room, 0, .005 * free, .5);
                accept(Thermal.step(w, f * FAT.cp(), t, 0, 1, env, dt));
            }
        }

        void accept(Thermal.Result state) {
            w -= state.evaporatedKg();
            t = w + f == 0 ? 0 : state.temperatureC();
            evap += state.evaporatedKg();
            vapor += state.vaporEnthalpyJ();
        }
    }

    private void validate() {
        range("pool time s", s.time, 0, 1e12);
        for (double v : new double[]{s.pan, s.target, s.origin, s.t}) range("temperature °C", v, 0, 280 + 1e-9);
        if (s.w > 0 && s.t > 100.0000001) throw new IllegalArgumentException("Superheated receiver");
        for (double v : new double[]{s.w, s.f, s.drip, s.evap, s.rate}) range("water or lipid", v, 0, 1e10);
        for (double v : new double[]{s.input, s.leak, s.direct, s.plate, s.food, s.air})
            range("plate or film J", v, -1e21, 1e21);
        range("drip J", s.dripJ, 0, s.drip * WATER.cp() * 280 + 1e-7);
        range("lipid J", s.fatJ, 0, s.f * FAT.cp() * 280 + 1e-7);
        range("vapour J", s.vapor, 2.49e6 * s.evap - 1e-7, 2.68e6 * s.evap + 1e-7);
        range("plate J/K", s.capacity, 0, 1e6);
        range("heater W", s.power, 0, 20000);
        range("plate loss W/K", s.loss, 0, 200);
        if (s.capacity == 0) {
            if (s.pan != s.origin || s.target != s.pan || s.power != 0 || s.loss != 0 || s.leak != 0)
                throw new IllegalArgumentException("Invalid reservoir");
        } else {
            range("finite plate J/K", s.capacity, 50, 1e6);
            range("finite heater J", s.input, 0, s.time * s.power * (1 + 1e-10) + 1e-7);
        }
        if (s.bath != null && (s.bath.seconds() > s.time + 1e-7 || s.bath.charge().panAreaM2() != PAN_AREA))
            throw new IllegalArgumentException("Invalid added charge");
        if (abs(residualKg()) > 1e-11 * (1 + s.drip)
                || abs(residualJ()) > 1e-6 + 1e-10 * (abs(s.plate) + abs(s.food) + s.vapor)
                || abs(plateResidualJ()) > 1e-6 + 1e-10 * (abs(s.input) + abs(s.leak) + abs(s.direct)))
            throw new IllegalArgumentException("Pan ledger imbalance");
    }

    /** Self-contained GPOL v1. The host checkpoints material columns separately. */
    public byte[] save() {
        byte[] charge = s.bath == null ? new byte[0] : s.bath.save();
        var b = ByteBuffer.allocate(SIZE + charge.length).putInt(MAGIC).putInt(1).putInt(charge.length);
        for (double v : new double[]{s.time, s.pan, s.target, s.origin, s.capacity, s.power, s.loss, s.input,
                s.leak, s.w, s.f, s.t, s.drip, s.dripJ, s.fatJ, s.evap, s.vapor, s.plate, s.air, s.food,
                s.direct, s.rate}) b.putDouble(v);
        b.put(charge);
        return b.putInt(crc(b.array())).array();
    }

    private static int crc(byte[] bytes) {
        var c = new CRC32();
        c.update(bytes, 0, bytes.length - 4);
        return (int) c.getValue();
    }

    public static PanPool restore(byte[] bytes) {
        if (bytes == null || bytes.length < SIZE || bytes.length > SIZE + 1024)
            throw new IllegalArgumentException("Invalid GPOL size");
        var b = ByteBuffer.wrap(bytes);
        if (b.getInt() != MAGIC || b.getInt() != 1 || b.getInt() != bytes.length - SIZE
                || b.getInt(bytes.length - 4) != crc(bytes))
            throw new IllegalArgumentException("Invalid GPOL checkpoint");
        var t = new State();
        t.time = b.getDouble();
        t.pan = b.getDouble();
        t.target = b.getDouble();
        t.origin = b.getDouble();
        t.capacity = b.getDouble();
        t.power = b.getDouble();
        t.loss = b.getDouble();
        t.input = b.getDouble();
        t.leak = b.getDouble();
        t.w = b.getDouble();
        t.f = b.getDouble();
        t.t = b.getDouble();
        t.drip = b.getDouble();
        t.dripJ = b.getDouble();
        t.fatJ = b.getDouble();
        t.evap = b.getDouble();
        t.vapor = b.getDouble();
        t.plate = b.getDouble();
        t.air = b.getDouble();
        t.food = b.getDouble();
        t.direct = b.getDouble();
        t.rate = b.getDouble();
        if (bytes.length > SIZE) {
            byte[] charge = new byte[bytes.length - SIZE];
            b.get(charge);
            t.bath = CookingMedium.restore(charge);
        }
        var state = new PanPool(t);
        state.validate();
        return state;
    }
}
