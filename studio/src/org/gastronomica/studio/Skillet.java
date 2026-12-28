package org.gastronomica.studio;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import javax.swing.*;
import java.util.List;
import org.gastronomica.PanSheet.*;
import static java.lang.Math.*;
import static org.gastronomica.studio.Look.*;

/** Pan-coordinate plan and section. Only an armed, completed sweep sends an action. */
final class Skillet extends JComponent {
    private final Studio host;
    final JPanel stage=panel(new BorderLayout(0,6),PANEL,8,8);
    final JComboBox<String> field=choice(List.of("Appearance","Temperature","Moisture","Coagulation","Gelatinisation","Browning"));
    final Btn tool,probe,move;
    final JLabel help=label("",12,SUB,false),stats=tag("");
    private Reading reading;
    private boolean armed,inPan;
    private int chosen=-1;
    private Point start,end;
    private long pressRevision;
    private int pressW,pressH;
    private String last="";
    private int lastAt=-1;
    Skillet(Studio app){
        host=app;
        tool=app.btn("Spatula","Pause, then drag a straight sweep. Each release advances one second.",()->mode(true));
        probe=app.btn("Probe","Click a parcel to inspect its four depth cells.",()->mode(false));
        move=app.btn("To board","Move all parcels to an empty station",()->{
            app.pause();
            int from=app.session.panStation(),to=from==3?1:3;
            app.change(()->app.session.move(from,to),"Position and layer histories retained.");
            app.select(to);app.lens.switchTo(1);mode(false);
        });
        var bar=panel(new BorderLayout(),PANEL,0,0);
        var actions=panel(new FlowLayout(FlowLayout.RIGHT,4,0),PANEL,0,0);
        actions.add(probe);actions.add(tool);actions.add(move);
        field.setPreferredSize(new Dimension(145,30));field.addActionListener(e->{cancel();repaint();});
        bar.add(field,BorderLayout.WEST);bar.add(actions);
        stage.add(bar,BorderLayout.NORTH);stage.add(this);
        var bottom=panel(new GridLayout(2,1,0,4),PANEL,4,5);
        bottom.add(stats);bottom.add(help);stage.add(bottom,BorderLayout.SOUTH);
        setOpaque(true);setCursor(Cursor.getPredefinedCursor(Cursor.CROSSHAIR_CURSOR));
        var mouse=new MouseAdapter(){
            @Override public void mousePressed(MouseEvent e){
                cancel(); if(!SwingUtilities.isLeftMouseButton(e)||reading==null)return;
                if(host.replaying()||!armed){pick(e.getPoint());return;}
                if(!inPan||host.running){host.status("Pause the clock before drawing a stroke.",true);return;}
                if(!valid(e.getPoint())){host.status("Begin within the dashed circle.",true);return;}
                host.status("Preview only. Release to apply the straight sweep and advance 1 s.",false);pressRevision=host.revision;pressW=getWidth();pressH=getHeight();start=end=e.getPoint();repaint();
            }
            @Override public void mouseDragged(MouseEvent e){if(start!=null){end=e.getPoint();repaint();}}
            @Override public void mouseReleased(MouseEvent e){
                Point from=start,to=e.getPoint();cancel();
                if(from==null||!SwingUtilities.isLeftMouseButton(e))return;
                if(host.replaying()||!armed||host.running||!isShowing()||host.selected!=3||pressRevision!=host.revision||
                        getWidth()!=pressW||getHeight()!=pressH||!valid(to)||from.distance(to)<5*scale()){
                    host.status("Stroke cancelled. Drag at least 5 mm inside the circle while paused.",true);return;
                }
                double x0=x(from),z0=z(from),x1=x(to),z1=z(to);
                host.tryAction(()->{
                    host.change(()->host.session.stroke(x0,z0,x1,z1),
                        fmt("Recorded spatula sweep from (%.1f, %.1f) to (%.1f, %.1f) mm. All stations advanced 1 s.",x0,z0,x1,z1));
                    var b=host.session.bed();lastAt=b.seconds();last=fmt("Stroke   %.1f mm   ·   %d touched   ·   %.2f mm peak gap",hypot(x1-x0,z1-z0),b.bladeEngaged(),b.maxGapM()*1000);repaint();
                });
            }
        };
        addMouseListener(mouse);addMouseMotionListener(mouse);
    }
    void cancel(){start=end=null;repaint();}
    void leave(){cancel();armed=false;last="";}
    void mode(boolean use){
        cancel();if(use&&host.replaying())return;
        if(use)host.pause();armed=use&&inPan;
        update(reading,inPan);host.status(help.getText(),false);
    }
    void update(Reading state,boolean onPan){
        reading=state;inPan=onPan;
        if(state==null)return;
        if(state.seconds()!=lastAt)last="";
        if(!onPan||host.running||host.replaying()){armed=false;cancel();}
        if(chosen<0||chosen>=state.parcels().size()){
            double best=Double.MAX_VALUE;
            for(int i=0;i<state.parcels().size();i++){
                var p=state.parcels().get(i);
                if(hypot(p.x(),p.z())<best){chosen=i;best=hypot(p.x(),p.z());}
            }
        }
        host.lens.mark(tool,armed);host.lens.mark(probe,!armed);tool.setEnabled(onPan&&!host.replaying());
        move.setText(onPan?"To board":"To pan");
        int to=onPan?1:3;
        move.setEnabled(!host.replaying()&&host.session.film()==null&&host.session.at(to)==null&&!host.session.stirring(to));
        move.setToolTipText(host.session.film()!=null?"Layered sheets stay in Pan. Remove exports both.":"Requires an empty destination with stirring switched off.");
        help.setText(armed?"Drag inside the ring. Release applies one straight 1 s stroke. Esc returns to Kitchen.":
            "Click a parcel to probe it. Hexagons are numerical elements. Depth shown below.");
        stats.setText(fmt("%.2f cm² mean contact   ·   %d turns   ·   %d groups   ·   %d bonds formed   ·   %d broken",
            state.meanContactM2()*1e4,state.turns(),state.groups(),state.formed(),state.broken()));
        repaint();
    }
    double scale(){return min((getWidth()-16.)/285,(getHeight()-142.)/258);}
    double cx(){return getWidth()*.5;}
    double cy(){return (getHeight()-130.)*.5;}
    Point point(double x,double z){return new Point((int)round(cx()+x*scale()),(int)round(cy()+z*scale()));}
    double x(Point p){return (p.x-cx())/scale();}
    double z(Point p){return (p.y-cy())/scale();}
    boolean valid(Point p){return scale()>0&&hypot(x(p),z(p))<=100;}
    private Path2D polygon(Parcel p){
        Path2D q=new Path2D.Double();
        for(int i=0;i<6;i++){
            double a=p.angle()+PI/6+i*PI/3,r=p.pitch()/sqrt(3);
            double x=cx()+1000*(p.x()+r*cos(a))*scale(),y=cy()+1000*(p.z()+r*sin(a))*scale();
            if(i==0)q.moveTo(x,y);else q.lineTo(x,y);
        }
        q.closePath();return q;
    }
    private void pick(Point p){
        double top=-1;
        for(int j=0;j<reading.parcels().size();j++){
            var a=reading.parcels().get(j);
            if(a.depth()+a.gap()>=top&&polygon(a).contains(p)){
                top=a.depth()+a.gap();chosen=j;
            }
        }
        repaint();
    }
    private Ellipse2D circle(double radius){
        double r=scale()*radius;
        return new Ellipse2D.Double(cx()-r,cy()-r,2*r,2*r);
    }
    private void toolPath(Graphics2D g){
        double dx=end.x-start.x,dz=end.y-start.y,l=hypot(dx,dz);
        if(l<1)return;
        var tip=valid(end)&&l>=5*scale()?COOL:WARN;
        var a=(Graphics2D)g.create();
        a.translate(end.x,end.y);a.rotate(atan2(dz,dx));
        double s=scale();
        a.setColor(new Color(130,213,192,60));a.fill(new Rectangle2D.Double(-l,-32*s,l,64*s));
        a.setStroke(new BasicStroke(2));a.setColor(tip);a.drawLine((int)-l,0,0,0);
        a.scale(s,s);
        a.setPaint(new GradientPaint(0,-32,c(0xe6e8e6),0,32,c(0x727e86)));
        a.fillRoundRect(-38,-32,38,64,6,6);a.fillRoundRect(-74,-5,45,10,3,3);
        a.setColor(c(0x8e573c));a.fillRoundRect(-128,-7,60,14,5,5);
        a.setColor(c(0x434f54));for(int k=-2;k<=2;k++)a.fillRoundRect(-30,k*10-2,20,4,3,3);
        a.setColor(tip);a.drawLine(0,-32,0,32);a.dispose();
    }
    @Override protected void paintComponent(Graphics gr){
        var g=quality(gr);int w=getWidth(),h=getHeight();g.setColor(BG);g.fillRect(0,0,w,h);
        if(reading==null||scale()<=0){g.dispose();return;}
        int f=field.getSelectedIndex();
        g.setPaint(new GradientPaint(0,0,c(0x697278),w,h,c(0x23292e)));
        if(inPan){
            g.fill(circle(124));g.setColor(c(0x101518));g.fill(circle(121));
            g.setPaint(new RadialGradientPaint(new Point2D.Double(cx(),cy()),(float)(120*scale()),
                new float[]{0,.84f,.91f,1},new Color[]{c(0x45474b),c(0x33373b),c(0x202328),c(0x41464b)}));
            g.fill(circle(118));
        }else{
            g.setPaint(new GradientPaint(0,0,c(0xb88858),w,h,c(0x845131)));
            g.fillRoundRect(9,9,w-18,h-150,22,22);
        }
        var ordered=new java.util.ArrayList<>(reading.parcels());
        ordered.sort(java.util.Comparator.comparingDouble(a->a.depth()+a.gap()));
        for(var p:ordered){
            var v=p.cells().getLast();var q=polygon(p);int color=SheetDisplay.color(v,f);
            g.setColor(c(color));g.setStroke(new BasicStroke(.85f));g.draw(q);g.fill(q);
        }
        if(inPan)ReplayBlade.plan(g,host.replayStroke(),false,cx(),cy(),scale(),h-145);
        var p=reading.parcels().get(chosen);
        if(!armed){
            g.setStroke(new BasicStroke(3));g.setColor(BG);g.draw(polygon(p));
            g.setStroke(new BasicStroke(1.4f));g.setColor(Color.WHITE);g.draw(polygon(p));
        }else{
            g.setStroke(new BasicStroke(1.5f,0,0,1,new float[]{5,4},0));g.setColor(COOL);g.draw(circle(100));
            if(start!=null)toolPath(g);
        }
        g.setFont(font(12,true));g.setColor(INK);g.drawString(inPan?"PAN   /   PLAN":"BOARD   /   PLAN",12,19);
        if(f!=0){
            int x=w-121;
            for(int i=0;i<=106;i++){g.setColor(c(SheetDisplay.scale(i/106.)));g.drawLine(x+i,12,x+i,18);}
            g.setColor(INK);g.drawString("0",x,33);g.drawString(f==1?"160 °C":"100%",x+62,33);
        }
        g.setColor(SUB);g.setFont(font(11,true));g.drawString(last,10,h-142);
        g.setColor(PANEL);g.fillRect(0,h-130,w,130);
        g.setColor(COOL);g.setFont(font(13,true));
        g.drawString(fmt("Parcel %d   /   %.2f mm deep    ·    %.2f mm gap    ·    group %d",p.id(),1000*p.depth(),1000*p.gap(),p.group()),9,h-110);
        g.setColor(SUB);g.setFont(font(11,true));
        String[] names={"TOP → BASE","°C","WATER","COAG.","GEL","BROWN"};
        int[] col={0,22,38,54,70,85};
        for(int i=0;i<col.length;i++)g.drawString(names[i],10+col[i]*w/100,h-88);
        g.setFont(font(12,false));
        for(int j=0;j<4;j++){
            var v=p.cells().get(j);int y=h-10-18*j;
            g.setColor(c(SheetDisplay.color(v,f)));g.fillRoundRect(10,y-11,w/6,13,4,4);
            g.setColor(INK);g.drawString(fmt("%.1f",v.temperatureC()),10+col[1]*w/100,y);
            double[] u={v.moisture(),v.coagulated(),v.gelatinized(),v.brown()};
            for(int k=0;k<4;k++)g.drawString(((k==1&&v.protein()<=0)||(k==2&&v.starch()<=0))?"—":fmt("%.1f%%",100*u[k]),10+col[k+2]*w/100,y);
        }
        g.dispose();
    }
}
