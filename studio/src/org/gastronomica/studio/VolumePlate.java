package org.gastronomica.research;

import java.awt.*;
import org.gastronomica.research.VolumeRun.Frame;
import java.awt.image.*;
import java.io.*;
import java.nio.file.*;
import java.util.Locale;
import java.util.List;
import java.util.ArrayList;
import javax.imageio.ImageIO;
import static org.gastronomica.research.VolumeRun.*;
import static org.gastronomica.research.VolumeView.*;
import static java.lang.Math.*;

/** Native shot track shared with Volume Lab. Left-held state and mode, interpolated camera only. */
public final class VolumePlate {
    static final Color INK=new Color(0x081322),WHITE=new Color(0xfaf3de),
        MUTED=new Color(0xadbed0),ICE=new Color(0x76dad4),GOLD=new Color(0xffc173);
    static String fmt(String s,Object... args){return String.format(Locale.ROOT,s,args);}
    public record Shot(double time,double stamp,double yaw,double elevation,double zoom,
                       int mode,int field,int axis,double layer,int side,String title){
        public Shot{
            if(!(time>=0&&time<=86400&&stamp>=0&&stamp<=32&&abs(yaw)<=36000&&abs(elevation)<=90&&zoom>0&&zoom<=8
                &&mode>=0&&mode<=3&&field>=0&&field<FIELDS.length&&axis>=0&&axis<3&&layer>=0&&layer<=1
                &&side>=0&&side<=2&&title.length()<=48))
                throw new IllegalArgumentException("Camera key outside range");
        }
        public int second(){return (int)floor(stamp);}
        public Camera camera(int n){
            return new Camera(yaw,elevation,zoom,axis,(int)round(layer*(n-1)),mode,mode==2,-1);
        }
    }
    private final List<Shot> keys;
    public VolumePlate(Path file)throws IOException{
        if(!Files.isRegularFile(file)||Files.size(file)>65536)throw new IOException("Expected small GCAM track");
        var k=new ArrayList<Shot>();
        var lines=Files.readAllLines(file);
        if(!lines.getFirst().equals("GCAM-1"))throw new IOException("Shot version");
        for(String line:lines.subList(1,lines.size())){
            if(line.isBlank()||line.startsWith("#"))continue;
            String[] p=line.split(" +",11);
            if(p.length!=11)throw new IOException("Missing field");
            Shot s=new Shot(d(p[0]),d(p[1]),d(p[2]),d(p[3]),d(p[4]),i(p[5]),i(p[6]),i(p[7]),d(p[8]),i(p[9]),p[10]);
            if(k.isEmpty()?s.time!=0:s.time<=k.getLast().time)throw new IOException("Shot order");
            k.add(s);
        }
        if(k.size()<2)throw new IOException("Need keys");
        keys=List.copyOf(k);
    }
    private static double d(String s){return Double.parseDouble(s);}
    private static int i(String s){return Integer.parseInt(s);}
    private static double blend(double x,double y,double t){return x+t*(y-x);}
    public double length(){return keys.getLast().time;}
    public Shot at(double t){
        if(!(t>=0&&t<=length()))throw new IllegalArgumentException("Outside shot");
        int j=0;
        while(j<keys.size()-1&&keys.get(j+1).time<=t)j++;
        Shot a=keys.get(j);
        if(j==keys.size()-1||t==a.time)return a;
        Shot b=keys.get(j+1);
        double f=(t-a.time)/(b.time-a.time),h=f*f*(3-2*f);
        return new Shot(t,blend(a.stamp,b.stamp,f),blend(a.yaw,b.yaw,h),blend(a.elevation,b.elevation,h),
            blend(a.zoom,b.zoom,h),a.mode,a.field,a.axis,blend(a.layer,b.layer,h),a.side,a.title);
    }
    static void text(Graphics2D g,String s,int x,int y,int pt,Color color){
        g.setColor(color);g.setFont(new Font(Font.SANS_SERIF,Font.PLAIN,pt));g.drawString(s,x,y);
    }
    static void display(Graphics2D g,String s,int x,int y,int pt,int limit){
        do{g.setFont(new Font(Font.SERIF,Font.PLAIN,pt--));}
        while(g.getFontMetrics().stringWidth(s)>limit&&pt>16);
        g.setColor(WHITE);g.drawString(s,x,y);
    }
    static void key(Graphics2D g,int x,int y,int f,int mode,int w){
        if(mode==AMBER){
            text(g,"Amber light   /   illustrative opacity from pore fill",x,y,24,GOLD);return;
        }
        text(g,FIELDS[f],x,y,24,WHITE);
        int origin=x+285;
        for(int j=0;j<w;j++){g.setColor(new Color(rgb(j/(double)(w-1))));g.fillRect(origin+j,y-18,1,16);}
        text(g,fmt("%.2f",LO[f]).replaceAll("0+$","").replaceAll("\\.$",""),origin-68,y,22,MUTED);
        text(g,fmt("%.3g",HI[f]),origin+w+12,y,22,MUTED);
        text(g,mode==0?"Composite":"Cell scale",origin+w+100,y,20,MUTED);
    }
    static String readout(Frame f){
        if(f.donor()!=null)return fmt("%.1f mg delivered    /    %.1f mg below midplane",
            f.donor().released()*1e6,f.donor().underHalf()*1e6);
        return fmt("Centroid  %.2f   %.2f   %.2f mm     /     %.1f mm² proxy",f.book().xM()*1e3,
            f.book().yM()*1e3,f.book().zM()*1e3,1e6*f.book().contactM2());
    }
    static String caption(Shot s,int n){
        return MODES[s.mode]+((s.mode==1||s.mode==2)?"    /    "+"XYZ".charAt(s.axis)+"   "+(s.camera(n).layer()+1)+" of "+n:"");
    }
    static void hints(Graphics2D g){
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }
    public static void draw(Graphics2D g,VolumeRun run,Shot s){
        hints(g);
        var p=run.project;int n=p.n(),sec=s.second();
        g.setColor(INK);g.fillRect(0,0,1920,1080);
        boolean pair=s.side==2;
        if(pair){
            for(int k=0;k<2;k++){
                int x=52+k*924;
                Frame f=run.frames[k][sec];
                paint(g,x,164,892,690,f.grid(s.field),s.camera(n));
                text(g,(k==0?"A    ":"B    ")+p.label(k),x+14,900,30,k==0?ICE:GOLD);
                text(g,readout(f),x+14,943,24,WHITE);
            }
            text(g,"G A S T R O N O M I C A     /     XI     +     VOLUME LAB",60,53,22,ICE);
            display(g,s.title,57,128,68,1220);
            text(g,caption(s,n),1370,61,24,MUTED);
            text(g,fmt("Recorded    %02d s    /    %d³",sec,n),1370,117,36,WHITE);
        }else{
            int k=s.side;
            Frame f=run.frames[k][sec];
            paint(g,762,22,1136,935,f.grid(s.field),s.camera(n));
            text(g,"G A S T R O N O M I C A     /     XI",66,89,24,ICE);
            text(g,p.feed()?"02     /     SYNTHETIC SOURCE":"01     /     TWO OIL ORIGINS",66,216,25,GOLD);
            display(g,s.title,62,310,74,660);
            text(g,(k==0?"A    ":"B    ")+p.label(k),66,383,34,WHITE);
            text(g,fmt("%d³    /    %s    /    %02d s",n,caption(s,n),sec),66,447,27,MUTED);
            String[] labels=p.feed()?new String[]{"Solid at source","Liquid held","Delivered","Below midplane"}:
                new String[]{"X coordinate","Y coordinate","Height","Contact proxy"};
            double[] v=p.feed()?new double[]{f.donor().donorSolid()*1e6,f.donor().donorLiquid()*1e6,f.kg()*1e6,f.donor().underHalf()*1e6}:
                new double[]{f.book().xM()*1e3,f.book().yM()*1e3,f.book().zM()*1e3,f.book().contactM2()*1e6};
            text(g,p.feed()?"INVENTORIES    /    mg":"CENTRE OF MASS    /    mm",66,579,21,ICE);
            for(int j=0;j<4;j++){
                int y=645+j*69;
                text(g,labels[j],66,y,30,MUTED);
                text(g,fmt("%.2f%s",v[j],j==3&&!p.feed()?" mm²":""),438,y,35,WHITE);
            }
        }
        g.setColor(new Color(0x314457));g.drawLine(64,977,1856,977);
        g.setColor(GOLD);g.drawLine(64,977,64+56*sec,977);
        key(g,66,1033,s.field,s.mode,275);
        text(g,"32 mm porous cube    /    1 s records    /    Hypothetical flow law",1024,1033,25,MUTED);
    }
    public static BufferedImage still(VolumeRun run,Shot s,int scale){
        var frame=new BufferedImage(1920*scale,1080*scale,BufferedImage.TYPE_3BYTE_BGR);
        var g=frame.createGraphics();
        try{g.scale(scale,scale);draw(g,run,s);}finally{g.dispose();}
        return frame;
    }
    public static void main(String[] args)throws IOException{
        if(args.length!=4)throw new IllegalArgumentException("experiment camera seconds new.png | experiment camera fps -");
        var movie=new VolumePlate(Path.of(args[1]));
        var run=new VolumeRun(load(Path.of(args[0])),q->{});
        if(!args[3].equals("-")){
            try(var out=Files.newOutputStream(Path.of(args[3]),StandardOpenOption.CREATE_NEW)){
                var f=still(run,movie.at(d(args[2])),2);
                if(!ImageIO.write(f,"png",out))throw new IOException("PNG encoder");
            }
            return;
        }
        int fps=i(args[2]);long count=round(movie.length()*fps);
        if(fps<=0||count<1||abs(movie.length()*fps-count)>1e-8)throw new IllegalArgumentException("Non-integral frames");
        try(var raw=new BufferedOutputStream(new FileOutputStream(FileDescriptor.out))){
            for(long j=0;j<count;j++){
                var img=still(run,movie.at(j/(double)fps),2);
                raw.write(((DataBufferByte)img.getRaster().getDataBuffer()).getData());
                if(j%fps==0)System.err.println(j+" / "+count);
            }
        }
    }
}
