package org.gastronomica.studio;

import java.io.PrintWriter;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.concurrent.FutureTask;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import org.gastronomica.research.Strip;

/** Exercise the same controls and files on the real event thread. */
public class FlowCheck {
    static FlowDesk d;
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static void ui(Runnable r)throws Exception{SwingUtilities.invokeAndWait(r);}
    static void ready()throws Exception{
        for(int i=0;i<500;i++){
            var t=new FutureTask<Boolean>(()->d.task==null && d.data!=null);
            ui(t);if(t.get())return;
            Thread.sleep(50);
        }
        throw new AssertionError("Timed out");
    }
    static void picture(Path file){
        try{
            int w=d.getWidth(),h=d.getHeight();
            var im=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            var g=im.createGraphics();d.paint(g);g.dispose();ImageIO.write(im,"png",file.toFile());
        }catch(Exception e){throw new RuntimeException(e);}
    }
    public static void main(String[] args)throws Exception{
        var path=Files.createDirectory(Path.of(args[0]));
        try{
            ui(()->{FlowDesk.open();d=(FlowDesk)FlowDesk.window.getContentPane();});
            ready();
            for(int i=0;i<=6;i++){
                var r=FlowDesk.solve(new FlowDesk.Input(24,i,119,49));
                check(r.b().getLast().degrees()==-i/10.0);
            }
            var baseline=d.data;
            try(var w=new PrintWriter(path.resolve("turn.csv").toFile())){Strip.csv(w,baseline.b());}
            var f=path.resolve("Turn.strip");
            Files.writeString(f,FlowDesk.encode(baseline.p()));
            check(FlowDesk.solve(FlowDesk.read(f)).equals(baseline));
            var damaged=path.resolve("interrupted.strip");
            Files.writeString(damaged,Files.readString(f).substring(0,30));
            try{FlowDesk.read(damaged);throw new AssertionError();}catch(java.io.IOException ok){}
            ui(()->{
                check(d.isShowing());picture(path.resolve("Flow.png"));d.cursor.setValue(120);check(!d.here.isEnabled());d.cursor.setValue(0);check(!d.here.isEnabled());d.play.doClick();
            });
            Thread.sleep(700);
            ui(()->{
                d.play.doClick();check(d.cursor.getValue()>1);d.cursor.setValue(54);
                d.field.setSelectedIndex(1);d.cell.setValue(20);
                d.cursor.setValue(69);d.here.doClick(0);d.cursor.setValue(54);check(!d.save.isEnabled());d.run.doClick();
            });
            ready();
            ui(()->{
                check(d.data.a().equals(baseline.a()));
                check(d.data.b().subList(0,69).equals(baseline.a().subList(0,69)));
                check(!d.data.b().get(100).equals(baseline.b().get(100)));
                FlowDesk.window.setSize(900,630);
            });
            Thread.sleep(250);
            ui(()->{
                picture(path.resolve("Label.png"));var good=d.data;
                d.grid.setSelectedIndex(3);d.run.doClick(0);d.run.doClick(0);
                check(d.task==null && d.data==good);check(!d.save.isEnabled());
            });
            System.out.println("PASS application controls, playback, alternate histories, grid cancellation, file recovery and corrupt file refusal");
        }finally{ui(()->{if(FlowDesk.window!=null)FlowDesk.window.dispose();});}
    }
}
