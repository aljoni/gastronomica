package org.gastronomica.research;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.*;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.util.concurrent.*;

/** Graphical smoke test. Draw only this window, never the screen. */
public final class DeskCheck {
    private DeskCheck(){}
    static VolumeLab d;
    static void check(boolean value){if(!value)throw new AssertionError();}
    static void ui(Runnable action)throws Exception{SwingUtilities.invokeAndWait(action);}
    static void ready()throws Exception{
        for(int i=0;i<600;i++){
            var wait=new FutureTask<Boolean>(()->d.job==null);
            ui(wait);if(wait.get())return;
            Thread.sleep(100);
        }
        throw new AssertionError("Worker timed out");
    }
    static void photo(Path p){
        var content=d.frame.getContentPane();
        int w=content.getWidth(),h=content.getHeight();
        var im=new BufferedImage(2*w,2*h,BufferedImage.TYPE_INT_RGB);
        var g=im.createGraphics();g.scale(2,2);content.paint(g);g.dispose();
        try{ImageIO.write(im,"png",p.toFile());}catch(Exception x){throw new AssertionError(x);}
    }
    public static void main(String[] args)throws Exception{
        var out=Files.createDirectory(Path.of(args[0]));
        try{
            ui(()->{VolumeLab.open();d=VolumeLab.live;});ready();
            var original=d.data;
            ui(()->{
                check(d.data!=null&&d.frame.isShowing());
                d.seek(23);d.tilt=60;d.mode.setSelectedIndex(1);d.axis.setSelectedIndex(2);d.depth.setValue(3);
                d.field.setSelectedIndex(2);d.grid.doClick(0);
                int x=d.canvas.vw()/2,y=d.canvas.vh()/2+42;
                for(int id:new int[]{501,502})d.canvas.dispatchEvent(new MouseEvent(d.canvas,id,System.currentTimeMillis(),0,x,y,1,false));
                check(d.cell>=0);
                photo(out.resolve("Probe.png"));
                d.mode.setSelectedIndex(0);d.field.setSelectedIndex(0);d.speed.setSelectedIndex(5);
                d.seek(0);d.play.doClick(0);
            });
            Thread.sleep(690);
            ui(()->{
                d.stop();check(d.time.getValue()>=1);
                d.mesh.setValue(32);d.run.doClick(0);d.cancel.doClick(0);
            });ready();
            ui(()->{
                check(d.data==original);d.mesh.setValue(16);d.setup.setSelectedIndex(1);d.run.doClick(0);
            });ready();
            var source=d.data;
            check(source.project.feed());
            source.save(out.resolve("Saved.gvol"));source.export(out.resolve("Totals.csv"));source.cells(out.resolve("Cell.csv"),32);
            var lab=VolumeRun.load(out.resolve("Saved.gvol"));
            ui(()->{
                d.frame.setSize(1080,690);d.frame.validate();photo(out.resolve("Valve.png"));d.begin(lab);
            });ready();
            var film=new VolumePlate(Path.of(args[1]));
            ui(()->{
                check(d.data!=source&&d.data.proof.equals(source.proof));d.shot=film;d.preview();
            });
            Thread.sleep(700);
            ui(()->{d.stop();check(d.cursor>0&&d.screening);d.seek(1);check(!d.screening);});
            System.out.println("PASS click, layers, clock, cancellation, source, save, reload, grid export, shot "+source.proof);
        }finally{ui(VolumeLab::close);}
    }
}
