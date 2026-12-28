package org.gastronomica;

import java.util.List;
import static java.lang.StrictMath.*;
import static org.gastronomica.Checks.range;

/**
 * Conditional static release of a narrow laminate on a plane. Unit current
 * width, small slopes, uniform loading and frozen through-thickness profile.
 * No kinetic, contact-heat or delamination history. See kitchen/contraction.
 */
public final class ReleaseStrip {
    private ReleaseStrip() {}

    /** Stiffness per unit width (N/m), using the cell's reference volume per current area. */
    public record Ply(double depthM, double stiffnessNm, double preferredLogStrain) {
        public Ply {
            range("ply thickness",depthM,1e-12,1);
            range("axial stiffness",stiffnessNm,1e-12,1e12);
            range("preferred strain",preferredLogStrain,-10,10);
        }
    }

    /** Axial resultant in N/m, holding couple per unit width in N and bending rigidity in N m. */
    public record Section(double thicknessM, double elasticCenterM, double naturalStrain,
                          double axialNm, double momentN, double bendingNm, double freePerM,
                          double maxMismatch, double flatJm2, double relaxedJm2) {}

    public static Section section(List<Ply> plies,double imposedLogStrain) {
        range("logarithmic strain",imposedLogStrain,-10,10);
        if(plies.isEmpty()) throw new IllegalArgumentException("No layers");
        double h=0, w=0, z=0, e=0;
        for(Ply layer:plies) {
            z+=layer.stiffnessNm*(h+layer.depthM/2);
            e+=layer.stiffnessNm*layer.preferredLogStrain;
            h+=layer.depthM;
            w+=layer.stiffnessNm;
        }
        range("total thickness",h,1e-12,2);
        boolean equal=true;
        for(Ply ply:plies)equal &= ply.preferredLogStrain==plies.getFirst().preferredLogStrain;
        e=equal?plies.getFirst().preferredLogStrain:e/w;
        z/=w;
        double m=0, d=0, b=0, maxError=0, energy=0;
        for(Ply p:plies) {
            double u=b+p.depthM/2-z;
            double strain=imposedLogStrain-p.preferredLogStrain;
            maxError=max(maxError,abs(strain));
            energy+=p.stiffnessNm*strain*strain/2;
            m+=p.stiffnessNm*(e-p.preferredLogStrain)*u;
            d+=p.stiffnessNm*(u*u+p.depthM*p.depthM/12);
            b+=p.depthM;
        }
        double curvature=m/d, residual=0;
        b=0;
        for(Ply p:plies) {
            double mismatch=e-p.preferredLogStrain-curvature*(b+p.depthM/2-z);
            residual+=p.stiffnessNm*(mismatch*mismatch+curvature*curvature*p.depthM*p.depthM/12)/2;
            b+=p.depthM;
        }
        return new Section(h,z,e,w*(imposedLogStrain-e),m,d,curvature,maxError,energy,residual);
    }

    /** Project a particular snapshot. Relative stiffening belongs to the selected hypothesis. */
    public static Section section(DryingSlab.Shape shape, double modulusPa, boolean stiffen) {
        range("reference modulus",modulusPa,1,1e10);
        var plies=new java.util.ArrayList<Ply>();
        var grid=shape.geometry();
        if (grid.kind()!=Geometry.Kind.SLAB || grid.cells()!=shape.layers().size())
            throw new IllegalArgumentException("Expected one layer per slab cell");
        for(int i=0;i<grid.cells();i++) {
            var layer=shape.layers().get(i);
            double w=modulusPa*(stiffen?layer.relativeStiffness():1)*grid.widthM(i)/layer.ratio();
            plies.add(new Ply(grid.widthM(i),w,layer.preferredLogStretch()));
        }
        return section(plies,shape.logStretch());
    }

    /** Signs describe a shorter top (+) or shorter support face (−). */
    public enum Form { HELD, FLAT, EDGES, SHOULDERS, THREE_LINES, ARCH }

    /**
     * Half-strip runs from centre to edge. The polynomial is measured relative
     * to the boundary of the central flat interval. Line reactions refer to one
     * half in N/m. A zero flat fraction does not mean zero support.
     */
    public static final class Profile {
        private final Form form;
        private final double r, a, y0, c, d, p, root, end, peak, steep;
        private Profile(Form mode,double half,double arm,double height,double second,double third,
                        double loadRatio,double rootNm,double edgeNm) {
            form=mode; r=half; a=arm; y0=height; c=second; d=third; p=loadRatio; root=rootNm; end=edgeNm;
            double ymax=max(y0,y(a)), slopeMax=abs(slope(a));
            // Positive openings are monotone. For downward curvature the only
            // interior maximum with positive abscissa solves c+d*x/2-p*x²/6=0.
            if(p>0 && c>=0 && d>=0) {
                double x=(1.5*d+sqrt(2.25*d*d+6*p*c))/p;
                if(x<a)ymax=max(ymax,y(x));
                x=(d+sqrt(d*d+2*p*c))/p;
                if(x<a)slopeMax=max(slopeMax,abs(slope(x)));
            }
            if (form==Form.ARCH || form==Form.SHOULDERS || form==Form.THREE_LINES) {
                double scale=abs(y0)+a*a*(abs(c)+a*(abs(d)+p*a));
                if(abs(y(a))>1e-12*scale) throw new IllegalArgumentException("Edge closure failed");
            }
            peak=ymax;
            steep=slopeMax;
        }
        private double y(double x) { return y0+x*x*(c/2+x*(d/6-p*x/24)); }
        private double slope(double x) { return x*(c+x*(d/2-p*x/6)); }
        public Form form() { return form; }
        public double armM() { return a; }
        public double flatFraction() { return (r-a)/r; }
        public double rootReactionNm() { return root; }
        public double tipReactionNm() { return end; }
        public double peakM() { return peak; }
        public double maxSlope() { return steep; }
        public double liftM(double fromCenterM) {
            range("distance from centre",fromCenterM,-r,r);
            double x=abs(fromCenterM);
            if(x==r && (form==Form.SHOULDERS || form==Form.THREE_LINES || form==Form.ARCH))return 0;
            return y(max(0,x-(r-a)));
        }
    }

    /** Local initiation threshold for *upward* edge peel, J/m² at zero released length. */
    public static double edgeDriveJm2(double curvaturePerM,double bendingNm) {
        range("upward curvature",curvaturePerM,0,1e6);
        range("bending rigidity per unit width",bendingNm,1e-18,1e10);
        return .5*bendingNm*curvaturePerM*curvaturePerM;
    }

    /** Flat specimen with external restraint against rotation and extension. */
    public static Profile held(double lengthM) {
        range("length",lengthM,1e-6,10);
        return new Profile(Form.HELD,lengthM/2,0,0,0,0,0,0,0);
    }

    /**
     * Linear Euler-Bernoulli beam obstacle solution. A positive separation cost
     * is supported only for opening edges. This is the local advance criterion
     * from the initially flat state, with no model for crack healing.
     */
    public static Profile release(double lengthM,double curvaturePerM,double bendingNm,
                                  double weightPa,double adhesionJm2) {
        range("length",lengthM,1e-6,10);
        range("natural curvature",curvaturePerM,-1e6,1e6);
        range("bending rigidity per unit width",bendingNm,1e-18,1e10);
        range("weight per current area",weightPa,0,1e6);
        range("separation cost",adhesionJm2,0,1e8);
        double p=weightPa/bendingNm, r=lengthM/2, k=curvaturePerM;
        if(k>=0) {
            if(edgeDriveJm2(k,bendingNm)<=adhesionJm2)
                return new Profile(Form.FLAT,r,0,0,0,0,0,0,0);
            double a=p==0?r:min(r,sqrt(2*max(0,k-sqrt(2*adhesionJm2/bendingNm))/p));
            return new Profile(Form.EDGES,r,a,0,k-p*a*a/2,p*a,p,weightPa*a,0);
        }
        if(adhesionJm2!=0) throw new IllegalArgumentException("Adhesive arch release is unresolved");
        k=-k;
        double t=p*r*r;
        if(k<t/4) {
            double a=2*sqrt(k/p);
            return new Profile(Form.SHOULDERS,r,a,0,0,p*a/4,p,weightPa*a/4,3*weightPa*a/4);
        }
        if(k<5*t/12) {
            double d=(5*t/8-1.5*k)/r;
            return new Profile(Form.THREE_LINES,r,r,0,k/2-t/8,d,p,d*bendingNm,
                    weightPa*r-d*bendingNm);
        }
        return new Profile(Form.ARCH,r,r,r*r*(k/2-5*t/24),t/2-k,0,p,0,weightPa*r);
    }
}
