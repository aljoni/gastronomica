package org.gastronomica.research;

import static java.lang.Math.*;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.util.Locale;
import org.gastronomica.ThermalArray.Frame;
import org.gastronomica.MeltSpectrum.State;
import org.gastronomica.research.Comparison.Pair;

/** Common DCW research viewport. One camera, field and section for both calculated arrays. */
public final class ArrayScene {
    private ArrayScene(){}
    static final Color B=new Color(0x091620),P=new Color(0x112532),INK=new Color(0xfff6de),
        GREY=new Color(0xb8cdda),A=new Color(0x81dec9),C=new Color(0xffb467);
    static String f(String format,Object... vals){return String.format(Locale.ROOT,format,vals);}
    static final String[] FIELDS={"Solid fraction","Liquid fraction","Temperature"};
    // DCW lipid scientific palette and orthographic basis. Never modulate field colours by lighting.
    static final int[] LUT={0x172843,0x314674,0x6e5682,0xb15f71,0xe98458,0xfec473,0xfff4c0};
    static int rgb(double x){
        double t=clamp(x,0.,1.)*(LUT.length-1);
        int i=min((int)t,LUT.length-2),v=0;
        for(int b:new int[]{16,8,0}) v|=(int)round(((LUT[i]>>b)&255)*(1-t+i)+((LUT[i+1]>>b)&255)*(t-i))<<b;
        return v;
    }
    static int colour(State s,int field){
        return rgb(switch(field){
            case 0->s.crystallineKg()/s.kg();
            case 1->s.liquidKg()/s.kg();
            case 2->(s.temperatureC()-10)/25;
            default->throw new IllegalArgumentException();
        });
    }
    public record View(int record,int layer,int field,double yaw,double tilt) {}
    public static final int LENGTH=432;
    public static View shot(int frame,int nz){
        return Reel.DEFAULT.at(frame,24,nz);
    }
    static void label(Graphics2D g,double x,int y,String text,int size,Color color,int face,boolean right){
        g.setColor(color);
        g.setFont(new Font(face==1?"Serif":"SansSerif",face==2?Font.BOLD:Font.PLAIN,size));
        g.drawString(text,(float)(x-(right?g.getFontMetrics().stringWidth(text):0)),y);
    }
    static void face(Graphics2D g,AffineTransform transform,Frame frame,int field,int origin,int w,int h,int u,int v){
        var pix=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        for(int j=0;j<h;j++)for(int i=0;i<w;i++)pix.setRGB(i,j,colour(frame.state(origin+i*u+j*v),field));
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(pix,transform,null);
        g.setColor(new Color(206,235,242,140));
        g.draw(transform.createTransformedShape(new Rectangle(0,0,w,h)));
    }
    static void block(Graphics2D g,Frame frame,View v,int x,String name,Color key){
        var s=frame.setup();int nx=s.nx(),ny=s.ny(),nz=s.nz(),z=v.layer+1,stride=nx*ny;
        if(z<1||z>nz)throw new IllegalArgumentException("Section");
        g.setPaint(new GradientPaint(x,135,P,x+450,620,B));g.fillRoundRect(x,126,662,522,20,20);
        double c=cos(toRadians(v.yaw)),r=sin(toRadians(v.yaw)),se=sin(toRadians(v.tilt)),ce=cos(toRadians(v.tilt));
        if(abs(c)<1e-14)c=0;
        if(abs(r)<1e-14)r=0;
        double m=min(600/(nx*abs(c)+ny*abs(r)),322/((nx*abs(r)+ny*abs(c))*se+nz*ce)),dz=m*ce;
        var top=new AffineTransform(m*c,m*r*se,m*r,-m*c*se,x+331,373+dz*(nz*.5-z));
        top.translate(-nx*.5,-ny*.5);
        int nearX=r>0?nx:0,nearY=c>0?0:ny;
        var at=top.transform(new Point2D.Double(0,nearY),null);
        if(c!=0) face(g,new AffineTransform(m*c,m*r*se,0,-dz,at.getX(),at.getY()+z*dz),
                frame,v.field,nearY==0?0:(ny-1)*nx,nx,z,1,stride);
        at=top.transform(new Point2D.Double(nearX,0),null);
        if(r!=0) face(g,new AffineTransform(m*r,-m*c*se,0,-dz,at.getX(),at.getY()+z*dz),
                frame,v.field,nearX==0?0:nx-1,ny,z,nx,stride);
        face(g,top,frame,v.field,(z-1)*stride,nx,ny,1,nx);
        if(z<nz){
            var ghost=AffineTransform.getTranslateInstance(0,-dz*(nz-z));
            ghost.concatenate(top);
            g.setColor(new Color(176,209,222,120));var old=g.getStroke();
            g.setStroke(new BasicStroke(1,BasicStroke.CAP_BUTT,BasicStroke.JOIN_MITER,5,new float[]{4,5},0));
            g.draw(ghost.createTransformedShape(new Rectangle(nx,ny)));
            for(int i:new int[]{0,nx})for(int j:new int[]{0,ny})if(i==nearX||j==nearY){
                var p=new Point(i,j);g.draw(new Line2D.Double(top.transform(p,null),ghost.transform(p,null)));
            }
            g.setStroke(old);
        }
        var b=frame.ledger();
        label(g,x+26,173,name,30,key,1,false);
        label(g,x+636,171,f("Mean  %.2f °C",b.meanC()),21,INK,2,true);
        label(g,x+26,574,f("%.2f g solid",1000*b.solidKg()),25,INK,2,false);
        label(g,x+636,574,f("%.2f g liquid",1000*b.liquidKg()),25,INK,2,true);
        label(g,x+26,612,f("Heat in   %.1f J",b.bathJ()),19,GREY,0,false);
        label(g,x+636,612,f("Cell range   %.2f to %.2f °C",b.minC(),b.maxC()),19,GREY,0,true);
    }
    public static void paint(Graphics2D source,int width,int height,Pair p,View v){
        var g=(Graphics2D)source.create();
        g.setColor(B);g.fillRect(0,0,width,height);
        double k=min(width/1440.,height/810.);
        g.translate((width-1440*k)/2,(height-810*k)/2);g.scale(k,k);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        var plan=p.plan();
        var left=p.a().get(v.record);var right=p.b().get(v.record);
        label(g,48,42,"G A S T R O N O M I C A     /     L I P I D S   X",17,A,2,false);
        label(g,46,98,plan.a()==plan.b()?"Same fat, matched control":"Two fats, matched heating",46,INK,1,false);
        label(g,1394,46,f("Recorded at %d s    ·    Bath %d °C    ·    Start %d °C",10*v.record,plan.bath(),plan.start()),22,INK,2,true);
        label(g,1394,92,f("Layer %d of %d from base    /    %s heat allocation",v.layer+1,left.setup().nz(),plan.flat()?"uniform":"DSC"),20,GREY,0,true);
        block(g,left,v,46,"A   /   "+plan.a().label,A);
        block(g,right,v,732,"B   /   "+plan.b().label,C);
        label(g,48,692,FIELDS[v.field],24,INK,2,false);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_OFF);
        for(int i=0;i<450;i++){
            g.setColor(new Color(rgb(i/449.)));g.fillRect(320+i,674,1,16);
        }
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        label(g,304,691,v.field==2?"10 °C":"0%",19,INK,0,true);
        label(g,788,691,v.field==2?"35 °C":"100%",19,INK,0,false);
        label(g,1394,691,f("%d × %d × %d cells    ·    %d W/(m² K) patch",left.setup().nx(),left.setup().ny(),left.setup().nz(),plan.h()),19,GREY,0,true);
        g.setColor(new Color(0x2a4758));g.fillRect(48,725,1344,4);g.setColor(C);g.fillRect(48,725,1344*v.record/60,4);
        label(g,48,776,"Calculated fields    /    Fixed compartments    /    No flow or deformation    /    Unvalidated",19,GREY,0,false);
        label(g,1394,776,"10 s records",19,A,2,true);g.dispose();
    }
    public static BufferedImage capture(Pair p,View v){
        var image=new BufferedImage(3840,2160,BufferedImage.TYPE_3BYTE_BGR);
        var g=image.createGraphics();paint(g,3840,2160,p,v);g.dispose();
        return image;
    }
}
