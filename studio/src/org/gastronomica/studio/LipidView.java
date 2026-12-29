package org.gastronomica.studio;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import javax.swing.*;
import org.gastronomica.MeltSpectrum.State;
import org.gastronomica.ThermalArray.Setup;
import static java.lang.Math.*;
import static org.gastronomica.studio.Look.*;
import static org.gastronomica.studio.LipidProject.*;

/** Presentation coordinates have no path to the numerical solver. Every tile reads one cell. */
final class LipidView {
    private LipidView() {}
    enum Field {
        TEMPERATURE("Temperature","°C",10,35),
        PEAK("Peak so far","°C",10,35),
        SOLID("Solid / remaining","%",0,100),
        LIQUID("Liquid / remaining","%",0,100),
        REMOVED("Drawn / initial","%",0,60),
        ENERGY("Stored / initial","kJ/kg",0,81),
        GAP("Peak − now","K",0,25);
        final String name,unit;
        final double lo,hi;
        Field(String name,String unit,double lo,double hi){this.name=name;this.unit=unit;this.lo=lo;this.hi=hi;}
        double read(State s) {
            return switch(this) {
                case TEMPERATURE -> s.temperatureC();
                case PEAK -> s.peakC();
                case GAP -> s.peakC()-s.temperatureC();
                case SOLID -> 100*s.crystallineKg()/s.kg();
                case LIQUID -> 100*s.liquidKg()/s.kg();
                case REMOVED -> 100*(s.removedKg(0)+s.removedKg(1)+s.removedKg(2)+s.removedKg(3))/s.originalKg();
                case ENERGY -> s.enthalpyJ()/s.originalKg()/1000;
            };
        }
        String text(double d) {return fmt("%.2f %s",d,unit);}
        Color colour(State s){return palette((read(s)-lo)/(hi-lo));}
    }
    // Sequential scientific map. Uniform legend regardless of arm or time.
    private static final int[] STOPS={0x172843,0x314674,0x6e5682,0xb15f71,0xe98458,0xfec473,0xfff4c0};
    static Color palette(double x) {
        double t=clamp(x,0.,1.)*(STOPS.length-1);
        int i=min((int)t,STOPS.length-2);
        int a=STOPS[i],b=STOPS[i+1];
        return new Color(channel(a,b,16,t-i),channel(a,b,8,t-i),channel(a,b,0,t-i));
    }
    private static int channel(int a,int b,int shift,double t) {
        return (int)round(((a>>shift)&255)*(1-t)+((b>>shift)&255)*t);
    }

    // Normal, horizontal and vertical axes, reused in picking, labels and keyboard navigation.
    enum Plane {
        BLOCK("Cut block",2,0,1), XY("XY · plan",2,0,1), XZ("XZ · front",1,0,2), YZ("YZ · side",0,1,2);
        final String name;
        final int n,h,v;
        Plane(String name,int n,int h,int v){this.name=name;this.n=n;this.h=h;this.v=v;}
    }
    static int count(Setup s,int axis){return axis==0?s.nx():axis==1?s.ny():s.nz();}
    static int stride(Setup s,int axis){return axis==0?1:axis==1?s.nx():s.nx()*s.ny();}
    static int coord(Setup s,int i,int axis){return i/stride(s,axis)%count(s,axis);}
    static int set(Setup s,int i,int axis,int location) {
        return i+stride(s,axis)*(clamp(location,0,count(s,axis)-1)-coord(s,i,axis));
    }
    static String xyz(Setup s,int i){
        return fmt("X %02d  Y %02d  Z %02d",coord(s,i,0)+1,coord(s,i,1)+1,coord(s,i,2)+1);
    }
    interface Inspector {
        Pair data(); int record(); int cell(); Field field(); Plane plane();
        LipidOrbit orbit(); void orbit(LipidOrbit view); boolean rotating();
        Programme draftB(); void jump(boolean forward); void drawAtCursor();
        void seek(int index); void select(int cell); void move(int second);
        default Setup grid(){return data().a().frame(0).setup();}
        default State state(Run r){return r.frame(record()).state(cell());}
    }
    static void key(JComponent c,String name,Runnable action) {
        c.registerKeyboardAction(e->action.run(),KeyStroke.getKeyStroke(name),JComponent.WHEN_FOCUSED);
    }
    static void focus(JComponent c,Graphics2D g) {
        if(c.hasFocus()) {
            g.setColor(COOL);g.setStroke(new BasicStroke(2));
            g.drawRoundRect(1,1,c.getWidth()-3,c.getHeight()-3,8,8);
        }
    }
    static void right(Graphics2D g,String text,int x,int y){g.drawString(text,x-g.getFontMetrics().stringWidth(text),y);}
    static void centre(Graphics2D g,String text,int x,int y){g.drawString(text,x-g.getFontMetrics().stringWidth(text)/2,y);}

    static final class Legend extends JPanel {
        final Inspector ui;
        Legend(Inspector ui) {this.ui=ui;setOpaque(false);setPreferredSize(new Dimension(161,24));}
        @Override protected void paintComponent(Graphics source){
            var g=quality(source);var f=ui.field();
            int w=getWidth()-92;
            for(int x=0;x<w;x++){g.setColor(palette(x/(w-1.)));g.drawLine(30+x,9,30+x,getHeight()-10);}
            g.setColor(INK);g.setFont(font(12,true));
            right(g,""+(int)f.lo,23,getHeight()/2+4);
            g.drawString((int)f.hi+" "+f.unit,w+36,getHeight()/2+4);g.dispose();
        }
    }

    static final class Slice extends JPanel {
        final Inspector ui;
        final boolean second;
        final Color ink;
        Slice(Inspector ui,boolean second) {
            this.ui=ui;this.second=second;ink=second?WARM:COOL;
            setFocusable(true);setBackground(PANEL);
            getAccessibleContext().setAccessibleName((second?"B":"A")+" section. Arrow keys move probe. Page Up and Down change slice.");
            setToolTipText("Pick a cell on the section. Arrow keys move the probe. Scroll or Page Up / Down to change layer.");
            key(this,"shift LEFT",()->turn(-5,0));key(this,"shift RIGHT",()->turn(5,0));
            key(this,"shift DOWN",()->turn(0,-5));key(this,"shift UP",()->turn(0,5));
            key(this,"shift HOME",()->{if(ui.plane()==Plane.BLOCK)ui.orbit(LipidOrbit.HOME);});
            key(this,"LEFT",()->step(ui.plane().h,-1));key(this,"RIGHT",()->step(ui.plane().h,1));
            key(this,"DOWN",()->step(ui.plane().v,-1));key(this,"UP",()->step(ui.plane().v,1));
            key(this,"PAGE_DOWN",()->step(ui.plane().n,-1));key(this,"PAGE_UP",()->step(ui.plane().n,1));
            var listener=new MouseAdapter(){
                private Point start;
                private LipidOrbit origin;
                @Override public void mousePressed(MouseEvent e){
                    requestFocusInWindow();start=null;
                    if(ui.data()==null)return;
                    if(ui.plane()==Plane.BLOCK && (e.isShiftDown() || ui.rotating())){
                        if(e.getClickCount()==2)ui.orbit(LipidOrbit.HOME);
                        start=e.getPoint();origin=ui.orbit();
                    }else pick(e);
                }
                @Override public void mouseDragged(MouseEvent e){
                    if(start!=null)ui.orbit(origin.offset((e.getX()-start.x)/2,(start.y-e.getY())/2));
                    else pick(e);
                }
                @Override public void mouseReleased(MouseEvent e){start=null;}
                @Override public void mouseWheelMoved(MouseWheelEvent e){step(ui.plane().n,-e.getWheelRotation());}
            };
            addMouseListener(listener);addMouseMotionListener(listener);addMouseWheelListener(listener);
        }
        private void turn(int yaw,int tilt) {
            if(ui.plane()==Plane.BLOCK)ui.orbit(ui.orbit().offset(yaw,tilt));
        }
        private void step(int axis,int by) {
            if(ui.data()==null)return;
            var s=ui.grid();
            ui.select(set(s,ui.cell(),axis,coord(s,ui.cell(),axis)+by));
        }
        LipidOrbit.Projection projection() {
            return ui.orbit().project(ui.grid(),ui.plane(),ui.cell(),getWidth(),getHeight());
        }
        private int hit(Point point) {
            if(ui.data()==null)return -1;
            var p=ui.plane();var s=ui.grid();
            try{
                var pt=projection().top().inverseTransform(point,null);
                int u=(int)floor(pt.getX()),v=(int)floor(pt.getY());
                if(u>=0&&u<count(s,p.h)&&v>=0&&v<count(s,p.v))return set(s,set(s,ui.cell(),p.h,u),p.v,v);
            }catch(NoninvertibleTransformException ex){throw new AssertionError(ex);}
            return -1;
        }
        private void pick(MouseEvent event) {int i=hit(event.getPoint());if(i>=0)ui.select(i);}
        @Override public String getToolTipText(MouseEvent event) {
            int cell=hit(event.getPoint());
            if(cell<0)return getToolTipText();
            var r=second?ui.data().b():ui.data().a();var f=ui.field();
            return (second?"B":"A")+"  ·  "+xyz(ui.grid(),cell)+"  ·  "+f.name+"  "+
                    f.text(f.read(r.frame(ui.record()).state(cell)))+"  ·  "+ui.record()*SAMPLE+" s";
        }
        private void face(Graphics2D g,AffineTransform t,Run r,int origin,int w,int h,int u,int v) {
            var f=r.frame(ui.record());var field=ui.field();
            var pixels=new java.awt.image.BufferedImage(w,h,java.awt.image.BufferedImage.TYPE_INT_RGB);
            for(int j=0;j<h;j++)for(int i=0;i<w;i++)
                pixels.setRGB(i,j,field.colour(f.state(origin+i*u+j*v)).getRGB());
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.drawImage(pixels,t,null);
            g.setColor(new Color(180,210,222,90));g.draw(t.createTransformedShape(new Rectangle(0,0,w,h)));
        }
        @Override public void paintComponent(Graphics source) {
            super.paintComponent(source);
            if(ui.data()==null)return;
            var g=quality(source);var p=ui.plane();var s=ui.grid();var f=ui.field();
            int i=ui.cell(),w=getWidth(),h=getHeight();
            Run r=second?ui.data().b():ui.data().a();
            var plan=r.programme();
            var l=r.frame(ui.record()).ledger();
            int cols=count(s,p.h), rows=count(s,p.v), layer=coord(s,i,p.n);
            var projection=projection();var t=projection.top();
            g.setPaint(new GradientPaint(0,0,c(0x1b262f),0,h,c(0x10191f)));g.fillRect(0,0,w,h);
            g.setColor(ink);g.setFont(font(13,true));
            g.drawString((second?"B    /    ":"A    /    ")+(plan.percent()==0?"Intact":plan.percent()+"% draw at "+plan.at()+" s"),16,25);
            g.setColor(INK);g.setFont(font(20,true));right(g,f.text(f.read(ui.state(r))),w-16,29);
            g.setColor(SUB);g.setFont(font(12,false));
            var now=ui.state(r);
            g.drawString(fmt("Now %.2f °C   ·   Mean %.2f °C",now.temperatureC(),l.meanC()),16,46);
            right(g,xyz(s,i),w-16,46);
            if (p==Plane.BLOCK) {
                ui.orbit().caption(g,w,ui.rotating());
                int strideZ=s.nx()*s.ny();
                if(t.getScaleX()!=0)
                    face(g,projection.xz(layer+1),r,projection.nearY()==0?0:(rows-1)*s.nx(),cols,layer+1,1,strideZ);
                if(t.getShearX()!=0)
                    face(g,projection.yz(layer+1),r,projection.nearX()==0?0:cols-1,rows,layer+1,s.nx(),strideZ);
            }
            face(g,t,r,layer*stride(s,p.n),cols,rows,stride(s,p.h),stride(s,p.v));
            int u=coord(s,i,p.h),v=coord(s,i,p.v);
            var pick=t.createTransformedShape(new Rectangle(u,v,1,1));
            g.setColor(BG);g.setStroke(new BasicStroke(4));g.draw(pick);
            g.setColor(Color.WHITE);g.setStroke(new BasicStroke(1.8f));g.draw(pick);
            if(p==Plane.BLOCK&&layer+1<s.nz()) {
                double dz=projection.dz()*(s.nz()-layer-1);
                var ghost=AffineTransform.getTranslateInstance(0,-dz);
                ghost.concatenate(t);
                g.setColor(new Color(181,215,232,111));
                g.setStroke(new BasicStroke(1f,BasicStroke.CAP_BUTT,BasicStroke.JOIN_MITER,5,new float[]{3,4},0));
                g.draw(ghost.createTransformedShape(new Rectangle(0,0,cols,rows)));
                for(int x:new int[]{0,cols})for(int y:new int[]{0,rows}) {
                    if(x!=projection.nearX() && y!=projection.nearY())continue;
                    var base=new Point2D.Double(x,y);
                    g.draw(new Line2D.Double(t.transform(base,null),ghost.transform(base,null)));
                }
            }
            // No lighting scale is applied to the scalar field.
            g.setStroke(new BasicStroke(1));
            double total=s.chargePerCellKg()*s.cells();
            int x=16,b=w-32;
            g.setFont(font(12,true));g.setColor(INK);g.drawString("Remaining  "+grams(l.remainingKg()),x,h-44);
            right(g,"Drawn  "+grams(l.removedKg()),w-16,h-44);
            g.setColor(GRID);g.fillRect(x,h-33,b,6);
            int solid=(int)round(b*l.solidKg()/total),left=(int)round(b*l.remainingKg()/total);
            g.setColor(INK);g.fillRect(x,h-33,solid,6);g.setColor(c(0x9ab5eb));g.fillRect(x+solid,h-33,left-solid,6);
            g.setColor(INK);g.setFont(font(11,true));g.drawString("Solid  "+grams(l.solidKg()),x,h-10);
            g.setColor(c(0xb2caf6));right(g,"Liquid  "+grams(l.liquidKg()),w-16,h-10);
            focus(this,g);g.dispose();
        }
    }

    /** Two bath lanes share Studio's Score holds. The probe graph samples only recorded cells. */
    static final class Timeline extends JPanel {
        final Inspector ui;
        static final int LEFT=106,TOP=27,LANE=24;
        int dragging=-1,dragY;
        Timeline(Inspector ui) {
            this.ui=ui;setPreferredSize(new Dimension(10,188));setBackground(PANEL);setFocusable(true);
            getAccessibleContext().setAccessibleName("Thermal arrangement. Left and right seek 10 seconds. Up and Down jump between events. D moves the draw to this record.");
            setToolTipText("Seek anywhere. Drag B's draw marker to stage an edit, then calculate.");
            key(this,"D",ui::drawAtCursor);
            key(this,"UP",()->ui.jump(false));key(this,"DOWN",()->ui.jump(true));
            key(this,"HOME",()->ui.seek(0));key(this,"END",()->ui.seek(LAST));
            key(this,"LEFT",()->ui.seek(ui.record()-1));key(this,"RIGHT",()->ui.seek(ui.record()+1));
            var listener=new MouseAdapter(){
                @Override public void mousePressed(MouseEvent e) {
                    requestFocusInWindow();if(ui.data()==null)return;
                    var change=ui.draftB();
                    var b=change==null?ui.data().input().b():change;
                    dragY=TOP+(change==null?1:2)*LANE;
                    if(b.percent()>0 && abs(e.getX()-x(b.at()))<=12 && abs(e.getY()-(dragY+11))<=12) dragging=b.at();
                    else {dragging=-1;ui.seek(index(e));}
                }
                @Override public void mouseDragged(MouseEvent e){
                    if(dragging>=0){dragging=clamp(index(e)*SAMPLE,130,290);repaint();}
                    else ui.seek(index(e));
                }
                @Override public void mouseReleased(MouseEvent e){
                    if(dragging<0)return;
                    int at=dragging;dragging=-1;
                    ui.move(at);repaint();
                }
            };
            addMouseListener(listener);addMouseMotionListener(listener);
        }
        @Override public String getToolTipText(MouseEvent e){
            if(ui.data()==null)return getToolTipText();
            int index=clamp(index(e),0,LAST);
            var field=ui.field();
            return index*SAMPLE+" s  ·  "+field.name+"    A  "+field.text(field.read(ui.data().a().frame(index).state(ui.cell())))+
                    "    B  "+field.text(field.read(ui.data().b().frame(index).state(ui.cell())));
        }
        int x(int second){return LEFT+(int)round((getWidth()-LEFT-25.)*second/END);}
        int index(MouseEvent e){return (int)round((e.getX()-LEFT)*1.*LAST/max(1,x(END)-LEFT));}
        static Color bathInk(int bath){return bath>=23?Color.BLACK:Color.WHITE;}
        private void lane(Graphics2D g,Programme p,int y,Color ink,String name,boolean draft) {
            g.setFont(font(12,true));g.setColor(ink);g.drawString(name,13,y+15);
            var keys=p.score().lane("heat");
            for(int j=0;j<keys.size();j++){
                int left=x(keys.get(j).second()),right=x(j+1<keys.size()?keys.get(j+1).second():END);
                int bath=Integer.parseInt(keys.get(j).args().getLast());
                var col=palette((bath-10)/25.);
                g.setColor(col);
                if(draft){g.setColor(WARN);g.drawRoundRect(left,y,right-left-2,21,5,5);}
                else g.fillRoundRect(left,y,right-left-2,21,5,5);
                g.setColor(draft?INK:bathInk(bath));if(j==1)right(g,bath+" °C",right-9,y+15);else g.drawString(bath+" °C",left+7,y+15);
            }
            if (p.percent()>0) {
                int mx=x(p.at());
                g.setColor(ink);g.setStroke(new BasicStroke(1));if(!draft)g.drawLine(mx,y+17,mx,getHeight()-13);
                var marker=new Polygon(new int[]{mx,mx+9,mx,mx-9},new int[]{y+1,y+10,y+19,y+10},4);
                g.setColor(ink);g.fill(marker);g.setColor(BG);g.draw(marker);
            }
        }
        @Override public void paintComponent(Graphics source) {
            super.paintComponent(source);if(ui.data()==null)return;
            var g=quality(source);int h=getHeight();
            var draft=ui.draftB();
            int top=TOP+(draft==null?2:3)*LANE+13,bottom=h-16;
            g.setFont(font(11,true));g.setColor(SUB);g.drawString("SECONDS",13,18);
            for(int t=0;t<=END;t+=60) {
                int px=x(t);
                g.setColor(GRID);g.drawLine(px,TOP,px,bottom+4);
                g.setColor(SUB);centre(g,""+t,px,18);
            }
            var a=ui.data().a();var b=ui.data().b();
            lane(g,a.programme(),TOP,COOL,"A   Bath",false);
            lane(g,b.programme(),TOP+LANE,WARM,"B   Bath",false);
            if(draft!=null)lane(g,draft,TOP+2*LANE,WARN,"Draft B",true);
            var field=ui.field();
            double lo=Double.MAX_VALUE,hi=-Double.MAX_VALUE;
            double[][] values=new double[2][LAST+1];
            for(int j=0;j<2;j++)for(int i=0;i<=LAST;i++){
                double d=field.read((j==0?a:b).frame(i).state(ui.cell()));
                lo=min(lo,d);hi=max(hi,d);values[j][i]=d;
            }
            lo=floor(lo);hi=max(lo+1,ceil(hi));
            g.setColor(SUB);g.setFont(font(11,true));right(g,fmt("%.0f",hi),LEFT-11,top+4);
            right(g,fmt("%.0f",lo),LEFT-11,bottom+3);
            g.drawString("PROBE",13,(top+bottom)/2-4);
            g.drawString(field.unit,13,(top+bottom)/2+12);
            for(int j=0;j<2;j++) {
                g.setColor(j==0?COOL:WARM);
                g.setStroke(new BasicStroke(1.7f));int y=0;
                var prog=(j==0?a:b).programme();
                for(int i=0;i<=LAST;i++) {
                    int x=x(i*SAMPLE),old=y;
                    y=bottom-(int)round((values[j][i]-lo)*(bottom-top)/(hi-lo));
                    if(i>0 && (prog.percent()==0 || prog.at()!=i*SAMPLE))
                        g.drawLine(x((i-1)*SAMPLE),old,x,y);
                    if(j==0)g.fillOval(x-3,y-3,6,6);else g.fillRect(x-2,y-2,4,4);
                }
            }
            int play=x(ui.record()*SAMPLE);
            g.setColor(INK);g.drawLine(play,TOP-6,play,h-7);g.fillRoundRect(play-4,TOP-6,9,6,3,3);
            if(dragging>=0){
                int x=x(dragging);
                g.setColor(BG);g.fillRoundRect(x-32,dragY-2,64,26,8,8);
                g.setColor(WARM);centre(g,dragging+" s",x,dragY+15);
            }
            focus(this,g);g.dispose();
        }
    }
}
