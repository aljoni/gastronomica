package org.gastronomica.layered;

import org.gastronomica.Boundary;
import org.gastronomica.Geometry;
import org.gastronomica.Deformation;
import org.gastronomica.Mixture;
import org.gastronomica.MoistureMaterial;
import org.gastronomica.MoistureProfile;
import org.gastronomica.Oven;
import org.gastronomica.PorousFood;
import org.gastronomica.Transport;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Nonuniform slab of previously processed materials on a finite-capacity base.
 * One-dimensional, fixed footprint, uniform lateral spread. The upper face exchanges
 * heat and vapour. The lower face exchanges heat with the impermeable base.
 * Single owner. Each advancement commits the food and base together.
 */
public final class LayeredOven {
    /** Label is metadata only. Thickness and load are totals before subdivision. */
    public record Layer(String id, Mixture load, double thicknessM, int cells) {
        public Layer {
            Objects.requireNonNull(load);
            if (id == null || id.isBlank() || cells < 1 || cells > 512
                    || !(thicknessM >= cells * 1e-5 && thicknessM <= 2))
                throw new IllegalArgumentException("Invalid layer label, cell count or thickness");
        }
    }

    /** Bottom sheet only. Half its thermal resistance lies on each side of the storage node. */
    public record Dish(double thicknessM, double densityKgM3, double cpJPerKgK, double conductivityWPerMK,
                       double initialC, double foodResistanceM2KPerW) {
        public Dish {
            if (!(thicknessM >= 1e-4 && thicknessM <= .1 && densityKgM3 >= 100 && densityKgM3 <= 25000
                    && cpJPerKgK >= 10 && cpJPerKgK <= 1e4 && conductivityWPerMK >= .01
                    && conductivityWPerMK <= 1e3 && initialC >= 0 && initialC <= 260
                    && foodResistanceM2KPerW >= 0 && foodResistanceM2KPerW <= 1e6))
                throw new IllegalArgumentException("Invalid base dimensions or thermal properties");
        }
        public static Dish stainless() { return new Dish(.001, 7900, 500, 15, 22, 0); }
    }

    /**
     * Sensible base energy relative to 0 °C. Dish input is signed cumulative external
     * heat through the underside. Residuals refer to the combined food and dish since
     * assembly. For top heat, evaporation and conversion use the profile balance.
     */
    public record Ledger(double dishC, double dishCapacityJPerK, double dishStoredJ,
                         double dishInputJ, double residualKg, double residualJ) {}

    private final Dish dish;
    private final int[] indices;
    private final double[] resistance;
    private final double area, capacity, step;
    private PorousFood food;
    private double dishC, dishInputJ;

    /** Illustrative liquid mobility for a stack containing hydrated sheets. */
    public static Transport denseTransport() { return new Transport(1e-10, 25000, 0, true); }

    /** Use a 1 mm stainless base at 22 °C, ideal wet contact and the dense transport scale. */
    public LayeredOven(List<Layer> layers, double areaM2, double maxStepS) {
        this(layers, areaM2, maxStepS, false);
    }

    /** If moving, one kg of local water gain or loss moves 0.001 m³ of material volume. */
    public LayeredOven(List<Layer> layers, double areaM2, double maxStepS, boolean moving) {
        this(layers, areaM2, maxStepS, Dish.stainless(), denseTransport(), 0, moving ? 1 : 0);
    }

    /**
     * Project prepared loads in bottom-to-top order. Each input remains unchanged.
     * Additional thermal resistance applies only between distinct layer positions,
     * never between subdivisions of one layer. All cells share the transport law.
     */
    public LayeredOven(List<Layer> layers, double areaM2, double maxStepS, Dish base, Transport transport,
                       double interfaceM2KPerW, double collapse) {
        layers = List.copyOf(layers);
        int n = layers.stream().mapToInt(Layer::cells).sum();
        if (layers.size() > 512 || n < 2 || n > 512 || !(maxStepS > 0 && maxStepS <= 10)
                || !(interfaceM2KPerW >= 0 && interfaceM2KPerW <= 1e6))
            throw new IllegalArgumentException("Expected 2–512 cells, step in (0,10] s and a finite resistance");
        indices = new int[n];
        resistance = new double[n - 1];
        var faces = new ArrayList<Double>(n + 1);
        var cells = new ArrayList<Mixture>(n);
        faces.add(0.0);
        for (int l = 0; l < layers.size(); l++) {
            Layer layer = layers.get(l);
            Mixture remainder = layer.load().copy();
            double start = faces.getLast();
            for (int i = 0; i < layer.cells(); i++) {
                int count = layer.cells() - i;
                indices[cells.size()] = l;
                if (l > 0 && i == 0) resistance[cells.size() - 1] = interfaceM2KPerW;
                cells.add(count == 1 ? remainder : remainder.split(1.0 / count));
                faces.add(start + layer.thicknessM() * ((i + 1.0) / layer.cells()));
            }
        }
        var grid = new Geometry(Geometry.Kind.SLAB, faces.getLast(), areaM2, n, faces);
        food = PorousFood.layers(cells, grid, transport, Collections.nCopies(n, MoistureMaterial.defaults()));
        if (collapse != 0) food.deform(Deformation.pinned(collapse));
        area = areaM2;
        dish = Objects.requireNonNull(base);
        capacity = area * dish.thicknessM() * dish.densityKgM3() * dish.cpJPerKgK();
        dishC = dish.initialC();
        step = StrictMath.min(maxStepS, food.parameters().maxStepSeconds());
    }

    private LayeredOven(LayeredOven from) {
        dish = from.dish;
        indices = from.indices;
        resistance = from.resistance;
        area = from.area;
        capacity = from.capacity;
        step = from.step;
        food = from.food.copy();
        dishC = from.dishC;
        dishInputJ = from.dishInputJ;
    }

    /** Branch both inventories at precisely the same instant. */
    public LayeredOven copy() { return new LayeredOven(this); }

    public int layerIndex(int cell) { return indices[Objects.checkIndex(cell, indices.length)]; }
    public MoistureProfile observe() { return food.observe(); }

    public Ledger ledger() {
        var b = observe().balance();
        double combined = b.residualJ() + capacity * (dish.initialC() - dishC) + dishInputJ - b.lowHeatJ();
        return new Ledger(dishC, capacity, capacity * dishC, dishInputJ, b.residualKg(), combined);
    }

    public LayeredOven bake(double seconds, double settingC) {
        return bake(seconds, Oven.at(settingC));
    }

    /** Use the oven's exposed boundary and tray setting outside the finite base. */
    public LayeredOven bake(double seconds, Oven oven) {
        return advance(seconds, oven.exposed(), oven.trayC(), oven.trayWPerM2K());
    }

    /** Keep the hot dish attached on a rack. Room air contacts its underside and the upper food surface. */
    public LayeredOven rest(double seconds, double roomC) {
        return advance(seconds, Oven.cooling(roomC), roomC, 8);
    }

    /** Prescribe a top boundary and an effective film coefficient on the underside of the dish. */
    public LayeredOven advance(double seconds, Boundary top, double undersideC, double undersideWPerM2K) {
        Objects.requireNonNull(top);
        if (!(seconds >= 0 && seconds / step <= 1e7 && undersideC >= 0 && undersideC <= 260
                && undersideWPerM2K >= 0 && undersideWPerM2K <= 2000))
            throw new IllegalArgumentException("Invalid duration or underside condition");
        if (seconds == 0) return this;
        int count = (int) StrictMath.ceil(seconds / step);
        double dt = seconds / count;
        double halfR = dish.thicknessM() / (2 * dish.conductivityWPerMK());
        double h = undersideWPerM2K / (1 + undersideWPerM2K * halfR);
        double storage = capacity / (area * dt);
        // Eliminate the unknown dish temperature from backward Euler. PorousSolver
        // adds its own food half-cell to the equivalent contact resistance below.
        double effectiveH = 1 / (dish.foodResistanceM2KPerW() + halfR + 1 / (h + storage));
        var next = food.copy();
        double baseC = dishC, input = dishInputJ;
        for (int i = 0; i < count; i++) {
            double reference = baseC + h / (h + storage) * (undersideC - baseC);
            double before = next.traffic(false).heatJ();
            next.advance(dt, Boundary.contact(reference, effectiveH), top, resistance);
            double delivered = next.traffic(false).heatJ() - before;
            baseC = reference - delivered / (capacity + h * area * dt);
            input += h * area * dt * (undersideC - baseC);
            if (!(baseC >= 0 && baseC <= 280 && Double.isFinite(input)))
                throw new IllegalArgumentException("Base outside thermal range");
        }
        food = next;
        dishC = baseC;
        dishInputJ = input;
        return this;
    }
}
