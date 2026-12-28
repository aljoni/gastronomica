package org.gastronomica.studio;

import org.gastronomica.CellularSlab;
import org.gastronomica.Observation;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Objects;
import java.util.function.IntConsumer;

import static java.lang.Math.*;
import static org.gastronomica.studio.RoomModel.*;
import static org.gastronomica.studio.Look.*;

/** One depth-tested view of all six current readings. Only the explicit spatula tool submits a physical command. */
final class Room extends JComponent {
    private static final long serialVersionUID=1L;
    private final IntConsumer select;
    private IntConsumer inspect;
    private final LabMesh eye=new LabMesh(),lamp=new LabMesh();
    private final RoomModel scene=new RoomModel();
    private final Rectangle[] labels=new Rectangle[6];
    private final Point[] anchors=new Point[6];
    private final Observation[] samples=new Observation[5];
    private final int[] targets={20,20,20,20,20,20};
    private final boolean[] stirring=new boolean[5];
    private CellularSlab.Reading tin;
    private int sheetAt=-1;
    private org.gastronomica.PanSheet.Reading sheet;
    private org.gastronomica.FlowLayer.Reading flow;
    void flow(org.gastronomica.FlowLayer.Reading r){
        if((flow==null)!=(r==null))camera=light=true;
        if(!Objects.equals(flow,r)){flow=r;live=true;repaint();}
    }
    private org.gastronomica.CookingMedium film;
    void film(org.gastronomica.CookingMedium value){
        if(!Objects.equals(film,value)){film=value;live=true;repaint();}
    }
    void sheet(int station,org.gastronomica.PanSheet.Reading r){
        if(sheetAt!=station||!Objects.equals(sheet,r)){
            sheetAt=station;sheet=r;live=true;repaint();
        }
    }
    DirectPan direct;
    private boolean panCamera;
    private boolean armed(){return direct!=null&&direct.active;}
    void framePan(){
        pressed=dragged=false;hot(-1);
        focusStation=3;yaw=0;pitch=DirectPan.PITCH;zoom=1;panX=panY=0;
        panCamera=true;changed();
    }
    private void freeCamera(){
        if(armed())direct.leave();
        if(!panCamera)return;
        panCamera=false;
        if(tier==0)return;
        zoom=DirectPan.focal(getWidth(),getHeight())/(1.32*max(1,getHeight()));
    }
    void parcels(boolean show){
        if(direct!=null)direct.cancel();
        scene.parcels=show;live=true;repaint();
    }
    boolean parcels(){return scene.parcels;}
    private int selected,hover=-1;
    private double yaw,pitch,zoom,panX,panY;
    private int w,h,ss;
    private boolean camera=true,live=true,light=true,pressed,dragged,highlight;
    private int downX,downY,lastX,lastY;
    private BufferedImage image;
    private NativeView metal;
    private boolean annotated;
    private int tier=NativeView.READY?2:0,focusStation=-1;
    private String warning="";
    private double paintMs;
    int quality(){return tier;}
    String warning(){return warning;}
    double cost(){return paintMs;}
    void quality(int value){
        if(value<0||value>3||(value>0&&!NativeView.READY))throw new IllegalStateException("No compatible Metal driver");
        tier=value;warning="";live=true;image=null;light=true;resetCamera();
    }
    void markers(boolean on){annotated=on;hot(-1);repaint();}
    boolean markers(){return annotated;}
    void approach(){
        freeCamera();
        if(selected<0)return;
        if(focusStation==selected){resetCamera();return;}
        focusStation=selected;
        yaw=0;pitch=selected==4?.44:.75;
        zoom=1;panX=panY=0;
        changed();
    }

    Room(IntConsumer onSelect){
        select=Objects.requireNonNull(onSelect);
        setOpaque(true);setPreferredSize(new Dimension(825,550));setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        setToolTipText("Select a station, drag to orbit or scroll to zoom");
        var mouse=new MouseAdapter(){
            @Override public void mousePressed(MouseEvent e){
                if(armed()){pressed=false;dragged=true;requestFocusInWindow();direct.press(e);return;}
                if(!SwingUtilities.isLeftMouseButton(e))return;
                requestFocusInWindow();
                downX=lastX=e.getX();downY=lastY=e.getY();dragged=false;pressed=true;
            }
            @Override public void mouseDragged(MouseEvent e){
                if(armed()){direct.drag(e);return;}
                if(!pressed)return;
                if(!dragged&&abs(e.getX()-downX)+abs(e.getY()-downY)<4)return;
                freeCamera();dragged=true;hot(-1);
                double dx=e.getX()-lastX,dy=e.getY()-lastY;
                if(e.isShiftDown()){
                    panX+=dx;panY+=dy;
                }else{
                    yaw=clamp(yaw-.006*dx,-1.37,1.37);
                    pitch=clamp(pitch+.006*dy,.24,PI/2);
                }
                lastX=e.getX();lastY=e.getY();changed();
            }
            @Override public void mouseReleased(MouseEvent e){
                if(armed()){direct.release(e);return;}
                if(pressed&&dragged)changed();
                pressed=false;
            }
            @Override public void mouseClicked(MouseEvent e){
                if(armed()||dragged||!SwingUtilities.isLeftMouseButton(e))return;
                int station=hit(e.getX(),e.getY());
                if(station<0){if(e.getClickCount()==2)resetCamera();return;}
                if(e.getClickCount()==2&&inspect!=null)inspect.accept(station);
                else select.accept(station);
            }
            @Override public void mouseWheelMoved(MouseWheelEvent e){
                if(armed()){direct.cancel();e.consume();return;}
                freeCamera();double next=clamp(zoom*exp(-.115*e.getPreciseWheelRotation()),.6,4);
                double x=e.getX()-getWidth()*.5,y=e.getY()-getHeight()*.5;
                panX=x+(panX-x)*next/zoom;panY=y+(panY-y)*next/zoom;
                zoom=next;hot(-1);changed();e.consume();
            }
            @Override public void mouseMoved(MouseEvent e){if(!armed())hot(hit(e.getX(),e.getY()));}
            @Override public void mouseExited(MouseEvent e){hot(-1);}
        };
        addMouseListener(mouse);addMouseMotionListener(mouse);addMouseWheelListener(mouse);
        addFocusListener(new FocusAdapter(){
            @Override public void focusLost(FocusEvent e){if(armed())direct.cancel();}
        });
        addKeyListener(new KeyAdapter(){
            @Override public void keyPressed(KeyEvent e){
                int n=e.getKeyCode()-KeyEvent.VK_1;
                if(n>=0&&n<=5)select.accept(n);
                else if(e.getKeyCode()==KeyEvent.VK_HOME)resetCamera();
                else if(e.getKeyCode()==KeyEvent.VK_ENTER&&inspect!=null&&selected>=0)inspect.accept(selected);
                else return;
                e.consume();
            }
        });
        resetCamera();
    }
    void setInspect(IntConsumer action){inspect=action;}
    void resetCamera(){if(armed())direct.leave();panCamera=false;focusStation=-1;yaw=tier>0?.058:.23;pitch=tier>0?.385:.642;zoom=1;panX=panY=0;changed();}
    void overhead(){if(armed())direct.leave();panCamera=false;focusStation=-1;yaw=0;pitch=PI/2;zoom=1;panX=panY=0;changed();}
    private void changed(){
        double range=max(.12,(zoom-.46)*.5);
        panX=clamp(panX,-getWidth()*range,getWidth()*range);
        panY=clamp(panY,-getHeight()*range,getHeight()*range);
        camera=true;repaint();
    }
    private void hot(int n){
        if(hover==n)return;
        hover=n;highlight=true;setCursor(Cursor.getPredefinedCursor(n<0?Cursor.MOVE_CURSOR:Cursor.HAND_CURSOR));repaint();
    }

    void update(Observation[] batches,CellularSlab.Reading column,int index,int[] setpoints,boolean[] actions){
        if(batches.length<5||setpoints.length<6||actions.length<5||index< -1||index>5)
            throw new IllegalArgumentException("Expected six station controls and five bulk samples");
        boolean refresh=selected!=index;
        if(!Objects.equals(tin,column)){tin=column;live=true;}
        for(int j=0;j<6;j++){
            if(targets[j]!=setpoints[j]){targets[j]=setpoints[j];live=true;}
            if(j<5){
                if(!Objects.equals(samples[j],batches[j])){samples[j]=batches[j];live=true;}
                if(stirring[j]!=actions[j]){stirring[j]=actions[j];refresh=true;}
            }
        }
        if((panCamera||tier==0&&focusStation==3)&&(index!=3||sheetAt!=3))resetCamera();
        highlight|=selected!=index;selected=index;
        if(live||refresh)repaint();
    }
    private String title(int i){return i==5?"Tin":Session.SLOTS.get(i);}
    private String reading(int i){
        if(i==5)return tin==null?"Empty":fmt("%.1f °C metal",tin.tinC());
        return samples[i]==null?"Empty":samples[i].massKg()==0?"Depleted":deg(samples[i].temperatureC());
    }
    @Override public String getToolTipText(MouseEvent e){
        if(armed())return null;
        int n=hit(e.getX(),e.getY());
        if(n<0)return "Drag to orbit · Shift-drag to pan · Scroll to zoom · Double-click background to reset";
        String data=n<5&&samples[n]!=null?"   ·   "+grams(samples[n].massKg()):"";
        String setting=n<3?"":"   ·   "+targets[n]+" °C set";
        String mix=n<5&&stirring[n]?"   ·   Stirring":"";
        return title(n)+"   ·   "+reading(n)+data+setting+mix+(inspect==null?"":"   ·   Double-click for detail");
    }
    Point stationPoint(int i){
        if(i<0||i>5)throw new IllegalArgumentException("Unknown station");
        prepare();
        Rectangle b=labels[i];
        return b==null?new Point(-1,-1):new Point(b.x+b.width/2,b.y+b.height/2);
    }
    private int hit(int x,int y){
        if(getWidth()<2||getHeight()<2)return -1;
        prepare();
        for(int i=0;i<6;i++)if(annotated&&labels[i]!=null&&labels[i].contains(x,y))return i;
        return tier==0?eye.stationAt(x*ss,y*ss):metal.pick(x,y);
    }
    int pixelOwner(int x,int y){prepare();return tier==0?eye.stationAt(x*ss,y*ss):metal.pick(x,y);}
    // Cross-check the logical input mapping against the actual camera of each renderer.
    Point2D panProjection(double x,double z){
        prepare();
        if(tier>0)return new Point2D.Double(metal.screen(3,0,x,z),metal.screen(3,1,x,z));
        return new Point2D.Double(eye.u(X[3]+x,Z[3]+z)/ss,eye.v(X[3]+x,Y[3],Z[3]+z)/ss);
    }
    private void prepare(){
        if(getWidth()<2||getHeight()<2)return;
        if(w!=getWidth()||h!=getHeight()){w=getWidth();h=getHeight();camera=true;}
        if(!camera&&!live)return;
        long now=System.nanoTime();
        if(tier>0){
            try{
                if(metal==null)metal=new NativeView();
                metal.model.flow=flow;metal.model.film=film;metal.model.sheetAt=sheetAt;metal.model.sheet=sheet;metal.model.parcels=scene.parcels;
                if(panCamera)zoom=DirectPan.focal(w,h)/(1.32*h);
                image=metal.render(w,h,yaw,pitch,zoom,panX,panY,focusStation,tier,samples,tin,targets,live);
                layoutLabels();camera=false;live=false;highlight=false;
                paintMs=(System.nanoTime()-now)*1e-6;
                return;
            }catch(RuntimeException|LinkageError failure){
                warning="Metal failed. Software view active.";
                System.err.println(failure);
                tier=0;light=true;image=null;camera=live=true;resetCamera();
            }
        }
        scene.flow=flow;
        if(light){
            lamp.begin(1370,1210,-.69,1.12,.46,0,0);
            scene.fixed(lamp);lamp.freeze();light=false;
        }else lamp.restore();
        if(camera){
            ss=pressed&&dragged||(long)w*h>900_000?1:2;
            double sx=abs(sin(yaw)),cx=cos(yaw),sp=sin(pitch),cp=cos(pitch);
            double breadth=2140*cx+1450*sx;
            double top=462*cp+(1050*sx+665*cx)*sp;
            double bottom=-455*cp-(1070*sx+774*cx)*sp;
            double unit=zoom*min(.966*w/breadth,.945*h/(top-bottom));
            if(focusStation==3){
                double scale=DirectPan.unit(w,h)*zoom;
                double centre=X[3]*cx-Z[3]*sin(yaw),elevation=Y[3]*cp-(X[3]*sin(yaw)+Z[3]*cx)*sp;
                eye.begin(w*ss,h*ss,yaw,pitch,scale*ss,centre-panX/scale,elevation+panY/scale);
            }else eye.begin(w*ss,h*ss,yaw,pitch,unit*ss,-49*sin(yaw)-panX/unit,(top+bottom)*.5+panY/unit);
            if(image==null||image.getWidth()!=w||image.getHeight()!=h)
                image=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB_PRE);
            eye.identify();scene.fixed(eye);eye.freeze();
            layoutLabels();
        }else eye.restore();
        scene.film=film;scene.sheetAt=sheetAt;scene.sheet=sheet;
        scene.live(lamp,samples,tin,targets);scene.live(eye,samples,tin,targets);eye.shadeFrom(lamp);
        camera=false;live=false;highlight=true;
        paintMs=(System.nanoTime()-now)*1e-6;
    }

    private double xy(int i,int axis,int delta){
        if(tier>0)return metal.screen(i,axis,delta);
        return (axis==0?eye.u(X[i]+delta,Z[i]):eye.v(X[i]+delta,Y[i],Z[i]))/ss;
    }
    private void layoutLabels(){
        Arrays.fill(labels,null);
        int bw=w<630?88:112,bh=w<630?37:41;
        for(int i=0;i<6;i++){
            int x=(int)round(xy(i,0,0)),y=(int)round(xy(i,1,0));
            anchors[i]=new Point(x,y);
            if(x<0||x>=w||y<0||y>=h||w<bw+8||h<bh+8)continue;
            int sign=i<3?1:-1;
            double step=hypot(xy(i,0,100)-xy(i,0,0),
                xy(i,1,100)-xy(i,1,0));
            double reach=switch(i){
                case 0,1->109*sin(pitch);
                case 2->111*sin(pitch)-64*cos(pitch);
                case 3->136*sin(pitch)+39*cos(pitch);
                case 4->174*sin(pitch)+66*cos(pitch);
                default->80*sin(pitch)+32*cos(pitch);
            };
            int tip=(int)max(0,step*.01*reach);
            int distance=(int)clamp(step*(i<3?2.:2.15)+bh*.5,42,108);
            int best=Integer.MAX_VALUE;
            for(int j=0;j<6;j++)for(int k=0;k<7;k++){
                int shift=(k+1)/2*(k%2==0?1:-1);
                int across=(int)(shift*bw*.58);
                int down=(j%2==0?sign:-sign)*(distance+j/2*(bh+6));
                int xx=clamp(x-bw/2+across,4,w-bw-4),yy=clamp(y-bh/2+down,4,h-bh-4);
                int cost=abs(across)+abs(down)+abs(yy-y+bh/2-down)+(j%2)*36;
                if(cost>=best)continue;
                Rectangle trial=new Rectangle(xx-3,yy-3,bw+6,bh+6);
                for(int p=0;p<i;p++)if(labels[p]!=null&&trial.intersects(labels[p]))cost+=10000;
                for(int p=0;p<6;p++)if(trial.contains(xy(p,0,0),xy(p,1,0)))cost+=1200;
                if(cost<best){labels[i]=new Rectangle(xx,yy,bw,bh);best=cost;
                    anchors[i].y=y+Integer.signum(down)*min(tip,max(0,abs(yy+bh/2-y)-bh/2-7));
                }
            }
        }
    }
    private void label(Graphics2D g,int i){
        Rectangle b=labels[i];
        if(b==null)return;
        int x=b.x,y=b.y;
        boolean focus=i==selected,hot=i==hover,small=b.width<100;
        Color accent=focus?WARM:hot?COOL:INK;
        g.setColor(new Color(0,0,0,68));
        g.fillRoundRect(x-1,y+2,b.width+2,b.height+2,13,13);
        g.setColor(focus?c(0x342a22):hot?c(0x193433):new Color(16,25,28,242));
        g.fillRoundRect(x,y,b.width,b.height,12,12);
        g.setStroke(new BasicStroke(focus||hot?1.7f:1));
        g.setColor(focus||hot?accent:c(0x536463));g.drawRoundRect(x,y,b.width,b.height,12,12);
        g.setFont(font(small?11:12,true));g.setColor(accent);
        g.drawString(title(i),x+9,y+15);
        boolean heat=i>=3&&targets[i]!=20,stir=i<5&&stirring[i];
        if(heat){
            g.setFont(font(small?10:11,true));g.setColor(WARM);
            String s=(small?"":"Set ")+targets[i]+"°";
            g.drawString(s,x+b.width-8-g.getFontMetrics().stringWidth(s),y+15);
        }
        g.setFont(font(small?10:11,false));g.setColor((i==5?tin!=null:samples[i]!=null)?COOL:SUB);
        int line=y+b.height-8;
        g.drawString(reading(i),x+9,line);
        if(stir){
            g.setColor(COOL);int xx=x+b.width-20;
            g.setStroke(new BasicStroke(1.45f));
            g.drawArc(xx,line-9,10,9,80,262);g.drawLine(xx+10,line-5,xx+6,line-4);
            g.drawLine(xx+10,line-5,xx+11,line-1);
        }
    }
    @Override protected void paintComponent(Graphics gr){
        prepare();
        if(image==null)return;
        var g=Look.quality(gr);
        g.setPaint(new GradientPaint(0,0,c(0x293a3e),0,h,c(0x11191d)));g.fillRect(0,0,w,h);
        var shade=(Graphics2D)g.create();
        shade.translate(w*.5+panX,h*.63+panY);shade.scale(w*.56*zoom,h*.46*zoom);
        shade.setPaint(new RadialGradientPaint(0,0,1f,new float[]{0,.74f,1},
            new Color[]{new Color(0,0,0,182),new Color(0,0,0,125),new Color(0,0,0,0)}));
        shade.fill(new Ellipse2D.Double(-1,-1,2,2));shade.dispose();
        if(tier==0&&highlight){eye.roomPreview(image,ss,selected,hover);highlight=false;}
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(image,0,0,w,h,null);
        if(armed()){direct.draw(g);g.dispose();return;}
        if(direct!=null&&sheetAt==3)direct.drawReplay(g,flow!=null);
        if(!annotated){
            if(hover>=0)label(g,hover);
            g.dispose();return;
        }
        for(int i=0;i<6;i++){
            Rectangle r=labels[i];if(r==null)continue;
            int x=r.x+r.width/2,y=r.y+r.height/2;
            int dx=anchors[i].x,dy=anchors[i].y;
            g.setStroke(new BasicStroke(3));g.setColor(new Color(5,15,17,117));g.drawLine(x,y,dx,dy);
            g.setStroke(new BasicStroke(1.3f));g.setColor(i==selected?WARM:i==hover?COOL:INK);g.drawLine(x,y,dx,dy);
            g.fillOval(dx-3,dy-3,6,6);
            g.setColor(BG);g.setStroke(new BasicStroke(1));g.drawOval(dx-3,dy-3,6,6);
        }
        for(int i=0;i<6;i++)label(g,i);
        if(isFocusOwner()){g.setColor(COOL);g.drawRect(0,0,w-1,h-1);}
        g.dispose();
    }
}
