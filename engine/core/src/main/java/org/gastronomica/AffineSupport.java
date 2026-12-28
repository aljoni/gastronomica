package org.gastronomica;

/**
 * Global relaxation of equal reference cells with one allowed determinant J.
 * Unknown strain e=J-1, rigid upper stop e=0. Pore accommodation changes by
 * e times the cell volume. No material transport during this substep.
 */
public final class AffineSupport {
    private AffineSupport() {}
    /** Stress is dU/dJ per reference volume (Pa), zero or an upper-stop reaction. */
    public record Solution(double determinant,double stress,double residual,double springJ) {}
    /** In-plane stretch for a fixed thickness. */
    public static double stretch(double determinant) {
        if (!(determinant>0 && determinant<=1)) throw new IllegalArgumentException("invalid volume");
        return Math.sqrt(determinant);
    }
    /** Spring energy per unit reference volume in Pa, including an optional restraining spring. */
    public static double potential(double strain,double free,double modulus,double restraint){
        return .5*(modulus*(strain-free)*(strain-free)+restraint*strain*strain);
    }
    /**
     * Piecewise linear force balance. All liquid quantities and cellVolume in m3,
     * both stiffnesses in Pa. p_i(e)=K_i max(liquid_i-relaxed_i-e*cellVolume,0)/reference_i.
     * Extra nodes after n are external. Returns no solution for inverted or overfilled cells.
     */
    public static Solution solve(int n,SharedPores.Store[] cells,double cellVolume,double[] liquid,
            double[] relaxed,double free,double modulus,double restraint){
        if (!(n>0 && n<=cells.length && n<=liquid.length && n<=relaxed.length && free>-1 && free<=0
                && cellVolume>0 && modulus>0 && restraint>=0 && Double.isFinite(modulus+restraint+n*cellVolume)))
            throw new IllegalArgumentException("support domain");
        double e=0;
        // Starting at the stop, each Newton segment either reaches the root or crosses
        // another corner. One correction normally suffices once the active set is known.
        for(int k=0;k<64;k++){
            double sum=0,tangent=0;
            for(int i=0;i<n;i++){
                SharedPores.Store s=cells[i];
                double d=liquid[i]-relaxed[i]-e*cellVolume;
                if(d>0){double a=s.modulus()/s.reference();sum+=a*d;tangent+=a*cellVolume;}
            }
            double stress=modulus*(e-free)+restraint*e-sum/n;
            if(!Double.isFinite(stress+tangent))throw new ArithmeticException("nonfinite force");
            double residual=e==0?Math.max(0,stress):Math.abs(stress);
            if(residual<=1e-8){
                for(int i=0;i<n;i++){
                    double shift=e*cellVolume;
                    if(!(cells[i].limit()<=cellVolume && relaxed[i]>=0 && relaxed[i]<=cells[i].limit()
                          && relaxed[i]+shift>=0 && liquid[i]>=0 && liquid[i]<=cells[i].limit()+shift))
                        throw new ArithmeticException("unavailable compressed volume at "+i);
                }
                double energy=n*cellVolume*potential(e,free,modulus,restraint);
                if(!Double.isFinite(energy))throw new ArithmeticException("nonfinite energy");
                return new Solution(1+e,stress,residual,energy);
            }
            e-=stress/(modulus+restraint+tangent/n);
            if(!(e>-1 && e<=0))throw new ArithmeticException("outside support");
        }
        throw new ArithmeticException("force iteration");
    }
}
