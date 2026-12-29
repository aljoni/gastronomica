package org.gastronomica;

import java.util.Arrays;
import java.util.Locale;

/**
 * Independent level, all-liquid strip. Compare the numerical wave, the
 * piecewise constant reconstruction of the exact wave and its true integral.
 */
public final class CompactFilm {
    private CompactFilm() {}
    private static final double H = .00025, R = .0025, X = .010;
    private static final double D = IslandFilm.RHO*IslandFilm.G/(12*IslandFilm.MU);
    private static final double T = 3*R*R/(40*D*H*H*H);
    private static final double LEFT = X+.004125, WIDTH = .001, LIMIT = 1e-6;
    private static final int END = 24;

    private static void require(boolean ok,String label) {
        if (!ok) throw new AssertionError(label);
    }

    // Integral from u to 1 of (1-s²)^(1/3). Substitute s=1-p³.
    private static double tail(double u,int panels) {
        if (u>=1) return 0;
        double h=StrictMath.cbrt(1-u)/panels;
        double sum=0;
        for (int i=1;i<=panels;i++) {
            double p=i*h, p3=p*p*p;
            sum += (i==panels?1:i%2==0?2:4)*p3*StrictMath.cbrt(2-p3);
        }
        return h*sum;
    }

    private static double exact(double age,double lo,double hi,int panels) {
        double r = R*StrictMath.pow(age/T,.2);
        if (hi<=X) return R*H*(tail((X-hi)/r,panels)-tail((X-lo)/r,panels));
        if (lo<X) return exact(age,lo,X,panels)+exact(age,X,hi,panels);
        return R*H*(tail((lo-X)/r,panels)-tail((hi-X)/r,panels));
    }

    // Integrate either the continuous solution or the cell-average reconstruction.
    private static double projected(double age,int m,int panels) {
        if (m==0) return exact(age,LEFT,LEFT+WIDTH,panels)/WIDTH;
        double dx=.060/m;
        double sum=0;
        for(int k=0; k<m; k++) {
            double width=overlap(k,dx);
            if(width>0) sum+=width*exact(age,k*dx,(k+1)*dx,panels)/dx;
        }
        return sum/WIDTH;
    }

    private static double overlap(int k,double dx) {
        return Math.max(0,Math.min(LEFT+WIDTH,(k+1)*dx)-Math.max(LEFT,k*dx));
    }

    private static double crossing(int m,int panels) {
        double lo=T, hi=T*END;
        require(projected(lo,m,panels)<LIMIT && projected(hi,m,panels)>=LIMIT,"Exact bracket");
        for(int i=0;i<60;i++) {
            double mid=(lo+hi)/2;
            if(projected(mid,m,panels)>=LIMIT) hi=mid;
            else lo=mid;
        }
        return hi-T;
    }

    private static void sample(int m,int refinement,boolean twoD) {
        double dx=.060/m;
        int stepsPerT = 4*(m/30)*(m/30)*refinement;
        int steps = (END-1)*stepsPerT;
        double dt=T/stepsPerT;
        require(4*D*dt*H*H*H/(dx*dx)<.2,"Explicit bound");
        double[] h=new double[m], layer=new double[m], next=new double[m];
        double continuous=crossing(0,512), reconstructed=crossing(m,512);
        require(Math.abs(continuous-crossing(0,256))<1e-7 && Math.abs(reconstructed-crossing(m,256))<1e-7,"Quadrature");
        for(int k=0;k<m;k++) h[k]=exact(T,k*dx,(k+1)*dx,512)/dx;
        double initial=Arrays.stream(h).sum();
        IslandFilm f=twoD?new IslandFilm(m,false,false):null;
        double[] plate=new double[twoD?m*m:0],debit=plate.clone();
        double kg=0;
        if(twoD) {
            Arrays.fill(plate,30);
            for(int k=0; k<m*m; k++) if(h[k%m]>0) {
                double v=h[k%m]*IslandFilm.RHO*dx*dx;
                f.add(k,v,0,v*(IslandFilm.OFFSET+30*IslandFilm.CP));
            }
            kg=f.mass();
        }
        double numeric=-1, reference=-1;
        for(int i=1;i<=steps;i++) {
            for(int k=0;k<m;k++) {
                double h2=h[k]*h[k];
                layer[k]=h2*h2;
            }
            System.arraycopy(h,0,next,0,m);
            for(int k=0;k<m-1;k++) {
                double v=dt*D*(layer[k]-layer[k+1])/(dx*dx);
                next[k]-=v;
                next[k+1]+=v;
            }
            double[] tmp=h; h=next; next=tmp;
            double q=0;
            for(int k=0;k<m;k++) {
                require(h[k]>=0 && h[k]<=H,"Depth bounds");
                q+=overlap(k,dx)*h[k];
            }
            if(numeric<0 && q>=LIMIT*WIDTH) numeric=i*dt;
            if(twoD) {
                f.step(dt,plate,debit,1);
                double w=0;
                for(int k=0;k<m;k++) w+=overlap(k,dx)*f.height(k);
                if(reference<0 && w>=LIMIT*WIDTH) reference=i*dt;
            }
        }
        require(numeric>=0 && Math.abs(Arrays.stream(h).sum()-initial)<1e-11*initial,"Strip inventory or event");
        double l1=0;
        for(int k=0;k<m;k++) l1+=Math.abs(h[k]-exact(END*T,k*dx,(k+1)*dx,512)/dx);
        if(twoD) {
            double error=0;
            for(int k=0;k<m*m;k++) error+=Math.abs(h[k%m]-f.height(k));
            require(error<1e-10*initial*m && reference==numeric,"Independent strip against full film");
            require(Math.abs(f.mass()-kg)<1e-11*kg && f.steps()==steps,"Plate inventory or subcycling");
        }
        System.out.printf(Locale.ROOT,"%d,%d,%.8f,%.8f,%.8f,%.8f,%.8f,%.8f,%.8g,%s%n",
                m,steps,dt,continuous,reconstructed,numeric,reconstructed-continuous,numeric-reconstructed,
                l1/initial,twoD?"pass":"omitted");
    }

    public static void main(String[] args) {
        System.out.println("plate,steps,dt_s,exact_s,projected_s,computed_s,projection_shift_s,solver_plus_clock_s,depth_rel_L1,full_2D");
        for(int m:new int[]{30,60,120,240,480,960,1920}) {
            sample(m,1,m<=120);
            sample(m,2,false);
        }
    }
}
