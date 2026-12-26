package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;

/**
 * Cell-centred finite volumes. One implicit moisture solve and an implicit heat
 * solve with local phase constraints. Only this operator exchanges water or heat.
 */
final class SpatialSolver {
    private static final double CP = Thermal.WATER_CP;
    private static final double LATENT = Thermal.latentHeatJPerKg(100);
    private static final Environment LOCAL = Environment.insulated();
    private final SpatialFood food;
    private final Geometry grid;
    private final int n;
    private final Boundary low, high;
    private final boolean canVent;
    private final Node[] nodes;
    private final double[] lower, diagonal, upper, rhs;

    SpatialSolver(SpatialFood food, Boundary low, Boundary high) {
        this.food = food;
        this.low = low;
        this.high = high;
        canVent = low.transferMPerS() > 0 || high.transferMPerS() > 0;
        grid = food.geometry;
        n = grid.cells();
        lower = new double[n];
        diagonal = new double[n];
        upper = new double[n];
        rhs = new double[n];
        nodes = new Node[n];
        for (int i = 0; i < n; i++) nodes[i] = new Node(food.cells[i], grid.volumeM3(i));
    }

    void step(double dt) {
        // Failed iterations have not touched the material. Retry with a smaller interval.
        if (!solve(dt)) {
            if (dt < 1e-5) throw new IllegalArgumentException("Phase solver did not converge. Check boundary fluxes");
            step(dt * .5);
            step(dt * .5);
            return;
        }
        for (int i = 0; i < n; i++) commit(i, dt);
    }

    private boolean solve(double dt) {
        for (int i = 0; i < n; i++) {
            Node s = nodes[i];
            Batch b = s.b;
            s.t = b.temperatureC;
            s.k = food.transport.conductivity(b, s.volume);
            s.dry = b.massKg() - b.kg(WATER) - b.kg(CO2);
            s.permeability = food.transport.diffusion(s.t) * s.dry / s.volume;
            s.capacity = b.heatCapacity();
            s.left = s.right = 0;
            s.film = s.external = s.forcing = 0;
            diagonal[i] = s.dry;
            rhs[i] = b.kg(WATER);
        }

        // Harmonic interface conductances, multiplied by the time interval.
        for (int i = 1; i < n; i++) {
            Node a = nodes[i - 1], b = nodes[i];
            double geometry = dt * grid.areaM2(i) / grid.spacingM();
            a.right = b.left = geometry * harmonic(a.k, b.k);
            double flow = geometry * harmonic(a.permeability, b.permeability);
            lower[i] = upper[i - 1] = -flow;
            diagonal[i - 1] += flow;
            diagonal[i] += flow;
        }
        tridiagonal();
        for (int i = 0; i < n; i++) {
            Node s = nodes[i];
            s.water = food.transport.diffusivity60M2PerS() == 0 ? s.b.kg(WATER) : s.dry * rhs[i];
            if (i == 0) continue;
            Node a = nodes[i - 1];
            double mass = dt * grid.areaM2(i) / grid.spacingM()
                    * harmonic(a.permeability, s.permeability) * (rhs[i - 1] - rhs[i]);
            // Water crossing the face transports its upstream endpoint enthalpy.
            a.right += max(0, -mass) * CP;
            s.left += max(0, mass) * CP;
        }
        nodes[0].boundary(low, dt * grid.areaM2(0), grid.spacingM());
        nodes[n - 1].boundary(high, dt * grid.areaM2(n), grid.spacingM());
        for (Node s : nodes) {
            s.weight = s.capacity + s.left + s.right + s.external;
            s.base = s.capacity * s.t + s.forcing;
        }

        // Solve T_i = response_i((base + sum(g_ij T_j)) / weight).
        // On the boiling plateau dT/dy = 0, a regular row of the Newton matrix.
        for (int iter = 0; iter < 24; iter++) {
            double worst = 0;
            for (int i = 0; i < n; i++) {
                Node s = nodes[i];
                double heat = s.base;
                if (i > 0) heat += s.left * nodes[i - 1].t;
                if (i + 1 < n) heat += s.right * nodes[i + 1].t;
                double answer = s.response(heat / s.weight);
                double error = answer - s.t;
                worst = max(worst, abs(error));
                lower[i] = -s.slope * s.left / s.weight;
                upper[i] = -s.slope * s.right / s.weight;
                diagonal[i] = 1;
                rhs[i] = error;
            }
            if (worst <= 2e-11) {
                for (int i = 0; i < n; i++) nodes[i].t += rhs[i];
                return true;
            }
            tridiagonal();
            for (int i = 0; i < n; i++) nodes[i].t += rhs[i];
        }
        return false;
    }

    private void commit(int i, double dt) {
        Node s = nodes[i];
        double t = s.t;
        Checks.range("spatial temperature °C", t, 0, 350);
        if (s.boil > 0 && !canVent) throw new IllegalArgumentException("Boiling needs an open steam path");
        Batch b = s.b;
        var a = food.totals;
        double exchange = s.forcing - s.external * t;
        if (i == 0) {
            a.lowHeat += exchange;
            a.lowEvap += s.evap;
        }
        if (i == n - 1) {
            a.highHeat += exchange;
            a.highEvap += s.evap;
        }
        a.boiled += s.boil;
        double lost = min(s.water, s.evap + s.boil);
        double exit = min(100, t);
        double carried = lost * (CP * exit + Thermal.latentHeatJPerKg(exit));
        a.vaporJ += carried;
        double previous = b.heatCapacity() * b.temperatureC;
        // The local GAST ledger counts net water inflow as input and net outflow
        // as drainage. A transfer never erases the original material endowment.
        double migration = s.water - b.kg(WATER);
        if (migration > 0) b.inputKg += migration;
        else b.drainedKg -= migration;
        b.evaporatedKg += lost;
        b.vaporEnthalpyJ += carried;
        b.setKg(WATER, t > 100 ? 0 : s.water - lost);
        b.temperatureC = b.surfaceC = t;
        double heated = b.heatCapacity() * t;
        b.heatJ += heated + carried - previous;
        Structure.limitDispersion(b);

        if (!food.transport.transformations()) return;
        Structure.step(b, Action.REST, 0, dt);
        double before = b.kg(CO2);
        if (b.yeastKg > 0 || b.susceptibleKg > 0) Chemistry.ferment(b, dt, food.parameters.fermentationScale());
        // Zero skin history, zero proxy drying and zero bulk conductance give local T and activity.
        Chemistry.surface(b, LOCAL, 0, 0, dt, food.parameters);
        a.conversion += b.heatCapacity() * t - heated;
        double prior = b.ventedKg;
        GasRetention.vent(b, b.kg(CO2) - before, 0, dt);
        double vented = b.ventedKg - prior;
        a.gasKg += vented;
        a.gasJ += vented * CO2.cp() * t;
    }

    private static double harmonic(double a, double b) {
        return a + b > 0 ? 2 * a * b / (a + b) : 0;
    }

    // Thomas elimination in place. The two implicit systems are diagonally dominant.
    private void tridiagonal() {
        for (int i = 1; i < n; i++) {
            double factor = lower[i] / diagonal[i - 1];
            diagonal[i] -= factor * upper[i - 1];
            rhs[i] -= factor * rhs[i - 1];
        }
        rhs[n - 1] /= diagonal[n - 1];
        for (int i = n - 2; i >= 0; i--) rhs[i] = (rhs[i] - upper[i] * rhs[i + 1]) / diagonal[i];
    }

    private static final class Node {
        final Batch b;
        final double volume;
        double k, t, dry, permeability, capacity, water;
        double left, right, base, weight, external, forcing, film, activity, vapor;
        double slope, evap, boil;

        Node(Batch b, double volume) {
            this.b = b;
            this.volume = volume;
        }

        void boundary(Boundary face, double areaTime, double dx) {
            double wall = face.radiantC() + 273.15;
            double surface = t + 273.15;
            double radiation = face.emissivity() * 5.670374419e-8 * (wall + surface)
                    * (wall * wall + surface * surface);
            double h = face.convectionWPerM2K();
            double gain = areaTime / (1 + (h + radiation) * dx / (2 * k));
            external = gain * (h + radiation);
            forcing = gain * (h * face.airC() + radiation * face.radiantC() + face.fluxWPerM2());
            film = areaTime * face.transferMPerS() / (461.5 * (face.airC() + 273.15));
            vapor = face.vaporPa();
            if (film > 0) {
                double old = b.kg(WATER);
                b.setKg(WATER, water);
                activity = b.activity();
                b.setKg(WATER, old);
            }
        }

        private double demand(double c) {
            return min(water, film * max(0, activity * Thermal.saturationPa(c) - vapor));
        }

        double response(double y) {
            // A convex combination of identical endpoints can differ by several ulps.
            if (abs(y - 100) <= 8 * ulp(100.0)) y = 100;
            if (abs(y - 350) <= 8 * ulp(350.0)) y = 350;
            evap = boil = 0;
            slope = 1;
            if (water == 0 || (film == 0 && y < 100)) return y;
            double available = (y - 100) * weight;
            if (available >= 0) {
                double filmLimit = film == 0 ? 0 : demand(100);
                if (available >= LATENT * water) {
                    evap = filmLimit;
                    boil = water - evap;
                    slope = weight / (weight - water * CP);
                    return 100 + (available - water * LATENT) / (weight - water * CP);
                }
                if (available >= LATENT * filmLimit) {
                    evap = filmLimit;
                    boil = max(0, available / LATENT - evap);
                    slope = 0;
                    return 100;
                }
            }
            if (film == 0 || demand(min(y, 100)) == 0) return y;
            // Local monotone balance: sensible energy + evaporation at the endpoint.
            // Bracket Newton at kinks (dry-out, zero vapour deficit).
            if (y * weight <= demand(0) * Thermal.latentHeatJPerKg(0)) {
                evap = max(0, y * weight / Thermal.latentHeatJPerKg(0));
                slope = 0;
                return 0;
            }
            double lo = 0, hi = min(y, 100);
            double c = hi;
            for (int pass = 0; pass < 56; pass++) {
                double p = activity * Thermal.saturationPa(c);
                double latent = Thermal.latentHeatJPerKg(c);
                double delta = 257.14 + c;
                double dp = p * (18.678 * 257.14 - c * (514.28 + c) / 234.5) / (delta * delta);
                evap = min(water, film * max(0, p - vapor));
                double derivative = weight - 2445 * evap + (evap > 0 && evap < water ? film * dp * latent : 0);
                slope = weight / derivative;
                double mismatch = (c - y) * weight + evap * latent;
                if (abs(mismatch) < weight * 1e-12 || hi - lo < 1e-12) return c;
                if (mismatch > 0) hi = c;
                else lo = c;
                c -= mismatch / derivative;
                if (!(c > lo && c < hi)) c = .5 * (lo + hi);
            }
            throw new IllegalArgumentException("Evaporative boundary did not converge");
        }
    }
}
