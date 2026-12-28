package org.gastronomica.studio;

import java.awt.image.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

public final class SciencePanelCheck {
    private static void check(boolean ok,String reason){
        if(!ok)throw new AssertionError(reason);
    }
    private static int[] pixels(BufferedImage image){
        return ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
    }
    private static Score.Cue view(String source,String mode){
        return new Score.Cue(1,0,"view",List.of(mode,"0","0","0","1","3",source,
                "Test   /   "+source,"-28","0","true"),true,false);
    }
    private static BufferedImage draw(Session s,String src,String mode,int height,double fraction){
        int w=(int)(.84*height);
        var image=new BufferedImage(w,height,BufferedImage.TYPE_INT_ARGB);
        var g=image.createGraphics();
        SciencePanel.draw(g,w,height,s,view(src,mode),fraction);
        g.dispose();
        for(int argb:pixels(image))check((argb>>>24)==255,"Opacity");
        return image;
    }
    private static void write(BufferedImage image,Path out,String name)throws Exception{
        ImageIO.write(image,"png",out.resolve(name+".png").toFile());
    }
    public static void main(String[] args)throws Exception{
        var out=Files.createDirectory(Path.of(args[0]));
        var flow=Session.replay(Path.of("studio/examples/Cream.tsv"));
        flow=new ReplayTimeline(flow).at(52);
        var tin=new Session();
        tin.addTin(10,15,15,20);tin.tinHeat(180);tin.advance(600);
        var sheet=new Session();
        sheet.add(3,"egg",100,20);sheet.heat(3,130);sheet.projectPan();
        sheet.advance(50);sheet.stroke(-80,0,76,6);
        var bulk=new Session();bulk.add(3,"egg",100,20);bulk.heat(3,130);bulk.advance(60);
        var atlas=new BufferedImage(8*252,4*300,BufferedImage.TYPE_INT_RGB);
        int row=0;var g=atlas.createGraphics();
        for(var src:List.of("Flow","Tin","Sheet","Bulk pan")){
            var s=List.of(flow,tin,sheet,bulk).get(row);
            var ref=s.reference();
            int col=0;
            for(var mode:List.of("Temperature","Moisture","Composition","Setting","Energy","Evaporation","Flow","Cutaway")){
                var one=draw(s,src,mode,300,.66);
                var two=draw(s,src,mode,300,.66);
                check(Arrays.equals(pixels(one),pixels(two)),"Different repeated "+src+" "+mode);
                ref.check(s);
                g.drawImage(one,252*col++,300*row,null);
            }
            row++;
        }
        g.dispose();write(atlas,out,"Atlas");
        for(int h:new int[]{300,983,1965}){
            write(draw(flow,"Flow","Temperature",h,.35),out,"Flow-"+h);
            write(draw(tin,"Tin","Cutaway",h,.75),out,"Tin-"+h);
        }
        for(int i=0;i<=100;i++){
            double p=i*.01,z=64*p-32,w=SciencePanel.chord(p,32);
            check(abs(z*z+w*w/4-1024)<1e-9,"circular chord");
        }
        check(SciencePanel.chord(0,32)==0&&SciencePanel.chord(1,32)==0&&SciencePanel.chord(.5,32)==64,"extremes");
        check(!Arrays.equals(pixels(draw(tin,"Tin","Cutaway",300,.1)),pixels(draw(tin,"Tin","Cutaway",300,.5))),"stationary cut");
        check(!Arrays.equals(pixels(draw(flow,"Flow","Cutaway",300,.2)),pixels(draw(flow,"Flow","Cutaway",300,.8))),"stationary reveal");
        check(Arrays.equals(pixels(draw(flow,"Flow","Moisture",300,.2)),pixels(draw(flow,"Flow","Moisture",300,.8))),"misapplied motion");
        write(draw(new Session(),"Flow","Temperature",300,.5),out,"Unavailable");
        System.out.println("PASS 32 repeated opaque source/mode pairs, unchanged state, 101 analytical chords, distinct cuts, 300/983/1965 px height");
    }
}
