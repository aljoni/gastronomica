package org.gastronomica.research;
import java.awt.*;
import java.awt.image.*;
import java.io.*;
import java.nio.file.*;
import java.util.ArrayList;
import javax.imageio.ImageIO;
import static java.lang.Math.*;
import static org.gastronomica.research.MaterialView.*;
import static org.gastronomica.research.MaterialRun.*;

/** Editable material camera. Camera time is independent of the held scientific record. */
final class MaterialPlate {
    record Cue(double screen,double physical,Pose pose,int side,String title){}
    final MaterialRun run;
    final ArrayList<Cue> keys=new ArrayList<>();
    MaterialView[] views=new MaterialView[2];
    int previous=-1;
    MaterialPlate(MaterialRun r,Path shot)throws IOException{
        run=r;
        if(Files.size(shot)>65536)throw new IOException("Shot too large");
        var lines=Files.readAllLines(shot);
        if(lines.isEmpty()||!lines.getFirst().equals("MCAM-1 "+run.p.trial()))throw new IOException("Incompatible shot");
        for(String line:lines.subList(1,lines.size())){
            if(line.isBlank()||line.startsWith("#"))continue;
            String[] a=line.strip().split("\\s+",10);
            if(a.length!=10)throw new IOException("Expected camera key and caption");
            double t=Double.parseDouble(a[0]),u=Double.parseDouble(a[1]);
            int side=Integer.parseInt(a[8]);
            Pose p=new Pose(Double.parseDouble(a[2]),Double.parseDouble(a[3]),Double.parseDouble(a[4]),0,0,
                    Integer.parseInt(a[5]),Integer.parseInt(a[6]),Integer.parseInt(a[7]));
            if(!((keys.isEmpty()?t==0:t>keys.getLast().screen)&&Double.isFinite(t)&&u>=0&&u<=r.p.seconds()&&
                abs(p.yaw())<=3600&&abs(p.elev())<=90&&p.zoom()>=.1&&p.zoom()<=4&&
                p.field()>=0&&p.field()<=5&&p.axis()>=0&&p.axis()<3&&p.keep()>0&&p.keep()<=100&&side>=0&&side<=2))
                throw new IOException("Shot key out of range");
            keys.add(new Cue(t,u,p,side,a[9]));
        }
        if(keys.size()<2)throw new IOException("Need two camera keys");
    }
    double duration(){return keys.getLast().screen;}
    Cue sample(double t){
        if(t>=duration())return keys.getLast();
        int i=0;while(keys.get(i+1).screen<=t)i++;
        var a=keys.get(i);var b=keys.get(i+1);
        double u=(t-a.screen)/(b.screen-a.screen),f=u*u*(3-2*u);
        var p=a.pose;var q=b.pose;
        return new Cue(t,a.physical+u*(b.physical-a.physical),
            new Pose(p.yaw()+f*(q.yaw()-p.yaw()),p.elev()+f*(q.elev()-p.elev()),
            p.zoom()+f*(q.zoom()-p.zoom()),0,0,p.field(),p.axis(),
            p.axis()==q.axis()?(int)round(p.keep()+f*(q.keep()-p.keep())):p.keep()),a.side,a.title);
    }
    static void label(Graphics2D g,Color c,String font,int size,int x,int y,String s,int width){
        g.setColor(c);
        do{g.setFont(new Font(font,Font.PLAIN,size--));}
        while(g.getFontMetrics().stringWidth(s)>width && size>10);
        g.drawString(s,x,y);
    }
    static String readout(MaterialView m){
        if(m.solid)return fmt("%.2f mm high    /    %.1f mm² contact    /    %.1f J net heat",
            m.data.s.height()*1e3,m.data.s.contact()*1e6,m.data.s.heat());
        double x=0;for(int i=0;i<m.xyz.length;i+=3)x+=m.xyz[i];
        return fmt("Centre x   %.2f mm    /    %d markers    /    %.1f J net heat",1000*x/m.count,m.count,m.data.f.heat());
    }
    private static String exact(double x){
        return x==rint(x)?fmt("%.0f",x):Double.toString(x);
    }
    static String caption(Plan p,int side){
        return (side==0?"A     ":"B     ")+p.input()+"   "+exact(p.a())+p.units()+
                (side==0?"   held":"   →   "+exact(p.b())+p.units()+"   at  "+(p.fork()==0?"0.00":exact(p.when(p.fork())))+" s");
    }
    BufferedImage frame(double t,int width){
        Cue cue=sample(t);Plan p=run.p;
        int k=(int)floor(cue.physical*p.steps()/p.seconds()+1e-10);
        if(k!=previous){previous=k;views=new MaterialView[2];}
        int h=width*9/16;
        BufferedImage out=new BufferedImage(width,h,BufferedImage.TYPE_3BYTE_BGR);
        var g=out.createGraphics();double unit=width/1920.;
        g.scale(unit,unit);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0x08121b));g.fillRect(0,0,1920,1080);
        label(g,MINT,"Monospaced",22,66,56,"G A S T R O N O M I C A     /     MATERIAL LAB     +     XII",1150);
        label(g,TEXT,"Serif",63,62,132,cue.title,1400);
        label(g,DIM,"Monospaced",22,1536,55,fmt("RECORD    %04d / %04d",k,p.steps()),335);
        label(g,TEXT,"SansSerif",46,1534,124,fmt("%.3f s",p.when(k)),325);
        int count=cue.side==2?2:1,w=count==2?888:1792;
        for(int j=0;j<count;j++){
            int side=count==2?j:cue.side,x=64+j*904;
            if(views[side]==null)views[side]=new MaterialView(run.state(k,side));
            MaterialView m=views[side];
            var raster=m.render((int)round(w*unit),(int)round(716*unit),cue.pose);
            g.drawImage(raster,x,164,w,716,null);
            label(g,side==1?MINT:TEXT,"SansSerif",26,x,922,caption(p,side),w-15);
            label(g,TEXT,"SansSerif",24,x,962,readout(m),w-15);
            if(j==count-1){
                boolean field=cue.pose.field()!=0 && cue.pose.field()!=5;
                int xpos=field?1420:1550;
                label(g,DIM,"Monospaced",20,64,1032,
                    (p.body()?fmt("Synthetic  •  %d³ elements  /  guided base  /  retained melt",p.n()):
                    fmt("Synthetic  •  %d markers  /  symbols can overlap  /  no wetting",m.count))+
                    (cue.pose.keep()==100?"":fmt("   /   %c cut · %d shown",'X'+cue.pose.axis(),m.shown)),1210);
                label(g,TEXT,"SansSerif",24,xpos,1027,fields(p.body())[cue.pose.field()],218);
                if(field){
                    for(int px=0;px<208;px++){g.setColor(new Color(scale(px/207.)));g.fillRect(1644+px,1008,1,11);}
                    label(g,DIM,"Monospaced",18,1644,1043,fmt("%.0f",m.lo),68);
                    label(g,DIM,"Monospaced",18,1800,1043,fmt("%.0f",m.hi),58);
                }
            }
        }
        g.dispose();return out;
    }
    public static void main(String[] args)throws Exception{
        var shot=new MaterialPlate(load(Path.of(args[0])),Path.of(args[1]));
        int width=Integer.parseInt(args[2]);
        if(width<320||width%16!=0||9L*width*width>Runtime.getRuntime().maxMemory())throw new IllegalArgumentException("Width or heap");
        if(args[4].equals("-")){
            int fps=Integer.parseInt(args[3]);
            if(fps<1)throw new IllegalArgumentException("Frame rate");
            var stream=new BufferedOutputStream(System.out);
            for(long i=0;i<round(fps*shot.duration());i++)
                stream.write(((DataBufferByte)shot.frame((double)i/fps,width).getRaster().getDataBuffer()).getData());
            stream.flush();
            if(System.out.checkError())throw new IOException("Frame pipe closed");
        }else{
            try(var out=Files.newOutputStream(Path.of(args[4]),StandardOpenOption.CREATE_NEW)){
                ImageIO.write(shot.frame(Double.parseDouble(args[3]),width),"png",out);
            }
        }
    }
}
