package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;

/** Constitutive law separated from geometry, flux assembly and time integration. */
final class MoistureLaw {
    static final double ATM = 101325, RV = 461.5;
    final MoistureMaterial material;
    double dry, sites, solute, voids, gasD, liquidD, hydraulic, capacity;
    double x, dx, activity, associated, pressure, dpdw, dpdt, excess, drive, derivative;

    MoistureLaw(MoistureMaterial m) { material = m; }

    void prepare(Batch b, double volume, double peak, Transport model) {
        var m = material;
        double w = b.kg(WATER);
        dry = b.massKg() - w - b.kg(CO2);
        double protein = b.kg(PROTEIN), fat = b.kg(FAT);
        sites = m.proteinSites() * protein + m.fibreSites() * b.kg(FIBRE)
                + (m.starchSites() + (m.gelSites() - m.starchSites()) * b.gelatinized) * b.kg(STARCH);
        solute = dry * m.matrixSolubility() + .018015 * (1.8 * b.kg(SALT) / .05844
                + b.kg(GLUCOSE) / .18016 + (b.kg(SUCROSE) + b.kg(LACTOSE)) / .3423 + b.kg(ETHANOL) / .04607);
        voids = clamp(1 - (w / 997 + protein / 1330 + fat / 925 + (dry - protein - fat) / 1550) / volume, 0, 1);
        gasD = m.gasConnectivity() * 2.5e-5 * pow((273.15 + b.temperatureC) / 298.15, 1.8) * voids * sqrt(voids);
        liquidD = model.diffusion(b.temperatureC);
        capacity = m.wetCapacity() - m.capacityDrop() / (1 + exp(-m.slopePerK() * (peak - m.midpointC())));
        hydraulic = 997 * m.permeabilityM2() * m.modulusPa() / .0005;
    }

    void evaluate(double w, double t) {
        // W = S x + M B x / (1 + (1+B)x), x = a/(1-a). Stable positive quadratic root.
        double b = material.affinity(), h = 1 + b;
        double q = solute + sites * b - w * h;
        double r = sqrt(q * q + 4 * solute * h * w);
        x = q >= 0 ? 2 * w / (q + r) : (r - q) / (2 * solute * h);
        double u = 1 + h * x;
        dx = 1 / (solute + sites * b / (u * u));
        activity = x / (1 + x);
        associated = min(w, sites * b * x / u);
        double sat = saturation(t);
        pressure = sat * activity;
        dpdw = sat * dx / ((1 + x) * (1 + x));
        dpdt *= activity;
        excess = drive = derivative = 0;
        if (hydraulic == 0) return;
        double threshold = dry * capacity / (1 - capacity);
        double wet = w + dry;
        if (w > threshold) {
            excess = min(w - associated, w - threshold);
            // Limit the pressure head if site loading dominates.
            if (threshold >= associated) {
                drive = w / wet - capacity;
                derivative = dry / (wet * wet);
            } else {
                drive = excess * (1 - capacity) / wet;
                derivative = (solute * dx * (1 - capacity) - drive) / wet;
            }
        }
    }

    // IAPWS saturation curve. Also form the analytical derivative for Newton iteration.
    private double saturation(double t) {
        double k = 273.15 + t, z = 1 - k / 647.096;
        double y = sqrt(z), z2 = z * z, z3 = z * z2;
        double b = 1.84408259 * y, c = -11.7866497 * z2, d = 22.6807411 * z2 * y;
        double e = -15.9618719 * z3, f = 1.80122502 * z3 * z3 * y;
        double exponent = 647.096 / k * z * (-7.85951783 + b + c + d + e + f);
        double p = 22.064e6 * exp(exponent);
        dpdt = -p / k * (exponent - 7.85951783 + 1.5*b + 3*c + 3.5*d + 4*e + 7.5*f);
        return p;
    }

    static double vaporH(double t) { return 2674400 + 1735 * (t - 100); }
}
