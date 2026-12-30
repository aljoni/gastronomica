package org.gastronomica.studio;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import static java.lang.Math.*;
import static org.gastronomica.studio.Look.*;

/** Two monitors share a world-space rig and physical playhead. Neither owns an editable Session. */
final class Director extends JComponent {
    private final Arrangement host;
    private final CineView a=new CineView(),b=new CineView();
    Shot manual;
    private int mx,my;
    boolean clean,split;
    int tier=2;
    private String failure;
    Director(Arrangement host){
        this.host=host;
        setMinimumSize(new Dimension(310,140));
        setPreferredSize(new Dimension(720,320));
        setOpaque(true);
        setToolTipText("Orbit by dragging · Shift-drag tracks · Scroll to dolly · Option-scroll (Mac) or Alt-scroll changes lens · Double-click follows the track");
        var mouse=new MouseAdapter(){
            public void mousePressed(MouseEvent e){mx=e.getX();my=e.getY();requestFocusInWindow();}
            public void mouseClicked(MouseEvent e){if(e.getClickCount()==2)set(null);}
            public void mouseDragged(MouseEvent e){
                Shot s=pose();
                double dx=e.getX()-mx,dy=e.getY()-my;mx=e.getX();my=e.getY();
                double yaw=s.yaw(),pitch=s.pitch(),x=s.x(),y=s.y(),z=s.z();
                if(e.isShiftDown()){
                    double k=s.planeHeight()/max(1,min(getHeight(),getWidth()*(paired()?.5:1)*9./16));
                    double u=toRadians(yaw),v=toRadians(pitch);
                    x-=k*(cos(u)*dx+sin(u)*sin(v)*dy);y+=k*dy*cos(v);z+=k*(sin(u)*dx-cos(u)*sin(v)*dy);
                }else{yaw=IEEEremainder(yaw-dx*.36,360);pitch=clamp(pitch+dy*.32,-89.9,89.9);}
                set(new Shot(clamp(x,-99999.,99999.),clamp(y,-99999.,99999.),clamp(z,-99999.,99999.),yaw,pitch,s.distance(),s.fov(),s.labels(),s.probe(),s.blade()));
            }
            public void mouseWheelMoved(MouseWheelEvent e){
                var s=pose();double factor=exp(e.getPreciseWheelRotation()*.052);
                set(new Shot(s.x(),s.y(),s.z(),s.yaw(),s.pitch(),
                    e.isAltDown()?s.distance():clamp(s.distance()*factor,10.,12000.),
                    e.isAltDown()?clamp(s.fov()*factor,1.,150.):s.fov(),s.labels(),s.probe(),s.blade()));
            }
        };
        addMouseListener(mouse);addMouseMotionListener(mouse);addMouseWheelListener(mouse);
    }
    void set(Shot s){manual=s;host.cameraState();repaint();}
    Shot pose(){return manual==null?host.clock.camera(host.show):manual;}
    boolean paired(){return split&&host.project.b()!=null;}
    static Shot plain(Shot s){return new Shot(s.x(),s.y(),s.z(),s.yaw(),s.pitch(),s.distance(),s.fov(),false,false,false);}
    protected void paintComponent(Graphics gr){
        var g=quality(gr);
        g.setColor(c(0x0a0e10));g.fillRect(0,0,getWidth(),getHeight());
        try{
            if(host.stateA==null||host.a==null){
                g.setColor(host.conflict?WARN:SUB);g.setFont(font(14,true));
                g.drawString(host.conflict?"Calculation stopped. Review the conflict below or undo.":"Calculating the kitchen…",24,getHeight()/2);return;
            }
            var s=pose();if(clean)s=plain(s);
            boolean compare=paired();
            int width=compare?(getWidth()-3)/2:getWidth();
            picture(g,0,width,s,a,host.stateA,host.a,compare?"A   /   EDIT":null);
            if(compare)picture(g,width+3,width,s,b,host.stateB,host.b,"B   /   REFERENCE");
            failure=null;
        }catch(RuntimeException e){
            failure=e.getMessage();g.setColor(WARN);g.drawString(fit(g,"View unavailable · "+failure,getWidth()-36),18,30);
        }finally{g.dispose();}
    }
    private void picture(Graphics2D g,int start,int width,Shot shot,CineView view,Session session,ScoreRun run,String badge){
        int band=badge==null?0:23;
        int unit=max(1,min(width/16,(getHeight()-band)/9)),w=unit*16,h=unit*9;
        int x=start+(width-w)/2,y=(getHeight()-h+band)/2;
        if(session!=null){
            var p=run.probe();
            BufferedImage frame=view.render(session,run.stroke(host.t),shot,w,h,tier,p.station()==3?p.x():Double.NaN,p.z(),
                    clean?Double.NaN:VisualTrack.tinCutZ(host.clock,host.show));
            if(!clean)VisualTrack.apply(frame,host.clock,host.show,session);
            g.drawImage(frame,x,y,null);
        }
        if(badge!=null){
            if(session==null)badge+="   /   OUT OF RANGE";
            g.setFont(font(11,true));g.setColor(BG);g.fillRoundRect(x+7,y-23,g.getFontMetrics().stringWidth(badge)+18,22,7,7);
            g.setColor(start==0?COOL:WARM);g.drawString(badge,x+16,y-8);
        }
    }
    /** One isolated monitor per render. Sample the shot and blade at presentation cadence, the food at settled ticks. */
    static final class Frames implements java.util.function.DoubleFunction<BufferedImage>{
        final ShowClock clock;final ScoreRun run;final CineView view=new CineView();final int w,h,tier;final boolean clean;
        Session last;
        Frames(ShowClock clock,ScoreRun run,int w,int h,int tier,boolean clean){
            this.clock=clock;this.run=run;this.w=w;this.h=h;this.tier=tier;this.clean=clean;
        }
        public BufferedImage apply(double p){
            double t=clock.physical(p);
            if(last==null||last.seconds()!=(int)t)last=run.at((int)t);
            var probe=run.probe();Shot s=clock.camera(p);
            var image=view.render(last,run.stroke(t),clean?plain(s):s,w,h,tier,probe.station()==3?probe.x():Double.NaN,probe.z(),
                    clean?Double.NaN:VisualTrack.tinCutZ(clock,p));
            return clean?image:VisualTrack.apply(image,clock,p,last);
        }
    }
}
