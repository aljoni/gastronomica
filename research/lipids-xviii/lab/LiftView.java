package org.gastronomica.research;

import org.gastronomica.Bearing.*;
import static org.gastronomica.Bridge.R;
import static org.gastronomica.Bearing.fraction;
import static org.gastronomica.research.LiftRun.*;
import java.awt.*;
import java.awt.geom.*;
import java.util.Locale;
import static java.lang.Math.*;

/** Projected axial section or view through base. Coordinates are diagnostic only. */
public final class LiftView {
    private LiftView(){}
    public enum Mode { SECTION, BELOW, PROFILE }
    public enum Map {
        PRESSURE("Gauge pressure","Pa",0,50), HEAT("Layer mean","°C",35,65),
        VISCOSITY("Viscosity","mPa s",12,48), FLUX("Base flux","kW/m²",-60,50),
        LOSS("Dissipation density","× mean",0,3), RATE("Radial flow density","× mean",0,1.6);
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
    static final Color TEXT=new Color(0xf4f0df),MUTE=new Color(0xabc1c9),AQUA=new Color(0x70efdc),GOLD=new Color(0xffbd78);
    static final int[] RAMP={0x213650,0x14617c,0x129f9d,0x65dfbf,0xffedb4};
    static final int[] HOT={0x46568f,0x925080,0xc76268,0xf79d64,0xffedb0};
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
    static String endpoint(double v){
        return java.math.BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
    }
    static void fit(Graphics2D g,String s,int x,int y,int size,Color c,int width){
        while(size>1&&g.getFontMetrics(new Font(Font.SANS_SERIF,Font.PLAIN,size)).stringWidth(s)>width)size--;
        label(g,s,x,y,size,c);
    }
    static void line(Graphics2D g,int x,int y,int u,int v,Color c){g.setColor(c);g.drawLine(x,y,u,v);}
    static double value(State s,Rig r,Field f,int i,Map m){
        return switch(m){
            case PRESSURE->f.p()[i];
            case HEAT->s.at(i);
            case VISCOSITY->r.curve().mu(s.at(i))*1000;
            case FLUX->f.baseFlux()/1000;
            case LOSS->f.outlet()==0?0:r.n()*f.depth().loss()[i];
            case RATE->f.outlet()==0?0:r.n()*f.depth().flux()[i];
        };
    }
    static Ellipse2D disc(double a,double b,double y){return new Ellipse2D.Double(-a,y-b,2*a,2*b);}
    static void scene(Graphics2D g,Rig r,State s,Field f,Camera c,int cell){
        double angle=toRadians(c.pitch),co=cos(angle),si=sin(angle);
        boolean below=c.mode==Mode.BELOW,section=c.mode==Mode.SECTION;
        if(below){si=sin(toRadians(47+.55*c.pitch));co=cos(toRadians(47+.55*c.pitch));}
        if(!section&&!below){co=1;si=.00001;}
        double a=460,b=a*si,w=a,z=w*si;
        double mag=72,dy=s.gap()*a/R*mag*co;
        double scale=c.zoom*min(1,604/(2*b+(below?0:dy)+44));
        g.translate(620,550);g.scale(scale,scale);
        double bottom=below?0:dy/2,top=below?0:-dy/2;
        g.setStroke(new BasicStroke(1.8f));
        g.setPaint(new GradientPaint(-510,0,new Color(0x374858),470,0,new Color(0x132638)));
        if(!below){
            g.fill(disc(a+32,b+32*si,bottom+24));
            g.fill(new Rectangle2D.Double(-a-32,bottom,2*a+64,24));
        }
        g.setPaint(new GradientPaint(-480,-160,new Color(0x31495c),440,250,new Color(0x122637)));
        g.fill(disc(a+32,b+32*si,bottom));
        g.setColor(new Color(0x7395a8));g.draw(disc(a+32,b+32*si,bottom));
        for(int i=1;i<=10;i++){
            g.setColor(new Color(255,255,255,i==10?153:46));g.draw(disc(a*i/10,b*i/10,bottom));
        }
        for(int i=0;i<120;i++){
            double o=toRadians(3*i+c.yaw),u=cos(o),v=sin(o)*si,k=i%10==0?23:9;
            g.draw(new Line2D.Double((a+k)*u,bottom+(a+k)*v,(a+29)*u,bottom+(a+29)*v));
        }
        int n=c.field==Map.PRESSURE?r.rings():r.n();
        if(w>0){
            if(!below){
                for(int j=0;j<n;j++){
                    double x1,x2,y1,y2;
                    if(c.field==Map.PRESSURE){x1=w*j/n;x2=w*(j+1)/n;y1=top;y2=bottom;}
                    else{x1=0;x2=w;y1=bottom-dy*(j+1)/n;y2=bottom-dy*j/n;}
                    g.setColor(ramp(value(s,r,f,j,c.field),c.field));
                    for(int sign:new int[]{-1,1})g.fill(new Rectangle2D.Double(sign>0?x1:-x2,y1,x2-x1+.75,y2-y1+.75));
                }
                g.setColor(TEXT);
                if(c.field==Map.PRESSURE){
                    double x=w*(cell+.5)/n;
                    g.draw(new Line2D.Double(x,top,x,bottom));
                }else{
                    double y=bottom-dy*(cell+.5)/n;
                    g.draw(new Line2D.Double(-w,y,w,y));
                }
                g.setColor(new Color(0x95cfcc));g.draw(new Rectangle2D.Double(-w,top,2*w,dy));
            }
            if(below||section){
                for(int j=(c.field==Map.PRESSURE?n:1);j>0;j--){
                    int i=c.field==Map.PRESSURE?j-1:(below?cell:n-1);
                    double frac=c.field==Map.PRESSURE?(double)j/n:1;
                    g.setColor(ramp(value(s,r,f,i,c.field),c.field));
                    g.fill(below?disc(w*frac,z*frac,0):new Arc2D.Double(-w*frac,top-z*frac,2*w*frac,2*z*frac,0,180,Arc2D.CHORD));
                }
                g.setColor(TEXT);
                if(below&&c.field==Map.PRESSURE)g.draw(disc(w*(cell+.5)/n,z*(cell+.5)/n,0));
                if(below){
                    double o=toRadians(c.yaw);
                    g.draw(new Line2D.Double(0,0,w*cos(o),z*sin(o)));
                }
            }
        }
        if(!below){
            g.setPaint(new GradientPaint(-450,0,new Color(0x91b2c9),280,0,new Color(0x354b63)));
            g.fill(new Rectangle2D.Double(-a,top-20,2*a,20));
            double contact=bottom-r.stop()*a/R*mag*co;
            g.setColor(new Color(0xd7e1df));g.draw(new Line2D.Double(-a,top,a,top));
            if(section){
                g.setColor(new Color(0x95b5c7));
                g.draw(new Arc2D.Double(-a,top-b,2*a,2*b,0,180,Arc2D.OPEN));
            }
            g.setColor(GOLD);
            for(int sign:new int[]{-1,1}){
                double x=sign*464;
                g.fill(new Rectangle2D.Double(x-7,contact,14,bottom-contact));
                g.fill(new Rectangle2D.Double(x-14,top-18,28,18));
            }
        }
    }
    public static void paint(Graphics2D g,int width,int height,Journal j,int k,Camera c,String note){
        g.setColor(new Color(0x07121d));g.fillRect(0,0,width,height);
        double scale=min(width/1920.,height/1080.);
        g.translate((width-1920*scale)/2,(height-1080*scale)/2);g.scale(scale,scale);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setPaint(new RadialGradientPaint(566,522,760,new float[]{0,1},new Color[]{new Color(0x153047),new Color(0x07121d)}));
        g.fillRect(0,0,1350,1080);
        State s=j.s(k);Rig r=j.plan().rig();Field f=j.field(k);
        int cell=min(c.cell,(c.field==Map.PRESSURE?r.rings():r.n())-1);
        Graphics2D fig=(Graphics2D)g.create();
        fig.clipRect(26,230,1168,650);scene(fig,r,s,f,c,cell);fig.dispose();
        label(g,"G A S T R O N O M I C A     /     X V I I I           F I N I T E    S U P P L Y      •      "+c.mode,72,72,24,AQUA);
        g.setFont(new Font(Font.SERIF,Font.PLAIN,68));g.setColor(TEXT);g.drawString("Breaking Contact",70,153);
        fit(g,fmt("%.2f s  /  tick %d",k*.05,k),808,150,33,TEXT,392);
        line(g,1220,58,1220,919,new Color(0x324559));
        label(g,fmt("Stop %.0f µm       /       force on stops %.3f mN       /       film %.2f °C",r.stop()*1e6,f.rail()*1e3,s.mean()),76,216,24,MUTE);
        int x=1282;
        Drive d=j.plan().at(k);
        label(g,j.plan().name()+"    /    "+r.ports()+"   •   "+d.gate(),x,79,23,MUTE);
        label(g,fmt("Net %.2f mN    •    base %.1f °C",d.net()*1000,d.bath()),x,132,29,TEXT);
        String state=d.mode()==org.gastronomica.Bearing.Mode.STAGE?"DRIVEN STAGE":s.gap()==r.stop()?"AT STOPS":"CLEAR OF STOPS";
        label(g,state+"       /       lift above stops",x,207,25,GOLD);
        label(g,fmt("%.3f µm",1e6*(s.gap()-r.stop())),x,286,76,TEXT);
        label(g,fmt("Pressure force   %7.3f mN",f.force()*1e3),x,352,31,TEXT);
        label(g,fmt("Chamber          %7.2f Pa",s.pressure()),x,404,31,TEXT);
        label(g,fmt("Charge left       %7.3f µL",s.remaining(r)*1e9),x,456,31,TEXT);
        label(g,fmt("Collected          %7.3f µL",s.out()*1e9),x,508,31,TEXT);
        label(g,fmt("Lid  %.2f °C     •     ports %.1f %%",s.lid(),100*f.gate()),x,565,28,AQUA);
        double span=max(5,ceil((j.s(j.end()).top()-r.stop())*1e6));
        label(g,fmt("Lift    /    0 – %.0f µm",span),x,624,24,MUTE);
        line(g,x,765,x+500,765,MUTE);line(g,x,642,x,765,MUTE);
        Path2D trace=new Path2D.Double();
        for(int t=0;t<=k;t++){
            double pos=765-123*(j.s(t).gap()-r.stop())*1e6/span;
            if(t==0)trace.moveTo(x,pos);else trace.lineTo(x+500.*t/max(1,j.end()),pos);
        }
        g.setColor(GOLD);g.setStroke(new BasicStroke(4));g.draw(trace);
        g.fill(new Ellipse2D.Double(trace.getCurrentPoint().getX()-6,trace.getCurrentPoint().getY()-6,12,12));
        label(g,fmt("0 s     •     gap %.2f µm",s.gap()*1e6),x,807,25,MUTE);
        fit(g,fmt("%.2f s",j.end()*.05),x+365,807,25,MUTE,160);
        label(g,fmt("%d rings    /    %d layers    /    ≤ %.3g ms",r.rings(),r.n(),50./j.plan().sub()),x,875,25,MUTE);
        Map m=c.field;
        int bar=m==Map.RATE||m==Map.LOSS?260:380;
        for(int i=0;i<bar;i++){
            g.setColor(ramp(m.low+(m.high-m.low)*i/(bar-1),m));g.fillRect(77+i,897,1,13);
        }
        fit(g,fmt("%s   %s–%s %s",m.title,endpoint(m.low),endpoint(m.high),m.unit),96+bar,912,25,TEXT,760-bar);
        fit(g,fmt("%s %d    %.2f %s",m==Map.PRESSURE?"Ring":"Layer",cell,value(s,r,f,cell,m),m.unit),877,912,25,GOLD,330);
        label(g,note,73,983,min(34,2620/max(1,note.length())),TEXT);
        label(g,(c.mode==Mode.BELOW?"Through base":"Vertical ×72")+"     /     diagnostic colours    •    10 mm radius   •   primed    •    no capillary traction    •    synthetic, unvalidated",75,1040,24,MUTE);
    }
}
