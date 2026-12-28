package org.gastronomica.studio;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import javax.swing.SwingUtilities;
import static java.lang.Math.*;
import static org.gastronomica.studio.Look.*;

/**
 * A locked pan camera with a leading-edge cursor on the physical contact plane.
 * Coordinates in mm. Input never samples the display mesh, depth or colour buffer.
 * Only a valid release may send a command to the kitchen.
 */
final class DirectPan {
    static final double PITCH=toRadians(66), RANGE=580, AIM=24;
    private static final double S=sin(PITCH),C=cos(PITCH),DEPTH=RANGE+AIM*S;
    private final Workspace workspace;
    private final Studio app;
    private final Room room;
    boolean active;
    private Point2D.Double start,end;
    private long revision;
    private int width,height;

    DirectPan(Workspace w){workspace=w;app=w.host;room=w.room;}
    void toggle(){
        if(active){leave();app.status("Spatula put down. Drag to orbit or select Reset for the kitchen.",false);return;}
        if(app.replaying())return;
        if(app.lens.mode!=3||workspace.tin||app.selected!=3||app.session.panStation()!=3)
            throw new IllegalStateException("The spatula needs a spatial sheet in the pan.");
        app.pause();room.framePan();active=true;
        room.setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
        workspace.tools();room.requestFocusInWindow();
        app.status("Drag the leading edge inside the ring. Release advances all stations by 1 s. Esc puts the spatula down.",false);
    }
    void leave(){
        if(!active)return;
        active=false;cancel();
        room.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        workspace.tools();
    }
    void cancel(){start=end=null;room.repaint();}
    // Work in logical viewport coordinates. Render-tier pixel rounding must
    // not affect the endpoints or turn one physical operation into another.
    static double focal(int w,int h){return min(w,h)*2.04;}
    static double unit(int w,int h){return focal(w,h)/DEPTH;}
    private Point2D.Double project(double x,double z){
        int w=room.getWidth(),h=room.getHeight();
        if(room.quality()==0)return new Point2D.Double(w*.5+unit(w,h)*x,h*.5+unit(w,h)*z*S);
        double f=focal(w,h)/(DEPTH-z*C);
        return new Point2D.Double(w*.5+f*x,h*.5+f*(AIM*C+z*S));
    }
    Point point(double x,double z){
        var p=project(x,z);
        return new Point((int)round(p.x),(int)round(p.y));
    }
    private Point2D.Double ray(Point p){
        int w=room.getWidth(),h=room.getHeight();
        double u=(p.x-w*.5)/focal(w,h),v=(p.y-h*.5)/focal(w,h);
        // Intersection of the perspective ray with y=0 relative to the pan.
        // The portable orthographic view has parallel, inclined rays.
        if(room.quality()==0)return new Point2D.Double(u*DEPTH,v*DEPTH/S);
        double z=(v*DEPTH-AIM*C)/(S+v*C);
        return new Point2D.Double(u*(DEPTH-z*C),z);
    }
    private boolean plain(MouseEvent e){
        return !e.isShiftDown()&&!e.isControlDown()&&!e.isAltDown()&&!e.isMetaDown();
    }
    void press(MouseEvent e){
        cancel();
        if(app.replaying()||!plain(e)||!SwingUtilities.isLeftMouseButton(e)||app.running)return;
        var p=ray(e.getPoint());
        if(!(hypot(p.x,p.y)<=100)){app.status("Begin inside the dashed ring.",true);return;}
        revision=app.revision;width=room.getWidth();height=room.getHeight();
        start=end=p;
        app.status("Straight sweep preview. Release inside the ring to apply. Esc cancels.",false);
    }
    void drag(MouseEvent e){
        if(start==null)return;
        if(!plain(e)){cancel();return;}
        end=ray(new Point(max(0,min(width,e.getX())),max(0,min(height,e.getY()))));room.repaint();
    }
    private static boolean valid(Point2D.Double a,Point2D.Double b){
        return hypot(b.x,b.y)<=100&&a.distance(b)>=5;
    }
    void release(MouseEvent e){
        if(start==null)return;
        var a=start;var b=ray(e.getPoint());cancel();
        if(app.replaying()||!SwingUtilities.isLeftMouseButton(e)||!plain(e)||!active||!room.isShowing()||!room.contains(e.getPoint())||
            app.lens.mode!=3||app.selected!=3||workspace.tin||app.running||
            app.revision!=revision||width!=room.getWidth()||height!=room.getHeight()||
            app.session.panStation()!=3||!valid(a,b)){
            app.status("Stroke cancelled. Drag at least 5 mm inside the ring while paused.",false);return;
        }
        app.tryAction(()->{
            app.change(()->app.session.stroke(a.x,a.y,b.x,b.y),"Recorded 1 s sweep.");
            var flow=app.session.flow();
            if(flow!=null){
                app.status(fmt("All stations +1 s   ·   Sweep %.1f mm   ·   %d occupied cells touched   ·   %.2f g emulsion",a.distance(b),flow.touched(),1000*flow.emulsionKg()),false);
                return;
            }
            var bed=app.session.bed();
            app.status(fmt("All stations +1 s   ·   Sweep %.1f mm   ·   %d of 37 touched   ·   %.2f mm peak gap",
                a.distance(b),bed.bladeEngaged(),bed.maxGapM()*1000),false);
        });
    }
    private void vertex(Path2D path,double x,double z){
        var p=project(x,z);
        if(path.getCurrentPoint()==null)path.moveTo(p.x,p.y);else path.lineTo(p.x,p.y);
    }
    // A projected footprint on the pan plane, not a resolved blade or contact field.
    private Path2D band(double lo,double hi,double half){
        var p=new Path2D.Double();
        double l=start.distance(end),u=(end.x-start.x)/l,v=(end.y-start.y)/l;
        vertex(p,end.x+u*lo-half*v,end.y+v*lo+half*u);
        vertex(p,end.x+u*hi-half*v,end.y+v*hi+half*u);
        vertex(p,end.x+u*hi+half*v,end.y+v*hi-half*u);
        vertex(p,end.x+u*lo+half*v,end.y+v*lo-half*u);
        p.closePath();return p;
    }
    void drawReplay(Graphics2D g,boolean flow){
        ReplayBlade.draw(g,app.replayStroke(),flow,room::panProjection);
    }
    void draw(Graphics2D g){
        var ring=new Path2D.Double();
        for(int i=0;i<160;i++)vertex(ring,100*cos(i*PI/80),100*sin(i*PI/80));
        ring.closePath();
        g.setStroke(new BasicStroke(1.5f,0,0,1,new float[]{5,4},0));g.setColor(COOL);g.draw(ring);
        if(start==null)return;
        double length=start.distance(end);
        double edge=app.session.flowing()?19:0; // centre trajectory for FlowLayer, leading edge for legacy sheets
        if(length<.1)return;
        boolean ok=valid(start,end);
        g.setStroke(new BasicStroke(1.6f));
        g.setColor(new Color(125,221,213,55));g.fill(band(-length-edge,edge,32));
        g.setColor(new Color(14,26,32,170));g.fill(band(-82+edge,-36+edge,5));
        var face=band(-38+edge,edge,32);
        g.setColor(new Color(220,231,228,162));g.fill(face);g.setColor(BG);g.draw(face);
        g.setColor(ok?COOL:WARN);g.fill(band(-2+edge,edge,32));
        g.setColor(BG);g.fillRoundRect(10,10,246,34,12,12);
        g.setColor(ok?COOL:WARN);g.setFont(font(13,true));
        g.drawString(ok?fmt("Preview   /   %.1f mm  ·  +1 s",length):"Release cancels this stroke",22,32);
    }
}
