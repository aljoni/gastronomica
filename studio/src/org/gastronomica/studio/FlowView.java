package org.gastronomica.studio;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.List;
import org.gastronomica.FlowLayer.Cell;
import org.gastronomica.FlowLayer.Reading;
import static java.lang.Math.*;
import static org.gastronomica.studio.Look.*;

/** Direct cell averages in physical coordinates. No interpolation or control events. */
final class FlowView extends JPanel {
    final JPanel stage=panel(new BorderLayout(0,4),PANEL,8,8);
    final JComboBox<String> field=choice(List.of("Appearance","Emulsion","Temperature","Depth","Water","Fat","Matrix set"));
    private final JLabel info=label("",12,SUB,false);
    private Reading state;
    int chosen=-1;

    private final Studio host;
    private final JLabel help=label("",12,SUB,false);
    FlowView(){this(null);}
    FlowView(Studio app){
        host=app;
        field.setPreferredSize(new Dimension(155,30));
        field.addActionListener(e->repaint());
        var bar=panel(new BorderLayout(10,0),PANEL,0,0);
        bar.add(field,BorderLayout.WEST);bar.add(info);
        stage.add(bar,BorderLayout.NORTH);stage.add(this);
        stage.add(help,BorderLayout.SOUTH);
        setOpaque(true);setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
        getAccessibleContext().setAccessibleName("Probe the horizontal field of the active pan");
        var mouse=new MouseAdapter(){
            @Override public void mousePressed(MouseEvent e){
                if(SwingUtilities.isLeftMouseButton(e))pick(e.getPoint());
            }
            @Override public void mouseDragged(MouseEvent e){
                if((e.getModifiersEx()&MouseEvent.BUTTON1_DOWN_MASK)!=0)pick(e.getPoint());
            }
        };
        addMouseListener(mouse);addMouseMotionListener(mouse);
    }
    void update(Reading r){
        if(state==null||r.n()!=state.n()||state.seconds()>r.seconds())chosen=r.n()*r.n()/2;
        state=r;
        help.setText(host!=null&&host.replaying()?
            "Probe a cell. Spatula shows recorded input. Food updates at whole seconds.":
            "Click or drag to probe one cell. Use Kitchen → Spatula to move material.");
        info.setText(fmt("%d × %d    ·    %.2f mm pitch    ·    %d s",r.n(),r.n(),r.dx()*1000,r.seconds()));
        repaint();
    }
    private static final int LOWER=125;
    private double scale(){return min((getWidth()-24.)/232.,(getHeight()-LOWER-34.)/232.);}
    private double cx(){return .5*getWidth();}
    private double cy(){return .5*(getHeight()-LOWER+26);}
    Point point(double x,double z){return new Point((int)round(cx()+scale()*x),(int)round(cy()+scale()*z));}
    private void pick(Point p){
        if(state==null||scale()<=0)return;
        double pixel=scale()*1000*state.dx();int n=state.n();
        int i=(int)floor((p.x-cx())/pixel+n*.5),j=(int)floor((p.y-cy())/pixel+n*.5);
        if(i<0||j<0||i>=n||j>=n)return;
        Cell q=state.cells().get(j*n+i);
        if(!inside(q))return;
        chosen=q.id();repaint();
    }
    private boolean inside(Cell p){
        double d=.5*state.dx();
        return hypot(abs(p.x())+d,abs(p.z())+d)<=.106;
    }
    private static int tint(Cell p,int f){
        if(p.depth()<=0)return 0x2b3236;
        if(f==0)return FlowSurface.color(p);
        if(f==6&&p.emulsion()>=1)return 0x697175;
        double t=switch(f){
            case 1->p.emulsion();
            case 2->p.temperatureC()/120.;
            case 3->p.depth()/.012;
            case 4->p.moisture();
            case 5->p.fat();
            default->p.setting();
        };
        return SheetDisplay.scale(SheetDisplay.sat(t));
    }
    private static String pct(double f){return fmt("%.2f%%",100*f);}
    private void detail(Graphics2D g,int w,int y,int col,String label,String text,Color tone){
        int x=10+(w-12)*col/4;
        g.setColor(SUB);g.setFont(font(11,true));g.drawString(label,x,y);
        g.setColor(tone);g.setFont(font(14,true));g.drawString(fit(g,text,(w-18)/4),x,y+17);
    }
    @Override protected void paintComponent(Graphics graphics){
        var g=quality(graphics);
        int w=getWidth(),h=getHeight();
        g.setColor(BG);g.fillRect(0,0,w,h);
        if(state==null||scale()<=0){g.dispose();return;}
        int f=field.getSelectedIndex();
        g.setFont(font(11,true));g.setColor(INK);
        g.drawString("PAN   /   DEPTH AVERAGES",10,17);
        if(f>0){
            int left=w-164;g.drawString("0",left-15,17);
            for(int j=0;j<=98;j++){g.setColor(c(SheetDisplay.scale(j/98.)));g.drawLine(left+j,8,left+j,16);}
            g.setColor(INK);g.drawString(f==2?"120 °C+":f==3?"12 mm+":"100%",left+104,17);
        }
        double radius=109*scale();
        g.setColor(GRID);g.fill(new Ellipse2D.Double(cx()-radius,cy()-radius,2*radius,2*radius));
        double d=1000*state.dx()*scale();
        for(var p:state.cells())if(inside(p)){
            var r=new Rectangle2D.Double(cx()+1000*p.x()*scale()-d/2,cy()+1000*p.z()*scale()-d/2,d,d);
            g.setColor(c(tint(p,f)));g.fill(r);
            g.setColor(new Color(16,23,26,120));g.setStroke(new BasicStroke(.6f));g.draw(r);
        }
        if(host!=null)ReplayBlade.plan(g,host.replayStroke(),true,cx(),cy(),scale(),h-LOWER);
        var p=state.cells().get(chosen);
        double x=cx()+1000*p.x()*scale(),y=cy()+1000*p.z()*scale(),s=max(6.,d);
        var border=new Rectangle2D.Double(x-s/2,y-s/2,s,s);
        g.setColor(BG);g.setStroke(new BasicStroke(4f));g.draw(border);
        g.setColor(Color.WHITE);g.setStroke(new BasicStroke(1.5f));g.draw(border);
        int b=h-LOWER;
        g.setColor(PANEL);g.fillRect(0,b,w,LOWER);
        g.setFont(font(12,true));g.setColor(COOL);
        String where=fmt("Cell %d   ·   x %+.1f   z %+.1f mm",chosen,p.x()*1000,p.z()*1000);
        String what=p.massKg()==0?"Empty":fmt("%.3f mg   ·   %.4f mm",p.massKg()*1e6,p.depth()*1000);
        g.drawString(fit(g,where+"   /   "+what,w-20),10,b+19);
        boolean has=p.massKg()>0,a=has&&p.emulsion()<1,e=has&&p.emulsion()>0;
        detail(g,w,b+45,0,"COMBINED",has?deg(p.temperatureC()):"—",INK);
        detail(g,w,b+45,1,"MATRIX",a?deg(p.matrixC()):"—",WARM);
        detail(g,w,b+45,2,"EMULSION",e?deg(p.emulsionC()):"—",COOL);
        detail(g,w,b+45,3,"EMULSION / m",has?pct(p.emulsion()):"—",COOL);
        detail(g,w,b+88,0,"WATER",has?pct(p.moisture()):"—",INK);
        detail(g,w,b+88,1,"FAT",has?pct(p.fat()):"—",INK);
        detail(g,w,b+88,2,"PROTEIN",has?pct(p.protein()):"—",INK);
        detail(g,w,b+88,3,"MATRIX SET",a?pct(p.setting()):"—",WARM);
        g.dispose();
    }
}
