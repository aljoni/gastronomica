package org.gastronomica.studio;

import java.awt.image.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/** Small headless checks on the same software path used by previews and renders. */
public final class SoftwareCameraCheck {
    private static void check(boolean ok,String why){
        if(!ok)throw new AssertionError(why);
    }
    private static int[] pixels(BufferedImage frame){
        return ((DataBufferInt)frame.getRaster().getDataBuffer()).getData().clone();
    }
    private static int[] save(BufferedImage image,Path dir,String name)throws Exception{
        int[] p=pixels(image);
        for(int v:p)check((v>>>24)==255,"non-opaque frame");
        check(Arrays.stream(p).distinct().limit(64).count()==64,"no scene");
        ImageIO.write(image,"png",dir.resolve(name+".png").toFile());
        return p;
    }
    private static void dolly(){
        var room=new NaturalRoom();
        var cam=new SoftwareCamera();
        var a=new Shot(NaturalRoom.X[3],NaturalRoom.Y[3],NaturalRoom.Z[3],0,48,600,33,false,false,false);
        double minNear=Double.MAX_VALUE,maxNear=0,worst=0;
        for(int i=0;i<=6;i++){
            var shot=Shot.blend(a,a.dolly(300),i/6.,"Dolly");
            cam.camera(room,shot,480,270,new org.gastronomica.Observation[5],null,new int[6]);
            double span=cam.screen(3,0,50,0)-cam.screen(3,0,-50,0);
            worst=max(worst,abs(span-270*100/a.planeHeight()));
            double near=cam.screen(3,0,50,120)-cam.screen(3,0,-50,120);
            maxNear=max(maxNear,near);minNear=min(minNear,near);
        }
        check(worst<1e-8&&maxNear-minNear>5,"dolly perspective");
        System.out.printf(Locale.ROOT,"PASS 7 poses, target ruler error %.3g px, foreground %.2f to %.2f px%n",worst,minNear,maxNear);
        for(double z:new double[]{-99_000.,99_000.}){
            var pose=new Shot(0,0,z,0,0,500,60,false,false,false);
            var im=cam.camera(room,pose,320,180,new org.gastronomica.Observation[5],null,new int[6]);
            check(Arrays.stream(pixels(im)).distinct().count()==1,"behind camera or beyond far plane");
        }
        System.out.println("PASS out-of-frustum rooms");
    }
    /** Run this nested entry point with either the original or current LabMesh on the class path. */
    static final class Orthographic {
        public static void main(String[] args)throws Exception{
            var mesh=new LabMesh();
            var digest=java.security.MessageDigest.getInstance("SHA-256");
            var buf=java.nio.ByteBuffer.allocate(480*270*4);
            for(double yaw:new double[]{-.7,0,1.1}){
                var image=mesh.begin(480,270,yaw,.86,.74,0,34);
                mesh.identify();
                mesh.object(0,0,0,0);
                mesh.box(0,-7,0,270,14,210,4,.45,0xa78154,LabMesh.WOOD);
                mesh.lathe(0x9eadad,LabMesh.METAL,false,0,0,84,0,105,28,106,28,116,31,86,-4,0,-4);
                mesh.disc(81,7,0xecbe53,LabMesh.SOLID,false,.75);
                mesh.column(13,5,29,.13,7,22,0xece7d3,LabMesh.MATTE,true);
                buf.asIntBuffer().put(pixels(image));digest.update(buf.array());
            }
            System.out.println(java.util.HexFormat.of().formatHex(digest.digest()));
        }
    }
    public static void main(String[] args)throws Exception{
        var out=Files.createDirectory(Path.of(args[0]));
        System.out.println("Metal available "+NativeView.READY+" · FFmpeg executable "+CineExport.available());
        dolly();
        var demo=DcwExamples.cream(Session.replay(Path.of(args[1]))).b();
        var run=ScoreRun.compute(demo,null);
        var clock=new ShowClock(demo);
        var one=run.at(50);var two=run.at(51);
        var left=one.reference();var right=two.reference();
        var a=new CineView();var b=new CineView();var pan=Shot.preset(3);
        save(a.render(one,null,Shot.preset(-1),960,540,0,0,0),out,"Wide");
        var first=save(a.render(one,null,pan,640,360,0,0,0),out,"Before");
        var second=save(b.render(two,null,pan,640,360,0,0,0),out,"After");
        check(!Arrays.equals(first,second),"unchanged after addition");
        check(Arrays.equals(first,pixels(a.render(one,null,pan,640,360,0,0,0))),"observer crossing");
        check(Arrays.equals(second,pixels(a.render(two,null,pan,640,360,0,0,0))),"cached stale reading");
        if(!NativeView.READY)check(Arrays.equals(first,pixels(a.render(one,null,pan,640,360,2,0,0))),"fallback");
        var camera=new Shot(pan.x(),pan.y(),pan.z(),pan.yaw(),pan.pitch(),pan.distance(),pan.fov(),true,true,true);
        save(a.render(two,run.stroke(51.3),camera,960,540,0,-28,0),out,"Probe");
        var frames=new Director.Frames(clock,run,960,540,0,false);
        double t=clock.show(51)+.6;
        var field=save(frames.apply(t),out,"Field");
        var plain=new Director.Frames(clock,run,960,540,0,true);
        check(!Arrays.equals(field,pixels(plain.apply(t))),"missing field");
        check(Arrays.equals(field,pixels(frames.apply(t))),"overlay drift");
        var tin=new Session();
        tin.addTin(10,15,15,20);tin.tinHeat(160);tin.advance(100);
        var original=tin.reference();var shot=Shot.preset(5);
        var complete=pixels(b.render(tin,null,shot,640,360,0,0,0));
        var section=save(b.render(tin,null,shot,640,360,0,0,0,0),out,"Section");
        check(!Arrays.equals(complete,section),"no cut");
        check(!Arrays.equals(section,pixels(b.render(tin,null,shot,640,360,0,0,0,8))),"cut ignored");
        check(Arrays.equals(complete,pixels(b.render(tin,null,shot,640,360,0,0,0))),"cut retained");
        original.check(tin);
        System.out.println("PASS isolated CPU views, updated state, field overlays and variable section");
        CineExport.write(out.resolve("Samples"),960,540,60,t,t+.03,false,frames,i->{},()->false);
        var file=out.resolve("Samples/frame-00000000.png");
        check(Arrays.equals(field,ImageIO.read(file.toFile()).getRGB(0,0,960,540,null,0,960)),"frame change");
        check(Files.isRegularFile(file.resolveSibling("frame-00000001.png")),"second frame");
        for(boolean fixed:new boolean[]{true,false}){
            int n=12;
            long start=System.nanoTime();
            for(int i=0;i<n;i++){
                var q=fixed?pan:Shot.blend(pan,pan.dolly(460),i/(double)n,"Dolly");
                a.render(i%2==0?one:two,null,q,640,360,0,0,0);
            }
            System.out.printf(Locale.ROOT,"CPU 640 × 360, %d %s frames, %.2f ms/frame%n",n,fixed?"fixed":"moving",(System.nanoTime()-start)/1e6/n);
        }
        left.check(one);right.check(two);
        System.out.println("PASS PNG samples, unchanged physical state");
    }
}
