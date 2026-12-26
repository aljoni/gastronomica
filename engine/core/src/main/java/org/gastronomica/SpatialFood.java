package org.gastronomica;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static org.gastronomica.Component.*;

/**
 * Single-owner, fixed-shape food. Project an unfrozen mixture with a solid matrix,
 * or supply distinct cell loads. Projection copies the source. External forcing
 * is supplied to each advance. Bulk extension models cannot be projected.
 * See docs/transport.md for assumptions and the operating domain.
 */
public final class SpatialFood {
    final Geometry geometry;
    final Transport transport;
    final Parameters parameters;
    Batch[] cells;
    Totals totals;

    SpatialFood(Geometry geometry, Transport transport, Parameters parameters, Batch[] cells, Totals totals) {
        this.geometry = Objects.requireNonNull(geometry);
        if (!geometry.facePositionsM().isEmpty())
            throw new IllegalArgumentException("Project on a uniform reference grid before enabling deformation");
        this.transport = Objects.requireNonNull(transport);
        this.parameters = Objects.requireNonNull(parameters);
        this.cells = cells;
        this.totals = totals;
    }

    /** Divide the actual mass among finite volumes in proportion to their volume. */
    public static SpatialFood uniform(Mixture mixture, Geometry geometry, Transport transport) {
        var b = Checkpoint.read(mixture.save(), List.of()).batch();
        Batch[] cells = new Batch[geometry.cells()];
        for (int i = 0; i < cells.length; i++) {
            cells[i] = b.copy();
            cells[i].scale(geometry.volumeM3(i) / geometry.volumeM3());
        }
        return start(geometry, transport, mixture.parameters(), cells);
    }

    /** One mixture per cell in increasing coordinate order, each containing its actual mass. */
    public static SpatialFood layers(List<Mixture> loads, Geometry geometry, Transport transport) {
        if (loads.size() != geometry.cells()) throw new IllegalArgumentException("Expected one mixture per cell");
        var p = loads.getFirst().parameters();
        Batch[] cells = new Batch[loads.size()];
        for (int i = 0; i < cells.length; i++) {
            if (!p.equals(loads.get(i).parameters())) throw new IllegalArgumentException("Cell parameters differ");
            cells[i] = Checkpoint.read(loads.get(i).save(), List.of()).batch();
        }
        return start(geometry, transport, p, cells);
    }

    private static SpatialFood start(Geometry g, Transport model, Parameters p, Batch[] cells) {
        var a = new Totals();
        for (int i = 0; i < cells.length; i++) {
            Batch b = cells[i];
            Checks.range("initial density kg/m³", b.massKg() / g.volumeM3(i), 10, 3000);
            b.skin = 0;
            b.surfaceC = b.temperatureC;
            a.initialKg += b.massKg();
            a.initialJ += b.heatCapacity() * b.temperatureC;
        }
        var food = new SpatialFood(g, model, p, cells, a);
        food.validate();
        return food;
    }

    public Geometry geometry() { return geometry; }
    public Transport transport() { return transport; }
    public Parameters parameters() { return parameters; }

    /** Independent branch, including all cumulative balances. */
    public SpatialFood copy() {
        var next = new Batch[cells.length];
        for (int i = 0; i < cells.length; i++) next[i] = cells[i].copy();
        return new SpatialFood(geometry, transport, parameters, next, totals.copy());
    }

    /** Advance both faces for a specified duration. Radial low faces must be insulated.
     * An invalid or nonconvergent request leaves the old state intact. */
    public SpatialFood advance(double seconds, Boundary low, Boundary high) {
        Checks.range("seconds", seconds, 0, 1e12 - totals.seconds);
        Objects.requireNonNull(low);
        Objects.requireNonNull(high);
        if (geometry.kind() != Geometry.Kind.SLAB && !low.inactive()) {
            throw new IllegalArgumentException("Radial centre must be insulated");
        }
        if (seconds == 0) return this;
        int steps = (int) Math.ceil(seconds / parameters.maxStepSeconds());
        if (steps > 10_000_000 || steps < 1) throw new IllegalArgumentException("Invalid spatial step count");
        SpatialFood next = copy();
        var solver = new SpatialSolver(next, low, high);
        for (int i = 0; i < steps; i++) solver.step(seconds / steps);
        next.totals.seconds += seconds;
        for (Batch cell : next.cells) cell.seconds += seconds;
        next.validate();
        cells = next.cells;
        totals = next.totals;
        return this;
    }

    /** Detached snapshot. The mean is weighted by current local heat capacities. */
    public SpatialProfile observe() {
        var records = new ArrayList<SpatialProfile.Cell>(cells.length);
        double mass = 0, heat = 0, capacity = 0, water = 0;
        for (int i = 0; i < cells.length; i++) {
            var b = cells[i];
            double volume = geometry.volumeM3(i);
            records.add(new SpatialProfile.Cell((i + .5) * geometry.spacingM(), volume,
                    transport.conductivity(b, volume), transport.diffusion(b.temperatureC), b.observe(List.of())));
            mass += b.massKg();
            heat += b.heatCapacity() * b.temperatureC;
            capacity += b.heatCapacity();
            water += b.kg(WATER);
        }
        return new SpatialProfile(totals.seconds, geometry, transport, records, mass, water,
                heat / capacity, totals.balance(mass, heat));
    }

    void validate() {
        double mass = 0, heat = 0;
        for (Batch b : cells) {
            Checkpoint.validate(b);
            if (b.seconds + 1e-8 < totals.seconds || b.iceKg != 0 || b.temperatureC < 0 || b.surfaceC != b.temperatureC || b.skin != 0
                    || b.massKg() - b.kg(WATER) - b.kg(CO2) < 1e-14) {
                throw new IllegalArgumentException("Spatial cells need an unfrozen, nonvolatile matrix");
            }
            mass += b.massKg();
            heat += b.temperatureC * b.heatCapacity();
        }
        Checks.range("initial average density", totals.initialKg / geometry.volumeM3(), 10 - 1e-9, 3000 + 1e-9);
        totals.validate(mass, heat);
    }

    /** Versioned snapshot. The host supplies the next boundaries after restoration. */
    public byte[] save() { return SpatialCheckpoint.save(this); }
    public static SpatialFood restore(byte[] data) { return SpatialCheckpoint.read(data); }

    static final class Totals {
        double seconds, initialKg, initialJ, lowHeat, highHeat, lowEvap, highEvap, boiled, vaporJ,
                gasKg, gasJ, conversion;

        Totals copy() {
            var t = new Totals();
            t.seconds = seconds;
            t.initialKg = initialKg;
            t.initialJ = initialJ;
            t.lowHeat = lowHeat;
            t.highHeat = highHeat;
            t.lowEvap = lowEvap;
            t.highEvap = highEvap;
            t.boiled = boiled;
            t.vaporJ = vaporJ;
            t.gasKg = gasKg;
            t.gasJ = gasJ;
            t.conversion = conversion;
            return t;
        }

        SpatialProfile.Balance balance(double mass, double heat) {
            return new SpatialProfile.Balance(initialKg, initialJ, lowHeat, highHeat, lowEvap, highEvap,
                    boiled, vaporJ, gasKg, gasJ, conversion, heat,
                    initialKg - lowEvap - highEvap - boiled - gasKg - mass,
                    initialJ + lowHeat + highHeat + conversion - vaporJ - gasJ - heat);
        }

        void validate(double mass, double heat) {
            Checks.range("spatial seconds", seconds, 0, 1e12);
            Checks.range("initialKg", initialKg, 1e-14, 1e9);
            Checks.range("initialJ", initialJ, 0, initialKg * 1.5e6);
            for (double x : new double[]{lowEvap, highEvap, boiled, gasKg}) Checks.range("loss", x, 0, initialKg);
            Checks.range("vaporJ", vaporJ, 0, initialKg * 3e6);
            Checks.range("gasJ", gasJ, 0, initialKg * 3e5);
            for (double x : new double[]{lowHeat, highHeat, conversion}) Checks.range("energy", x, -1e24, 1e24);
            var b = balance(mass, heat);
            if (!(Math.abs(b.residualKg()) <= initialKg * 1e-9
                    && Math.abs(b.residualJ()) <= Math.max(1e-9, initialKg * .05))) {
                throw new IllegalArgumentException("Unbalanced spatial mass or energy ledger");
            }
        }
    }
}
