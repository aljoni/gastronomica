package org.gastronomica.studio;

import java.awt.*;
import java.awt.geom.*;
import static java.lang.Math.*;
import static org.gastronomica.studio.Look.*;

/**
 * Read-only, pan-plane annotation of a recorded input. No pointer samples,
 * wall time, camera settings or intermediate food states are inferred here.
 */
final class ReplayBlade {

    /** Millimetres and elapsed simulated seconds since the stroke command. */
    record Stroke(double x0,double z0,double x1,double z1,double phase) {
        double progress(){return clamp(phase/.9,0.,1.);}
        double x(){return x0+progress()*(x1-x0);}
        double z(){return z0+progress()*(z1-z0);}
    }

    @FunctionalInterface
    interface Projection { Point2D point(double x,double z); }

    // FlowLayer.motion uses the centre of a 38 × 64 mm footprint.
    // PanSheet.pose / MovingBed.push use its leading edge instead.
    private final Stroke s;
    private final Projection view;
    private final double ux,uz,front;

    ReplayBlade(Stroke s,boolean flow,Projection view){
        this.s=s;this.view=view;
        double length=hypot(s.x1-s.x0,s.z1-s.z0);
        ux=(s.x1-s.x0)/length;uz=(s.z1-s.z0)/length;
        front=flow?19:0;
    }
    Point2D project(double along,double across){
        double d=along+front;
        return view.point(s.x()+ux*d-uz*across,s.z()+uz*d+ux*across);
    }
    private Path2D band(double back,double tip,double half){
        var path=new Path2D.Double();
        for(var p:new Point2D[]{project(back,-half),project(tip,-half),project(tip,half),project(back,half)}){
            if(path.getCurrentPoint()==null)path.moveTo(p.getX(),p.getY());
            else path.lineTo(p.getX(),p.getY());
        }
        path.closePath();
        return path;
    }

    static void plan(Graphics2D g,Stroke s,boolean flow,double cx,double cy,double scale,int bottom){
        if(s==null)return;
        var a=(Graphics2D)g.create();
        a.clip(new Rectangle(0,34,(int)(2*cx),max(0,bottom-34)));
        draw(a,s,flow,(x,z)->new Point2D.Double(cx+x*scale,cy+z*scale));
        a.dispose();
    }
    static void draw(Graphics2D g,Stroke s,boolean flow,Projection view){
        if(s==null||s.phase<0||s.phase>=1)return;
        var pose=new ReplayBlade(s,flow,view);
        var handle=pose.band(-89,-37,5);
        var blade=pose.band(-38,0,32);
        var path=new Line2D.Double(view.point(s.x0,s.z0),view.point(s.x1,s.z1));
        // NativeView.screen returns (-9999, -9999) behind its near plane.
        if(handle.getBounds2D().getMinX()<=-9999||blade.getBounds2D().getMinX()<=-9999||
           path.getBounds2D().getMinX()<=-9999)return;
        var a=(Graphics2D)g.create();
        // The last 0.1 s is clearance. Fade the overlay, never translate food.
        a.setComposite(AlphaComposite.SrcOver.derive((float)min(1,(1-s.phase)*10)));
        a.setStroke(new BasicStroke(3));a.setColor(new Color(9,17,20,170));a.draw(path);
        a.setStroke(new BasicStroke(1.5f,0,0,1,new float[]{5,4},0));a.setColor(WARM);a.draw(path);
        a.setStroke(new BasicStroke(1.3f));
        a.setColor(new Color(25,37,42,218));a.fill(handle);a.setColor(SUB);a.draw(handle);
        a.setColor(new Color(223,234,233,179));a.fill(blade);
        a.setColor(BG);a.draw(blade);
        a.setColor(COOL);a.fill(pose.band(-2,0,32));
        a.dispose();
    }
}
