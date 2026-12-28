package org.gastronomica.studio;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Arrays;
import static java.awt.event.MouseEvent.*;

/** Rendering benchmarks exclude simulation and PNG encoding. */
public final class NaturalCheck {
    private final Path out;
    private int station=-1;
    private final Room room=new Room(i->station=i);
    private final Session s=new Session();
    private final BufferedImage frame=new BufferedImage(1050,550,BufferedImage.TYPE_INT_ARGB);
    private void check(boolean ok,String tag){if(!ok)throw new AssertionError(tag);}
    private void update(){
        var readings=new org.gastronomica.Observation[5];
        for(int i=0;i<5;i++)readings[i]=s.at(i);
        room.update(readings,s.slab(),station,new int[]{20,20,20,125,150,180},new boolean[5]);
    }
    NaturalCheck(Path dest){out=dest;room.setSize(1050,550);}
    private void render(String name)throws Exception{
        var g=frame.createGraphics();room.paint(g);g.dispose();
        check(room.warning().isEmpty(),room.warning());
        if(name!=null)ImageIO.write(frame,"PNG",out.resolve(name+".png").toFile());
    }
    private void event(int e,int x,int y){
        room.dispatchEvent(new MouseEvent(room,e,System.currentTimeMillis(),0,x,y,1,false,BUTTON1));
    }
    private void directPicks()throws Exception{
        for(int i=0;i<6;i++){
            int x0=9999,x1=0,y0=9999,y1=0;
            for(int y=0;y<550;y+=2)for(int x=0;x<1050;x+=2)if(room.pixelOwner(x,y)==i){
                x0=Math.min(x0,x);x1=Math.max(x1,x);y0=Math.min(y0,y);y1=Math.max(y1,y);
            }
            check(x0<x1&&y0<y1,"missing station "+i);
            int x=-1,y=-1;
            double best=Double.MAX_VALUE;
            for(int b=y0;b<=y1;b++)for(int a=x0;a<=x1;a++){
                double d=Math.hypot(2*a-x0-x1,2*b-y0-y1);
                if(d<best&&room.pixelOwner(a,b)==i){x=a;y=b;best=d;}
            }
            station=-1;event(MOUSE_PRESSED,x,y);event(MOUSE_RELEASED,x,y);event(MOUSE_CLICKED,x,y);
            check(station==i,"direct mesh pick "+i);
        }
    }
    private void test()throws Exception{
        Files.createDirectory(out);
        System.out.println("Backend "+NativeView.DEVICE);
        check(NativeView.READY,"Native test requires Metal");
        render("Empty");directPicks();
        s.add(0,"water",95,20);s.add(1,"flour",180,20);s.add(2,"egg",240,20);
        s.add(3,"water",180,20);s.heat(3,125);s.add(4,"water",110,20);s.heat(4,150);
        s.addTin(10,15,15,20,24,8);s.tinHeat(180);s.advance(180);
        update();s.save(out.resolve("start.gstudio"));
        for(int k:new int[]{2,3,1,0}){
            room.quality(k);render("Room"+k);directPicks();
            if(k==2){
                for(int i=0;i<6;i++){
                    station=i;update();room.approach();render("Near"+i);room.resetCamera();
                }
                room.markers(true);render("Annotated");room.markers(false);
            }
            room.resetCamera();render("Reset"+k);
            check(Files.mismatch(out.resolve("Room"+k+".png"),out.resolve("Reset"+k+".png"))==-1,"Camera reset "+k);
            room.overhead();render(null);directPicks();
            room.resetCamera();render(null);
            long[] times=new long[31];event(MOUSE_PRESSED,510,290);
            for(int j=0;j<times.length;j++){
                event(MOUSE_DRAGGED,505+j,280+j/2);
                long t=System.nanoTime();render(null);times[j]=System.nanoTime()-t;
            }
            event(MOUSE_RELEASED,535,295);Arrays.sort(times);
            System.out.printf(java.util.Locale.ROOT,"Tier %d camera 1050x550 median %.2f ms p95 %.2f ms%n",k,times[15]*1e-6,times[29]*1e-6);
        }
        s.save(out.resolve("after.gstudio"));
        check(Files.mismatch(out.resolve("start.gstudio"),out.resolve("after.gstudio"))==-1,"camera or graphics mutated experiment");
        var control=Session.load(out.resolve("start.gstudio"));
        room.quality(2);render(null);
        long[] cost=new long[31];
        for(int j=0;j<cost.length;j++){
            s.advance(1);update();long t=System.nanoTime();render(null);cost[j]=System.nanoTime()-t;
        }
        Arrays.sort(cost);
        System.out.printf(java.util.Locale.ROOT,"Changing readings 1050x550 median %.2f ms p95 %.2f ms%n",cost[15]*1e-6,cost[29]*1e-6);
        control.advance(31);control.save(out.resolve("no-draw.gstudio"));s.save(out.resolve("live.gstudio"));
        check(Files.mismatch(out.resolve("no-draw.gstudio"),out.resolve("live.gstudio"))==-1,"playing changed result");
        System.out.println("PASS empty and active mesh picks, plan, close approaches, four quality levels, exact resets, equal state at rest and in motion");
    }
    public static void main(String[] args)throws Exception{
        SwingUtilities.invokeAndWait(()->{
            try{new NaturalCheck(Path.of(args[0])).test();}catch(Exception e){throw new RuntimeException(e);}
        });
    }
}
