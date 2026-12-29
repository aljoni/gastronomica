package org.gastronomica.research;

import java.awt.*;
import java.awt.image.*;
import java.nio.*;
import java.nio.file.*;
import java.io.*;
import java.util.ArrayList;
import javax.imageio.ImageIO;
import static org.gastronomica.research.HobView.*;
import static org.gastronomica.research.Hob.need;
import static java.lang.Math.*;

/** A separate, integer-frame presentation clock. Every state is selected from the journal. */
public final class HobFilm {
    private HobFilm(){}
    public record Pose(double tick,Camera camera,Field field,String caption){}
    record Key(int frame,Pose pose){}
    static ArrayList<Key> keys(String text,int end){
        var keys=new ArrayList<Key>();
        for(String line:text.lines().toList()){
            if(line.isBlank()||line.startsWith("#"))continue;
            String[] f=line.strip().split("\\s+",11);
            need(f.length==11 && (f[8].equals("1")||f[8].equals("0")),"Shot needs frame, record, yaw pitch range, aim x y z, section 0/1, field, caption");
            int n=Integer.parseInt(f[0]),t=Integer.parseInt(f[1]);
            need(t>=0 && t<=end && (keys.isEmpty()?n==0:n>keys.getLast().frame),"First key zero, increasing frames, valid seconds");
            double[] a=java.util.Arrays.stream(f,2,8).mapToDouble(Double::parseDouble).toArray();
            keys.add(new Key(n,new Pose(t,new Camera(a[0],a[1],a[2],a[3],a[4],a[5],f[8].equals("1")),Field.valueOf(f[9]),f[10])));
        }
        need(keys.size()>=2,"At least two camera keys");return keys;
    }
    static double lerp(double a,double b,double t){return a+(b-a)*t;}
    public static Pose pose(String text,int frame,int lastTick){
        var list=keys(text,lastTick);
        need(frame>=0 && frame<=list.getLast().frame,"Outside camera project");
        for(int i=1;i<list.size();i++){
            Key r=list.get(i),l=list.get(i-1);
            if(frame<r.frame){
                Pose a=l.pose,b=r.pose;Camera u=a.camera,v=b.camera;
                int den=r.frame-l.frame,num=frame-l.frame;
                double m=num/(double)den;
                double t=m*m*(3-2*m);
                if(u.section()!=v.section())t=0;
                Camera c=new Camera(lerp(u.yaw(),v.yaw(),t),lerp(u.pitch(),v.pitch(),t),
                    lerp(u.distance(),v.distance(),t),lerp(u.cx(),v.cx(),t),lerp(u.cy(),v.cy(),t),
                    lerp(u.cz(),v.cz(),t),u.section());
                long tick=((long)a.tick*(den-num)+(long)b.tick*num)/den;
                return new Pose(tick,c,a.field,a.caption);
            }
        }
        return list.getLast().pose;
    }
    static final Color ICE=new Color(0xf4f2e9),JADE=new Color(0x77e6d5),GOLD=new Color(0xffcf87),GRAY=new Color(0xc4d5dc);
    private static void type(Graphics2D g,String text,int x,int y,int size,String font,int style,Color color,boolean right){
        g.setFont(new Font(font,style,size));
        int width=g.getFontMetrics().stringWidth(text);
        int limit=right?655:1220;
        if(width>limit){g.setFont(g.getFont().deriveFont((float)size*limit/width));width=g.getFontMetrics().stringWidth(text);}
        if(right)x-=width;
        g.setColor(new Color(0,0,0,96));g.drawString(text,x+1,y+2);g.setColor(color);g.drawString(text,x,y);
    }
    static void label(Graphics2D g,String text,int x,int y,int size,Color c,boolean right){
        type(g,text,x,y,size,"SansSerif",Font.PLAIN,c,right);
    }
    static void overlay(BufferedImage image,Hob.State s,Pose pose,boolean room){
        Graphics2D g=image.createGraphics();
        g.scale(image.getWidth()/1920.,image.getHeight()/1080.);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Color dark=new Color(3,11,22,238),clear=new Color(3,11,22,0);
        g.setPaint(new GradientPaint(0,0,dark,0,222,clear));g.fillRect(0,0,1920,222);
        g.setPaint(new GradientPaint(0,837,clear,0,1035,dark));g.fillRect(0,837,1920,243);
        var d=s.p.at(min(s.tick,s.p.end()-1));
        String title=switch(s.p.kind()){
            case EMPTY -> "Into the Frying Pan";
            case COLUMN -> d.watts()==0?"The heat we left behind":"Inside the disk";
            case FLOOR -> s.p.rate()==0?"Held inside":"On the metal";
            case TILE -> s.p.rate()==0?"Held inside":"Four open sides";
            case OIL -> "A change of direction";
        };
        type(g,"G A S T R O N O M I C A     /     X I X",70,65,21,"SansSerif",Font.BOLD,JADE,false);
        type(g,title,68,139,62,"Serif",Font.PLAIN,ICE,false);
        type(g,fmt("%03d s    /    %03d s",s.tick,s.p.end()),1852,68,32,"Monospaced",Font.PLAIN,ICE,true);
        label(g,fmt("%.1f W absorbed   ·   %s   ·   centre %.2f °C",d.watts(),d.watts()==0?"power off":d.ring()?"annulus":"central disk",s.pan.at(0)),1850,112,25,GRAY,true);
        String result=switch(s.p.kind()){
            case EMPTY -> fmt("Edge %.2f °C     /     wall %.2f °C",s.pan.at(.1),s.pan.wall());
            case OIL -> fmt("%+.1f°    /    centroid %+.1f mm    /    %.3f mL",d.tilt(),s.x(),s.filmMl());
            case COLUMN -> fmt("Mean index %.3f    /    %.1f J into disk",s.index(),s.pan.transferJ());
            case TILE,FLOOR -> fmt("%.2f mm high    /    %.1f µL out",s.height()*1000,s.filmMl()*1000);
        };
        label(g,result,1850,157,28,GOLD,true);
        String note=switch(s.p.kind()){
            case EMPTY -> "Ø 240 mm     /     4 mm floor     /     annular cells, lumped wall     /     assumed losses";
            case OIL -> "Gravity only    /    olive viscosity    /    pan frame    /    ≥10 µm shown    /    no wetting law";
            case COLUMN -> "Refined coconut inputs    /    fixed 5 mm disk    /    assumed enthalpy curve    /    heating only";
            case FLOOR -> "Synthetic 20 mm cube    /    constrained motion    /    direct contact    /    film ≥10 µm shown";
            case TILE -> "Synthetic 20 mm cube    /    constrained motion    /    60 mm insert    /    film ≥10 µm shown";
        };
        label(g,pose.caption,70,965,36,ICE,false);
        if(s.oil!=null)note=note.replace("olive viscosity","viscosity input");
        label(g,note,71,1019,23,GRAY,false);
        label(g,key(pose.field,s),1850,966,25,JADE,true);
        if(pose.field!=Field.Culinary){
            for(int i=0;i<354;i++){g.setColor(new Color(ramp(i/353.,pose.field==Field.Temperature?HEAT:PHASE)));g.fillRect(1496+i,985,1,7);}
        }
        label(g,(room?"DCW":"Detail")+"   /   unvalidated",1850,1025,20,GRAY,true);
        g.setColor(new Color(0x405363));g.fillRect(70,1050,1780,2);
        g.setColor(JADE);g.fillRect(70,1049,1780*s.tick/s.p.end(),4);g.dispose();
    }
    static BufferedImage frame(HobView view,Hob.Record record,String shot,int frame){
        var p=pose(shot,frame,record.last());var s=record.frame((int)p.tick);
        var im=view.render(s,p.camera,p.field);if(Boolean.getBoolean("hob.requireRoom") && !p.camera.section() && p.camera.pitch()>0)
            need(view.inRoom(),"Requested room unavailable");
        overlay(im,s,p,view.inRoom());return im;
    }
    public static void main(String[] a)throws Exception{
        need(a.length==5,"record.pan project.mshot width frame new.png or width 60 -");
        var record=Hob.Record.open(Path.of(a[0]));
        String shot=Files.readString(Path.of(a[1]));
        int w=Integer.parseInt(a[2]),h=w/16*9;
        need(w>=320 && w%16==0 && (double)w*h*24<Runtime.getRuntime().maxMemory()/2,"Select a smaller 16:9 frame or raise the heap");
        HobView view=new HobView(w,h);
        if(!a[4].equals("-")){
            try(var out=Files.newOutputStream(Path.of(a[4]),StandardOpenOption.CREATE_NEW)){
                ImageIO.write(frame(view,record,shot,Integer.parseInt(a[3])),"png",out);
            }return;
        }
        need(a[3].equals("60"),"Frame keys are 60 Hz");
        byte[] bytes=new byte[4*w*h];IntBuffer pixels=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
        int count=keys(shot,record.last()).getLast().frame;
        try(var out=new FileOutputStream(FileDescriptor.out)){
            for(int i=0;i<count;i++){
                var im=frame(view,record,shot,i);
                pixels.clear();pixels.put(((DataBufferInt)im.getRaster().getDataBuffer()).getData());
                out.write(bytes);
            }
        }
    }
}
