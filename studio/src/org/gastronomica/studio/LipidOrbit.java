package org.gastronomica.studio;

import java.awt.*;
import java.awt.geom.*;
import static java.lang.Math.*;
import static org.gastronomica.studio.Look.*;
import static org.gastronomica.studio.LipidView.*;
import org.gastronomica.ThermalArray.Setup;

/** Orthographic map from original cubic cell coordinates to Swing logical points.
 * Camera moves, computational indices and A/B sampling remain fixed. */
record LipidOrbit(int azimuth, int elevation) {
    static final LipidOrbit HOME=new LipidOrbit(34,31);

    LipidOrbit {
        azimuth=floorMod(azimuth,360);
        elevation=clamp(elevation,12,80);
    }
    LipidOrbit offset(int yaw,int tilt){return new LipidOrbit(azimuth+yaw,elevation+tilt);}

    record Projection(AffineTransform top, double dz, int nearX, int nearY) {
        AffineTransform at(int x,int y){
            var t=new AffineTransform(top);
            t.translate(x,y);
            return t;
        }
        AffineTransform xz(int exposed){
            var t=at(0,nearY);
            return new AffineTransform(t.getScaleX(),t.getShearY(),0,-dz,t.getTranslateX(),t.getTranslateY()+exposed*dz);
        }
        AffineTransform yz(int exposed){
            var t=at(nearX,0);
            return new AffineTransform(t.getShearX(),t.getScaleY(),0,-dz,t.getTranslateX(),t.getTranslateY()+exposed*dz);
        }
    }
    Projection project(Setup s,Plane p,int cell,int width,int height) {
        int cols=count(s,p.h), rows=count(s,p.v);
        double cx=width/2., cy=height/2.-2;
        if(p!=Plane.BLOCK){
            double m=max(.1,min((width-48.)/cols,(height-140.)/rows));
            return new Projection(new AffineTransform(m,0,0,-m,cx-m*cols/2,cy+m*rows/2),0,0,0);
        }
        double a=toRadians(azimuth),e=toRadians(elevation);
        // Exact axial views hide the edge-on face and avoid nearly singular transforms.
        double c=azimuth%180==90?0:cos(a),v=azimuth%180==0?0:sin(a);
        double w=cols*abs(c)+rows*abs(v),h=(cols*abs(v)+rows*abs(c))*sin(e)+s.nz()*cos(e);
        double m=max(.1,min((width-48.)/w,(height-171.)/h)),dz=m*cos(e);
        var t=new AffineTransform(m*c,m*v*sin(e),m*v,-m*c*sin(e),
                cx,cy+15+dz*(s.nz()*.5-coord(s,cell,2)-1));
        t.translate(-cols*.5,-rows*.5);
        return new Projection(t,dz,v>0?cols:0,c>0?0:rows);
    }
    void caption(Graphics2D g,int w,boolean rotate) {
        g.setColor(SUB);g.setFont(font(11,true));
        String angles=fmt("Orbit %d°   ·   Tilt %d°",azimuth,elevation);
        g.drawString(angles,16,67);
        right(g,fit(g,rotate?"Drag to turn  ·  Double-click to reset":"Pick a cell  ·  Shift-drag to turn",
                w-42-g.getFontMetrics().stringWidth(angles)),w-16,67);
    }
}
