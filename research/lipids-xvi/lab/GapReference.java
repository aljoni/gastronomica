package org.gastronomica.research;

import java.util.Locale;
import static java.lang.Math.*;
import static org.gastronomica.Clearance.*;

/** Continuum solution with a tapered slit, belt, tilt, fixed squeeze speed and pressure gradient acting together. */
public final class GapReference {
    private GapReference() {}
    private record Integrals(double i1,double i2,double i3,double j2,double j3,double k3) {}
    private static Integrals primitives(double a,double b,double x) {
        // I_k=integral h^(-k), J_k=integral x h^(-k), K_k=integral x² h^(-k), h=a+bx.
        double y=a+b*x;
        double i1=log1p(b*x/a)/b;
        double i2=x/(a*y);
        double i3=x*(a+y)/(2*a*a*y*y);
        return new Integrals(i1,i2,i3,(i1-a*i2)/b,(i2-a*i3)/b,(i1-2*a*i2+a*a*i3)/(b*b));
    }
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args) {
        double stop=160e-6,taper=120e-6,lift=25e-6,mu=.02,a=stop+lift,b=taper/L;
        Integrals z=primitives(a,b,L);
        System.out.println("sign,n,port_abs_m2_s,p_max_Pa,force_abs_N,belt_abs_W,gravity_abs_W,loss_abs_W");
        for(double s:new double[]{1,-1}) {
            double u=s*.0015,v=s*4e-6,angle=-7.5*s,p0=153+50*s,p1=153-50*s,g=RHO*G*sin(toRadians(angle));
            Drive d=new Drive(p0,p1,angle,u,0,FEED,v);
            double q=((p0-p1+g*L)/(12*mu)+v*z.j3+u*z.i2*.5)/z.i3;
            double f=W*(p0*L+.5*g*L*L-12*mu*(q*(L*z.i3-z.j3)-v*(L*z.j3-z.k3)-.5*u*(L*z.i2-z.j2)));
            double belt=mu*W*u*(4*u*z.i1-6*(q*z.i2-v*z.j2));
            double gravity=g*W*L*(q-.5*v*L);
            double loss=W*mu*(12*(q*q*z.i3-2*q*v*z.j3+v*v*z.k3)-12*u*(q*z.i2-v*z.j2)+4*u*u*z.i1);
            double ports=W*(q*p0-(q-v*L)*p1);
            check(abs(gravity+belt+ports-f*v-loss)<1e-17,"Analytical power");
            double[] prior=null;
            for(int n:new int[]{8,16,32,64,128,256,512,1024}) {
                Rig r=new Rig(n,stop,taper,mu,0);
                Field x=inspect(r,prime(r,lift),d);
                double pErr=0;
                for(int i=0;i<n;i++) {
                    double t=(i+.5)*L/n;
                    Integrals k=primitives(a,b,t);
                    double p=p0+g*t-12*mu*(q*k.i3-v*k.j3-.5*u*k.i2);
                    pErr=max(pErr,abs(x.pressure()[i]-p));
                    check(abs((x.flux()[i]-x.flux()[i+1])-v*r.dx())<1e-20,"Volume");
                }
                double[] errors={abs(x.flux()[0]-q),pErr,abs(x.force()-f),abs(x.shearW()-belt),
                        abs(x.gravityW()-gravity),abs(x.lossW()-loss)};
                if(prior!=null) for(int i=0;i<errors.length;i++)
                    check(errors[i]<.3*prior[i],"Refinement "+n+" metric "+i);
                prior=errors;
                System.out.printf(Locale.ROOT,"%.0f,%d",s,n);
                for(double e:errors)System.out.printf(Locale.ROOT,",%.8g",e);
                System.out.println();
            }
        }
    }
}
