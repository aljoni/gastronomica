package org.gastronomica.studio;

import org.gastronomica.CellularSlab;
import org.gastronomica.Observation;
import org.gastronomica.studio.LabMesh.Vertex;
import java.awt.image.BufferedImage;
import static java.lang.Math.*;

/**
 * Per-monitor CPU fallback. Same kitchen, material surfaces, camera and mm
 * coordinates as the accelerated scene. Illumination is vertex shaded and
 * illustrative. A cached background never contains a food reading.
 */
final class SoftwareCamera {
    private final LabMesh mesh=new LabMesh(64,null);
    private BufferedImage image;
    private Shot pose;
    private boolean flatPan,section;
    private double cy,sy,cp,sp,halfW,halfH,f,planeX,planeY;
    private final Vertex[] poly=new Vertex[4];
    private static final double NEAR=5;

    BufferedImage camera(NaturalRoom room,Shot next,int w,int h,Observation[] samples,
                         CellularSlab.Reading tin,int[] targets){
        if(w<1||h<1||w>8192||h>8192||(long)w*h>24_000_000L)
            throw new IllegalArgumentException("Invalid software frame dimensions");
        boolean flat=room.flow!=null,cut=Double.isFinite(room.tinCutZ);
        if(!next.equals(pose)||image==null||w!=image.getWidth()||h!=image.getHeight()
                ||flatPan!=flat||section!=cut){
            pose=next;flatPan=flat;section=cut;
            cy=cos(toRadians(next.yaw()));sy=sin(toRadians(next.yaw()));
            cp=cos(toRadians(next.pitch()));sp=sin(toRadians(next.pitch()));
            halfW=.5*w;halfH=.5*h;f=halfH/tan(toRadians(next.fov())*.5);
            planeX=hypot(halfW,f);planeY=hypot(halfH,f);
            image=null;
            var frame=mesh.perspective(this,w,h,pose);
            room.fixed(mesh);
            mesh.freeze();
            image=frame;
        }else mesh.restore();
        room.live(mesh,samples,tin,targets);
        return image;
    }

    // Rebuilding a camera pose need not shade the opposite side of the kitchen.
    // Reject primitives only if their entire bounding sphere misses a frustum plane.
    boolean outside(double x,double y,double z,double radius){
        var p=vertex(x,y,z,0,0,0);
        return p.d()+radius<NEAR||p.d()-radius>16_000
                ||f*abs(p.u())-halfW*p.d()>planeX*radius
                ||f*abs(p.v())-halfH*p.d()>planeY*radius;
    }

    // View-space x points right, y up, and d is the positive depth in front of the lens.
    Vertex vertex(double x,double y,double z,double r,double g,double b){
        x-=pose.x();y-=pose.y();z-=pose.z();
        double forward=sy*x+cy*z;
        return new Vertex(cy*x-sy*z,cp*y-sp*forward,pose.distance()-sp*y-cp*forward,r,g,b,0,0,0);
    }
    double screen(int station,int axis,double dx,double dz){
        var p=vertex(NaturalRoom.X[station]+dx,NaturalRoom.Y[station],NaturalRoom.Z[station]+dz,0,0,0);
        if(p.d()<NEAR||p.d()>16_000)return -9999;
        return axis==0?halfW+f*p.u()/p.d():halfH-f*p.v()/p.d();
    }

    // Intersect edges before dividing by d. Use a common in-to-out direction
    // to avoid differing floating-point roundoff along shared edges.
    private static Vertex edge(Vertex a,Vertex b){
        if(a.d()<NEAR)return edge(b,a);
        double t=(a.d()-NEAR)/(a.d()-b.d());
        return new Vertex(a.u()+(b.u()-a.u())*t,a.v()+(b.v()-a.v())*t,NEAR,
                a.r()+(b.r()-a.r())*t,a.g()+(b.g()-a.g())*t,a.b()+(b.b()-a.b())*t,0,0,0);
    }
    void triangle(Vertex a,Vertex b,Vertex c){
        boolean i=a.d()>=NEAR,j=b.d()>=NEAR,k=c.d()>=NEAR;
        if(i&&j&&k){project(a,b,c);return;}
        if(!(i||j||k))return;
        int n=0;
        if(i)poly[n++]=a;
        if(i!=j)poly[n++]=edge(a,b);
        if(j)poly[n++]=b;
        if(j!=k)poly[n++]=edge(b,c);
        if(k)poly[n++]=c;
        if(k!=i)poly[n++]=edge(c,a);
        project(poly[0],poly[1],poly[2]);
        if(n==4)project(poly[0],poly[2],poly[3]);
    }
    private void project(Vertex a,Vertex b,Vertex c){
        double ad=1/a.d(),bd=1/b.d(),cd=1/c.d();
        mesh.raster(a,b,c,halfW+f*ad*a.u(),halfH-f*ad*a.v(),ad,
                halfW+f*bd*b.u(),halfH-f*bd*b.v(),bd,
                halfW+f*cd*c.u(),halfH-f*cd*c.v(),cd);
    }
}
