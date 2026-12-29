package org.gastronomica.research;
import java.awt.*;
import java.io.UncheckedIOException;
import java.awt.event.*;
import java.awt.image.*;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.util.concurrent.*;

public final class MemoryDeskCheck {
    static MemoryLab d;
    static void check(boolean b){if(!b)throw new AssertionError();}
    static void ui(Runnable task)throws Exception{SwingUtilities.invokeAndWait(task);}
    static void ready()throws Exception{
        for(int i=0;i<900;i++){
            var idle=new FutureTask<Boolean>(()->d.job==null);
            ui(idle);if(idle.get())return;
            Thread.sleep(100);
        }
        throw new AssertionError("Timeout");
    }
    static void photo(Path file){
        var c=d.frame.getContentPane();var im=new BufferedImage(c.getWidth(),c.getHeight(),BufferedImage.TYPE_INT_RGB);
        var g=im.createGraphics();c.paint(g);g.dispose();
        try{ImageIO.write(im,"png",file.toFile());}catch(java.io.IOException ex){throw new UncheckedIOException(ex);}
    }
    public static void main(String[] args)throws Exception{
        var out=Files.createDirectory(Path.of(args[0]));
        try{
            ui(()->{MemoryLab.open();d=MemoryLab.live;});ready();
            var initial=d.data;
            ui(()->{
                check(initial!=null&&d.frame.isShowing());photo(out.resolve("Pair.png"));
                d.seek.setValue(70);
                d.field.setSelectedIndex(1);d.cut.setValue(50);
                var c=d.views[1].canvas;
                int x=c.getWidth()/2,y=c.getHeight()/2;
                c.dispatchEvent(new MouseEvent(c,MouseEvent.MOUSE_CLICKED,0,0,x,y,1,false));
                check(d.selected>=0);
                c.dispatchEvent(new MouseEvent(c,MouseEvent.MOUSE_PRESSED,0,0,x,y,1,false));
                c.dispatchEvent(new MouseEvent(c,MouseEvent.MOUSE_DRAGGED,0,0,x+35,y+15,1,false));
                check(d.yaw!=32);
                d.play.doClick(0);
            });
            Thread.sleep(500);
            ui(()->{
                d.pause();check(d.record()>70);
                d.seek.setValue(120);photo(out.resolve("Inspect.png"));
                check(!d.split.isEnabled());d.handle("gmem",out.resolve("Saved.gmem"));
            });ready();
            ui(()->d.handle("Open",out.resolve("Saved.gmem")));ready();
            ui(()->{
                check(d.data!=initial&&java.util.Arrays.equals(d.data.proof(),initial.proof()));
                d.handle("Open",Path.of(args[1]));
            });ready();
            ui(()->{
                check(d.data.p.trial()==MemoryRun.Trial.VALVE);
                d.handle("Camera",Path.of(args[2]));check(d.shot!=null);
                d.seek.setValue(620);photo(out.resolve("Camera.png"));d.display(d.data);
                d.field.setSelectedIndex(10);d.frame.setSize(1150,680);
            });Thread.sleep(400);
            ui(()->{
                var view=d.views[1];var m=view.m;
                int j=0;
                while(j<m.id.length&&m.id[j]!=m.count+128)j++;
                check(j<m.id.length);
                view.canvas.dispatchEvent(new MouseEvent(view.canvas,MouseEvent.MOUSE_PRESSED,0,0,j%m.w,j/m.w,1,false));
                view.canvas.dispatchEvent(new MouseEvent(view.canvas,MouseEvent.MOUSE_RELEASED,0,0,j%m.w,j/m.w,1,false));
                view.canvas.dispatchEvent(new MouseEvent(view.canvas,MouseEvent.MOUSE_CLICKED,0,0,j%m.w,j/m.w,1,false));
                check(d.selected==m.count+128);
                photo(out.resolve("Tray.png"));
                d.handle("cells.csv",out.resolve("Cells.csv"));
            });ready();
            ui(()->d.handle("Open",Path.of(args[3])));ready();
            var source=d.data;
            ui(()->{
                check(source.p.trial()==MemoryRun.Trial.COOL);
                d.seek.setValue(source.last()/2);d.b.setText("45");d.split.doClick(0);
            });ready();
            ui(()->{
                check(d.data!=source && d.parent==source);
                check(java.util.Arrays.equals(d.data.at(source.last()/2,1),source.at(source.last()/2,0)));
                check(!java.util.Arrays.equals(d.data.at(source.last(),1),source.at(source.last(),1)));
                d.restore.doClick(0);check(d.data==source);
                d.b.setText("65");d.start.doClick(0);check(d.job==null&&d.status.getText().contains("Stopped"));
                d.b.setText("25");d.start.doClick(0);d.cancel.doClick(0);
            });ready();
            ui(()->check(d.data==source));
            System.out.println("PASS orbit, comparison, sections, probe, seek, live playback, save/reopen, camera, tray pick, export, exact branch, parent, refusal and cancellation");
        }finally{ui(MemoryLab::close);}
    }
}
