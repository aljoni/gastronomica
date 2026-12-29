package org.gastronomica;

import java.util.Arrays;
import java.util.Locale;

/** Read-only event detectors on the unchanged level Lipids XV Fronts experiment. */
public final class Enclosure {
    private Enclosure() {}
    private static final double UM = 1e-6;
    private static void require(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    /** A set of columns on the same square plate. Heights are measured in metres. */
    private static final class Map {
        final int m;
        final double dx;
        final double[] height, bed;
        final int[] mark, queue;
        Map(int count) {
            m = count;
            dx = .06/m;
            height = new double[m*m];
            bed = new double[m*m];
            mark = new int[m*m];
            queue = new int[m*m];
        }
        void read(IslandFilm film) {
            for (int k=0; k<m*m; k++) {
                height[k] = film.height(k);
                bed[k] = film.thicknessSolid(k);
            }
        }

        // Conservative overlap of the open part of each fine OR coarse source cell.
        // Reconstruct uniform total depth on the open part of each target square.
        void project(IslandFilm f) {
            Arrays.fill(height,0);
            int n = f.nx();
            double x0 = f.low()+.02, x1 = f.high()+.02;
            for (int k=0; k<n*n; k++) {
                if (f.mass(k)==0) continue;
                int p = k%n, q = k/n;
                for (int i=p*m/n; i<((p+1)*m+n-1)/n; i++) {
                    double l = Math.max(i*dx,p*f.dx()), r = Math.min((i+1)*dx,(p+1)*f.dx());
                    for (int j=q*m/n; j<((q+1)*m+n-1)/n; j++) {
                        double b = Math.max(j*dx,q*f.dx()), t = Math.min((j+1)*dx,(q+1)*f.dx());
                        height[i+j*m] += f.height(k)*area(l,r,b,t,x0,x1);
                    }
                }
            }
            double mass = 0;
            for (int j=0; j<m; j++) for (int i=0; i<m; i++) {
                int k = i+j*m;
                mass += height[k]*IslandFilm.RHO;
                double open = area(i*dx,(i+1)*dx,j*dx,(j+1)*dx,x0,x1);
                if (open>0) height[k] /= open;
                else require(height[k]==0,"Projected blocked volume");
            }
            require(Math.abs(mass-f.mass())<=1e-11*f.mass(),"Projection mass");
        }
        static double area(double l,double r,double b,double t,double x0,double x1) {
            double x = Math.max(0,Math.min(x1,r)-Math.max(x0,l));
            double y = Math.max(0,Math.min(x1,t)-Math.max(x0,b));
            double a = (r-l)*(t-b)-x*y;
            require(a>=0,"Area");
            return a;
        }

        boolean blockedEscape(double limit, boolean diagonal) {
            Arrays.fill(mark,0);
            int n=1;
            queue[0] = m/2+(m/2)*m;
            mark[queue[0]] = 1;
            for (int p=0; p<n; p++) {
                int u=queue[p];
                if (u<m || u>=m*(m-1) || u%m==0 || u%m==m-1) return false;
                for(int j=-1; j<=1; j++) for(int i=-1; i<=1; i++) {
                    if(!diagonal && i*j!=0) continue;
                    int v = u+i+j*m;
                    if(mark[v]==0 && height[v]<limit) {
                        mark[v]=1;
                        queue[n++]=v;
                    }
                }
            }
            return true;
        }

        // A nonzero winding cycle in the graph of overlapping mobile intervals.
        // For this centred square exclusion two face neighbours with positive
        // open area always share a nonzero aperture. No other obstacles allowed.
        boolean winds(double limit,boolean mobile) {
            Arrays.fill(mark,Integer.MIN_VALUE);
            for (int k=0; k<m*m; k++) {
                if (mark[k]!=Integer.MIN_VALUE || height[k]-(mobile?bed[k]:0)<limit) continue;
                mark[k]=0;
                int last=1;
                queue[0]=k;
                for (int p=0; p<last; p++) {
                    int u=queue[p];
                    for (int d=0; d<4; d++) {
                        if (d==0 && u%m==0 || d==1 && u%m==m-1 || d==2 && u<m || d==3 && u>=m*(m-1)) continue;
                        int v = u+switch(d){case 0 -> -1; case 1 -> 1; case 2 -> -m; default -> m;};
                        double z = mobile?Math.max(bed[u],bed[v]):0;
                        if(Math.min(height[u],height[v])-z<limit) continue;
                        int w = mark[u];
                        if (u%m>=m/2) w += v/m==m/2 && u/m==m/2-1 ? 1
                                : u/m==m/2 && v/m==m/2-1 ? -1 : 0;
                        if (mark[v]==Integer.MIN_VALUE) {
                            mark[v]=w;
                            queue[last++]=v;
                        } else if (mark[v]!=w) return true;
                    }
                }
            }
            return false;
        }
    }

    private static void controls() {
        Map a=new Map(12);
        for(int j=3; j<=8; j++) for(int i=3; i<=8; i++)
            if(i==3 || j==3 || i==8 || j==8) a.height[i+12*j]=4*UM;
        int k=3+12*3;
        require(a.blockedEscape(UM,true) && a.winds(UM,true),"Full loop");
        a.height[k]=0;
        require(a.blockedEscape(UM,false) && !a.blockedEscape(UM,true) && !a.winds(UM,true),"Diagonal gap");
        a.height[k]=8*UM;
        a.bed[k]=5*UM;
        require(a.winds(UM,false) && !a.winds(UM,true),"Disjoint liquid levels");
        a.bed[k]=2*UM;
        require(a.winds(UM,true),"Liquid bridge");
        a.height[k+2]=0;
        require(!a.blockedEscape(UM,false) && !a.winds(UM,true),"Side gap");
    }

    private static void sample(int n,int m,double dt,double mu,int stop) {
        IslandRig rig=new IslandRig(n,m,true,true,false,1,false);
        Map a=new Map(m), coarse=new Map(30), fine=new Map(60);
        double t1=-1,t10=-1,t4=-1,tLiquid=-1,tLost=-1,t2mm=-1,t1mm=-1;
        double corner=-1,alone=-1,inputDepth=-1,injection=0,seen=0,area=0,side=0,d=0;
        int index=-1, shifts=0;
        for (int s=0; s*dt<stop; s++) {
            rig.advance(dt,s*dt<240?55:15,0,0,IslandRig.Gate.OPEN,IslandRig.ACCESS,0,dt,mu,0,false);
            IslandFilm f=rig.film();
            if (f.mass()==0) continue;
            double t=rig.time();
            a.read(f);
            boolean ring=a.blockedEscape(UM,true);
            require(ring==a.winds(UM,false),"Edge graph disagrees with dry diagonal search");
            boolean wet=a.winds(UM,true);
            require(!wet || ring,"Inconsistent mobile loop");
            if(tLiquid<0 && wet) tLiquid=t;
            if(tLiquid>=0 && tLost<0 && !wet) tLost=t;
            if(t4<0 && a.blockedEscape(UM,false)) t4=t;
            if(t10<0 && a.blockedEscape(10*UM,true)) t10=t;
            if(t2mm<0) {
                coarse.project(f);
                if (coarse.blockedEscape(UM,true)) t2mm=t;
            }
            if(t1mm<0) {
                fine.project(f);
                if (fine.blockedEscape(UM,true)) t1mm=t;
            }
            if(t1<0 || alone<0) {
                int p=m/2+f.ring(), k=p+m*p;
                if(index<0) index=k;
                if(index!=k) shifts++;
                index=k;
                injection += dt*rig.rate(k);
                double open=f.access(k)*f.dx()*f.dx();
                if(alone<0 && shifts==0 && injection >= IslandFilm.RHO*UM*open) alone=t;
                if(corner<0 && a.height[k]>=UM) corner=t;
                if(t1<0 && ring) {
                    require(shifts==0,"Corner shifted before first enclosure");
                    t1=t;
                    seen=a.height[k]/UM;
                    d=-f.low()*1e3;
                    area=open*1e6;
                    side=Double.POSITIVE_INFINITY;
                    for (int j=m/2; j<p; j++) side=Math.min(side,a.height[p+j*m]/UM);
                    inputDepth=injection/(IslandFilm.RHO*open*UM);
                }
            }
        }
        rig.audit();
        require(t1>=0 && t10>=t1 && t4<=t1 && t4>0 && corner>0 && alone>0,"Unreached or inconsistent onset");
        System.out.printf(Locale.ROOT,"%d,%d,%.4f,%.1f,%d,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.7g,%.7g,%.7g,%.7g,%.7g,%d,%d%n",
                n,m,dt,mu,stop,rig.firstRelease(),t1,t10,t4,tLiquid,tLost,t2mm,t1mm,corner,alone,d,area,seen,inputDepth,side,
                a.winds(UM,false)?1:0,a.winds(UM,true)?1:0);
    }

    public static void main(String[] args) {
        controls();
        System.out.println("body,plate,split_s,mu_Pas,end_s,first_s,ring1_s,ring10_s,dry4_s,liquid_s,lost_s,avg2mm_s,avg1mm_s,corner_s,input_s,d_mm,open_mm2,corner_um,input_um,min_side_um,end_ring,end_liquid");
        for(int m:new int[]{18,24,30,48,60,96,120,144,192,240,288})
            sample(4,m,.25,1,m==30||m==96?480:m<=60?160:m<=192?90:78);
        for(int m:new int[]{30,96}) {
            for(double dt:new double[]{.5,.125,.0625}) sample(4,m,dt,1,m==30?150:90);
            for(double mu:new double[]{.5,2}) sample(4,m,.25,mu,m==30?160:100);
        }
        for(int n:new int[]{2,3,5,6}) sample(n,30,.25,1,150);
    }
}
