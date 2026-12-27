package org.gastronomica;

import java.awt.*;
import java.awt.geom.Path2D;
import javax.swing.JPanel;
import org.gastronomica.WokRun.Display;
import static org.gastronomica.WokChart.*;
import static org.gastronomica.WokLab.*;
import static java.lang.Math.*;

/** Read the selected parcel by immutable row identity even when other samples cross it. */
final class WokProbe extends JPanel {
    final WokChart view;
    WokProbe(WokChart view) {
        this.view=view;
        setOpaque(false);
        setPreferredSize(new Dimension(300,360));
    }
    private static void datum(Graphics2D g, String label, String readout, int x, int y, Color c) {
        g.setColor(ASH);g.setFont(font(11,false));g.drawString(label,x,y);
        g.setColor(c);g.setFont(font(18,false));g.drawString(readout,x,y+23);
    }
    private void trace(Graphics2D g,int w,int y) {
        final int left=34, height=72, width=w-left-5;
        Display s=view.s;
        int from=max(0,s.tick()-12*WokRun.HZ);
        int span=max(WokRun.HZ,s.tick()-from);
        double ceiling=100;
        for(Display step:view.history) if(step.loaded()){
            for(int k:new int[]{TOP,BOTTOM,MEAN})
                ceiling=max(ceiling,ceil(step.frame().parcels()[view.id*STRIDE+k]/50)*50);
        }
        g.setFont(font(10,false));
        for(int i=0;i<3;i++){
            int line=y+height*i/2;
            g.setColor(LINE);g.drawLine(left,line,w-4,line);
            g.setColor(ASH);right(g,fmt("%.0f",ceiling*(1-i*.5)),left-7,line+3);
        }
        for(int i=0;i<3;i++){
            int k=new int[]{BOTTOM, MEAN, TOP}[i];
            Color c=new Color[]{EMBER,MINT,SKY}[i];
            Path2D path=new Path2D.Double();
            for(Display step:view.history)if(step.loaded()){
                double t=(step.tick()-from)/(double)span;
                double x=left+width*t;
                double temp=step.frame().parcels()[view.id*STRIDE+k];
                double z=y+height*(1-temp/ceiling);
                if(path.getCurrentPoint()==null)path.moveTo(x,z);
                else path.lineTo(x,z);
            }
            g.setColor(c);
            g.setStroke(new BasicStroke(1.7f));
            g.draw(path);
            if(path.getCurrentPoint()!=null){
                int x=(int)round(path.getCurrentPoint().getX());
                int z=(int)round(path.getCurrentPoint().getY());
                g.fillOval(x-2,z-2,5,5);
            }
        }
        g.setColor(ASH);
        g.drawString(fmt("%.1f s",from/60.),left,y+height+15);
        right(g,fmt("%.1f s",(from+span)/60.),w-4,y+height+15);
    }
    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if(view.s==null)return;
        Graphics2D g=draw(graphics);
        int w=getWidth();
        Display s=view.s;
        int i=view.id;
        g.setColor(ASH);g.setFont(font(11,true));g.drawString("MATERIAL PROBE",0,16);
        if(s.loaded()){
            g.setColor(PAPER);right(g,fmt("%s   /   #%03d",KIND_NAME[(int)view.p(i,KIND)],i),w,16);
            g.setColor(ASH);g.setFont(font(11,false));
            g.drawString("Select a parcel to follow its last 12 s.",0,36);
            int col=w/3;
            datum(g,"Bottom",fmt("%.1f°",view.p(i,BOTTOM)),0,60,EMBER);
            datum(g,"Mean",fmt("%.1f°",view.p(i,MEAN)),col,60,MINT);
            datum(g,"Top",fmt("%.1f°",view.p(i,TOP)),col*2,60,SKY);
            trace(g,w,104);
            g.setFont(font(12,false));
            g.setColor(SUPPORT[view.support(i)]);g.drawString(STATES[view.support(i)],0,222);
            g.setColor(PAPER);right(g,fmt("%.2f mm gap    ·    %.0f mm path",view.p(i,GAP),view.p(i,DISTANCE)),w,222);
            g.setColor(ASH);
            g.drawString(fmt("Water %.1f%%   ·   Upper browning %.4f",100*view.p(i,WATER),view.p(i,BROWN)),0,243);
        } else {
            g.setColor(PAPER);g.setFont(font(14,false));
            g.drawString("The vessel is empty.",0,48);
            g.setColor(ASH);g.setFont(font(12,false));
            g.drawString("Heat the steel or let it cool. Add oil once,",0,76);
            g.drawString("then insert the sample. You can also start",0,94);
            g.drawString("dry. Use Contact to follow lift and return.",0,112);
            g.drawString("Vessel profile   /   mm",0,151);
            profile(g,w,223);
        }
        g.setColor(LINE);g.drawLine(0,260,w,260);
        g.setColor(ASH);g.setFont(font(11,true));g.drawString("WHOLE SAMPLE",0,283);
        g.setColor(PAPER);
        right(g,s.loaded()?fmt("%.2f g   ·   %.1f °C",s.stat("massG"),s.stat("foodC")):"—",w,283);
        datum(g,"Steel contact",s.loaded()?fmt("%.0f%%",100*s.stat("contact")):"—",0,310,MINT);
        datum(g,"In flight",s.loaded()?fmt("%.0f%%",100*s.stat("air")):"—",w/3,310,SKY);
        datum(g,"Net loss",s.loaded()?fmt("%.2f g",abs(s.stat("lostG"))<.005?0:s.stat("lostG")):"—",w*2/3,310,PAPER);
        g.dispose();
    }
    private void profile(Graphics2D g,int w,int y) {
        double h=view.s.stat("height"), radius=view.s.stat("radius");
        int width=min(w-16,202);
        Path2D path=new Path2D.Double();
        for(int i=-width/2;i<=width/2;i++) {
            double q=i*2./width, height=h*q*q;
            if(path.getCurrentPoint()==null)path.moveTo(w/2.+i,y-height*width/(2*radius));
            else path.lineTo(w/2.+i,y-height*width/(2*radius));
        }
        g.setColor(EMBER);g.setStroke(new BasicStroke(2));g.draw(path);
        g.setColor(ASH);right(g,fmt("%.0f × %.0f mm",2*radius,h),w,151);
    }
}
