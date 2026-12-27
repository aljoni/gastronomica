package org.gastronomica;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.function.Consumer;
import javax.swing.*;
import static java.lang.Math.*;
import static org.gastronomica.WokLab.*;
import org.gastronomica.WokRun.Display;

/** Diagnostic projections in vessel coordinates. No dynamics or state advance in paint. */
final class WokChart extends JPanel {
    enum Field {
        MATERIAL("Material"), STEEL("Steel °C"), FOOD("Food °C"), CONTACT("Contact"), FLIGHT("Elevation"),
        WATER("Water"), BROWNING("Browning"), OIL("Oil film");
        final String label;
        Field(String label) { this.label = label; }
    }
    static final int STRIDE = 20;
    static final int X=0, Z=1, Y=2, R=4, D=5, KIND=6, FLOOR=7, TOP=8, BOTTOM=9,
            MEAN=10, WATER=11, BROWN=12, MASS=15, DISTANCE=17, GAP=18, STATE=19;
    static final String[] KIND_NAME = {"Beef","Red pepper","Yellow pepper","Onion"};
    static final Color[] PALETTE = colors(0xa96955,0xff5340,0xffc447,0xf4e3c1);
    static final String[] STATES = {"Steel","Lifted","Flight","Stack"};
    static final Color[] SUPPORT = {MINT,EMBER,SKY,ASH};
    static final Color[] HEAT = colors(0x172849,0x375a98,0x9e467e,0xda5444,0xff9e42,0xffefac);
    static final Color[] WET = colors(0x4a3736,0x549aa4,0xaff7ff);
    static final Color[] REACTION = colors(0xffefd1,0xd8883b,0x733923,0x361f15);
    static final Color[] OIL = colors(0x1b2127,0x7a6040,0xe49a3e,0xffec90);
    final ArrayDeque<Display> history = new ArrayDeque<>();
    Field field = Field.STEEL;
    Display s;
    int id;
    private int cx,cy,r;
    private int hover=-1;
    private BufferedImage raster;
    private int[] bins;
    private int lastNr,lastNs;
    private final Consumer<Integer> select;

    private static Color[] colors(int... rgb) {
        Color[] colors = new Color[rgb.length];
        for (int i=0;i<rgb.length;i++) colors[i]=new Color(rgb[i]);
        return colors;
    }
    private static Color color(Color[] ramp, double fraction) {
        double q = max(0,min(1,fraction))*(ramp.length-1);
        int i = min(ramp.length-2,(int)q);
        Color a = ramp[i], b = ramp[i+1];
        double f = q-i;
        return new Color((int)round(a.getRed()*(1-f)+b.getRed()*f),
                (int)round(a.getGreen()*(1-f)+b.getGreen()*f),
                (int)round(a.getBlue()*(1-f)+b.getBlue()*f));
    }
    WokChart(Consumer<Integer> select) {
        this.select=select;
        setOpaque(true);
        setBackground(new Color(0x111315));
        MouseAdapter mouse=new MouseAdapter(){
            @Override public void mouseClicked(MouseEvent e) {
                if(s==null || !s.loaded()) return;
                double dist=Double.POSITIVE_INFINITY;
                int pick=-1;
                for(int i=0;i<count();i++) {
                    double d=hypot(x(i)-e.getX(), y(i)-e.getY());
                    if (d<dist && d<max(10,marker(i)+3)) {pick=i;dist=d;}
                }
                if(pick>=0) select.accept(pick);
            }
            @Override public void mouseMoved(MouseEvent e) {
                if(s==null||r==0||field==Field.FLIGHT) return;
                hover=bin((double)(e.getX()-cx)/r,(double)(cy-e.getY())/r);
                repaint();
            }
            @Override public void mouseExited(MouseEvent e) {hover=-1;repaint();}
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }
    void accept(Display next, boolean reset) {
        if(reset) {history.clear();id=0;hover=-1;}
        s=next;
        while(!history.isEmpty() && history.getFirst().tick()<s.tick()-12*WokRun.HZ) history.removeFirst();
        if(!history.isEmpty() && history.getLast().tick()==s.tick()) history.removeLast();
        history.addLast(s);
        repaint();
    }
    int count(){return s.loaded()?(int)s.stat("count"):0;}
    private static double value(Display s,int i,int k){return s.frame().parcels()[i*STRIDE+k];}
    double p(int i,int k){return value(s,i,k);}
    private int px(double mm){return (int)round(mm*r/s.stat("radius"));}
    private static double worldX(Display d,double x,double y){
        return d.stat("tx")+cos(d.stat("pitch"))*x-sin(d.stat("pitch"))*y;
    }
    private static double worldY(Display d,double x,double y){
        return d.stat("ty")+sin(d.stat("pitch"))*x+cos(d.stat("pitch"))*y;
    }
    private int screenX(Display d,int i){
        return cx+px(field==Field.FLIGHT?worldX(d,value(d,i,X),value(d,i,Y)):value(d,i,X));
    }
    private int screenY(Display d,int i){
        return cy-px(field==Field.FLIGHT?worldY(d,value(d,i,X),value(d,i,Y)):value(d,i,Z));
    }
    int x(int i){return screenX(s,i);}
    int y(int i){return screenY(s,i);}
    private int marker(int i){return field==Field.FLIGHT?4:max(2,px(p(i,R)));}
    // Show centres in world coordinates and only the bottom meridian of the bowl.
    private void elevation(Graphics2D g,int w,int h){
        r=(int)floor(min((w-90)/2.95,(h-110)/1.35));
        cy=h-72-px(42);
        g.setColor(ASH);g.setFont(font(11,true));
        g.drawString("WORLD ELEVATION    /    +y ↑",18,24);
        right(g,"Centres projected along z    ·    Vessel at z = 0",w-18,24);
        for(int y=0;y<=150;y+=50){
            int line=cy-px(y);
            g.setColor(LINE);g.drawLine(66,line,w-20,line);
            g.setColor(ASH);right(g,y+" mm",59,line+4);
        }
        Path2D bowl=new Path2D.Double();
        for(int k=-90;k<=90;k++) {
            double t=k/90., x=s.stat("radius")*t,y=s.stat("height")*t*t;
            int u=cx+px(worldX(s,x,y)),v=cy-px(worldY(s,x,y));
            if(k==-90)bowl.moveTo(u,v);
            else bowl.lineTo(u,v);
        }
        g.setColor(ASH);g.setStroke(new BasicStroke(3f));g.draw(bowl);
        g.setStroke(new BasicStroke(1));
        samples(g);
    }
    int support(int i){return p(i,FLOOR)==1?0:p(i,STATE)==1?1:p(i,STATE)==2?2:3;}
    private Color tint(int i) {
        return switch(field){
            case FOOD -> color(HEAT,p(i,MEAN)/160);
            case WATER -> color(WET,p(i,WATER));
            case BROWNING -> color(REACTION,p(i,BROWN));
            case CONTACT, FLIGHT -> SUPPORT[support(i)];
            case STEEL, OIL -> new Color(0x152028);
            case MATERIAL -> PALETTE[(int)p(i,KIND)];
        };
    }
    private int bin(double dx,double dz) {
        int nr=(int)s.stat("nr"), ns=(int)s.stat("ns");
        int i=(int)(hypot(dx,dz)*nr);
        double theta=atan2(dz,dx);
        if(theta<0) theta+=2*PI;
        return i>=nr?-1:i*ns+min(ns-1,(int)(theta*ns/(2*PI)));
    }
    // Cache the sector address, never the observation. Positive z points up.
    private void surface(Graphics2D g) {
        int nr=(int)s.stat("nr"),ns=(int)s.stat("ns");
        int side=min(1200,2*r);
        if(raster==null||side!=raster.getWidth()||nr!=lastNr||ns!=lastNs) {
            raster=new BufferedImage(side,side,BufferedImage.TYPE_INT_ARGB);
            bins=new int[side*side];
            lastNr=nr;lastNs=ns;
            for(int v=0,k=0;v<side;v++)for(int u=0;u<side;u++) {
                bins[k++]=bin((2*u+1.)/side-1,1-(2*v+1.)/side);
            }
        }
        int[] rgb=new int[nr*ns];
        float[] cells=s.frame().steel();
        for(int k=0;k<rgb.length;k++) {
            rgb[k]=(field==Field.STEEL?color(HEAT,cells[2*k]/300):
                    color(OIL,cells[2*k+1]/.5)).getRGB();
        }
        int[] pixels=((java.awt.image.DataBufferInt)raster.getRaster().getDataBuffer()).getData();
        for(int k=0;k<bins.length;k++) pixels[k]=bins[k]<0?0:rgb[bins[k]];
        g.drawImage(raster,cx-r,cy-r,2*r,2*r,null);
        if(hover>=0) {
            int i=hover/ns,j=hover%ns;
            double rad=r*(i+.5)/nr, angle=2*PI*(j+.5)/ns;
            int x=cx+(int)round(rad*cos(angle)),y=cy-(int)round(rad*sin(angle));
            g.setColor(PAPER);g.drawOval(x-4,y-4,8,8);
        }
    }
    private void blade(Graphics2D g) {
        if(s.stat("blade")!=1)return;
        Graphics2D b=(Graphics2D)g.create();
        b.translate(cx+px(s.stat("bx")),cy-px(s.stat("bz")));
        b.rotate(-atan2(s.stat("uz"),s.stat("ux")));
        int w=px(s.stat("width")), l=px(s.stat("length"));
        b.setColor(new Color(0x72e3e6ea,true));
        b.fillRoundRect(-l,-w/2,l,w,5,5);
        b.setColor(PAPER);
        b.setStroke(new BasicStroke(2));b.drawLine(0,-w/2,0,w/2);
        b.dispose();
    }
    private void samples(Graphics2D g) {
        if(count()==0) return;
        Path2D path=new Path2D.Double();
        for(Display step:history) {
            if(!step.loaded()) continue;
            int u=screenX(step,id), v=screenY(step,id);
            if(path.getCurrentPoint()==null) path.moveTo(u,v);
            else path.lineTo(u,v);
        }
        boolean grid=field==Field.STEEL||field==Field.OIL;
        for(int i=0;i<count();i++) {
            int x=x(i),y=y(i),r=marker(i);
            if(!grid){
                g.setColor(tint(i));g.fillOval(x-r,y-r,2*r,2*r);
            }
            g.setColor(grid?new Color(0x9afafafa,true):new Color(0xaa111315,true));
            g.drawOval(x-r,y-r,2*r,2*r);
            if(field==Field.CONTACT && support(i)!=0){
                g.setColor(INK); g.fillOval(x-2,y-2,4,4);
            }
        }
        g.setStroke(new BasicStroke(3.5f));g.setColor(new Color(0x9c111315,true));g.draw(path);
        g.setStroke(new BasicStroke(1.5f));g.setColor(PAPER);g.draw(path);
        int r=max(3,marker(id))+2, x=x(id), y=y(id);
        g.setColor(INK);g.setStroke(new BasicStroke(4));g.drawOval(x-r,y-r,2*r,2*r);
        g.setColor(PAPER);g.setStroke(new BasicStroke(2));g.drawOval(x-r,y-r,2*r,2*r);
        g.setStroke(new BasicStroke(1));
    }
    private void legend(Graphics2D g,int w,int y) {
        g.setFont(font(12,false));
        if(field==Field.MATERIAL || field==Field.CONTACT || field==Field.FLIGHT) {
            boolean c=field!=Field.MATERIAL;
            int left=w/2-180;
            for(int i=0;i<4;i++){
                g.setColor(c?SUPPORT[i]:PALETTE[i]);
                g.fillOval(left,y-9,8,8);
                g.setColor(PAPER);String name=c?STATES[i]:KIND_NAME[i];
                g.drawString(name,left+14,y);
                left+=new int[]{70,100,116,80}[i];
            }
        } else {
            Color[] ramp=switch(field) {case WATER -> WET;case BROWNING -> REACTION;case OIL -> OIL;default -> HEAT;};
            for(int i=0;i<160;i++) {
                g.setColor(color(ramp,i/159.));g.drawLine(w/2-80+i,y-9,w/2-80+i,y-2);
            }
            String label=switch(field) {
                case STEEL -> "300 °C steel";
                case FOOD -> "160 °C mean";
                case WATER -> "100% water";
                case BROWNING -> "1.0 upper face";
                case OIL -> "0.5+ mm oil";
                default -> "";
            };
            g.setColor(PAPER);g.drawString("0",w/2-98,y);g.drawString(label,w/2+89,y);
        }
    }
    @Override protected void paintComponent(Graphics graphics){
        super.paintComponent(graphics);
        if(s==null||getWidth()<160||getHeight()<170) return;
        Graphics2D g=draw(graphics);
        int w=getWidth(),h=getHeight();
        cx=w/2;cy=h/2-5;r=min((w-74)/2,(h-105)/2);
        if(field==Field.FLIGHT) elevation(g,w,h);
        else {
            g.setColor(ASH);g.setFont(font(11,true));
            g.drawString("VESSEL FRAME    /    +z ↑",18,24);
            String top=hover<0?"Point at steel for a cell reading":
                    fmt("Cell %d    %.1f °C   ·   %.3f mm oil",hover,s.frame().steel()[2*hover],s.frame().steel()[2*hover+1]);
            right(g,top,w-18,24);
            g.setPaint(new GradientPaint(cx-r,cy-r,new Color(0x989da2),cx+r,cy+r,new Color(0x363a3d)));
            g.fillOval(cx-r-5,cy-r-5,2*r+10,2*r+10);
            g.setPaint(new RadialGradientPaint(cx,cy,r,new float[]{0,.85f,1},
                    colors(0x303539,0x1e2227,0x15191d)));
            g.fillOval(cx-r,cy-r,2*r,2*r);
            if(field==Field.STEEL||field==Field.OIL)surface(g);
            g.setColor(new Color(0x24ffffff,true));
            for(int i=1;i<4;i++) {
                int k=i*r/4;g.drawOval(cx-k,cy-k,2*k,2*k);
            }
            samples(g);blade(g);
        }
        g.setColor(ASH);g.setFont(font(11,false));
        g.drawString(fmt("Tilt  %+.1f°",toDegrees(s.stat("pitch"))),18,h-46);
        int span=px(50);
        g.drawLine(w-18-span,h-60,w-18,h-60);
        right(g,"50 mm",w-18,h-43);
        legend(g,w,h-17);
        g.dispose();
    }
}
