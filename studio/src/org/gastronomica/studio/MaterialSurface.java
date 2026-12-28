package org.gastronomica.studio;

import java.util.*;
import org.gastronomica.PanSheet.*;
import org.gastronomica.PanSheet;
import static java.lang.Math.*;

/**
 * Bounded reconstruction in millimetres. Pure function of an immutable reading.
 * No persistent mesh, visual clock, random particle state or solver feedback.
 * See Materials.md for geometric checks and optical assumptions.
 */
final class MaterialSurface {
    record Point(double x,double y,double z,double nx,double ny,double nz,int tint,int glaze) {}
    interface Sink { void face(Point a,Point b,Point c); }
    record Stats(int joined,int clipped,double volume,double reference,double maxAreaError,
                 double maxDepthCorrection,double maxVolumeError) {}
    private record XY(double x,double z) {
        XY plus(XY p){return new XY(x+p.x,z+p.z);}
        XY scale(double f){return new XY(x*f,z*f);}
        double dot(XY p){return x*p.x+z*p.z;}
        double cross(XY p){return x*p.z-z*p.x;}
    }
    private record Edge(XY normal,double offset,Parcel other,boolean joined){
        double distance(XY p){return p.dot(normal)-offset;}
    }
    private static final int SIDES=48;
    private static final double REACH=.58; // only slightly beyond a hex corner
    private static final XY[] DISC=new XY[SIDES];
    static {
        for(int i=0;i<SIDES;i++)DISC[i]=new XY(cos(i*2*PI/SIDES),sin(i*2*PI/SIDES));
    }

    static boolean joined(Parcel a,Parcel b){
        // The heat-contact stencil extends to 1.1 pitches. Optical sharing is narrower.
        double rest=(a.pitch()+b.pitch())*.5;
        if(abs(a.gap()-b.gap())>1e-9 || a.tornFrom(b.id()) || b.tornFrom(a.id()))return false;
        boolean attached=a.attachedTo(b.id()) && b.attachedTo(a.id());
        boolean wet=a.thermalGel()==0 && b.thermalGel()==0;
        return (attached||wet) && hypot(a.x()-b.x(),a.z()-b.z())<=rest*(attached?1.04:1.002);
    }
    // A second contact test for wet, unbroken surfaces. A separating axis
    // rejects overlap even inside the range of the thermal neighbour stencil.
    static boolean overlap(Parcel p,Parcel q){
        double dx=q.x()-p.x(),dz=q.z()-p.z();
        for(int i=0;i<3;i++){
            double a=p.angle()+i*PI/3;
            double along=abs(dx*cos(a)+dz*sin(a));
            double d=IEEEremainder(a-q.angle()-PI/6,PI/3);
            if(along>p.pitch()*.5+q.pitch()/sqrt(3)*cos(d)+1e-12)return false;
        }
        return true;
    }
    static boolean continuous(Parcel p,Parcel q){
        if(joined(p,q))return true;
        return p.gap()==q.gap() && p.thermalGel()==0 && q.thermalGel()==0 &&
            !p.tornFrom(q.id()) && !q.tornFrom(p.id()) &&
            hypot(p.x()-q.x(),p.z()-q.z())<.55*(p.pitch()+q.pitch()) &&
            overlap(p,q)&&overlap(q,p);
    }
    private static double turn(XY a,XY b,XY c){
        return (b.x-a.x)*(c.z-a.z)-(b.z-a.z)*(c.x-a.x);
    }
    private static ArrayList<XY> hull(ArrayList<XY> cloud){
        cloud.sort(Comparator.comparingDouble(XY::x).thenComparingDouble(XY::z));
        var out=new ArrayList<XY>();
        for(int side=0;side<=1;side++){
            int start=out.size();
            for(int i=0;i<cloud.size();i++){
                XY p=cloud.get(side==0?i:cloud.size()-1-i);
                int n=out.size();
                while(n>=start+2 && turn(out.get(n-2),out.get(n-1),p)<=1e-11)out.remove(--n);
                out.add(p);
            }
            out.remove(out.size()-1);
        }
        return out;
    }
    private static ArrayList<XY> clip(ArrayList<XY> poly,Edge plane){
        var out=new ArrayList<XY>();
        XY prev=poly.get(poly.size()-1);
        double a=plane.distance(prev);
        for(XY v:poly){
            double b=plane.distance(v);
            if((a>0)!=(b>0))out.add(prev.scale(b/(b-a)).plus(v.scale(-a/(b-a))));
            if(b<=0)out.add(v);
            prev=v;a=b;
        }
        return out;
    }
    private static double area(List<XY> v){
        double a=0;
        for(int i=0;i<v.size();i++)a+=v.get(i).cross(v.get((i+1)%v.size()));
        return a*.5;
    }
    private static final class Patch {
        final Parcel owner;
        final ArrayList<Edge> cuts=new ArrayList<>();
        final ArrayList<XY> ends=new ArrayList<>();
        final double pitch, target, x,z;
        Patch(Parcel p,List<Parcel> all,boolean smooth){
            double reach=smooth?.683:REACH;
            owner=p;pitch=p.pitch()*1000;x=p.x()*1000;z=p.z()*1000;
            target=sqrt(3)*pitch*pitch/2;
            double r=pitch*reach;
            for(var q:all){
                if(p.id()==q.id())continue;
                XY delta=new XY(q.x()*1000-x,q.z()*1000-z);
                double d=sqrt(delta.dot(delta)),s=reach*q.pitch()*1000;
                if(d>=r+s)continue;
                if(d<=abs(r-s))throw new IllegalArgumentException("Nested parcel centres");
                XY normal=delta.scale(1/d);
                // Radical axis of the two support disks. Each cut has an opposite on its peer.
                double a=(d*d+r*r-s*s)/(2*d);
                if(a<=0||a>=d)throw new IllegalArgumentException("Nonlocal support");
                boolean weld=smooth?continuous(p,q):joined(p,q);
                cuts.add(new Edge(normal,weld?a:min(a,pitch*.5),q,weld));
                if(weld){
                    // A longer shared chord approaches a tangent blend. Only
                    // extend along directly supported edges, never free disks.
                    double half=sqrt(max(0,r*r-a*a));
                    XY tangent=new XY(-normal.z,normal.x);
                    for(int sign:new int[]{1,-1})ends.add(normal.scale(a).plus(tangent.scale(half*sign)));
                }
            }
            // Never grow a cap outside the flat floor. Inscribed 96-gon.
            if(hypot(x,z)+r>1000*PanSheet.RADIUS*cos(PI/96)){
                for(int i=0;i<96;i++){
                    double a=(i+.5)*PI/48;
                    XY n=new XY(cos(a),sin(a));
                    double b=1000*PanSheet.RADIUS*cos(PI/96)-x*n.x-z*n.z;
                    if(b<r)cuts.add(new Edge(n,b,null,false));
                }
            }
        }
        ArrayList<XY> shape(double radius){
            var points=new ArrayList<XY>(ends.size()+SIDES);
            for(XY n:DISC)points.add(n.scale(radius));
            if(!ends.isEmpty()){points.addAll(ends);points=hull(points);}
            for(Edge cut:cuts)points=clip(points,cut);
            return points;
        }
        ArrayList<XY> outline(){
            // Grow the free perimeter while keeping common chords fixed.
            double lo=.38*pitch,hi=REACH*pitch;
            var poly=shape(lo);
            if(area(poly)<target*(1-1e-10)){
                for(int i=0;i<19;i++){
                    double mid=(lo+hi)/2;
                    poly=shape(mid);
                    if(area(poly)<target)lo=mid;else hi=mid;
                }
            }
            var clean=new ArrayList<XY>();
            for(int i=0;i<poly.size();i++){
                XY p=poly.get(i),q=poly.get((i+1)%poly.size());
                if(hypot(q.x-p.x,q.z-p.z)>1e-7)clean.add(p);
            }
            if(clean.size()<3||area(clean)<=0)throw new IllegalArgumentException("Collapsed outline");
            return clean;
        }
        Point pt(XY rel,double height,double outward,double up,int color,int finish){
            double a=outward/hypot(rel.x,rel.z);
            return new Point(x+rel.x,1000*owner.gap()+height,z+rel.z,a*rel.x,up,a*rel.z,color,finish);
        }
    }
    static int surfaceTint(Parcel p){
        // Approximate layer transmittance as a precomposite above a dark pan.
        // The actual graphics pass is opaque. No measured optical coefficients.
        int color=0x292d30;
        for(var c:p.cells()){
            color=IngredientSurface.wet(color,1000*c.thickness(),c.moisture(),c.protein(),
                c.fat(),c.coagulated(),c.gelatinized(),c.brown());
        }
        return color;
    }
    static Stats build(Reading reading,Sink sink){return build(reading,sink,false);}
    static Stats reconstruct(Reading reading,Sink sink){
        var support=Continuum.support(reading);
        if(support==null)return build(reading,sink,true);
        double v=Continuum.draw(reading,support,sink);
        return new Stats(90,-1,v,support.volume(),Double.NaN,Double.NaN,abs(v/support.volume()-1));
    }
    private static Stats build(Reading reading,Sink sink,boolean smooth){
        int seams=0,clipped=0;
        double total=0,volume=0,worst=0,change=0,relative=0;
        for(Parcel p:reading.parcels()){
            var patch=new Patch(p,reading.parcels(),smooth);
            var outline=patch.outline();
            int n=outline.size();
            double a=area(outline),h=1000*p.depth(),ref=patch.target*h;
            worst=max(worst,abs(a/patch.target-1));
            if(abs(a/patch.target-1)>1e-4)clipped++;
            var top=p.cells().get(p.cells().size()-1);
            int tint=surfaceTint(p),finish=16+SheetDisplay.glaze(top.moisture(),top.coagulated(),top.gelatinized());
            var boundary=new Point[n];var inner=new Point[n];var shared=new boolean[n];
            final double f=smooth?.61:.81;
            double fixedVolume=0;
            for(int i=0;i<n;i++){
                XY v=outline.get(i),w=outline.get((i+1)%n);
                double high=h;
                int count=1,r=tint>>16,g=tint>>8&255,b=tint&255;
                for(Edge e:patch.cuts)if(e.joined&&abs(e.distance(v))<1e-6){
                    if(abs(e.distance(w))<1e-6){shared[i]=true;seams++;}
                    high+=1000*e.other.depth();count++;
                    int c=surfaceTint(e.other);r+=c>>16;g+=c>>8&255;b+=c&255;
                }
                boolean free=count==1;
                double height=free?h-min(.15,.06*h):high/count;
                int rgb=((r/count)<<16)|((g/count)<<8)|(b/count);
                boundary[i]=patch.pt(v,height,free?.54:0,free?.84:1,rgb,finish);
            }
            // Integral of the piecewise-linear cap, divided into fan and frustum.
            // The unknown common interior height gets weight (1+f+f²)/3.
            double fraction=(1+f+f*f)/3;
            for(int i=0;i<n;i++){
                int j=(i+1)%n;
                double face=.5*outline.get(i).cross(outline.get(j));
                fixedVolume+=face*(1-fraction)*(.5*(boundary[i].y+boundary[j].y)-1000*p.gap());
            }
            // Anchor the observed depth at the centroid. A ring between the
            // centre and shared chord carries the integral correction.
            double centreShare=smooth?f*f/3:0;
            double centreHeight=((ref-fixedVolume)/a-centreShare*h)/(fraction-centreShare);
            if(!(centreHeight>0))throw new IllegalArgumentException("Surface outside interpolation range");
            change=max(change,abs(centreHeight-h));
            var centre=new Point(patch.x,p.gap()*1000+(smooth?h:centreHeight),patch.z,0,1,0,tint,finish);
            for(int i=0;i<n;i++)inner[i]=patch.pt(outline.get(i).scale(f),centreHeight,0,1,tint,finish);
            double actual=0;
            for(int i=0;i<n;i++){
                int j=(i+1)%n;
                Point u=inner[i],v=inner[j],s=boundary[i],t=boundary[j];
                Point mid=new Point((u.x+v.x+s.x+t.x)*.25,(u.y+v.y+s.y+t.y)*.25,
                    (u.z+v.z+s.z+t.z)*.25,(s.nx+t.nx)*.25,1,(s.nz+t.nz)*.25,
                    SheetDisplay.blend(tint,SheetDisplay.blend(s.tint,t.tint,.5),.5),finish);
                double ground=p.gap()*1000;
                actual+=emit(sink,centre,v,u,ground);
                actual+=emit(sink,u,v,mid,ground)+emit(sink,v,t,mid,ground);
                actual+=emit(sink,t,s,mid,ground)+emit(sink,s,u,mid,ground);
                // A third support can truncate nominally paired chords at
                // different endpoints. Close each patch independently down
                // to its support, even when part of the skirt is internal.
                if(smooth||!shared[i]){
                    XY a0=outline.get(i),b0=outline.get(j);
                    Point aa=patch.pt(a0,0,1,0,s.tint,finish),bb=patch.pt(b0,0,1,0,t.tint,finish);
                    Point st=patch.pt(a0,s.y-ground,.86,.51,s.tint,finish);
                    Point tt=patch.pt(b0,t.y-ground,.86,.51,t.tint,finish);
                    sink.face(aa,st,tt);sink.face(aa,tt,bb);
                }
            }
            relative=max(relative,abs(actual/ref-1));
            volume+=actual;total+=ref;
        }
        return new Stats(seams/2,clipped,volume,total,worst,change,relative);
    }
    private static double emit(Sink sink,Point a,Point b,Point c,double ground){
        double d=(b.z-a.z)*(c.x-a.x)-(b.x-a.x)*(c.z-a.z);
        sink.face(a,b,c);
        return d*((a.y-ground)+(b.y-ground)+(c.y-ground))/6;
    }
    static void draw(LabMesh mesh,Reading sheet){
        // Stage geometry first. A pathological support cannot leave a half-drawn mesh.
        var buffer=new ArrayList<Point>(12000);
        try{
            Sink sink=(a,b,c)->{buffer.add(a);buffer.add(b);buffer.add(c);};
            reconstruct(sheet,sink);
        }catch(IllegalArgumentException unsupported){
            SheetDisplay.draw(mesh,sheet);
            return;
        }
        for(int i=0;i<buffer.size();i+=3)mesh.surface(buffer.get(i),buffer.get(i+1),buffer.get(i+2));
    }
}
