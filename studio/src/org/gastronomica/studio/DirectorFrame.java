package org.gastronomica.research;

import java.awt.*;
import java.awt.image.*;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.function.IntConsumer;
import javax.imageio.ImageIO;
import static java.lang.Math.*;
import static org.gastronomica.research.FilmProject.*;
import static org.gastronomica.research.HobView.*;
import static org.gastronomica.research.Hob.need;

/** One renderer per worker. Per-panel projection and phase data come directly from HobView. */
final class DirectorFrame {
    private final int width,height;
    private HobView single,paired;
    String presentation="";
    DirectorFrame(int w){
        need(w>=320 && w%16==0 && w<=8192 && (long)w*(w/16*9)<=24_000_000 &&
            (double)w*(w/16*9)*32<Runtime.getRuntime().maxMemory()*.43,
            "Use a 16:9 width divisible by 16 within the available heap and viewport budget.");
        width=w;height=w/16*9;
    }
    private HobView panel(boolean pair){
        if(pair){
            if(paired==null)paired=new HobView(width/2,height);
            return paired;
        }
        if(single==null)single=new HobView(width,height);
        return single;
    }
    private static final Color PAPER=new Color(0xfff7e8),MINT=new Color(0x8be5d2),
        AMBER=new Color(0xffc484),SILVER=new Color(0xcadadf);
    private static void text(Graphics2D g,String s,int x,int y,int size,Color color,
                             boolean right,int span,boolean display) {
        if(s.isBlank())return;
        g.setFont(new Font(display?Font.SERIF:Font.SANS_SERIF,Font.PLAIN,size));
        int w=g.getFontMetrics().stringWidth(s);
        if(w>span){
            g.setFont(g.getFont().deriveFont((float)size*span/w));
            w=g.getFontMetrics().stringWidth(s);
        }
        if(right)x-=w;
        g.setColor(new Color(0,0,0,145));g.drawString(s,x+1,y+2);
        g.setColor(color);g.drawString(s,x,y);
    }
    private static String detail(Hob.State s,String id){
        var d=s.p.at(s.tick);
        String watts=d.watts()==0?"off":fmt("%.1f W",d.watts());
        return id+"   •   "+watts+fmt("    /    %.2f °C centre    /    ",s.pan.at(0))+
            switch(s.p.kind()){
                case EMPTY -> fmt("%.2f °C wall",s.pan.wall());
                case OIL -> fmt("%+.1f°    •    x̄ %+.2f mm",d.tilt(),s.x());
                case FLOOR,TILE -> fmt("%.2f mm high    •    %.1f µL out",s.height()*1000,s.filmMl()*1000);
                case COLUMN -> fmt("%.3f mean index",s.index());
            };
    }
    private static String scope(Hob.State s,Look look){
        String cutoff=look.cutoffUm()==0?"all positive columns":fmt("film ≥%.4g µm",look.cutoffUm());
        return switch(s.p.kind()){
            case EMPTY -> "Equivalent wall    /    radial metal    /    absorbed power";
            case COLUMN -> "Fixed slab    /    trial enthalpy curve    /    heating only";
            case OIL -> "Trial gravity film    /    one-way temperature    /    "+cutoff;
            case FLOOR,TILE -> "Synthetic body    /    "+(s.patchMap==null?"insert":"direct contact")+"    /    "+cutoff;
        };
    }
    private void labels(Graphics2D g,Shot s,Pose p,Hob.State[] states){
        if(s.overlay()==Overlay.Clean)return;
        g.scale(width/1920.,height/1080.);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Color dark=new Color(3,12,18,239),clear=new Color(3,12,18,0);
        boolean pair=states.length==2,full=s.overlay()==Overlay.Full;
        if(full||!s.title().isEmpty()){
            g.setPaint(new GradientPaint(0,full?174:100,dark,0,full?258:194,clear));
            g.fillRect(0,0,1920,full?258:194);
        }
        if(full||!s.caption().isEmpty()){
            g.setPaint(new GradientPaint(0,full?835:898,clear,0,full?954:996,dark));
            g.fillRect(0,full?835:898,1920,260);
        }
        text(g,s.title(),69,full?127:111,61,PAPER,false,full?1145:1760,true);
        text(g,s.caption(),70,full?963:1011,36,PAPER,false,full?1270:1775,false);
        if(!full)return;
        text(g,"G A S T R O N O M I C A     /     "+(s.section()?"SECTION":s.room().name().toUpperCase(java.util.Locale.ROOT)),
             71,58,21,MINT,false,1060,false);
        text(g,"Observation    "+p.second()+" s",1850,59,30,PAPER,true,581,false);
        text(g,key(s.field(),states[0]),1850,111,28,MINT,true,590,false);
        if(s.field()!=Field.Culinary){
            for(int i=0;i<316;i++){
                g.setColor(new Color(ramp(i/315.,s.field()==Field.Temperature?HEAT:PHASE)));g.fillRect(1534+i,124,1,6);
            }
        }
        String[] ids=s.ids();
        text(g,detail(states[0],ids[0]),71,180,26,pair?MINT:AMBER,false,pair?825:1680,false);
        if(pair)text(g,detail(states[1],ids[1]),1850,180,26,AMBER,true,825,false);
        String note=scope(states[0],s.look());
        if(pair&&!note.equals(scope(states[1],s.look())))note+="    •    "+scope(states[1],s.look());
        text(g,note,70,1026,23,SILVER,false,1250,false);
        String summary=s.look().reconstruct()?presentation:geometry(s.look())+"    /    "+(s.section()?"cutaway":"true scale");
        text(g,summary,1850,964,23,MINT,true,480,false);
        text(g,"Experimental    /    unvalidated",1850,1026,22,SILVER,true,480,false);
        g.setColor(MINT);g.fillRect(70,1054,1780,2);
    }
    BufferedImage render(FilmProject film,int frame){
        int i=film.shotAt(frame);
        Shot shot=film.shots.get(i);
        Pose p=shot.at(frame-film.first(i));
        String[] ids=shot.ids();
        Hob.State[] states=new Hob.State[ids.length];
        HobView view=panel(ids.length==2);
        view.environment(shot.room());view.look(shot.look());view.lens(p.lens());
        var result=new BufferedImage(width,height,BufferedImage.TYPE_INT_RGB);
        var g=result.createGraphics();
        try{
            StringBuilder report=new StringBuilder();
            for(int side=0;side<ids.length;side++){
                interruption();
                var state=film.sources.get(ids[side]).frame(p.second());
                states[side]=state;
                var im=view.render(state,p.camera(),shot.field());
                need(view.inRoom()==(shot.room()==Environment.Kitchen),"Shot environment mismatch. Export stopped.");
                g.drawImage(im,side*width/2,0,null);
                if(side!=0)report.append("  /  ");
                report.append(ids[side]).append(" · ").append(view.reconstruction());
            }
            presentation=report.toString();
            if(ids.length==2 && shot.overlay()!=Overlay.Clean){
                g.setColor(new Color(10,16,18));g.fillRect(width/2-1,0,2,height);
            }
            labels(g,shot,p,states);
        }finally{g.dispose();}
        return result;
    }
    static void still(BufferedImage im,Path file)throws IOException{
        Path tmp=Files.createTempFile(file.toAbsolutePath().getParent(),".plate-",".partial");
        try{
            try(var out=Files.newOutputStream(tmp)){
                if(!ImageIO.write(im,"png",out))throw new IOException("PNG encoding unavailable");
            }
            interruption();Files.move(tmp,file);
        }finally{Files.deleteIfExists(tmp);}
    }
    static void map(FilmProject film,PrintWriter out){
        out.println("frame,presentation_s,shot,source,local_frame,requested_s,record_s,environment,field,geometry,cutoff_um,section,yaw_deg,pitch_deg,distance_mm,target_x_mm,target_y_mm,target_z_mm,lens,overlay,camera_warning");
        for(int i=0;i<film.frames();i++){
            interruption();
            int n=film.shotAt(i),local=i-film.first(n);
            var s=film.shots.get(n);var p=s.at(local);var c=p.camera();
            out.println(i+","+(double)i/FPS+","+(n+1)+","+s.source()+","+local+","+p.requested()+","+p.second()+","+
                s.room()+","+s.field()+","+geometry(s.look())+","+s.look().cutoffUm()+","+s.section()+","+
                c.yaw()+","+c.pitch()+","+c.distance()+","+c.cx()+","+c.cy()+","+c.cz()+","+p.lens()+","+s.overlay()+","+
                (s.warning(local).isEmpty()?0:1));
        }
        if(out.checkError())throw new UncheckedIOException(new IOException("Cannot write frame map."));
    }
    private void checkSpace(Path dir,int count)throws IOException{
        long required=Math.multiplyExact((long)width*height*4,count);
        if(Files.getFileStore(dir).getUsableSpace()<required+(128L<<20))
            throw new IOException(fmt("Allow about %.2f GiB for %d full frames plus working space. Try a smaller frame or another drive.",required/(double)(1L<<30),count));
    }
    void sequence(FilmProject film,Path dir,IntConsumer done)throws IOException{
        String problem=film.obstruction();
        need(problem.isEmpty(),problem);
        need(!Files.exists(dir),"Use a fresh sequence folder.");
        checkSpace(dir.toAbsolutePath().getParent(),film.frames());
        Files.createDirectory(dir);
        for(int i=0;i<film.frames();i++){
            interruption();
            if(i%12==0)checkSpace(dir,min(12,film.frames()-i));
            still(render(film,i),dir.resolve(fmt("frame-%07d.png",i)));
            done.accept(i+1);
        }
        try(var out=new PrintWriter(Files.newBufferedWriter(dir.resolve("frames.csv"),StandardOpenOption.CREATE_NEW))){
            map(film,out);
        }
        Files.writeString(dir.resolve("Complete.txt"),film.frames()+" frames at 60 fps\n",StandardOpenOption.CREATE_NEW);
    }
    static void cli(String[] args)throws IOException{
        need(args.length==2||args.length==4||args.length==6,
             "project.film --map | project.film width frame new.png | project.film width 60 - [first endExclusive]");
        var film=FilmProject.open(Path.of(args[0]),System.err::println);
        if(args.length==2){
            need(args[1].equals("--map"),"Use --map for frame metadata.");
            var out=new PrintWriter(System.out,true,java.nio.charset.StandardCharsets.UTF_8);
            map(film,out);
            return;
        }
        int w=Integer.parseInt(args[1]);
        var renderer=new DirectorFrame(w);
        if(!args[3].equals("-")){
            need(args.length==4,"A still requires a single frame.");
            still(renderer.render(film,Integer.parseInt(args[2])),Path.of(args[3]));return;
        }
        need(args[2].equals("60"),"The project clock uses 60 frames per second.");
        int from=args.length==4?0:Integer.parseInt(args[4]);
        int to=args.length==4?film.frames():Integer.parseInt(args[5]);
        need(0<=from && from<to && to<=film.frames(),"Check frame range.");
        String warning=film.obstruction();
        need(warning.isEmpty(),warning);
        byte[] bgr=new byte[4*w*renderer.height];
        IntBuffer ints=ByteBuffer.wrap(bgr).order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
        try(var out=new FileOutputStream(FileDescriptor.out)){
            for(int i=from;i<to;i++){
                var im=renderer.render(film,i);
                ints.clear();ints.put(((DataBufferInt)im.getRaster().getDataBuffer()).getData());
                out.write(bgr);
            }
        }
    }
}
