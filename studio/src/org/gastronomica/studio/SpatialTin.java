package org.gastronomica.studio;

import org.gastronomica.Boundary;
import org.gastronomica.CellularSlab;
import org.gastronomica.Ingredients;
import org.gastronomica.Kitchen;
import org.gastronomica.Mixture;
import org.gastronomica.MoistureMaterial;
import org.gastronomica.Transport;

/** A fresh cylindrical admission. The only changing state lives in Kitchen. */
final class SpatialTin {
    private SpatialTin() {}
    static final String OWNER = "Tin";
    static final double RADIUS_MM = 32, RIM_MM = 30;
    static final int LAYERS = 12, HZ = 4;
    static final int FINE_LAYERS = 24, FINE_HZ = 8;
    static final int MAX_SECONDS = 900;

    static Kitchen.Exposure climate(int target) {
        if (target < 20 || target > 200)
            throw new IllegalArgumentException("Choose a tin exposure from 20 to 200 °C");
        var air = Boundary.air(target, 12, 0.9, 0.012, 1200);
        return new Kitchen.Exposure(new CellularSlab.Forcing(air, target, 0.14));
    }

    private static void input(Mixture mix, String id, double grams, double celsius) {
        if (grams == 0) return;
        if (!(grams >= 1 && grams <= 60))
            throw new IllegalArgumentException("Tin inputs must be zero or at least 1 g");
        mix.add(Ingredients.builtIn().get(id), grams / 1000, celsius);
    }

    static Kitchen.Deform admission(double flour, double water, double egg, double celsius) {
        return admission(flour, water, egg, celsius, LAYERS, HZ);
    }

    static Kitchen.Deform admission(double flour, double water, double egg, double celsius,
                                    int layers, int hz) {
        if (!((layers == LAYERS && hz == HZ) || (layers == FINE_LAYERS && hz == FINE_HZ)))
            throw new IllegalArgumentException("Choose 12 layers at 4 Hz or 24 layers at 8 Hz");
        if (!(celsius >= 10 && celsius <= 30))
            throw new IllegalArgumentException("Choose a tin starting temperature from 10 to 30 °C");
        double total = flour + water + egg;
        if (!(total >= 30 && total <= 60 && flour + egg >= 10))
            throw new IllegalArgumentException("Use 30–60 g total including at least 10 g of flour and egg combined");
        var mix = new Mixture();
        input(mix, "flour", flour, celsius);
        input(mix, "water", water, celsius);
        input(mix, "egg", egg, celsius);
        double r = RADIUS_MM / 1000;
        var vessel = new CellularSlab.Vessel(Math.PI * r * r, 2 * Math.PI * r, RIM_MM / 1000,
                21, 100, 25, 0.008, 0.85);
        var law = new CellularSlab.Network(20, 15000, 5, 0.016, 1500, 50, 0.01);
        var slab = new CellularSlab(mix, vessel, celsius, layers, 0.035, law,
                Transport.defaults(), MoistureMaterial.defaults());
        return new Kitchen.Deform(OWNER, new Kitchen.Packet(slab.save()), hz, climate(20));
    }
}
