package org.gastronomica;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;

/**
 * Experimental, flat, common-footprint slab. Moisture loss can reduce local
 * volume or leave a void. See kitchen/drying for the tangent law and limits.
 * This owns a copy of the supplied projection and never changes a GMST file.
 */
public final class DryingSlab {
    /** Common log stretch, fixed footprint, or homogeneous overall similarity. */
    public enum Footprint { LAMINATE, PINNED, SIMILAR }

    /** Dimensionless resistance relative to a collapse drive at reference hydration. */
    public record Law(double resistance, Footprint footprint) {
        public Law {
            Checks.range("resistance", resistance, 0, 1000);
            Objects.requireNonNull(footprint);
        }

        /**
         * Fractional water-volume deficit d, using 997 kg/m³. For drying,
         * -dJ/dd = 1/(1+resistance/(1-d)). Excess liquid above the original
         * inventory adds its entire partial volume. No hysteresis.
         */
        public double ratio(double d) {
            Checks.range("water volume deficit", d, -1e6, nextDown(1.0));
            return d <= 0 || resistance == 0 ? 1-d : 1-d-resistance*log1p(-d/(1+resistance));
        }

        /** Hypothetical relative weight in the common-strain calculation, never Pa. */
        public double relativeStiffness(double d) {
            Checks.range("water volume deficit", d, -1e6, nextDown(1.0));
            return 1/(1-max(0,d));
        }
    }

    /** Geometrical diagnostics. Ratio is current volume / original cell volume. */
    public record Layer(double deficit, double ratio, double relativeStiffness,
                        double preferredLogStretch, double constrainedMinusPreferred) {}
    public record Shape(Geometry geometry, double logStretch, List<Layer> layers) {
        public Shape { layers = List.copyOf(layers); }
    }

    /** Superpose independent local contraction with a shared equibiaxial footprint. */
    public static Shape shape(Geometry original, Law law, double[] deficit) {
        Objects.requireNonNull(law);
        int n = original.cells();
        if (original.kind() != Geometry.Kind.SLAB || deficit.length != n)
            throw new IllegalArgumentException("One deficit per slab cell required");
        double[] volume = new double[n], weight = new double[n], preferred = new double[n];
        double sum = 0, weighted = 0, total = 0;
        boolean unchanged = true;
        for (int i = 0; i < n; i++) {
            double initial = original.volumeM3(i), ratio = law.ratio(deficit[i]);
            unchanged &= deficit[i] == 0;
            volume[i] = initial*ratio;
            total += volume[i];
            preferred[i] = log(ratio)/3;
            weight[i] = law.relativeStiffness(deficit[i])*initial;
            weighted += weight[i]*preferred[i];
            sum += weight[i];
        }
        double strain = unchanged ? 0 : switch (law.footprint()) {
            case LAMINATE -> weighted/sum;
            case PINNED -> 0;
            case SIMILAR -> log(total/original.volumeM3())/3;
        };
        double area = original.scale()*exp(2*strain);
        var faces = new ArrayList<Double>(n+1);
        var layers = new ArrayList<Layer>(n);
        faces.add(0.0);
        for (int i = 0; i < n; i++) {
            faces.add(faces.getLast()+volume[i]/area);
            layers.add(new Layer(deficit[i],law.ratio(deficit[i]),law.relativeStiffness(deficit[i]),
                    preferred[i],strain-preferred[i]));
        }
        return new Shape(unchanged ? original : new Geometry(Geometry.Kind.SLAB,faces.getLast(),area,n,faces),
                strain,layers);
    }

    /** Additive density approximation used for pore space by MoistureLaw, before clipping. */
    public static double condensedM3(Observation food) {
        double water = food.kg(WATER), protein = food.kg(PROTEIN), fat = food.kg(FAT);
        double dry = food.massKg()-water-food.kg(CO2);
        return water/997 + protein/1330 + fat/925 + (dry-protein-fat)/1550;
    }

    private final Law law;
    private PorousFood food;

    public DryingSlab(PorousFood initial, Law law) {
        this.law = Objects.requireNonNull(law);
        if (initial.aerated() || initial.deformation().collapse()!=0 || initial.totals.seconds!=0
                || initial.grid.kind()!=Geometry.Kind.SLAB)
            throw new IllegalArgumentException("Expected fresh fixed slab");
        for (int i = 0; i < initial.cells.length; i++) {
            Batch cell = initial.cells[i];
            if (cell.yeastKg!=0 || cell.kg(CO2)!=0 || cell.susceptibleKg!=0
                    || cell.kg(WATER)>=997*initial.grid.volumeM3(i))
                throw new IllegalArgumentException("Need non-gassing, non-hydrolysing matrix and positive dry envelope");
        }
        food = initial.copy();
    }

    private DryingSlab(DryingSlab other) {
        law = other.law;
        food = other.food.copy();
    }

    public DryingSlab copy() { return new DryingSlab(this); }
    public Law law() { return law; }
    public MoistureProfile observe() { return food.observe(); }
    public Shape shape() { return shapeOf(food); }

    private Shape shapeOf(PorousFood f) {
        double[] deficit = new double[f.cells.length];
        for (int i=0;i<deficit.length;i++)
            deficit[i]=(f.initialWater[i]-f.cells[i].kg(WATER))/(997*f.referenceGrid.volumeM3(i));
        return shape(f.referenceGrid,law,deficit);
    }

    /**
     * Strict operator split. Existing heat and moisture solver sees prior geometry
     * over each step, including any transport retries. No liquid drain or gas inventory.
     * Geometry updates do not rewrite composition, thermal ledger or local history.
     */
    public DryingSlab advance(double seconds, Boundary low, Boundary high) {
        Checks.range("seconds",seconds,0,1e12-food.totals.seconds);
        Objects.requireNonNull(low);
        Objects.requireNonNull(high);
        if (seconds==0) return this;
        int n=(int)ceil(seconds/food.parameters.maxStepSeconds());
        if (n<1 || n>10_000_000) throw new IllegalArgumentException("Invalid step count");
        var trial=food.copy();
        for (int i=0;i<n;i++) {
            new PorousSolver(trial,low,high,false,false).step(seconds/n);
            trial.grid=shapeOf(trial).geometry();
        }
        trial.totals.seconds+=seconds;
        for (Batch b : trial.cells) b.seconds+=seconds;
        trial.validate();
        food=trial;
        return this;
    }
}
