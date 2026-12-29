package org.gastronomica.research;

import static org.gastronomica.Clearance.*;
import java.util.Locale;

/** Free, level, isoviscous drainage to the stop in the XVI Squeeze example. */
public final class StopReference {
    private StopReference() {}
    private static final double STOP=80e-6, START=120e-6, MU=.02;
    private static double reference(int panels) {
        // dz/dt=-(mg+Kz)(z+stop)^3/(W µ L^3).
        double sum=0;
        for (int i=0;i<=panels;i++) {
            double z=START*i/panels, d=STOP+z;
            double w=i==0 || i==panels?1:i%2==1?4:2;
            sum+=w/((MASS*G+SPRING*z)*d*d*d);
        }
        return sum*START/(3*panels)*W*MU*L*L*L;
    }
    private static double crossing(int n,double dt) {
        Rig r=new Rig(n,STOP,0,MU,0);
        State s=prime(r,START);
        Drive d=new Drive(0,0,0,0,0,FEED,null);
        while(s.time()<10) {
            State next=advance(r,s,d,dt);
            if(next.lift()==0) {
                if(inspect(r,next,d).reaction()<=0)throw new AssertionError("No contact");
                // Rerun the final substep only, until its endpoint brackets
                // first touch to a nanosecond. None of these probes is retained.
                double lo=0,hi=dt;
                while(hi-lo>1e-9) {
                    double mid=(lo+hi)/2;
                    if(advance(r,s,d,mid).lift()==0)hi=mid;
                    else lo=mid;
                }
                return s.time()+hi;
            }
            s=next;
        }
        throw new AssertionError("No event");
    }
    public static void main(String[] args) {
        double target=reference(8192);
        if(Math.abs(target-reference(4096))>1e-11)throw new AssertionError("Quadrature");
        System.out.println("n,dt_s,hit_s,continuous_s,spatial_bias_s,step_bias_s,total_bias_s");
        for(int n:new int[]{8,16,32,64,128}) {
            double prior=Double.POSITIVE_INFINITY;
            for(double dt:new double[]{.005,.0025,.00125,.000625}) {
                double t=crossing(n,dt),space=target*2/(n*n),time=t-target-space;
                if(!(time<0 && -time<.52*prior))throw new AssertionError("Time refinement");
                prior=-time;
                System.out.printf(Locale.ROOT,"%d,%.6f,%.10f,%.10f,%.10f,%.10f,%.10f%n",n,dt,t,target,space,time,t-target);
            }
        }
    }
}
