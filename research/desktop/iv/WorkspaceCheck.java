package org.gastronomica.research.desktop;

import javax.swing.*;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.gastronomica.research.desktop.NetworkDesk.*;

/** Component interaction qualification against the packaged, checksum-checked inputs. */
public final class WorkspaceCheck {
    static void test(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    static void layout(Container c){c.doLayout();for(var v:c.getComponents())if(v instanceof Container child)layout(child);}
    static void paint(NetworkDesk desk,int w,int h,Path dest)throws Exception{
        desk.root.setSize(w,h);layout(desk.root);
        var img=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        var g=img.createGraphics();desk.root.printAll(g);g.dispose();
        if(dest!=null)try(var out=Files.newOutputStream(dest,StandardOpenOption.CREATE_NEW)){
            ImageIO.write(img,"png",out);
        }
    }
    static void click(NetworkDesk d,int x,int y){
        d.view.dispatchEvent(new MouseEvent(d.view,MouseEvent.MOUSE_PRESSED,0,0,x,y,1,false));
    }
    static void exercise(NetworkDesk d,Path out)throws Exception{
        paint(d,1240,808,out.resolve("opening.png"));
        double anchor=d.archive.grids[0].at(7,180,34);
        d.swap.doClick(0);test(d.selected(0)==1 && d.selected(1)==0,"switch");d.swap.doClick(0);
        d.reset.doClick(0);
        for(int k=0;k<SPEEDS.length;k++){
            d.reset.doClick(0);d.speed.setSelectedIndex(k);d.play.doClick(0);
            test(d.clockTimer.isRunning(),"play");
            d.tick(d.anchorNanos+1_000_000_000L);
            test(d.cursor.getValue()==SPEEDS[k],"elapsed time");
            if(d.rate==12){
                long now=d.anchorNanos;
                d.tick(now+4_999_999_999L);test(d.step()==0,"previous sample");
                d.tick(now+5_000_000_000L);test(d.step()==1,"minute boundary");
            }
            d.play.doClick(0);test(!d.clockTimer.isRunning(),"pause");
        }
        d.cursor.setValue(6059);d.back.doClick(0);test(d.step()==100,"back");
        d.next.doClick(0);test(d.cursor.getValue()==6060,"next");
        d.seek(END);d.play.doClick(0);test(d.cursor.getValue()==0,"start from end");
        d.tick(d.anchorNanos+12_000_000_000L);test(d.step()==180&&!d.clockTimer.isRunning(),"end");
        d.fields.setSelectedIndex(0);paint(d,1240,808,out.resolve("temperature.png"));
        d.west.doClick(0);test(d.field()==7,"west");
        d.a.setSelectedIndex(2);d.b.setSelectedIndex(3);d.metric.setSelectedIndex(7);
        paint(d,1040,708,out.resolve("west.png"));
        d.east.doClick(0);test(d.field()==8,"east");
        d.projection.doClick(0);d.grid.doClick(0);test(!d.volume&&!d.mesh,"flat");
        for(int k=0;k<3;k++){
            d.axis.setSelectedIndex(k);d.plane.setValue(d.plane.getMaximum());
            paint(d,1040,708,null);
            var pick=d.view.picks.get(0).face().getBounds();
            click(d,(int)pick.getCenterX(),(int)pick.getCenterY());
            int[] axes=d.axes();
            test(d.point[axes[0]]==0&&d.point[axes[1]]==0&&d.point[axes[2]]==N[axes[2]]-1,"pick");
            d.plane.setValue(1);
        }
        d.projection.doClick(0);d.grid.doClick(0);d.seek(7200);
        d.a.setSelectedIndex(0);d.b.setSelectedIndex(1);d.metric.setSelectedIndex(0);
        for(int j=0;j<FIELDS.size();j++){
            d.fields.setSelectedIndex(j);paint(d,1080,715,j==5?out.resolve("flux.png"):null);
        }
        for(int j=0;j<=TOTALS.size();j++){d.metric.setSelectedIndex(j);paint(d,1080,715,null);}
        var chart=d.view.chart;click(d,chart.x+chart.width-1,chart.y+4);test(d.step()==180,"plot seek");
        int saved=d.index();d.pan.doClick(0);test(d.tray&&d.step()==180,"synchronise");
        for(int j=0;j<FILM.size();j++){d.surface.setSelectedIndex(j);paint(d,1040,708,null);}
        var p=d.view.picks.get(58).face().getBounds();
        click(d,(int)p.getCenterX(),(int)p.getCenterY());test(d.index()==58,"pan cell");
        d.surface.setSelectedIndex(0);paint(d,1230,790,out.resolve("receiver.png"));
        d.pan.doClick(0);test(!d.tray && d.index()==saved && d.step()==180,"restore probe");
        test(anchor==d.archive.grids[0].at(7,180,34),"presentation independence");
        System.out.println("PASS · recorded play/pause/end, six speeds including 12x, minute boundary, previous/next and seek");
        System.out.println("PASS · A/B switch, XZ/YZ/XY cuts, voxels, origins, 10 fields, 11 total traces, 8 tray fields and aligned selection");
    }
    public static void main(String[] args)throws Exception{
        Path out=Files.createDirectory(Path.of(args[1]));
        UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        var run=new Archive(Path.of(args[0]));
        System.out.println("PASS · three file digests, 556032 voxel, 724 total and 17376 tray records");
        System.out.println("Maximum stock, well and class reconciliation difference "+run.discrepancy+" mg");
        var ref=new AtomicReference<NetworkDesk>();
        var peer=new AtomicReference<JWindow>();
        try{
            SwingUtilities.invokeAndWait(()->{
                try{
                    var d=new NetworkDesk(run);ref.set(d);
                    if(!GraphicsEnvironment.isHeadless()){
                        var w=new JWindow();peer.set(w);w.setFocusableWindowState(false);w.setContentPane(d.root);
                        w.setSize(1240,808);w.addNotify();test(w.isDisplayable()&&!w.isShowing()&&!w.isFocused(),"hidden peer");
                    }
                    exercise(d,out);
                    d.reset.doClick(0);d.speed.setSelectedIndex(5);d.play.doClick(0);
                }catch(Exception ex){throw new RuntimeException(ex);}
            });
            Thread.sleep(300);
            SwingUtilities.invokeAndWait(()->{
                var d=ref.get();test(d.cursor.getValue()>=60,"active Swing timer");
                d.cursor.setValue(35);test(d.step()==0&&!d.clockTimer.isRunning(),"manual seek pauses");
                System.out.println("PASS · live timer and scrub. Headless = "+GraphicsEnvironment.isHeadless());
            });
        }finally{
            SwingUtilities.invokeAndWait(()->{if(ref.get()!=null)ref.get().stop();if(peer.get()!=null)peer.get().dispose();});
        }
    }
}
