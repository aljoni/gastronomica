/**
 * Independent support check at dt=0.5 s. A space-time box replaces the
 * exponential inequality. All slab velocities are allowed at all times.
 * Does not use Barrier, Frozen, its layer numbers, or its pressure integral.
 */
final class EnvelopeAudit {
    public static void main(String[] args) {
        System.out.println("r,dt_s,launch_s,total_mm,coarse_bound_mm");
        for(int scale=1; scale<=3; scale++) {
            Coupled c=new Coupled("tracer",scale,.5);
            int stride=c.nx*c.ny;
            int lower=scale*stride,upper=2*lower;
            double[] top=new double[c.n],base=new double[c.n],speed=new double[c.n];
            double front=0,loose=0;
            while(c.time()<Coupled.END) {
                c.advance();
                if(c.time()%60==0 || c.time()==c.firstMatch)c.balance();
                if(c.time()<=300)continue;
                for(int j=0;j<c.inner;j++)if(c.v[j]==c.u[j]+stride) {
                    top[c.u[j]]=-c.network.second(j);
                    base[c.v[j]]=-c.network.second(j);
                }
                // By continuity of volume within the prescribed transfer step the
                // lower mobile stock is attained at one of its endpoints.
                double jump=0;
                for(int i=lower;i<upper;i++){
                    double finalStock=c.mob[1][i],initialStock=finalStock-c.delta[1][i];
                    double stock=Math.min(initialStock,finalStock);
                    if(!(stock>0))throw new AssertionError("dry");
                    speed[i]=1/stock;
                    jump=Math.max(jump,Math.max(base[i],top[i])*speed[i]);
                }
                // Any new maximum must pass through front. Bound its next
                // excursion by the largest nonnegative speed in this entire box.
                double next=0;
                for(int i=lower;i<upper;i++) {
                    int slab=2*scale-1-i/stride;
                    double l=Math.max(0,front-slab);
                    double r=Math.min(1,front+jump-slab);
                    if(l>r)continue;
                    double a=top[i]+(base[i]-top[i])*l;
                    double b=top[i]+(base[i]-top[i])*r;
                    next=Math.max(next,Math.max(a,b)*speed[i]);
                }
                front+=next;
                loose+=jump;
                if(!(front<scale))throw new AssertionError("box inconclusive");
            }
            System.out.println(scale+","+c.dt+",300,"+(10*front/scale)+","+(10*loose/scale));
        }
    }
}
