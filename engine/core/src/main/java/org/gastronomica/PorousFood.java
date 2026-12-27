package org.gastronomica;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.range;
import static org.gastronomica.Component.*;

/**
 * Coupled atmospheric moisture and heat transport on a fixed or deforming mesh. Single owner,
 * no shared solver state. Snapshots are immutable. Each advance is transactional.
 * Boundaries with a mass film allow signed exchange and an atmospheric steam path.
 */
public final class PorousFood {
    final Geometry referenceGrid;
    Geometry grid;
    Aeration aeration;
    Deformation deformation = Deformation.fixed();
    double[] initialWater, decomposition;
    boolean completeDose = true;
    final Parameters parameters;
    final Transport transport;
    final List<MoistureMaterial> materials;
    Batch[] cells;
    double[] peaks;
    Totals totals;

    PorousFood(Geometry g, Parameters p, Transport t, List<MoistureMaterial> m,
               Batch[] cells, double[] peaks, Totals totals) {
        referenceGrid = grid = g;
        decomposition = new double[cells.length];
        initialWater = new double[cells.length];
        for (int i = 0; i < cells.length; i++) initialWater[i] = cells[i].kg(WATER);
        parameters = p;
        transport = t;
        materials = List.copyOf(m);
        this.cells = cells;
        this.peaks = peaks;
        this.totals = totals;
    }

    public static PorousFood uniform(Mixture mixture, Geometry grid, Transport model, MoistureMaterial material) {
        return from(SpatialFood.uniform(mixture, grid, model), material);
    }

    /** Cell loads are actual masses in increasing coordinate order. */
    public static PorousFood layers(List<Mixture> loads, Geometry grid, Transport model, List<MoistureMaterial> materials) {
        if (grid.facePositionsM().isEmpty()) return project(SpatialFood.layers(loads, grid, model), materials);
        // Explicit slab faces define the initial material coordinate. Unlike SpatialFood, this
        // solver already supports unequal widths in both heat and mass resistances.
        int n = grid.cells();
        if (loads.size() != n || materials.size() != n)
            throw new IllegalArgumentException("Expected one load and material per cell");
        Parameters parameters = loads.getFirst().parameters();
        var cells = new Batch[n];
        var peaks = new double[n];
        var a = new Totals();
        for (int i = 0; i < n; i++) {
            var frame = Checkpoint.read(loads.get(i).save(), List.of());
            if (!parameters.equals(frame.parameters())) throw new IllegalArgumentException("Cell parameters differ");
            var b = cells[i] = frame.batch();
            range("initial density kg/m³", b.massKg() / grid.volumeM3(i), 10, 3000);
            b.skin = 0;
            peaks[i] = b.surfaceC = b.temperatureC;
            a.initialKg += b.massKg();
            a.initialJ += b.heatCapacity() * b.temperatureC;
        }
        var result = new PorousFood(grid, parameters, Objects.requireNonNull(model), materials, cells, peaks, a);
        result.validate();
        return result;
    }

    /** Copy a fresh spatial projection. The legacy solver is never advanced by this mode. */
    public static PorousFood from(SpatialFood initial, MoistureMaterial material) {
        return project(initial.copy(), Collections.nCopies(initial.geometry.cells(), material));
    }

    private static PorousFood project(SpatialFood initial, List<MoistureMaterial> materials) {
        int n = initial.cells.length;
        if (n != materials.size()) throw new IllegalArgumentException("Expected one material per cell");
        if (initial.totals.seconds != 0) throw new IllegalArgumentException("Select porous mode before spatial heating");
        double[] peaks = new double[n];
        for (int i = 0; i < n; i++) peaks[i] = initial.cells[i].temperatureC;
        Totals a = new Totals();
        a.initialKg = initial.totals.initialKg;
        a.initialJ = initial.totals.initialJ;
        var state = new PorousFood(initial.geometry, initial.parameters, initial.transport, materials, initial.cells, peaks, a);
        state.validate();
        return state;
    }

    /** Configure a new projection before the first step. The default is fixed. */
    public PorousFood deform(Deformation law) {
        Objects.requireNonNull(law);
        if (aeration != null) throw new IllegalStateException("Aeration already controls cell volume");
        if (totals.seconds != 0) throw new IllegalStateException("Set deformation before advancing");
        Geometry next = law.update(referenceGrid, initialWater, cells);
        grid = next;
        deformation = law;
        return this;
    }

    /**
     * Opt into local, through-thickness response to water and retained gas volume.
     * Thermal gel connectivity progressively fixes the pore space, including on cooling.
     * Requires a fresh slab with positive skeleton volume. Exclusive of deform().
     */
    public PorousFood aerate() {
        if (!referenceGrid.facePositionsM().isEmpty())
            throw new IllegalStateException("A nonuniform reference slab does not support aeration");
        if (totals.seconds != 0 || !deformation.equals(Deformation.fixed()))
            throw new IllegalStateException("Select aeration on a fresh fixed slab");
        Aeration next = new Aeration(referenceGrid, cells);
        next.check();
        aeration = next;
        return this;
    }

    public boolean aerated() { return aeration != null; }

    /** Peak fraction of thermal network connectivity, a proxy only, available in aerated mode. */
    public double setFraction(int cell) {
        if (!aerated()) throw new IllegalStateException("No setting history outside aerated mode");
        return aeration.set[Objects.checkIndex(cell, cells.length)];
    }

    public Geometry referenceGeometry() { return referenceGrid; }
    public Deformation deformation() { return deformation; }
    /** False when a pre-0.5 frame was loaded after some exposure. */
    public boolean completeDecompositionHistory() { return completeDose; }
    public Geometry geometry() { return grid; }
    public Parameters parameters() { return parameters; }
    public Transport transport() { return transport; }

    public PorousFood copy() {
        Batch[] next = new Batch[cells.length];
        for (int i = 0; i < cells.length; i++) next[i] = cells[i].copy();
        var branch = new PorousFood(referenceGrid, parameters, transport, materials, next, peaks.clone(), totals.copy());
        branch.initialWater = initialWater.clone();
        branch.decomposition = decomposition.clone();
        branch.completeDose = completeDose;
        branch.deformation = deformation;
        if (aerated()) branch.aeration = aeration.copy();
        branch.grid = grid;
        return branch;
    }

    /** Advance without external liquid drainage. */
    public PorousFood advance(double seconds, Boundary low, Boundary high) {
        return advance(seconds, low, high, false, false);
    }

    /** Liquid outlets are independent of thermal conditions and vapour films. */
    public PorousFood advance(double seconds, Boundary low, Boundary high, boolean drainLow, boolean drainHigh) {
        return advance(seconds, low, high, drainLow, drainHigh, null);
    }

    /**
     * Prescribe thermal interface resistances in m² K/W, indexed by the lower of
     * two adjacent cells. There are N−1 entries. As with other boundaries supply
     * them on each call. Liquid drainage is disabled, internal migration is not.
     */
    public PorousFood advance(double seconds, Boundary low, Boundary high, double[] contactM2KPerW) {
        if (contactM2KPerW.length != cells.length - 1)
            throw new IllegalArgumentException("Expected one resistance per internal face");
        double[] copy = contactM2KPerW.clone();
        for (double r : copy) range("interface resistance m²K/W", r, 0, 1e6);
        return advance(seconds, low, high, false, false, copy);
    }

    private PorousFood advance(double seconds, Boundary low, Boundary high, boolean drainLow, boolean drainHigh,
                               double[] contactM2KPerW) {
        return advance(seconds, low, high, drainLow, drainHigh, contactM2KPerW, null);
    }

    /** Use a fresh collector for each attempt. Discard it if the transaction fails. */
    void advanceReportingUpper(double seconds, Boundary low, Boundary high, PorousSolver.UpperFlux upperFlux) {
        advance(seconds, low, high, false, false, null, upperFlux);
    }

    private PorousFood advance(double seconds, Boundary low, Boundary high, boolean drainLow, boolean drainHigh,
                               double[] contactM2KPerW, PorousSolver.UpperFlux upperFlux) {
        range("seconds", seconds, 0, 1e12 - totals.seconds);
        Objects.requireNonNull(low);
        Objects.requireNonNull(high);
        if (grid.kind() != Geometry.Kind.SLAB && (!low.inactive() || drainLow))
            throw new IllegalArgumentException("Radial centre must be insulated and closed");
        if (seconds == 0) return this;
        int count = (int) ceil(seconds / parameters.maxStepSeconds());
        if (count < 1 || count > 10_000_000) throw new IllegalArgumentException("Invalid porous step count");
        var next = copy();
        var solver = new PorousSolver(next, low, high, drainLow, drainHigh).contacts(contactM2KPerW);
        solver.upperFlux = upperFlux;
        for (int i = 0; i < count; i++) solver.step(seconds / count);
        next.totals.seconds += seconds;
        for (Batch b : next.cells) b.seconds += seconds;
        next.validate();
        adopt(next);
        return this;
    }

    void forcedStep(double dt, Boundary low, Boundary high, boolean drainLow, boolean drainHigh,
                    double[] linkW, double[] edgeW) {
        new PorousSolver(this, low, high, drainLow, drainHigh).forces(linkW, edgeW).step(dt);
        totals.seconds += dt;
        for (Batch b : cells) b.seconds += dt;
    }

    void adopt(PorousFood next) {
        cells = next.cells;
        aeration = next.aeration;
        peaks = next.peaks;
        grid = next.grid;
        decomposition = next.decomposition;
        totals = next.totals;
    }

    public MoistureProfile observe() {
        var records = new ArrayList<MoistureProfile.Cell>(cells.length);
        double mass = 0, heat = 0, capacity = 0, water = 0;
        for (int i = 0; i < cells.length; i++) {
            Batch b = cells[i];
            var m = new MoistureLaw(materials.get(i));
            double volume = grid.volumeM3(i), w = b.kg(WATER);
            m.prepare(b, volume, peaks[i], transport);
            m.evaluate(w, b.temperatureC);
            records.add(new MoistureProfile.Cell(grid.centerM(i), volume,
                    transport.conductivity(b, volume), m.liquidD, m.gasD, m.voids, m.activity, m.pressure,
                    m.associated, w - m.associated, m.excess, peaks[i], m.material, b.observe(List.of()), decomposition[i]));
            mass += b.massKg();
            heat += b.heatCapacity() * b.temperatureC;
            capacity += b.heatCapacity();
            water += w;
        }
        return new MoistureProfile(totals.seconds, grid, transport, records, mass, water,
                heat / capacity, totals.balance(mass, heat));
    }

    // GMST owns temperature. A zero-C condensed reference frame reuses GAST's
    // composition/ledger validation without importing its pure-water boiling rule.
    static Batch reference(Batch b) {
        var frame = b.copy();
        frame.temperatureC = frame.surfaceC = 0;
        return frame;
    }

    void validate() {
        double mass = 0, heat = 0;
        for (int i = 0; i < cells.length; i++) {
            Batch b = cells[i];
            Checkpoint.validate(reference(b));
            range("cell temperature", b.temperatureC, 0, 280);
            range("decomposition exposure", decomposition[i], 0, 1);
            range("peak temperature", peaks[i], b.temperatureC, 280);
            if (b.seconds + 1e-8 < totals.seconds || b.iceKg != 0 || b.surfaceC != b.temperatureC
                    || b.skin != 0 || b.massKg() - b.kg(WATER) - b.kg(CO2) < 1e-14)
                throw new IllegalArgumentException("Expected unfrozen porous matrix");
            mass += b.massKg();
            heat += b.temperatureC * b.heatCapacity();
        }
        range("initial average density", totals.initialKg / referenceGrid.volumeM3(), 10 - 1e-9, 3000 + 1e-9);
        if (aerated()) aeration.check();
        totals.validate(mass, heat);
    }

    /** Cumulative outlet and heat measurements on an original material face.
     * Area-time and split drainage start at zero when importing a GMST v1 checkpoint.
     * Use differences on the same trajectory to account for a receiving medium. */
    public record FaceTraffic(double areaSecondsM2, double heatJ, double dripKg, double dripJ) {}

    public FaceTraffic traffic(boolean high) {
        var t = totals;
        return high ? new FaceTraffic(t.highAreaTime, t.highHeat, t.highDrip, t.highDripJ)
                : new FaceTraffic(t.lowAreaTime, t.lowHeat, t.lowDrip, t.lowDripJ);
    }

    /** Cumulative kg of tissue lipid lost to an optional PanPool. Independent of water drip. */
    public double lipidKg() { return totals.lipid; }
    /** Sensible enthalpy in J carried out with tissue lipid, referenced to 0 °C. */
    public double lipidJ() { return totals.lipidJ; }

    public byte[] save() { return MoistureCheckpoint.save(this, false); }

    /** For verifying historical fixed-grid experiments only. Omits all post-0.4 diagnostic state. */
    public byte[] legacyFixedFrame() {
        if (!referenceGrid.facePositionsM().isEmpty()) throw new IllegalStateException("Nonuniform slab needs GMST 5");
        if (aerated() || totals.lipid != 0 || deformation.collapse() != 0 || totals.edge != 0 || totals.link != 0) throw new IllegalStateException("Moving grid cannot be downgraded");
        return MoistureCheckpoint.save(this, true);
    }
    public static PorousFood restore(byte[] data) { return MoistureCheckpoint.read(data); }

    static final class Totals {
        double seconds, initialKg, initialJ, lowHeat, highHeat, evaporated, condensed, steam,
                vaporJ, drip, dripJ, internalVapor, internalLiquid, gasKg, gasJ, conversion, link, edge;

        double lipid, lipidJ;
        double lowAreaTime, highAreaTime, lowDrip, highDrip, lowDripJ, highDripJ;

        Totals copy() {
            var t = new Totals();
            t.seconds = seconds;
            t.initialKg = initialKg;
            t.initialJ = initialJ;
            t.lowHeat = lowHeat;
            t.highHeat = highHeat;
            t.evaporated = evaporated;
            t.condensed = condensed;
            t.steam = steam;
            t.vaporJ = vaporJ;
            t.drip = drip;
            t.dripJ = dripJ;
            t.internalVapor = internalVapor;
            t.internalLiquid = internalLiquid;
            t.gasKg = gasKg;
            t.gasJ = gasJ;
            t.conversion = conversion;
            t.lipid = lipid;
            t.lipidJ = lipidJ;
            t.link = link;
            t.edge = edge;
            t.lowAreaTime = lowAreaTime;
            t.highAreaTime = highAreaTime;
            t.lowDrip = lowDrip;
            t.highDrip = highDrip;
            t.lowDripJ = lowDripJ;
            t.highDripJ = highDripJ;
            return t;
        }

        MoistureProfile.Balance balance(double mass, double heat) {
            return new MoistureProfile.Balance(initialKg, initialJ, lowHeat, highHeat,
                    evaporated, condensed, steam, vaporJ, drip, dripJ, internalVapor, internalLiquid,
                    gasKg, gasJ, conversion, heat, initialKg + condensed - evaporated - drip - gasKg - mass - lipid,
                    initialJ + lowHeat + highHeat + conversion - vaporJ - dripJ - gasJ - heat + link + edge - lipidJ, link, edge, lipid, lipidJ);
        }

        void validate(double mass, double heat) {
            range("seconds", seconds, 0, 1e12);
            range("initialKg", initialKg, 1e-14, 1e9);
            range("lipid kg", lipid, 0, initialKg);
            range("lipid J", lipidJ, 0, 280 * Component.FAT.cp() * lipid + 1e-10);
            range("initialJ", initialJ, 0, 1.2e6 * initialKg);
            range("condensedKg", condensed, 0, 1e12);
            for (double x : new double[]{evaporated, drip, gasKg}) range("outflow", x, 0, initialKg + condensed);
            range("face outlet kg", lowDrip + highDrip, 0, drip + 1e-9 * max(1, drip));
            range("face outlet J", lowDripJ + highDripJ, 0, dripJ + 1e-9 * max(1, dripJ));
            for (double v : new double[]{lowAreaTime, highAreaTime, lowDrip, highDrip, lowDripJ, highDripJ})
                range("face integral", v, 0, 1e24);
            range("steamKg", steam, 0, evaporated + 1e-10);
            range("dripJ", dripJ, 0, 1.2e6 * drip + 1e-9);
            range("gasJ", gasJ, 0, 2.5e5 * gasKg + 1e-9);
            range("vaporJ", vaporJ, -3.2e6 * condensed - 1e-9, 3e6 * evaporated + 1e-9);
            for (double x : new double[]{lowHeat, highHeat, conversion, link, edge}) range("energy", x, -1e24, 1e24);
            for (double x : new double[]{internalLiquid, internalVapor}) range("internal traffic", x, 0, 1e24);
            var b = balance(mass, heat);
            if (!(abs(b.residualKg()) <= initialKg * 1e-9 && abs(b.residualJ()) <= max(1e-9, initialKg * .05)))
                throw new IllegalArgumentException("Porous mass or energy imbalance");
        }
    }
}
