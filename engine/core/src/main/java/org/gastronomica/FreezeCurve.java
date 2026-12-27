package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;

/** Equilibrium freezing depression (Miles). Experimental, no supercooling or hysteresis. */
record FreezeCurve(double onset, double boundPerProtein) {
    static final double L = Thermal.FUSION;
    private static final double DC = Thermal.WATER_CP - Thermal.ICE_CP;

    FreezeCurve {
        Checks.range("onset °C", onset, -10, -.1);
        Checks.range("non-freezing water per protein", boundPerProtein, 0, 1);
    }
    double free(Batch b, double w) { return max(0, w - boundPerProtein * b.kg(PROTEIN)); }
    double ice(Batch b, double w, double t) {
        return t < onset ? free(b, w) * (1 - onset / t) : 0;
    }
    double energy(Batch b, double w, double t) {
        return Thermal.enthalpyJ(w, b.dryCapacity(), t, ice(b,w,t));
    }
    double dT(Batch b, double w, double t) {
        double c = b.dryCapacity() + w * Thermal.WATER_CP;
        return t < onset ? c - free(b,w) * (DC + onset * L / (t*t)) : c;
    }
    double dW(Batch b, double w, double t) {
        return Thermal.WATER_CP * t - (t < onset && free(b,w)>0 ? (1-onset/t)*(L+DC*t) : 0);
    }

    // Invert H = A*T + B + C/T. Use the negative root and avoid cancellation.
    double temperature(Batch b, double w, double h) {
        double cap = b.dryCapacity() + w*Thermal.WATER_CP;
        if (h >= cap*onset) return h/cap;
        double m = free(b,w);
        double a = cap - m*DC, c = m*L*onset, p = h - m*(DC*onset-L);
        double r = sqrt(p*p-4*a*c);
        return p > 0 ? 2*c/(p+r) : (p-r)/(2*a);
    }
    double conductivity(Batch b, double volume, Transport model) {
        double k = model.conductivity(b,volume);
        if (b.iceKg <= 0 || model.conductivityWPerMK()>0) return k;
        // Interpolate frozen path contribution between warm effective k and pure ice.
        // Condensed-volume share approximated in the reference water volume.
        double t = b.temperatureC;
        double ki = 2.2196 - .0062489*t + .00010154*t*t;
        return k + min(1, b.iceKg/(997*volume))*(ki-k);
    }
}
