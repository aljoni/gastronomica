package org.gastronomica.studio;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Offline engineering export of the actual DCW monitor A.
 * Inputs: FILE.dcw NEW.mp4 [--sim IN OUT | --show IN OUT] [--seconds LENGTH]
 *         [--width 1920] [--fps 60] [--tier 2] [--clean] [--png].
 * --seconds limits the selected range in presentation time. --png takes a
 * new directory as the second argument. A sibling timing TSV is retained.
 */
public final class RenderStudy {
    private static void check(boolean condition,String issue){
        if(!condition)throw new AssertionError(issue);
    }
    public static void main(String[] args)throws Exception{
        var src=Path.of(args[0]);var target=Path.of(args[1]);
        if(Files.exists(target,LinkOption.NOFOLLOW_LINKS))throw new FileAlreadyExistsException(target.toString());
        var project=DcwFile.open(src);var a=project.project().a();
        var clock=new ShowClock(a);
        double start=0,end=clock.length,limit=Double.POSITIVE_INFINITY;
        int width=1920,rate=60,tier=2;
        boolean clean=false,movie=true;
        for(int k=2;k<args.length;k++){
            switch(args[k]){
                case "--sim" -> {
                    double first=Double.parseDouble(args[++k]),last=Double.parseDouble(args[++k]);
                    if(!(0<=first&&first<=last&&last<=clock.duration))throw new IllegalArgumentException("Simulation range");
                    start=clock.show(first);end=last==clock.duration?clock.length:clock.show(last);
                }
                case "--show" -> {start=Double.parseDouble(args[++k]);end=Double.parseDouble(args[++k]);}
                case "--seconds" -> limit=Double.parseDouble(args[++k]);
                case "--width" -> width=Integer.parseInt(args[++k]);
                case "--fps" -> rate=Integer.parseInt(args[++k]);
                case "--tier" -> tier=Integer.parseInt(args[++k]);
                case "--clean" -> clean=true;
                case "--png" -> movie=false;
                default -> throw new IllegalArgumentException("Unknown flag "+args[k]);
            }
        }
        end=Math.min(end,start+limit);
        if(end>clock.length||!List.of(1280,1920,3840).contains(width)||tier<0||tier>3)
            throw new IllegalArgumentException("Choose a valid render range, tier and 16:9 size");
        int count=CineExport.frames(start,end,rate),height=width*9/16;
        var run=ScoreRun.compute(a,null);
        check(run.digest().equals(project.digestA()),"Original digest does not match");
        var ref=run.at(run.duration()).reference();
        var frames=new Director.Frames(clock,run,width,height,tier,clean);
        System.out.println(tier==0||!NativeView.READY?"Software perspective":NativeView.DEVICE);
        System.out.printf(Locale.ROOT,"%s / A %s%n%d×%d at %d fps · tier %d · %d frames · overlay policy %s%n",
                src.getFileName(),run.digest(),width,height,rate,tier,count,clean?"clean":"keyed");
        System.out.println("Presentation interval ["+start+", "+end+")");
        long launch=System.nanoTime();
        var counter=new AtomicInteger();var sent=new AtomicInteger();
        final int fps=rate;final double first=start,last=end;
        var audit=target.resolveSibling(target.getFileName()+".frames.tsv");
        try(var notes=Files.newBufferedWriter(audit,StandardOpenOption.CREATE_NEW)){
            notes.write("frame\tpresentation_s\tphysical_s\tstate_s\ttarget_x_mm\ttarget_y_mm\ttarget_z_mm\tyaw_deg\tpitch_deg\tdistance_mm\tvfov_deg\tplane_h_mm\tview\ttin_cut_z_mm\n");
            final boolean plain=clean;
            CineExport.write(target,width,height,rate,start,end,movie,p->{
                int i=counter.getAndIncrement();
                check(p==first+i/(double)fps && p<last,"Frame phase "+i);
                var image=frames.apply(p);
                double t=clock.physical(p);int tick=(int)t;
                check(frames.last.seconds()==tick,"Wrong kitchen at frame "+i);
                var shot=clock.camera(p);
                String view="Natural";
                for(var v:clock.views)if(v.at()<=p)view=v.cue().args().getFirst();
                double z=plain?Double.NaN:VisualTrack.tinCutZ(clock,p);
                String cut=Double.isFinite(z)&&frames.last.slab()!=null?Double.toString(z):"";
                try {
                    notes.write(i+"\t"+p+"\t"+t+"\t"+tick+"\t"+shot.x()+"\t"+shot.y()+"\t"+shot.z()+"\t"+shot.yaw()+
                            "\t"+shot.pitch()+"\t"+shot.distance()+"\t"+shot.fov()+"\t"+shot.planeHeight()+"\t"+view+"\t"+cut+"\n");
                }catch(IOException ex){throw new UncheckedIOException(ex);}
                return image;
            },i->{
                check(sent.incrementAndGet()==i,"Encoder order");
                if(i%fps==0||i==count)System.out.printf(Locale.ROOT,"frame %d / %d · %.2f wall s%n",i,count,(System.nanoTime()-launch)*1.e-9);
            },()->false);
        }
        check(counter.get()==count&&sent.get()==count,"Frame count mismatch");
        ref.check(run.at(run.duration()));
        System.out.println("PASS sampled presentation clock, solved ticks, frame count and end-state identity");
    }
}
