package org.gastronomica;

import static java.lang.StrictMath.*;

/**
 * Saturated confined consolidation, version 1. A sealed origin and a porous
 * piston. Coordinate, volume, time, pressure and energy use m, m³, s, Pa, J.
 * Compression is positive. No shear, capillary pressure or heat equation.
 * Each advance returns a new record. Unaccepted loads never change the parent.
 */
public final class ConfinedColumn {
    private static void require(boolean ok) {
        if (!ok) throw new IllegalArgumentException("invalid column input");
    }

    /** Reference liquid fraction, stiffness (Pa), stress exponent (0 for
     * linear), hydraulic mobility (m²/(Pa s)), mobility exponent. */
    public record Law(double porosity, double modulus, double stiffening,
                      double mobility, double exponent) {
        public Law {
            require(porosity>0 && porosity<1 && modulus>0 && mobility>0 &&
                    (stiffening==0 || stiffening>=1) && exponent>=0 &&
                    Double.isFinite(modulus+mobility+stiffening+exponent));
        }
        private void admissible(double e) {
            if (!(e>=0 && e<porosity)) throw new ArithmeticException("outside compressed saturated domain");
        }
        /** Effective compressive stress in Pa. */
        public double stress(double e) {
            admissible(e);
            return stiffening==0 ? modulus*e :
                    modulus/stiffening*expm1(-stiffening*log1p(-e))/(1-e);
        }
        /** Constrained tangent stiffness in Pa. */
        public double tangent(double e) {
            admissible(e);
            return stiffening==0 ? modulus :
                    (modulus+(stiffening+1)*(1-e)*stress(e))/((1-e)*(1-e));
        }
        /** Recoverable energy per reference volume in Pa. */
        public double potential(double e) {
            admissible(e);
            if (stiffening==0) return modulus*e*e/2;
            double u=-stiffening*log1p(-e);
            return modulus/(stiffening*stiffening)*(u<1e-4 ?
                    u*u*(.5+u*(1./6+u*(1./24+u/120))) : expm1(u)-u);
        }
        /** Current hydraulic mobility including the fluid viscosity. */
        public double hydraulic(double e) {
            admissible(e);
            return mobility*pow(1-e/porosity,exponent);
        }
    }

    /** Chamber storage in m³/Pa, initial stock in m³, inlet resistance in
     * Pa s/m³. Zero compliance denotes a prescribed zero-pressure drain. */
    public record Receiver(double compliance, double stock, double inletResistance) {
        public Receiver {
            require(compliance>=0 && stock>=0 && inletResistance>=0 &&
                    Double.isFinite(compliance+stock+inletResistance));
            require((compliance==0)==(stock==0));
        }
    }

    /** Current compression by material layer and signed downstream accounting.
     * Bath exchange is positive outwards. Work and losses are cumulative. */
    public record State(double seconds, double load, double[] compression,
                        double pressure, double bath, double work, double drag,
                        double integrationLoss) {
        public State {
            compression=compression.clone();
            require(seconds>=0 && load>=0 && drag>=0 && integrationLoss>=0);
            require(compression.length>0);
            for(double e:compression) require(e>=0 && e<1);
            for (double x:new double[]{seconds,load,pressure,bath,work,drag,integrationLoss})
                require(Double.isFinite(x));
        }
        @Override public double[] compression() { return compression.clone(); }
        /** Compression of one material interval. */
        public double at(int i) { return compression[i]; }
    }

    /** Rates (m³/s) point from sealed face towards piston, last face
     * to chamber. Drain rate measures exchange with the external bath. */
    public record Step(State state, double[] rate, double drain, int iterations,
                       double maxBalanceVolume) {
        public Step { rate=rate.clone(); }
        @Override public double[] rate() { return rate.clone(); }
    }

    private final Law[] laws;
    private final Receiver well;
    private final double dx,area,v;
    private final boolean moving;
    private final int n;

    /** Equal reference intervals. A fixed hydraulic metric is a linearisation
     * control only. Volumes always follow the skeleton. */
    public ConfinedColumn(double height, double area, Law[] layers, Receiver well,
                          boolean moving) {
        n=layers.length;
        require(n>0 && height>0 && area>0 && Double.isFinite(height*area) && height*area/n>0);
        laws=layers.clone();
        for (Law l:laws) require(l!=null);
        require(well!=null);
        dx=height/n;
        this.area=area;
        v=dx*area;
        this.well=well;
        this.moving=moving;
    }

    /** Uniform zero pressure, zero load reference. */
    public State start() { return new State(0,0,new double[n],0,0,0,0,0); }

    /** Elastic plus chamber energy, J. */
    public double energy(State s) {
        require(s.compression.length==n);
        double sum=.5*well.compliance*s.pressure*s.pressure;
        for(int i=0;i<n;i++) sum+=v*laws[i].potential(s.at(i));
        return sum;
    }

    /** Net liquid volume error relative to the initial reference, m³. */
    public double residual(State s) {
        require(s.compression.length==n);
        double sum=s.bath+well.compliance*s.pressure;
        for(double e:s.compression) sum-=v*e;
        return sum;
    }

    /** Backward Euler in pressure with old geometry resistance.
     * The applied stress is constant during this step. Outlet conductance
     * in m³/(s Pa) can be zero, and must be zero for a prescribed drain. */
    public Step advance(State old, double dt, double load, double outlet) {
        return solve(old,dt,load,outlet,false);
    }

    /** Same physical equations, with independent effective stress and face
     * updates to reduce cancellation at high hydraulic Courant numbers.
     * Closes strain, stress and each Darcy jump separately. */
    public Step advanceMixed(State old,double dt,double load,double outlet){
        return solve(old,dt,load,outlet,true);
    }

    private Step solve(State old,double dt,double load,double outlet,boolean mixed){
        boolean chamber=well.compliance>0;
        require(old.compression.length==n && dt>0 && old.seconds+dt>old.seconds &&
                load>=0 && outlet>=0 && Double.isFinite(dt+load+outlet) &&
                (chamber || (outlet==0 && old.pressure==0)));
        if (chamber && !(well.stock+well.compliance*old.pressure>0))
            throw new ArithmeticException("chamber empty");
        int m=chamber?n+1:n;
        double[] e=old.compression(),g=new double[n+1],p=new double[n+1],flow=new double[n+1];
        double[] diag=new double[m],rhs=new double[m];
        double half=0;
        for(int i=0;i<n;i++){
            double right=dx*(moving?1-e[i]:1)/(2*area*laws[i].hydraulic(e[i]));
            if(i>0) g[i]=1/(half+right);
            half=right;
        }
        g[n]=1/(half+well.inletResistance);
        for(int i=1;i<=n;i++) if(!(g[i]>0 && Double.isFinite(g[i])))
            throw new ArithmeticException("unresolved resistance");
        p[n]=old.pressure;
        double[] stress=mixed?new double[n]:null;
        double[] offset=mixed?new double[n]:null;
        if(mixed){
            for(int i=0;i<n;i++) stress[i]=laws[i].stress(e[i]);
            for(int i=1;i<=n;i++)
                flow[i]=g[i]*((i<n?stress[i]:load-p[n])-stress[i-1]);
        }
        double maxBalance=0;
        int it=0;
        for(;;){
            for(int i=0;i<n;i++) p[i]=load-laws[i].stress(e[i]);
            if(!mixed) for(int i=1;i<=n;i++) flow[i]=g[i]*(p[i-1]-p[i]);
            boolean closed=true;
            if(mixed) for(int i=0;i<n;i++){
                offset[i]=stress[i]-laws[i].stress(e[i]);
                if(abs(offset[i])>32*ulp(max(1,max(load,abs(stress[i]))))) closed=false;
            }
            maxBalance=0;
            for(int i=0;i<n;i++){
                rhs[i]=v*(e[i]-old.at(i))-dt*(flow[i+1]-flow[i]);
                diag[i]=v/laws[i].tangent(e[i])+dt*(g[i]+g[i+1]);
                maxBalance=max(maxBalance,abs(rhs[i]));
                if(mixed) rhs[i]+=v*offset[i]/laws[i].tangent(e[i]);
            }
            if(chamber){
                rhs[n]=well.compliance*(old.pressure-p[n])+dt*(flow[n]-outlet*p[n]);
                diag[n]=well.compliance+dt*(g[n]+outlet);
                maxBalance=max(maxBalance,abs(rhs[n]));
            }
            if(maxBalance<=v*2e-13 && closed) break;
            if(++it>25) throw new ArithmeticException("volume iteration failed");
            // Tridiagonal pressure correction. Incremental compliances are positive.
            for(int i=1;i<m;i++){
                double t=dt*g[i]/diag[i-1];
                diag[i]-=t*dt*g[i];
                rhs[i]+=t*rhs[i-1];
            }
            for(int i=m-1;i>=0;i--){
                if(i<m-1) rhs[i]+=dt*g[i+1]*rhs[i+1];
                rhs[i]/=diag[i];
                if(!(diag[i]>0 && Double.isFinite(rhs[i]))) throw new ArithmeticException("singular pressure correction");
            }
            double step=1;
            for(int i=0;i<n;i++){
                if(mixed) offset[i]=(offset[i]-rhs[i])/laws[i].tangent(e[i]);
                else rhs[i]/=-laws[i].tangent(e[i]);
                double de=mixed?offset[i]:rhs[i];
                if(de>0) step=min(step,.9*(laws[i].porosity-e[i])/de);
                if(de<0 && e[i]+de<0) throw new ArithmeticException("tensile response unsupported");
            }
            if(mixed){
                for(int i=0;i<n;i++){
                    flow[i+1]+=step*g[i+1]*(rhs[i]-(i+1<m?rhs[i+1]:0));
                    stress[i]-=step*rhs[i];
                    e[i]+=step*offset[i];
                }
            } else for(int i=0;i<n;i++) e[i]+=step*rhs[i];
            if(chamber) p[n]+=step*rhs[n];
        }
        if(chamber && !(well.stock+well.compliance*p[n]>0)) throw new ArithmeticException("receiver depleted");
        if(mixed) for(int i=1;i<=n;i++){
            double head=p[i-1]-p[i];
            double limit=128*ulp(max(1,max(load,max(abs(p[i-1]),abs(p[i])))));
            if(!(abs(head-flow[i]/g[i])<=limit)) throw new ArithmeticException("Darcy jump drift");
        }
        double work=0,drag=dt*outlet*p[n]*p[n];
        double loss=.5*well.compliance*(p[n]-old.pressure)*(p[n]-old.pressure);
        for(int i=0;i<n;i++){
            double delta=e[i]-old.at(i);
            work+=load*v*delta;
            drag+=dt*flow[i+1]*(p[i]-p[i+1]);
            loss+=v*(laws[i].stress(e[i])*delta-(laws[i].potential(e[i])-laws[i].potential(old.at(i))));
        }
        double drain=chamber?outlet*p[n]:flow[n];
        State next=new State(old.seconds+dt,load,e,p[n],old.bath+dt*drain,old.work+work,old.drag+drag,old.integrationLoss+loss);
        if(!Double.isFinite(energy(next)) || loss < -1e-12*max(1,abs(work)))
            throw new ArithmeticException("work outside domain");
        return new Step(next,flow,drain,it,maxBalance);
    }
}
