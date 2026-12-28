/**
 * Upper envelope for vertical travel through the 10 mm between marked boxes.
 * Velocity is reconstructed from face transfers. No physical dispersion.
 */
final class Barrier {
    final Coupled c;
    final int plane;
    final int[] lower,upper;
    final double[] warm={60,120,300},early=new double[3],depth=new double[3],crude=new double[3];
    final int[] slab;
    final double[] minMass={1,1,1};
    Barrier(Coupled solver) {
        c=solver;
        plane=c.nx*c.ny;
        slab=new int[warm.length];java.util.Arrays.fill(slab,2*c.r-1);
        lower=new int[c.n];upper=new int[c.n];
        java.util.Arrays.fill(upper,-1);java.util.Arrays.fill(lower,-1);
        for(int e=0;e<c.inner;e++)if(c.v[e]-c.u[e]==plane){
            upper[c.u[e]]=e;
            lower[c.v[e]]=e;
        }
    }
    void advance() {
        // Any marked mass already outside the source at lift is bounded by gross departure,
        // even if unknown within-source mixing allowed every outgoing parcel to be labelled.
        if(c.time()<=warm[warm.length-1]){
            double departure=0;
            for(int e=0;e<c.inner;e++){
                int a=c.u[e],b=c.v[e];
                if(c.tracked[a]!=c.tracked[b]){
                    double signed=c.network.second(e);
                    departure+=Math.max(c.tracked[a]?signed:-signed,0);
                }
            }
            for(int j=0;j<warm.length;j++)if(c.time()<=warm[j])early[j]+=departure;
        }
        for(int j=0;j<warm.length;j++)if(c.time()>warm[j]){
            // Loose speed-only bound over the first slab, including all x-y positions.
            double loose=0;
            for(int i=(2*c.r-1)*plane;i<2*c.r*plane;i++) {
                double m=c.mob[1][i]-Math.max(c.delta[1][i],0);
                if(!(m>0))throw new AssertionError("dry first layer");
                double hi=-c.network.second(upper[i]),lo=-c.network.second(lower[i]);
                loose=Math.max(loose,Math.max(hi,lo)/m);
            }
            crude[j]+=loose;
            while(slab[j]>=c.r){
                double top=0,beta=0;
                for(int i=slab[j]*plane;i<(slab[j]+1)*plane;i++){
                    double m=c.mob[1][i]-Math.max(c.delta[1][i],0);
                    if(!(m>0))throw new AssertionError("dry barrier");
                    double hi=-c.network.second(upper[i]),lo=-c.network.second(lower[i]);
                    minMass[j]=Math.min(minMass[j],m);
                    top=Math.max(top,((1-depth[j])*hi+depth[j]*lo)/m);
                    beta=Math.max(beta,Math.abs(lo-hi)/m);
                }
                // dProgress/dStep <= top + beta * progress since current front.
                depth[j]+=top*(beta>0?Math.expm1(beta)/beta:1);
                if(depth[j]<1)break;
                // At a layer crossing allow the entire step again in the following slab.
                slab[j]--;
                depth[j]=0;
            }
        }
    }
    String report(int j) {
        double distance=(2*c.r-1-slab[j]+depth[j])*10/c.r;
        return c.r+","+c.dt+","+warm[j]+","+early[j]*900e6+","+crude[j]+","+distance+","+
            minMass[j]+","+(slab[j]>=c.r?"excluded_after_lift":"inconclusive");
    }
    public static void main(String[] args) {
        System.out.println("r,dt_s,lift_s,gross_early_mg,loose_first_layer_widths,bound_mm,min_mobile_m3,conclusion");
        for(String arg:args) {
            String[] pair=arg.split(",");
            Coupled c=new Coupled("tracer",Integer.parseInt(pair[0]),Double.parseDouble(pair[1]));
            Barrier bound=new Barrier(c);
            while(c.time()<Coupled.END){
                c.advance();bound.advance();
                if(c.time()%60==0||c.time()==c.firstMatch)c.balance();
            }
            for(int j=0;j<bound.warm.length;j++)System.out.println(bound.report(j));
        }
    }
}
