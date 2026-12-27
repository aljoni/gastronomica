package org.gastronomica;

import static java.lang.StrictMath.*;
import static org.gastronomica.MoistureLaw.*;
import static org.gastronomica.PoreBalance.*;

/** Conservative split step on frozen geometry. Stored gas content is n times
 * the universal gas constant (J/K). Total pressure and then air mole fraction
 * are implicit. Exterior at the upper face only, no route through the base. */
final class PoreFlow {
    static final double MU=2.e-5;
    private PoreFlow() {}
    record Flow(double[] air,double[] vapor,double[] heat,double throughAir,double throughVapor) {}

    private static final class System1D {
        final double[] left,right,d,q;
        System1D(int n) {
            left=new double[n]; right=new double[n]; d=new double[n]; q=new double[n];
        }
        // Signed flux from row i to its upper neighbour is a*u_i - b*u_{i+1}.
        void link(int i,double a,double b,double external) {
            d[i]+=a;
            if(i+1==d.length) q[i]+=b*external;
            else { right[i]-=b; left[i+1]-=a; d[i+1]+=b; }
        }
        double[] solve() {
            for(int i=1;i<d.length;i++) {
                double z=left[i]/d[i-1];
                d[i]-=z*right[i-1]; q[i]-=z*q[i-1];
            }
            for(int i=d.length-1;i>=0;i--)
                q[i]=(q[i]-(i+1==d.length?0:right[i]*q[i+1]))/d[i];
            return q;
        }
    }
    static Flow move(Cell[] c,double[] length,Cavities.Law law,double area,double dt,Boundary env,
                     CellularSlab.Meters ledger) {
        int n=c.length;
        double[] v=new double[n],g=new double[n],molecular=new double[n],flow=new double[n];
        var pressure=new System1D(n);
        var species=new System1D(n);
        double ext=1-env.vaporPa()/ATM;
        for(int i=0;i<n;i++) {
            var a=c[i];
            var b=i+1==n?null:c[i+1];
            double temp=K0+a.b.temperatureC;
            // Fixed count of parallel capillaries gives conductance proportional
            // to radius^4, hence the square of the gas area fraction. The
            // diffusive path uses a porous tortuosity correction instead.
            double phi=a.ref*a.x/a.volume(),other=b==null?1:b.ref*b.x/b.volume();
            if(law.fixedChannels()) phi=other=1;
            double u=.5*length[i]/(phi*phi),w=b==null?0:.5*length[i+1]/(other*other);
            double pf=.5*(a.p+(b==null?ATM:b.p));
            double tf=.5*(temp+(b==null?env.airC()+K0:b.b.temperatureC+K0));
            double scale=dt*area*pf/tf;
            g[i]=scale*law.permeabilityM2()/((u+w)*MU);
            molecular[i]=scale*law.diffusivityM2s()/(u*sqrt(phi)+w*sqrt(other));
            v[i]=a.x*a.ref/temp;
            pressure.d[i]+=v[i];
            pressure.q[i]+=a.air*RA+a.vap*RV;
            pressure.link(i,g[i],g[i],ATM);
        }
        double[] p=pressure.solve();
        for(int i=0;i<n;i++) {
            if(!(p[i]>0)) throw new IllegalStateException("Gas pressure solve");
            double flux=flow[i]=g[i]*(p[i]-(i+1==n?ATM:p[i+1]));
            species.d[i]+=v[i]*p[i];
            species.q[i]+=c[i].air*RA;
            species.link(i,max(0,flux)+molecular[i],max(0,-flux)+molecular[i],ext);
        }
        double[] y=species.solve();
        double[] air=new double[n],vapor=new double[n],heat=new double[n];
        double ma=0,mv=0;
        for(int i=0;i<n;i++) {
            if(!(y[i]>=0 && y[i]<=1+1e-12)) throw new IllegalStateException("Gas fraction solve");
            double upper=i+1==n?ext:y[i+1];
            double dry=flow[i]*(flow[i]>0?y[i]:upper)+molecular[i]*(y[i]-upper);
            double a=dry/RA,b=(flow[i]-dry)/RV;
            double hot=c[i].b.temperatureC,cold=i+1==n?env.airC():c[i+1].b.temperatureC;
            double loss=max(0,a)*CA*hot+max(0,b)*vaporH(hot);
            double gain=max(0,-a)*CA*cold+max(0,-b)*vaporH(cold);
            air[i]-=a; vapor[i]-=b; heat[i]-=loss-gain;
            if(i+1==n) {
                ledger.outAir+=max(a,0); ledger.outV+=max(b,0);
                ledger.inAir+=max(-a,0); ledger.inV+=max(-b,0);
                ledger.loss+=loss; ledger.gain+=gain;
            } else {
                air[i+1]+=a; vapor[i+1]+=b; heat[i+1]+=loss-gain;
                ma+=abs(a); mv+=abs(b);
            }
        }
        for(int i=0;i<n;i++) {
            double a=y[i]*p[i]*v[i]/RA,b=(1-y[i])*p[i]*v[i]/RV;
            if(!(a>0 && b>=0 && abs(a-c[i].air-air[i])<1e-13 && abs(b-c[i].vap-vapor[i])<1e-13))
                throw new IllegalStateException("Gas face budget "+i+" air "+a+" steam "+b);
            air[i]=a; vapor[i]=b;
        }
        return new Flow(air,vapor,heat,ma,mv);
    }
}
