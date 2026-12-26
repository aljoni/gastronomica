package org.gastronomica;

import java.util.List;
import static java.lang.StrictMath.PI;

/**
 * One-dimensional finite volumes. The coordinate runs through the full slab,
 * or from the axis/centre to the outer radius. Cylinder ends and slab edges are ignored.
 * An empty facePositionsM denotes uniform spacing. Otherwise all N+1 faces
 * are listed in metres from the current low face, including zero and lengthM.
 * Scale is one face area in m² for a slab, cylinder height in m and 1 for a sphere.
 */
public record Geometry(Kind kind, double lengthM, double scale, int cells, List<Double> facePositionsM) {
    public enum Kind { SLAB, CYLINDER, SPHERE }

    public Geometry(Kind kind, double lengthM, double scale, int cells) {
        this(kind, lengthM, scale, cells, List.of());
    }

    public Geometry {
        if (kind == null || cells < 2 || cells > 512) throw new IllegalArgumentException("Geometry requires 2–512 cells");
        facePositionsM = List.copyOf(facePositionsM);
        if (!facePositionsM.isEmpty()) {
            if (kind != Kind.SLAB || facePositionsM.size() != cells + 1
                    || facePositionsM.getFirst() != 0 || facePositionsM.getLast() != lengthM)
                throw new IllegalArgumentException("Expected all moving slab faces");
            for (int i = 0; i < cells; i++)
                Checks.range("layer thickness m", facePositionsM.get(i + 1) - facePositionsM.get(i), 1e-9, 2);
        }
        Checks.range("lengthM", lengthM, facePositionsM.isEmpty() ? cells * 1e-5 : 1e-9, 2);
        Checks.range("scale", scale, 1e-8, 100);
        if (kind == Kind.SPHERE && scale != 1) throw new IllegalArgumentException("Sphere scale must be one");
    }

    public static Geometry slab(double thicknessM, double areaM2, int cells) {
        return new Geometry(Kind.SLAB, thicknessM, areaM2, cells);
    }

    public static Geometry cylinder(double radiusM, double heightM, int cells) {
        return new Geometry(Kind.CYLINDER, radiusM, heightM, cells);
    }

    public static Geometry sphere(double radiusM, int cells) {
        return new Geometry(Kind.SPHERE, radiusM, 1, cells);
    }

    public double faceM(int face) {
        java.util.Objects.checkIndex(face, cells + 1);
        return facePositionsM.isEmpty() ? face * spacingM() : facePositionsM.get(face);
    }

    public double widthM(int cell) {
        java.util.Objects.checkIndex(cell, cells);
        return facePositionsM.isEmpty() ? spacingM() : faceM(cell + 1) - faceM(cell);
    }

    public double centerM(int cell) {
        return facePositionsM.isEmpty() ? (java.util.Objects.checkIndex(cell, cells) + .5) * spacingM()
                : faceM(cell) + .5 * widthM(cell);
    }

    /** Mean spacing. For local derivative stencils use widthM and centerM. */
    public double spacingM() { return lengthM / cells; }
    public double volumeM3() { return enclosed(lengthM); }

    public double areaM2(int face) {
        double x = java.util.Objects.checkIndex(face, cells + 1) * spacingM();
        return switch (kind) {
            case SLAB -> scale;
            case CYLINDER -> 2 * PI * scale * x;
            case SPHERE -> 4 * PI * x * x;
        };
    }

    public double volumeM3(int cell) {
        if (!facePositionsM.isEmpty()) return widthM(cell) * scale;
        double x = java.util.Objects.checkIndex(cell, cells) * spacingM();
        return enclosed((cell + 1) * spacingM()) - enclosed(x);
    }

    private double enclosed(double x) {
        return switch (kind) {
            case SLAB -> x * scale;
            case CYLINDER -> PI * x * x * scale;
            case SPHERE -> 4 * PI / 3 * x * x * x;
        };
    }
}
