package org.gastronomica.studio;

import org.gastronomica.CellularSlab;
import java.awt.image.BufferedImage;
import java.nio.FloatBuffer;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/** Actual offscreen tin and material vertices, cap colours, projected samples and reversible display state. */
public final class SectionCheck {
    private static void check(boolean ok,String why){
        if(!ok)throw new AssertionError(why);
    }
    private static int rgb(FloatBuffer b,int k){
        int color=0;
        for(int c=0;c<3;c++)color=(color<<8)|round(b.get(k+6+c)*255);
        return color;
    }
    private static void geometry(CellularSlab.Reading tin){
        double r=Session.TIN_RADIUS_MM;
        var stream=FloatBuffer.allocate(500000);
        for(int n:new int[]{48,64,96,160}){
            var m=new LabMesh(n,stream);
            double maxWidth=0,maxArea=0,maxY=0;
            for(int step=0;step<=100;step++){
                double fraction=step/100.,z=(2*fraction-1)*r;
                stream.clear();
                NaturalRoom.sectionTin(m,tin,z);
                int cap=0;
                double area=0;
                for(int k=0;k<stream.position();k+=12){
                    for(int i=0;i<12;i++)check(Float.isFinite(stream.get(k+i)),"Non-finite mesh");
                    double vx=stream.get(k),vy=stream.get(k+1),vz=stream.get(k+2);
                    check(vz<=z+2e-6,"Unclipped visible side");
                    int style=(int)stream.get(k+9);
                    if(style==LabMesh.FLAT){
                        var layer=tin.layers().get(cap/6);
                        maxWidth=max(maxWidth,abs(2*abs(vx)-SciencePanel.chord(fraction,r)));
                        maxY=max(maxY,min(abs(vy-1000*layer.lowM()),abs(vy-1000*layer.highM())));
                        check(abs(vz-z)<2e-6,"Layer section in wrong plane");
                        check(rgb(stream,k)==SciencePanel.temperatureRgb(layer.c()),"Layer palette mismatch");
                        cap++;
                    }
                    if(k%36==0&&style==LabMesh.SOLID&&stream.get(k+4)==1){
                        double bx=stream.get(k+12)-vx,bz=stream.get(k+14)-vz;
                        double cx=stream.get(k+24)-vx,cz=stream.get(k+26)-vz;
                        area+=.5*abs(bx*cz-bz*cx);
                    }
                }
                check(cap==((step==0||step==100)?0:6*tin.layers().size()),"Incorrect cap count");
                double exact=r*r*acos(-z/r)+z*sqrt(max(0,r*r-z*z));
                maxArea=max(maxArea,abs(area-exact)/(PI*r*r));
            }
            check(maxWidth<5.e-6&&maxY<1.e-6&&maxArea<.003,"Geometry tolerance");
            System.out.printf(Locale.ROOT,"PASS %d segments, 101 sections. Peak width %.4g mm, y %.4g mm, area %.5f%% of full footprint%n",n,maxWidth,maxY,maxArea*100);
        }
    }
    private static int[] pixels(BufferedImage img){
        return img.getRGB(0,0,img.getWidth(),img.getHeight(),null,0,img.getWidth());
    }
    public static void main(String[] args)throws Exception{
        var out=Files.createDirectory(Path.of(args[0]));
        var f=DcwFile.open(Path.of(args[1]));
        var score=f.project().a();
        var run=ScoreRun.compute(score,null);
        check(run.digest().equals(f.digestA()),"Example digest");
        var state=run.at(100);
        var ref=state.reference();
        var clock=new ShowClock(score);
        var tin=state.slab();
        geometry(tin);
        double p=clock.show(100)+.12+2.7*.5;
        check(abs(VisualTrack.tinCutZ(clock,p))<1.e-9,"Wrong section at mid-travel");
        check(Double.isNaN(VisualTrack.tinCutZ(clock,5)),"Early cut");
        check(Double.isNaN(VisualTrack.tinCutZ(clock,8.3)),"Lingering cut after dip");
        for(int tier:NativeView.READY?new int[]{0,1,2,3}:new int[]{0}){
            var view=new CineView();
            var pose=clock.camera(p);
            int[] intact=pixels(view.render(state,null,pose,960,540,tier,0,0));
            int[] mid=pixels(view.render(state,null,pose,960,540,tier,0,0,0));
            int count=0;
            for(int pixel:mid)if((pixel&0xffffff)==SciencePanel.temperatureRgb(tin.layers().get(6).c()))count++;
            check(count>150,"Section occluded or tinted, tier "+tier+", matches "+count);
            check(!Arrays.equals(mid,pixels(view.render(state,null,pose,960,540,tier,0,0,24))),"Stationary mesh on a moving cut");
            check(Arrays.equals(mid,pixels(view.render(state,null,pose,960,540,tier,0,0,0))),"Repeat section drift");
            check(Arrays.equals(intact,pixels(view.render(state,null,pose,960,540,tier,0,0))),"Section leaked into natural geometry");
            var clean=new Director.Frames(clock,run,960,540,tier,true);
            check(Arrays.equals(intact,pixels(clean.apply(p))),"Clean export exposes section");
            var frames=new Director.Frames(clock,run,960,540,tier,false);
            var image=frames.apply(p);
            int[] first=pixels(image);
            ImageIO.write(image,"png",out.resolve("Chord-"+tier+".png").toFile());
            frames.apply(p+1);frames.apply(9);
            check(Arrays.equals(first,pixels(frames.apply(p))),"Seek drift");
            ref.check(frames.last);ref.check(state);
            System.out.println("PASS tier "+tier+", exact flat palette pixels "+count+", clean, sweep, restore, reverse seek, unchanged state");
        }
    }
}
