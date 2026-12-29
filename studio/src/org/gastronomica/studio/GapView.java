package org.gastronomica.research;

import static org.gastronomica.Clearance.*;
import static org.gastronomica.research.GapRun.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.Locale;
import static java.lang.Math.*;

/** Orthographic instrument. No mutation of the journal. Camera looks from the south
 * or up through the base. Section is partial exposure across the invariant width. */
public final class GapView {
    private GapView(){}
    public enum Mode { SECTION, BELOW, OUTSIDE }
    public enum Map {
        PRESSURE("Gauge pressure","Pa",0,600), HEAT("Liquid temperature","°C",15,48),
        ORIGIN("Left feed by mass","%",0,100), FLUX("Heat from base","kW/m²",-60,60),
        HEIGHT("Clearance","µm",0,250), RATE("Throughput","µL/s",-40,40);
        final String title,unit;
        final double low,high;
        Map(String t,String u,double l,double h){title=t;unit=u;low=l;high=h;}
    }
    public record Camera(Mode mode,Map field,double yaw,double pitch,double zoom,int cell) {
        public Camera {
            if(!(yaw>=-55&&yaw<=55&&pitch>=8&&pitch<=78&&zoom>=.5&&zoom<=1.8))
                throw new IllegalArgumentException("Camera outside inspection limits");
        }
    }
    public static final Camera DEFAULT=new Camera(Mode.SECTION,Map.PRESSURE,-28,28,1,20);
    static final Color TEXT=new Color(0xf5f4ed),MUTE=new Color(0xa9bfce),AQUA=new Color(0x69ead2),GOLD=new Color(0xffc585);
    static final int[] RAMP={0x273468,0x24699a,0x159eaf,0x5bdbc5,0xfbf2bb};
    static final int[] HOT={0x34497b,0x795083,0xc76268,0xf79d64,0xffedb0};
    static String fmt(String s,Object...args){return String.format(Locale.ROOT,s,args);}
    static Color ramp(double v,Map field){
        int[] a=field==Map.HEAT||field==Map.FLUX?HOT:RAMP;
        double x=max(0,min(1,(v-field.low)/(field.high-field.low)))*(a.length-1);
        int i=min(a.length-2,(int)x);
        Color l=new Color(a[i]),h=new Color(a[i+1]);
        double b=x-i;
        return new Color((int)round(l.getRed()*(1-b)+h.getRed()*b),(int)round(l.getGreen()*(1-b)+h.getGreen()*b),(int)round(l.getBlue()*(1-b)+h.getBlue()*b));
    }
    static void label(Graphics2D g,String s,int x,int y,int size,Color c){
        g.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,size));g.setColor(c);g.drawString(s,x,y);
    }
    static void line(Graphics2D g,int x,int y,int u,int v,Color c){g.setColor(c);g.drawLine(x,y,u,v);}
    public record Sample(double x,double gap,double p,double temp,double fraction,double flux,double flow){
        double value(Map m){
            return switch(m){
                case PRESSURE->p;case HEAT->temp;case ORIGIN->fraction;
                case HEIGHT->gap;case FLUX->flux;case RATE->flow;
            };
        }
    }
    static Sample[] sample(Journal j,int tick){
        Rig r=j.plan().rig(); State s=j.s(tick); Field f=j.field(tick);
        Sample[] strip=new Sample[r.n()];
        for(int i=0;i<r.n();i++){
            Slice a=s.at(i);
            double h=r.h(i,s.lift());
            strip[i]=new Sample((i+.5)*r.dx()*1000,h*1e6,f.pressure()[i],a.temp(),100*a.west()/a.kg(),
                2*K*(j.plan().at(tick).bath()-a.temp())/h*.001,W*(f.flux()[i]+f.flux()[i+1])*.5e9);
        }
        return strip;
    }
    private record Projection(double ax,double ay,double bx,double by,double dz,double cy){
        Point2D pt(double x,double y,double z){
            return new Point2D.Double(543+x*ax+y*bx,cy+x*ay+y*by-z*dz);
        }
        Shape face(double...a){
            Path2D.Double s=new Path2D.Double();
            for(int i=0;i<a.length;i+=3){
                Point2D p=pt(a[i],a[i+1],a[i+2]);
                if(i==0)s.moveTo(p.getX(),p.getY());else s.lineTo(p.getX(),p.getY());
            }
            s.closePath();return s;
        }
        void poly(Graphics2D g,Paint p,double...a){
            Shape s=face(a);g.setPaint(p);g.fill(s);
            g.setColor(new Color(208,244,255,110));g.draw(s);
        }
        void slab(Graphics2D g,double x,double y,double X,double Y,double z,double h,Color c){
            double side=bx>0?X:x;
            poly(g,c.darker(),side,y,z,side,Y,z,side,Y,h,side,y,h);
            poly(g,c,x,y,z,X,y,z,X,y,h,x,y,h);
            poly(g,new GradientPaint(300,180,c.brighter(),700,690,c),x,y,h,X,y,h,X,Y,h,x,Y,h);
        }
    }
    static void geometry(Graphics2D g,Sample[] s,Camera c,State body,Field f,Rig rig){
        boolean below=c.mode==Mode.BELOW;
        double yaw=toRadians(c.yaw),pitch=toRadians(c.pitch);
        double extent=(24*abs(sin(yaw))+26*cos(yaw))*sin(pitch)+(below?0:9.4*cos(pitch));
        double scale=c.zoom*min(29,447/extent);
        Projection p=new Projection(scale*cos(yaw),-scale*sin(yaw)*sin(pitch),-scale*sin(yaw)* (below?-1:1),
            -scale*cos(yaw)*sin(pitch)*(below?-1:1),scale*cos(pitch),below?454:454+3.0*scale*cos(pitch));
        Graphics2D h=(Graphics2D)g.create();
        h.clipRect(18,214,1044,478);
        h.setStroke(new BasicStroke(1.2f));
        double z=(rig.stop()+body.lift()+rig.taper())*1e3*22;
        double rail=(rig.stop()+rig.taper())*1e3*22, cut=c.mode==Mode.SECTION?3:-12;
        Color pad=f.reaction()>0?new Color(0xdf9957):new Color(0x405872);
        if(!below){
            p.slab(h,-12,-13,12,13,-1.45,0,new Color(0x223e55));
            p.slab(h,-10,10,10,12,0,rail,pad);
            if(rig.taper()>0){
                double edge=rig.taper()*22000;
                p.poly(h,new Color(0x334860),-10,-10,0,10,-10,0,-10,-10,edge);
                p.poly(h,new Color(0x2e4157),-10,-10,0,-10,-10,edge,-10,10,edge,-10,10,0);
            }
        }
        // Constant milled datum at z=0. For a taper, the floor rises towards the left.
        h.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_OFF);
        for(int k=0;k<s.length;k++){
            int i=c.yaw<0?k:s.length-1-k;
            double x=20.*i/s.length-10,u=20.*(i+1)/s.length-10;
            double a=z-s[i].gap*.022,b=below?0:z;
            Color tint=ramp(s[i].value(c.field),c.field);
            h.setColor(tint);
            h.fill(p.face(x,-10,b,u,-10,b,u,10,b,x,10,b));
            if(!below){
                h.setColor(tint.darker());
                h.fill(p.face(x,-10,a,u,-10,a,u,-10,z,x,-10,z));
                if((i==0&&c.yaw>=0)||(i==s.length-1&&c.yaw<0)){
                    double edge=c.yaw<0?10:-10;
                    h.fill(p.face(edge,-10,a,edge,10,a,edge,10,z,edge,-10,z));
                }
            }
        }
        h.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        double top=below?0:z;
        for(int i=0;i<=s.length;i++){
            double x=20.*i/s.length-10;
            if(i%max(1,s.length/32)==0){
                h.setColor(new Color(240,255,255,52));h.draw(new Line2D.Double(p.pt(x,-10,top),p.pt(x,10,top)));
            }
        }
        int at=min(s.length-1,max(0,c.cell));
        double xp=s[at].x-10;
        h.setColor(TEXT);h.setStroke(new BasicStroke(2));h.draw(new Line2D.Double(p.pt(xp,-10,top),p.pt(xp,10,top)));
        h.setStroke(new BasicStroke(1.2f));
        if(below){
            for(double y:new double[]{-12,10})p.poly(h,pad,-10,y,0,10,y,0,10,y+2,0,-10,y+2,0);
        }else{
            if(c.mode!=Mode.SECTION)p.slab(h,-10,-12,10,-10,0,rail,pad);
            p.slab(h,-10,cut,10,12,z,z+2.1,new Color(0x697e92));
        }
        h.dispose();
    }
    public static void paint(Graphics2D target,int w,int h,Journal j,int tick,Camera c,String caption){
        Graphics2D g=(Graphics2D)target.create();
        g.setColor(new Color(0x081323));g.fillRect(0,0,w,h);
        double k=min(w/1600.,h/900.);
        g.translate((w-1600*k)/2,(h-900*k)/2);g.scale(k,k);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setPaint(new RadialGradientPaint(497,443,760,new float[]{0,1},new Color[]{new Color(0x1a354c),new Color(0x060f1f)}));
        g.fillRect(0,0,1600,900);
        g.setStroke(new BasicStroke(1));
        Color grid=new Color(0x34465b);
        line(g,64,133,1536,133,grid);line(g,1079,161,1079,725,grid);
        label(g,"GASTRONOMICA    /    LIPIDS XVI                                      CONTROLLED CLEARANCE    •    SYNTHETIC",64,47,18,AQUA);
        label(g,"Beneath the Surface",62,108,54,TEXT);
        label(g,fmt("t   %05.2f s",tick*.05),1330,102,34,TEXT);
        State state=j.s(tick);Rig r=j.plan().rig();Drive d=j.plan().at(tick);
        Sample[] samples=sample(j,tick);Field f=j.field(tick);
        geometry(g,samples,c,state,f,r);
        label(g,c.mode==Mode.BELOW?"UNDERSIDE    /    diagnostic transparency":c.mode==Mode.SECTION?"SECTION    /    front rail and part of lid omitted":"EXTERIOR    /    guided lid",64,173,21,AQUA);
        label(g,c.mode==Mode.BELOW?"Amber rails carry reaction   •   blue rails unloaded":"Clearance and stop height ×22   •   lid and base illustrative",64,205,18,MUTE);
        label(g,fmt("20 × 20 mm   /   %d axial cells   /   fully primed",r.n()),64,725,21,MUTE);
        label(g,fmt("%.0f → %.0f Pa     •     %.0f °C base",d.left(),d.right(),d.bath()),678,725,21,TEXT);
        int x=1122;Map m=c.field;
        label(g,m.title+"  /  "+m.unit,x,184,26,TEXT);
        for(int i=0;i<410;i++){g.setColor(ramp(m.low+(m.high-m.low)*i/409.,m));g.fillRect(x+i,207,2,10);}
        label(g,fmt("≤ %.0f",m.low),x,244,18,MUTE);label(g,fmt("≥ %.0f",m.high),x+342,244,18,MUTE);
        int probe=min(r.n()-1,max(0,c.cell));
        double lo=m.low,hi=m.high;
        for(Sample a:samples){lo=min(lo,a.value(m));hi=max(hi,a.value(m));}
        for(int i=0;i<=4;i++)line(g,x,273+i*32,x+410,273+i*32,grid);
        for(int i=0;i<samples.length;i++){
            double u=410.*i/r.n(),v=410.*(i+1)/r.n(),y=401-128*(samples[i].value(m)-lo)/(hi-lo);
            g.setColor(ramp(samples[i].value(m),m));g.fill(new Rectangle2D.Double(x+u,y,v-u+.1,401-y));
            g.setColor(TEXT);g.draw(new Line2D.Double(x+u,y,x+v,y));
        }
        double q=x+410*samples[probe].x/20;
        g.draw(new Line2D.Double(q,261,q,411));
        label(g,fmt("x %.2f mm    /    %.3f %s",samples[probe].x,samples[probe].value(m),m.unit),x,440,22,TEXT);
        label(g,fmt("Profile   %.1f to %.1f   •   0–20 mm",lo,hi),x,473,18,MUTE);
        label(g,fmt("Lift   %.1f µm",state.lift()*1e6),x,537,34,GOLD);
        label(g,fmt("Lid   %.2f °C     /     %.2f mg in slit",state.top(),state.kg()*1e6),x,584,21,TEXT);
        label(g,fmt("Fluid   %+.2f mN     /     rails   %.2f mN",f.force()*1e3,f.reaction()*1e3),x,625,21,TEXT);
        label(g,d.speed()==null?fmt("Weight + load   %.2f mN",d.down()*1e3):fmt("Actuator    %+.2f mN",f.actuator()*1e3),x,666,21,TEXT);
        label(g,fmt("Spring   %.2f mN     /     rails   %.0f Pa",SPRING*state.lift()*1e3,f.reaction()/RAILS),x,707,21,TEXT);
        line(g,64,766,1536,766,grid);line(g,64,766,64+(int)(1472.*tick/max(1,j.end())),766,AQUA);
        label(g,caption,64,820,29,TEXT);
        label(g,"1D flooded strip   /   held 20 Hz states   /   local origins mix numerically   /   illustrative hardware   /   no physical validation",64,868,20,MUTE);
        g.dispose();
    }
}
