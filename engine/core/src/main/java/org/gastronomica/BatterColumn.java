package org.gastronomica;

import java.util.ArrayList;
import java.util.Objects;

import static java.lang.StrictMath.*;
import static org.gastronomica.Component.*;

/**
 * Open, degassed limit of a nonfermenting deformable slab. Dry matter follows
 * the mesh. Empty space is open to the environment, with no stored gas mass.
 * Column owns an independent study projection, not a physical withdrawal.
 */
public final class BatterColumn {
    public enum Response { RELAXED, HEAT_SET, LOCKED }
    private final Response response;
    private PorousFood food;
    private double[] support;

    /** Same additive partial-volume convention as MoistureLaw and Transport. */
    public static double condensedM3(Observation f) {
        if (f.iceKg()!=0 || f.kg(CO2)!=0 || f.kg(ETHANOL)!=0 || f.activeYeastKg()!=0)
            throw new IllegalArgumentException("Phase or fermentation outside column model");
        return volume(f.massKg(),f.kg(WATER),f.kg(PROTEIN),f.kg(FAT));
    }

    private static double volume(double m,double w,double p,double l) {
        return w/997+p/1330+l/925+(m-w-p-l)/1550;
    }

    /** Infer an idealised gas fraction only for matched, independent measurements.
     * A negative result indicates inconsistent inputs and must not be clamped. */
    public static double inferredGasFraction(double bulkKgM3,double degassedKgM3,double gasKgM3) {
        Checks.range("degassed density",degassedKgM3,1,3000);
        Checks.range("gas density",gasKgM3,0,nextDown(degassedKgM3));
        Checks.range("bulk density",bulkKgM3,nextUp(gasKgM3),degassedKgM3);
        return (degassedKgM3-bulkKgM3)/(degassedKgM3-gasKgM3);
    }

    public BatterColumn(Mixture source,double areaM2,int cells,Transport transport,
                        MoistureMaterial material,Response response) {
        this.response=Objects.requireNonNull(response);
        var input=source.observe();
        var grid=Geometry.slab(condensedM3(input)/areaM2,areaM2,cells);
        food=PorousFood.uniform(source,grid,transport,material);
        support=new double[cells];
        for(int i=0;i<cells;i++) support[i]=strength(food.cells[i]);
    }
    private double strength(Batch b) {
        return switch(response) {
            case RELAXED -> 0;
            case LOCKED -> 1;
            case HEAT_SET -> MaterialState.thermalGel(b);
        };
    }
    public MoistureProfile observe() { return food.observe(); }
    /** Peak retained support used for geometry, dimensionless. */
    public double support(int cell) { return support[cell]; }

    /**
     * One geometry update per caller-specified step. Heat and mass move first.
     * A wetting increment uses existing open space before expanding the cell.
     * A drying increment leaves the supported part of the loss as open pore volume.
     */
    public void step(double seconds,Boundary low,Boundary high) {
        Checks.range("step",seconds,1e-6,food.parameters.maxStepSeconds());
        var next=food.copy().advance(seconds,low,high);
        var held=support.clone();
        var faces=new ArrayList<Double>();
        double depth=0, area=food.grid.scale();
        faces.add(depth);
        for(int i=0;i<held.length;i++) {
            Batch a=food.cells[i], b=next.cells[i];
            if (b.kg(CO2)!=0 || b.kg(ETHANOL)!=0) throw new IllegalStateException("Gas generation");
            double from=volume(a.massKg(),a.kg(WATER),a.kg(PROTEIN),a.kg(FAT));
            double to=volume(b.massKg(),b.kg(WATER),b.kg(PROTEIN),b.kg(FAT));
            double open=food.grid.volumeM3(i)-from;
            if (open < -1e-10*from) throw new IllegalStateException("Incoming overfill");
            held[i]=max(support[i],strength(b));
            double kept=(support[i]+held[i])*.5;
            double pore=to>from?max(0,open-(to-from)):max(0,open)+kept*(from-to);
            depth+=(to+pore)/area;
            faces.add(depth);
        }
        next.grid=new Geometry(Geometry.Kind.SLAB,depth,area,held.length,faces);
        next.validate();
        food=next;
        support=held;
    }
}
