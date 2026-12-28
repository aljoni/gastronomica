package org.gastronomica.studio;

import java.awt.image.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/** Offline and isolated. Args are a new output directory and the supplied Cream.tsv file. */
public final class CineCheck {
    static void check(boolean ok,String why){
        if(!ok)throw new AssertionError(why);
    }
    static int[] pixels(BufferedImage image){
        return ((DataBufferInt)image.getRaster().getDataBuffer()).getData().clone();
    }
    static void projection(){
        Shot a=Shot.preset(3),b=a.dolly(300.);
        check(a.distance()!=b.distance() && a.fov()!=b.fov(),"dolly requires translation and angle");
        check(Shot.blend(a,b,.999,"Cut")==a&&Shot.blend(a,b,1,"Cut")==b,"cut order");
        check(Shot.blend(a,b,.3,"Linear").distance()==496,"linear distance");
        check(Shot.blend(a,b,.3,"Smooth").distance()>496,"ease");
        double span=a.planeHeight();
        double residual=0;
        for(int i=0;i<=300;i++){
            var q=Shot.blend(a,b,i/300.,"Dolly");
            residual=max(residual,abs(q.planeHeight()-span));
            check(q.distance()>=300 && q.distance()<=580,"distance");
        }
        check(residual<1e-10,"dolly zoom magnification drift");
        System.out.println("PASS cut, linear, smooth and Dolly zoom over 301 poses. Peak plane height difference "+residual+" mm");
    }
    // Compare two world-space rulers via the same float uniforms as the GPU.
    // One lies in the target plane. One lies closer to the lens.
    static void perspective(){
        var metal=new NativeView();
        var a=new Shot(NaturalRoom.X[3],NaturalRoom.Y[3],NaturalRoom.Z[3],0,48,600,33,false,false,false);
        var b=a.dolly(300);
        double maxError=0,minFront=Double.POSITIVE_INFINITY,maxFront=0;
        for(int i=0;i<=12;i++){
            var pose=Shot.blend(a,b,i/12.,"Dolly");
            metal.camera(960,540,pose.x(),pose.y(),pose.z(),toRadians(pose.yaw()),toRadians(pose.pitch()),
                    pose.distance(),toRadians(pose.fov()),1,new org.gastronomica.Observation[5],null,
                    new int[]{20,20,20,20,20,20},i==0);
            double target=metal.screen(3,0,50,0)-metal.screen(3,0,-50,0);
            double closer=metal.screen(3,0,50,120)-metal.screen(3,0,-50,120);
            maxError=max(maxError,abs(target-540*100/a.planeHeight()));
            minFront=min(minFront,closer);maxFront=max(maxFront,closer);
        }
        check(maxError<.001 && maxFront-minFront>10,"No changing perspective or inconsistent target");
        System.out.printf(Locale.ROOT,"PASS Metal projection. Max 100 mm ruler error %.7f px, foreground width %.3f–%.3f px%n",
                maxError,minFront,maxFront);
    }
    static void exportBounds(Path dest)throws Exception{
        check(CineExport.frames(50.2,50.3,60)==6,"float boundary");
        check(CineExport.frames(50.2,50.301,60)==7,"partial frame");
        check(CineExport.frames(0,180,60)==10800,"3 min");
        check(CineExport.frames(10000,10000.01,1)==1,"short");
        var movie=dest.resolve("reserved.mp4");
        Files.writeString(movie,"untouched");
        var placeholder=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);
        try{
            CineExport.write(movie,64,64,24,0,1,true,t->placeholder,i->{},()->false);
            throw new AssertionError("overwrite");
        }catch(FileAlreadyExistsException ok){check(Files.readString(movie).equals("untouched"),"existing file");}
        Files.delete(movie);
        for(boolean video:new boolean[]{false,true}){
            var bad=dest.resolve(video?"cancelled.mp4":"cancelled");
            var n=new AtomicInteger();
            try{
                CineExport.write(bad,64,64,24,0,1,video,t->placeholder,n::set,()->n.get()>=3);
                throw new AssertionError("cancel");
            }catch(CancellationException ok){check(n.get()==3&&!Files.exists(bad),"cancel published");}
            try{
                CineExport.write(bad,64,64,24,0,1,video,t->{
                    if(t>.24)throw new IllegalStateException("worker test");
                    return placeholder;
                },i->{},()->false);
                throw new AssertionError("exception");
            }catch(IllegalStateException ok){check("worker test".equals(ok.getMessage())&&!Files.exists(bad),"error published");}
        }
        try(var files=Files.list(dest)){check(files.findAny().isEmpty(),"debris");}
        System.out.println("PASS no clobber, frame counts, cancellation and worker failure for PNG and MP4");
    }
    static void shared(Session s,Session t)throws Exception{
        var a=new CineView();var b=new CineView();var shot=Shot.preset(3);
        Supplier<int[]> first=()->pixels(a.render(s,null,shot,640,360,2,0,0));
        Supplier<int[]> second=()->pixels(b.render(t,null,shot,640,360,2,0,0));
        var left=first.get();var right=second.get();check(!Arrays.equals(left,right),"different scenes");
        try(var ex=Executors.newFixedThreadPool(2)){
            Future<?> f=ex.submit(()->{
                for(int i=0;i<15;i++)check(Arrays.equals(left,first.get()),"first view contaminated");
            });
            Future<?> g=ex.submit(()->{
                for(int i=0;i<15;i++)check(Arrays.equals(right,second.get()),"second view contaminated");
            });
            f.get();g.get();
        }
        System.out.println("PASS independent simultaneous native renders, two different states, 30 exact pixel comparisons");
    }
    public static void main(String[] args)throws Exception{
        Path dest=Files.createDirectory(Path.of(args[0]));
        projection();exportBounds(dest);
        check(NativeView.READY,NativeView.DEVICE);
        System.out.println(NativeView.DEVICE);
        var film=new ReplayTimeline(Session.replay(Path.of(args[1])));
        Session s=film.at(50),t=film.at(51);
        var left=s.reference();var right=t.reference();
        perspective();shared(s,t);
        var view=new CineView();
        var a=Shot.preset(3);
        var b=a.dolly(280);
        var hud=new Shot(a.x(),a.y(),a.z(),a.yaw(),a.pitch(),a.distance(),a.fov(),true,true,true);
        var full=Shot.preset(-1);
        var stamp=film.stroke(51,.4);
        ImageIO.write(view.render(t,stamp,hud,1920,1080,3,-28,0),"png",dest.resolve("Probe.png").toFile());
        ImageIO.write(view.render(t,null,full,1280,720,2,0,0),"png",dest.resolve("Wide.png").toFile());
        var timings=new ArrayList<Double>();var done=new AtomicInteger();
        for(int run=0;run<2;run++){
            timings.clear();
            CineExport.write(dest.resolve("Frames-"+run),960,540,60,10.2,10.3,false,clock->{
                timings.add(clock);
                return view.render(t,null,Shot.blend(a,b,(clock-10.2)/.1,"Dolly"),960,540,2,0,0);
            },done::set,()->false);
            check(timings.size()==6&&done.get()==6,"PNG duration");
            for(int i=0;i<6;i++)check(timings.get(i)==10.2+i/60.,"presentation clock");
        }
        try(var files=Files.list(dest.resolve("Frames-0"))){
            for(var f:files.toList())check(Files.mismatch(f,dest.resolve("Frames-1").resolve(f.getFileName()))==-1,"determinism");
        }
        System.out.println("PASS two identical six-frame PNG runs on a stationary state with moving optics");
        timings.clear();
        CineExport.write(dest.resolve("Dolly-UHD.mp4"),3840,2160,60,0,.2,true,clock->{
            timings.add(clock);return view.render(t,null,Shot.blend(a,b,clock/.2,"Dolly"),3840,2160,3,0,0);
        },done::set,()->false);
        check(timings.size()==12&&done.get()==12,"4K frame count");
        timings.clear();
        CineExport.write(dest.resolve("Stroke-HD.mp4"),1920,1080,60,50.5,51.5,true,clock->{
            timings.add(clock);
            int tick=(int)clock;
            return view.render(tick==50?s:t,film.stroke(tick,clock-tick),hud,1920,1080,2,-28,0);
        },done::set,()->false);
        check(timings.size()==60&&done.get()==60,"HD frame count");
        for(int i=0;i<60;i++)check(timings.get(i)==50.5+i/60.,"frame PTS");
        left.check(s);right.check(t);
        System.out.println("PASS raw 3840x2160 and 1920x1080 input to H.264 at 60 Hz, half-open intervals and unchanged kitchen bytes");
    }
}
