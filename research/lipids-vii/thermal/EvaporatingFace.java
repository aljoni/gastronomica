package org.gastronomica;

/**
 * Lipids VII research operator. No storage at the surface and no incoming vapour.
 * SI units throughout, except temperatures (C) and exposed fraction (dimensionless).
 * Mass flux is per total face area. Constituent stocks remain the caller's property.
 */
public record EvaporatingFace(double dryC, double faceC, double massFlux, double residual) {
    public static final double CP = Thermal.WATER_CP;
    public static double saturation(double t) { return Thermal.saturationPa(t); }
    public static double latent(double t) { return Thermal.latentHeatJPerKg(t); }

    public static EvaporatingFace solve(double t, double air, double g, double h,
                                        double kp, double exposed, double humidity) {
        if (!(t >= 55-1e-8 && t <= 90+1e-8 && air >= 55 && air <= 90
                && g>0 && h>=0 && kp>=0 && Double.isFinite(g+h+kp)
                && exposed>=0 && exposed<=1 && humidity>=0 && humidity<=1))
            throw new IllegalArgumentException("unsupported thermal state or boundary");
        double dry = t + h/(g+h)*(air-t);
        double rate = kp*exposed;
        if (rate==0) return new EvaporatingFace(dry,dry,0,0);
        double ambient = humidity*saturation(air);
        if (saturation(dry)<ambient)
            throw new IllegalArgumentException("condensation unsupported");

        // Safeguarded Newton. Only the derivative estimate depends on Buck's particular
        // functional form. Every accepted root is tested against the Core correlations.
        double lo=0, hi=dry, x=dry;
        for (int it=0; it<64; it++) {
            double p = saturation(x);
            if (p < ambient) {
                lo=x;
                x=(lo+hi)*.5;
                continue;
            }
            double j = rate*(p-ambient);
            double demand = latent(x)+CP*(x-t);
            double f = (g+h)*(dry-x)-j*demand;
            if (Math.abs(f)<=1e-8) {
                if (x < 55-1e-8) throw new ArithmeticException("interface below warm range");
                return new EvaporatingFace(dry,x,j,f);
            }
            if (f<0) hi=x; else lo=x;
            double a=257.14+x;
            double dp=p*((18.678-x/234.5)*257.14/(a*a)-x/(234.5*a));
            double next=x+f/(g+h+rate*dp*demand+j*(CP-2445));
            x=next>lo && next<hi ? next : (lo+hi)*.5;
        }
        throw new ArithmeticException("face root unresolved");
    }

    /** Apply only the correction to dry heating. Never borrow water from a future step. */
    public double correctedC(double t, double h, double areaTime, double capacity, double available) {
        double m=massFlux*areaTime;
        if (!(h>=0 && areaTime>0 && capacity>CP*m && m>=0 && m<=available))
            throw new ArithmeticException("insufficient mobile water or thermal capacity");
        double result=t+(areaTime*h*(dryC-faceC)-m*(latent(faceC)+CP*(faceC-t)))/(capacity-m*CP);
        if (!(result>=55-1e-8 && result<=90+1e-8)) throw new ArithmeticException("split temperature");
        return result;
    }
}
