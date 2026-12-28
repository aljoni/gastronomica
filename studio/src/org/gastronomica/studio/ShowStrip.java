package org.gastronomica.studio;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import static java.lang.Math.*;
import static org.gastronomica.studio.Look.*;

/** Continuous presentation ruler. Unlike the score, holds visibly occupy time here. */
final class ShowStrip extends JSlider {
    private final Arrangement host;
    private static final Color VIOLET=c(0xc6b3ff),GREEN=c(0xb7db90);
    private ShowClock.View drag;
    private int start,mouse;
    ShowStrip(Arrangement h){
        super(0,100000);host=h;setOpaque(true);
        setUI(new javax.swing.plaf.basic.BasicSliderUI(this){
            @Override protected TrackListener createTrackListener(JSlider s){return new TrackListener(){};}
        });
        for(var m:getMouseListeners())removeMouseListener(m);
        for(var m:getMouseMotionListeners())removeMouseMotionListener(m);
        setPreferredSize(new Dimension(120,45));setBackground(BG);
        getAccessibleContext().setAccessibleName("Presentation seconds and view keys");
        setToolTipText("Scrub presentation time · Drag a green field key · Double-click the lower rail to add a view");
        var handler=new MouseAdapter(){
            public void mousePressed(MouseEvent e){
                if(!isEnabled()||!SwingUtilities.isLeftMouseButton(e))return;
                host.pause();start=mouse=e.getX();drag=hit(e);
                if(drag!=null)host.select(drag.cue().id());
                else {
                    host.present(pos(mouse));
                    if(e.getClickCount()==2&&e.getY()>=23)host.action("view",-1,(int)host.t);
                }
            }
            public void mouseDragged(MouseEvent e){
                if(!isEnabled())return;
                mouse=e.getX();if(drag==null)host.present(pos(mouse));else repaint();
            }
            public void mouseReleased(MouseEvent e){
                if(drag==null)return;
                var key=drag.cue();drag=null;repaint();
                if(!isEnabled()||abs(e.getX()-start)<3)return;
                host.attempt(()->{
                    double p=clamp(round(pos(e.getX())*1000)/1000.,0.,host.clock.length);
                    int tick=(int)host.clock.physical(p);
                    var args=new ArrayList<>(key.args());
                    args.set(1,Double.toString(max(0,p-host.clock.show(tick))));
                    host.edit(host.project.a().put(new Score.Cue(key.id(),tick,"view",args,key.enabled(),false)),key.id(),tick);
                });
            }
        };
        addMouseListener(handler);addMouseMotionListener(handler);
    }
    private int x(double p){return 65+(int)round(max(0,getWidth()-78)*p/max(1e-12,host.clock.length));}
    private double pos(int x){return host.clock.length*clamp((x-65.)/max(1,getWidth()-78),0.,1.);}
    private ShowClock.View hit(MouseEvent e){
        if(e.getY()<21)return null;
        int d=8;ShowClock.View best=null;
        for(var k:host.clock.views){int v=abs(x(k.at())-e.getX());if(v<d){d=v;best=k;}}
        return best;
    }
    public String getToolTipText(MouseEvent e){
        var key=hit(e);
        return key==null?fmt("Show %.3f s  ·  Sim %.3f s   /   Drag to scrub. Green keys control scientific views.",pos(e.getX()),host.clock.physical(pos(e.getX()))):
          fmt("%s    ·    Show %.3f s    ·    %.3f s fade    /    Drag to retime",key.cue().args().getFirst(),key.at(),key.fade());
    }
    protected void paintComponent(Graphics src){
        if(host==null||host.clock==null)return;
        Graphics2D g=quality(src);g.setColor(PANEL);g.fillRect(0,0,getWidth(),getHeight());
        g.setFont(font(10,true));g.setColor(VIOLET);g.drawString("SHOW",7,15);g.setColor(GREEN);g.drawString("VIEWS",7,36);
        var clock=host.clock;
        for(var k:host.project.a().lane("time")){
            double p=clock.show(k.second());int left=x(p),width=x(p+Double.parseDouble(k.args().get(1)))-left;
            if(width>0){g.setColor(c(0x493e57));g.fillRect(left,0,width,43);}
        }
        double step=1;
        for(int n:new int[]{1,2,5,10,15,30,60,120,300,600,1200,3600,10800,21600,86400,864000}){
            step=n;if(x(n)-x(0)>60||n>clock.length)break;
        }
        g.setFont(font(11,false));g.setColor(SUB);
        for(double p=0;p<=clock.length;p+=step)if(x(p)<getWidth()-29){g.drawString((int)p+"s",x(p)+3,15);g.drawLine(x(p),5,x(p),17);}
        g.setColor(GRID);g.drawLine(65,22,getWidth()-13,22);
        for(var k:host.project.a().lane("camera")){
            int x=x(clock.show(k.second()));g.setColor(VIOLET);g.fillRoundRect(x-3,19,6,6,2,2);
        }
        if(clock.views.isEmpty()){g.setColor(SUB);g.drawString("Double-click here to schedule a scientific view",69,37);}
        for(int i=0;i<clock.views.size();i++){
            var v=clock.views.get(i);int x=x(v.at());int end=x(i+1<clock.views.size()?clock.views.get(i+1).at():clock.length);
            g.setColor(v.cue().id()==host.selected?WARM:GREEN);g.fillPolygon(new int[]{x-5,x,x+5,x},new int[]{33,28,33,38},4);
            if(end-x>38)g.drawString(fit(g,v.cue().args().getFirst(),end-x-12),x+8,37);
        }
        g.setColor(INK);int head=x(host.show);g.drawLine(head,0,head,44);g.fillOval(head-3,0,7,7);
        if(drag!=null){g.setColor(WARM);g.drawLine(mouse,0,mouse,43);g.drawString(fmt("%.3f s",pos(mouse)),clamp(mouse+5,4,max(4,getWidth()-72)),15);}
        g.dispose();
    }
}
