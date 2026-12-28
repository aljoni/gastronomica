package org.gastronomica.studio;
import java.awt.image.BufferedImage;
import java.awt.event.*;
import java.awt.Point;
import org.gastronomica.Observation;
import javax.imageio.ImageIO;
import java.io.File;
import java.util.Arrays;
public class RoomTest {
    static int pick,detail;
    static Room v=new Room(i->pick=i);
    static BufferedImage out(String name) throws Exception{
        var image=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();v.paint(g);g.dispose();
        if(name!=null)ImageIO.write(image,"png",new File(name+".png"));
        return image;
    }
    static void drag(int dx,int dy){
        v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,1000,0,0,0,1,false,MouseEvent.BUTTON1));
        v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_DRAGGED,1010,0,dx,dy,1,false,MouseEvent.BUTTON1));

    }
    static void test(){
        for(int i=0;i<6;i++){
            pick=detail=-1;
            Point p=v.stationPoint(i);
            for(int click=1;click<=2;click++){
                v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,1000,0,p.x,p.y,click,false,MouseEvent.BUTTON1));
                v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,1000,0,p.x,p.y,click,false,MouseEvent.BUTTON1));
                v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_CLICKED,1000,0,p.x,p.y,click,false,MouseEvent.BUTTON1));
            }
            if(pick!=i||detail!=i)throw new AssertionError(i+" at "+p+" got "+pick+" detail "+detail);
        }
    }
    static Observation[] readings(Session s){
        Observation[] a=new Observation[5];for(int j=0;j<5;j++)a[j]=s.at(j);return a;
    }
    public static void main(String[] args)throws Exception{
        ImageIO.setUseCache(false);
        var s=new Session();
        v.quality(0);v.markers(true);v.setInspect(i->detail=i);
        v.setSize(825,550);test();out("empty");
        int[][] unloaded={{205,309},{386,333},{568,362},{256,179},{437,199},{620,232}};
        for(int j=0;j<unloaded.length;j++){
            int[] xy=unloaded[j];pick=detail=-1;
            for(int i=1;i<=2;i++)v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_CLICKED,1000,0,xy[0],xy[1],i,false,MouseEvent.BUTTON1));
            if(pick!=j||detail!=j)throw new AssertionError("Cookware "+j+" got "+pick+" detail "+detail);
        }
        System.out.println("Six empty cookware selections and inspections passed.");
        s.add(0,"water",100,17);s.add(1,"flour",300,20);s.add(2,"egg",275,20);s.add(3,"egg_white",170,12);s.add(4,"potato",230,20);
        s.addTin(12,16,12,20);s.tinHeat(180);s.heat(3,155);s.heat(4,179);s.stir(2,true);s.advance(240);
        int[] tg={20,20,20,155,179,180};boolean[] st={false,false,true,false,false};
        v.update(readings(s),s.slab(),3,tg,st);
        var account=s.account();var slab=s.slab();
        out("main");test();
        int[][] centres={{205,309},{386,333},{568,362},{256,179},{437,199},{620,232}};
        for(int j=0;j<centres.length;j++){
            int[] xy=centres[j];pick=detail=-1;
            for(int i=1;i<=2;i++){
                v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_CLICKED,1000,0,xy[0],xy[1],i,false,MouseEvent.BUTTON1));
            }
            if(pick!=j||detail!=j)throw new AssertionError("Direct picker "+j+" got "+pick+" detail "+detail);
        }
        System.out.println("Six direct object selections and inspections passed.");

        v.setSize(500,400);out("small");test();v.overhead();out("plan");test();drag(-183,-118);out("angle");test();
        v.resetCamera();v.setSize(825,550);out("reset");test();
        if(!account.equals(s.account())||!slab.equals(s.slab()))throw new AssertionError("modified");
        var dst=new BufferedImage(825,550,BufferedImage.TYPE_INT_RGB);var g=dst.createGraphics();
        long[] times=new long[36];
        for(int j=0;j<3;j++){
            if(j==1){v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,1020,0,0,0,1,false,MouseEvent.BUTTON1));out(null);}
            for(int i=0;i<times.length;i++){
                if(j==1)s.advance(1);
                long t=System.nanoTime();
                if(j==0)drag(i>17?9:-9,i>17?-4:4);
                if(j==1)v.update(readings(s),s.slab(),3,tg,st);
                v.paint(g);
                times[i]=System.nanoTime()-t;
                test();
            }
            Arrays.sort(times);
            System.out.printf("%s median %.2f ms p95 %.2f ms%n",new String[]{"drag","evolving","idle"}[j],times[18]*1e-6,times[34]*1e-6);
        }
        g.dispose();
        v.dispatchEvent(new MouseWheelEvent(v,MouseEvent.MOUSE_WHEEL,1001,0,430,288,0,false,MouseWheelEvent.WHEEL_UNIT_SCROLL,1,-7));
        out("zoomed");
    }
}
