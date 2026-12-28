package org.gastronomica.studio;

import org.gastronomica.PanSheet.*;
import org.gastronomica.studio.MaterialSurface.Point;
import java.util.List;
import static java.lang.Math.*;

/** Equivalent-area support only for an intact, close-packed admission.
 * Project measured column depths and colour with a compact distance kernel.
 * Never span a torn adjacency or a displaced or disconnected patch. */
final class Continuum {
    private Continuum(){}
    private static final int N=112, M=22;
    record Support(double radius,double volume,double pitch) {}
    static Support support(Reading s){
        if(s.parcels().size()!=37 || s.broken()!=0)return null;
        double area=0,volume=0,pitch=0;
        int contacts=0;
        for(var p:s.parcels()){
            if(p.gap()!=0||p.rupturedMask()!=0||p.flipped())return null;
            double a=sqrt(3)*.5*p.pitch()*p.pitch();
            area+=a;volume+=a*p.depth();pitch+=p.pitch();
            for(var q:s.parcels())if(p.id()<q.id()&&MaterialSurface.joined(p,q))contacts++;
        }
        if(contacts!=90)return null;
        // Compare relative centres against the uniform-pitch admission lattice.
        // Permit contraction of the whole sheet but no edge exchange, translation
        // or anisotropy exceeding the small positional tolerance.
        int id=0;
        for(int j=-3;j<=3;j++)for(int i=-3;i<=3;i++){
            if(i*i+i*j+j*j>9)continue;
            var p=s.parcels().get(id++);
            double ref=pitch/37;
            if(hypot(p.x()/ref-(i+.5*j),p.z()/ref-j*sqrt(3)/2)>.08)return null;
        }
        double r=sqrt(area/(N*.5*sin(2*PI/N)));
        if(r>.099||!(r>0))return null;
        return new Support(r*1000,volume*1e9,pitch*1000/37);
    }
    // Smooth angular support from the observed planar sample cloud.
    // The eighth power weights the outer tangencies. The polygon area
    // constraint is exact before rasterisation. No angular noise or clock.
    static double[] envelope(Reading s,Support u,int segments){
        double[] a=new double[segments];
        double area=0;
        for(int i=0;i<segments;i++){
            double t=i*2*PI/segments,x=cos(t),z=sin(t);
            for(var p:s.parcels()){
                double beyond=max(0,1000*(x*p.x()+z*p.z()+p.pitch()*.5));
                double d=beyond*beyond;d*=d;
                a[i]+=d*d;
            }
            a[i]=sqrt(sqrt(sqrt(a[i])));
        }
        for(int i=0;i<segments;i++)area+=a[i]*a[(i+1)%segments]*.5*sin(2*PI/segments);
        double scale=u.radius*sqrt(.5*N*sin(2*PI/N)/area);
        for(int i=0;i<segments;i++){
            a[i]*=scale;
            if(!(a[i]>0&&a[i]<=99))throw new IllegalArgumentException("Outside pan");
        }
        return a;
    }

    static double draw(Reading s,Support u,MaterialSurface.Sink sink){
        return sample(s,u,sink,N,M);
    }
    static double sample(Reading s,Support u,MaterialSurface.Sink sink,int N,int M){
        double[] rim=envelope(s,u,N);
        List<Parcel> cells=s.parcels();
        int[] tint=cells.stream().mapToInt(MaterialSurface::surfaceTint).toArray();
        int[] style=cells.stream().mapToInt(p->{
            var c=p.cells().getLast();
            return 16+SheetDisplay.glaze(c.moisture(),c.coagulated(),c.gelatinized());
        }).toArray();
        Point[][] grid=new Point[M+1][N];
        for(int j=0;j<=M;j++)for(int i=0;i<N;i++){
            double a=i*2*PI/N,r=rim[i]*(j==M?1:(j/(M-1.))*.988);
            double x=r*cos(a),z=r*sin(a);
            double d=0,w=0,red=0,g=0,b=0,f=0;
            for(int k=0;k<cells.size();k++){
                var p=cells.get(k);
                double dx=x-1000*p.x(),dz=z-1000*p.z();
                double t=1-(dx*dx+dz*dz)/(2.25*u.pitch*u.pitch);
                if(t<=0)continue;
                // Compact Shepard interpolation gives a local sample priority at its centre.
                t=t*t*t/(.0025+(dx*dx+dz*dz)/(u.pitch*u.pitch));
                w+=t; d+=t*p.depth()*1000;
                red+=t*(tint[k]>>16&255);g+=t*(tint[k]>>8&255);b+=t*(tint[k]&255);
                f+=t*style[k];
            }
            if(!(w>0))throw new IllegalArgumentException("Uncovered surface sample");
            int rgb=(int)round(red/w)<<16|(int)round(g/w)<<8|(int)round(b/w);
            grid[j][i]=new Point(x,d/w,z,0,1,0,rgb,(int)round(f/w));
        }
        double volume=0;
        for(int j=1;j<=M;j++)for(int i=0;i<N;i++){
            int k=(i+1)%N;
            volume+=prism(grid[j-1][i],grid[j-1][k],grid[j][i])+prism(grid[j][i],grid[j-1][k],grid[j][k]);
        }
        double scale=u.volume/volume;
        Point[][] raw=grid;
        grid=new Point[M+1][N];
        if(!(scale>.85 && scale<1.15))throw new IllegalArgumentException("Excessive surface correction");
        for(int j=0;j<=M;j++)for(int i=0;i<N;i++){
            var p=raw[j][i];
            var a=raw[j==0?0:j-1][i];var b=raw[min(M,j+1)][i];
            double slope=j==M?.85:(a.y()-b.y())/hypot(a.x()-b.x(),a.z()-b.z());
            double t=i*2*PI/N;
            grid[j][i]=new Point(p.x(),p.y()*scale,p.z(),slope*cos(t),1,slope*sin(t),p.tint(),p.glaze());
        }
        double exact=0;
        for(int j=1;j<=M;j++)for(int i=0;i<N;i++){
            int k=(i+1)%N;
            Point a=grid[j-1][i],b=grid[j-1][k],c=grid[j][i],d=grid[j][k];
            if(j>1)sink.face(a,b,c);
            sink.face(c,b,d);
            exact+=prism(a,b,c)+prism(c,b,d);
            if(j==M){
                var lo=side(c,u.radius);var hi=side(d,u.radius);
                sink.face(c,d,lo);sink.face(lo,d,hi);
            }
        }
        return exact;
    }
    private static double prism(Point a,Point b,Point c){
        return ((b.z()-a.z())*(c.x()-a.x())-(b.x()-a.x())*(c.z()-a.z()))*(a.y()+b.y()+c.y())/6;
    }
    private static Point side(Point a,double r){
        return new Point(a.x(),0,a.z(),a.x()/r,0,a.z()/r,a.tint(),a.glaze());
    }
}
