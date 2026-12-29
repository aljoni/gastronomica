package org.gastronomica;

import java.util.Arrays;
import static java.lang.StrictMath.*;

/**
 * Heating-only finite column of fixed loading. The progress interval and
 * specific enthalpy interpolation are trial hypotheses, never a measurement
 * of crystalline mass. Horizontal planes are isothermal. SI, Celsius.
 */
public final class PanSample {
    public static final double R=.020, AREA=PI*R*R, LOADING=4.5, H=.005;
    private static final double C0=1600, C1=2200, START=21, END=24.7, BAND=END-START;
    private final double latent, contact, dz, mass, initial;
    private final double[] enthalpy, t, watts;

    public PanSample(int n,double initialC,double latentJkg,double contactWm2K) {
        check(n>0 && initialC>=0 && initialC<=45 && latentJkg>=0 && latentJkg<=200000 &&
              contactWm2K>=0 && contactWm2K<=1000,"Sample range or resolution");
        latent=latentJkg;contact=contactWm2K;dz=H/n;mass=AREA*LOADING/n;
        initial=specific(initialC);
        enthalpy=new double[n];t=new double[n];watts=new double[n];
        Arrays.fill(enthalpy,initial);Arrays.fill(t,invert(initial)); // Same enthalpy basis at construction and restart.
    }
    private static void check(boolean ok,String why) {
        if(!ok)throw new IllegalArgumentException(why);
    }
    public static double progress(double t) {
        if(t<=START)return 0;
        if(t>=END)return 1;
        return (t-START)/BAND;
    }
    public double specific(double c) {
        check(c>=0 && c<=45,"Outside the thermal trial 0–45 °C");
        if(c<=START)return C0*c;
        double f=progress(c);
        return C0*START+(C0*BAND+latent)*f+.5*(C1-C0)*BAND*f*f+C1*max(0,c-END);
    }
    public double invert(double e) {
        check(e>=0 && e<=specific(45),"Thermal index exhausted its evidence window");
        double q=e-C0*START;
        if(q<=0)return e/C0;
        if(e>=specific(END))return END+(e-specific(END))/C1;
        double b=C0+latent/BAND;
        return START+2*q/(b+sqrt(b*b+2*(C1-C0)*q/BAND));
    }
    private double k(int i){return .19-.02*progress(t[i]);}
    /** Left-end contact flux, positive into the sample. Call on a trial state. */
    public double advance(double dt,double floorC) {
        check(floorC>=0 && floorC<=45 && dt>0 &&
            dt*(2*.19/dz+contact)*AREA<=.95*mass*C0,"Check pan 0–45 °C or reduce thermal timestep");
        double w=contact==0?0:AREA*(floorC-t[0])/(1/contact+.5*dz/k(0));
        double left=w;
        for(int i=0;i<t.length;i++){
            double right=i==t.length-1?0:AREA*(t[i]-t[i+1])/(.5*dz*(1/k(i)+1/k(i+1)));
            watts[i]=left-right;
            check(watts[i]>=0,"Local cooling requires a separate crystallisation law");
            left=right;
        }
        for(int i=0;i<t.length;i++){
            enthalpy[i]+=watts[i]*dt/mass;
            t[i]=invert(enthalpy[i]);
        }
        return w;
    }
    public double[] temperatures(){return t.clone();}
    public double[] state(){return enthalpy.clone();}
    public void restore(double[] data) {
        check(data.length==t.length,"Sample grid changed");
        for(int i=0;i<t.length;i++){
            check(data[i]>=initial,"Invalid heating history");
            t[i]=invert(data[i]);enthalpy[i]=data[i];
        }
    }
    public double storedJ(){
        double s=0;
        for(double v:enthalpy)s+=(v-initial)*mass;
        return s;
    }
}
