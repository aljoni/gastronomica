package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;
import static org.gastronomica.MoistureLaw.*;

/**
 * Backward Euler in water mass and temperature. Assemble each face once,
 * including the opposite residual/Jacobian contributions to the adjacent row.
 */
final class PorousSolver {
    private static final double CP = Thermal.WATER_CP;
    private static final Environment LOCAL = Environment.insulated();
    private final PorousFood food;
    private Geometry grid;
    private final Node[] nodes;
    private final Boundary low, high;
    private final boolean open, drainLow, drainHigh;
    private final int n;
    private double evacuationM2PerS;
    private boolean towardHigh;
    private double[] contactM2KPerW;

    /** Optional upper-face accounting on accepted steps only. The linearisation
     * uses the incoming cell temperature, even when a failed trial was bisected. */
    @FunctionalInterface
    interface UpperFlux {
        void accepted(double dt, double startC, double heatJ);
    }
    UpperFlux upperFlux;

    PorousSolver contacts(double[] resistances) {
        contactM2KPerW = resistances;
        return this;
    }

    // Only the experimental panel enables this branch. The public GMST state
    // still excludes ice and cannot serialise these columns.
    private FreezeCurve curve;
    PorousSolver freezing(FreezeCurve law) {
        curve = law;
        for (Node s : nodes) s.curve = law;
        return this;
    }

    PorousSolver draining(double ratePerS, boolean highFace) {
        evacuationM2PerS = ratePerS * .002 * .002;
        towardHigh = highFace;
        return this;
    }

    PorousSolver(PorousFood f, Boundary low, Boundary high, boolean dl, boolean dh) {
        food = f;
        grid = f.grid;
        this.low = low;
        this.high = high;
        drainLow = dl;
        drainHigh = dh;
        open = low.transferMPerS() > 0 || high.transferMPerS() > 0;
        n = grid.cells();
        nodes = new Node[n];
        for (int i = 0; i < n; i++) nodes[i] = new Node(f.cells[i], grid.volumeM3(i), f.materials.get(i));
    }

    PorousSolver forces(double[] linkW, double[] edgeW) {
        for (int i = 0; i < n; i++) {
            nodes[i].linkW = linkW[i];
            nodes[i].edgeW = edgeW[i];
        }
        return this;
    }

    void step(double dt) {
        if (!solve(dt)) {
            if (dt < 1e-5) throw new IllegalArgumentException("Porous solver failed. Check fluxes and phase range");
            step(dt * .5);
            step(dt * .5);
            return;
        }
        for (int i = 0; i < n; i++) commit(i, dt);
        // Material-coordinate splitting. No cell crosses another and no extensive field
        // is rescaled. A rejected solve never changes a geometry or a dose.
        if (food.aerated() || food.deformation.collapse() > 0) {
            grid = food.grid = food.aerated()
                    ? food.aeration.update(food.referenceGrid, food.cells)
                    : food.deformation.update(food.referenceGrid, food.initialWater, food.cells);
            for (int i = 0; i < n; i++) nodes[i].volume = grid.volumeM3(i);
        }
    }

    private boolean solve(double dt) {
        for (int i = 0; i < n; i++) {
            Node s = nodes[i];
            s.t = s.b.temperatureC;
            s.w = s.b.kg(WATER);
            s.c = s.b.heatCapacity();
            s.extraJ = dt * (s.linkW + s.edgeW);
            s.k = curve == null ? food.transport.conductivity(s.b, s.volume)
                    : curve.conductivity(s.b, s.volume, food.transport);
            s.m.prepare(s.b, s.volume, food.peaks[i], food.transport);
            if (curve != null && s.t < 0) {
                // Close water paths at subzero start-of-step. Preserve conduction.
                s.m.liquidD = s.m.gasD = s.m.hydraulic = 0;
            }
            if (i > 0) {
                Node a = nodes[i - 1];
                if (food.aerated() || food.deformation.collapse() > 0
                        || !grid.facePositionsM().isEmpty() || contactM2KPerW != null) {
                    // Resistances of two nonuniform half-cells in series.
                    double left = .5 * grid.widthM(i - 1), right = .5 * grid.widthM(i);
                    double areaTime = dt * grid.areaM2(i);
                    a.heatG = contactM2KPerW == null
                            ? conductance(areaTime, left, a.k, right, s.k)
                            : areaTime / (left / a.k + contactM2KPerW[i - 1] + right / s.k);
                    a.liquidG = conductance(areaTime, left, a.m.liquidD * a.m.solute / a.volume,
                            right, s.m.liquidD * s.m.solute / s.volume);
                    a.pressureG = conductance(areaTime, left, a.m.hydraulic, right, s.m.hydraulic);
                    a.vaporG = conductance(areaTime, left, a.m.gasD, right, s.m.gasD)
                            / (RV * (273.15 + .5 * (a.t + s.t)));
                    continue;
                }
                double g = dt * grid.areaM2(i) / grid.spacingM();
                a.heatG = g * harmonic(a.k, s.k);
                a.liquidG = g * harmonic(a.m.liquidD * a.m.solute / a.volume, s.m.liquidD * s.m.solute / s.volume);
                a.pressureG = g * harmonic(a.m.hydraulic, s.m.hydraulic);
                a.vaporG = g * harmonic(a.m.gasD, s.m.gasD) / (RV * (273.15 + .5 * (a.t + s.t)));
            }
        }
        nodes[0].film(low, dt * grid.areaM2(0), grid.widthM(0), drainLow);
        nodes[n - 1].film(high, dt * grid.areaM2(n), grid.widthM(n - 1), drainHigh);
        for (int pass = 0; pass < 30; pass++) {
            for (Node s : nodes) s.storage();
            for (int i = 1; i < n; i++) face(nodes[i - 1], nodes[i]);
            nodes[0].exchange(low);
            nodes[n - 1].exchange(high);
            boolean done = true;
            for (Node s : nodes) {
                if (open) s.vent();
                if (abs(s.mass) > 2e-14 * (s.m.dry + s.w) || abs(s.energy) > 2e-11 * s.c)
                    done = false;
            }
            if (done) return true;
            eliminate();
            double factor = 1;
            for (Node s : nodes) {
                if (s.dw < -s.w) factor = min(factor, .95 * s.w / -s.dw);
                if (!Double.isFinite(s.dw + s.dt)) return false;
            }
            if (factor < 1e-10) return false;
            for (Node s : nodes) {
                // Use enthalpy coordinates across the steep phase interval. The
                // linearised system above solves for a tangent temperature increment.
                if (curve != null && (s.t < curve.onset() || s.t + factor*s.dt < curve.onset())) {
                    double h = curve.energy(s.b,s.w,s.t) + factor * (s.dt*curve.dT(s.b,s.w,s.t)
                            + s.dw*curve.dW(s.b,s.w,s.t));
                    s.t = curve.temperature(s.b, s.w + factor*s.dw, h);
                } else s.t += factor * s.dt;
                s.w += factor * s.dw;
                if (!Double.isFinite(s.t) || s.t < (curve == null ? -20 : -50) || s.t > 350) return false;
            }
        }
        return false;
    }

    private static void face(Node a, Node b) {
        var p = a.m;
        var q = b.m;
        double l = a.liquidG * (p.x - q.x) + a.pressureG * (p.drive - q.drive);
        double v = a.vaporG * (p.pressure - q.pressure);
        a.liquid = l;
        a.vapor = v;
        double hl = CP * (l >= 0 ? a.t : b.t);
        double hv = vaporH(v >= 0 ? a.t : b.t);
        double heat = a.heatG * (a.t - b.t) + hl * l + hv * v;
        a.mass += l + v;
        b.mass -= l + v;
        a.energy += heat;
        b.energy -= heat;
        double dl = a.liquidG * p.dx + a.pressureG * p.derivative;
        double dv = a.vaporG * p.dpdw, dt = a.vaporG * p.dpdt;
        double h = a.heatG + CP * max(0, l) + 1735 * max(0, v) + hv * dt;
        a.diag.add(dl + dv, dt, dl * hl + dv * hv, h);
        b.left.add(-dl - dv, -dt, -dl * hl - dv * hv, -h);
        dl = a.liquidG * q.dx + a.pressureG * q.derivative;
        dv = a.vaporG * q.dpdw;
        dt = a.vaporG * q.dpdt;
        h = a.heatG + CP * max(0, -l) + 1735 * max(0, -v) + hv * dt;
        b.diag.add(dl + dv, dt, dl * hl + dv * hv, h);
        a.right.add(-dl - dv, -dt, -dl * hl - dv * hv, -h);
    }

    /** Block Thomas elimination, two rows per cell. */
    private void eliminate() {
        Node last = null;
        for (Node s : nodes) {
            var d = s.diag;
            var r = s.right;
            double x = -s.mass, y = -s.energy;
            if (last != null) {
                var l = s.left;
                var u = last.right;
                d.add(-l.a*u.a - l.b*u.c, -l.a*u.b - l.b*u.d, -l.c*u.a - l.d*u.c, -l.c*u.b - l.d*u.d);
                x -= l.a * last.dw + l.b * last.dt;
                y -= l.c * last.dw + l.d * last.dt;
            }
            double det = d.a*d.d - d.b*d.c;
            s.dw = (d.d*x - d.b*y) / det;
            s.dt = (d.a*y - d.c*x) / det;
            r.set((d.d*r.a - d.b*r.c) / det, (d.d*r.b - d.b*r.d) / det,
                    (d.a*r.c - d.c*r.a) / det, (d.a*r.d - d.c*r.b) / det);
            last = s;
        }
        for (int i = n - 2; i >= 0; i--) {
            var s = nodes[i];
            var r = s.right;
            s.dw -= r.a * last.dw + r.b * last.dt;
            s.dt -= r.c * last.dw + r.d * last.dt;
            last = s;
        }
    }

    private void commit(int i, double dt) {
        Node s = nodes[i];
        Batch b = s.b;
        double t = s.t;
        if (abs(t) < 1e-12) t = 0;
        Checks.range("porous °C", t, curve == null ? 0 : -40, 280);
        if (!open && s.m.pressure > ATM + .01)
            throw new IllegalArgumentException("Supersaturated cell needs an open atmospheric vent");
        var a = food.totals;
        a.link += s.linkW * dt;
        a.edge += s.edgeW * dt;
        if (i == 0) {
            a.lowHeat += s.heat;
            a.lowAreaTime += dt * grid.areaM2(0);
            a.lowDrip += s.drip;
            a.lowDripJ += s.drip * CP * t;
        }
        if (i == n - 1) {
            double before = a.highHeat;
            a.highHeat += s.heat;
            if (upperFlux != null) upperFlux.accepted(dt, b.temperatureC, a.highHeat - before);
            a.highAreaTime += dt * grid.areaM2(n);
            a.highDrip += s.drip;
            a.highDripJ += s.drip * CP * t;
        }
        a.internalVapor += abs(s.vapor);
        a.internalLiquid += abs(s.liquid);
        double out = max(0, s.evap) + s.steam;
        double in = max(0, -s.evap);
        double exported = out * vaporH(t);
        a.steam += s.steam;
        a.evaporated += out;
        a.condensed += in;
        a.vaporJ += exported - in * vaporH(i == 0 ? low.airC() : high.airC());
        a.drip += s.drip;
        a.dripJ += s.drip * CP * t;
        double old = curve == null ? s.c * b.temperatureC : b.enthalpy();
        double migration = s.w - b.kg(WATER) + out + s.drip - in;
        b.inputKg += in + max(0, migration);
        b.drainedKg += s.drip + max(0, -migration);
        b.evaporatedKg += out;
        b.vaporEnthalpyJ += exported;
        b.setKg(WATER, s.w);
        if (curve != null) b.iceKg = curve.ice(b, s.w, t);
        b.temperatureC = b.surfaceC = t;
        food.peaks[i] = max(food.peaks[i], t);
        double heated = curve == null ? b.heatCapacity() * t : b.enthalpy();
        b.heatJ += heated + exported - old;
        Structure.limitDispersion(b);
        if (curve != null && t <= 0) return;
        if (evacuationM2PerS > 0 && b.denatured > 0 && b.kg(FAT) > 0) {
            // Mean first passage from material centre to the gravity-side outlet.
            // The other end reflects. This is an effective path, not cell advection.
            double length = grid.lengthM();
            double z = towardHigh ? length - grid.centerM(i) : grid.centerM(i);
            double rate = evacuationM2PerS * b.denatured / (z * (length - .5 * z));
            double available = b.liquidFatKg() * (1 - b.dispersed);
            // Preserve emulsifier claims on the host constituents.
            double free = min(b.kg(FAT), max(0, b.kg(FAT) + b.kg(PROTEIN) - b.emulsifierKg));
            double lost = min(free, -available * expm1(-rate * dt));
            if (lost > 0) {
                double dispersedKg = b.kg(FAT) * b.dispersed;
                b.setKg(FAT, b.kg(FAT) - lost);
                b.dispersed = b.kg(FAT) == 0 ? 0 : min(1, dispersedKg / b.kg(FAT));
                b.skimmedKg += lost;
                a.lipid += lost;
                a.lipidJ += lost * FAT.cp() * t;
                heated = b.heatCapacity() * t;
            }
        }
        if (!food.transport.transformations()) {
            if (evacuationM2PerS > 0 && t > 99.97) equilibrateAfterReactions(s, food.peaks[i]);
            return;
        }
        food.decomposition[i] = MaterialState.advance(food.decomposition[i], b, dt, s.m.activity);
        Structure.step(b, Action.REST, 0, dt);
        double before = b.kg(CO2);
        if (b.yeastKg > 0 || b.susceptibleKg > 0) Chemistry.ferment(b, dt, food.parameters.fermentationScale());
        Chemistry.surface(b, LOCAL, 0, 0, dt, food.parameters);
        a.conversion += b.heatCapacity() * t - heated;
        double prior = b.ventedKg;
        GasRetention.vent(b, b.kg(CO2) - before, 0, dt);
        double vented = b.ventedKg - prior;
        a.gasKg += vented;
        a.gasJ += vented * CO2.cp() * t;
        if (t > 99.97) equilibrateAfterReactions(s, food.peaks[i]);
    }

    // Reaction splitting can remove solutes in hot cells. Recheck the same
    // atmospheric constraint, with no new heater input or film exchange.
    private void equilibrateAfterReactions(Node s, double peak) {
        Batch b = s.b;
        var m = s.m;
        double w = b.kg(WATER), t = b.temperatureC;
        m.prepare(b, s.volume, peak, food.transport);
        m.evaluate(w, t);
        if (m.pressure <= ATM + 1e-7) return;
        if (!open) throw new IllegalArgumentException("Reactive steam release needs an open vent");
        double capacity = b.heatCapacity(), latent = vaporH(t) - CP * t;
        double lo = 0, hi = w;
        // Solve (C - cp dm) T' + hv(T') dm = C T and p(W-dm,T') = ATM.
        // A trial below the boiling point is already on the low-pressure side.
        for (int i = 0; i < 54; i++) {
            double dm = .5 * (lo + hi);
            double trial = t - dm * latent / (capacity - (CP - 1735) * dm);
            if (trial < 99) {
                hi = dm;
                continue;
            }
            m.evaluate(w - dm, trial);
            if (m.pressure > ATM) lo = dm;
            else hi = dm;
        }
        b.temperatureC = b.surfaceC = t - hi * latent / (capacity - (CP - 1735) * hi);
        b.setKg(WATER, w - hi);
        Structure.limitDispersion(b);
        double exported = hi * vaporH(b.temperatureC);
        b.evaporatedKg += hi;
        b.vaporEnthalpyJ += exported;
        food.totals.evaporated += hi;
        food.totals.steam += hi;
        food.totals.vaporJ += exported;
    }

    static double conductance(double areaTime, double dxA, double kA, double dxB, double kB) {
        return kA > 0 && kB > 0 ? areaTime / (dxA / kA + dxB / kB) : 0;
    }

    private static double harmonic(double a, double b) {
        return a + b > 0 ? 2 * a * b / (a + b) : 0;
    }

    private static final class Block {
        double a, b, c, d;
        void set(double x, double y, double z, double w) { a = x; b = y; c = z; d = w; }
        void add(double x, double y, double z, double w) { a += x; b += y; c += z; d += w; }

        // Substitute steam = -mass into the energy equation.
        void removeSteam(double hv) {
            c -= a * hv;
            d -= b * hv;
            a = b = 0;
        }
    }

    private static final class Node {
        FreezeCurve curve;
        final Batch b;
        final MoistureLaw m;
        double volume, linkW, edgeW, extraJ;
        final Block left = new Block(), diag = new Block(), right = new Block();
        double t, w, c, k, dw, dt, mass, energy;
        double liquidG, pressureG, vaporG, heatG, film, forcing, external, drain;
        double heat, drip, evap, steam, liquid, vapor;

        Node(Batch b, double volume, MoistureMaterial material) {
            this.b = b;
            this.volume = volume;
            m = new MoistureLaw(material);
        }

        void film(Boundary f, double scale, double dx, boolean enabled) {
            double rad = ThermalProbe.radiation(f, t);
            double h = f.convectionWPerM2K();
            double gain = scale / (1 + (h + rad) * dx / (2 * k));
            external = gain * (h + rad);
            forcing = gain * (h * f.airC() + rad * f.radiantC() + f.fluxWPerM2());
            film = scale * f.transferMPerS() / (RV * (f.airC() + 273.15));
            if (curve != null && t < 0) film = 0;
            drain = enabled ? scale * m.hydraulic * 2 / dx : 0;
        }

        void storage() {
            if (curve != null && t < 0) {
                m.evaluate(w, 0);
                m.dpdt = 0; // subzero extension capped at the liquid endpoint
            } else m.evaluate(w, t);
            steam = 0;
            mass = w - b.kg(WATER);
            energy = c * (t - b.temperatureC) + CP * t * mass - extraJ;
            left.set(0, 0, 0, 0);
            right.set(0, 0, 0, 0);
            if (curve == null) diag.set(1, 0, CP * t, c + CP * mass);
            else {
                energy = curve.energy(b,w,t) - b.enthalpy() - extraJ;
                diag.set(1, 0, curve.dW(b,w,t), curve.dT(b,w,t));
            }
        }

        void exchange(Boundary f) {
            heat = forcing - external * t;
            evap = film * (m.pressure - f.vaporPa());
            drip = drain * m.drive;
            double h = vaporH(evap >= 0 ? t : f.airC());
            mass += evap + drip;
            energy += evap * h + drip * CP * t - heat;
            double dl = drain * m.derivative, dv = film * m.dpdw, ds = film * m.dpdt;
            diag.add(dl + dv, ds, dl * CP * t + dv * h, external + CP * drip + 1735 * max(0, evap) + ds * h);
        }

        // Complementarity: positive steam requires p=ATM. A dry, hot
        // material can remain below ATM at temperatures above 100 C.
        void vent() {
            double scale = m.dry / ATM;
            double saturation = (m.pressure - ATM) * scale;
            if (saturation <= mass) return;
            steam = -mass;
            double h = vaporH(t);
            energy += steam * h;
            left.removeSteam(h);
            right.removeSteam(h);
            diag.removeSteam(h);
            diag.add(m.dpdw * scale, m.dpdt * scale, 0, 1735 * steam);
            mass = saturation;
        }
    }
}
