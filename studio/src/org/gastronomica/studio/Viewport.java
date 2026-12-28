package org.gastronomica.studio;

import org.gastronomica.CellularSlab;
import org.gastronomica.Component;
import org.gastronomica.Observation;
import javax.swing.JComponent;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.Objects;

import static java.lang.Math.*;
import static org.gastronomica.studio.LabMesh.*;

/** Orthographic view of one detached reading. No physical clock or step is owned by the canvas. */
final class Viewport extends JComponent {
    private static final long serialVersionUID=1L;
    private final LabMesh mesh=new LabMesh();
    private static final int LEGEND=38;
    private static final int[][] SCALE={ {},
        {0x344d97,0x7955ab,0xb74778,0xec7349,0xffbc54,0xfff4cd},
        {0x654133,0x98714e,0xceb885,0x83bab1,0x379dbf,0x1752a6},
        {0x32445a,0x41747e,0x57b99b,0xb2db89,0xf4d978,0xfff5c7}};
    private int slot=-1,field,probe=-1;
    private boolean cut;
    private double yaw,pitch,zoom,scale;
    private Observation batch;
    private CellularSlab.Reading tin;
    private BufferedImage meshImage;
    private boolean redraw=true;
    private int oldWidth,oldHeight;
    private int previousX,previousY;

    Viewport(){
        setOpaque(true);
        setPreferredSize(new Dimension(620,385));
        setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        setToolTipText("Drag to orbit, scroll to zoom, double-click to reset");
        var mouse=new MouseAdapter(){
            @Override public void mousePressed(MouseEvent e){previousX=e.getX();previousY=e.getY();}
            @Override public void mouseDragged(MouseEvent e){
                // Same response and coordinate convention as Lab's View.drag.
                yaw-=(e.getX()-previousX)*.008;
                pitch=clamp(pitch+(e.getY()-previousY)*.007,.14,PI/2);
                previousX=e.getX();previousY=e.getY();changed();
            }
            @Override public void mouseWheelMoved(MouseWheelEvent e){
                zoom=clamp(zoom*exp(-.115*e.getPreciseWheelRotation()),.46,4);
                e.consume();changed();
            }
            @Override public void mouseClicked(MouseEvent e){if(e.getClickCount()==2)resetCamera();}
        };
        addMouseListener(mouse);addMouseMotionListener(mouse);addMouseWheelListener(mouse);
        resetCamera();
    }

    private void changed(){redraw=true;repaint();}

    void resetCamera(){
        // A shallow section looks into the open half. The bowl needs a higher camera.
        yaw=cut?.19:slot==3?-.13:.26;
        pitch=cut?.38:slot==2?.94:slot==5?.69:.79;
        zoom=1;changed();
    }

    void overhead(){yaw=0;pitch=PI/2;zoom=1;changed();}

    void update(int station,Observation sample,CellularSlab.Reading column,int mode,boolean section,int index){
        if(station<0||station>5||mode<0||mode>3)throw new IllegalArgumentException("Unknown station or field");
        boolean spatial=station==5;
        if(spatial)sample=null;
        else {column=null;section=false;}
        if(column==null||index<0||index>=column.layers().size())index=-1;
        boolean viewChange=slot!=station||cut!=section;
        if(!viewChange&&Objects.equals(batch,sample)&&Objects.equals(tin,column)&&mode==field&&index==probe)return;
        slot=station;batch=sample;tin=column;field=mode;cut=section;probe=index;
        if(viewChange)resetCamera();else changed();
    }

    private static int mix(int p,int q,double t){
        t=clamp(t,0,1);
        int c=0;
        for(int k=0;k<24;k+=8)c|=(int)round(((p>>k)&255)*(1-t)+((q>>k)&255)*t)<<k;
        return c;
    }
    private int palette(double t){
        int[] ramp=SCALE[field];
        double f=clamp(t,0,1)*(ramp.length-1);int n=min(ramp.length-2,(int)f);
        return mix(ramp[n],ramp[n+1],f-n);
    }
    private double bulk(){
        return switch(field){
            case 1->batch.temperatureC()/200;
            case 2->batch.moisture();
            case 3->batch.massKg()>0?batch.kg(Component.FAT)/batch.massKg():0;
            default->0;
        };
    }
    private double scalar(CellularSlab.Layer l){
        return switch(field){
            case 1->l.c()/200;
            case 2->l.dryKg()+l.waterKg()>0?l.waterKg()/(l.waterKg()+l.dryKg()):0;
            case 3->l.support();
            default->0;
        };
    }
    private void board(boolean wood){
        int base=wood?0xa76c3e:0x566469;
        mesh.box(0,-13,0,316,21,215,7,0,base,wood?WOOD:METAL);
        mesh.box(0,-2.6,0,316,5.2,215,2.5,0,wood?0xcc925d:0x67797b,wood?WOOD:MATTE);
        for(int s:new int[]{-1,1}){
            mesh.box(0,.07,s*98,296,.14,1.4,.05,0,wood?0x835836:0x465157,MATTE);
            mesh.box(s*148,.07,0,1.4,.14,197,.05,0,wood?0x825635:0x465157,MATTE);
        }
        if(wood){
            for(int i=-4;i<=4;i++)
                mesh.box(0,-13,22*i,316.2,11,19,2,0,(i&1)==0?0xdb9d63:0xa76b37,WOOD);
        }else{
            for(int x:new int[]{-126,126})for(int z:new int[]{-75,75})
                mesh.box(x,-25,z,24,5,21,2,0,0x182327,MATTE);
        }
    }
    private void bowl(){
        int steel=0xafb9be;
        mesh.disc(77,0,0x557983,CERAMIC,false,.56);
        mesh.lathe(0x81a9b1,CERAMIC,false,
            77,0, 83,1, 90,4, 96,10, 101,18, 105,28, 109,42, 111,55,
            112,65,113,66,116,66,116,61,114,43,109,22,100,4,94,-3,82,-6,68,-7,0,-7);
        mesh.lathe(steel,METAL,false,112,64,112.6,66.5,113.5,67.4,116,67.6,117,66.2,117.2,63,116,61);
    }
    private void pan(){
        // Lab's 278 mm skillet profile and angled handle. Mount and feet are visual references.
        int iron=0x34393c, steel=0xb1b6b9;
        mesh.disc(99,0,0x505558,MATTE,false,.67);
        mesh.lathe(iron,MATTE,false,
            99,0,105,.03,111,.5,116,1.9,120,4.8,123,9.5,126,17,130,28,133.5,36,
            134.7,38.5,135.4,39.2,136.5,39.45,137.8,39.3,138.8,38.7,139.2,37.6,
            138.6,35.3,135,26,128,7,125,0,121,-4.8,115,-8.6,110,-9,0,-9);
        mesh.lathe(steel,METAL,false,134.6,38.6,135.4,39.35,136.5,39.6,137.8,39.45,138.8,38.85,139.2,37.6);
        double a=.54;
        mesh.box(147*cos(a),23,-147*sin(a),39,18,39,6,a,iron,MATTE);
        mesh.box(171*cos(a),29,-171*sin(a),32,21,27,7,a,steel,METAL);
        mesh.box(236*cos(a),32,-236*sin(a),128,27,35,12,a,0x69402c,WOOD);
        for(double b:new double[]{181,292})
            mesh.box(b*cos(a),32,-b*sin(a),8,27.5,36,3,a,steel,METAL);
        for(int s:new int[]{-1,1})
            mesh.box(127*cos(a)+12*s*sin(a),22,12*s*cos(a)-127*sin(a),5,9,9,2,a,steel,METAL);
    }
    private void oven(){
        int steel=0x96a6ad;
        for(int j=-9;j<=9;j++)mesh.box(17*j,-10,0,4,4,252,1.9,0,steel,METAL);
        for(int s:new int[]{-1,1}){
            mesh.box(0,-13,s*126,328,7,7,3,0,steel,METAL);
            mesh.box(s*164,-11,0,7,7,259,3,0,steel,METAL);
        }
        mesh.box(0,-4,0,284,8,214,3,0,0x47535b,MATTE);
        for(int s:new int[]{-1,1}){
            mesh.box(0,6,s*105,286,15,6,2,0,0x69787c,METAL);
            mesh.box(s*140,6,0,6,15,210,2,0,0x69787c,METAL);
        }
    }
    private void vessel(){
        double r=Session.TIN_RADIUS_MM,rim=Session.TIN_RIM_MM;
        int steel=0xb9bfc1;
        mesh.disc(r,0,steel,METAL,cut,.73);
        mesh.lathe(steel,METAL,cut,r,0,r,rim-.1);
        mesh.lathe(steel,METAL,cut,r,rim-.1,r+.08,rim+.32,r+.38,rim+.49,r+.91,rim+.48,
            r+1.25,rim+.22,r+1.25,rim-.23,r+.88,rim-.47);
        mesh.lathe(steel,METAL,cut,r+.88,rim-.47,r+.88,.12,r+.75,-.49,r+.19,-.88,0,-.88);
        if(cut){
            mesh.plane(-r-.88,r+.88,-.88,0,0xc4cccf);
            mesh.plane(-r-.88,-r,0,rim+.32,0xc4cccf);
            mesh.plane(r,r+.88,0,rim+.32,0xc4cccf);
        }
        if(tin==null)return;
        for(var layer:tin.layers()){
            double lo=layer.lowM()*1000,hi=layer.highM()*1000;
            int tone=field==0?0xe8c896:palette(scalar(layer));
            // The solver supplies all layer bounds. The axial field has no radial gradient.
            mesh.side(r,lo,hi,tone,field==0?SOLID:FLAT,cut);
            if(cut)mesh.plane(-r,r,lo,hi,tone);
            if(layer==tin.layers().getLast())mesh.disc(r,hi,tone,field==0?SOLID:FLAT,cut,.96);
        }
    }

    private double radius(){
        double ceiling=switch(slot){case 2->75;case 3->97;default->92;};
        return batch==null?0:min(ceiling,cbrt(max(0,batch.volumeM3())*1e9/(PI*.43)));
    }
    private void bulkMesh(double radius,double height){
        if(radius<=0||height<=0)return;
        int color;
        if(field!=0)color=palette(bulk());
        else{
            // An illustrative tint for the entire volume. No ingredient lookup or surface texture.
            double fat=batch.kg(Component.FAT)/batch.massKg();
            int base=mix(0xf1d59f,0xaddaeb,pow(batch.moisture(),8));
            color=mix(mix(base,0xf7bf5e,fat),0x895030,batch.sensory().browning());
        }
        mesh.shadow(radius,height);
        mesh.side(radius,0,height,color,field==0?SOLID:FLAT,false);
        mesh.disc(radius,height,color,field==0?SOLID:FLAT,false,field==0?.95:1);
    }

    private void scene(int w,int h){
        int samples=w*(long)h>1_300_000?1:2;
        double r=radius(),batchHeight=r>0?batch.volumeM3()*1e9/(PI*r*r):0;
        double height=slot==5&&tin!=null?tin.layers().getLast().highM()*1000:batchHeight;
        double cp=cos(pitch),sp=sin(pitch),cy=abs(cos(yaw)),sy=abs(sin(yaw));
        double centre=0,span,top,bottom;
        if(slot==5){
            // Enclose the exact orthographic projection of the surviving half-disc, including overhead.
            double radius=Session.TIN_RADIUS_MM+1.25;
            span=2*radius;
            double front=cut&&cos(yaw)>=0?radius*sy:radius;
            double back=cut&&cos(yaw)<0?radius*sy:radius;
            bottom=-.88*cp-front*sp;top=max(Session.TIN_RIM_MM+.49,height)*cp+back*sp;
        }else if(slot==3){
            // Keep the far tip of the Lab handle in view while orbiting.
            double tx=304*cos(yaw-.54),tz=304*sin(yaw-.54);
            double a=min(-139,tx-18),b=max(139,tx+18);
            span=b-a;centre=(a+b)/2;
            bottom=min(-9*cp-139*sp,17*cp-(tz+18)*sp);
            top=max(max(40,height)*cp+139*sp,46*cp-(tz-18)*sp);
        }else if(slot==2){
            span=238;bottom=-7*cp-118*sp;top=max(68,height)*cp+118*sp;
        }else{
            double wx=slot==4?168:158,wz=slot==4?130:108;
            span=2*(wx*cy+wz*sy);
            double extent=wx*sy+wz*cy;
            bottom=-27*cp-extent*sp;top=max(slot==4?14:0,height)*cp+extent*sp;
        }
        scale=zoom*min(.89*w/span,.85*h/(top-bottom));
        meshImage=mesh.begin(w*samples,h*samples,yaw,pitch,scale*samples,centre,(top+bottom)/2);
        switch(slot){
            case 0,1->board(slot==1);
            case 2->bowl();
            case 3->pan();
            case 4->oven();
            case 5->vessel();
            default->{}
        }
        if(slot!=5)bulkMesh(r,batchHeight);
        oldWidth=w;oldHeight=h;redraw=false;
    }

    private void indicator(Graphics2D g,int w){
        if(!cut||probe<0||tin==null||cos(yaw)<=0||pitch>1.52)return;
        var layer=tin.layers().get(probe);
        double r=Session.TIN_RADIUS_MM,k=meshImage.getWidth()/(double)w;
        double a=mesh.u(-r,0)/k,b=mesh.u(r,0)/k;
        double lo=layer.lowM()*1000,hi=layer.highM()*1000;
        var line=new Path2D.Double();
        line.moveTo(a,mesh.v(-r,lo,0)/k);line.lineTo(b,mesh.v(r,lo,0)/k);
        line.lineTo(b,mesh.v(r,hi,0)/k);line.lineTo(a,mesh.v(-r,hi,0)/k);line.closePath();
        g.setStroke(new BasicStroke(2.5f));g.setColor(new Color(0,0,0,130));g.draw(line);
        g.setStroke(new BasicStroke(1f));g.setColor(Color.WHITE);g.draw(line);
        double ym=mesh.v(r,(hi+lo)*.5,0)/k;
        g.setColor(Look.WARM);g.fill(new Ellipse2D.Double(b+9,ym-3.5,7,7));
    }

    private void legend(Graphics2D g,int w,int h){
        g.setColor(new Color(0x141c20));g.fillRect(0,h,w,LEGEND);
        g.setColor(Look.GRID);g.drawLine(0,h,w,h);
        int y=h+24;
        g.setFont(Look.font(12,false));
        g.setColor(Look.SUB);
        double mm=1;
        for(double t:new double[]{1,2,5,10,20,50,100,200,500,1000})if(scale*t<=64)mm=t;
        int end=17+(int)round(mm*scale);
        g.drawLine(17,y-4,end,y-4);g.drawLine(17,y-8,17,y);g.drawLine(end,y-8,end,y);
        g.drawString((int)mm+" mm",end+7,y);
        String value="";
        if(slot==5&&probe>=0){
            var l=tin.layers().get(probe);
            value="Cell "+(probe+1)+"   "+switch(field){
                case 1->Look.deg(l.c());
                case 2,3->Look.fmt("%.1f%%",scalar(l)*100);
                default->Look.fmt("%.2f mm",1000*(l.highM()-l.lowM()));
            };
        }else if(slot==5&&tin!=null)value=Look.fmt("%.2f mm",1000*tin.layers().getLast().highM());
        else if(batch!=null&&batch.massKg()==0)value="Depleted";
        else if(batch!=null)value=switch(field){
            case 1->Look.deg(batch.temperatureC());
            case 2,3->Look.fmt("%.1f%%",100*bulk());
            default->Look.fmt("%.1f mL",batch.volumeM3()*1e6);
        };
        int edge=w-16-g.getFontMetrics().stringWidth(value);
        g.setColor(Look.INK);g.drawString(value,edge,y);
        g.setColor(Look.SUB);
        int left=min(157,end+76);
        if(field==0){
            g.drawString(Look.fit(g,"Illustrative shading",max(0,edge-left-8)),left,y);
        }else{
            String label=switch(field){case 1->"Temp.";case 2->"Water";default->slot==5?"Setting":"Fat";};
            String limit=field==1?"200 °C":"100%";
            int a=left+g.getFontMetrics().stringWidth(label)+32,b=min(a+155,edge-66);
            if(b-a<20)return;
            g.drawString(label,left,y);g.drawString("0",a-14,y);g.drawString(limit,b+7,y);
            for(int k=a;k<b;k++){
                g.setColor(new Color(palette((k-a)/(double)(b-a-1))));
                g.drawLine(k,y-9,k,y-1);
            }
        }
    }
    @Override protected void paintComponent(Graphics gr){
        var g=Look.quality(gr);
        int w=getWidth(),h=getHeight()-LEGEND;
        if(w<2||h<2){g.dispose();return;}
        if(redraw||oldWidth!=w||oldHeight!=h)scene(w,h);
        g.setPaint(new GradientPaint(0,0,new Color(0x29373d),0,h,new Color(0x121b20)));
        g.fillRect(0,0,w,h);
        double radius=scale*(slot==5?35:slot==2?115:162);
        double ss=meshImage.getWidth()/(double)w;
        double y=mesh.v(0,slot==5?-1:slot==2?-8:slot==3?-10:-21,0)/ss;
        var shadow=(Graphics2D)g.create();
        shadow.translate(mesh.u(0,0)/ss,y);shadow.scale(radius,radius*max(.24,sin(pitch)));
        shadow.setPaint(new RadialGradientPaint(0,0,1.19f,new float[]{0,.7f,1},
            new Color[]{new Color(0,0,0,155),new Color(0,0,0,115),new Color(0,0,0,0)}));
        shadow.fill(new Ellipse2D.Double(-1.2,-1.2,2.4,2.4));shadow.dispose();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(meshImage,0,0,w,h,null);
        indicator(g,w);legend(g,w,h);
        g.dispose();
    }
}
