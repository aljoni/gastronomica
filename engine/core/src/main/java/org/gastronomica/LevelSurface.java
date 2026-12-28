package org.gastronomica;

import static java.lang.StrictMath.*;

/**
 * Hydrostatic fill of an upright vessel with a continuous piecewise conical wall.
 * SI units. Prescribed complete wetting of the bottom. Neglect capillarity,
 * velocity and yield stress. This inverse geometry never updates a heat law.
 */
public final class LevelSurface {
    private final double[] r,z;
    private final double capacity;
    public record Fill(double depthM, double radiusM, double volumeM3, double wallM2) {
        public double freeM2() {return PI*radiusM*radiusM;}
    }
    public LevelSurface(double[] radiiM, double[] heightsM) {
        r=radiiM.clone(); z=heightsM.clone();
        if(r.length!=z.length || z.length<2 || z[0]!=0) throw new IllegalArgumentException("Vessel profile");
        for(int i=0;i<r.length;i++)
            if(!(r[i]>0 && r[i]<=100 && z[i]<=100 && (i==0 || z[i]>z[i-1])))
                throw new IllegalArgumentException("Invalid radius or height");
        capacity=at(z[z.length-1]).volumeM3();
    }
    public double capacityM3(){return capacity;}
    public Fill at(double depth) {
        if(!(depth>=0 && depth<=z[z.length-1])) throw new IllegalArgumentException("Outside vessel");
        double v=0,side=0,b=r[0];
        for(int i=1;i<r.length && z[i-1]<depth;i++){
            double a=r[i-1],h=min(depth,z[i])-z[i-1];
            b=a+(r[i]-a)*(h/(z[i]-z[i-1]));
            v+=PI*h*(a*a+a*b+b*b)/3;
            side+=PI*(a+b)*hypot(h,b-a);
        }
        return new Fill(depth,b,v,side);
    }
    public Fill fill(double volumeM3) {
        if(!(volumeM3>=0 && volumeM3<=capacity)) throw new IllegalArgumentException("Overflow or negative fill");
        double lo=0,hi=z[z.length-1];
        if(volumeM3==0 || volumeM3==capacity) return at(volumeM3==0?lo:hi);
        for(int i=0;i<64;i++){
            double m=(lo+hi)*.5;
            if(at(m).volumeM3()<volumeM3)lo=m;else hi=m;
        }
        return at((lo+hi)*.5);
    }
}
