package org.gastronomica.research;
import java.awt.*;
import java.awt.image.*;
import java.io.*;
import java.nio.file.*;
import java.util.ArrayList;
import javax.imageio.ImageIO;
import static java.lang.Math.*;
import static org.gastronomica.research.IslandView.*;
import static org.gastronomica.research.IslandRun.*;

/** Editable material camera. Camera time is independent of the held scientific record. */
final class IslandPlate {
    record Cue(double screen,double physical,Pose pose,int side,String title){}
    final IslandRun run;
    final ArrayList<Cue> keys=new ArrayList<>();
    IslandView[] views=new IslandView[2];
    int previous=-1;
    final String source;
    static String readShot(Path path)throws IOException{
        if(Files.size(path)>65536)throw new IOException("Shot too large");
        return Files.readString(path);
    }
    IslandPlate(IslandRun r,Path path)throws IOException{this(r,readShot(path));}
    IslandPlate(IslandRun r,String text)throws IOException{
        run=r;source=text;
        if(text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>65536)throw new IOException("Shot too large");
        var lines=text.lines().toList();
        String prefix="ISLAND-SHOT-1 ";
        if(lines.isEmpty()||!lines.getFirst().startsWith(prefix)||
           !Plan.parse(lines.getFirst().substring(prefix.length())).equals(r.p))
            throw new IOException("Camera needs a matching plan. Check the shot header.");
        for(String line:lines.subList(1,lines.size())){
            if(line.isBlank()||line.startsWith("#"))continue;
            String[] a=line.strip().split("\\s+",13);
            if(a.length!=13)throw new IOException("Expected camera key and caption");
            double t=Double.parseDouble(a[0]),u=Double.parseDouble(a[1]);
            int side=Integer.parseInt(a[10]);
            Pose p=new Pose(Double.parseDouble(a[2]),Double.parseDouble(a[3]),Double.parseDouble(a[4]),
                    Double.parseDouble(a[5]),Double.parseDouble(a[6]),
                    Integer.parseInt(a[7]),Integer.parseInt(a[8]),Integer.parseInt(a[9]),Double.parseDouble(a[11]));
            if(!((keys.isEmpty()?t==0:t>keys.getLast().screen)&&Double.isFinite(t)&&u>=0&&u<=r.p.seconds()&&
                abs(p.yaw())<=3600&&p.elev()>=8&&p.elev()<=90&&abs(p.dx())<=1.5&&abs(p.dy())<=1.5&&p.zoom()>=.1&&p.zoom()<=4&&
                p.field()>=0&&p.field()<fields().length&&abs(p.light())<=180&&a[12].length()<=95&&p.axis()>=0&&p.axis()<3&&p.keep()>0&&p.keep()<=100&&side>=0&&side<=2))
                throw new IOException("Shot key out of range");
            keys.add(new Cue(t,u,p,side,a[12]));
        }
        if(keys.size()<2||duration()<1./60)throw new IOException("Need two camera keys spanning at least 1/60 s");
    }
    double duration(){return keys.getLast().screen;}
    Cue sample(double t){
        if(!Double.isFinite(t)||t<0||t>duration())throw new IllegalArgumentException("Presentation time outside shot");
        if(t>=duration())return keys.getLast();
        int i=0;while(keys.get(i+1).screen<=t)i++;
        var a=keys.get(i);var b=keys.get(i+1);
        double u=(t-a.screen)/(b.screen-a.screen),f=u*u*(3-2*u);
        var p=a.pose;var q=b.pose;
        return new Cue(t,a.physical+u*(b.physical-a.physical),
            new Pose(p.yaw()+f*(q.yaw()-p.yaw()),p.elev()+f*(q.elev()-p.elev()),
            p.zoom()+f*(q.zoom()-p.zoom()),p.dx()+f*(q.dx()-p.dx()),p.dy()+f*(q.dy()-p.dy()),p.field(),p.axis(),
            p.axis()==q.axis()?(int)round(p.keep()+f*(q.keep()-p.keep())):p.keep(),p.light()+f*(q.light()-p.light())),a.side,a.title);
    }
    static void label(Graphics2D g,Color c,String font,int size,int x,int y,String s,int width){
        g.setColor(c);
        do{g.setFont(new Font(font,Font.PLAIN,size--));}
        while(g.getFontMetrics().stringWidth(s)>width && size>10);
        g.drawString(s,x,y);
    }
    static String readout(IslandView m){
        var q=m.data.totals();
        return fmt("Plate mean %.1f °C    /    tilt %+.1f°    /    body %.3f g    /    film %.2f mg",
            q.meanC(),m.tilt(),q.bodyMass()*1000,q.filmMass()*1e6);
    }
    private static String exact(double x){
        return x==rint(x)?fmt("%.0f",x):fmt("%.4g",x);
    }
    static String caption(Plan p,int side){
        boolean a=side==0;
        String tag=a?"A     ":"B     ";
        String timing=exact(p.a())+" → "+exact(p.b())+" °C   at "+exact(p.when(p.fork()))+" s";
        return tag+switch(p.trial()){
            case FIRST->(a?"Sealed":"Four sides")+"   /   bath "+timing;
            case TURN,REVERSE->"Bath "+exact(p.a())+" °C   /   "+(p.trial()==Trial.TURN?"0":"+3")+
                (a?"° held":" → "+exact(p.b())+"°   at "+exact(p.when(p.fork()))+" s");
            case COOL->"Open   /   bath "+(a?exact(p.a())+" °C held":timing);
            case REHEAT->"Bath "+timing+(a?"":"   /   reheat at "+exact(p.when(2*p.fork()))+" s");
            case FREEZE->(a?"Liquid-only":"Phase equilibrium")+"   /   bath "+timing;
            case CONTACT->(a?"Fixed contact":"Evolving contact")+"   /   bath "+timing;
            case PORT->(a?"East only":"Four sides")+"   /   bath "+timing;
            case OBSTACLE->(a?"Clear":"Blocked")+"   /   +3°   /   bath "+timing;
            case HEAT->(a?"Uniform heating":"Graded heating")+"   /   bath "+timing;
            case LOAD->(a?"No load":"30 Pa on east half")+"   /   bath "+timing;
            case COLD->"Open   /   bath "+(a?"15 °C held":timing);
        };
    }
    BufferedImage frame(double t,int width){
        Cue cue=sample(t);Plan p=run.p;
        int k=min(run.last(),(int)floor(cue.physical*p.steps()/p.seconds()+1e-10));
        if(k!=previous){previous=k;views=new IslandView[2];}
        int h=width*9/16;
        BufferedImage out=new BufferedImage(width,h,BufferedImage.TYPE_3BYTE_BGR);
        var g=out.createGraphics();double unit=width/1920.;
        g.scale(unit,unit);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(0x08121b));g.fillRect(0,0,1920,1080);
        label(g,MINT,"Monospaced",22,66,56,"G A S T R O N O M I C A     /     BREAKING FREE     /     XV",1150);
        label(g,TEXT,"Serif",63,62,132,cue.title,1400);
        label(g,DIM,"Monospaced",22,1536,55,fmt("HELD     %04d / %04d",k,p.steps()),335);
        g.setColor(new Color(0x344855));g.fillRect(64,149,1792,3);
        g.setColor(MINT);g.fillRect(64,149,(int)round(1792.*k/p.steps()),3);
        g.setColor(TEXT);g.fillRect(63+(int)round(1792.*p.fork()/p.steps()),145,3,11);
        if(p.trial()==Trial.REHEAT)g.fillRect(63+(int)round(3584.*p.fork()/p.steps()),145,3,11);
        label(g,TEXT,"SansSerif",46,1534,124,fmt("%.3f s",p.when(k)),325);
        int count=cue.side==2?2:1,w=count==2?888:1792;
        for(int j=0;j<count;j++){
            int side=count==2?j:cue.side,x=64+j*904;
            if(views[side]==null)views[side]=new IslandView(IslandSurface.sample(run.state(k,side)));
            IslandView m=views[side];
            var raster=m.render((int)round(w*unit),(int)round(716*unit),cue.pose);
            g.drawImage(raster,x,164,w,716,null);
            label(g,side==1?MINT:TEXT,"SansSerif",26,x,922,caption(p,side),w-15);
            label(g,TEXT,"SansSerif",24,x,962,readout(m),w-15);
            if(j==count-1){
                boolean field=cue.pose.field()!=0 && cue.pose.field()!=5;
                int xpos=field?1360:1596;
                label(g,DIM,"Monospaced",20,64,1032,
                    fmt("Synthetic   /   %d³ + %d²   /   constrained square   /   ",p.n(),p.m())+
                    (cue.pose.plateMap()?"plate map · footprint outlined":"film ≥ 1 µm   /   no wetting law")+
                    (cue.pose.plateMap()||cue.pose.keep()==100?"":fmt("   /   %c section",'X'+cue.pose.axis())),1290);
                label(g,TEXT,"SansSerif",24,xpos,1027,cue.pose.field()==0?"Illustrative lighting":fields()[cue.pose.field()],266);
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
        var shot=new IslandPlate(load(Path.of(args[0])),Path.of(args[1]));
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
