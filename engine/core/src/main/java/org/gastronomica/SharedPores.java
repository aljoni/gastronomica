package org.gastronomica;

import java.util.Arrays;
import java.util.List;

/**
 * Two separately conserved liquid volumes in a network of one-sided compliant stores.
 * SI units. A caller owns the material, heat and tracer inventories and commits accepted
 * transfers simultaneously. No gravity, capillary jump, evaporation or resolved interface.
 * Build one instance per simulation. A negative receiver index of -1 is an ambient sink.
 */
public final class SharedPores {
    /** Reference volume in m3, gauge modulus in Pa and strict available volume in m3. */
    public record Store(double reference, double modulus, double limit) {
        public Store {
            if (!(reference>0 && modulus>0 && limit>=reference && Double.isFinite(limit)
                    && Double.isFinite(modulus/reference))) throw new IllegalArgumentException("storage");
        }
        /** Gauge pressure in Pa. */
        public double pressure(double volume,double relaxed) {
            if (!(volume>=0 && volume<=limit && relaxed>=0 && relaxed<=limit))
                throw new IllegalArgumentException("volume domain");
            return modulus * Math.max(0,volume-relaxed) / reference;
        }
        /** Recoverable work above the zero-pressure state, J. */
        public double energy(double volume,double relaxed) {
            return .5 * pressure(volume,relaxed)*Math.max(0,volume-relaxed);
        }
    }
    /** Conductances in m3/(Pa s) before availability and gate factors. */
    public record Path(int from,int to,double first,double second) {
        public Path {
            if (!(from>=0 && to>=-1 && from!=to && first>=0 && second>=0
                && Double.isFinite(first+second))) throw new IllegalArgumentException("path");
        }
    }
    /** A series-compliance test of a prescribed loss of relaxed volume in a closed, filled cell. */
    public record Support(double pressure,double outwardVolume,double storedJ) { }
    /** Split the imposed mismatch between the specimen and a compliant support. */
    public static Support support(double reference,double specimenPa,double supportPa,double loss) {
        if (!(reference>0 && specimenPa>0 && supportPa>=0 && loss>=0 && loss<=reference
            && Double.isFinite(reference+specimenPa+supportPa))) throw new IllegalArgumentException("support");
        double v=loss*(specimenPa/(specimenPa+supportPa));
        double p=supportPa*(v/reference);
        if (!Double.isFinite(p*loss)) throw new IllegalArgumentException("overflow");
        return new Support(p,v,.5*p*loss);
    }
    private final Store[] store;
    private final Path[] edge;
    private final double[] p,dv,row,spentA,spentB,a,b;
    private boolean valid;
    private double dissipated,maxFactor;
    /** Fixed topology. No assumptions about ingredient names or recipe. */
    public SharedPores(List<Store> stores,List<Path> paths) {
        store=stores.toArray(Store[]::new);
        edge=paths.toArray(Path[]::new);
        int n=store.length;
        if (n<1 || Arrays.asList(store).contains(null)) throw new IllegalArgumentException("stores");
        for (Path e:edge) if (e.from>=n || e.to>=n) throw new IllegalArgumentException("node index");
        p=new double[n];dv=new double[n];row=new double[n];spentA=new double[n];spentB=new double[n];
        a=new double[edge.length];b=new double[edge.length];
    }
    private void ready() { if (!valid) throw new IllegalStateException("No accepted step"); }
    /** Signed first volume along the indicated path, m3. */
    public double first(int e) { ready();return a[e]; }
    /** Signed second volume along the indicated path, m3. */
    public double second(int e) { ready();return b[e]; }
    /** Net volume gained at a node, m3. */
    public double change(int i) { ready();return dv[i]; }
    /** Decrease of hydraulic storage potential at fixed geometry, J. */
    public double loss() { ready();return dissipated; }
    /** Largest conductance row factor. */
    public double factor() { ready();return maxFactor; }

    /**
     * Calculate all face volumes from one old state. Total volume includes retained contents.
     * Gate factors in [0,1]. Quadratic mode additionally weights each mobile share by its
     * fraction of the two mobile volumes. Neither closure is a measured relative permeability.
     */
    public void solve(double dt,double[] total,double[] relaxed,double[] mobileA,
                      double[] mobileB,double[] gate,boolean quadratic) {
        valid=false;
        int n=store.length;
        if (!(Double.isFinite(dt) && dt>0 && total.length==n && relaxed.length==n &&
                mobileA.length==n && mobileB.length==n && gate.length==edge.length))
            throw new IllegalArgumentException("dimensions");
        for (int i=0;i<n;i++) {
            if (!(mobileA[i]>=0 && mobileB[i]>=0 && mobileA[i]+mobileB[i]<=total[i]))
                throw new IllegalArgumentException("mobile inventory");
            p[i]=store[i].pressure(total[i],relaxed[i]);
            dv[i]=row[i]=spentA[i]=spentB[i]=0;
        }
        for (int j=0;j<edge.length;j++) {
            Path e=edge[j];
            if (!(gate[j]>=0 && gate[j]<=1)) throw new IllegalArgumentException("gate");
            int u=e.from,v=e.to;
            double delta=p[u]-(v<0?0:p[v]);
            int d=delta>=0?u:v;
            double x=mobileA[d], y=mobileB[d];
            double fa=x/store[d].reference,fb=y/store[d].reference;
            if (quadratic && x+y>0) {fa*=x/(x+y);fb*=y/(x+y);}
            double ga=dt*gate[j]*e.first*fa,gb=dt*gate[j]*e.second*fb;
            a[j]=ga*delta;b[j]=gb*delta;
            double flow=a[j]+b[j];
            spentA[d]+=Math.abs(a[j]);spentB[d]+=Math.abs(b[j]);
            dv[u]-=flow;row[u]+=ga+gb;
            if (v>=0) {dv[v]+=flow;row[v]+=ga+gb;}
        }
        dissipated=maxFactor=0;
        for (int i=0;i<n;i++) {
            Store s=store[i];
            double f=row[i]*s.modulus/s.reference;
            if (!(f<=.5 && spentA[i]<=mobileA[i] && spentB[i]<=mobileB[i]))
                throw new IllegalArgumentException("unsafe hydraulic step, node "+i+" factor "+f);
            maxFactor=Math.max(f,maxFactor);
            double after=total[i]+dv[i];
            double end=s.pressure(after,relaxed[i]);
            // Integral of max(0,v-relaxed). Crossing the kink needs a shorter interval.
            double active = (total[i]>=relaxed[i] && after>=relaxed[i]) ? -dv[i]
                    : Math.max(0,total[i]-relaxed[i])-Math.max(0,after-relaxed[i]);
            dissipated+=.5*(p[i]+end)*active;
        }
        if (!Double.isFinite(dissipated) || dissipated<0)
            throw new IllegalStateException("negative or nonfinite work loss "+dissipated);
        valid=true;
    }
}
