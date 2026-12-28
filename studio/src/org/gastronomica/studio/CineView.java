package org.gastronomica.studio;

import org.gastronomica.CellularSlab;
import org.gastronomica.FlowLayer;
import org.gastronomica.Observation;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import static java.lang.Math.*;
import static org.gastronomica.studio.Look.*;

/**
 * One perspective monitor or export worker. Never reads the desktop.
 * Each caller supplies a complete session snapshot and owns one view. The
 * returned pixels belong to this view until its next render.
 */
final class CineView {
    // Preserve Light, Standard, Fine selection order on Metal installations.
    // Software follows these three or is the only menu item on other systems.
    static int tier(int choice){
        return NativeView.READY&&choice>=0&&choice<3?choice+1:0;
    }
    private final NativeView metal=new NativeView();
    private final SoftwareCamera cpu=new SoftwareCamera();
    private boolean software;
    private final Observation[] samples=new Observation[5];
    private final int[] targets={20,20,20,20,20,20};
    private CellularSlab.Reading tin;
    private Session last;
    private int commands;
    private double tick;
    private int w,h;

    BufferedImage render(Session s,ReplayBlade.Stroke stroke,Shot shot,int width,int height,
                         int tier,double probeX,double probeZ){
        return render(s,stroke,shot,width,height,tier,probeX,probeZ,Double.NaN);
    }

    BufferedImage render(Session s,ReplayBlade.Stroke stroke,Shot shot,int width,int height,
                         int tier,double probeX,double probeZ,double cutZ){
        if(tier<0 || tier>3)throw new IllegalArgumentException("Unknown renderer");
        if(s.extended())throw new IllegalArgumentException("Arrangement requires a Full session");
        w=width;h=height;
        int n=s.recording().size();
        boolean useCpu=tier==0||!NativeView.READY;
        boolean changed=s!=last||tick!=s.seconds()||commands!=n||software!=useCpu;
        software=useCpu;
        if(changed){
            for(int i=0;i<5;i++){
                samples[i]=s.at(i);
                targets[i]=i<3?20:s.target(i);
            }
            tin=s.slab();targets[5]=s.tinTarget();
            metal.model.flow=s.flow();metal.model.sheet=s.bed();
            metal.model.film=s.film();metal.model.sheetAt=s.panStation();
            last=null;
        }
        metal.model.tinCutZ=tin==null?Double.NaN:cutZ;
        var image=software?cpu.camera(metal.model,shot,width,height,samples,tin,targets):
                metal.camera(width,height,shot.x(),shot.y(),shot.z(),toRadians(shot.yaw()),toRadians(shot.pitch()),
                shot.distance(),toRadians(shot.fov()),tier,samples,tin,targets,changed);
        last=s;tick=s.seconds();commands=n;
        boolean showBlade=shot.blade()&&stroke!=null&&metal.model.sheetAt==3;
        if(!showBlade&&!shot.labels()&&!shot.probe())return image;
        var g=image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            double scale=max(.68,min(h/810.,w/1440.));
            g.scale(scale,scale);
            if(showBlade){
                ReplayBlade.draw(g,stroke,metal.model.flow!=null,(x,z)->
                    new Point2D.Double(screen(0,x,z)/scale,screen(1,x,z)/scale));
            }
            if(shot.probe()&&metal.model.flow!=null)probe(g,scale,probeX,probeZ);
            if(shot.labels())labels(g,scale,shot);
        } finally {g.dispose();}
        return image;
    }

    private double screen(int axis,double x,double z){
        return software?cpu.screen(3,axis,x,z):metal.screen(3,axis,x,z);
    }
    private void probe(Graphics2D g,double scale,double x,double z){
        FlowLayer.Reading flow=metal.model.flow;
        int n=flow.n();
        int col=(int)floor(x/1000/flow.dx()+.5*n), row=(int)floor(z/1000/flow.dx()+.5*n);
        if(!Double.isFinite(x)||!Double.isFinite(z)||min(col,row)<0||max(col,row)>=n)return;
        var p=flow.cells().get(row*n+col);
        if(!(p.massKg()>0))return;
        // Mark the cell centre in the pan plane. A depth average has no resolved height.
        double u=screen(0,p.x()*1000,p.z()*1000)/scale;
        double v=screen(1,p.x()*1000,p.z()*1000)/scale;
        double width=w/scale,height=h/scale;
        if(u<0||v<0||u>=width||v>=height||width<300||height<175)return;
        var large=font(21,true);
        String top=fmt("CELL %d   ·   DEPTH AVG",p.id());
        String temp=fmt("%.2f °C     ·     %.2f mm",p.temperatureC(),1000*p.depth());
        int bw=g.getFontMetrics(large).stringWidth(temp)+30;
        int left=u<width*.5?24:(int)width-bw-24;
        int y=26;
        var path=new Line2D.Double(u,v,left+bw/2.,y+68);
        g.setStroke(new BasicStroke(4));g.setColor(new Color(15,26,28,175));g.draw(path);
        g.setStroke(new BasicStroke(1.7f));g.setColor(COOL);g.draw(path);
        g.setColor(BG);g.fill(new Ellipse2D.Double(u-8,v-8,16,16));
        g.setColor(COOL);g.fill(new Ellipse2D.Double(u-4,v-4,8,8));
        backing(g,left,y,bw,69);
        g.setColor(COOL);g.setFont(font(14,true));g.drawString(top,left+15,y+23);
        g.setColor(INK);g.setFont(large);g.drawString(temp,left+15,y+51);
    }
    private static void backing(Graphics2D g,int x,int y,int w,int h){
        g.setColor(new Color(11,20,23,223));g.fillRoundRect(x,y,w,h,14,14);
    }
    private void labels(Graphics2D g,double scale,Shot shot){
        int width=(int)(w/scale);
        if(width<350||h/scale<150)return;
        int station=-1;
        double nearest=Double.POSITIVE_INFINITY;
        for(int i=0;i<6;i++){
            double d=hypot(NaturalRoom.X[i]-shot.x(),NaturalRoom.Z[i]-shot.z());
            if((i==5?tin!=null:samples[i]!=null)&&d<nearest){nearest=d;station=i;}
        }
        String name="KITCHEN",body="No material";
        if(station==5){
            name="TIN";body=fmt("%.2f g    ·    %.1f °C metal",1000*tin.balance().storedKg(),tin.tinC());
        }else if(station>=0){
            name=Session.SLOTS.get(station).toUpperCase(java.util.Locale.ROOT);
            var o=samples[station];
            body=o.massKg()<=0?"Depleted":fmt("%.2f g    ·    %.1f °C",1000*o.massKg(),o.temperatureC());
            if(metal.model.sheetAt==station&&metal.model.film!=null)name+=" MATRIX";
        }
        String clock="MODEL    "+Look.clock(tick);
        String read=name+"    /    "+body;
        var small=font(14,true);var large=font(20,true);
        int bw=min(width-48,max(g.getFontMetrics(small).stringWidth(clock),g.getFontMetrics(large).stringWidth(read))+34);
        int y=(int)(h/scale)-96;
        backing(g,24,y,bw,70);
        g.setFont(small);g.setColor(WARM);g.drawString(clock,40,y+24);
        g.setFont(large);g.setColor(INK);g.drawString(fit(g,read,bw-32),40,y+51);
    }
}
