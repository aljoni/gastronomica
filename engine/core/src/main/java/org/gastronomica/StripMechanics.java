package org.gastronomica;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.range;
import static org.gastronomica.Checks.unit;
import static org.gastronomica.Component.*;

/**
 * Instantaneous longitudinal equilibrium of a strip on a flat support. Sections
 * describe bonded layers with a through-thickness mismatch in free strain.
 * No material name or rendering coordinates enter the equilibrium equations.
 * See docs/strip-mechanics.md for validity limits and parameter sources.
 */
public final class StripMechanics {
    private StripMechanics() {}

    /** Four equal material intervals per thermal station in the standard projection. */
    public static final int SUBDIVISIONS = 4;
    /** Nominal compliant surface scale in metres. A modelling assumption. */
    public static final double CLEARANCE_M = 1e-4;

    /**
     * Effective raw and transformed modulus, extra modulus of solid lipid (Pa),
     * fully activated additional axial and transverse contractions (fractions)
     * and alignment of the material axis to the strip (radians).
     */
    public record Material(double rawPa, double setPa, double crystalPa,
                           double parallel, double transverse, double angleRad) {
        public Material {
            range("raw modulus Pa", rawPa, 10, 1e10);
            range("set modulus Pa", setPa, 10, 1e10);
            range("solid lipid modulus Pa", crystalPa, 0, 1e10);
            range("parallel contraction", parallel, 0, .5);
            range("transverse contraction", transverse, 0, .5);
            range("orientation rad", angleRad, -2*PI, 2*PI);
        }

        /** Illustrative tissue parameters. No species or cut validation implied. */
        public static Material fibrous(double angleRad) {
            return new Material(12e3, 83e3, 0, .15, .08, angleRad);
        }
        /** Weak matrix with additional support from solid lipid. */
        public static Material soft() { return new Material(1600, 1600, 12e3, 0, 0, 0); }
        /** Constant stiffness scale, isotropic volume response only. */
        public static Material isotropic(double youngPa) { return new Material(youngPa, youngPa, 0, 0, 0, 0); }

        private static double ramp(double x) {
            double u = unit(x);
            return u*u*(3-2*u);
        }

        /** Local engineering strain relative to the unprocessed element. */
        public double freeStrain(double volumeRatio, double peakC, double transformed) {
            range("element volume ratio", volumeRatio, 1e-6, 1e3);
            range("peak °C", peakC, 0, 280);
            range("transformed susceptible fraction", transformed, 0, 1);
            double c = cos(angleRad), aligned = c*c;
            double shortening = aligned * parallel * ramp((peakC-60)/25)
                    + (1-aligned) * transverse * ramp((peakC-40)/25);
            return cbrt(volumeRatio)*(1-transformed*shortening)-1;
        }

        /** Fields in declaration order, for use within a versioned host envelope. */
        public void write(DataOutput out) throws IOException {
            out.writeDouble(rawPa);
            out.writeDouble(setPa);
            out.writeDouble(crystalPa);
            out.writeDouble(parallel);
            out.writeDouble(transverse);
            out.writeDouble(angleRad);
        }

        /** Read the six doubles written by write. */
        public static Material read(DataInput in) throws IOException {
            return new Material(in.readDouble(), in.readDouble(), in.readDouble(),
                    in.readDouble(), in.readDouble(), in.readDouble());
        }
    }

    /** Input for one longitudinal station. Curvature is positive for a shorter
     * high face (B). Area is the current physical area of one broad face. */
    public record Section(double strain, double naturalPerM, double rigidityNm2,
                          double thicknessM, double areaM2, double massKg) {
        public Section {
            range("section strain", strain, -.95, 5);
            range("spontaneous curvature 1/m", naturalPerM, -1e6, 1e6);
            range("bending rigidity N m²", rigidityNm2, 1e-18, 1e8);
            range("thickness m", thicknessM, 1e-7, 2);
            range("broad face area m²", areaM2, 1e-10, 100);
            range("mass kg", massKg, 1e-12, 1e5);
        }
    }

    /** Resolve a law per material element, in original low-to-high order. */
    @FunctionalInterface
    public interface Assignment {
        Material at(int lane, int layer);
    }

    /** Bond one or more neighbouring through-thickness columns. Each supplies
     * actual masses for this station only. The material list is per lane. */
    public static Section section(double referenceSegmentM, List<PorousFood> lanes, List<Material> materials) {
        if (lanes.size() != materials.size()) throw new IllegalArgumentException("Expected one law per lane");
        return laminate(referenceSegmentM, lanes, (i,k) -> materials.get(i));
    }

    /** General laminate. The cross-section is reduced to a shared equivalent
     * thickness V/A. Each lane keeps its volume and normalised depth coordinates. */
    public static Section laminate(double referenceSegmentM, List<PorousFood> lanes, Assignment laws) {
        range("reference segment m", referenceSegmentM, 1e-7, 10);
        Objects.requireNonNull(laws);
        if (lanes.isEmpty()) throw new IllegalArgumentException("Empty laminate");
        double area = 0, volume = 0, mass = 0;
        for (PorousFood column : lanes) {
            if (column.grid.kind() != Geometry.Kind.SLAB) throw new IllegalArgumentException("Expected slabs");
            area += column.grid.scale();
            volume += column.grid.volumeM3();
        }
        double thickness = volume/area;
        double a = 0, b = 0, d = 0, n = 0, m = 0;
        for (int j = 0; j < lanes.size(); j++) {
            var column = lanes.get(j);
            var grid = column.grid;
            for (int i = 0; i < grid.cells(); i++) {
                var law = Objects.requireNonNull(laws.at(j,i));
                Batch cell = column.cells[i];
                double v = grid.volumeM3(i);
                double ratio = v/column.referenceGrid.volumeM3(i);
                double transformed = cell.coagulableKg > 0
                        ? unit(cell.denatured * cell.kg(PROTEIN)/cell.coagulableKg) : 0;
                double free = law.freeStrain(ratio, column.peaks[i], transformed);
                double cellKg = cell.massKg();
                mass += cellKg;
                double solid = (cell.kg(FAT) - cell.liquidFatKg()) / cellKg;
                double e = law.rawPa + (law.setPa - law.rawPa)*transformed + law.crystalPa*solid;
                double dz = grid.widthM(i) / grid.lengthM() * thickness;
                double z = (grid.centerM(i) / grid.lengthM() - .5) * thickness;
                double w = e*v;
                a += w;
                b += w*z;
                d += w*(z*z + dz*dz/12);
                n += w*free;
                m += w*free*z;
            }
        }
        // E-volume moments. Dividing by length converts to section integrals.
        // Axial strain is evaluated on the elastic centroid.
        double strain = n/a;
        double inertia = d-b*b/a;
        double natural = -(m-b*strain)/inertia;
        return new Section(strain, natural, inertia/(referenceSegmentM*(1+strain)), thickness, area, mass);
    }

    /** Horizontal distance from left end and underside height above support, in m. */
    public record Node(double xM, double liftM) {}

    /** Current station. Arc length and width preserve the face area. Midpoint
     * lift differs from the arc-mean gap. The contact fraction includes unresolved
     * surface compliance. Reaction is the integrated normal force in N. */
    public record Station(double xM, double liftM, double gapM, double slope, double contact,
                          double strain, double naturalPerM, double curvaturePerM,
                          double lengthM, double thicknessM, double widthM,
                          double rigidityNm2, double reactionN) {}

    /** World-space geometry. Nodes delimit stations and points delimit all
     * mechanical elements. A limited solution reached the moderate-rotation bound. */
    public record Shape(List<Station> stations, List<Node> nodes, List<Node> points,
                        double lengthM, double spanM, boolean limited) {
        public Shape {
            stations = List.copyOf(stations);
            nodes = List.copyOf(nodes);
            points = List.copyOf(points);
        }
    }

    /** Solve on a frictionless plane. Turning reflects natural curvatures before
     * a new equilibrium is sought. Material coordinates retain their ordering. */
    public static Shape solve(double referenceLengthM, List<Section> sections,
                              boolean turned, double gravityMPerS2) {
        return solve(referenceLengthM, sections, turned, gravityMPerS2, SUBDIVISIONS, CLEARANCE_M);
    }

    /** Adjustable mechanical resolution and compliance depth for refinement studies.
     * Use zero clearance for the exact length in flat contact. */
    public static Shape solve(double referenceLengthM, List<Section> sections,
                              boolean turned, double gravityMPerS2, int subdivisions, double clearanceM) {
        range("reference length m", referenceLengthM, 1e-5, 10);
        range("gravity m/s²", gravityMPerS2, 0, 100);
        range("clearance m", clearanceM, 0, .1);
        int count = sections.size();
        if (count == 0 || subdivisions < 2 || subdivisions > 256 || subdivisions%2 != 0 ||
                count > 512/subdivisions)
            throw new IllegalArgumentException("Expected even subdivision and 2–512 intervals");
        int intervals = count*subdivisions;
        var beam = new StripContact(intervals);
        double length = 0;
        for (int j = 0; j < count; j++) {
            Section s = sections.get(j);
            double arc = (1+s.strain)*referenceLengthM/count;
            for (int k = j*subdivisions; k < (j+1)*subdivisions; k++) {
                beam.segment(k, arc/subdivisions, s.rigidityNm2, turned ? -s.naturalPerM : s.naturalPerM,
                        s.massKg*gravityMPerS2/subdivisions);
            }
            length += arc;
        }
        beam.solve();
        var points = new ArrayList<Node>(intervals+1);
        var nodes = new ArrayList<Node>(count+1);
        var result = new ArrayList<Station>(count);
        double x = 0;
        for (int k = 0; k <= intervals; k++) {
            Node p = new Node(x, beam.y[k]);
            points.add(p);
            if (k%subdivisions == 0) nodes.add(p);
            if (k < intervals) x += beam.dx(k);
        }
        for (int j = 0; j < count; j++) {
            Section s = sections.get(j);
            int first = j*subdivisions, end = first+subdivisions, mid = (first+end)/2;
            double gap = 0, touch = 0, reaction = 0, bend = 0, weight = 0;
            for (int k = first; k < end; k++) {
                gap += .5*(beam.y[k]+beam.y[k+1]);
                touch += beam.contact(k, clearanceM);
            }
            for (int k = first; k <= end; k++) {
                double part = (k == first && j > 0 || k == end && j+1 < count) ? .5 : 1;
                reaction += part * beam.reaction[k];
                if (k > 0 && k < intervals) {
                    bend += part * beam.curvature(k);
                    weight += part;
                }
            }
            double slope = (beam.y[mid+1]-beam.y[mid-1]) / (beam.dx(mid-1)+beam.dx(mid));
            double arc = beam.ds[first]*subdivisions;
            result.add(new Station(points.get(mid).xM, beam.y[mid], gap/subdivisions, slope,
                    unit(touch/subdivisions), s.strain, turned ? -s.naturalPerM : s.naturalPerM,
                    bend/weight, arc, s.thicknessM, s.areaM2/arc, s.rigidityNm2, reaction));
        }
        return new Shape(result, nodes, points, length, x, beam.limited);
    }
}
